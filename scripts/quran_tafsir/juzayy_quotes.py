"""Resolve the OpenITI edition's marked Ibn Juzayy quotations to the local Qaloun mushaf."""
from collections import Counter, defaultdict
from functools import lru_cache
from importlib.util import module_from_spec, spec_from_file_location
import json
from pathlib import Path
import re
import unicodedata


_MARKED = re.compile(r"\{([^{}]+)\}")
_STRUCTURE = re.compile(r"\n~~|\b(?:ms\d+|PageV\d+P\d+)\b")
_PRINT = str.maketrans({"ٱ": "ا", "ے": "ي", "ـ": "", "ۡ": "ْ", "ࣱ": "ٌ", "ٞ": "ٌ",
                        "ࣲ": "ٍ", "ٖ": "ٍ", "ࣰ": "ً", "ٗ": "ً"})
_VOICE = re.compile(
    r"قرأ|قرئ|قراء|قارئ|قريء|يروى|(?:^|\s)(?:[وف]?(?:روي|روى|يروي|رووا)|حديث|الحديث|رواية|الرواية|"
    r"رسول|الرسول|النبي|عن|صلى|نافع|عاصم|حفص|حمزة|الكسائي|ورش|قالون|الأعمش|أبي عمرو|"
    r"مصحف|المصحف|بحرف|القراء|وروي|وروى|يروى|بالتاء|بالياء|بالنون|بالألف|"
    r"بفتح|بالفتح|بضم|بالضم|بكسر|بالكسر|بتشديد|بالتشديد|بالتخفيف|بإسكان|بالإسكان)\b"
)
_VOWELS = set("ًٌٍَُِّْ")


@lru_cache(maxsize=160000)
def _form(token):
    """Keep every consonant and any explicitly supplied vowel on its own letter."""
    word = unicodedata.normalize("NFC", token.translate(_PRINT))
    letters, marks = [], []
    for c in word:
        if unicodedata.category(c).startswith("L") and c not in "ۥۦ":
            letters.append(c)
            marks.append(set())
        elif c in _VOWELS and marks:
            marks[-1].add(c)
        elif c in "\u0653\u0654\u0655":
            # Do not equate an unseated hamza with a missing consonant.
            if marks and c in "\u0654\u0655":
                marks[-1].add(c)
    return "".join(letters), tuple(frozenset(m) for m in marks)


def _wordforms(token):
    # A superscript alif may be written as an ordinary alif in the source edition.
    simple = _form(token)
    expanded = _form(token.replace("ٰ", "ا"))
    return (simple,) if expanded == simple else (simple, expanded)


def _compatible(source, target):
    return any(s[0] == t[0] and all(a <= b for a, b in zip(s[1], t[1]))
               for s in source for t in target)


def _protected_context(raw, start, end):
    prefix = raw[:start]
    if (prefix.count('"') % 2 or prefix.count("«") > prefix.count("»") or
            prefix.count("@QB@") > prefix.count("@QE@")):
        return True
    # The edition often identifies an external verse immediately after its
    # quotation. Even if its phrase also occurs in the current passage, leave
    # the source's documented attribution in control.
    if re.match(r"[\s#~،.,:؛-]*\[[^\]\n]*\d[^\]\n]*\]", raw[end:]):
        return True
    paragraph_start = raw.rfind("\n\n", 0, start)
    paragraph_end = raw.find("\n\n", end)
    after = raw[end:] if paragraph_end < 0 else raw[end:paragraph_end]
    # Include the introducer of a new paragraph of direct speech, even when the
    # scholar's text puts the attribution on the preceding line.
    before = raw[max(0, paragraph_start - 160):start] if paragraph_start >= 0 else raw[:start]
    context = unicodedata.normalize("NFC", before + " " + after)
    context = "".join(c for c in context if not unicodedata.category(c).startswith("M"))
    return any(c in context for c in '"«»') or _VOICE.search(context) is not None


class JuzayyQuoteResolver:
    def __init__(self, research: Path, repository: Path):
        index = json.loads((repository / "android-app/app/src/main/assets/quran/index.json")
                           .read_text(encoding="utf-8"))
        spec = spec_from_file_location("mushaf_text", repository / "scripts/mushaf_text/mushaf_text.py")
        renderer = module_from_spec(spec)
        spec.loader.exec_module(renderer)
        word_map = json.loads((research / "round2/gharib/out/hafs_qaloun_words.json")
                              .read_text(encoding="utf-8-sig"))
        aligned = {}
        for verse in word_map.values():
            for ref, offset, difference, _hafs, qaloun in verse.values():
                if offset is not None:
                    aligned[ref, offset] = (difference, qaloun)
        self.tokens = []
        self.by_ref = defaultdict(list)
        self.by_initial = defaultdict(list)
        for entry in index["entries"]:
            ref = f"{entry['surah']}:{entry['ayah']}"
            if entry["ayah"] == 0 and entry["surah"] != 1:
                continue
            raw_words = entry["text"].split()
            for raw, displayed in zip(raw_words, renderer.words(raw_words)):
                forms = _wordforms(raw)
                if not displayed or not forms[0][0]:
                    continue
                offset = len(self.by_ref[ref])
                difference, mapped = aligned.get((ref, offset), (None, None))
                safe = difference in {"same", "usul"} and mapped == raw
                idx = len(self.tokens)
                self.tokens.append((entry["surah"], ref, forms, displayed, safe))
                self.by_ref[ref].append(idx)
                for letters in {v[0] for v in forms}:
                    self.by_initial[letters].append(idx)
        self.stats = Counter()

    def _matches(self, targets, positions, end=None):
        result = []
        for i in positions:
            limit = i + len(targets)
            if limit > (len(self.tokens) if end is None else end):
                continue
            if self.tokens[i][0] != self.tokens[limit - 1][0]:
                continue
            if all(_compatible(w, self.tokens[j][2]) for j, w in enumerate(targets, i)):
                result.append(i)
        return result

    def mark(self, raw, surah, ayahs):
        """Return marked-up passage and all uniquely located exposure references.

        The caller retains its edition formatter for braces we leave unmodified.
        """
        indices = [i for a in ayahs for i in self.by_ref.get(f"{surah}:{a}", ())]
        exposed = set()

        def mark_one(m):
            text = _STRUCTURE.sub(" ", m[1]).strip()
            if not text or any(unicodedata.category(c)[0] not in "LMZ" and c not in "\n\r\t"
                               for c in text):
                self.stats["unresolved"] += 1
                return m[0]
            targets = [_wordforms(t) for t in text.split()]
            if any(not t[0][0] for t in targets):
                self.stats["unresolved"] += 1
                return m[0]
            hits = self._matches(targets, indices, indices[-1] + 1) if indices else []
            if hits and indices[-1] - indices[0] + 1 != len(indices):
                allowed = set(indices)
                hits = [i for i in hits if all(j in allowed for j in range(i, i + len(targets)))]
            if len(hits) != 1:
                # An uncited passage from another surah can still reveal a due
                # memorization answer. Account for unique long matches, keeping
                # their edition wording intact for later editorial review.
                if not hits and len(targets) >= 4:
                    positions = {i for key, _ in targets[0] for i in self.by_initial.get(key, ())}
                    global_hits = self._matches(targets, positions)
                    if len(global_hits) == 1:
                        start = global_hits[0]
                        exposed.update(t[1] for t in self.tokens[start:start + len(targets)])
                        self.stats["located_external"] += 1
                        return m[0]
                self.stats["unresolved"] += 1
                return m[0]
            span = self.tokens[hits[0]:hits[0] + len(targets)]
            exposed.update(t[1] for t in span)
            if not all(t[4] for t in span) or _protected_context(raw, m.start(), m.end()):
                self.stats["preserved_context_or_reading"] += 1
                return m[0]
            self.stats["rendered_local"] += 1
            return "﴿" + " ".join(t[3] for t in span) + "﴾"

        return _MARKED.sub(mark_one, raw), exposed
