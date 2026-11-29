"""Read the effective date from the original Arabic or French announcement."""
import unittest

import detect_tunisian_lunar_dates as lunar


class AnnouncementExtractionTests(unittest.TestCase):
    def dates(self, text, event="ramadan_start", *, domain="tap.info.tn", title="", published=None,
              stated=None, year=1447, provider="publisher_article"):
        candidate = lunar.ArticleCandidate(
            "report", "Source", domain, "state_news", provider, title, f"https://{domain}/article",
            published, "", source_text=text, statement_date=stated,
        )
        return {day.isoformat() for day in lunar.grounded_candidate_dates(lunar.EVENTS[event], year, candidate)}

    def test_visibility_and_two_predictions_cannot_announce_a_date(self):
        cases = (
            "يمكن رؤية هلال شهر ذو الحجة يوم الأحد 16 ماي 2026 حسب التوقيت المحلي.",
            "حسب الحسابات الفلكية، عيد الأضحى في تونس يوم 27 ماي 2026. وسيعلن مفتي الجمهورية الموعد.",
            "Selon les calculs, l’Aïd al-Adha serait le 27 mai 2026. Le mufti de la République annoncera sa décision.",
        )
        for text in cases:
            with self.subTest(text=text):
                self.assertEqual(set(), self.dates(text, "eid_adha", domain="meteo.tn"))

    def test_institute_can_quote_an_actual_national_decision(self):
        report = "أعلن مفتي الجمهورية التونسية أن عيد الأضحى يوم 27 ماي 2026."
        forecast = "وفق الحسابات الفلكية، سيكون عيد الأضحى يوم 26 ماي 2026."
        self.assertEqual({"2026-05-27"}, self.dates(forecast + "\n" + report, "eid_adha", domain="meteo.tn"))
        self.assertEqual(set(), self.dates("عيد الأضحى يوم 27 ماي 2026.", "eid_adha", domain="meteo.tn"))

    def test_negative_sighting_then_a_decision_to_complete_thirty_days(self):
        report = "أعلن مفتي الجمهورية عدم ثبوت رؤية هلال رمضان. وعليه يكون غدا الأربعاء تمام شهر شعبان."
        self.assertEqual({"2026-02-19"}, self.dates(report, stated="2026-02-17"))
        self.assertEqual(set(), self.dates("أعلن مفتي الجمهورية عدم ثبوت رؤية هلال رمضان.", stated="2026-02-17"))
        self.assertEqual(set(), self.dates("أعلن مفتي الجمهورية عدم ثبوت رؤية هلال رمضان يوم 17 فيفري 2026، وعليه يكون تمام شهر شعبان."))

    def test_use_effective_date_instead_of_the_evening_when_the_mufti_spoke(self):
        report = "أعلن مفتي الجمهورية مساء اليوم الثلاثاء أن يوم الخميس 19 فيفري 2026 هو أول أيام شهر رمضان."
        self.assertEqual({"2026-02-19"}, self.dates(report, published="2026-02-18"))
        report = "Le 19 mars 2026, le mufti de la République a annoncé que l’Aïd el-Fitr sera célébré demain."
        self.assertEqual({"2026-03-20"}, self.dates(report, "eid_fitr", published="2026-03-20"))

    def test_news_story_after_midnight_cannot_supply_a_statement_date(self):
        report = "أعلن مفتي الجمهورية أن غدا أول أيام شهر رمضان."
        self.assertEqual(set(), self.dates(report, published="2026-02-19"))
        self.assertEqual({"2026-02-19"}, self.dates(report, published="2026-02-19", stated="2026-02-18"))

    def test_explicit_weekday_must_agree_with_the_date_or_relative_word(self):
        cases = (
            "Le mufti de la République a annoncé que le Ramadan débutera lundi 19 février 2026.",
            "أعلن مفتي الجمهورية أن غدا الأحد غرة شهر رمضان.",
            "أعلن مفتي الجمهورية أن غدا أو بعد غد غرة رمضان.",
        )
        for text in cases:
            with self.subTest(text=text):
                self.assertEqual(set(), self.dates(text, stated="2026-02-18"))

    def test_conflicting_hijri_year_and_unrelated_year_are_ineligible(self):
        report = "أعلن مفتي الجمهورية أن غرة شهر رمضان 1446 هي 19 فيفري 2026."
        self.assertEqual(set(), self.dates(report))
        previous_year = "أعلن مفتي الجمهورية أن غرة رمضان هي 1 مارس 2025."
        self.assertEqual(set(), self.dates(previous_year))

    def test_foreign_mufti_and_adjacent_tunisian_sentence_do_not_confirm_a_foreign_date(self):
        foreign = "أعلن مفتي الجمهورية في مصر أن عيد الفطر يوم 19 مارس 2026."
        unrelated = "في تونس سيعلن المفتي قراره مساء اليوم."
        self.assertEqual(set(), self.dates(foreign + " " + unrelated, "eid_fitr"))
        local = "أعلن مفتي الجمهورية في تونس أن عيد الفطر يوم 20 مارس 2026."
        self.assertEqual({"2026-03-20"}, self.dates(foreign + " " + local, "eid_fitr"))

    def test_french_negated_decision_and_future_declaration_are_ineligible(self):
        cases = (
            "Le mufti de la République annonce que le Ramadan ne débutera pas le 19 février 2026.",
            "Le mufti de la République annoncera la date du début du Ramadan le 19 février 2026.",
            "Le mufti de la République n’a pas annoncé que le Ramadan débuterait le 19 février 2026.",
        )
        for text in cases:
            with self.subTest(text=text):
                self.assertEqual(set(), self.dates(text))

    def test_first_day_and_eid_date_are_distinct(self):
        month_start = "Le mufti de la République a annoncé que le lundi 18 mai 2026 marque le début du mois de Dhou al-Hijja."
        eid = "Le mufti de la République a annoncé que l’Aïd el-Kébir sera célébré le mercredi 27 mai 2026."
        self.assertEqual({"2026-05-27"}, self.dates(month_start, "eid_adha"))
        self.assertEqual({"2026-05-27"}, self.dates(eid, "eid_adha"))

    def test_explicit_day_and_month_can_use_the_year_of_a_nearby_published_article(self):
        headline = "مفتي الجمهورية: رسميا عيد الأضحى بتونس يوم 27 ماي الجاري"
        self.assertEqual({"2026-05-27"}, self.dates(headline, "eid_adha", published="2026-05-17"))
        self.assertEqual(set(), self.dates(headline, "eid_adha", published="2025-05-17"))

    def test_manual_broadcast_can_contain_first_person_speech(self):
        speech = "غرة شهر رمضان المبارك في تونس يوم الخميس 19 فيفري 2026."
        self.assertEqual({"2026-02-19"}, self.dates(speech, domain="wataniya1.tn", provider="manual_mufti_broadcast"))
        self.assertEqual(set(), self.dates(speech, provider="manual_transcript"))

    def test_official_site_can_also_publish_greetings_and_logistical_notices(self):
        for text in ("يتقدم الديوان بالتهاني بمناسبة عيد الفطر يوم 20 مارس 2026.",
                     "Le bureau organise une cérémonie pour l’Aïd el-Fitr le 20 mars 2026.",
                     "استقبل الديوان فريق التلفزة لتسجيل برنامج خاص بعيد الفطر يوم 20 مارس 2026."):
            with self.subTest(text=text):
                self.assertEqual(set(), self.dates(text, "eid_fitr", domain="diwanalifta.pm.gov.tn"))


if __name__ == "__main__":
    unittest.main()
