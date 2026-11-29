"""Provenance and scope of a manual withdrawal. All excerpts are synthetic."""
import datetime as dt
import unittest

import detect_tunisian_lunar_dates as detector
from lunar_withdrawal import check_withdrawal, project_review_number


EVENT = detector.EVENTS["eid_fitr"]
OLD = dt.date(2026, 3, 20)
OFFICE = "diwanalifta.pm.gov.tn"
TAP = "tap.info.tn"
METEO = "meteo.tn"
WEB = "webdo.tn"
RADIO = "mosaiquefm.net"
WITHDRAWN = ("Le Mufti de la République tunisienne a retiré son communiqué fixant "
             "l’Aïd el-Fitr en Tunisie au 20 mars 2026.")
AR_WITHDRAWN = "سحب مفتي الجمهورية التونسية بلاغه السابق المحدد لموعد عيد الفطر يوم 20 مارس 2026."


def article(domain, text, *, provider="publisher_article", origin=""):
    url = f"https://{domain}/report"
    source = detector.classify_source(url, "")
    return detector.ArticleCandidate(id=domain, source_name=source.name, source_domain=source.domain,
                                     source_tier=source.tier, provider=provider, title="", url=url, snippet="",
                                     published=None, source_text=text, origin_domain=origin)


class WithdrawalEvidenceTest(unittest.TestCase):
    def check(self, basis, *sources, attested=False):
        check_withdrawal(basis, EVENT, 1447, OLD, list(sources), allow_attested=attested)

    def test_entry_error_can_cite_original_forecast_without_suggesting_a_mufti_retraction(self):
        forecast = "Prévision astronomique: le croissant de Chawwal pour l’année 1447."
        self.check("entry-error", article(METEO, forecast))
        with self.assertRaises(ValueError):
            self.check("mufti-retraction", article(METEO, forecast))

    def test_entry_error_rejects_unrelated_event_year_or_archive(self):
        for text in ("Le croissant de Ramadan 1447.", "Aïd el-Fitr 1446.",
                     "Prévision astronomique pour le 20 mars 2026.",
                     "Année 1447: le croissant de Chawwal le 5 avril 2025."):
            with self.subTest(text=text), self.assertRaises(ValueError):
                self.check("entry-error", article(METEO, text))

    def test_entry_error_sees_different_date_only_if_same_event_nearby(self):
        text = "Le Mufti de la République tunisienne annonce que l’Aïd el-Fitr sera le 21 mars 2026."
        self.check("entry-error", article(TAP, text))
        with self.assertRaises(ValueError):
            self.check("mufti-retraction", article(TAP, text))

    def test_passing_mentions_and_confirmation_of_the_existing_date_do_not_prove_an_error(self):
        for event, day, text in (
            (detector.EVENTS["eid_adha"], dt.date(2026, 5, 27),
             "Les supporters ont fêté la victoire à l’occasion de l’Aïd al-Adha 1447."),
            (EVENT, OLD, "Le Mufti de la République tunisienne annonce que l’Aïd el-Fitr sera le 20 mars 2026."),
            (EVENT, OLD, "Les prévisions météo pour les déplacements de l’Aïd el-Fitr 1447 sont favorables."),
            (EVENT, OLD, "Prévisions astronomiques pour une éclipse. Le match a lieu pendant l’Aïd el-Fitr 1447."),
        ):
            with self.subTest(text=text), self.assertRaises(ValueError):
                check_withdrawal("entry-error", event, 1447, day, [article(TAP, text)], allow_attested=False)

    def test_alternative_date_requires_quorum_and_no_conflicting_decision(self):
        other = "Le Mufti de la République tunisienne annonce que l’Aïd el-Fitr sera le 21 mars 2026."
        same = other.replace("21 mars", "20 mars")
        arabic = "أعلن مفتي الجمهورية أن يوم 21 مارس 2026 هو أول أيام عيد الفطر بتونس."
        with self.assertRaises(ValueError):
            self.check("entry-error", article(WEB, other))
        with self.assertRaises(ValueError):
            self.check("entry-error", article(WEB, other, origin=TAP), article(RADIO, arabic, origin=TAP))
        self.check("entry-error", article(WEB, other), article(RADIO, arabic))
        with self.assertRaises(ValueError):
            self.check("entry-error", article(TAP, other), article(OFFICE, same))

    def test_previous_project_review_must_identify_the_published_entry(self):
        def review(url, body, title="Review eid_fitr for Hijri year 1447"):
            return detector.ArticleCandidate(id="pr", source_name="GitHub", source_domain="github.com",
                                             source_tier="project", provider="project_review", url=url, title=title,
                                             snippet="", published=None, source_text=body)
        url = "https://github.com/kitkat3rd/TunisianPrayerTimes/pull/123"
        self.assertEqual(project_review_number(url), 123)
        self.check("entry-error", review(url, "| No published date | 2026-03-20 |"))
        for candidate in (review(url, "| No published date | 2026-03-21 |"),
                          review(url, "2026-03-20", title="Review Eid al-Adha for Hijri year 1447"),
                          review(url, "2026-03-20", title="Review eid_fitr for Hijri year 1446"),
                          review(url.replace("/kitkat3rd/", "/someone/"), "2026-03-20")):
            with self.subTest(candidate=candidate), self.assertRaises(ValueError):
                self.check("entry-error", candidate)
        with self.assertRaises(ValueError):
            self.check("mufti-retraction", review(url, WITHDRAWN))

    def test_approved_origins_can_relay_an_explicit_tunisian_retraction(self):
        self.check("mufti-retraction", article(METEO, WITHDRAWN))
        self.check("mufti-retraction", article(TAP, AR_WITHDRAWN))
        self.check("mufti-retraction", article(METEO, WITHDRAWN.replace("a retiré son", "a annoncé le retrait du")))
        self.check("mufti-retraction", article(TAP, "مفتي الجمهورية التونسية: تم سحب البلاغ الذي يحدد موعد "
                                                  "عيد الفطر في تونس يوم 20 مارس 2026."))
        self.check("mufti-retraction", article(OFFICE, "Nous retirons notre communiqué "
                                               "fixant l’Aïd el-Fitr au 20 mars 2026."))

    def test_two_independent_reports_of_same_retraction_can_qualify(self):
        first = article(WEB, WITHDRAWN)
        with self.assertRaises(ValueError):
            self.check("mufti-retraction", first)
        self.check("mufti-retraction", first, article(RADIO, AR_WITHDRAWN))
        with self.assertRaises(ValueError):
            self.check("mufti-retraction", article(WEB, WITHDRAWN, origin=TAP), article(RADIO, AR_WITHDRAWN, origin=TAP))

    def test_negations_forecasts_unrelated_actions_and_old_dates_cannot_retract_a_date(self):
        cases = (WITHDRAWN.replace("a retiré", "n’a pas retiré"),
                 WITHDRAWN.replace("a retiré", "pourrait retirer"),
                 "Rumeur: " + WITHDRAWN,
                 WITHDRAWN.replace("son communiqué fixant", "son invitation pour la prière de"),
                 WITHDRAWN.replace("son communiqué fixant", "son communiqué sur les horaires de prière de"),
                 WITHDRAWN.replace("20 mars 2026", "19 mars 2026"),
                 WITHDRAWN.replace("2026.", "2026, 1446 H."),
                 WITHDRAWN.replace("fixant", "de félicitations pour"),
                 "Le Mufti de la République tunisienne a retiré son communiqué sur les routes de Tunis "
                 "pendant l’Aïd el-Fitr 1447.",
                 WITHDRAWN.replace("l’Aïd el-Fitr", "le premier jour du Ramadan"),
                 WITHDRAWN.replace("République tunisienne", "République algérienne"),
                 "Selon la météo, l’Aïd el-Fitr sera le 20 mars 2026.")
        for text in cases:
            with self.subTest(text=text), self.assertRaises(ValueError):
                self.check("mufti-retraction", article(TAP, text))

    def test_transcript_requires_attestation(self):
        source = article(TAP, WITHDRAWN, provider="manual_transcript")
        with self.assertRaises(ValueError):
            self.check("mufti-retraction", source)
        self.check("mufti-retraction", source, attested=True)

    def test_retraction_wrong_site_even_if_text_is_genuine(self):
        with self.assertRaises(ValueError):
            self.check("mufti-retraction", article("example.org", WITHDRAWN))


if __name__ == "__main__":
    unittest.main()
