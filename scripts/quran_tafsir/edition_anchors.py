"""Locate a verse's explicitly discussed words in an edition's unchanged prose."""

import re
import unicodedata

if __package__:
    from .release_quotes import QUOTATION
else:
    from release_quotes import QUOTATION


# Ibn Ashur's unvowelled Tunis edition regularly introduces a lemma using
# «قوله تعالى» or «قوله:» without typographical quotation marks.
CUE = re.compile(r"(?<!\w)[وفبلك]?قوله(?:\s+تعالى\b)?\s*[:：]?\s+")
WORD = re.compile(r"[ء-غف-ٰٟ-ۓۖ-ۭ࣓-ࣿ]+")
OTHER_VOICE = re.compile(
    r"قراءة|وقرأ|فقرأ|(?:^|\s)قرأ|قرئ|رواية|الروايات|الحديث|روى|روي|رواه|"
    r"الشاعر|رسول الله|النبي|عليه السلام|عليه وسلم"
)


def contextual(text, start, end):
    """Omit discussions of transmission and stand-alone printed headings."""
    vicinity = text[max(0, start - 65):min(len(text), end + 42)]
    plain = "".join(c for c in unicodedata.normalize("NFC", vicinity) if not unicodedata.combining(c))
    if OTHER_VOICE.search(plain):
        return False
    left = text.rfind("\n", 0, start) + 1
    right = text.find("\n", end)
    surrounding = text[left:start] + text[end:right if right >= 0 else len(text)]
    return WORD.search(QUOTATION.sub("", surrounding)) is not None


def _single_verse(matches, surah, unit):
    if len(matches) != 1:
        return None
    chapter, first, last = next(iter(matches))
    if chapter == surah and unit["from"] <= first == last <= unit["to"]:
        return first
    return None


def _cue_spans(body, index):
    for cue in CUE.finditer(body):
        # Restrict a bare lemma to contiguous words after the cue. A comma,
        # bracket or paragraph boundary ends it even if later words also match.
        pos = cue.end()
        ends = []
        for _ in range(16):
            word = WORD.match(body, pos)
            if not word:
                break
            ends.append(word.end())
            pos = word.end()
            while pos < len(body) and body[pos] in (" ", "\t", "\u00a0"):
                pos += 1
        for end in reversed(ends[2:]):
            matches = index.matches(body[cue.end():end])
            if matches:
                if len(matches) == 1 and contextual(body, cue.start(), end):
                    yield next(iter(matches)), cue.end(), end
                break


def annotate_commentary_anchors(unit, surah, quote_index):
    """Return a unit with Unicode-safe highlights; reviewed offsets take precedence."""
    body = unit["text"]
    grouped = unit.get("kind", "passage") == "passage" and unit["from"] < unit["to"]
    candidates = []
    if grouped:
        for match in QUOTATION.finditer(body):
            group = match.lastindex
            ayah = _single_verse(quote_index.matches(match[group]), surah, unit)
            if ayah is not None and contextual(body, match.start(), match.end()):
                candidates.append((ayah, *match.span(group)))
    # The same introductory formula also cites other verses. Keep those
    # references for the memorization gate without presenting them as the
    # passage's explanation of the currently selected verse.
    cited = set(unit.get("quotedVerses", ()))
    for (chapter, first, last), start, end in _cue_spans(body, quote_index):
        cited.update(f"{chapter}:{v}" for v in range(first, last + 1))
        if grouped and chapter == surah and first == last and unit["from"] <= first <= unit["to"]:
            candidates.append((first, start, end))
    if len(cited) != len(unit.get("quotedVerses", ())):
        unit = dict(unit, quotedVerses=sorted(cited, key=lambda ref: tuple(map(int, ref.split(":")))))
    if not candidates:
        return unit
    highlights = list(unit.get("highlights", ()))
    seen = {h["ayah"] for h in highlights}
    for ayah, start, end in sorted(candidates, key=lambda hit: hit[1]):
        if ayah in seen:
            continue
        # Kotlin AnnotatedString uses UTF-16 offsets.
        highlights.append({"ayah": ayah, "start": len(body[:start].encode("utf-16-le")) // 2,
                           "end": len(body[:end].encode("utf-16-le")) // 2})
        seen.add(ayah)
    return dict(unit, highlights=highlights)
