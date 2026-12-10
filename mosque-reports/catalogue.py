"""Bring a voluntary proposal into local review, or close its receipt against a released APK."""
import argparse
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile

from deploy import ORIGIN, key_file, request


def admin(path, body=None):
    status, data = request("GET" if body is None else "POST", ORIGIN + path, body,
                           {"Authorization": "Bearer " + key_file().read_text().strip()})
    if status != 200:
        raise SystemExit(f"Review request failed (HTTP {status}).")
    return json.loads(data)


def find(ticket):
    page = "/admin/tickets"
    while True:
        rows = admin(page)["items"]
        for row in rows:
            if row["id"] == ticket:
                return row
        if len(rows) < 80:
            raise SystemExit("Submission not available.")
        page = "/admin/tickets?before=" + str(rows[-1]["cursor"])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="action", required=True)
    stage = sub.add_parser("stage")
    stage.add_argument("ticket")
    stage.add_argument("new_directory", type=Path)
    stage.add_argument("--catalogue", type=Path, default=Path(__file__).resolve().parents[1] /
                       "android-app/app/src/main/assets/mosques/tunisia-mosques.geojson")
    publish = sub.add_parser("published")
    publish.add_argument("ticket")
    publish.add_argument("catalogue_id")
    publish.add_argument("released_apk", type=Path)
    publish.add_argument("--version", required=True)
    args = parser.parse_args()
    item = find(args.ticket)
    if item["kind"] not in ("missing", "boundary"):
        raise SystemExit("Select a map suggestion.")
    proposal = item["payload"]
    if args.action == "stage":
        raw = args.catalogue.read_bytes()
        feature = next((f for f in json.loads(raw)["features"] if f.get("id") == proposal.get("catalogue_id")), None)
        args.new_directory.mkdir(parents=True, exist_ok=False)
        case = {"ticket": args.ticket, "submittedBase": proposal.get("base"), "reviewBase": hashlib.sha256(raw).hexdigest()[:16],
                "current": feature, "proposal": proposal, "clarification": item.get("clarification")}
        (args.new_directory / "case.json").write_text(json.dumps(case, ensure_ascii=False, indent=2), encoding="utf8")
        print("Staged independent review material. Apply the project mosque investigation guide before catalogue publication.")
    else:
        if item["status"] != "accepted":
            raise SystemExit("Review and accept the suggestion first.")
        with ZipFile(args.released_apk) as apk:
            raw = apk.read("assets/mosques/tunisia-mosques.geojson")
        feature = next((f for f in json.loads(raw)["features"] if f["id"] == args.catalogue_id), None)
        if feature is None:
            raise SystemExit("The released APK lacks this record.")
        if item["kind"] == "boundary" and not (feature.get("geometry") and feature["properties"].get("automaticSilencingEligible") is True):
            raise SystemExit("This boundary is not enabled in the released APK.")
        result = admin("/admin/tickets/" + args.ticket, {"status": "published", "version":args.version,
                       "reason":"Available in the mosque catalogue · " + args.catalogue_id + " · " + hashlib.sha256(raw).hexdigest()[:16]})
        print(result["status"])


if __name__ == "__main__":
    main()
