"""Locate Ibn Ashur's native subpassages using the indexed edition solely as an alignment aid."""

from collections import defaultdict
from itertools import groupby
import json
from pathlib import Path
import re
import unicodedata


_ASHUR_LETTERS = re.compile(r"[\u0621-\u063a\u0641-\u064a\u0671\u06cc\u06d2\u06d3\u0640\u064b-\u065f\u0670\u06d6-\u06ed\u08d3-\u08ff]+")
_ASHUR_SEARCH = str.maketrans("آأإٱىئؤةیکےۓ", "ااااييوهيكيي")
_ASHUR_REF = re.compile(r"(?:\(\s*(?:p|ص)\s*[-:]\s*\d+\s*\)|صفحة\s+\d+)")
_ASHUR_QUOTED_REF = re.compile(r"\[([^\[\]:\n]{1,38}):\s*(\d+)\]")


def _ashur_tokens(text):
    # The digital print and the verse index use different punctuation and Arabic vowel signs.
    for token in _ASHUR_LETTERS.findall(unicodedata.normalize("NFC", text)):
        glyphs = "".join(c for c in token if unicodedata.category(c).startswith("L") and c != "ـ")
        if glyphs:
            yield glyphs.translate(_ASHUR_SEARCH)


def _ashur_imlai(word):
    return (word.replace("ا", "").replace("صلوه", "صله").replace("حيوه", "حيه")
            .replace("زكوه", "زكه").replace("ء", "") or word)


def _ashur_lemma(raw):
    # A prefatory text or a remark may quote many verses. Only a leading lemma is evidence
    # for the beginning of a section. Volume/surah headings can precede the first quote.
    raw = _ASHUR_REF.sub("", raw, count=2).lstrip()
    first = raw.find("﴿")
    end = raw.find("﴾", first + 1)
    if first < 0 or end < 0:
        return ()
    prefix = tuple(_ashur_tokens(raw[:first]))
    basmala = ("بسم", "الله", "الرحمن", "الرحيم")
    if prefix[:4] == basmala:
        prefix = prefix[4:]
    if prefix and not (len(prefix) <= 4 and prefix[0] == "سوره"):
        return ()
    return tuple(_ashur_tokens(raw[first+1:end]))


def _ashur_prefix_pos(needle, candidates):
    """Prefer the entire lemma; allow an exact, distinctive phrase at its beginning."""
    if not needle:
        return None
    for length in dict.fromkeys([len(needle), min(len(needle), 8), min(len(needle), 5),
                                 min(len(needle), 3)]):
        prefix = needle[:length]
        if length < len(needle) and (length < 3 or len("".join(prefix)) < 8):
            continue
        found = [pos for pos, tokens in candidates if tokens[:length] == prefix]
        if len(found) == 1:
            return found[0]
    return None


def _ashur_paragraphs(text):
    paragraphs = []
    for match in re.finditer(r"[^\n]+", text):
        line = match[0]
        if line.strip():
            # The length cap covers the longest heading. Truncated candidates can match only
            # the shorter-prefix branch. Their position is always in the original master.
            words = tuple(_ashur_imlai(w) for w in _ashur_tokens(line[:2200]))
            if words:
                paragraphs.append((match.start(), words))
    return paragraphs


def _ashur_word_pos(lemma, candidates, word_text):
    if not lemma:
        return None
    # Concatenation also handles spellings whose token boundaries differ, e.g. يا أيها.
    needle = "".join(_ashur_imlai(w) for w in lemma)
    if not needle:
        return None
    lengths = list(dict.fromkeys([len(lemma), min(len(lemma), 8), min(len(lemma), 5),
                                  min(len(lemma), 3)]))
    for length in lengths:
        prefix = "".join(_ashur_imlai(w) for w in lemma[:length])
        if length < len(lemma) and (length < 3 or len(prefix) < 8):
            continue
        hits = []
        for pos in candidates:
            matched = ""
            for token in word_text[pos:pos+length*3+2]:
                matched += token
                if len(matched) >= len(prefix):
                    break
            if matched == prefix:
                hits.append(pos)
        if len(hits) == 1:
            return hits[0]
    return None


def _ashur_quotations(raw, names, kufi_to_madani):
    refs = set()
    for match in _ASHUR_QUOTED_REF.finditer(raw):
        n = names.get("".join(_ashur_tokens(match[1])))
        if n:
            for local in kufi_to_madani.get((n, int(match[2])), ()):
                refs.add((n, local))
    return refs


def native_ashur_units(surah, rows, indexed, kufi_to_madani, verse_tokens, stats=None,
                       *, surah_names=None):
    """Return lossless units in source order. fromWord/toWord are one-based and inclusive.

    rows contain kufiFrom, kufiTo, heading, text, volume and page from the native print.
    indexed is this surah's QUL list of {surah,ayah,text}. verse_tokens maps each local
    numbered verse (including al-Fatiha's unnumbered basmala) to its raw mushaf words.
    The indexed text never enters the output. An uncertain subdivision keeps the parent
    passage intact. The native section's verified Kufi interval always remains navigable.
    """
    key_pos, positions, word_text = defaultdict(list), [], []
    for verse, words in sorted(verse_tokens.items()):
        if verse == 0 and surah != 1:
            continue
        for word, token in enumerate(words, 1):
            key_pos[verse].append(len(positions))
            positions.append((verse, word))
            word_text.append("".join(_ashur_imlai(w) for w in _ashur_tokens(token)))
    # Each effective QUL subpassage may be indexed once under each of several Kufi keys.
    headings = []
    names = {"".join(_ashur_tokens(v)):k for k,v in (surah_names or {}).items()}
    references = defaultdict(set)
    for text, records in groupby(indexed, key=lambda r: r["text"]):
        keys = [row["ayah"] for row in records]
        headings.append((keys[0], keys[-1], _ashur_lemma(text)))
        if names:
            source = text
            if keys[-1] == indexed[-1]["ayah"] and surah < 114:
                # Many indexed copies append the next introduction to the prior last verse.
                # Drop its references from that verse's exposure set.
                title_pos = re.search(r"(?:^|\n)\s*(?:[(*][^\n]{1,22}[)*])?\s*ب[ِ]?س[ْ]?م[ِ]?\s+الل", source)
                if title_pos and title_pos.start() > 0:
                    source = source[:title_pos.start()]
            quoted = _ashur_quotations(source, names, kufi_to_madani)
            for key in keys:
                references[key].update(quoted)
    result = []
    def count(k):
        if stats is not None:
            stats[k] += 1
    for native_i, row in enumerate(rows, 1):
        lo, hi, text = row["kufiFrom"], row["kufiTo"], row["text"]
        allowed = {v for k in range(lo, hi + 1) for v in kufi_to_madani[surah, k]}
        first_local, last_local = min(allowed), max(allowed)
        first_word = key_pos[first_local][0]
        last_word = key_pos[last_local][-1]
        # The indexing table supports a verse range. A word boundary additionally
        # requires positive evidence from the lemma, or the boundary of a whole verse.
        start = None
        own_heading = tuple(_ashur_tokens(row["heading"]))
        if own_heading:
            start = _ashur_word_pos(own_heading, key_pos[first_local], word_text)
        starts = [(0, lo, first_word if start is None else start, start is not None)]
        paragraphs = None
        for first_kufi, last_kufi, lemma in headings:
            if not (lo < first_kufi <= last_kufi <= hi):
                continue
            count("indexedInternal")
            if not lemma:
                count("missingIndexedLemma")
                continue
            if paragraphs is None:
                paragraphs = _ashur_paragraphs(text)
            body_offset = _ashur_prefix_pos(tuple(_ashur_imlai(w) for w in lemma), paragraphs)
            if body_offset is None or body_offset <= starts[-1][0]:
                count("noUniquePrintParagraph")
                continue
            at_verses = {v for k in range(first_kufi,last_kufi+1) for v in kufi_to_madani[surah,k]}
            word = _ashur_word_pos(lemma, sorted(p for a in at_verses for p in key_pos[a]), word_text)
            if word is None or word <= starts[-1][2]:
                count("noUniqueMushafHeading")
                continue
            starts.append((body_offset, first_kufi, word, True))
            count("matchedInternal")
        if starts[-1][2] > last_word:
            raise ValueError(f"Invalid native range at {surah}/{native_i}")
        for i, (begin, first_kufi, start_at, confident) in enumerate(starts):
            last = i+1 == len(starts)
            end, end_at = (len(text),last_word) if last else (starts[i+1][0], starts[i+1][2]-1)
            unit_text = text[begin:end].strip()
            if not unit_text:
                raise ValueError(f"Empty native passage in {surah}/{native_i}/{i}")
            first_verse, from_word = positions[start_at]
            end_verse, to_word = positions[end_at]
            if first_verse == 0 and end_verse > 0:
                raise ValueError("The opening basmala must have its own native unit")
            record = {"id": f"ashur-{surah}-{native_i}-{first_kufi}", "from": first_verse, "to": end_verse,
                      "text": unit_text, "kind": "passage"}
            if confident:
                record["fromWord"] = from_word
            if not last:
                record["toWord"] = to_word
            cited = _ashur_quotations(unit_text, names, kufi_to_madani)
            for cited_surah, cited_kufi in row.get("citationsKufi", ()):
                cited.update((cited_surah, local) for local in
                             kufi_to_madani.get((cited_surah, cited_kufi), ()))
            next_key = hi + 1 if last else starts[i + 1][1]
            for key in range(first_kufi, next_key):
                cited.update(references[key])
            if cited:
                record["quotedVerses"] = [f"{s}:{a}" for s, a in sorted(cited)]
            if row.get("volume") and row.get("page"):
                volume, page = row["volume"], row["page"]
                for offset, v, p in row.get("pageOffsets", ()):
                    if offset <= begin:
                        volume, page = v, p
                    else:
                        break
                record["citation"] = f"التحرير والتنوير · ابن عاشور · ج {volume}، ص {page}"
            result.append(record)
            count("units")
        count("printSections")
    return result


def _ashur_intros(folder, names, kufi_to_madani):
    if __package__:
        from .ingest_ashur import FOOTNOTE, display_text, native_sections
    else:
        from ingest_ashur import FOOTNOTE, display_text, native_sections
    master = json.loads((folder / "shamela-9776-turath.json").read_bytes())["pages"]
    indices = json.loads((folder / "indexes.json").read_bytes())["indexes"]
    sections, starts = native_sections(master, indices)
    ends = {}
    for surah, _, _, position in sections:
        ends.setdefault(surah, position)
    titles = {"".join(_ashur_tokens(title)): n for n, title in names.items()}
    intros = {}
    for n in range(1, 115):
        first, _, after = starts[n]
        last, before, _ = ends[n]
        pages = []
        for i in range(first, last + 1):
            raw = master[i-1]["text"]
            footnote = FOOTNOTE.search(raw)
            stop = footnote.start() if footnote else len(raw)
            pages.append(raw[after if i == first else 0:min(before,stop) if i == last else stop])
        raw = "\n".join(pages)
        text = display_text(raw)
        if not text.strip():
            raise ValueError(f"Empty introduction at surah {n}")
        # An editor's cross-reference may straddle a page break.
        text = re.sub(r"\[[^\[\]]{1,42}:\s*\d+(?:\s*[-،,]\s*\d+)*\]", "", text)
        record = {"id":f"ashur-{n}-intro", "from":0, "to":0, "kind":"intro", "text":text,
                  "citation":f"التحرير والتنوير · ابن عاشور · ج {master[first-1]['vol']}، ص {master[first-1]['page']}"}
        refs = _ashur_quotations(raw, titles, kufi_to_madani)
        if refs:
            record["quotedVerses"] = [f"{s}:{a}" for s, a in sorted(refs)]
        intros[n] = record
    return intros


def read_edition(research, kufi_to_madani, *, index_path=None):
    """Assemble the complete print text in its own order with one introduction for every surah."""
    folder = research / "authorized/ashur-shamela"
    if index_path is None:
        index_path = Path(__file__).resolve().parents[2] / "android-app/app/src/main/assets/quran/index.json"
    index = json.loads(index_path.read_bytes())
    names = {r["number"]: r["name"] for r in index["surahs"]}
    verses = defaultdict(lambda: defaultdict(list))
    for row in index["entries"]:
        verses[row["surah"]][row["ayah"]].extend(row["text"].split())
    intros = _ashur_intros(folder, names, kufi_to_madani)
    master = json.loads((folder / "passages.json").read_bytes())["chapters"]
    result = {}
    for surah in range(1, 115):
        indexed = json.loads((research / f"authorized/ashur-indexed/{surah}.json").read_bytes())
        rows = native_ashur_units(surah, master[str(surah)], indexed, kufi_to_madani, verses[surah],
                                  surah_names=names)
        covered = {a for r in rows for a in range(r["from"], r["to"] + 1)}
        expected = set(range(0 if surah == 1 else 1, max(verses[surah])+1))
        if covered != expected:
            raise ValueError(f"Incomplete native passage coverage at surah {surah}")
        result[surah] = [intros[surah], *rows]
    return result

