"""Offline publisher page templates for manual and scheduled source checks."""

import datetime as dt
import unittest
from unittest.mock import patch
from zoneinfo import ZoneInfoNotFoundError

from lunar_source_pages import credited_origin, parse_article, tunis_day


class SourcePageTests(unittest.TestCase):
    def test_real_tap_dispatch_body_and_issue_date(self):
        # The May 1447 TAP dispatch uses one short excerpt and the real ASP.NET template selectors.
        page = """<html><head><meta property="og:title" content="Eid en Tunisie"></head>
        <body><form><table><tr><td class="NewsItemText">16/05/2026 20:58, TUNIS/Tunisie</td></tr>
        <tr><td class="NewsItemTextForArticle"><p>Tunis,16 mai (TAP)--</p>
        <p>Dans un communiqué, le mufti a précisé que l’Aïd al-Adha sera célébré le mercredi 27 mai 2026.</p>
        </td></tr></table><footer>Un autre festival le 26 mai.</footer></form></body></html>"""
        result = parse_article(page, "https://www.tap.info.tn/fr/Portail/20188078-l-aid")
        self.assertEqual(result.title, "Eid en Tunisie")
        self.assertEqual(result.published, "2026-05-16")
        self.assertEqual(result.origin_domain, "tap.info.tn")
        self.assertIn("27 mai 2026", result.text)
        self.assertNotIn("26 mai", result.text)

    def test_tap_public_lead_available_on_article_with_empty_body(self):
        page = """<head><meta property="og:title" content="Ramadan in Tunisia"></head>
        <table><tr><td class="NewsItemCaption">The Tunisian Mufti has issued a statement.</td></tr>
        <tr><td class="NewsItemTextForArticle"></td></tr></table>"""
        result = parse_article(page, "https://www.tap.info.tn/en/Portal-Headlines/19836258-thursday-february")
        self.assertEqual(result.text, "The Tunisian Mufti has issued a statement.")

    def test_drupal_news_body_excludes_navigation_and_footer_date(self):
        page = """<head><meta property="og:title" content="بلاغ"></head><nav>عيد في بلد آخر</nav>
        <article><div class="field--name-field-sous-titre-art-direction"><p>أعلن المفتي الموعد.</p></div></article>
        <footer><time datetime="2026-11-29">آخر تحديث</time></footer>"""
        result = parse_article(page, "https://diwanalifta.pm.gov.tn/ar/article/blagh-yd-alftr")
        self.assertEqual(result.text, "أعلن المفتي الموعد.")
        self.assertIsNone(result.published)

    def test_related_headlines_do_not_establish_the_date(self):
        page = """<head><meta property="og:title" content="Current news"></head>
        <article><time>2026.05.16 22:31</time>
        <div class="desc"><p>The observers are ready.</p></div>
        <div class="similars"><time>2026.05.22 12:01</time>The Mufti announced a date.</div></article>"""
        result = parse_article(page, "https://www.radionationale.tn/article/1/example")
        self.assertEqual(result.text, "The observers are ready.")
        self.assertEqual(result.published, "2026-05-16")

    def test_metadata_instant_is_converted_to_the_tunis_date(self):
        page = """<head><meta property="article:published_time" content="2026-05-16T23:30:00Z"></head>
        <article><h1>Statement</h1><div itemprop="articleBody">Statement released locally.</div></article>"""
        self.assertEqual(parse_article(page, "https://www.webdo.tn/fr/statement").published, "2026-05-17")

    def test_unscoped_headlines_and_article_listings_are_not_articles(self):
        self.assertIsNone(parse_article("<h1>Ramadan</h1><p>Breaking announcement.</p>", "https://meteo.tn/page"))
        listing = "<article><h1>One</h1><p>Today’s lead.</p></article><article><h1>Two</h1><p>Other.</p></article>"
        self.assertIsNone(parse_article(listing, "https://example.tn/news"))

    def test_tunis_midnight_on_windows_without_timezone_data(self):
        with patch("lunar_source_pages.ZoneInfo", side_effect=ZoneInfoNotFoundError("Africa/Tunis")):
            page = """<head><meta property="article:published_time" content="2026-05-16T23:01:00Z"></head>
            <article><h1>Statement</h1><p>The date has been announced.</p></article>"""
            self.assertEqual(parse_article(page, "https://example.tn/article/date").published, "2026-05-17")
            self.assertIsNone(tunis_day(dt.datetime.fromisoformat("2008-06-01T22:30:00Z")))
            self.assertEqual(tunis_day(dt.datetime(2008, 6, 1, 23)), dt.date(2008, 6, 1))

    def test_independent_outlets_that_attribute_the_same_wire_are_grouped(self):
        for excerpt in ["Tunis (TAP) — texte.", "تفاصيل الخبر\nالمصدر: وات", "Avec l’AFP", "Source : Reuters"]:
            with self.subTest(excerpt=excerpt):
                self.assertTrue(credited_origin(excerpt))
        self.assertEqual(credited_origin("TAP will attend the event."), "")
        self.assertEqual(credited_origin("تفاصيل الخبر\nنقلا عن موزاييك أف أم"), "mosaiquefm.net")

    def test_tunisian_wire_dateline_and_indirect_relay_share_the_origin(self):
        # Two publishers label the same TAP dispatch differently, even after rewriting it.
        for url, report in (
            ("https://businessnews.com.tn/report", "تونس ـ وات ـ أعلن مفتي الجمهورية أن عيد الأضحى يوم 26 ماي 2026."),
            ("https://tuniscope.com/report", "قال مفتي الجمهورية إن عيد الأضحى سيكون 26 ماي 2026، كما نقلت وكالة تونس إفريقيا للأنباء."),
            ("https://webdo.tn/report", "Tunis – TAP – Voici le communiqué."),
        ):
            with self.subTest(url=url):
                original = parse_article(f"<article><h1>Eid</h1><p>{report}</p></article>", url)
                self.assertEqual(original.origin_domain, "tap.info.tn")
                self.assertEqual(credited_origin(report), "tap.info.tn")
        self.assertEqual(credited_origin("دعا المفتي وكالة تونس إفريقيا للأنباء إلى المؤتمر."), "")


if __name__ == "__main__":
    unittest.main()
