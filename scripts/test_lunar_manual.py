"""Exercise the maintainer's manual announcement command without network access."""
import contextlib
import datetime as dt
import io
import json
from pathlib import Path
import runpy
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch


SCRIPT = Path(__file__).with_name("manual_lunar_date.py")
STATEMENT = "https://mufti.tn/test/1447-statement"
REPORT = "https://tap.info.tn/test/1447-report"


class ManualAnnouncementTests(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.year_file = self.root / "data/official-islamic-dates/1447.json"
        self.body = self.root / "review.md"

    def run_command(self, event, operation, date=None, *, year="1447", source=STATEMENT,
                    second_source=None, success=True):
        args = [str(SCRIPT), "--repo-root", str(self.root), "--body-file", str(self.body),
                "--year", year, "--event", event, "--operation", operation]
        if date is not None:
            args += ["--date", date]
        if source is not None:
            args += ["--source", source]
        if second_source is not None:
            args += ["--second-source", second_source]
        output = io.StringIO()
        with (patch.object(sys, "argv", args),
              patch("socket.getaddrinfo", side_effect=AssertionError("unexpected DNS lookup")),
              patch("socket.socket.connect", side_effect=AssertionError("unexpected network connection")),
              contextlib.redirect_stdout(output), contextlib.redirect_stderr(output)):
            try:
                runpy.run_path(str(SCRIPT), run_name="__main__")
                code = 0
            except SystemExit as exc:
                code = exc.code or 0
        self.assertEqual(code == 0, success, output.getvalue())

    def record(self):
        return json.loads(self.year_file.read_text(encoding="utf-8"))

    def test_first_of_dhul_hijja_records_eid_and_shows_both_dates_for_review(self):
        self.run_command("dhul_hijja_start", "announce", "2026-05-18", second_source=REPORT)
        record = self.record()
        self.assertEqual(record["hijriYear"], 1447)
        self.assertEqual(record["eidAdhaDate"], "2026-05-27")
        self.assertIsNone(record.get("ramadanStart"))
        self.assertIsNone(record.get("eidFitrDate"))
        review = self.body.read_text(encoding="utf-8")
        for detail in ("1447", "2026-05-18", "2026-05-27", STATEMENT, REPORT):
            self.assertIn(detail, review)

    def test_review_can_include_a_previously_unpublished_year(self):
        # The workflow uses Git's status to decide whether to open a review.
        subprocess.run(["git", "init", "--quiet", str(self.root)], check=True)
        (self.root / ".gitignore").write_bytes((SCRIPT.parent.parent / ".gitignore").read_bytes())
        self.run_command("ramadan_start", "announce", "2027-02-08", year="1448")
        record = "data/official-islamic-dates/1448.json"
        status = subprocess.check_output(
            ["git", "-C", str(self.root), "status", "--porcelain", "--", record], text=True,
        )
        self.assertEqual(status.strip(), f"?? {record}")

    def test_direct_eid_date_is_not_shifted_and_repeat_is_a_no_op(self):
        self.run_command("eid_adha", "announce", "2026-05-27")
        self.assertEqual(self.record()["eidAdhaDate"], "2026-05-27")
        original = self.year_file.read_bytes()
        self.run_command("eid_adha", "announce", "2026-05-27")
        self.assertEqual(self.year_file.read_bytes(), original)
        self.run_command("dhul_hijja_start", "announce", "2026-05-18")
        self.assertEqual(self.year_file.read_bytes(), original)

    def test_correction_and_withdrawal_are_explicit_and_repeatable(self):
        self.run_command("eid_fitr", "correct", "2026-03-20", success=False)
        self.assertFalse(self.year_file.exists())
        self.run_command("eid_fitr", "announce", "2026-03-21")
        original = self.year_file.read_bytes()
        self.run_command("eid_fitr", "announce", "2026-03-20", success=False)
        self.assertEqual(self.year_file.read_bytes(), original)
        self.run_command("eid_fitr", "correct", "2026-03-20")
        self.assertEqual(self.record()["eidFitrDate"], "2026-03-20")
        review = self.body.read_text(encoding="utf-8")
        for detail in ("2026-03-21", "2026-03-20", STATEMENT):
            self.assertIn(detail, review)
        corrected = self.year_file.read_bytes()
        self.run_command("eid_fitr", "correct", "2026-03-20")
        self.assertEqual(self.year_file.read_bytes(), corrected)
        self.run_command("eid_fitr", "withdraw", "2026-03-21", success=False)
        self.assertEqual(self.year_file.read_bytes(), corrected)
        self.run_command("eid_fitr", "withdraw")
        record = self.record()
        self.assertIsNone(record["eidFitrDate"])
        self.assertIsNotNone(record["eidFitrUpdated"])
        self.assertIn("2026-03-20", self.body.read_text(encoding="utf-8"))
        withdrawn = self.year_file.read_bytes()
        self.run_command("eid_fitr", "withdraw")
        self.assertEqual(self.year_file.read_bytes(), withdrawn)

    def test_withdraw_of_unpublished_year_does_not_create_date_file(self):
        self.run_command("eid_adha", "withdraw")
        self.assertFalse(self.year_file.exists())

    def test_date_checked_on_withdrawal_uses_the_entered_month_start(self):
        self.run_command("eid_adha", "announce", "2026-05-27")
        before = self.year_file.read_bytes()
        self.run_command("dhul_hijja_start", "withdraw", "2026-05-17", success=False)
        self.assertEqual(self.year_file.read_bytes(), before)
        self.run_command("dhul_hijja_start", "withdraw", "2026-05-18")
        self.assertIsNone(self.record()["eidAdhaDate"])
        after = self.year_file.read_bytes()
        self.run_command("dhul_hijja_start", "withdraw", "2026-05-18")
        self.assertEqual(self.year_file.read_bytes(), after)

    def test_new_year_must_also_fit_known_months_of_previous_year(self):
        previous = self.year_file.with_name("1446.json")
        previous.parent.mkdir(parents=True)
        previous.write_text(json.dumps({"hijriYear": 1446, "eidAdhaDate": "2025-06-10"}), encoding="utf-8")
        before = previous.read_bytes()
        self.run_command("ramadan_start", "announce", "2026-02-13", success=False)
        self.assertFalse(self.year_file.exists())
        self.assertEqual(previous.read_bytes(), before)

    def test_adding_to_a_legacy_record_preserves_unrelated_event_freshness(self):
        stamp = "2026-02-18T20:00:00Z"
        self.year_file.parent.mkdir(parents=True)
        self.year_file.write_text(json.dumps({
            "hijriYear": 1447, "ramadanStart": "2026-02-19", "eidFitrDate": "2026-03-20",
            "eidFitrUpdated": None, "eidAdhaDate": None, "lastUpdated": stamp,
        }), encoding="utf-8")
        self.run_command("eid_adha", "announce", "2026-05-27")
        record = self.record()
        self.assertEqual(record["ramadanStart"], "2026-02-19")
        self.assertEqual(record["ramadanStartUpdated"], stamp)
        self.assertEqual(record["eidFitrDate"], "2026-03-20")
        self.assertIsNone(record["eidFitrUpdated"])
        self.assertEqual(record["eidAdhaUpdated"], record["lastUpdated"])
        self.assertIsNotNone(dt.datetime.fromisoformat(record["eidAdhaUpdated"].replace("Z", "+00:00")).tzinfo)

    def test_invalid_inputs_leave_existing_records_intact(self):
        self.run_command("ramadan_start", "announce", "2026-02-19")
        original = self.year_file.read_bytes()
        for date, options in (
            ("2026-03-19", {}),  # A 28-day Ramadan.
            ("2026-03-22", {}),  # A 31-day Ramadan.
            ("2026-02-30", {}),
            ("2025-03-20", {}),
            (None, {}),
            ("2026-03-20", {"year": "1000"}),
            ("2026-03-20", {"source": None}),
            ("2026-03-20", {"source": "file:///evidence"}),
            ("2026-03-20", {"second_source": STATEMENT}),
        ):
            with self.subTest(date=date, options=options):
                self.run_command("eid_fitr", "announce", date, **options, success=False)
                self.assertEqual(self.year_file.read_bytes(), original)
                self.assertEqual(list(self.year_file.parent.glob("*.json")), [self.year_file])


if __name__ == "__main__":
    unittest.main()
