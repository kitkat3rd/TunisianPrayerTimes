#!/usr/bin/env python3
from __future__ import annotations

import argparse
import base64
import dataclasses
import datetime as dt
import email.utils
import html
import http.client
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Any, Callable

from lunar_calendar import baseline_date, candidate_dates, event_window, hijri_year_on
from lunar_revision import EVENT_TIMESTAMPS, check_metadata, check_transition, next_revision, read_json, revision
from lunar_source_discovery import discover_direct_articles
from lunar_source_pages import parse_article, tunis_day


@dataclasses.dataclass(frozen=True)
class Source:
    name: str
    domain: str
    tier: str


@dataclasses.dataclass(frozen=True)
class TargetEvent:
    key: str
    override_field: str
    label: str
    hijri_month: int
    hijri_day: int
    queries: tuple[str, ...]


@dataclasses.dataclass(frozen=True)
class ArticleCandidate:
    id: str
    source_name: str
    source_domain: str
    source_tier: str
    provider: str
    title: str
    url: str
    published: str | None
    snippet: str
    source_text: str = ""
    origin_domain: str = ""
    statement_date: str | None = None


KNOWN_SOURCES: tuple[Source, ...] = (
    Source("Office of the Mufti of Tunisia", "diwanalifta.pm.gov.tn", "official"),
    Source("Ministry of Religious Affairs", "affaires-religieuses.tn", "official_relay"),
    Source("Institut National de la Meteorologie", "meteo.tn", "official_relay"),
    Source("TAP", "tap.info.tn", "state_news"),
    Source("La Presse de Tunisie", "lapresse.tn", "trusted_news"),
    Source("Mosaique FM", "mosaiquefm.net", "trusted_news"),
    Source("Jawhara FM", "jawharafm.net", "trusted_news"),
    Source("Shems FM", "shemsfm.net", "trusted_news"),
    Source("Express FM", "radioexpressfm.com", "trusted_news"),
    Source("Tunisie Numerique", "tunisienumerique.com", "trusted_news"),
    Source("Webdo", "webdo.tn", "trusted_news"),
    Source("Business News", "businessnews.com.tn", "trusted_news"),
    Source("Tuniscope", "tuniscope.com", "trusted_news"),
    Source("Kapitalis", "kapitalis.com", "trusted_news"),
    Source("National Radio of Tunisia", "radionationale.tn", "trusted_news"),
    Source("Tunisian Television", "tunisiatv.tn", "trusted_news"),
)

EVENTS: dict[str, TargetEvent] = {
    "ramadan_start": TargetEvent(
        key="ramadan_start",
        override_field="ramadanStart",
        label="Ramadan start",
        hijri_month=9,
        hijri_day=1,
        queries=(
            "غرة رمضان تونس",
            "ثبوت رؤية هلال رمضان تونس",
            "مفتي الجمهورية رمضان تونس",
            "début Ramadan Tunisie mufti",
            "date Ramadan Tunisie mufti",
        ),
    ),
    "eid_fitr": TargetEvent(
        key="eid_fitr",
        override_field="eidFitrDate",
        label="Aid el-Fitr",
        hijri_month=10,
        hijri_day=1,
        queries=(
            "عيد الفطر تونس دار الإفتاء",
            "ثبوت رؤية هلال شوال تونس",
            "مفتي الجمهورية عيد الفطر تونس",
            "Aïd El Fitr Tunisie mufti",
            "date Aïd El Fitr Tunisie mufti",
        ),
    ),
    "eid_adha": TargetEvent(
        key="eid_adha",
        override_field="eidAdhaDate",
        label="Aid el-Adha",
        hijri_month=12,
        hijri_day=10,
        queries=(
            "عيد الأضحى تونس دار الإفتاء",
            "عيد الاضحى تونس مفتي الجمهورية",
            "غرة ذي الحجة تونس",
            "Aïd El Idha Tunisie",
            "date Aïd El Idha Tunisie mufti",
        ),
    ),
}

TAG_RE = re.compile(r"<[^>]+>")
SCRIPT_STYLE_RE = re.compile(r"<(script|style)[^>]*>.*?</\1>", re.IGNORECASE | re.DOTALL)
HREF_RE = re.compile(r"href=[\"']([^\"']+)[\"']", re.IGNORECASE)
SPACE_RE = re.compile(r"\s+")
MAX_PUBLISHED_OFFSET_DAYS = 3
JSON_DATE_RE = re.compile(r"^\d{4}-\d{2}-\d{2}$")
SOURCE_FETCH_ERRORS = (OSError, http.client.HTTPException)
METEO_LIST_URL = "https://www.meteo.tn/ar/liste-visibilite-croissant-lunaire"
TUNISIAN_MONTHS = {
    "جانفي": 1,
    "فيفري": 2,
    "مارس": 3,
    "أفريل": 4,
    "افريل": 4,
    "ماي": 5,
    "جوان": 6,
    "جويلية": 7,
    "أوت": 8,
    "اوت": 8,
    "سبتمبر": 9,
    "أكتوبر": 10,
    "اكتوبر": 10,
    "نوفمبر": 11,
    "ديسمبر": 12,
}


def read_year(root: Path, year: int) -> dict:
    path = official_dates_path(root, year)
    if not path.exists():
        return {"hijriYear": year}
    record = read_json(path.read_bytes())
    validate_override_record(record, year)
    return record


def main() -> int:
    args = parse_args()
    root = Path(args.repo_root).resolve()
    # Tunisia uses UTC+1 year-round. Windows runners do not necessarily ship a zoneinfo database.
    tunis = dt.timezone(dt.timedelta(hours=1))
    today = parse_iso_date(args.today) if args.today else dt.datetime.now(tunis).date()
    problems = []
    checked = []
    report = ["# Ramadan and Eid announcement check", "", f"Check date in Tunis: {today}.", ""]

    def problem(event_key: str, year: int | None, kind: str, message: str) -> None:
        problems.append({"event": event_key, "year": year, "kind": kind, "message": message})
        report.extend([message, ""])

    targets = []
    try:
        targets = target_events_for(today, args.event, root)
    except (ValueError, OSError) as error:
        problem(args.event, None, "validation_error", str(error))
    if not targets and not problems:
        report.append("No Ramadan or Eid announcement window is open.")
    for event, year in targets:
        report.extend([f"## {event.label} {year}", ""])
        if args.skip_network:
            report.extend(["Source checks skipped by request.", ""])
            continue
        checked.append({"event": event.key, "year": year})
        try:
            record = read_year(root, year)
            found = collect_candidates(event, year, today, args.max_candidates, args.use_gdelt)
            verified = assess_announcements(event, year, found, as_of=today)
            append_validation_report(report, verified)
            if not found.successful_providers and not verified["evidence"]:
                problem(event.key, year, "sources_unavailable", "All announcement sources were unavailable.")
            if verified["conflict"]:
                problem(event.key, year, "conflict", verified["rejection_reason"])
            elif verified.get("outside_window"):
                problem(event.key, year, "validation_error", verified["rejection_reason"])
            elif verified["accepted"]:
                date = verified["selected_date"]
                current = record.get(event.override_field)
                if current and current != date:
                    problem(event.key, year, "conflict",
                            f"The published date is {current}. The sources now support {date}. Review a correction.")
                elif current is None and record.get(EVENT_TIMESTAMPS[event.override_field]):
                    problem(event.key, year, "conflict",
                            f"This date was withdrawn. Review the sources for {date} before announcing it again.")
                elif update_override_file(root, event, year, date, args.dry_run):
                    report.append("Date change prepared for review." if not args.dry_run else "Dry run: a date would change.")
            elif not record.get(event.override_field):
                # The Adha decision is due at the start of Dhul Hijja, nine days before Eid.
                latest = candidate_dates(year, event.key, record)[1] - dt.timedelta(days=event.hijri_day - 1)
                if today >= latest:
                    problem(event.key, year, "overdue", f"No verified decision has arrived by the latest estimated month start, {latest}.")
        except (*SOURCE_FETCH_ERRORS, ValueError) as error:
            problem(event.key, year, "validation_error", f"Unable to verify {event.label}: {error}")
        report.append("")
    write_reports(args, report)
    if args.status_file:
        path = Path(args.status_file)
        path.parent.mkdir(parents=True, exist_ok=True)
        status = {"state": "action_required" if problems else "ok", "problems": problems, "checked": checked}
        path.write_text(json.dumps(status, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("\n".join(report))
    return int(bool(problems))


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Detect official Tunisian Ramadan/Aid dates and update official-date JSON files.",
    )
    parser.add_argument("--repo-root", default=".")
    parser.add_argument("--today", help="Override today's date, YYYY-MM-DD, for manual runs.")
    parser.add_argument(
        "--event",
        choices=("auto", "all", "ramadan_start", "eid_fitr", "eid_adha"),
        default="auto",
        help="Which event to check. 'auto' checks only active polling windows.",
    )
    parser.add_argument("--max-candidates", type=int, default=36)
    parser.add_argument("--dry-run", action="store_true", help="Do not write official-date JSON files.")
    parser.add_argument("--skip-network", action="store_true", help="Skip source fetching and leave published dates unchanged.")
    parser.add_argument("--use-gdelt", action="store_true", help="Use GDELT as an additional historical search fallback.")
    parser.add_argument("--status-file", help="Write the machine-readable run outcome and alerts here.")
    parser.add_argument("--pr-body", help="Markdown file to write for the generated pull request body.")
    return parser.parse_args()


def parse_iso_date(value: str) -> dt.date:
    return dt.date.fromisoformat(value)


def target_events_for(today: dt.date, event_arg: str, root: Path = Path(".")) -> list[tuple[TargetEvent, int]]:
    year = hijri_year_on(today)
    if event_arg == "all":
        return [(event, year) for event in EVENTS.values()]
    if event_arg != "auto":
        return [(EVENTS[event_arg], year)]
    record = read_year(root, year)
    targets = []
    for event in EVENTS.values():
        first, last = event_window(year, event.key, record)
        if first <= today <= last:
            targets.append((event, year))
    return targets


class CollectedCandidates(list[ArticleCandidate]):
    """Discovery health is separate from whether a decision has been announced."""

    def __init__(self) -> None:
        super().__init__()
        self.successful_providers: set[str] = set()
        self.failed_providers: set[str] = set()


def collect_candidates(
    event: TargetEvent,
    hijri_year: int,
    today: dt.date,
    max_candidates: int,
    use_gdelt: bool,
) -> CollectedCandidates:
    result = CollectedCandidates()
    # Cache failures as well as successes. Different queries often lead to the same article.
    visited: dict[str, ArticleCandidate | None] = {}
    matched_providers: set[str] = set()
    readable_providers: set[str] = set()
    kept: set[str] = set()

    def read_links(provider: str, urls: list[str]) -> None:
        for url in urls:
            if len(result) >= max_candidates:
                break
            key = normalize_url(url)
            if not key:
                continue
            matched_providers.add(provider)
            if key not in visited:
                try:
                    visited[key] = indexed_article(url)
                except SOURCE_FETCH_ERRORS as error:
                    print(f"Article fetch failed via {provider}: {error}", file=sys.stderr)
                    visited[key] = None
            article = visited[key]
            if article is None:
                continue
            readable_providers.add(provider)
            article_url = normalize_url(article.url)
            if article_url in kept or not candidate_matches_tunisian_event(event, article):
                continue
            kept.add(article_url)
            result.append(dataclasses.replace(article, id=f"a{len(result) + 1}"))

    direct = discover_direct_articles(event.key, fetch_text)
    result.successful_providers.update(direct.successful_providers)
    result.failed_providers.update(direct.failed_providers)
    for url in direct.urls:
        read_links(classify_source(url, "").domain, [url])

    indexes = list(search_feed_urls(event, hijri_year, today))
    if use_gdelt:
        indexes.extend(("gdelt", url) for url in gdelt_search_urls(event, hijri_year))
    for provider, url in indexes:
        if len(result) >= max_candidates:
            break
        try:
            body = fetch_text(url)
            items = parse_gdelt(body) if provider == "gdelt" else parse_feed(body, provider)
        except (*SOURCE_FETCH_ERRORS, ET.ParseError, ValueError) as error:
            result.failed_providers.add(provider)
            print(f"Search fetch failed via {provider}: {error}", file=sys.stderr)
            continue
        result.successful_providers.add(provider)
        links = [item.url for item in items if candidate_matches_tunisian_event(event, item)]
        read_links(provider, links[:4])

    # Reaching an index whose matching articles all failed is not enough to read a decision.
    for provider in matched_providers - readable_providers:
        result.successful_providers.discard(provider)
        result.failed_providers.add(provider)
    # A crescent visibility page alone cannot establish that announcement sources were reachable.
    result.successful_providers.discard("meteo.tn")
    if len(result) < max_candidates:
        for item in collect_meteo_direct_candidates(event, hijri_year):
            key = normalize_url(item.url)
            if key not in kept:
                kept.add(key)
                result.append(dataclasses.replace(item, id=f"a{len(result) + 1}"))
                if len(result) >= max_candidates:
                    break
    return result


def collect_meteo_direct_candidates(event: TargetEvent, hijri_year: int) -> list[ArticleCandidate]:
    candidates = []
    for url in meteo_direct_urls(event, hijri_year):
        try:
            article = publisher_article(url)
        except SOURCE_FETCH_ERRORS as error:
            print(f"Source fetch failed for meteo.tn direct page: {error}", file=sys.stderr)
            continue
        if article and meteo_text_matches_event(event, hijri_year, article.source_text):
            candidates.append(dataclasses.replace(article, provider="meteo_direct"))
    return candidates


def meteo_direct_urls(event: TargetEvent, hijri_year: int) -> list[str]:
    urls: list[str] = []
    known_paths = {
        "ramadan_start": (
            f"/ar/ramadan-moon-crescent-{hijri_year}",
            "/ar/ramadan-moon-crescent",
        ),
        "eid_fitr": (
            f"/ar/shaouel-moon-crescent-{hijri_year}",
            "/ar/shaouel-moon-crescent",
        ),
        "eid_adha": (
            f"/ar/dhou-el-hijja-{hijri_year}",
            "/ar/dhou-el-hijja",
        ),
    }
    for path in known_paths[event.key]:
        urls.append(urllib.parse.urljoin("https://www.meteo.tn", path))

    for page_index in range(0, 3):
        list_url = f"{METEO_LIST_URL}?page={page_index}"
        try:
            list_html = fetch_text(list_url)
        except SOURCE_FETCH_ERRORS as error:
            print(f"Source fetch failed for meteo.tn list page: {error}", file=sys.stderr)
            continue
        for match in HREF_RE.finditer(list_html):
            href = html.unescape(match.group(1))
            absolute_url = urllib.parse.urljoin("https://www.meteo.tn", href)
            context = html_to_text(list_html[max(0, match.start() - 800) : match.end() + 1_200])
            hostname = (urllib.parse.urlparse(absolute_url).hostname or "").lower()
            if hostname != "meteo.tn" and not hostname.endswith(".meteo.tn"):
                continue
            if str(hijri_year) in context and meteo_text_matches_event(event, hijri_year, context):
                urls.append(absolute_url)

    deduped: list[str] = []
    seen: set[str] = set()
    for url in urls:
        normalized = normalize_url(url)
        if normalized in seen:
            continue
        seen.add(normalized)
        deduped.append(url)
    return deduped


def meteo_text_matches_event(event: TargetEvent, hijri_year: int, text: str) -> bool:
    if str(hijri_year) not in text:
        return False
    lowered = text.lower()
    if event.key == "ramadan_start":
        return "رمضان" in text or "ramadan" in lowered
    if event.key == "eid_fitr":
        return "شوال" in text or "shaouel" in lowered or "shawwal" in lowered
    return "ذو الحجة" in text or "ذي الحجة" in text or "dhou-el-hijja" in lowered


def search_feed_urls(event: TargetEvent, hijri_year: int, today: dt.date) -> list[tuple[str, str]]:
    urls = []
    first = today - dt.timedelta(days=14)
    last = today + dt.timedelta(days=1)
    for query in event.queries:
        language = "ar" if re.search(r"[\u0600-\u06ff]", query) else "fr"
        country = "تونس" if language == "ar" else "Tunisie"
        terms = query if country.casefold() in query.casefold() else f"{query} {country}"
        # Absolute bounds keep historical replays independent of the machine's current day.
        google = urllib.parse.urlencode({
            "q": f"{terms} after:{first} before:{last}", "hl": language, "gl": "TN", "ceid": f"TN:{language}",
        })
        bing = urllib.parse.urlencode({
            "q": f"{terms} {today.year}", "format": "RSS", "cc": "tn", "setlang": language,
        })
        urls.extend([("google_news", "https://news.google.com/rss/search?" + google),
                     ("bing_news", "https://www.bing.com/news/search?" + bing)])
    return urls


def gdelt_search_urls(event: TargetEvent, hijri_year: int) -> list[str]:
    expected = baseline_date(hijri_year, event.hijri_month, event.hijri_day)
    start = expected - dt.timedelta(days=14)
    end = expected + dt.timedelta(days=4)
    urls: list[str] = []
    for query in event.queries[:3]:
        gdelt_query = f'"{query}" Tunisie'
        urls.append(
            "https://api.gdeltproject.org/api/v2/doc/doc?"
            + urllib.parse.urlencode(
                {
                    "query": gdelt_query,
                    "mode": "artlist",
                    "format": "json",
                    "maxrecords": "5",
                    "sort": "datedesc",
                    "startdatetime": start.strftime("%Y%m%d000000"),
                    "enddatetime": end.strftime("%Y%m%d235959"),
                },
            ),
        )
    return urls


class _FetchedText(str):
    """A fetched document keeps its final URL so redirects cannot lend it a publisher's identity."""

    url: str


def _https_host(url: str) -> str:
    try:
        parts = urllib.parse.urlsplit(url)
        if (parts.scheme != "https" or "\\" in url or any(ch.isspace() or ord(ch) < 32 or ch in "<>" for ch in url)
                or parts.username is not None or parts.password is not None or parts.port not in (None, 443)):
            return ""
        return (parts.hostname or "").lower().removeprefix("www.")
    except ValueError:
        return ""


def is_mufti_office_domain(domain: str) -> bool:
    return domain.lower().removeprefix("www.") == "diwanalifta.pm.gov.tn"


def is_publisher_url(url: str) -> bool:
    host = _https_host(url)
    return any(host == source.domain for source in KNOWN_SOURCES)


def _allowed_request(url: str) -> bool:
    return is_publisher_url(url) or _https_host(url) in {"news.google.com", "bing.com", "api.gdeltproject.org"}


def _request_url(url: str) -> str:
    if not _allowed_request(url):
        raise OSError("The source URL is outside the known news publishers and indexes.")
    split = urllib.parse.urlsplit(url)
    # Publisher pages and feed links can use literal Arabic/French characters.
    return urllib.parse.urlunsplit((split.scheme, split.netloc, urllib.parse.quote(split.path, safe="/%:@!$&'()*+,;=-._~"),
                                    urllib.parse.quote(split.query, safe="=&%+,:;/?!$'()*-._~"), ""))


class _PublisherRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return super().redirect_request(req, fp, code, msg, headers, _request_url(newurl))


def fetch_text(url: str, timeout_seconds: int = 8) -> str:
    request = urllib.request.Request(_request_url(url), headers={
        "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/156.0.0.0 Safari/537.36",
        "Accept": "text/html, application/rss+xml, application/xml, application/json, */*",
    })
    # Apply the same host and TLS restrictions to every hop of an article link.
    with urllib.request.build_opener(_PublisherRedirect()).open(request, timeout=timeout_seconds) as response:
        raw = response.read(2_000_001)
        if len(raw) > 2_000_000:
            raise OSError("Publisher document exceeded the size limit.")
        try:
            decoded = raw.decode(response.headers.get_content_charset() or "utf-8", errors="replace")
        except LookupError as exc:
            raise OSError("Publisher document has an unrecognized encoding.") from exc
        body = _FetchedText(decoded)
        body.url = response.geturl()
        return body


def _source_article(body: str, url: str) -> ArticleCandidate | None:
    if not is_publisher_url(url):
        return None
    page = parse_article(body, url)
    if not page:
        return None
    source = classify_source(url, "")
    text = f"{page.title}\n{page.text}"
    return ArticleCandidate("", source.name, source.domain, source.tier, "publisher_article", page.title,
                            url, page.published, page.text[:1_500], text, page.origin_domain,
                            page.published if is_mufti_office_domain(source.domain) else None)


def publisher_article(url: str, *, fetch: Callable[[str], str] | None = None) -> ArticleCandidate | None:
    """Fetch the original report. A news-index label or snippet cannot identify its author."""
    if not is_publisher_url(url):
        return None
    body = (fetch or fetch_text)(url)
    return _source_article(body, getattr(body, "url", url))


def indexed_article(link: str) -> ArticleCandidate | None:
    if is_publisher_url(link):
        return publisher_article(link)
    host = _https_host(link)
    if not host:
        return None
    parts = urllib.parse.urlsplit(link)
    if host == "bing.com" and parts.path.lower() == "/news/apiclick.aspx":
        destination = urllib.parse.parse_qs(parts.query).get("url", [""])[0]
        return publisher_article(destination)
    if host != "news.google.com" or not parts.path.startswith(("/rss/articles/", "/articles/")):
        return None

    # Older Google News IDs contain an original URL. Newer IDs are opaque, so follow
    # the link only when it really redirects to a recognized publisher's document.
    token = parts.path.rsplit("/", 1)[-1]
    try:
        encoded = base64.urlsafe_b64decode(token + "=" * (-len(token) % 4))
    except ValueError:
        encoded = b""
    direct = re.search(rb"https://[!-~]+", encoded)
    if direct:
        candidate = direct.group().decode("ascii")
        if is_publisher_url(candidate):
            return publisher_article(candidate)
    body = fetch_text(link)
    return _source_article(body, getattr(body, "url", link))


def parse_feed(feed_xml: str, provider: str) -> list[ArticleCandidate]:
    root = ET.fromstring(feed_xml)
    if root.tag.rsplit("}", 1)[-1].lower() not in {"rss", "rdf", "feed"}:
        raise ValueError("Source did not return a news feed.")
    items = list(root.findall(".//item")) + list(root.findall(".//{*}entry"))
    articles: list[ArticleCandidate] = []
    for item in items:
        title = clean_text(child_text(item, "title"))
        link = child_text(item, "link") or child_attr(item, "link", "href")
        source_url = child_attr(item, "source", "url")
        source_name = clean_text(child_text(item, "source"))
        target = link
        if _https_host(link) == "bing.com":
            params = urllib.parse.urlsplit(link)
            if params.path.lower() == "/news/apiclick.aspx":
                target = urllib.parse.parse_qs(params.query).get("url", [""])[0]
        source = classify_source(target, source_name)
        if source.tier == "search_result":
            source = classify_source(source_url or target, source_name)
        description = child_text(item, "description") or child_text(item, "summary") or child_text(item, "content")
        published = parse_feed_date(
            child_text(item, "pubDate") or child_text(item, "published") or child_text(item, "updated"),
        )
        snippet = clean_text(description)
        if not title and not snippet:
            continue
        articles.append(
            ArticleCandidate(
                id="",
                source_name=source.name,
                source_domain=source.domain,
                source_tier=source.tier,
                provider=provider,
                title=title[:300],
                url=(link or source_url).strip(),
                published=published,
                snippet=snippet[:1_000],
            ),
        )
    return articles


def parse_gdelt(gdelt_json: str) -> list[ArticleCandidate]:
    payload = json.loads(gdelt_json)
    if not isinstance(payload, dict) or not isinstance(payload.get("articles"), list):
        raise ValueError("GDELT did not return an article list.")
    articles: list[ArticleCandidate] = []
    for item in payload.get("articles", []):
        if not isinstance(item, dict):
            continue
        url = str(item.get("url", ""))
        source = classify_source(url, "")
        title = clean_text(str(item.get("title", "")))
        snippet_parts = [title]
        social_image = str(item.get("socialimage", ""))
        if social_image:
            snippet_parts.append(f"Social image: {social_image}")
        articles.append(
            ArticleCandidate(
                id="",
                source_name=source.name,
                source_domain=source.domain,
                source_tier=source.tier,
                provider="gdelt",
                title=title[:300],
                url=url,
                published=parse_gdelt_date(str(item.get("seendate", ""))),
                snippet=clean_text(". ".join(snippet_parts))[:1_000],
            ),
        )
    return articles


def classify_source(url: str, source_name: str) -> Source:
    domain = domain_from_url(url)
    for known_source in KNOWN_SOURCES:
        if domain == known_source.domain:
            return known_source
    if domain:
        return Source(clean_text(source_name) or domain, domain, "search_result")
    return Source(clean_text(source_name) or "Search result", "unknown", "search_result")


def domain_from_url(url: str) -> str:
    if not url:
        return ""
    return _https_host(url)


def candidate_matches_tunisian_event(event: TargetEvent, article: ArticleCandidate) -> bool:
    content = f"{article.source_name} {article.source_domain} {article.title} {article.snippet}".lower()
    tunisian_terms = (
        "tunisie",
        "tunisia",
        "tunisian",
        "tunisienne",
        "tunisien",
        "tunis",
        "تونس",
        "التونسية",
        "التونسي",
        "مفتي الجمهورية",
        "دار الإفتاء",
    )
    if article.source_tier == "search_result" and not any(term in content for term in tunisian_terms):
        return False
    if event.key == "ramadan_start":
        return "ramadan" in content or "رمضان" in content
    if event.key == "eid_fitr":
        return any(term in content for term in ("fitr", "الفطر", "شوال", "shawwal", "shaouel"))
    return any(term in content for term in ("adha", "idha", "الأضحى", "الاضحى", "الحجة", "hijja"))


def parse_gdelt_date(value: str) -> str | None:
    if not value:
        return None
    for pattern in ("%Y%m%dT%H%M%SZ", "%Y%m%dT%H%M%S"):
        try:
            return dt.datetime.strptime(value, pattern).date().isoformat()
        except ValueError:
            continue
    return None


def child_text(element: ET.Element, local_name: str) -> str:
    for child in list(element):
        if child.tag.rsplit("}", 1)[-1].lower() == local_name.lower():
            return child.text or ""
    return ""


def child_attr(element: ET.Element, local_name: str, attr_name: str) -> str:
    for child in list(element):
        if child.tag.rsplit("}", 1)[-1].lower() == local_name.lower():
            return child.attrib.get(attr_name, "")
    return ""


def parse_feed_date(value: str) -> str | None:
    if not value:
        return None
    try:
        parsed = email.utils.parsedate_to_datetime(value)
        if parsed.tzinfo is None:
            return None
        day = tunis_day(parsed)
        return day.isoformat() if day else None
    except (TypeError, ValueError):
        return None


def normalize_url(url: str) -> str:
    if not url:
        return ""
    try:
        parsed = urllib.parse.urlparse(url)
    except ValueError:
        return ""
    if not _https_host(url):
        return ""
    query = urllib.parse.parse_qsl(parsed.query, keep_blank_values=False)
    filtered_query = urllib.parse.urlencode(
        [(key, value) for key, value in query if not key.lower().startswith("utm_")],
    )
    return urllib.parse.urlunparse(
        (parsed.scheme, parsed.netloc.lower(), parsed.path.rstrip("/"), "", filtered_query, ""),
    )


def clean_text(value: str) -> str:
    unescaped = html.unescape(value or "")
    without_tags = TAG_RE.sub(" ", unescaped)
    return SPACE_RE.sub(" ", without_tags).strip()


def html_to_text(value: str) -> str:
    without_scripts = SCRIPT_STYLE_RE.sub(" ", value or "")
    return clean_text(without_scripts)


def normalize_evidence_text(value: str) -> str:
    """Normalize typography and Arabic/French accents, without changing words or dates."""
    import unicodedata

    text = unicodedata.normalize("NFKD", clean_text(value)).casefold()
    text = "".join(character for character in text if not unicodedata.combining(character))
    text = text.translate(str.maketrans("٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹", "01234567890123456789"))
    text = text.translate({ord("ى"): "ي", ord("ـ"): None, ord("’"): "'", ord("‘"): "'"})
    return SPACE_RE.sub(" ", text).strip()


def evidence_iso_date(value: Any) -> dt.date | None:
    if not isinstance(value, str) or not JSON_DATE_RE.fullmatch(value):
        return None
    try:
        return dt.date.fromisoformat(value)
    except ValueError:
        return None


# The printed event date and the date of a statement serve different purposes.
# Only a dated statement can anchor "tomorrow"; a later news article can quote it unchanged.
_MONTHS = {normalize_evidence_text(name): number for name, number in TUNISIAN_MONTHS.items()}
_MONTHS.update(zip("janvier fevrier mars avril mai juin juillet aout septembre octobre novembre decembre".split(), range(1, 13)))
_MONTHS.update({"يناير": 1, "فبراير": 2, "ابريل": 4, "يونيو": 6, "يوليو": 7, "اغسطس": 8})
_NAMED_DATE = re.compile(
    r"(?<!\w)(\d{1,2})(?:er|eme)?\s+(" + "|".join(map(re.escape, _MONTHS)) + r")(?:\s+(\d{4}))?(?!\w)"
)
_WEEKDAYS = {
    "الاثنين": 0, "الثلاثاء": 1, "الاربعاء": 2, "الخميس": 3, "الجمعة": 4, "السبت": 5, "الاحد": 6,
    "lundi": 0, "mardi": 1, "mercredi": 2, "jeudi": 3, "vendredi": 4, "samedi": 5, "dimanche": 6,
}
_WEEKDAY = re.compile(r"\b(" + "|".join(_WEEKDAYS) + r")\b")
_MUFTI = r"(?:ال)?مفتي|(?:دار|ديوان) الافتاء|\bm(?:u|ou)fti\b|(?:dar|diwan).{0,8}ift[a-z]*"
_NATIONAL = re.compile(r"تونس|tunisi|مفتي الجمهورية|m(?:u|ou)fti de la republique")
_AR_VERB = r"(?:اعلن|اكد|قرر|حدد|افاد|قال|اوضح|بين)(?:ت)?|تعلن|يعلن"
_FR_VERB = r"(?:annonce|confirme|declare|fixe|indique|precise)"
_AR_OFFICE = r"(?:(?:ال)?مفتي(?: الجمهورية(?: التونسية)?)?|(?:دار|ديوان) الافتاء(?: التونسي[ة]?)?)"
_FR_OFFICE = r"m(?:u|ou)fti(?: (?:de (?:la republique|tunisie)|tunisien))?(?: tunisienne)?"
_ATTRIBUTION = re.compile(
    rf"(?:و|ف)?(?:{_AR_VERB})\s+(?:(?:سماحة|فضيلة|الشيخ|السيد)\s+){{0,2}}{_AR_OFFICE}\b|"
    rf"{_AR_OFFICE}\s+(?:قد\s+)?(?:{_AR_VERB})\b|"
    rf"(?:بلاغ|بيان)(?: رسمي)? (?:صادر )?(?:عن |من |ل){_AR_OFFICE}|(?:بحسب|وفق) {_AR_OFFICE}|"
    rf"{_FR_OFFICE}\s+(?:a\s+)?(?:officiellement\s+)?{_FR_VERB}\b|"
    rf"{_FR_VERB}\s+(?:par\s+)?le\s+{_FR_OFFICE}\b|selon (?:le|un communique du) {_FR_OFFICE}|"
    rf"(?:{_AR_OFFICE}|{_FR_OFFICE})\s*[:：]|\(\s*(?:{_AR_OFFICE}|{_FR_OFFICE})\s*\)"
)
_FOREIGN_OFFICE = re.compile(
    r"m(?:u|ou)fti de la republique\s+(?:(?:du |des |de |d')(?!(?:la )?tunisie\b)|"
    r"(?:islamique|federale|democratique|populaire)\b)|"
    r"مفتي الجمهورية\s+(?:ال(?!تونسية\b)[^\W\d_]+ية\b|(?:في|بدولة|لجمهورية)\s+(?!تونس\b))"
)
_FORECAST = re.compile(
    r"متوقع|يتوقع|توقع|مرتقب|فلكي[ا ]|تقديري|حسب الحساب|قد يكون|المرجح|المنتظر|"
    r"من الممكن|علي الارجح|احتمال|لم يعلن|لم يحدد|لم يتقرر|لم يوكد|لم يتم (?:الاعلان|تحديد|تاكيد)|"
    r"لن يكون|ليس|غير موكد|سيعلن|سيتم الاعلان|سيتحدد|لا يمكن|استطلاع|موعد تحري|اجتماع|جلسة|"
    r"في انتظار|بانتظار|لم يصدر|احتفال ب|استعداد|تحضير|ندوة|اجازة|موعد صلاة|"
    r"en attendant|dans l'attente|aucun communique|preparatifs|reunion|horaires|ceremonie|"
    r"\b(?:prevu[es]*|previsions?|probable|pourrait|devrait|serait|estime[es]*|attendu[es]*|astronomiques?|"
    r"annoncera|confirmera|prevoit|selon les calculs)\b|(?:pas|non) (?:encore )?(?:confirme|annonce|fixe)|"
    r"ne (?:sera|debutera|commencera|tombera) pas|n'est pas|n'a pas (?:annonce|confirme)|"
    r"(?:sera|doit etre) (?:annonce|fixe)|(?:priere|صلاة|عطلة|conge) (?:de |d['’])?(?:l['’])?(?:عيد|aid)"
)
_FOREIGN = re.compile(
    r"السعودي|المغرب|الجزاير|مصر|ليبيا|ليبي|الامارات|موريتانيا|لبنان|سوريا|تركيا|قطر|الكويت|الاردن|"
    r"عمان|اليمن|فلسطين|البحرين|العراق|السودان|باكستان|اندونيسيا|فرنسا|القاهرة|الرياض|الدوحة|الرباط|"
    r"\b(?:saoud|maroc|alger|egyp|liby|emirat|mauritan|liban|syri|turqu|qatar|koweit|jordan|oman|yemen|"
    r"palestin|bahrein|ira[qk]|soudan|pakistan|indones|franc[eai]|caire|riyad|dakar|rabat|doha)\w*"
)
_DENIAL = re.compile(
    r"\b(?:dementi|dement|rectificatif|errone[es]*|rumeur|intox|fau(?:x|sse)|inexact[es]*|infond[e][es]*|trompeu[rs]\w*)\b|"
    r"نفي (?:خبر|ما تم|ما راج|صحة)|ينفي|(?:خبر|بلاغ|منشور) (?:كاذب|زايف|زائف|مضلل|مفبرك)|"
    r"لا (?:اساس له|صحة له|صحة لما)|(?:غير|ليس) صحيح|لا صحه له|(?:سحب|الغاء) (?:البلاغ|بلاغه)"
)
_CONDITIONAL = re.compile(
    r"\b(?:si|s'il|s'ils|a condition|sous reserve|a supposer|pourvu que|dans l'hypothese|au cas ou)\b|"
    r"(?:^|\s|[،,:])(?:و?اذا|لو|شريطة|بشرط|في حال|في صورة|ربما|في انتظار|ان ثبت|ان تعذرت)\b|"
    r"\bقد (?:ي|ت)(?:صادف|وافق|حل|كون|بدا)|\bla date .{0,55}\bexclu[e]?\b"
)
_FR_FIRST = r"(?:debut|premier jour|entree)(?: du mois)? (?:de |du |d')?"
_AR_FIRST = r"(?:غرة|اول (?:ايام|يوم)|بداية|دخول|حلول)(?: شهر)? "
_EID_AR = r"(?:اول ايام )?عيد "
_EID_FR = r"(?:(?:premier )?jour de l')?aid(?:[ -]+(?:el|al|ul))?[ -]+"
_EVENT_NAMES = {
    "ramadan_start": re.compile(_AR_FIRST + r"رمضان|" + _FR_FIRST + r"ramadan"),
    "eid_fitr": re.compile(_EID_AR + r"الفطر|" + _EID_FR + r"fitr|" + _AR_FIRST + r"شوال|" + _FR_FIRST + r"(?:chaw|shaw)wal"),
    "eid_adha": re.compile(_EID_AR + r"الاضحي|" + _EID_FR + r"(?:adha|idhha|idha|kebir)"),
}
_DHUL_HIJJA = re.compile(_AR_FIRST + r"ذ[يو] الحجة|" + _FR_FIRST + r"(?:dhou|dhul|dhu)(?:[ -]+(?:el|al))?[ -]+(?:hijj?a[h]?|hid[jg]+a)")
_LAST_DAY_AR = (r"(?:تمام (?:شهر )?|(?:اليوم )?(?:المتمم|المكمل) ل(?:شهر )?|"
                r"(?:اليوم )?(?:الثلاثون|الثلاثين|30) (?:من )?(?:شهر )?|(?:يتم|يكمل) الثلاثين من (?:شهر )?)")
_LAST_DAY_FR = r"(?:dernier|30e|30eme|trentieme) jour (?:du mois )?(?:de |du |d')?"
_PREVIOUS_MONTH_END = {
    "ramadan_start": re.compile(_LAST_DAY_AR + r"شعبان|" + _LAST_DAY_FR + r"cha{1,2}bane?"),
    "eid_fitr": re.compile(_LAST_DAY_AR + r"رمضان|" + _LAST_DAY_FR + r"ramadan"),
    "eid_adha": re.compile(_LAST_DAY_AR + r"ذ[يو] القعدة|" + _LAST_DAY_FR + r"dhou[ -]+(?:al[ -]+)?qi.?da"),
}


def written_date(text: str, published: dt.date | None) -> tuple[bool, dt.date | None]:
    """Distinguish an absent written date from an ambiguous or invalid written date."""
    values = []
    for year, month, day in re.findall(r"(?<!\d)(\d{4})[-/](\d{1,2})[-/](\d{1,2})(?!\d)", text):
        values.append((int(year), int(month), int(day)))
    for day, month, year in re.findall(r"(?<!\d)(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})(?!\d)", text):
        values.append((int(year), int(month), int(day)))
    for match in _NAMED_DATE.finditer(text):
        day, month_name, year = match.groups()
        month = _MONTHS[month_name]
        if year:
            values.append((int(year), month, int(day)))
        elif published is not None:
            # A date without a year must be close to publication, including at New Year.
            for y in (published.year - 1, published.year, published.year + 1):
                try:
                    possible = dt.date(y, month, int(day))
                except ValueError:
                    continue
                if abs((possible - published).days) <= 16:
                    values.append((y, month, int(day)))
                    break
            else:
                return True, None
        else:
            return True, None
    try:
        dates = {dt.date(*value) for value in values}
    except ValueError:
        return True, None
    return bool(values), next(iter(dates)) if len(dates) == 1 else None


def effective_day(text: str, stated: dt.date | None, published: dt.date | None) -> dt.date | None:
    has_written, absolute = written_date(text, published)
    if has_written and absolute is None:
        return None
    offsets = {"بعد غد": 2, "apres-demain": 2, "apres demain": 2, "غدا": 1, "غد": 1,
               "demain": 1, "اليوم": 0, "aujourd'hui": 0, "aujourd hui": 0}
    mentioned_offsets = {offsets[word] for word in re.findall(r"\b(?:بعد غد|apres[- ]demain|غدا|غد|demain|اليوم|aujourd[' ]hui)\b", text)}
    if len(mentioned_offsets) > 1:
        return None
    relative = next(iter(mentioned_offsets), None)
    if relative is not None and stated is not None:
        resolved = stated + dt.timedelta(days=relative)
        if absolute and absolute != resolved:
            return None
        absolute = resolved
    weekdays = {_WEEKDAYS[day] for day in _WEEKDAY.findall(text)}
    if len(weekdays) > 1:
        return None
    if absolute:
        if weekdays and absolute.weekday() not in weekdays:
            return None
        return absolute
    if stated is None or not weekdays or relative is not None:
        return None
    offset = (next(iter(weekdays)) - stated.weekday()) % 7
    if offset == 0 and re.search(r"\b(?:القادم|المقبل|prochain)\b", text):
        offset = 7
    return stated + dt.timedelta(days=offset)


_DATE_WORDS = set(_MONTHS) | set(_WEEKDAYS) | set(
    "اليوم غدا بعد غد يوم الموافق ل بتاريخ من شهر سنة عام الجاري القادم المقبل "
    "le du de l au annee courant prochain prochaine aujourd hui demain apres ce er".split()
)
_SUBJECT_LEAD = re.compile(r"(?:[ ,،:]|l'|\b(?:le|la|رسميا|موعد|بتونس|في تونس|en tunisie)\b)*")
_EVENT_QUALIFIER = re.compile(r"^\s*(?:(?:المبارك|السعيد|المعظم|بتونس|في تونس|en tunisie|(?:لسنة |لعام )?1[3-6]\d{2}|هجري[ةه]?|هـ)\b[\s،,]*)*")
_EVENT_VERB = re.compile(
    r"(?:س?[يت](?:كون|وافق|صادف|حل|بدا)|"
    r"ينطلق|هو|هي|(?:est|sera) (?:celebre[e]?|fete[e]?|fixe[e]?)|celebre[e]?|fete[e]?|"
    r"aura lieu|tombera|debutera|debute|commencera|commence|sera|est)\b\s*"
)
_DATE_VERB = re.compile(
    r"\s+(?:هو|هي|يوافق|سيوافق|يصادف|سيكون|تكون|sera|est|marque(?:ra)?|coincide(?:ra)? avec)"
    r"(?: le| la| l')?\s*$"
)


def event_day(assertion: str, event_name: re.Match, stated: dt.date | None, published: dt.date | None,
              *, bare_month: bool = False) -> dt.date | None:
    """Read 'Eid is on Friday' or 'Friday is Eid', with a complete date phrase on the other side."""
    punctuation = " \t.,،:：؛;«»“”\"()"
    before = assertion[:event_name.start()].strip(punctuation)
    after = _EVENT_QUALIFIER.sub("", assertion[event_name.end():], count=1).strip(punctuation)
    if _SUBJECT_LEAD.fullmatch(before):
        # A prepositional mention such as 'la vente des moutons pour l’Aïd' cannot be the subject.
        verb = _EVENT_VERB.match(after)
        if bare_month and (not verb or not re.search(r"بدا|ينطلق|debut|commenc", verb.group())):
            return None
        date_text = after[verb.end():] if verb else after
    elif not after and not bare_month:
        # French determiners belong to the event ('le 18 mai marquera le début du mois').
        date_text = _DATE_VERB.sub("", before)
        date_text = re.sub(r"^(?:يكون|سيكون|تكون|ستكون)\s+", "", date_text)
    else:
        return None
    # Allow only a date, weekday or relative day with its ordinary grammar. A verb
    # or unrelated noun on this side means the date may belong to another activity.
    tokens = re.findall(r"[^\W\d_]+|\d+", date_text)
    if not tokens or any(word not in _DATE_WORDS and not word.isdecimal() for word in tokens):
        return None
    return effective_day(date_text, stated, published)


def _announcement_date(event: TargetEvent, candidate: ArticleCandidate, sentence: str,
                       article_mentions_foreign_country: bool) -> dt.date | None:
    clause = normalize_evidence_text(sentence)
    if (_FORECAST.search(clause) or _CONDITIONAL.search(clause) or _DENIAL.search(clause)
            or _FOREIGN.search(clause) or _FOREIGN_OFFICE.search(clause)
            or sentence.rstrip().endswith(("?", "؟"))):
        return None
    original_office = is_mufti_office_domain(candidate.source_domain) or candidate.provider == "manual_mufti_broadcast"
    authority = re.search(_MUFTI, clause)
    # A newspaper's country is insufficient when an article also covers foreign decisions.
    if article_mentions_foreign_country and not re.search(r"تونس|tunisi", clause):
        return None
    named_speaker = _ATTRIBUTION.search(clause)
    if not original_office:
        title = normalize_evidence_text(candidate.title)
        identified_in_title = re.search(_MUFTI, title) and _NATIONAL.search(title)
        if not authority or not (_NATIONAL.search(clause) or identified_in_title):
            return None
        if not named_speaker:
            return None
    elif not named_speaker:
        # The Office can quote other speakers and publish schedules or congratulations.
        # Without a named speaker, accept the direct declaration of an event day only.
        opening = re.match(
            r"^(?:(?:بلاغ|بيان|communique)(?: رسمي| officiel)?\s*[:：–-]\s*)?"
            r"(?:(?:نعلن|تقرر) (?:ان )?|(?:ف?ان |يكون |سيكون |يوم |le |l')?)"
            r"(?:غرة|اول ايام|عيد|غدا|بعد غد|اليوم|ال(?:اثنين|ثلاثاء|اربعاء|خميس|جمعة|سبت|احد)|"
            r"aid|ramadan|premier jour|debut|demain|apres[- ]demain|lundi|mardi|mercredi|jeudi|vendredi|samedi|dimanche|\d)", clause,
        )
        if not opening:
            return None

    # Text before "announced that" may date the announcement. Text after it dates the event.
    split = re.split(r"\b(?:ان|بان|فان|وان|انه|que)\b", clause, maxsplit=1)
    assertion = split[-1]
    stated = evidence_iso_date(candidate.statement_date)
    published = evidence_iso_date(candidate.published) if candidate.source_text else None
    if len(split) == 2:
        has_date, statement_day = written_date(split[0], published)
        if has_date and statement_day is None:
            return None
        if statement_day:
            stated = statement_day
    elif named_speaker:
        # Headline attributions can precede or follow a date. Remove only the
        # attribution matched above; preserve the assertion's subject and predicate.
        lead = clause[:named_speaker.start()].strip(" ,،:«»")
        if _SUBJECT_LEAD.fullmatch(lead) or lead in {"و", "ف"}:
            assertion = clause[named_speaker.end():]
        elif not clause[named_speaker.end():].strip(" .،,()«»"):
            assertion = lead
    # Discard a closing attribution that describes when a communiqué appeared.
    assertion = re.split(r"(?:،|,)\s*(?:وذلك وفق|وذلك حسب|وفق ما جاء|selon un communique)", assertion, maxsplit=1)[0]
    identifies_event = _EVENT_NAMES[event.key].search(assertion)
    month_start = event.key == "eid_adha" and _DHUL_HIJJA.search(assertion)
    bare_month = False
    if not identifies_event and event.key == "ramadan_start":
        identifies_event = re.search(
            r"(?:(?:شهر )?رمضان|\bramadan\b)(?=\s+(?:1[3-6]\d{2}\s+)?(?:س?يبدا|ينطلق|debut|commenc))",
            assertion,
        )
        bare_month = bool(identifies_event)
    if identifies_event and month_start:
        return None
    if identifies_event or month_start:
        offset = 9 if month_start else 0
        when = event_day(assertion, month_start or identifies_event, stated, published or stated, bare_month=bare_month)
    else:
        # A date attached to the observation describes the preceding evening. Only the
        # completion clause can tell us which civil day completes the preceding month.
        result_clause = re.split(r"\b(?:وعليه|وبالتالي|لذلك|par consequent|en consequence|donc)\b", assertion)[-1]
        last_day = _PREVIOUS_MONTH_END[event.key].search(result_clause)
        if not last_day:
            return None
        offset = 10 if event.key == "eid_adha" else 1
        when = event_day(result_clause, last_day, stated, published or stated)
    return when + dt.timedelta(days=offset) if when else None


def grounded_candidate_evidence(event: TargetEvent, hijri_year: int, candidate: ArticleCandidate) -> list[tuple[dt.date, str]]:
    """Keep the original sentence, including negations and the authority named by a reporting outlet."""
    if not candidate.source_text or candidate.provider.endswith("_derived"):
        return []
    body = candidate.source_text
    year_pattern = r"(?<!\d)(1[3-5]\d{2}|1600)(?!\d)"
    title = normalize_evidence_text(candidate.title)
    title_years = re.findall(year_pattern, title)
    if any(int(year) != hijri_year for year in title_years):
        return []
    article_text = normalize_evidence_text(body)
    # A quoted claim in a denial or correction needs a human to identify what
    # was withdrawn. Reading just the fluent affirmative quotation would invert it.
    if _DENIAL.search(title) or _DENIAL.search(article_text) or _CONDITIONAL.search(title):
        return []
    mentions_foreign = bool(_FOREIGN.search(article_text) or _FOREIGN_OFFICE.search(article_text))
    dateline = re.compile(r"^([^\W\d_]+(?:[ -][^\W\d_]+){0,2})\s*[,،:：-]\s*(?:\d{1,2}\s+[^()]{1,24}\(|بلاغ (?:دار|ديوان) الافتاء)")
    for line in body.splitlines():
        location = dateline.match(normalize_evidence_text(line))
        if location and location.group(1) not in {"tunis", "تونس"}:
            mentions_foreign = True
            break
    expected = baseline_date(hijri_year, event.hijri_month, event.hijri_day)
    older_year = any(int(year) != hijri_year for year in re.findall(year_pattern, article_text))
    archive = bool(re.search(r"\barchives?\b|ارشيف|اعادة نشر", article_text))
    evidence = []
    # Preserve dots inside numeric dates, and paragraph boundaries across unrelated reports.
    # An explicit consequence can follow a non-sighting announcement after a full stop.
    boundary = r"(?<=[.!?؟؛;])\s+(?!(?:وعليه|وبالتالي|لذلك|par consequent|en consequence|donc)\b)(?=\S)|[\r\n]+"
    for sentence in re.split(boundary, body, flags=re.IGNORECASE):
        sentence = sentence.strip()
        if not sentence:
            continue
        normalized = normalize_evidence_text(sentence)
        named_years = re.findall(year_pattern, normalized)
        if any(int(year) != hijri_year for year in named_years):
            continue
        # The publication year cannot date a yearless quote reproduced from an archive.
        if (older_year or archive) and not named_years and written_date(normalized, None)[1] is None:
            continue
        date = _announcement_date(event, candidate, sentence, mentions_foreign)
        # If the report explicitly names this Hijri year, an anomalous date merits a review.
        if date is not None and (named_years or title_years or abs((date - expected).days) <= 4):
            evidence.append((date, sentence))
    return evidence


def grounded_candidate_dates(event: TargetEvent, hijri_year: int, candidate: ArticleCandidate) -> set[dt.date]:
    return {date for date, _ in grounded_candidate_evidence(event, hijri_year, candidate)}


# A reviewer must explicitly attest a first-person broadcast. An ordinary TV article is a news report.
BROADCAST_DOMAINS = {"tunisiatv.tn", "radionationale.tn"}


def independent_reports(first: ArticleCandidate, second: ArticleCandidate) -> bool:
    first_origin = first.origin_domain or first.source_domain
    second_origin = second.origin_domain or second.source_domain
    if first.source_domain == second.source_domain or first_origin == second_origin:
        return False
    # Publishers sometimes remove the wire credit or change the headline. Compare body wording as well.
    def wording(article: ArticleCandidate) -> set[tuple[str, ...]]:
        text = article.source_text.removeprefix(article.title).strip() or article.source_text
        words = normalize_evidence_text(text).split()
        width = min(5, len(words))
        return {tuple(words[i:i + width]) for i in range(len(words) - width + 1)} if width else set()

    left, right = wording(first), wording(second)
    return bool(left and right and len(left & right) < 0.65 * min(len(left), len(right)))


def eligible_original(candidate: ArticleCandidate, allow_attested: bool) -> bool:
    source = classify_source(candidate.url, "")
    if not candidate.source_text or source.tier == "search_result" or candidate.source_domain != source.domain:
        return False
    if candidate.provider in {"publisher_article", "meteo_direct"}:
        return True
    if allow_attested and candidate.provider == "manual_mufti_broadcast":
        return source.domain in BROADCAST_DOMAINS
    return allow_attested and candidate.provider == "manual_transcript"


def sufficient_sources(reports: list[ArticleCandidate], *, allow_attested: bool = False) -> bool:
    """Check the origin and independence of reports whose text supports the same decision."""
    originals = [report for report in reports if eligible_original(report, allow_attested)]
    for report in originals:
        if (is_mufti_office_domain(report.source_domain) or report.source_domain in {"tap.info.tn", "meteo.tn"}
                or report.provider == "manual_mufti_broadcast"):
            return True
    return any(independent_reports(a, b) for i, a in enumerate(originals) for b in originals[i + 1:])


def assess_announcements(event: TargetEvent, hijri_year: int, candidates: list[ArticleCandidate],
                         *, allow_attested: bool = False, as_of: dt.date | None = None) -> dict[str, Any]:
    """Check the original statements, their dates and their independence; all decisions need human review."""
    evidence = []
    reports = []
    dates = set()
    for candidate in candidates:
        if not eligible_original(candidate, allow_attested):
            continue
        if as_of is not None and any(
            day and day > as_of for day in (evidence_iso_date(candidate.published), evidence_iso_date(candidate.statement_date))
        ):
            continue
        source = classify_source(candidate.url, "")
        reported_dates = set()
        for day, quote in grounded_candidate_evidence(event, hijri_year, candidate):
            if day in reported_dates:
                continue
            reported_dates.add(day)
            dates.add(day)
            evidence.append({"source": source.name, "domain": source.domain, "tier": source.tier,
                             "url": candidate.url, "quote": quote, "date": day.isoformat(), "provider": candidate.provider})
        if reported_dates:
            reports.append(candidate)
    conflict = len(dates) > 1
    accepted = False
    outside_window = False
    reason = "No Tunisian decision with a clear event date was found in the original sources."
    if conflict:
        reason = "Conflicting Tunisian decisions were reported for " + " and ".join(sorted(d.isoformat() for d in dates)) + "."
    elif dates:
        accepted = sufficient_sources(reports, allow_attested=allow_attested)
        reason = ("The source records Tunisia's decision." if accepted else
                  "A second independently reported account of the Mufti's decision is needed.")
        expected = baseline_date(hijri_year, event.hijri_month, event.hijri_day)
        if accepted and abs((next(iter(dates)) - expected).days) > MAX_PUBLISHED_OFFSET_DAYS:
            accepted = False
            outside_window = True
            reason = "The sources give a date outside the supported calendar range. Verify the year and the statement."
    return {"accepted": accepted, "selected_date": next(iter(dates)).isoformat() if len(dates) == 1 else None,
            "conflict": conflict, "outside_window": outside_window, "reason": reason, "rejection_reason": "" if accepted else reason, "evidence": evidence}


def append_validation_report(report_lines: list[str], validation: dict[str, Any]) -> None:
    report_lines.append(validation["reason"])
    for item in validation["evidence"]:
        # Render fetched text as a quotation and keep it out of link destinations.
        quote = html.escape(clean_text(item["quote"]))
        url = urllib.parse.quote(item["url"], safe=":/?#[]@!$&'()*+,;=%")
        report_lines.extend(["", f"- {item['source']} ({item['date']}): <{url}>", f"  <pre>{quote}</pre>"])
    report_lines.append("")


def update_override_file(
    repo_root: Path,
    event: TargetEvent,
    hijri_year: int,
    gregorian_date: str,
    dry_run: bool,
) -> bool:
    path = official_dates_path(repo_root, hijri_year)
    previous = read_json(path.read_bytes()) if path.exists() else None
    if previous is not None:
        data = previous.copy()
    else:
        data = {
            "hijriYear": hijri_year,
            "ramadanStart": None,
            "eidFitrDate": None,
            "eidAdhaDate": None,
            "lastUpdated": None,
        }
    validate_override_record(data, hijri_year)
    existing_date = data.get(event.override_field)
    if existing_date == gregorian_date:
        return False
    if existing_date not in (None, ""):
        raise ValueError(
            f"{path} already has {event.override_field}={existing_date}; refusing to overwrite with {gregorian_date}.",
        )
    if data.get(EVENT_TIMESTAMPS[event.override_field]):
        raise ValueError("This event was withdrawn. A maintainer must review a new announcement.")
    data["revision"] = next_revision(previous)
    updated = dt.datetime.now(dt.timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")
    for date_field, updated_field in EVENT_TIMESTAMPS.items():
        # A later Adha announcement must not make a retained Ramadan/Fitr date look newer.
        if updated_field not in data:
            data[updated_field] = data.get("lastUpdated") if data.get(date_field) else None
    data[event.override_field] = gregorian_date
    data[EVENT_TIMESTAMPS[event.override_field]] = updated
    data["lastUpdated"] = updated
    validate_override_record(data, hijri_year)
    check_transition(previous, data)
    validate_neighboring_records(repo_root, data, hijri_year)
    if dry_run:
        return True
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return True


def validate_override_record(data: Any, hijri_year: int) -> None:
    """Validate the same month-start spacing used by the app before publishing any anchor."""
    if not isinstance(data, dict) or type(data.get("hijriYear")) is not int or data["hijriYear"] != hijri_year:
        raise ValueError(f"Official-date record must have hijriYear={hijri_year}.")
    if not 1300 <= hijri_year <= 1600:
        raise ValueError(f"Hijri year {hijri_year} is outside the app calendar's supported range.")
    revision(data)
    check_metadata(data)
    anchors: list[tuple[int, dt.date, str]] = []
    for event in EVENTS.values():
        value = data.get(event.override_field)
        if value is None:
            continue
        if not isinstance(value, str) or not JSON_DATE_RE.fullmatch(value):
            raise ValueError(f"{event.override_field} must be an ISO date or null.")
        try:
            date = parse_iso_date(value)
        except ValueError as error:
            raise ValueError(f"Invalid {event.override_field}: {value}.") from error
        expected = baseline_date(hijri_year, event.hijri_month, event.hijri_day)
        if abs((date - expected).days) > MAX_PUBLISHED_OFFSET_DAYS:
            raise ValueError(f"{event.override_field}={value} is outside the {hijri_year} event window.")
        anchors.append((hijri_year * 12 + event.hijri_month, date - dt.timedelta(days=event.hijri_day - 1), event.override_field))
    validate_anchor_spacing(anchors)


def validate_anchor_spacing(anchors: list[tuple[int, dt.date, str]]) -> None:
    anchors = sorted(anchors)
    for (first_month, first_day, first_label), (last_month, last_day, last_label) in zip(anchors, anchors[1:]):
        months = last_month - first_month
        days = (last_day - first_day).days
        if not 29 * months <= days <= 30 * months:
            raise ValueError(f"{first_label} and {last_label} cannot be joined by {months} Hijri month(s) of 29 or 30 days ({days} days apart).")


def validate_neighboring_records(repo_root: Path, incoming: dict[str, Any], hijri_year: int) -> None:
    anchors: list[tuple[int, dt.date, str]] = []
    for year in (hijri_year - 1, hijri_year, hijri_year + 1):
        if year == hijri_year:
            record = incoming
        else:
            path = official_dates_path(repo_root, year)
            if not path.exists():
                continue
            record = read_json(path.read_bytes())
        validate_override_record(record, year)
        for event in EVENTS.values():
            if record.get(event.override_field) is not None:
                date = parse_iso_date(record[event.override_field]) - dt.timedelta(days=event.hijri_day - 1)
                anchors.append((year * 12 + event.hijri_month, date, f"{year}.{event.override_field}"))
    validate_anchor_spacing(anchors)


def official_dates_path(repo_root: Path, hijri_year: int) -> Path:
    return repo_root / "data" / "official-islamic-dates" / f"{hijri_year}.json"


def write_reports(args: argparse.Namespace, report_lines: list[str]) -> None:
    content = "\n".join(report_lines).strip() + "\n"
    if args.pr_body:
        path = Path(args.pr_body)
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")
    summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary_path:
        with open(summary_path, "a", encoding="utf-8") as summary:
            summary.write(content)
            summary.write("\n")


if __name__ == "__main__":
    raise SystemExit(main())
