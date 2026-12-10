"""Assemble the five locally available editions for the release compiler, offline."""

from collections import defaultdict
import hashlib
import json
from pathlib import Path
import re

if __package__:
    from . import ingest_mukhtasar, preview, preview_commentaries, preview_readings
else:
    import ingest_mukhtasar
    import preview
    import preview_commentaries
    import preview_readings


MUYASSAR_ZIP = "443a6927dbbf9df0fb63792dc83b83511f7d308f3ec322c9230fbebfe3c69c86"
MUYASSAR_ROWS = "e5877d7a17ea69d860e3bfe342a6102b5ad96a2afd0cd8e5c95994e3b6472237"
READINGS_CREDIT = "ألفاظ رواية حفص في تنبيهات القراءة من مشروع تنزيل (https://tanzil.net)."

# The external verse quotations explicitly marked up in the pinned publisher
# XML. The first quotation at K9:113 occurs verbatim at two places; both are
# possible exposures in memorization mode. The book's «آمين» is a supplication.
MUYASSAR_CITATIONS = {
    (2, 37): [(7, 23)], (2, 240): [(2, 234)],
    (9, 113): [(4, 48), (4, 116), (5, 72)], (9, 114): [(19, 47)],
    (16, 4): [(36, 78)], (33, 37): [(33, 5)], (37, 143): [(21, 87)],
    (43, 57): [(21, 98), (21, 101)],
}
# All eight numeric verse references in the pinned QuranEnc text, in reading
# order. K16:118 names al-An'am in prose immediately after the bare number.
MUKHTASAR_CITATIONS = {
    (2, 37): [(7, 23)], (2, 108): [(4, 153)], (2, 240): [(2, 234)],
    (7, 137): [(28, 5)], (16, 118): [(6, 146)], (37, 31): [(38, 85)],
    (43, 57): [(21, 98), (21, 101)],
}
VERSE_LOCATOR = re.compile(r"\((?:(?P<name>[^():\d]+):\s*)?(?P<ayah>\d+)\)")
SURAH_NAMES = {2: "البقرة", 4: "النساء", 6: "الأنعام", 7: "الأعراف", 21: "الأنبياء", 28: "القصص", 38: "ص"}


def mukhtasar_display_text(row, refs, mapping):
    text = row["text"]
    if (row["surah"], row["ayah"]) in {(42, 1), (42, 2)}:
        # The source quotation spans K42:1/2. Its inline end-of-verse glyph
        # divides the middle of one Madani verse, so it has no local marker.
        if mapping[42, 1] != mapping[42, 2] or text.count("\u06dd۱ ") != 1:
            raise ValueError("Changed inline Kufi verse marker at the opening of al-Shura")
        text = text.replace("\u06dd۱ ", "")
    matches = list(VERSE_LOCATOR.finditer(text))
    if len(matches) != len(refs):
        raise ValueError(f"Unexpected number of al-Mukhtasar verse locators at K{row['surah']}:{row['ayah']}")
    for match, (surah, kufi) in reversed(list(zip(matches, refs))):
        if int(match["ayah"]) != kufi or (match["name"] and match["name"] != SURAH_NAMES[surah]):
            raise ValueError(f"Changed numeric reference in al-Mukhtasar at K{row['surah']}:{row['ayah']}")
        madani = mapping[surah, kufi]
        number = str(madani[0]) if len(madani) == 1 else f"{madani[0]}–{madani[-1]}"
        replacement = f"({number})" if match["name"] is None else f"(سورة {SURAH_NAMES[surah]}، الآية {number})"
        text = text[:match.start()] + replacement + text[match.end():]
    return text


def load_muyassar(research):
    folder = research / "authorized/kfgqpc"
    archive = folder / "hafs_tafseerMouaser_v3.zip"
    normalized = folder / "muyassar.json"
    if hashlib.sha256(archive.read_bytes()).hexdigest() != MUYASSAR_ZIP:
        raise ValueError("The King Fahd Complex al-Muyassar archive differs from v3")
    raw = normalized.read_bytes()
    if hashlib.sha256(raw).hexdigest() != MUYASSAR_ROWS:
        raise ValueError("The normalized al-Muyassar XML no longer matches its verified export")
    chapters = defaultdict(list)
    for row in json.loads(raw):
        numbers = [int(part.strip()) for part in row["sourceLabel"].split("،")]
        if numbers != list(range(numbers[0], numbers[-1] + 1)) or row["ayah"] not in numbers:
            raise ValueError(f"Invalid publisher heading at K{row['surah']}:{row['ayah']}")
        chapters[row["surah"]].append({
            "surah": row["surah"], "ayah": row["ayah"], "text": row["text"],
            "source_from": numbers[0], "source_to": numbers[-1],
        })
    return dict(chapters)


def published_passages(rows):
    """Only an explicit source range can join adjacent native verse records."""
    intervals = sorted({(row["source_from"], row["source_to"]) for row in rows})
    start, end = intervals[0]
    for lower, upper in intervals[1:]:
        if lower <= end:
            end = max(end, upper)
        else:
            yield start, end
            start, end = lower, upper
    yield start, end


def map_passages(book, chapters, mapping, limits):
    if chapters.keys() != limits.keys():
        raise ValueError(f"{book} does not supply every surah")
    native_text = {}
    result = {}
    for surah, rows in sorted(chapters.items()):
        numbers = [r["ayah"] for r in rows]
        expected = [k for s, k in mapping if s == surah]
        if numbers != sorted(expected) or any(r["surah"] != surah or not r["text"].strip() for r in rows):
            raise ValueError(f"Missing, duplicated or empty {book} record in surah {surah}")
        native_text.update({(surah, r["ayah"]): r["text"] for r in rows})
        units = []
        for start, end in published_passages(rows):
            entries = rows[start - 1:end]
            local = sorted({a for k in range(start, end + 1) for a in mapping[surah, k]})
            if local != list(range(local[0], local[-1] + 1)):
                raise ValueError(f"Discontinuous Madani range for {book} at K{surah}:{start}")
            parts = []
            cited = set()
            for row in entries:
                key = (surah, row["ayah"])
                if book == "mukhtasar":
                    refs = MUKHTASAR_CITATIONS.get(key, [])
                    display = mukhtasar_display_text(row, refs, mapping)
                else:
                    refs = MUYASSAR_CITATIONS.get(key, [])
                    display = row["text"]
                for ref_surah, ref_ayah in refs:
                    cited.update((ref_surah, a) for a in mapping[ref_surah, ref_ayah])
                if not parts or parts[-1] != display:
                    parts.append(display)
            unit = {
                "id": f"{book}-{surah}-{start}-{end}", "from": local[0], "to": local[-1],
                "text": "\n\n".join(parts),
            }
            if cited:
                unit["quotedVerses"] = [f"{s}:{a}" for s, a in sorted(cited)]
            # K68:21 and 22 are two complementary paragraphs: the second row's
            # heading names both verses. Their XML row boundaries provide exact,
            # non-estimated highlights within the single shared passage.
            if len(parts) > 1:
                if len(parts) != len(entries) or any(len(mapping[surah, r["ayah"]]) != 1 for r in entries):
                    raise ValueError(f"New compound source structure in {book} at K{surah}:{start}")
                offset = 0
                unit["highlights"] = []
                for row, part in zip(entries, parts):
                    length = len(part.encode("utf-16-le")) // 2
                    unit["highlights"].append({
                        "ayah": mapping[surah, row["ayah"]][0], "start": offset, "end": offset + length,
                    })
                    offset += length + 2
            units.append(unit)
        covered = {a for unit in units for a in range(unit["from"], unit["to"] + 1)}
        if covered != set(range(0 if surah == 1 else 1, limits[surah] + 1)):
            raise ValueError(f"Missing Madani coverage in {book} surah {surah}")
        result[surah] = units
    return result, native_text


def collect_concise(research, mapping, limits):
    books = {
        "muyassar": {
            "source": preview.SHORT_BOOKS["muyassar"][1],
            "edition": "النص الرقمي لمجمع الملك فهد، ملف XML من الإصدار 3.0. " + READINGS_CREDIT,
            "provenance": {
                "archive": "hafs_tafseerMouaser_v3.zip", "archiveSha256": MUYASSAR_ZIP,
                "normalizedRowsSha256": MUYASSAR_ROWS,
                "xmlMember": "hafs_tafseerMouaser_v3_data/tafseerMouaser_v03.xml",
                "sourceUrl": "https://qurancomplex.gov.sa/quran-dev/",
            },
        },
        "mukhtasar": {
            "source": preview.SHORT_BOOKS["mukhtasar"][1],
            "edition": ingest_mukhtasar.MUKHTASAR_EDITION + ". إحالات الآيات بالعدّ المدني الأخير. " + READINGS_CREDIT,
            "provenance": {
                "sourceUrl": ingest_mukhtasar.MUKHTASAR_SOURCE,
                "sourceRowsSha256": ingest_mukhtasar.MUKHTASAR_SHA256,
            },
        },
    }
    notes = {}
    sources = {"muyassar": load_muyassar(research), "mukhtasar": ingest_mukhtasar.load_mukhtasar(research)}
    for book, chapters in sources.items():
        units, original = map_passages(book, chapters, mapping, limits)
        digest = MUYASSAR_ZIP if book == "muyassar" else ingest_mukhtasar.MUKHTASAR_SHA256
        decisions, pending = preview_readings.edition_readings(
            research, book, lambda s, k: original.get((s, k)), source_sha256=digest,
        )
        books[book]["chapters"] = units
        books[book]["provenance"]["pendingReadingReview"] = pending
        notes.update(preview.prepare_notes({book: decisions}))
    return books, notes


def collect_authorized_books(research: Path, index: dict):
    limits, mapping = preview.load_mapping(research, index)
    books, notes = collect_concise(research, mapping, limits)
    supplements = preview_commentaries.collect_authorized(research, mapping)
    if supplements.keys() != {"gharib", "juzayy", "ashur"}:
        raise ValueError("The release requires the glossary and both commentaries")
    books.update(supplements)
    return books, notes, limits
