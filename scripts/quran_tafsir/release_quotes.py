"""Identify verbatim marked Quran quotations for the memorization answer gate.

The index follows the app's Madani numbering, including passages that cross a
verse or printed page. Matching adds references only. The author's text and all
explicit references supplied by the edition adapter remain intact.
"""

from collections import defaultdict
from functools import lru_cache
import re
import unicodedata


QUOTATION = re.compile(r"﴿([^﴿﴾]+)﴾|\{([^{}]+)\}|«([^«»]+)»")
ELLIPSIS = re.compile(r"…+|\.{2,}")
ARABIC_WORD = re.compile(r"[ء-غف-ي]+")
SPELLING = str.maketrans({"ـ": "", "ٱ": "ا", "ى": "ي", "ے": "ي", "ۥ": "", "ۦ": ""})


def _words(text):
    letters = "".join(c for c in unicodedata.normalize("NFKD", text) if not unicodedata.combining(c))
    return tuple(ARABIC_WORD.findall(letters.translate(SPELLING)))


class QuranQuoteIndex:
    def __init__(self, index):
        self.streams = []
        self.starts = defaultdict(list)
        for spelling in ("searchText", "text"):
            chapters = defaultdict(list)
            for row in index["entries"]:
                if not row["ayah"]:
                    # Most surahs open with the same unnumbered basmala. Its four
                    # words alone do not identify the numbered verse in al-Naml.
                    continue
                words = _words(row.get(spelling) or row["text"])
                chapters[row["surah"]].extend((word, row["ayah"]) for word in words)
            for surah, words_with_verses in chapters.items():
                words, ayahs = zip(*words_with_verses)
                stream_id = len(self.streams)
                self.streams.append((surah, words, ayahs))
                for offset, pair in enumerate(zip(words, words[1:])):
                    self.starts[pair].append((stream_id, offset))

    @lru_cache(maxsize=8192)
    def _matches(self, words):
        if len(words) < 2 or words == _words("بسم الله الرحمن الرحيم"):
            return frozenset()
        found = set()
        for stream, start in self.starts.get(words[:2], ()):
            surah, text, ayahs = self.streams[stream]
            end = start + len(words)
            if text[start:end] != words:
                continue
            first, last = ayahs[start], ayahs[end - 1]
            if len(words) == 2:
                # Two ordinary words often recur in a commentary. Require a
                # complete verse for a short match, even if this pair is unique.
                if start and ayahs[start - 1] == first or end < len(text) and ayahs[end] == last:
                    continue
            found.add((surah, first, last))
        return frozenset(found)

    def matches(self, text):
        """Possible (surah, first Madani ayah, last Madani ayah) spans for these words."""
        return self._matches(_words(text))

    def annotate(self, unit, surah):
        cited = set(unit.get("quotedVerses", ()))
        for match in QUOTATION.finditer(unit["text"]):
            quote = next(value for value in match.groups() if value is not None)
            for part in ELLIPSIS.split(quote):
                matches = self._matches(_words(part))
                if len(matches) > 1:
                    # Multiple occurrences represent an ambiguous attribution. A
                    # passage's own numbered verses, or the subject surah of an
                    # introduction, can disambiguate an occurrence.
                    matches = {
                        (chapter, first, last) for chapter, first, last in matches
                        if chapter == surah and (unit.get("kind") == "intro" or
                                                  first <= unit["to"] and last >= unit["from"])
                    }
                if len(matches) == 1:
                    chapter, first, last = next(iter(matches))
                    cited.update(f"{chapter}:{ayah}" for ayah in range(first, last + 1))
        if not cited:
            return unit
        return dict(unit, quotedVerses=sorted(cited, key=lambda ref: tuple(map(int, ref.split(":")))))
