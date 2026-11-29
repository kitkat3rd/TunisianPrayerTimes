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

import detect_tunisian_lunar_dates as detector


SCRIPT = Path(__file__).with_name("manual_lunar_date.py")
STATEMENT = "https://diwanalifta.pm.gov.tn/ar/article/test-decision"
REPORT = "https://tap.info.tn/test/1447-report"
SUFFIX = {"ramadan_start": "le premier jour de Ramadan", "eid_fitr": "l’Aïd el-Fitr",
          "eid_adha": "l’Aïd al-Adha", "dhul_hijja_start": "le premier jour de Dhou al-Hijja"}


def decision(event, date):
    return f"Le Mufti de la République tunisienne a annoncé que {SUFFIX[event]} en Tunisie sera le {date}."


class ManualAnnouncementTests(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.year_file = self.root / "data/official-islamic-dates/1447.json"
        self.body = self.root / "review.md"

    def run_command(self, event, operation, date=None, *, year="1447", source=STATEMENT,
                    second_source=None, success=True, mode="reviewed-excerpts", quote=None,
                    second_quote=None, statement_date="2026-05-16", reason=None, withdrawal_basis="entry-error"):
        args = [str(SCRIPT), "--repo-root", str(self.root), "--body-file", str(self.body),
                "--year", year, "--event", event, "--operation", operation, "--evidence-mode", mode]
        if operation == "withdraw" and withdrawal_basis:
            args += ["--withdrawal-basis", withdrawal_basis]
        if mode != "read-links":
            if quote is None:
                if operation == "withdraw" and withdrawal_basis == "entry-error":
                    quote = f"Prévision astronomique pour {SUFFIX[event]} en Tunisie en {year}, le {date}."
                else:
                    quote = decision(event, date)
            if second_source and second_quote is None:
                second_quote = quote
        else:
            statement_date = None
        for flag, value in (("--date", date), ("--source", source), ("--second-source", second_source),
                            ("--quote", quote), ("--second-quote", second_quote),
                            ("--statement-date", statement_date), ("--reason", reason)):
            if value is not None:
                args += [flag, value]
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
        self.assertEqual(record["revision"], 1)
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
        self.assertEqual(self.record()["revision"], 2)
        self.assertEqual(self.record()["eidFitrDate"], "2026-03-20")
        review = self.body.read_text(encoding="utf-8")
        for detail in ("2026-03-21", "2026-03-20", STATEMENT):
            self.assertIn(detail, review)
        corrected = self.year_file.read_bytes()
        self.run_command("eid_fitr", "correct", "2026-03-20")
        self.assertEqual(self.year_file.read_bytes(), corrected)
        self.run_command("eid_fitr", "withdraw", "2026-03-21", reason="Published in error.", success=False)
        self.assertEqual(self.year_file.read_bytes(), corrected)
        self.run_command("eid_fitr", "withdraw", "2026-03-20", reason="The submitted item was a rehearsal.")
        record = self.record()
        self.assertEqual(record["revision"], 3)
        self.assertIsNone(record["eidFitrDate"])
        self.assertIsNotNone(record["eidFitrUpdated"])
        self.assertIn("2026-03-20", self.body.read_text(encoding="utf-8"))
        withdrawn = self.year_file.read_bytes()
        self.run_command("eid_fitr", "withdraw", "2026-03-20", reason="The submitted item was a rehearsal.")
        self.assertEqual(self.year_file.read_bytes(), withdrawn)

    def test_withdraw_of_unpublished_year_does_not_create_date_file(self):
        self.run_command("eid_adha", "withdraw", "2026-05-27", reason="The withdrawn item was a rehearsal.")
        self.assertFalse(self.year_file.exists())

    def test_date_checked_on_withdrawal_uses_the_entered_month_start(self):
        self.run_command("eid_adha", "announce", "2026-05-27")
        before = self.year_file.read_bytes()
        self.run_command("dhul_hijja_start", "withdraw", "2026-05-17", reason="Published in error.", success=False)
        self.assertEqual(self.year_file.read_bytes(), before)
        self.run_command("dhul_hijja_start", "withdraw", "2026-05-18", reason="Published in error.")
        self.assertIsNone(self.record()["eidAdhaDate"])
        after = self.year_file.read_bytes()
        self.run_command("dhul_hijja_start", "withdraw", "2026-05-18", reason="Published in error.")
        self.assertEqual(self.year_file.read_bytes(), after)

    def test_new_year_must_also_fit_known_months_of_previous_year(self):
        previous = self.year_file.with_name("1446.json")
        previous.parent.mkdir(parents=True)
        previous.write_text(json.dumps({"hijriYear": 1446, "eidAdhaDate": "2025-06-09"}), encoding="utf-8")
        before = previous.read_bytes()
        self.run_command("ramadan_start", "announce", "2026-02-15", success=False)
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

    def test_fetched_tap_report_grounds_both_dates_and_quotes_the_original(self):
        url = REPORT
        passage = decision("dhul_hijja_start", "2026-05-18")
        article = detector.ArticleCandidate(id="", source_name="TAP", source_domain="tap.info.tn",
                                           source_tier="state_news", provider="publisher_article", title="",
                                           url=url, published="2026-05-16", snippet="", source_text=passage)
        with patch.object(detector, "publisher_article", return_value=article) as fetch:
            self.run_command("eid_adha", "announce", "2026-05-27", source=url, mode="read-links")
            fetch.assert_called_once_with(url)
            self.run_command("eid_adha", "correct", "2026-05-26", source=url, mode="read-links", success=False)
            self.run_command("eid_adha", "withdraw", "2026-05-27", source=url, mode="read-links",
                             quote="These words are absent from the source.", reason="Published in error.", success=False)
        self.assertEqual(self.record()["eidAdhaDate"], "2026-05-27")
        self.assertIn("2026-05-18", self.body.read_text(encoding="utf-8"))

    def test_a_forecast_is_insufficient_even_on_the_institute_website(self):
        forecast = "Selon les calculs astronomiques, le premier jour de Ramadan serait le 19 février 2026."
        meteo = "https://www.meteo.tn/ar/test-evidence"
        self.run_command("ramadan_start", "announce", "2026-02-19", source=meteo, quote=forecast, success=False)
        self.assertFalse(self.year_file.exists())
        self.run_command("ramadan_start", "announce", "2026-02-19", source=meteo,
                         quote="Le Mufti de la République tunisienne annonce que le premier jour de Ramadan est le 19 février 2026.")

    def test_independent_reports_are_required_for_secondary_publishers(self):
        a = "https://www.webdo.tn/fr/test"
        b = "https://www.tuniscope.com/article/test"
        self.run_command("eid_adha", "announce", "2026-05-27", source=a, success=False)
        self.run_command("eid_adha", "announce", "2026-05-27", source=a, second_source=b, success=False)
        self.run_command("eid_adha", "announce", "2026-05-27", source=a, second_source=b,
                         quote=decision("eid_adha", "2026-05-27") + "\nTAP",
                         second_quote="En Tunisie, le Mufti déclare le 27 mai 2026 jour de l’Aïd al-Adha.\nTAP",
                         success=False)
        self.run_command("eid_adha", "announce", "2026-05-27", source=a, second_source=b,
                         second_quote="En Tunisie, le Mufti déclare le 27 mai 2026 jour de l’Aïd al-Adha.")

    def test_reviewed_broadcast_requires_the_original_broadcaster_and_date(self):
        source = "https://www.tunisiatv.tn/ar/test-recording"
        words = "غرة شهر رمضان في تونس يوم الخميس 19 فيفري 2026."
        self.run_command("ramadan_start", "announce", "2026-02-19", source=source, mode="mufti-broadcast",
                         quote=words, statement_date=None, success=False)
        self.run_command("ramadan_start", "announce", "2026-02-19", source=REPORT, mode="mufti-broadcast",
                         quote=words, statement_date="2026-02-17", success=False)
        self.run_command("ramadan_start", "announce", "2026-02-19", source=source, mode="mufti-broadcast",
                         quote=words, statement_date="2026-02-17")
        self.assertIn(words, self.body.read_text(encoding="utf-8"))

    def test_withdrawal_requires_a_published_date_evidence_and_reason(self):
        self.run_command("eid_adha", "announce", "2026-05-27")
        original = self.year_file.read_bytes()
        for date, quote, reason in (
            (None, "Original report", "The reviewed request used an estimate."),
            ("2026-05-27", "", "The reviewed request used an estimate."),
            ("2026-05-27", "Original report", ""),
        ):
            with self.subTest(date=date, quote=quote, reason=reason):
                self.run_command("eid_adha", "withdraw", date, quote=quote, reason=reason, success=False)
        self.assertEqual(self.year_file.read_bytes(), original)

    def test_withdrawal_of_a_publication_error_can_cite_the_original_merged_review(self):
        url = "https://github.com/kitkat3rd/TunisianPrayerTimes/pull/20"
        self.run_command("eid_adha", "announce", "2026-05-27")
        pr = {"number": 20, "merged_at": "2026-05-17T00:00:00Z", "title": "Review Eid al-Adha for Hijri year 1447",
              "body": "The submitted value for Eid al-Adha was 2026-05-27."}
        files = [{"filename": "data/official-islamic-dates/1447.json", "patch": '+  "eidAdhaDate": "2026-05-27",'}]
        def api(data):
            return io.BytesIO(json.dumps(data).encode())
        with patch("urllib.request.urlopen", side_effect=[api(pr), api([]), api(pr), api(files)]) as lookup:
            self.run_command("eid_adha", "withdraw", "2026-05-27", mode="read-links", source=url,
                             reason="The comment mentioned Eid.", success=False)
            self.run_command("eid_adha", "withdraw", "2026-05-27", mode="read-links", source=url,
                             reason="The rehearsal used an unverified date.")
        self.assertIn("/repos/kitkat3rd/TunisianPrayerTimes/pulls/20/files", lookup.call_args.args[0].full_url)
        self.assertIsNone(self.record()["eidAdhaDate"])
        body = self.body.read_text(encoding="utf-8")
        self.assertIn(url, body)
        self.assertIn("error in our published entry", body)

    def test_a_tunisian_football_article_cannot_withdraw_eid(self):
        self.run_command("eid_adha", "announce", "2026-05-27")
        before = self.year_file.read_bytes()
        for words in ("Les supporters ont fêté la victoire à l’occasion de l’Aïd al-Adha 1447.",
                      decision("eid_adha", "2026-05-27")):
            self.run_command("eid_adha", "withdraw", "2026-05-27", source="https://www.tuniscope.com/test",
                             quote=words, reason="An error occurred in the submitted date.", success=False)
        self.assertEqual(self.year_file.read_bytes(), before)

    def test_claimed_mufti_retraction_requires_explicit_official_wording(self):
        self.run_command("eid_fitr", "announce", "2026-03-20")
        self.run_command("eid_fitr", "withdraw", "2026-03-20", source=REPORT,
                         quote=decision("eid_fitr", "2026-03-20"), reason="The decision was retracted.",
                         withdrawal_basis="mufti-retraction", success=False)
        self.run_command("eid_fitr", "withdraw", "2026-03-20", source=REPORT,
                         quote="Le Mufti de la République tunisienne a retiré son communiqué "
                               "fixant l’Aïd el-Fitr en Tunisie au 20 mars 2026.",
                         reason="The Mufti withdrew his original statement.", withdrawal_basis="mufti-retraction")
        self.assertIsNone(self.record()["eidFitrDate"])

    def test_outage_requires_an_explicitly_reviewed_transcript(self):
        with patch.object(detector, "publisher_article", side_effect=OSError("offline")):
            self.run_command("eid_adha", "announce", "2026-05-27", mode="read-links", success=False)
            self.assertFalse(self.year_file.exists())
            self.run_command("eid_adha", "announce", "2026-05-27", mode="reviewed-excerpts")
        self.assertIn("submitter checked", self.body.read_text(encoding="utf-8"))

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
