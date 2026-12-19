"""Offline regressions for source failures and publishing coherent official dates."""
import contextlib
import datetime as dt
import http.client
import io
import json
from pathlib import Path
import tempfile
import unittest
from types import SimpleNamespace
from unittest.mock import patch

import detect_tunisian_lunar_dates as detector


class OfficialDateWriteTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.path = detector.official_dates_path(self.root, 1447)
        self.path.parent.mkdir(parents=True)
        self.record = {
            "hijriYear": 1447, "ramadanStart": "2026-02-19", "eidFitrDate": None,
            "eidAdhaDate": None, "lastUpdated": "2026-02-18T20:00:00Z",
        }
        self.save()

    def save(self):
        self.path.write_text(json.dumps(self.record), encoding="utf-8")

    def write_fitr(self, date, dry_run=False):
        return detector.update_override_file(self.root, detector.EVENTS["eid_fitr"], 1447, date, dry_run)

    def test_29_and_30_day_ramadan_are_publishable(self):
        for day in ("2026-03-20", "2026-03-21"):
            with self.subTest(day=day):
                self.save()
                self.assertTrue(self.write_fitr(day))
                self.assertEqual(json.loads(self.path.read_text())["eidFitrDate"], day)

    def test_28_and_31_day_ramadan_do_not_modify_file(self):
        before = self.path.read_bytes()
        for day in ("2026-03-19", "2026-03-22"):
            for dry_run in (True, False):
                with self.subTest(day=day, dry_run=dry_run):
                    with self.assertRaisesRegex(ValueError, "29 or 30"):
                        self.write_fitr(day, dry_run)
                    self.assertEqual(self.path.read_bytes(), before)

    def test_adha_must_fit_known_shawwal_start(self):
        self.record["eidFitrDate"] = "2026-03-20"
        self.save()
        before = self.path.read_bytes()
        with self.assertRaisesRegex(ValueError, "29 or 30"):
            detector.update_override_file(self.root, detector.EVENTS["eid_adha"], 1447, "2026-05-30", False)
        self.assertEqual(self.path.read_bytes(), before)

    def test_partial_updates_retain_event_freshness(self):
        self.write_fitr("2026-03-20")
        first = json.loads(self.path.read_text())
        detector.update_override_file(self.root, detector.EVENTS["eid_adha"], 1447, "2026-05-27", False)
        result = json.loads(self.path.read_text())
        self.assertEqual(result["ramadanStartUpdated"], self.record["lastUpdated"])
        self.assertEqual(result["eidFitrUpdated"], first["eidFitrUpdated"])
        self.assertIsNotNone(result["eidAdhaUpdated"])

    def test_explicit_unknown_provenance_is_retained(self):
        self.record["ramadanStartUpdated"] = None
        self.save()
        self.write_fitr("2026-03-20")
        self.assertIsNone(json.loads(self.path.read_text())["ramadanStartUpdated"])

    def test_existing_announced_date_is_never_replaced(self):
        self.write_fitr("2026-03-20")
        before = self.path.read_bytes()
        self.assertFalse(self.write_fitr("2026-03-20"))
        with self.assertRaisesRegex(ValueError, "refusing to overwrite"):
            self.write_fitr("2026-03-21")
        self.assertEqual(self.path.read_bytes(), before)

    def test_bad_record_fields_are_rejected_without_writing(self):
        for fields in ({"hijriYear": None}, {"hijriYear": "1447"}, {"ramadanStart": "2026-02-30"}):
            with self.subTest(fields=fields):
                candidate = {**self.record, **fields}
                with self.assertRaises(ValueError):
                    detector.validate_override_record(candidate, 1447)

    def test_cross_year_anchors_must_also_fit(self):
        # Last month of 1446 to Ramadan 1447 spans nine lunar months.
        previous = {"hijriYear": 1446, "eidAdhaDate": "2025-06-09"}
        detector.validate_override_record(previous, 1446)
        detector.official_dates_path(self.root, 1446).write_text(json.dumps(previous))
        self.record["ramadanStart"] = "2026-02-15"
        detector.validate_override_record(self.record, 1447)
        self.save()
        before = self.path.read_bytes()
        with self.assertRaisesRegex(ValueError, "29 or 30"):
            self.write_fitr("2026-03-17")
        self.assertEqual(self.path.read_bytes(), before)


class SourceFailureTests(unittest.TestCase):
    def test_search_timeout_and_disconnect_fall_through_to_next_source(self):
        url = "https://diwanalifta.pm.gov.tn/ar/article/eid"
        rss = f"<rss><channel><item><title>Tunisia Eid Fitr announced</title><link>{url}</link></item></channel></rss>"
        page = "<article><h1>Tunisia Eid Fitr announced</h1><p>The Mufti announced the Eid date.</p></article>"
        direct = SimpleNamespace(urls=[], successful_providers=set(), failed_providers=set())
        for error in (TimeoutError("timeout"), http.client.RemoteDisconnected("closed")):
            with self.subTest(error=type(error).__name__):
                with patch.object(detector, "discover_direct_articles", return_value=direct), \
                     patch.object(detector, "collect_meteo_direct_candidates", return_value=[]), \
                     patch.object(detector, "search_feed_urls", return_value=[("one", "https://one"), ("two", "https://two")]), \
                     patch.object(detector, "fetch_text", side_effect=[error, rss, page]), contextlib.redirect_stderr(io.StringIO()):
                    result = detector.collect_candidates(detector.EVENTS["eid_fitr"], 1447, dt.date(2026, 3, 19), 36, False)
                self.assertEqual(len(result), 1)
                self.assertEqual(result[0].source_domain, "diwanalifta.pm.gov.tn")
                self.assertEqual(result.successful_providers, {"two"})
                self.assertEqual(result.failed_providers, {"one"})

    def test_publisher_body_not_search_preview_supplies_the_evidence_and_date(self):
        url = "https://www.lapresse.tn/story"
        rss = f"""<rss><channel><item><title>Mufti: Tunisia Eid al-Adha is 27 May</title>
            <description>Fabricated search summary</description><source url="https://www.tap.info.tn">TAP</source>
            <pubDate>Tue, 19 May 2026 23:35:00 GMT</pubDate><link>{url}</link></item></channel></rss>"""
        page = """<html><head><meta property="article:published_time" content="2026-05-16T20:35:00+01:00"></head>
            <body><article><h1>Eid al-Adha en Tunisie</h1><p>Tunis, 16 mai (TAP) -- Le mufti
            annonce le mercredi 27 mai.</p></article></body></html>"""
        direct = SimpleNamespace(urls=[], successful_providers=set(), failed_providers=set())
        with patch.object(detector, "discover_direct_articles", return_value=direct), \
             patch.object(detector, "collect_meteo_direct_candidates", return_value=[]), \
             patch.object(detector, "search_feed_urls", return_value=[("bing_news", "https://index")]), \
             patch.object(detector, "fetch_text", side_effect=[rss, page]) as fetch:
            items = detector.collect_candidates(detector.EVENTS["eid_adha"], 1447, dt.date(2026, 5, 17), 8, False)
        self.assertEqual(fetch.call_count, 2)
        self.assertEqual(len(items), 1)
        self.assertEqual(items[0].source_domain, "lapresse.tn")
        self.assertEqual(items[0].origin_domain, "tap.info.tn")
        self.assertEqual(items[0].published, "2026-05-16")
        self.assertIsNone(items[0].statement_date)
        self.assertNotIn("Fabricated", items[0].source_text)

    def test_empty_healthy_feed_differs_from_unreadable_articles_and_invalid_feeds(self):
        direct = SimpleNamespace(urls=[], successful_providers={"meteo.tn"}, failed_providers=set())
        url = "https://www.tap.info.tn/wanted"
        rss = f"<rss><channel><item><title>Eid Fitr en Tunisie</title><link>{url}</link></item></channel></rss>"
        with patch.object(detector, "discover_direct_articles", return_value=direct), \
             patch.object(detector, "collect_meteo_direct_candidates", return_value=[]), \
             patch.object(detector, "search_feed_urls", return_value=[
                 ("empty", "https://healthy"), ("broken", "https://broken"), ("blocked", "https://blocked")]), \
             patch.object(detector, "fetch_text", side_effect=[
                 "<rss><channel/></rss>", "<html><body>blocked</body></html>", rss, TimeoutError()]), \
             contextlib.redirect_stderr(io.StringIO()):
            items = detector.collect_candidates(detector.EVENTS["eid_fitr"], 1447, dt.date(2026, 3, 19), 8, False)
        self.assertEqual(items, [])
        self.assertEqual(items.successful_providers, {"empty"})
        self.assertEqual(items.failed_providers, {"broken", "blocked"})

    def test_bing_wrapper_can_only_retrieve_the_actual_supported_publisher(self):
        public = "https://www.bing.com/news/apiclick.aspx?url=https%3A%2F%2Fwww.tap.info.tn%2Ffr%2Fstory"
        with patch.object(detector, "fetch_text", return_value="<article><h1>Eid</h1><p>The Mufti announces Eid.</p></article>") as fetch:
            self.assertEqual(detector.indexed_article(public).source_domain, "tap.info.tn")
            fetch.assert_called_once_with("https://www.tap.info.tn/fr/story")
        for url in ("https://www.bing.com/news/apiclick.aspx?url=http://127.0.0.1/private",
                    "https://fake.tap.info.tn/private", "https://www.tap.info.tn:8443/private",
                    "https://www.tap.info.tn@example.com/private", "http://www.tap.info.tn/story"):
            with self.subTest(url=url), patch.object(detector, "fetch_text", side_effect=AssertionError("unexpected fetch")):
                self.assertIsNone(detector.indexed_article(url))

    def test_direct_issuer_statement_date_is_its_own_publication_day_in_tunis(self):
        page = """<html><head><meta property="article:published_time" content="2026-03-19T23:05:00Z"></head>
            <body><article><h1>بلاغ</h1><p>غدا أول أيام عيد الفطر.</p></article></body></html>"""
        article = detector.publisher_article("https://diwanalifta.pm.gov.tn/ar/article/eid", fetch=lambda _: page)
        self.assertEqual(article.statement_date, "2026-03-20")
        self.assertEqual(detector.parse_feed_date("Thu, 19 Mar 2026 23:05:00 GMT"), "2026-03-20")

    def test_meteo_list_timeout_preserves_known_direct_urls(self):
        with patch.object(detector, "fetch_text", side_effect=TimeoutError("timeout")), contextlib.redirect_stderr(io.StringIO()):
            urls = detector.meteo_direct_urls(detector.EVENTS["eid_fitr"], 1447)
        self.assertIn("https://www.meteo.tn/ar/shaouel-moon-crescent-1447", urls)

    def test_meteo_page_timeout_continues_to_other_pages(self):
        with patch.object(detector, "meteo_direct_urls", return_value=["https://www.meteo.tn/one", "https://www.meteo.tn/two"]), \
             patch.object(detector, "fetch_text", side_effect=[TimeoutError("timeout"), "<article><h1>1447 شوال</h1><p>المعطيات الفلكية الخاصة بهلال شوال</p></article>"]) as fetch, \
             contextlib.redirect_stderr(io.StringIO()):
            candidates = detector.collect_meteo_direct_candidates(detector.EVENTS["eid_fitr"], 1447)
        self.assertEqual(fetch.call_count, 2)
        self.assertEqual(len(candidates), 1)


class EventIsolationTests(unittest.TestCase):
    class Collection(list):
        def __init__(self, healthy):
            super().__init__()
            self.successful_providers = {"TAP"} if healthy else set()

    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.status = self.root / "status.json"
        self.report = self.root / "report.md"

    def check(self, day, targets, collections, assessments=None):
        args = SimpleNamespace(repo_root=str(self.root), today=day, event="auto", skip_network=False,
                               max_candidates=36, use_gdelt=False, dry_run=False, pr_body=str(self.report),
                               status_file=str(self.status))
        known = [(detector.EVENTS[key], 1447) for key in targets]
        with patch.object(detector, "parse_args", return_value=args), \
             patch.object(detector, "target_events_for", return_value=known), \
             patch.object(detector, "collect_candidates", side_effect=collections), \
             patch.object(detector, "os", SimpleNamespace(environ={})), contextlib.redirect_stdout(io.StringIO()):
            if assessments is None:
                code = detector.main()
            else:
                with patch.object(detector, "assess_announcements", side_effect=assessments):
                    code = detector.main()
        status = json.loads(self.status.read_text(encoding="utf-8"))
        self.assertEqual("action_required" if code else "ok", status["state"])
        return [problem["kind"] for problem in status["problems"]]

    def test_unavailable_sources_and_quiet_night_have_different_outcomes(self):
        self.assertEqual(self.check("2026-05-15", ["eid_adha"], [self.Collection(False)]), ["sources_unavailable"])
        self.assertEqual(self.check("2026-05-15", ["eid_adha"], [self.Collection(True)]), [])

    def test_announcement_is_overdue_at_dhul_hijja_start_not_at_eid(self):
        self.assertEqual(self.check("2026-05-19", ["eid_adha"], [self.Collection(True)]), ["overdue"])
        self.assertFalse(detector.official_dates_path(self.root, 1447).exists())

    def test_one_conflict_alert_does_not_discard_a_second_valid_proposal(self):
        conflict = {"accepted": False, "conflict": True, "selected_date": None, "reason": "Different dates.",
                    "rejection_reason": "Different dates.", "evidence": []}
        accepted = {"accepted": True, "conflict": False, "selected_date": "2026-05-27",
                    "reason": "The source records Tunisia's decision.", "evidence": []}
        self.assertEqual(self.check("2026-05-17", ["eid_fitr", "eid_adha"], [self.Collection(True)] * 2,
                                    [conflict, accepted]), ["conflict"])
        record = json.loads(detector.official_dates_path(self.root, 1447).read_text(encoding="utf-8"))
        self.assertIsNone(record["eidFitrDate"])
        self.assertEqual(record["eidAdhaDate"], "2026-05-27")

    def test_published_date_disagreement_is_flagged_and_preserved(self):
        detector.update_override_file(self.root, detector.EVENTS["eid_adha"], 1447, "2026-05-27", False)
        path = detector.official_dates_path(self.root, 1447)
        before = path.read_bytes()
        accepted = {"accepted": True, "conflict": False, "selected_date": "2026-05-28",
                    "reason": "Different final decision.", "evidence": []}
        self.assertEqual(self.check("2026-05-26", ["eid_adha"], [self.Collection(True)], [accepted]), ["conflict"])
        self.assertEqual(before, path.read_bytes())

    def test_a_withdrawn_date_cannot_be_reinstated_by_an_old_press_report(self):
        path = detector.official_dates_path(self.root, 1447)
        path.parent.mkdir(parents=True)
        before = {"hijriYear": 1447, "revision": 3, "eidAdhaDate": None, "eidAdhaUpdated": "2026-05-17T20:00:00Z"}
        path.write_text(json.dumps(before), encoding="utf-8")
        accepted = {"accepted": True, "conflict": False, "selected_date": "2026-05-27",
                    "reason": "The source reported a decision.", "evidence": []}
        self.assertEqual(self.check("2026-05-18", ["eid_adha"], [self.Collection(True)], [accepted]), ["conflict"])
        self.assertEqual(before, json.loads(path.read_text(encoding="utf-8")))
        with self.assertRaisesRegex(ValueError, "withdrawn"):
            detector.update_override_file(self.root, detector.EVENTS["eid_adha"], 1447, "2026-05-27", False)

    def test_shared_windows_preserve_correction_checks_on_following_day(self):
        detector.update_override_file(self.root, detector.EVENTS["eid_fitr"], 1447, "2026-03-20", False)
        for day, expected in ((dt.date(2026, 3, 21), True), (dt.date(2026, 3, 22), False)):
            active = detector.target_events_for(day, "auto", self.root)
            self.assertEqual((detector.EVENTS["eid_fitr"], 1447) in active, expected)


if __name__ == "__main__":
    unittest.main()
