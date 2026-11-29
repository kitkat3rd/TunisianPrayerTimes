"""Check which original sources can establish a Tunisian decision or a conflict."""
import dataclasses
import json
from pathlib import Path
import unittest

import detect_tunisian_lunar_dates as lunar


OFFICE = "diwanalifta.pm.gov.tn"
TAP = "tap.info.tn"
INM = "meteo.tn"
TV = "tunisiatv.tn"
ANNOUNCEMENT = "أعلن مفتي الجمهورية التونسية أن غرة رمضان يوم 19 فيفري 2026."
SECOND_ACCOUNT = "En Tunisie, le mufti de la République a confirmé que le Ramadan débutera le 19 février 2026."
FORECAST = "حسب الحسابات الفلكية فإن غرة رمضان يوم 18 فيفري 2026."


def article(domain, text, *, provider="publisher_article", **fields):
    url = f"https://{domain}/communique"
    source = lunar.classify_source(url, "")
    values = dict(id="a", source_name=source.name, source_domain=source.domain,
                  source_tier=source.tier, provider=provider, title="", url=url,
                  published=None, snippet="", source_text=text)
    return lunar.ArticleCandidate(**(values | fields))


def assess(*articles, allow_attested=False, event="ramadan_start", year=1447):
    return lunar.assess_announcements(lunar.EVENTS[event], year, list(articles), allow_attested=allow_attested)


class LunarValidationTests(unittest.TestCase):
    def test_out_of_window_decision_with_explicit_year_requires_review(self):
        text = "Le mufti de la République a confirmé que le Ramadan 1447 débutera le 25 février 2026."
        result = assess(article(TAP, text))
        self.assertFalse(result["accepted"])
        self.assertTrue(result["outside_window"], result)
        self.assertEqual(result["selected_date"], "2026-02-25")

    def assert_accepted(self, result, day="2026-02-19"):
        self.assertTrue(result["accepted"], result)
        self.assertEqual(day, result["selected_date"])
        self.assertFalse(result["conflict"], result)

    def assert_no_evidence(self, result):
        self.assertFalse(result["accepted"], result)
        self.assertIsNone(result["selected_date"], result)
        self.assertFalse(result["conflict"], result)
        self.assertEqual([], result["evidence"])

    def test_official_publication_preserves_original_spelling_in_evidence(self):
        text = "أَعْلَنَ مفتي الجمهورية التونسية أن غُرّة رمضان يوم ١٩ فيفري ٢٠٢٦."
        candidate = article(OFFICE, text)
        decision = assess(candidate)
        self.assert_accepted(decision)
        self.assertEqual(text, decision["evidence"][0]["quote"])
        self.assertEqual(candidate.url, decision["evidence"][0]["url"])

    def test_only_an_original_source_can_establish_attribution(self):
        for domain in (OFFICE, TAP, INM):
            with self.subTest(domain=domain):
                fabricated = article(domain, "موعد اجتماع لجنة الرصد.", title=ANNOUNCEMENT, snippet=ANNOUNCEMENT)
                self.assert_no_evidence(assess(fabricated))
        original = article(OFFICE, ANNOUNCEMENT)
        for provider in ("google_news", "bing_news", "gdelt", "meteo_direct_derived"):
            with self.subTest(provider=provider):
                self.assert_no_evidence(assess(dataclasses.replace(original, provider=provider)))
        self.assert_no_evidence(assess(dataclasses.replace(original, url="https://example.org/report")))

    def test_meteo_can_publish_an_explicit_decision_by_the_mufti(self):
        candidate = article(INM, ANNOUNCEMENT, provider="meteo_direct")
        self.assert_accepted(assess(candidate))
        for dubious in (FORECAST, "غرة رمضان يوم 19 فيفري 2026.",
                        "سيعلن مفتي الجمهورية التونسية أن غرة رمضان يوم 19 فيفري 2026."):
            with self.subTest(dubious=dubious):
                forecast = article(INM, dubious, provider="meteo_direct")
                self.assert_no_evidence(assess(forecast))
                decision = assess(article(TAP, ANNOUNCEMENT), forecast)
                self.assert_accepted(decision)
                self.assertEqual([TAP], [e["domain"] for e in decision["evidence"]])

    def test_incompatible_reported_decisions_need_review(self):
        a = article(OFFICE, ANNOUNCEMENT)
        b = article(TAP, ANNOUNCEMENT.replace("19 فيفري", "20 فيفري"))
        for ordered in ((a, b), (b, a)):
            decision = assess(*ordered)
            self.assertFalse(decision["accepted"])
            self.assertIsNone(decision["selected_date"])
            self.assertTrue(decision["conflict"], decision)
            self.assertEqual({"2026-02-19", "2026-02-20"}, {e["date"] for e in decision["evidence"]})

    def test_unrelated_cropped_negated_uncertain_or_stale_statements_do_not_count(self):
        cases = (
            "أعلن مفتي السعودية أن غرة رمضان يوم 19 فيفري 2026.",
            "أعلن مفتي الجمهورية التونسية عن اجتماع يوم 19 فيفري 2026 لدراسة غرة رمضان.",
            "لم يعلن مفتي الجمهورية التونسية أن غرة رمضان يوم 19 فيفري 2026.",
            "من المتوقع أن يعلن مفتي الجمهورية التونسية أن غرة رمضان يوم 19 فيفري 2026.",
            "أعلن مفتي الجمهورية التونسية أن غرة رمضان يوم 19 فيفري 2026 أو يوم 20 فيفري 2026.",
            "أعلنت الجمعية أن غرة رمضان يوم 19 فيفري 2026، في انتظار قرار مفتي الجمهورية التونسية.",
            "En attendant la décision du mufti de la République, un imam de Tunis a annoncé que le Ramadan débutera le 19 février 2026.",
            "بحسب مفتي الجمهورية التونسية، لم يصدر أي بلاغ يحدد غرة رمضان يوم 19 فيفري 2026.",
            "أعلن مفتي الجمهورية التونسية أن غرة رمضان 1446 ستكون يوم 19 فيفري 2026.",
            "أعلن مفتي الجمهورية التونسية أن غرة رمضان يوم 1 مارس 2025.",
            "أعلن مفتي الجمهورية التونسية أن عيد الفطر يوم 19 فيفري 2026.",
        )
        for document in cases:
            with self.subTest(document=document):
                self.assert_no_evidence(assess(article(TAP, document, snippet=ANNOUNCEMENT)))

    def test_publication_day_cannot_substitute_for_the_day_of_a_quoted_decision(self):
        text = "أعلن مفتي الجمهورية التونسية أن غدا أول أيام شهر رمضان."
        report = article(TAP, text, published="2026-02-19")
        self.assert_no_evidence(assess(report))
        self.assert_accepted(assess(dataclasses.replace(report, statement_date="2026-02-18")))

    def test_only_a_final_domestic_decision_for_this_year_can_conflict_with_eid(self):
        # The legitimate 27 May report is TAP's original 1447 headline. The other
        # articles are constructed to mention another date without announcing Eid.
        fixture = Path(__file__).resolve().parents[1] / "test-data/islamic-calendar/sources/tunisia-1447.json"
        tap = json.loads(fixture.read_text(encoding="utf-8"))["tap_adha"]
        official = article(TAP, tap["excerpt"], url=tap["url"], published=tap["published"])
        examples = {
            "visibility condition": "Le mufti de la République tunisienne a annoncé que, si le croissant est visible, l’Aïd al-Adha sera célébré le 26 mai 2026.",
            "denied date": "Le mufti de la République tunisienne a annoncé que la date du 26 mai 2026 pour l’Aïd al-Adha est fausse.",
            "date of a sale": "Le mufti de la République tunisienne a annoncé que la vente des moutons pour l’Aïd al-Adha débutera le 26 mai 2026.",
            "possible date": "قال مفتي الجمهورية إن عيد الأضحى قد يصادف يوم 26 ماي 2026.",
            "denied date in Arabic": "أعلن مفتي الجمهورية أن يوم 26 ماي 2026 لا يوافق عيد الأضحى.",
            "foreign dateline": "القاهرة: بلاغ دار الإفتاء.\nأعلن مفتي الجمهورية أن عيد الأضحى يوم 26 ماي 2026.",
            "previous year's archive": "Archives de l’année 1446 de l’hégire.\nLe mufti de la République tunisienne a annoncé que l’Aïd al-Adha sera célébré le 26 mai.",
        }
        for reason, document in examples.items():
            with self.subTest(reason=reason):
                misleading = article(TAP, document, published="2026-05-16")
                self.assert_no_evidence(assess(misleading, event="eid_adha"))
                result = assess(misleading, official, event="eid_adha")
                self.assert_accepted(result, "2026-05-27")
                self.assertEqual([official.url], [e["url"] for e in result["evidence"]])

    def test_article_retracting_an_attributed_quote_does_not_announce_that_date(self):
        french = "Le mufti de la République tunisienne a annoncé que l’Aïd al-Adha sera célébré le 26 mai 2026."
        arabic = "أعلن مفتي الجمهورية التونسية أن عيد الأضحى يوم 26 ماي 2026."
        cases = (
            ("Démenti : la fausse annonce de l’Aïd", french),
            ("نفي خبر متداول", arabic),
            ("", french + "\nCette information est fausse et n’émane pas du mufti."),
            ("", arabic + "\nهذا الخبر زائف ولا أساس له من الصحة."),
        )
        for title, body in cases:
            with self.subTest(title=title, body=body):
                content = "\n".join(part for part in (title, body) if part)
                self.assert_no_evidence(assess(article(TAP, content, title=title), event="eid_adha"))

    def test_sighting_failure_without_a_dated_decision_leaves_date_open(self):
        report = article(TAP, "أعلن مفتي الجمهورية التونسية مساء 17 فيفري 2026 أن رؤية هلال رمضان لم تثبت.")
        self.assert_no_evidence(assess(report))

    def test_date_of_a_sermon_about_completing_shaban_is_not_a_decision(self):
        sermon = article(TAP, "أعلن مفتي الجمهورية أن خطبة عن تمام شهر شعبان يوم 18 فيفري 2026.")
        self.assert_no_evidence(assess(sermon))
        declaration = article(TAP, "أعلن مفتي الجمهورية أن غدا الأربعاء هو المتمم لشهر شعبان.",
                              statement_date="2026-02-17")
        self.assert_accepted(assess(declaration), "2026-02-19")

    def test_french_date_before_eid_name_in_a_reviewed_transcript(self):
        prefix = "Le mufti de la République tunisienne a annoncé que "
        for clause, expected in (
            ("le mardi 9 mars 2027 sera le premier jour de l’Aïd el-Fitr en Tunisie.", "2027-03-09"),
            ("le mercredi 10 mars 2027 sera le premier jour de l’Aïd el-Fitr en Tunisie.", "2027-03-10"),
            ("si le croissant est visible, le mardi 9 mars 2027 sera le premier jour de l’Aïd el-Fitr en Tunisie.", None),
            ("le mercredi 9 mars 2027 sera le premier jour de l’Aïd el-Fitr en Tunisie.", None),
            ("le mardi 9 mars 2027 ne sera pas le premier jour de l’Aïd el-Fitr en Tunisie.", None),
            ("le mardi 9 mars 2027 sera le premier jour du marché de l’Aïd el-Fitr en Tunisie.", None),
        ):
            with self.subTest(clause=clause):
                report = article(TAP, prefix + clause, provider="manual_transcript", statement_date="2027-03-08")
                result = assess(report, event="eid_fitr", year=1448, allow_attested=True)
                if expected:
                    self.assert_accepted(result, expected)
                else:
                    self.assert_no_evidence(result)

    def test_two_independently_written_reports_or_one_explicit_tap_report(self):
        first = article("mosaiquefm.net", ANNOUNCEMENT)
        second = article("lapresse.tn", SECOND_ACCOUNT)
        self.assert_accepted(assess(article(TAP, SECOND_ACCOUNT)))
        for reports in ((first,), (second,), (first, article("mosaiquefm.net", SECOND_ACCOUNT))):
            self.assertFalse(assess(*reports)["accepted"])
        self.assert_accepted(assess(first, second))

    def test_syndicated_reports_and_a_changed_headline_count_once(self):
        body = "بعد اجتماع الهيئة، صدر هذا البيان مساء اليوم بتونس. " + ANNOUNCEMENT
        first = article("mosaiquefm.net", "بلاغ رمضان\n" + body, title="بلاغ رمضان")
        copy = article("lapresse.tn", "موعد بداية الصيام\n" + body, title="موعد بداية الصيام")
        self.assertFalse(assess(first, copy)["accepted"])
        wire = article("lapresse.tn", SECOND_ACCOUNT, origin_domain="mosaiquefm.net")
        self.assertFalse(assess(first, wire)["accepted"])

    def test_requested_manual_attestation_is_identified_in_review_evidence(self):
        transcript = article(TAP, ANNOUNCEMENT, provider="manual_transcript")
        self.assert_no_evidence(assess(transcript))
        decision = assess(transcript, allow_attested=True)
        self.assert_accepted(decision)
        self.assertEqual("manual_transcript", decision["evidence"][0]["provider"])

    def test_only_attested_direct_mufti_broadcast_on_national_station_counts_alone(self):
        text = "نعلن أن غرة رمضان في تونس يوم 19 فيفري 2026."
        for domain in (TV, "radionationale.tn"):
            with self.subTest(domain=domain):
                direct = article(domain, text, provider="manual_mufti_broadcast")
                self.assert_no_evidence(assess(direct))
                self.assert_accepted(assess(direct, allow_attested=True))
                news = article(domain, ANNOUNCEMENT, provider="manual_transcript")
                self.assertFalse(assess(news, allow_attested=True)["accepted"])
        for domain in ("youtube.com", INM, TAP):
            with self.subTest(domain=domain):
                invalid = article(domain, text, provider="manual_mufti_broadcast")
                self.assert_no_evidence(assess(invalid, allow_attested=True))


if __name__ == "__main__":
    unittest.main()
