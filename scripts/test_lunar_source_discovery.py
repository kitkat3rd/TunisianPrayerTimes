"""Check discovery against the link shapes used by the Tunisian newsrooms."""
import unittest
from urllib.parse import unquote

from lunar_source_discovery import LISTINGS, MAX_LINKS_PER_LISTING, discover_direct_articles


TAP_FR = "https://www.tap.info.tn/fr/"
TAP_AR = "https://www.tap.info.tn/ar/"
OFFICE = "https://diwanalifta.pm.gov.tn/ar"
METEO = "https://www.meteo.tn/ar/actualites"
TUNISCOPE = "https://www.tuniscope.com/ar/"
KAPITALIS = "https://kapitalis.com/anbaa-tounes/"


def discover(pages, event="eid_adha"):
    requests = []

    def fetch(url):
        requests.append(url)
        if url not in pages:
            raise TimeoutError("offline")
        return pages[url]

    result = discover_direct_articles(event, fetch)
    assert requests == [listing.url for listing in LISTINGS]
    return result


class AnnouncementDiscoveryTests(unittest.TestCase):
    def test_two_tap_languages_remain_one_source_and_unicode_urls_are_fetchable(self):
        french = '/fr/Portail-à-la-Une-FR-top/20188078-l-aïd-al-adha'
        arabic = '/ar/ويب-سيت/20188000-مفتي-الجمهورية'
        result = discover({
            TAP_FR: f'<a href="http://tap.info.tn{french}?tracking=ab"><img alt="Aïd al-Adha"></a>'
                    f'<a href="{french}#news">L’Aïd al-Adha célébré le 27 mai 2026, annonce le mufti</a>',
            TAP_AR: f'<a href="{arabic}"><span>مفتي الجمهورية</span> يعلن غرة ذي الحجة</a>',
        })
        self.assertEqual(result.successful_providers, {"tap.info.tn"})
        self.assertEqual([unquote(url) for url in result.urls],
                         ["https://www.tap.info.tn" + arabic, "https://www.tap.info.tn" + french])
        self.assertTrue(all(url.isascii() for url in result.urls))

    def test_broken_or_unrecognizable_pages_are_distinct_from_a_quiet_newsroom(self):
        output = discover({TAP_FR: '<a href="/fr/Portail-Politique/20858105-journée">Un vote</a>',
                           OFFICE: "<html>Sign in to continue</html>"})
        self.assertFalse(output.urls)
        self.assertEqual(output.successful_providers, {"tap.info.tn"})
        self.assertIn("diwanalifta.pm.gov.tn", output.failed_providers)
        self.assertNotIn("tap.info.tn", output.failed_providers)

    def test_office_and_meteo_newsroom_can_surface_reports_of_the_decision(self):
        output = discover({
            OFFICE: '<a href="/ar/node/221">مفتي الجمهورية يعلن يوم الأحد اول ايام عيد الفطر بتونس</a>',
            METEO: '<a href="/ar/actualites/communique">بلاغ مفتي الجمهورية حول عيد الفطر</a>',
        }, "eid_fitr")
        self.assertEqual(output.urls, ["https://diwanalifta.pm.gov.tn/ar/node/221",
                                      "https://www.meteo.tn/ar/actualites/communique"])

    def test_known_secondary_newspapers_are_discovered_on_their_own_websites(self):
        output = discover({
            TUNISCOPE: '<a href="/ar/article/431944/arabe/actu-arabe/date">مفتي الجمهورية يعلن موعد عيد الأضحى</a>',
            KAPITALIS: '<a href="/anbaa-tounes/2026/05/16/ramadan">موعد عيد الأضحى</a>',
        })
        self.assertEqual(output.successful_providers, {"tuniscope.com", "kapitalis.com"})
        self.assertEqual(len(output.urls), 2)

    def test_filters_authority_links_by_origin_and_prioritizes_announcements(self):
        rows = [f'<a href="/fr/Portail/20180{i:03d}-culture">Culture pendant le Ramadan</a>' for i in range(6)]
        official = "/fr/Portail-Politique/19836198-jeudi-19-février"
        rows.extend([
            f'<a href="{official}">Le mufti annonce le premier jour de Ramadan</a>',
            '<a href="https://www.tap.info.tn.evil.test/fr/Portail/91234-test">Mufti Ramadan</a>',
            '<a href="https://site.tn@www.tap.info.tn/fr/Portail/91235-test">Mufti Ramadan</a>',
            '<a href="/fr/marketing">Premier jour de Ramadan</a>',
        ])
        result = discover({TAP_FR: "".join(rows)}, "ramadan_start")
        self.assertEqual(len(result.urls), MAX_LINKS_PER_LISTING)
        self.assertEqual(unquote(result.urls[0]), "https://www.tap.info.tn" + official)
        self.assertFalse(any("9123" in url for url in result.urls))


if __name__ == "__main__":
    unittest.main()
