"""Read the original publisher's article and its publication metadata with the standard library."""

from __future__ import annotations

import dataclasses
import datetime as dt
import re
from html.parser import HTMLParser
from urllib.parse import urlsplit
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError


@dataclasses.dataclass(frozen=True)
class ArticlePage:
    title: str
    text: str
    published: str | None
    origin_domain: str


# Group explicit wire credits even when two local outlets reword the same dispatch.
_CREDITS = (
    ("tap.info.tn", r"TAP|وات|وكالة تونس [أإا]فريقيا لل[أا]نباء|Tunis Afrique Presse"),
    ("reuters.com", r"Reuters|رويترز"),
    ("afp.com", r"AFP|Agence France[- ]Presse|وكالة فرانس برس|فرانس برس"),
    ("apnews.com", r"AP|Associated Press|أسوشيتد برس"),
    ("mosaiquefm.net", r"Mosa[iï]que(?: FM)?|موزاييك(?: أف أم)?"),
    ("jawharafm.net", r"Jawhara(?: FM)?|الجوهرة أف أم"),
    ("businessnews.com.tn", r"Business News|بزنس نيوز"),
    ("lapresse.tn", r"La Presse de Tunisie"),
    ("tuniscope.com", r"Tuniscope|توني سكوب"),
)


def credited_origin(text: str) -> str:
    """Identify attribution to an originating wire/outlet rather than an incidental mention."""
    for domain, names in _CREDITS:
        name = rf"(?:{names})"
        # News desks also use a city and a wire slug, e.g. "تونس ـ وات ـ".
        if re.search(rf"^[^.!?؟؛:\n]{{0,80}}?[-–—ـ/|]+[ \t]*{name}[ \t]*[-–—ـ/:|]+",
                     text, re.I | re.M):
            return domain
        if re.search(
            rf"(?:\(\s*{name}\s*\)|(?:المصدر|نقلا عن|نقلًا عن|حسب ما (?:أوردته|نقلته)|"
            rf"(?:كما )?(?:نقلت|ذكرت|أوردت|أفادت)|"
            rf"بحسب|وفق(?:اً|ا)? ل|source|avec|d['’]après|selon|via|reporting by|according to)"
            rf"\s*[:：\-]?\s*(?:l['’]|la |وكالة )?{name}(?!\w))", text, re.I,
        ):
            return domain
        if re.search(rf"(?:^|\n)\s*{name}\s*$", text, re.I):
            return domain
    return ""


@dataclasses.dataclass
class _Node:
    tag: str
    attrs: dict[str, str]
    children: list[_Node | str] = dataclasses.field(default_factory=list)

    @property
    def classes(self) -> set[str]:
        return set(self.attrs.get("class", "").casefold().split())


_VOID = set("area base br col embed hr img input link meta param source track wbr".split())
_IGNORE_TAGS = set("script style nav aside footer button svg noscript template iframe".split())
_IGNORE_CLASS = re.compile(
    r"(?:^|[\s_-])(?:related|recommended|similars|sidebar|nav|footer|breadcrumb|"
    r"comments?|advert|share|social-links|outbrain|teaser)(?:$|[\s_-])", re.I,
)


class _Document(HTMLParser):
    def __init__(self):
        super().__init__()
        self.root = _Node("", {})
        self.stack = [self.root]
        self.meta: dict[str, str] = {}

    def handle_starttag(self, tag, attrs):
        values = {key: value or "" for key, value in attrs}
        if tag == "meta" and not any(node.tag == "body" for node in self.stack):
            key = values.get("property") or values.get("name") or values.get("itemprop", "")
            self.meta.setdefault(key.lower(), values.get("content", "").strip())
        node = _Node(tag, values)
        self.stack[-1].children.append(node)
        if tag not in _VOID:
            self.stack.append(node)

    def handle_endtag(self, tag):
        for i in range(len(self.stack) - 1, 0, -1):
            if self.stack[i].tag == tag:
                del self.stack[i:]
                break

    def handle_data(self, data):
        self.stack[-1].children.append(data)


def _visible(node: _Node) -> bool:
    attrs = node.attrs
    return (node.tag not in _IGNORE_TAGS and "hidden" not in attrs
            and attrs.get("aria-hidden", "").lower() != "true"
            and not _IGNORE_CLASS.search(attrs.get("class", "") + " " + attrs.get("id", "")))


def _contents(root: _Node):
    stack = [root]
    while stack:
        part = stack.pop()
        if isinstance(part, str):
            yield part
        elif _visible(part):
            yield part
            stack.extend(reversed(part.children))


def _text(root: _Node) -> str:
    # A newline preserves article paragraphs and closing wire credits for consumers.
    parts = []
    for part in _contents(root):
        if isinstance(part, str):
            parts.append(part)
        elif part.tag in {"p", "br", "li", "tr", "h1", "h2"}:
            parts.append("\n")
    return "\n".join(" ".join(line.split()) for line in "".join(parts).splitlines() if line.strip())


def tunis_day(timestamp: dt.datetime) -> dt.date | None:
    """Interpret a publisher's local timestamp or convert a timestamp with a known offset."""
    if timestamp.utcoffset() is None:
        return timestamp.date()
    try:
        zone = ZoneInfo("Africa/Tunis")
    except ZoneInfoNotFoundError:
        # Windows Python can lack IANA data. Tunisia has used UTC+1 year-round since 2009.
        if timestamp.year < 2009:
            return None
        zone = dt.timezone(dt.timedelta(hours=1))
    return timestamp.astimezone(zone).date()


def _publication_date(value: str) -> str | None:
    if not value:
        return None
    try:
        day = tunis_day(dt.datetime.fromisoformat(value.strip()))
        return day.isoformat() if day is not None else None
    except ValueError:
        pass
    # TAP uses day/month/year, and Tunisian National Radio uses year.month.day.
    for pattern, format_ in ((r"\d{2}/\d{2}/\d{4}", "%d/%m/%Y"), (r"\d{4}\.\d{2}\.\d{2}", "%Y.%m.%d")):
        match = re.match(rf"({pattern})(?:\b|$)", value.strip())
        if match:
            try:
                return dt.datetime.strptime(match[1], format_).date().isoformat()
            except ValueError:
                return None
    return None


_BODY_CLASSES = {"entry-content", "post-content", "article-content", "article-body",
                 "td-post-content", "story-body", "newsitemtextforarticle"}


def parse_article(html_text: str, url: str) -> ArticlePage | None:
    """Return the article at this URL. A directory, homepage or unrecognized template gives None."""
    path = urlsplit(url).path.strip("/")
    if not path or path in {"ar", "en", "fr"}:
        return None
    doc = _Document()
    doc.feed(html_text)
    doc.close()
    nodes = [node for node in _contents(doc.root) if isinstance(node, _Node)]
    articles = [node for node in nodes if node.tag == "article"]
    if len(articles) > 1:
        return None
    scoped = ([n for n in _contents(articles[0]) if isinstance(n, _Node)] if articles else nodes)
    bodies = [n for n in scoped if "articlebody" in n.attrs.get("itemprop", "").lower().split()
              or _BODY_CLASSES & n.classes]
    if len(bodies) > 1:
        # Some publishers nest entry-content and articleBody around the same story.
        nested = {id(child) for child in _contents(bodies[0])}
        if not all(id(other) in nested for other in bodies):
            return None
        bodies = bodies[-1:]
    if not bodies and articles:
        bodies = [n for n in scoped if n.classes & {"field--name-body", "field--name-field-sous-titre-art-direction", "desc"}]
        if not bodies:
            bodies = articles
    if len(bodies) != 1:
        return None
    title = " ".join(doc.meta.get("og:title", "").split())
    if not title:
        heading = next((n for n in scoped if n.tag == "h1"), None)
        if heading is None:
            heading = next((n for n in nodes if n.tag == "title"), None)
        title = _text(heading) if heading else ""
    text = _text(bodies[0])
    if not text and "newsitemtextforarticle" in bodies[0].classes:
        # TAP sometimes leaves its article body empty but displays its own lead above it.
        leads = [n for n in scoped if "newsitemcaption" in n.classes]
        if len(leads) == 1:
            text = _text(leads[0])
    if not title or not text or text.strip() == title.strip():
        return None
    date = _publication_date(doc.meta.get("article:published_time", "") or doc.meta.get("datepublished", ""))
    if date is None:
        for node in scoped:
            if node.tag == "time" or "newsitemtext" in node.classes or node.attrs.get("itemprop", "").lower() == "datepublished":
                date = _publication_date(node.attrs.get("datetime") or node.attrs.get("content") or _text(node))
                if date:
                    break
    return ArticlePage(title, text, date, credited_origin(text))
