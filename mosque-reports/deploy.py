"""Deploy the dedicated Worker to this project's existing Cloudflare account. No dependency on Wrangler."""
import argparse
import base64
import time
import subprocess
import http.client
import json
import os
from pathlib import Path
import secrets
import ssl
import sys
import urllib.parse
import uuid

from catalogue_assets import local_catalogue

HERE = Path(__file__).resolve().parent
NAME = "tunisian-mosque-reports"
PAGES = "mosque-silencing-reports"
ORIGIN = f"https://{PAGES}.pages.dev"
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/156.0.0.0 Safari/537.36"


def request(method, url, body=None, headers=None):
    parts = urllib.parse.urlsplit(url)
    assert parts.scheme == "https"
    conn = http.client.HTTPSConnection("127.0.0.1", 8888, context=ssl.create_default_context(), timeout=45)
    conn.set_tunnel(parts.hostname, 443)
    all_headers = {"User-Agent": UA, **(headers or {})}
    if isinstance(body, dict):
        body = json.dumps(body).encode()
        all_headers["Content-Type"] = "application/json"
    try:
        conn.request(method, parts.path + ("?" + parts.query if parts.query else ""), body, all_headers)
        response = conn.getresponse()
        return response.status, response.read()
    finally:
        conn.close()


def api(method, route, data=None, headers=None, allow_missing=False):
    token = os.environ.get("CLOUDFLARE_API_TOKEN")
    if not token:
        raise SystemExit("Set CLOUDFLARE_API_TOKEN in this process or in your user environment.")
    status, raw = request(method, "https://api.cloudflare.com/client/v4" + route, data,
                          {"Authorization": "Bearer " + token, **(headers or {})})
    if allow_missing and status == 404:
        return None
    result = json.loads(raw)
    if status >= 300 or not result.get("success"):
        errors = [(e.get("code"), e.get("message", "")[:500]) for e in result.get("errors", [])]
        raise RuntimeError(f"Cloudflare {method} {route} returned {status}, {errors}")
    return result.get("result")


def key_file():
    base = Path(os.environ.get("LOCALAPPDATA", Path.home() / ".local/share"))
    return base / "TunisianPrayerTimes" / "mosque-reports-review.key"


def public_line(key, feature):
    """One listed mosque for the service: its identifier, then a tab and its public name for the dashboard."""
    properties = feature.get("properties") or {}
    name = " ".join(str(properties.get("nameAr") or properties.get("name") or "").split())
    return f"{key}\t{name}" if name else key


def bundle(account, existing, key):
    tag = (existing or {}).get("migration_tag")
    vapid = key_file().with_suffix(".vapid.json")
    if not vapid.exists():
        generated = subprocess.check_output(["node", "-e", "const {privateKey}=require('node:crypto').generateKeyPairSync('ec',{namedCurve:'P-256'});process.stdout.write(JSON.stringify(privateKey.export({format:'jwk'})))"])
        with vapid.open("xb") as f:
            f.write(generated)
        vapid.chmod(0o600)
    jwk = json.loads(vapid.read_text())
    pub = b"\x04" + b"".join(base64.urlsafe_b64decode(jwk[k] + "==") for k in ("x","y"))
    metadata = {
        "main_module": "worker.mjs", "compatibility_date": "2025-09-01",
        "bindings": [{"type": "durable_object_namespace", "name": "LEDGER", "class_name": "ReportLedger"},
                     {"type": "secret_text", "name": "REVIEW_KEY", "text": key},
                     {"type":"secret_text","name":"PUSH_PRIVATE","text":json.dumps(jwk)},
                     {"type":"plain_text","name":"PUSH_PUBLIC","text":base64.urlsafe_b64encode(pub).decode().rstrip("=")}],
        "observability": {"enabled": False}, "tags": ["tunisian-mosque-reliability"],
    }
    if tag != "v1":
        metadata["migrations"] = {"new_tag": "v1", "steps": [{"new_sqlite_classes": ["ReportLedger"]}]}
    _, catalogue = local_catalogue()
    public_ids = "\n".join(public_line(key, catalogue[key]) for key in sorted(catalogue))
    files = {"metadata": (None, "application/json", json.dumps(metadata)),
             "public-mosques.txt": ("public-mosques.txt", "text/plain", public_ids),
             "worker.mjs": ("worker.mjs", "application/javascript+module", (HERE / "worker.mjs").read_text("utf8")),
             "dashboard.css": ("dashboard.css", "text/plain", (HERE / "dashboard.css").read_text("utf8")),
             "google-satellite.html": ("google-satellite.html", "text/plain", (HERE / "google-satellite.html").read_text("utf8")),
             "alerts.mjs": ("alerts.mjs", "application/javascript+module", (HERE / "alerts.mjs").read_text("utf8")),
             "validation.mjs": ("validation.mjs", "application/javascript+module", (HERE / "validation.mjs").read_text("utf8")),
             "privacy.html": ("privacy.html", "text/plain", (HERE / "privacy.html").read_text("utf8")),
             "dashboard.html": ("dashboard.html", "text/plain", (HERE / "dashboard.html").read_text("utf8"))}
    boundary = "reportboundary" + secrets.token_hex(16)
    parts = []
    for name, (filename, mime, data) in files.items():
        disposition = f'Content-Disposition: form-data; name="{name}"'
        if filename:
            disposition += f'; filename="{filename}"'
        parts += [f"--{boundary}", disposition, "Content-Type: " + mime, "", data]
    parts += [f"--{boundary}--", ""]
    return api("PUT", f"/accounts/{account}/workers/scripts/{NAME}", "\r\n".join(parts).encode(),
               {"Content-Type": "multipart/form-data; boundary=" + boundary})


def public_gateway(account):
    root = f"/accounts/{account}/pages/projects"
    service = {"compatibility_date":"2025-09-01", "services":{"REPORTS":{"service":NAME,"environment":"production"}}}
    project = next((p for p in api("GET",root) if p["name"] == PAGES), None)
    if project is None:
        project = api("POST", root, {"name":PAGES,"production_branch":"main",
                                    "deployment_configs":{"production":service,"preview":service}})
    if project.get("subdomain") != PAGES + ".pages.dev":
        raise SystemExit("Unexpected public hostname. No deployment published.")
    project = api("GET", root + "/" + PAGES)
    if project["deployment_configs"]["production"]["services"].get("REPORTS",{}).get("service") != NAME:
        raise SystemExit("The Pages project belongs to a different service.")
    route = root + "/" + PAGES + "/deployments"
    boundary = "pagesboundary" + secrets.token_hex(16)
    lines = []
    for field, value in [("manifest","{}"),("branch","main"),("commit_message","Publish mosque reporting gateway")]:
        lines.extend(["--"+boundary, f'Content-Disposition: form-data; name="{field}"', "", value])
    lines.extend(["--"+boundary, 'Content-Disposition: form-data; name="_worker.js"; filename="_worker.js"',
                  "Content-Type: application/javascript", "", (HERE/"gateway.mjs").read_text("utf8"), "--"+boundary+"--", ""])
    published = api("POST", route, "\r\n".join(lines).encode(), {"Content-Type":"multipart/form-data; boundary="+boundary})
    for _ in range(50):
        status = api("GET", route + "/" + published["id"])["latest_stage"]
        if status["name"] == "deploy" and status["status"] == "success":
            return
        if status["status"] in ("failure","canceled"):
            raise RuntimeError("Pages deployment failed.")
        time.sleep(2)
    raise RuntimeError("Pages deployment still pending.")

def smoke(key):
    def call(path, method="GET", data=None, private=False):
        import time
        for attempt in range(4):
            code, raw = request(method, ORIGIN + path, data, {"Authorization": "Bearer " + key} if private else {})
            if code < 500 and raw.lstrip().startswith(b"{"):
                return code, json.loads(raw)
            time.sleep(attempt + 1)
        raise RuntimeError(f"{method} {path} returned HTTP {code} without a service response")
    for attempt in range(10):
        health = call("/health")[1]
        if health.get("service") == "mosque-reports" and health.get("metric_schemas") == [1, 2, 3]:
            break
        time.sleep(3)
    else:
        raise RuntimeError("The live gateway has not yet reached the three-schema Worker.")
    assert call("/admin/metrics")[0] == 403
    for route in ("/admin/inbox?limit=20", "/admin/walks?limit=20"):
        assert call(route)[0] == 403
        assert isinstance(call(route + "&synthetic=1", private=True)[1]["total"], int)
    assert "until" in call("/admin/metrics?since=0&synthetic=1", private=True)[1]
    assert request("GET", ORIGIN + "/dashboard.css")[0] == 200
    from datetime import datetime, timezone
    event = {"schema": 1, "channel": "dev", "build": 1, "detector": 1, "catalogue": "0"*16,
             "prayer": "ASR", "day": datetime.now(timezone.utc).date().isoformat(), "kind": "fault",
             "age": "lt10", "manufacturer": "Synthetic", "device_model": "Connectivity check",
             "android_api_level": 35, "counts": {"release_overdue": 1}, "id": str(uuid.uuid4())}
    # Smoke runs are written only to an isolated Durable Object.
    for _ in range(2):
        assert call("/admin/smoke?synthetic=1", "POST", event, True)[0] == 202
    view = call("/admin/metrics?synthetic=1", private=True)[1]
    assert sum(1 for fault in view["faults"] if fault["id"] == event["id"]) == 1
    assert all(f["id"] != event["id"] for f in call("/admin/metrics", private=True)[1]["faults"])
    cursor = call("/admin/metrics?synthetic=1&since=0", private=True)[1]["until"]
    app_report = {
        "id": str(uuid.uuid4()), "schema": 2, "channel": "dev", "day": event["day"],
        "build": 1 + secrets.randbelow(2_000_000_000), "feature": "onboarding",
        "counts": {"started": 1, "confirmed": 1, "confirmed_0_9s": 1}, "age": "lt10",
    }
    for _ in range(2):
        status, response = request("POST", ORIGIN + "/v1/metrics", app_report, {"X-Report-Smoke": key})
        assert status == 202 and json.loads(response)["accepted"]
    changes = call(f"/admin/metrics?synthetic=1&since={cursor}", private=True)[1]["totals"]
    group = next(row for row in changes if row["kind"] == "app" and row["build"] == app_report["build"])
    assert group["feature"] == app_report["feature"] and group["counts"] == app_report["counts"] and group["reports"] == 1
    boundary = {"id": str(uuid.uuid4()), "schema": 3, "channel": "dev", "day": event["day"],
                "build": app_report["build"], "detector": 1, "catalogue_id": "TN00006",
                "boundary_revision": "0"*16, "transition": "entry", "sector": "n",
                "accuracy": "le10", "position": "edge", "counts": {"observations": 2}, "age": "lt10"}
    for _ in range(2):
        status, response = request("POST", ORIGIN + "/v1/metrics", boundary, {"X-Report-Smoke": key})
        assert status == 202 and json.loads(response)["accepted"]
    changes = call(f"/admin/metrics?synthetic=1&since={cursor}", private=True)[1]["totals"]
    group = next(row for row in changes if row["kind"] == "boundary" and row["build"] == boundary["build"])
    assert group["catalogue_id"] == boundary["catalogue_id"] and group["counts"] == boundary["counts"] and group["reports"] == 1
    receipt, proof = str(uuid.uuid4()), secrets.token_hex(36)
    headers = {"X-Report-Smoke": key, "Authorization": "Bearer " + proof}
    field_id = str(uuid.uuid4())
    field = {"id": field_id, "kind": "feedback", "fields": {"question": "field_v2", "answer": "passed",
             "build": app_report["build"], "channel": "dev", "detector": 1, "sampling": "random",
             "catalogue_id": boundary["catalogue_id"], "boundary_revision": boundary["boundary_revision"],
             "boundary_basis": "nearby_candidate",
             "technical": {"field_pass": 1, "field_rule_pass_mismatch": 1, "field_detector_pass_mismatch": 1}}}
    code, raw = request("POST", ORIGIN + "/v1/tickets", field, headers)
    assert code == 201 and json.loads(raw)["status"] == "received"
    evidence_path = f'/admin/evidence?synthetic=1&build={app_report["build"]}'
    assert call(evidence_path)[0] == 403
    evidence = call(evidence_path, private=True)[1]
    trials = evidence["trials"]
    assert len(trials) == 1 and trials[0]["counts"] == field["fields"]["technical"]
    assert len(evidence["boundaryTrials"]) == 1 and evidence["boundaryTrials"][0]["boundary_basis"] == "nearby_candidate"
    code, raw = request("DELETE", ORIGIN + "/v1/tickets/" + field_id, None, headers)
    assert code == 200 and json.loads(raw)["status"] == "withdrawn"
    assert not call(evidence_path, private=True)[1]["trials"]
    proposal = {"id": receipt, "kind": "missing", "fields": {"reason":"missing", "shape":"pin", "geometry":{"type":"Point","coordinates":[10,36]}}}
    code, raw = request("POST", ORIGIN + "/v1/tickets", proposal, headers)
    assert code == 201 and json.loads(raw)["status"] == "received"
    queue = call("/admin/tickets?synthetic=1", private=True)[1]["items"]
    assert any(item["id"] == receipt for item in queue)
    code, raw = request("DELETE", ORIGIN + "/v1/tickets/" + receipt, None, headers)
    assert code == 200 and json.loads(raw)["status"] == "withdrawn"
    assert call("/admin/alerts", private=True)[1]["publicKey"]
    assert request("GET", ORIGIN + "/privacy")[0] == 200
    print("Public health and policy, private dashboard, three metrics schemas, retry deduplication, labeled field evidence, map intake and withdrawal verified.")


if __name__ == "__main__":
    args = argparse.ArgumentParser()
    args.add_argument("--smoke-only", action="store_true")
    options = args.parse_args()
    path = key_file()
    if not options.smoke_only:
        accounts = [os.environ["CLOUDFLARE_ACCOUNT_ID"]] if os.environ.get("CLOUDFLARE_ACCOUNT_ID") else [r["id"] for r in api("GET", "/accounts")]
        if len(accounts) != 1:
            sys.exit("Select the intended account with CLOUDFLARE_ACCOUNT_ID.")
        account = accounts[0]
        all_scripts = api("GET", f"/accounts/{account}/workers/scripts")
        existing = next((s for s in all_scripts if s["id"] == NAME), None)
        if existing and "tunisian-mosque-reliability" not in (existing.get("tags") or []):
            sys.exit("A different Worker already uses this name.")
        if not path.exists():
            if existing:
                sys.exit("Restore the existing reviewer key before redeploying.")
            path.parent.mkdir(parents=True, exist_ok=True)
            with path.open("x", encoding="ascii") as f:
                f.write(secrets.token_urlsafe(48))
            path.chmod(0o600)
        result = bundle(account, existing, path.read_text().strip())
        api("POST", f"/accounts/{account}/workers/scripts/{NAME}/subdomain", {"enabled": False, "previews_enabled": False})
        assert api("GET", f"/accounts/{account}/workers/scripts/{NAME}/subdomain")["enabled"] is False
        public_gateway(account)
        print("Deployed", ORIGIN, "version", result.get("deployment_id", result.get("id")))
    smoke(path.read_text().strip())
