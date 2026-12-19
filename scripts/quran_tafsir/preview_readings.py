"""Transfer the reading comparison to the corresponding concise commentary.

The source verdicts are a researcher's comparison, not a qari's approval for
release. Keys are later-Madani verse numbers throughout. No book text is
embedded in this module.
"""

import hashlib
import json
import unicodedata
from collections.abc import Callable
from functools import lru_cache
from pathlib import Path


# Hash decoded JSON so the same source may be indented or checked out with CRLF.
RESEARCH_FILES = {
    "round3/kfgqpc/verdicts83.json": "1bd96ca67b07199a20e310fad0d5c283d0b0c11bfaf84bb04e99f5530d90f1b1",
    "round3/kfgqpc/muyassar83.json": "5da19d1e612baecea1e552982f7e5662b197ac459dbc0f216057bf652bde5b1c",
    "round2/readings/out/raw_diffs4.json": "a766d2985e0aa2f21667930ac982c321ec58757304fe8374e1084c30f9df8655",
}
BOOKS = {"muyassar": "ar-tafsir-muyassar", "mukhtasar": "ar-tafsir-al-mukhtasar"}

# A verdict in the 83-verse comparison applies to the meaning-changing
# wording, not every spelling or pronunciation difference in the same verse.
# These offsets are 'qi' in the pinned diff, counted from the start of its surah.
MEANING_WORDS = {
    (2, 84): {1391}, (3, 78): {1363}, (3, 146): {2405}, (3, 157): {2699},
    (3, 161): {2759}, (3, 188): {3258}, (7, 56): {919}, (12, 110): {1742},
    (19, 51): {517}, (36, 67): {581},
}

# Spoken distinctions for words a screen reader may pronounce alike. Each
# description names an audible difference in the original, vocalised forms.
SPOKEN = {
    (1, 6): ("بغير ألف بعد الميم", "بالألف بعد الميم"),
    (2, 91): ("بتشديد الذال", "بتخفيف الذال"),
    (2, 2077): ("بفتح التاء وسكون اللام", "بضم التاء وضم اللام"),
    (2, 2181): ("بفتح الخاء", "بكسر الخاء"),
    (3, 1363): ("بفتح التاء وسكون العين", "بضم التاء وفتح العين وتشديد اللام"),
    (3, 2405): ("بضم القاف وكسر التاء", "بفتح القاف وألف بعدها"),
    (3, 2759): ("بضم الياء وفتح الغين", "بفتح الياء وضم الغين"),
    (6, 884): ("بفتح اللام", "بضم اللام"),
    (10, 29): ("بكسر السين وسكون الحاء", "بفتح السين وألف بعدها"),
    (12, 1742): ("بتشديد الذال", "بتخفيف الذال"),
    (15, 52): ("بضم التاء الأخيرة", "بفتح التاء الأخيرة"),
    (16, 486): ("بضم الياء وفتح الدال", "بفتح الياء وكسر الدال"),
    (16, 800): ("بكسر الراء", "بفتح الراء"),
    (19, 517): ("بكسر اللام", "بفتح اللام"),
    (21, 33): ("بضم القاف وسكون اللام", "بفتح القاف وألف بعدها"),
    (21, 1159): ("بضم القاف وسكون اللام", "بفتح القاف وألف بعدها"),
    (28, 785): ("بفتح السين وألف بعدها", "بكسر السين وسكون الحاء"),
    (30, 237): ("بفتح اللام الثانية", "بكسر اللام الثانية"),
    (43, 157): ("بسكون الشين", "بفتح الشين"),
    (43, 217): ("بضم القاف وسكون اللام", "بفتح القاف وألف بعدها"),
    (46, 443): ("بفتح النون", "بضم النون"),
    (47, 75): ("بفتح القاف وألف بعدها", "بضم القاف وكسر التاء"),
    (72, 187): ("بفتح القاف وألف بعدها", "بضم القاف وسكون اللام"),
    (73, 130): ("بكسر الفاء", "بفتح الفاء"),
    (73, 131): ("بكسر الثاء الأخيرة", "بفتح الثاء الأخيرة"),
}

# 40:26 was unaligned and therefore absent from verdicts83. Both inspected
# paraphrases expressly give the disjunction; the diff retains the full block.
UNALIGNED_TEXT_HASH = {
    "muyassar": "6189724743d249b9c3b1409381b7b61852161b69ba1a9159a88edde759d54521",
    "mukhtasar": "84e8ab3ab17b6cf7da0b6fae12a2c61977609e774df9289f1be6182ae80d808b",
}
MUYASSAR_V3_ZIP = "443a6927dbbf9df0fb63792dc83b83511f7d308f3ec322c9230fbebfe3c69c86"
# The independently checked QuranEnc K18:36 likewise specifies one garden.
MUKHTASAR_K18_36 = "92c369eb5be199455a0cee1b56a5e33c79fb1fac092909a51c1380e4c7ea5921"


def _research_json(root: Path, filename: str):
    value = json.loads((root / filename).read_text(encoding="utf-8-sig"))
    canonical = json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(",", ":"))
    if hashlib.sha256(canonical.encode()).hexdigest() != RESEARCH_FILES[filename]:
        raise ValueError(f"Reading-note source has changed. Recheck the decisions in {filename}.")
    return value


def _span(row: dict) -> dict[str, str]:
    qaloun, hafs = row["q"], row["h"]
    if not qaloun or not hafs or qaloun == hafs:
        raise ValueError(f"Incomplete reading-note span at {row['s']}:{row['m']}")
    result = {"qaloun": qaloun, "hafs": hafs}
    forms = SPOKEN.get((row["s"], row["qi"]))
    if forms:
        result["spoken"] = f"في مصحفك {qaloun} {forms[0]}، وفي رواية حفص {hafs} {forms[1]}."
    return result


def _passage_tokens(text: str) -> list[str]:
    # Keep every letter and vowel. A changed vowel can reverse the attribution.
    # Layout, elongation, punctuation and Unicode presentation forms may vary
    # between digital copies of the same prose.
    normalized = unicodedata.normalize("NFKC", text).replace("ـ", "")
    normalized = "".join(
        " " if unicodedata.category(char).startswith("P") else char
        for char in normalized if unicodedata.category(char) != "Cf"
    )
    return normalized.split()


def _same_passage(inspected: str, supplied: str | None) -> bool:
    if not supplied:
        return False
    return inspected == supplied or _passage_tokens(inspected) == _passage_tokens(supplied)


def edition_readings(
    research: Path,
    book: str,
    passage_for: Callable[[int, int], str | None],
    *,
    source_sha256: str | None = None,
) -> tuple[dict[int, dict[int, list[dict[str, str]]]], list[str]]:
    """Resolve each assessed reference against this edition's original Kufi entry.

    The first result contains source-word notes indexed by later-Madani numbers.
    The second lists missing, substantively changed, or originally qualified
    candidate verses. A changed neutral judgement also needs reassessment.
    Pass the digest of the supplier file actually imported. The dated v3 CSV
    was examined separately from the QUL research copy.
    """
    if book not in BOOKS:
        raise ValueError(f"Unknown concise tafsir {book}")
    publisher_v3 = book == "muyassar" and source_sha256 == MUYASSAR_V3_ZIP
    verdicts = _research_json(research, "round3/kfgqpc/verdicts83.json")
    candidates = {
        row["verse"]: row for row in _research_json(research, "round3/kfgqpc/muyassar83.json")
    }
    differences = {}
    for row in _research_json(research, "round2/readings/out/raw_diffs4.json"):
        differences.setdefault((row["s"], row["m"]), []).append(row)

    by_surah = {}
    pending = []
    for judgement, arguments in verdicts[book].items():
        for argument in arguments:
            reference = argument.partition("(")[0]
            surah, ayah = map(int, reference.split(":"))
            candidate = candidates[reference]
            supplied = {
                key: passage_for(*map(int, key.split(":"))) for key in candidate[book]
            }
            if not all(supplied.values()) or (not publisher_v3 and not all(
                _same_passage(inspected, supplied[key]) for key, inspected in candidate[book].items()
            )):
                pending.append(reference)
                continue
            # Both delivered editions explain the single garden at K18:36.
            # The original research qualified this judgement.
            definite = False
            if reference == "18:35":
                wording = " ".join(_passage_tokens(supplied["18:36"]))
                definite = publisher_v3 or (
                    book == "mukhtasar" and hashlib.sha256(wording.encode()).hexdigest() == MUKHTASAR_K18_36
                )
            if argument.endswith(("(soft)", "(partly)")) and not definite:
                pending.append(reference)
                continue
            if judgement != "H":
                continue
            words = {(word["qaloun"], word["hafs"]) for word in candidate["words"]}
            chosen = MEANING_WORDS.get((surah, ayah))
            rows = [
                row for row in differences[surah, ayah]
                if (row["q"], row["h"]) in words and (chosen is None or row["qi"] in chosen)
            ]
            if not rows or (chosen and {row["qi"] for row in rows} != chosen):
                raise ValueError(f"Missing source words for {book} at {reference}")
            by_surah.setdefault(surah, {})[ayah] = [_span(row) for row in sorted(rows, key=lambda r: r["qi"])]

    cache = research / "full" / BOOKS[book] / "40.json"
    entries = json.loads(cache.read_text(encoding="utf-8-sig"))
    inspected = next(item["text"] for item in entries if int(item["ayah"]) == 26)
    if hashlib.sha256(inspected.encode()).hexdigest() != UNALIGNED_TEXT_HASH[book]:
        raise ValueError(f"The inspected research copy of {book} at 40:26 has changed")
    # The other special diff, 57:23 (K57:24), has the extra pronoun in
    # Hafs. Both paraphrases explain the same self-sufficiency in God, so
    # the extra word alone does not warrant a note in these editions.
    source_40_26 = passage_for(40, 26)
    if source_40_26 and (publisher_v3 or _same_passage(inspected, source_40_26)):
        row, = [r for r in differences[40, 26] if r.get("unaligned")]
        by_surah.setdefault(40, {})[26] = [_span(row)]
    else:
        pending.append("40:26")
    return by_surah, sorted(pending, key=lambda ref: tuple(map(int, ref.split(":"))))


def preview_readings(research: Path) -> dict[str, dict[int, dict[int, list[dict[str, str]]]]]:
    """Use the original research editions for the local preview."""
    result = {}
    for book, slug in BOOKS.items():
        @lru_cache(maxsize=None)
        def source_verses(surah: int) -> dict[int, str]:
            path = research / "full" / slug / f"{surah}.json"
            entries = json.loads(path.read_text(encoding="utf-8-sig"))
            return {int(row["ayah"]): row["text"] for row in entries}

        result[book], _ = edition_readings(research, book, lambda s, a: source_verses(s).get(a))
    return result
