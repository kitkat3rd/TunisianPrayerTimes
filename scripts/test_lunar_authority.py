"""Replay the Tunisian Mufti's 1447 decisions using short excerpts from the original publishers."""
import dataclasses
import datetime as dt
import json
from pathlib import Path
import unittest

import detect_tunisian_lunar_dates as lunar


FIXTURE = Path(__file__).resolve().parents[1] / "test-data/islamic-calendar/sources/tunisia-1447.json"


class AnnouncementReplayTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.sources = json.loads(FIXTURE.read_text(encoding="utf-8"))

    def original(self, key):
        record = self.sources[key]
        source = lunar.classify_source(record["url"], "")
        return lunar.ArticleCandidate(
            id=key, source_name=source.name, source_domain=source.domain, source_tier=source.tier,
            provider="meteo_direct" if key.startswith("inm_") else "publisher_article",
            title=record.get("title", ""), url=record["url"], published=record["published"], snippet="",
            source_text="\n".join(part for part in (record.get("title"), record["excerpt"]) if part),
            statement_date=record.get("statement_date"),
        )

    def assess(self, event, candidates):
        return lunar.assess_announcements(lunar.EVENTS[event], 1447, candidates)

    def assert_decision(self, event, candidates, expected):
        decision = self.assess(event, candidates)
        self.assertTrue(decision["accepted"], decision)
        self.assertFalse(decision["conflict"], decision)
        self.assertEqual(expected, decision["selected_date"])

    def test_forecast_and_even_tap_forecast_leave_adha_unconfirmed(self):
        decision = self.assess("eid_adha", [self.original("inm_adha"), self.original("tap_forecast")])
        self.assertFalse(decision["accepted"], decision)
        self.assertFalse(decision["conflict"], decision)

    def test_actual_state_news_decision_takes_precedence_over_visibility_report(self):
        sources = [self.original(key) for key in ("tap_adha", "inm_adha", "tap_forecast")]
        for ordered in (sources, list(reversed(sources))):
            with self.subTest(order=[item.id for item in ordered]):
                self.assert_decision("eid_adha", ordered, "2026-05-27")

    def test_two_independent_reports_of_first_of_dhul_hijja(self):
        arabic = self.original("tuniscope_adha")
        french = self.original("businessnews_adha")
        for single in (arabic, french):
            self.assertFalse(self.assess("eid_adha", [single])["accepted"])
        self.assert_decision("eid_adha", [arabic, french, self.original("inm_adha")], "2026-05-27")

    def test_same_wire_origin_cannot_supply_two_confirmations(self):
        # Synthetic syndication metadata on two real articles simulates two outlets
        # summarising a common wire, even when their headlines and wording differ.
        sources = [dataclasses.replace(self.original(key), origin_domain="shared-wire.example")
                   for key in ("businessnews_adha", "tuniscope_adha")]
        decision = self.assess("eid_adha", sources)
        self.assertFalse(decision["accepted"], decision)
        self.assertFalse(decision["conflict"], decision)

    def test_foreign_decision_does_not_conflict_with_tunisian_non_sighting(self):
        foreign = self.original("businessnews_foreign")
        decision = self.assess("ramadan_start", [foreign])
        self.assertFalse(decision["accepted"], decision)
        self.assertFalse(decision["conflict"], decision)
        self.assert_decision("ramadan_start", [foreign, self.original("tap_ramadan")], "2026-02-19")

    def test_foreign_mufti_office_in_a_tunisian_outlet(self):
        # Synthetic counterexamples exercise the wording of the office title in two languages.
        examples = (
            "Le mufti de la République du Kosovo a annoncé que le premier jour du Ramadan sera le 18 février 2026.",
            "أعلن مفتي الجمهورية الشيشانية أن غرة شهر رمضان يوم 18 فيفري 2026.",
        )
        for text in examples:
            with self.subTest(text=text):
                foreign = dataclasses.replace(self.original("tap_ramadan"), id="foreign", title="", source_text=text)
                decision = self.assess("ramadan_start", [foreign])
                self.assertFalse(decision["accepted"], decision)
                self.assert_decision("ramadan_start", [foreign, self.original("tap_ramadan")], "2026-02-19")

    def test_relative_day_survives_publication_after_midnight(self):
        # Simulate a later edition posting the same dated statement after midnight.
        # Only its publication day changes. The Mufti's Tuesday statement stays fixed.
        after_midnight = dataclasses.replace(self.original("tap_ramadan"), published="2026-02-18")
        self.assert_decision("ramadan_start", [after_midnight], "2026-02-19")
        undated = dataclasses.replace(after_midnight, statement_date=None)
        decision = self.assess("ramadan_start", [undated])
        self.assertFalse(decision["accepted"], decision)

    def test_replay_only_uses_reports_available_on_the_day_being_checked(self):
        article = self.original("tap_adha")
        event = lunar.EVENTS["eid_adha"]
        self.assertFalse(lunar.assess_announcements(event, 1447, [article], as_of=dt.date(2026, 5, 15))["accepted"])
        self.assertTrue(lunar.assess_announcements(event, 1447, [article], as_of=dt.date(2026, 5, 16))["accepted"])

    def test_unverified_feed_metadata_cannot_confirm_an_event(self):
        original = self.original("tap_adha")
        feed = dataclasses.replace(original, provider="google_news", snippet=original.source_text, source_text="")
        self.assertFalse(self.assess("eid_adha", [feed])["accepted"])

    def test_republished_archived_decision_does_not_inherit_the_current_year(self):
        # Synthetic retrospective. The original statement names a day and month only.
        title = "Archives Ramadan 1446"
        quote = "Le mufti de la République tunisienne a annoncé que le premier jour du Ramadan sera le 18 février."
        article = dataclasses.replace(self.original("tap_ramadan"), title=title, source_text=f"{title}\n{quote}",
                                      published="2026-02-18", statement_date=None)
        decision = self.assess("ramadan_start", [article])
        self.assertFalse(decision["accepted"], decision)


if __name__ == "__main__":
    unittest.main()
