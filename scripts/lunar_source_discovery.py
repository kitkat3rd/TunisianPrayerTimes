"""Find relevant article links on Tunisian publishers’ own news pages."""
from __future__ import annotations

from collections.abc import Callable
from dataclasses import dataclass, field
from html.parser import HTMLParser
import http.client
import re
import unicodedata
from urllib.parse import quote, unquote, urljoin, urlsplit, urlunsplit


@dataclass(frozen=True)
class Listing:
    url: str
    article_path: re.Pattern[str]

    @property
    def domain(self) -> str:
        return urlsplit(self.url).hostname.removeprefix("www.")


# Verify a listing by recognizing at least one of the publisher’s article links.
# A parking page, a login page, or a changed layout must not count as a successful watch.
TAP_PATH = re.compile(r"/(?:ar|fr)/[^/]+/\d+-[^/]+/?$")
LISTINGS = (
    Listing("https://www.tap.info.tn/ar/", TAP_PATH),
    Listing("https://www.tap.info.tn/fr/", TAP_PATH),
    Listing("https://diwanalifta.pm.gov.tn/ar", re.compile(r"/ar/(?:article/[^/]+|node/\d+)/?$")),
    Listing("https://www.meteo.tn/ar/actualites", re.compile(r"/(?:index\.php/)?ar/actualites/[^/]+/?$")),
    Listing("https://www.tuniscope.com/ar/", re.compile(r"/ar/article/\d+/.+")),
    Listing("https://kapitalis.com/anbaa-tounes/", re.compile(r"/anbaa-tounes/\d{4}/\d{2}/\d{2}/[^/]+/?$")),
)

EVENT_TERMS = {
    "ramadan_start": ("رمضان", "ramadan"),
    "eid_fitr": ("عيد الفطر", "شوال", "fitr", "fetr", "chawwal", "chaoual", "shawwal"),
    "eid_adha": ("الاضحى", "ذي الحجة", "ذو الحجة", "ذى الحجة", "adha", "idha", "hijja", "hijjah", "hajja"),
}
AUTHORITY_TERMS = ("مفتي", "ديوان الافتاء", "دار الافتاء", "mufti", "moufti", "dar al-ifta")
DECISION_TERMS = ("غرة", "مفتتح", "اول ايام", "اول يوم", "اول شهر", "premier jour", "premier du mois", "annonce")
MAX_LINKS_PER_LISTING = 4


@dataclass
class Discovery:
    urls: list[str] = field(default_factory=list)
    successful_providers: set[str] = field(default_factory=set)
    failed_providers: set[str] = field(default_factory=set)


def folded(text: str) -> str:
    text = unicodedata.normalize("NFKD", text.casefold())
    return " ".join("".join(c for c in text if not unicodedata.combining(c) and c != "ـ").split())


def event_relevance(event_key: str, title: str, path: str) -> int:
    text = folded(f"{title} {unquote(path).replace('-', ' ')}")
    event = any(term in text for term in EVENT_TERMS[event_key])
    authority = any(term in text for term in AUTHORITY_TERMS)
    if event:
        return 2 + 2 * authority + any(term in text for term in DECISION_TERMS)
    return int(authority)


class ListingLinks(HTMLParser):
    def __init__(self, listing: Listing, event_key: str):
        super().__init__()
        self.listing = listing
        self.event_key = event_key
        self.recognized = False
        self.matches: dict[str, int] = {}
        self.current = ""
        self.words: list[str] = []

    def article_url(self, href: str) -> str:
        try:
            url = urlsplit(urljoin(self.listing.url, href))
            if (url.scheme not in ("https", "http") or url.hostname is None
                    or url.hostname.removeprefix("www.") != self.listing.domain
                    or url.username is not None or url.password is not None or url.port is not None):
                return ""
        except ValueError:
            return ""
        if not self.listing.article_path.fullmatch(unquote(url.path)):
            return ""
        # TAP sometimes serves HTTP links and unescaped Arabic/French slugs.
        return urlunsplit(("https", urlsplit(self.listing.url).netloc, quote(url.path, safe="/%-._~"), "", ""))

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        attributes = dict(attrs)
        if tag == "a":
            self.current = self.article_url(attributes.get("href") or "")
            self.words = [attributes.get("title") or ""]
            if self.current:
                self.recognized = True
        elif tag == "img" and self.current:
            self.words.append(attributes.get("alt") or "")

    def handle_data(self, data: str) -> None:
        if self.current:
            self.words.append(data)

    def handle_endtag(self, tag: str) -> None:
        if tag == "a" and self.current:
            score = event_relevance(self.event_key, " ".join(self.words), urlsplit(self.current).path)
            if score:
                self.matches[self.current] = max(score, self.matches.get(self.current, 0))
            self.current = ""


def discover_direct_articles(event_key: str, fetch_text: Callable[[str], str]) -> Discovery:
    """Read the current listings. Links are leads; the articles establish any decision."""
    result = Discovery()
    for listing in LISTINGS:
        parser = ListingLinks(listing, event_key)
        try:
            parser.feed(fetch_text(listing.url))
            parser.close()
        except (OSError, http.client.HTTPException, ValueError):
            result.failed_providers.add(listing.domain)
            continue
        if not parser.recognized:
            result.failed_providers.add(listing.domain)
            continue
        result.successful_providers.add(listing.domain)
        links = sorted(parser.matches, key=parser.matches.get, reverse=True)
        for link in links[:MAX_LINKS_PER_LISTING]:
            if link not in result.urls:
                result.urls.append(link)
    result.failed_providers -= result.successful_providers
    return result
