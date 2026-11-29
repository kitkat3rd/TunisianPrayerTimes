"""Exercise the public feed checks and maintainer alerts without publishing or sending anything."""
import base64
import contextlib
import datetime as dt
import io
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

import monitor_lunar_dates as monitor

FIXTURES = Path(__file__).resolve().parents[1] / "test-data/islamic-calendar"
NOW = dt.datetime(2026, 11, 29, 18, 0, tzinfo=dt.timezone.utc)


class SimulatedGitHub:
    """Small in-memory GitHub service for notification tests; no requests leave this process."""

    def __init__(self, actor):
        self.actor = actor
        self.issues = {}
        self.writes = []
        self.dispatches = []

    def issue(self, number, author, title, body, assignee):
        self.issues[number] = {
            "number": number, "title": title, "body": body, "user": {"login": author},
            "assignees": [{"login": assignee}], "state": "open",
        }

    def gh(self, *args):
        if args[:2] == ("api", "user"):
            return self.actor
        if args[:2] == ("workflow", "run"):
            self.dispatches.append(args)
            return ""
        if args[0] == "api":
            endpoint = next(a for a in args if a.startswith("repos/")).split("?", 1)[0]
            if endpoint.endswith("/issues"):
                creator = next((arg.split("=", 1)[1] for arg in args if arg.startswith("creator=")), None)
                assignee = next((arg.split("=", 1)[1] for arg in args if arg.startswith("assignee=")), None)
                issues = [i for i in self.issues.values() if i["state"] == "open"
                          and (creator is None or i["user"]["login"] == creator)
                          and (assignee is None or any(a["login"] == assignee for a in i["assignees"]))]
                return json.dumps([issues])
        if args[0] == "issue":
            action = args[1]
            if action == "create":
                number = max(self.issues, default=0) + 1
                self.issue(number, self.actor, args[args.index("--title") + 1],
                           Path(args[args.index("--body-file") + 1]).read_text(encoding="utf-8"),
                           args[args.index("--assignee") + 1])
            elif action == "close":
                number = int(args[2])
                self.issues[number]["state"] = "closed"
            elif action == "edit":
                number = int(args[2])
                self.issues[number]["body"] = Path(args[args.index("--body-file") + 1]).read_text(encoding="utf-8")
            else:
                raise AssertionError(f"Unexpected issue command: {action}")
            self.writes.append((action, number))
            return ""
        raise AssertionError(f"Unexpected gh arguments: {args}")


class DeliveryMonitorTests(unittest.TestCase):
    def setUp(self):
        self.key = FIXTURES / "test-verification-key.pem"
        self.envelope = (FIXTURES / "signed-1447.json").read_bytes()
        self.record = json.loads(base64.b64decode(json.loads(self.envelope)["payload"]))
        self.approved = {"1447.json": self.record}
        self.base = "https://pages.example/project"
        self.urls = {
            f"{self.base}/{monitor.DATA}/1447.json": json.dumps(self.record).encode(),
            f"{self.base}/ramadan-override-1447.json": json.dumps(self.record).encode(),
            f"{self.base}/{monitor.DATA}/v2/1447.json": self.envelope,
        }

    def check(self):
        return monitor.check_feed(self.approved, self.base, self.key, self.urls.__getitem__)

    def test_independent_monitor_reads_the_address_compiled_into_the_apps(self):
        shared = Path(__file__).resolve().parents[1] / "multiplatform/shared/src/commonMain/kotlin/com/tunisianprayertimes"
        self.assertIn(f'const val BASE_URL = "{monitor.PAGES}"',
                      (shared / "RamadanOverrideChecker.kt").read_text(encoding="utf-8"))

    def test_check_compares_both_compatibility_paths_and_the_verified_revision(self):
        self.assertEqual(self.check(), [])
        self.urls[f"{self.base}/ramadan-override-1447.json"] = b"{}"
        self.assertEqual(len(self.check()), 1)
        self.assertIn("ramadan-override-1447.json", self.check()[0])

    def test_authentic_but_stale_record_or_invalid_signature_is_an_error(self):
        signed_url = f"{self.base}/{monitor.DATA}/v2/1447.json"
        self.urls[signed_url] = (FIXTURES / "signed-1447-correction.json").read_bytes()
        problems = self.check()
        self.assertEqual(len(problems), 1)
        self.assertIn("revision", problems[0])
        tampered = json.loads(self.envelope)
        tampered["signature"] = "eA=="
        self.urls[signed_url] = json.dumps(tampered).encode()
        self.assertEqual(len(self.check()), 1)

    def test_unsigned_mode_checks_existing_service_and_requires_known_year(self):
        del self.urls[f"{self.base}/{monitor.DATA}/v2/1447.json"]
        self.assertEqual(monitor.check_feed(self.approved, self.base, self.key, self.urls.__getitem__, True), [])
        self.assertTrue(monitor.check_feed({}, self.base, self.key, self.urls.__getitem__, True))

    def test_monitor_compares_immutable_git_blobs_and_only_published_years(self):
        api = f"https://api.github.com/repos/{monitor.REPO}"
        sha = "a" * 40
        urls = {
            f"{api}/contents/{monitor.DATA}?ref=main": json.dumps([
                {"name": "1447.json", "type": "file", "sha": sha},
                {"name": "v2", "type": "dir", "sha": "b" * 40},
            ]),
            f"{api}/git/blobs/{sha}": json.dumps({"encoding": "base64", "content":
                base64.b64encode(json.dumps(self.record).encode()).decode()}),
        }
        self.assertEqual(monitor.remote_records(monitor.REPO, "main", urls.__getitem__), self.approved)

    def test_stale_disabled_and_failed_detector_have_distinct_signals(self):
        api = f"https://api.github.com/repos/{monitor.REPO}/actions/workflows/{monitor.WORKFLOW}"
        latest = f"{api}/runs?branch=main&event=schedule&status=completed&per_page=1"
        urls = {api: '{"state":"active"}'}
        def heartbeat(hours, result):
            started = (NOW - dt.timedelta(hours=hours)).isoformat()
            urls[latest] = json.dumps({"workflow_runs": [{"run_started_at": started, "conclusion": result}]})
            return monitor.check_heartbeat(monitor.REPO, "main", urls.__getitem__, NOW)
        self.assertEqual(heartbeat(18, "success"), [])
        self.assertIn("30 hours", heartbeat(31, "success")[0])
        self.assertIn("failure", heartbeat(1, "failure")[0])
        urls[api] = '{"state":"disabled_inactivity"}'
        self.assertIn("disabled", heartbeat(0, "success")[0])

    def test_feed_error_does_not_mask_heartbeat_and_watch_is_read_only_by_default(self):
        with patch.object(monitor, "remote_records", side_effect=OSError("offline")), \
             patch.object(monitor, "check_heartbeat", return_value=["detector overdue"]) as heartbeat, \
             patch.object(monitor, "gh", side_effect=AssertionError("read-only command contacted GitHub CLI")), \
             contextlib.redirect_stdout(io.StringIO()) as output:
            self.assertEqual(monitor.main(["watch"]), 1)
        heartbeat.assert_called_once()
        self.assertIn("offline", output.getvalue())
        self.assertIn("detector overdue", output.getvalue())

    def test_maintainer_requests_bot_delivery_instead_of_sending_a_self_notification(self):
        service = SimulatedGitHub("kitkat3rd")
        with patch.object(monitor.os, "environ", {"GITHUB_ACTIONS": "false"}), patch.object(monitor, "gh", service.gh), \
             contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(monitor.main(["test-alert", "--notify", "--assignee", "kitkat3rd"]), 1)
        self.assertEqual(service.writes, [])
        self.assertEqual(len(service.dispatches), 1)
        dispatch = service.dispatches[0]
        self.assertEqual(dispatch[:2], ("workflow", "run"))
        self.assertIn("alert_mode=test", dispatch)
        self.assertIn("notify-islamic-date-health.yml", dispatch)
        self.assertIn("--raw-field", dispatch)

    def test_watch_dispatches_only_its_own_observed_health_categories(self):
        cases = [
            (["secret feed detail @outsider"], [], "watch-feed"),
            ([], ["secret heartbeat detail"], "watch-heartbeat"),
            (["secret feed detail"], ["secret heartbeat detail"], "watch-both"),
            ([], [], "watch-recovery"),
        ]
        for feed, heartbeat, expected in cases:
            service = SimulatedGitHub("kitkat3rd")
            if expected == "watch-recovery":
                service.issue(42, "github-actions[bot]", monitor.TITLES["watch"],
                              "<!-- tpt-lunar-monitor:watch: -->\n- Feed missing.", "kitkat3rd")
            with self.subTest(expected), patch.object(monitor.os, "environ", {"GITHUB_ACTIONS": "false"}), \
                 patch.object(monitor, "remote_records", return_value=self.approved), \
                 patch.object(monitor, "check_feed", return_value=feed), \
                 patch.object(monitor, "check_heartbeat", return_value=heartbeat), \
                 patch.object(monitor, "gh", service.gh), contextlib.redirect_stdout(io.StringIO()):
                self.assertEqual(monitor.main(["watch", "--notify", "--assignee", "kitkat3rd"]),
                                 int(bool(feed or heartbeat)))
                self.assertIn(f"alert_mode={expected}", service.dispatches[-1])
                self.assertNotIn("secret", " ".join(service.dispatches[-1]))
                self.assertEqual(service.writes, [])

    def test_owner_skips_absent_recovery_and_matching_bot_alert(self):
        service = SimulatedGitHub("github-actions[bot]")
        with patch.object(monitor.os, "environ", {"GITHUB_ACTIONS": "true"}), \
             patch.object(monitor, "gh", service.gh), contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(monitor.main(["relay", "--mode", "test"]), 0)
        service.actor = "kitkat3rd"
        service.writes.clear()
        with patch.object(monitor.os, "environ", {}), patch.object(monitor, "gh", service.gh), \
             patch.object(monitor, "remote_records", return_value=self.approved), \
             patch.object(monitor, "check_feed", return_value=[]), \
             patch.object(monitor, "check_heartbeat", return_value=[]), contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(monitor.main(["watch", "--notify"]), 0)
            self.assertEqual(monitor.main(["test-alert", "--notify"]), 1)
            self.assertEqual(service.dispatches, [])
            self.assertEqual(monitor.main(["test-alert", "--notify", "--resolve"]), 0)
        self.assertEqual(len(service.dispatches), 1)
        self.assertIn("alert_mode=test-recovery", service.dispatches[0])
        self.assertEqual(service.writes, [])

    def test_denied_dispatch_reaches_local_scheduler_without_creating_a_self_issue(self):
        service = SimulatedGitHub("kitkat3rd")
        def denied_dispatch(*args):
            if args[:2] == ("workflow", "run"):
                raise subprocess.CalledProcessError(1, "gh workflow run")
            return service.gh(*args)
        with patch.object(monitor.os, "environ", {}), patch.object(monitor, "gh", denied_dispatch), \
             contextlib.redirect_stdout(io.StringIO()), self.assertRaises(subprocess.CalledProcessError):
            monitor.main(["test-alert", "--notify"])
        self.assertEqual(service.writes, [])

    def test_service_account_updates_one_issue_and_closes_on_recovery(self):
        service = SimulatedGitHub("independent-monitor")
        with patch.object(monitor.os, "environ", {"GITHUB_ACTIONS": "false"}), patch.object(monitor, "gh", service.gh), \
             contextlib.redirect_stdout(io.StringIO()):
            for _ in range(2):
                self.assertEqual(monitor.main(["test-alert", "--notify", "--assignee", "kitkat3rd"]), 1)
            monitor.sync_issue(monitor.REPO, "test", ["Changed test issue."], "kitkat3rd")
            for _ in range(2):
                self.assertEqual(monitor.main(["test-alert", "--notify", "--assignee", "kitkat3rd", "--resolve"]), 0)
        self.assertEqual(service.dispatches, [])
        self.assertEqual([action for action, _ in service.writes], ["create", "edit", "close"])

    def test_relay_requires_the_configured_recipient_before_contacting_github(self):
        env = {"GITHUB_ACTIONS": "true", "LUNAR_ALERT_ASSIGNEE": "current-recipient"}
        with patch.object(monitor.os, "environ", env), \
             patch.object(monitor, "gh", side_effect=AssertionError("unexpected GitHub call")), \
             contextlib.redirect_stderr(io.StringIO()), self.assertRaises(SystemExit):
            monitor.main(["relay", "--mode", "test", "--expected-assignee", "previous-recipient"])

    def test_bot_creates_one_fresh_issue_and_ignores_prior_owner_and_untrusted_reports(self):
        service = SimulatedGitHub("github-actions[bot]")
        prior = ("<!-- tpt-lunar-monitor:test: -->\r\n- Test alert requested by the maintainer.\r\n\r\n"
                 f"[Detector runs](https://github.com/{monitor.REPO}/actions/workflows/{monitor.WORKFLOW})\r\n")
        service.issue(22, "unrelated-account", monitor.TITLES["test"], prior, "kitkat3rd")
        service.issue(23, "kitkat3rd", monitor.TITLES["test"], prior, "kitkat3rd")
        with patch.object(monitor.os, "environ", {"GITHUB_ACTIONS": "true"}), patch.object(monitor, "gh", service.gh), \
             contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(monitor.main(["relay", "--repo", monitor.REPO, "--mode", "test"]), 0)
            issue = service.issues[24]
            self.assertEqual(issue["user"]["login"], "github-actions[bot]")
            self.assertEqual([a["login"] for a in issue["assignees"]], ["kitkat3rd"])
            self.assertEqual(issue["body"].count("@kitkat3rd"), 1)
            self.assertIn("@kitkat3rd", issue["body"].splitlines())
            # GitHub can return CRLF from the API even for a body initially submitted with LF.
            issue["body"] = issue["body"].replace("\r\n", "\n").replace("\n", "\r\n")
            self.assertEqual(monitor.main(["relay", "--repo", monitor.REPO, "--mode", "test"]), 0)
        self.assertEqual(service.writes, [("create", 24)])
        self.assertEqual(service.issues[23]["body"], prior)
        self.assertEqual(service.issues[22]["body"], prior)

    def test_relay_accepts_only_known_messages_from_actions(self):
        for environment, mode in (({}, "test"), ({"GITHUB_ACTIONS": "true"}, "notify @outsider")):
            with self.subTest(environment=environment, mode=mode), \
                 patch.object(monitor.os, "environ", environment), \
                 patch.object(monitor, "gh", side_effect=AssertionError("invalid relay contacted GitHub")), \
                 contextlib.redirect_stderr(io.StringIO()), self.assertRaises(SystemExit) as exc:
                monitor.main(["relay", "--repo", monitor.REPO, "--mode", mode])
            self.assertEqual(exc.exception.code, 2)

    def test_detector_alert_uses_status_codes_and_preserves_partial_failure(self):
        with tempfile.TemporaryDirectory() as directory:
            file = Path(directory) / "status.json"
            self.assertTrue(monitor.detector_checks(file)[""])
            file.write_text(json.dumps({"state": "action_required", "checked": [
                {"year": 1447, "event": "eid_adha"}], "problems": [
                {"event": "eid_fitr", "year": 1447, "kind": "conflict", "message": "@someone"},
                {"event": "ramadan_start", "year": 1447, "kind": "overdue", "message": ""},
            ]}), encoding="utf-8")
            checks = monitor.detector_checks(file)
            self.assertIn("disagree", checks["Eid al-Fitr 1447"][0])
            self.assertIn("overdue", checks["Ramadan 1447"][0])
            self.assertEqual(checks["Eid al-Adha 1447"], [])
            self.assertNotIn("@someone", str(checks))
            # A healthy run outside a watch must leave a previous overdue Eid issue open.
            file.write_text('{"state":"ok","checked":[],"problems":[]}', encoding="utf-8")
            self.assertEqual(monitor.detector_checks(file), {"": []})
            file.write_text(json.dumps({"state": "action_required", "checked": [], "problems": [
                {"event": "auto", "year": None, "kind": "validation_error"},
            ]}), encoding="utf-8")
            self.assertEqual(monitor.detector_checks(file), {"": ["Date validation failed."]})


if __name__ == "__main__":
    unittest.main()
