#!/usr/bin/env python3
"""Check the public Ramadan/Eid feed and detector. Notifications are opt-in."""
import argparse
import base64
import datetime as dt
import http.client
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request

REPO = "kitkat3rd/TunisianPrayerTimes"
PAGES = "https://kitkat3rd.github.io/TunisianPrayerTimes"
DATA = "data/official-islamic-dates"
KNOWN_YEAR = "1447.json"
WORKFLOW = "check-islamic-dates.yml"
PUBLIC_KEY = Path(__file__).resolve().parents[1] / "config/islamic-dates-public.pem"
UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/156.0.0.0 Safari/537.36"
TITLES = {
    "watch": "Ramadan and Eid date delivery needs attention",
    "detector": "Review the Ramadan or Eid announcement",
    "test": "Test of Ramadan and Eid maintainer notification",
}


ALERT_WORKFLOW = "notify-islamic-date-health.yml"
FEED_FAILURE = "The independent monitor could not verify the published date files."
HEARTBEAT_FAILURE = "The independent monitor detected a disabled, overdue, or failed scheduled detector run."
RELAY_ALERTS = {
    "test": ("test", ["Test alert requested by the maintainer."]),
    "test-recovery": ("test", []),
    "watch-feed": ("watch", [FEED_FAILURE]),
    "watch-heartbeat": ("watch", [HEARTBEAT_FAILURE]),
    "watch-both": ("watch", [FEED_FAILURE, HEARTBEAT_FAILURE]),
    "watch-recovery": ("watch", []),
}


def fetch(url):
    request = urllib.request.Request(url, headers={"User-Agent": UA, "Cache-Control": "no-cache"})
    try:
        with urllib.request.urlopen(request, timeout=15) as response:
            data = response.read(2_000_001)
    except http.client.HTTPException as error:
        raise OSError("incomplete HTTP response") from error
    if len(data) > 2_000_000:
        raise ValueError("response exceeded the size limit")
    return data


def remote_records(repo, branch, get):
    api = f"https://api.github.com/repos/{repo}"
    listing = json.loads(get(f"{api}/contents/{DATA}?ref={branch}"))
    if not isinstance(listing, list):
        raise ValueError("GitHub did not return a year directory")
    approved = {}
    for entry in listing:
        name = entry["name"]
        if entry["type"] == "file" and re.fullmatch(r"[0-9]{4}\.json", name):
            if not re.fullmatch(r"[0-9a-f]{40}", entry["sha"]):
                raise ValueError("invalid approved file reference")
            # Fetch exactly the blob from this listing even if the branch changes mid-check.
            blob = json.loads(get(f"{api}/git/blobs/{entry['sha']}"))
            if blob["encoding"] != "base64":
                raise ValueError(f"unexpected encoding for {name}")
            approved[name] = json.loads(base64.b64decode(blob["content"]))
    return approved


def check_feed(approved, base_url, key, get, legacy_only=False):
    from sign_lunar_dates import read_json

    if not legacy_only:
        from sign_lunar_dates import build_payload, verify_envelope
        if not key.is_file():
            return ["The trusted public verification key is missing."]

    if KNOWN_YEAR not in approved:
        return [f"The approved directory is missing the known published year {KNOWN_YEAR}."]
    problems = []
    for name, record in sorted(approved.items()):
        year = name[:4]
        try:
            if record["hijriYear"] != int(year):
                raise ValueError("approved record has the wrong year")
            if not legacy_only:
                expected = json.loads(build_payload(record))
        except (ValueError, TypeError, KeyError) as error:
            problems.append(f"Approved {name} is invalid ({error}).")
            continue
        paths = [f"{DATA}/{name}", f"ramadan-override-{name}"]
        if not legacy_only:
            paths.append(f"{DATA}/v2/{name}")
        for path in paths:
            try:
                body = get(f"{base_url.rstrip('/')}/{path}")
            except urllib.error.HTTPError as error:
                problems.append(f"{path} returned HTTP {error.code}.")
                continue
            except (OSError, ValueError) as error:
                problems.append(f"{path} could not be downloaded ({type(error).__name__}).")
                continue
            if path.startswith(f"{DATA}/v2/"):
                try:
                    actual = verify_envelope(body, key)
                except (OSError, ValueError, TypeError, KeyError, subprocess.SubprocessError):
                    # Never forward untrusted payload text or local key paths to public issues.
                    problems.append(f"{path} failed signature or format verification.")
                    continue
                if actual != expected:
                    problems.append(f"{path}: signed revision or dates differ from the approved record.")
            else:
                try:
                    actual = read_json(body)
                except (ValueError, TypeError):
                    problems.append(f"{path} returned an invalid record.")
                    continue
                # JSON booleans and numbers must remain distinct even though Python equates True and 1.
                if json.dumps(actual, sort_keys=True) != json.dumps(record, sort_keys=True):
                    problems.append(f"{path}: dates or metadata differ from the approved record.")

    return problems


def check_heartbeat(repo, branch, get, now):
    api = f"https://api.github.com/repos/{repo}/actions/workflows/{WORKFLOW}"
    workflow = json.loads(get(api))
    if workflow["state"] != "active":
        return [f"The detector workflow is {workflow['state']}."]
    data = json.loads(get(f"{api}/runs?branch={branch}&event=schedule&status=completed&per_page=1"))
    if not data["workflow_runs"]:
        return ["There is no completed scheduled detector run."]
    run = data["workflow_runs"][0]
    if not isinstance(run["run_started_at"], str):
        raise ValueError("the latest run has no start time")
    started = dt.datetime.fromisoformat(run["run_started_at"].replace("Z", "+00:00"))
    problems = []
    # The four checks are grouped in the evening. A healthy schedule has an 18-hour daily gap.
    if now - started > dt.timedelta(hours=30):
        problems.append(f"The last completed scheduled run started at {started.isoformat()}, over 30 hours ago.")
    if run["conclusion"] != "success":
        problems.append(f"The latest completed scheduled run ended with {run['conclusion']}.")
    return problems


def gh(*args):
    return subprocess.check_output(["gh", *args], text=True).strip()


def reporter_login():
    if os.environ.get("GITHUB_ACTIONS") == "true":
        return "github-actions[bot]"
    return gh("api", "user", "--jq", ".login")


def sync_issue(repo, kind, problems, assignee=None, event="", *, reporter=None,
               relay_mode=None, relay_ref="main", relay_workflow=ALERT_WORKFLOW):
    """Maintain only the sending identity's issue. Dispatch only when its intended contents change."""
    title = f"{TITLES[kind]} ({event})" if event else TITLES[kind]
    marker = f"<!-- tpt-lunar-monitor:{kind}:{event} -->"
    reporter = reporter or reporter_login()
    query = ("api", "--method", "GET", f"repos/{repo}/issues", "-f", "state=open",
             "-f", f"creator={reporter}", "-f", "per_page=100", "--paginate", "--slurp")
    issues = json.loads(gh(*query))
    issue = next((item for page in issues for item in page if "pull_request" not in item
                  and item["title"] == title and (item.get("body") or "").startswith(marker)), None)
    details = "\n".join(f"- {problem}" for problem in sorted(set(problems)))
    link = f"https://github.com/{repo}/actions/workflows/{WORKFLOW}"
    recipient = f"@{assignee}\n\n" if assignee else ""
    body = f"{marker}\n{recipient}{details}\n\n[Detector runs]({link})\n"
    if not problems and not issue:
        return
    if problems and issue and issue["body"].replace("\r\n", "\n").strip() == body.strip():
        return
    if relay_mode:
        run = gh("workflow", "run", relay_workflow, "--repo", repo, "--ref", relay_ref,
                 "--raw-field", f"alert_mode={relay_mode}", "--raw-field", f"expected_assignee={assignee}")
        if run:
            print(run)
        return
    if not problems:
        gh("issue", "close", str(issue["number"]), "--repo", repo)
        return
    with tempfile.TemporaryDirectory() as folder:
        filename = Path(folder, "body.md")
        filename.write_text(body, encoding="utf-8")
        if issue:
            gh("issue", "edit", str(issue["number"]), "--repo", repo, "--body-file", str(filename))
        else:
            assign = ["--assignee", assignee] if assignee else []
            gh("issue", "create", "--repo", repo, "--title", title, "--body-file", str(filename), *assign)


def notify(repo, kind, problems, assignee, *, event="", relay_ref="main",
           relay_workflow=ALERT_WORKFLOW, alert_mode=None):
    reporter = reporter_login()
    if reporter.lower() != assignee.lower():
        sync_issue(repo, kind, problems, assignee, event, reporter=reporter)
        return
    if alert_mode not in RELAY_ALERTS:
        raise ValueError("A separate sending identity is required for this alert.")
    # GitHub suppresses notifications for your own activity. The monitor still
    # decides which check failed locally. The bot receives only a fixed status code.
    kind, public_reasons = RELAY_ALERTS[alert_mode]
    sync_issue(repo, kind, public_reasons, assignee, event, reporter="github-actions[bot]",
               relay_mode=alert_mode, relay_ref=relay_ref, relay_workflow=relay_workflow)


def event_name(item):
    labels = {"ramadan_start": "Ramadan", "eid_fitr": "Eid al-Fitr", "eid_adha": "Eid al-Adha"}
    year = item["year"]
    if type(year) != int or not 1300 <= year <= 1600:
        raise ValueError("Invalid year in detector status.")
    return f"{labels[item['event']]} {year}"


def detector_checks(status_file):
    # Leave earlier events alone when no check ran for them. A quiet evening outside
    # a watch is not evidence that a previously overdue announcement was received.
    if not status_file.is_file():
        return {"": ["The detector did not finish its check. Open its latest run for the error."]}
    reasons = {"conflict": "Announcements disagree or differ from the approved date.",
               "sources_unavailable": "All announcement sources were unavailable.",
               "overdue": "The announcement is overdue.", "validation_error": "Date validation failed."}
    try:
        status = json.loads(status_file.read_text(encoding="utf-8"))
        if status["state"] != ("action_required" if status["problems"] else "ok"):
            raise ValueError("Inconsistent detector status.")
        checks = {"": []}
        for item in status["checked"]:
            checks[event_name(item)] = []
        for item in status["problems"]:
            # Submitted articles and model text never become issue markup.
            name = "" if item["year"] is None else event_name(item)
            checks.setdefault(name, []).append(reasons[item["kind"]])
        return checks
    except (ValueError, KeyError, TypeError):
        return {"": ["The detector returned an invalid status. Open its latest run for the error."]}


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    deploy = commands.add_parser("deployment", help="verify the published records against a checkout")
    deploy.add_argument("--expected-dir", type=Path, required=True)
    deploy.add_argument("--attempts", type=int, choices=range(1, 11), default=1, metavar="1..10")
    watch = commands.add_parser("watch", help="verify against the production branch and check the detector heartbeat")
    watch.add_argument("--branch", default="main")
    watch.add_argument("--legacy-only", action="store_true", help="before the signed feed is deployed, check the two legacy paths")
    test = commands.add_parser("test-alert", help="open a separate test issue, or resolve it")
    test.add_argument("--resolve", action="store_true")
    relay = commands.add_parser("relay", help="deliver a bounded external check result using the workflow token")
    relay.add_argument("--mode", required=True, choices=RELAY_ALERTS)
    relay.add_argument("--repo", default=REPO)
    relay.add_argument("--expected-assignee", default="", help="confirm the intended recipient matches repository configuration")
    detector = commands.add_parser("detector", help="report a structured, live detector result")
    detector.add_argument("--status-file", type=Path, required=True)
    for cmd in (watch, test):
        cmd.add_argument("--relay-ref", default="main", help="branch containing the bot notification workflow")
        cmd.add_argument("--relay-workflow", default=ALERT_WORKFLOW, choices=[ALERT_WORKFLOW, WORKFLOW],
                         help="use the registered detector workflow for a pre-merge rehearsal")
    for cmd in (deploy, watch):
        cmd.add_argument("--base-url", default=PAGES)
        cmd.add_argument("--public-key", type=Path, default=PUBLIC_KEY)
    for cmd in (watch, test, detector):
        cmd.add_argument("--repo", default=REPO)
        cmd.add_argument("--notify", action="store_true", help="open, update, or close the maintainer's GitHub issue")
        cmd.add_argument("--assignee", default=os.environ.get("LUNAR_ALERT_ASSIGNEE") or None)
    args = parser.parse_args(argv)
    now = dt.datetime.now(dt.timezone.utc)
    if args.command == "relay":
        if os.environ.get("GITHUB_ACTIONS") != "true":
            parser.error("Run the notification relay through GitHub Actions.")
        kind, problems = RELAY_ALERTS[args.mode]
        recipient = os.environ.get("LUNAR_ALERT_ASSIGNEE") or args.repo.split("/")[0]
        if args.expected_assignee and recipient.lower() != args.expected_assignee.lower():
            parser.error("The requested recipient differs from the repository setting LUNAR_ALERT_ASSIGNEE.")
        sync_issue(args.repo, kind, problems, recipient)
        return 0
    if args.command == "deployment":
        approved = {p.name: json.loads(p.read_bytes()) for p in args.expected_dir.glob("[0-9][0-9][0-9][0-9].json")}
        for attempt in range(args.attempts):
            problems = check_feed(approved, args.base_url, args.public_key, fetch)
            if not problems:
                break
            if attempt + 1 < args.attempts:
                time.sleep(15)
    elif args.command == "watch":
        try:
            approved = remote_records(args.repo, args.branch, fetch)
            problems = check_feed(approved, args.base_url, args.public_key, fetch, args.legacy_only)
        except (OSError, ValueError, KeyError, TypeError) as error:
            problems = [f"Cannot compare the feed with the approved branch: {error}"]
        try:
            heartbeat = check_heartbeat(args.repo, args.branch, fetch, now)
        except (OSError, ValueError, KeyError, TypeError) as error:
            heartbeat = [f"Cannot check the detector heartbeat: {error}"]
        if problems and heartbeat:
            alert_mode = "watch-both"
        elif problems:
            alert_mode = "watch-feed"
        elif heartbeat:
            alert_mode = "watch-heartbeat"
        else:
            alert_mode = "watch-recovery"
        problems.extend(heartbeat)
    elif args.command == "detector":
        checks = detector_checks(args.status_file)
        problems = [reason for reasons in checks.values() for reason in reasons]
    else:
        alert_mode = "test-recovery" if args.resolve else "test"
        problems = RELAY_ALERTS[alert_mode][1]
    mode = " (legacy paths only)" if getattr(args, "legacy_only", False) else ""
    print(f"{dt.datetime.now(dt.timezone.utc).isoformat()} {args.command}{mode}: {len(problems)} problem(s)")
    for problem in problems:
        print(problem)
    if getattr(args, "notify", False):
        assignee = args.assignee or args.repo.split("/")[0]
        if args.command == "detector":
            for name, reasons in checks.items():
                notify(args.repo, "detector", reasons, assignee, event=name)
        else:
            kind = "test" if args.command == "test-alert" else "watch"
            notify(args.repo, kind, problems, assignee, relay_ref=args.relay_ref,
                   relay_workflow=args.relay_workflow, alert_mode=alert_mode)
    return int(bool(problems))


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, ValueError, KeyError, TypeError, subprocess.SubprocessError) as error:
        sys.exit(str(error))
