"""Prepare private, offline debug assets from the saved tafsir research corpus."""

import argparse
from collections import defaultdict
from hashlib import sha256
from itertools import groupby
import json
import os
from pathlib import Path
import sys
from tempfile import TemporaryDirectory


ROOT = Path(__file__).resolve().parents[2]
BUILD = ROOT / "android-app/app/build"
DEFAULT_ASSETS = BUILD / "generated/tafsirPreview/assets"
RESEARCH = ROOT / "work/tafsir-research"
INDEX = ROOT / "android-app/app/src/main/assets/quran/index.json"

SHORT_BOOKS = {
    "muyassar": ("ar-tafsir-muyassar", "التفسير الميسر · مجمع الملك فهد لطباعة المصحف الشريف"),
    "mukhtasar": ("ar-tafsir-al-mukhtasar", "المختصر في تفسير القرآن الكريم · مركز تفسير للدراسات القرآنية"),
}
BOOK_IDS = ("muyassar", "mukhtasar", "gharib", "juzayy", "ashur")


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def load_mapping(research, index):
    """Compare the two saved maps per verse, preserving actual edges at overlapping groups."""
    limits = {row["number"]: row["verseCount"] for row in index["surahs"]}
    local_keys = {(s, a) for s, limit in limits.items() for a in range(1, limit + 1)}
    if set(limits) != set(range(1, 115)) or len(local_keys) != 6214:
        raise ValueError("Unexpected Madani verse counts in the mushaf index")
    spans = read_json(research / "tafsir_map/out/qaloun_to_kufi.json")
    reference = read_json(research / "verify/kufi/qp_m7_map.json")
    keys = {f"{s}:{a}" for s, a in local_keys}
    if spans.keys() != keys or reference.keys() != keys:
        raise ValueError("The saved verse maps do not cover the current mushaf")
    inverse = defaultdict(list)
    for s, a in sorted(local_keys):
        key = f"{s}:{a}"
        kufi = [row[0] for row in spans[key]]
        expected = reference[key]
        if (s, a) == (1, 1):
            # Quranpedia attaches the unnumbered basmala to the first numbered verse.
            if expected != [1, 2]:
                raise ValueError("Unrecognised opening basmala mapping")
            expected = [2]
        if not kufi or kufi != expected:
            raise ValueError(f"Verse maps disagree at Madani {key}")
        for k in kufi:
            inverse[s, k].append(a)
    inverse[1, 1] = [0]
    if len(inverse) != 6236:
        raise ValueError("Incomplete Kufi coverage, including the opening basmala")
    return limits, {k: tuple(v) for k, v in inverse.items()}


def clean_muyassar(text, key):
    marker = "[التفسير]"
    if text.startswith("تسمية السورة"):
        if text.count(marker) == 1:
            text = text.partition(marker)[2].strip()
        elif key == (5, 1) and marker not in text:
            # The saved export omits this one separator. Its headings and bullet
            # paragraphs end before the verse's single prose paragraph.
            parts = [part.strip() for part in text.split("\n\n") if part.strip()]
            if not all(p in {"تسمية السورة", "من مقاصد السورة"} or p.startswith("•") for p in parts[:-1]):
                raise ValueError("Unexpected introduction layout at K5:1")
            if not parts[-1].startswith("يا أيها الذين"):
                raise ValueError("Could not identify the K5:1 commentary")
            text = parts[-1]
        else:
            raise ValueError(f"Unrecognised surah introduction at {key}")
    elif key == (5, 60) and text.count(marker) == 1:
        # Here the marker interrupts the commentary. Both sides belong to the verse.
        text = text.replace("\n\n" + marker + "\n\n", "\n\n")
    if not text or marker in text or "تسمية السورة" in text or "من مقاصد السورة" in text:
        raise ValueError(f"Unresolved introductory matter at {key}")
    return text


def short_book(research, book_id, slug, source, edition_record, mapping):
    source_dir = research / "full" / slug
    chapters = {}
    digest = sha256()
    for surah in range(1, 115):
        path = source_dir / f"{surah}.json"
        raw = path.read_bytes()
        digest.update(f"{surah}:{sha256(raw).hexdigest()}\n".encode("ascii"))
        rows = json.loads(raw)
        texts = []
        expected = {k for (s, k) in mapping if s == surah}
        for row in rows:
            key = (row["surah"], row["ayah"])
            text = row["text"].strip()
            if key[0] != surah or not text:
                raise ValueError(f"Invalid {slug} record at {key}")
            if book_id == "muyassar":
                text = clean_muyassar(text, key)
            texts.append((key[1], text))
        if [k for k, _ in texts] != sorted(expected):
            raise ValueError(f"Missing, duplicated or unordered {slug} keys in surah {surah}")
        units = []
        # These exports repeat a passage under each consecutive source verse.
        # A later, nonconsecutive recurrence is a different passage.
        for text, run in groupby(texts, key=lambda entry: entry[1]):
            keys = [k for k, _ in run]
            local = sorted({a for k in keys for a in mapping[surah, k]})
            if local != list(range(local[0], local[-1] + 1)):
                raise ValueError(f"Discontinuous passage in {slug} at K{surah}:{keys[0]}")
            units.append({
                "id": f"{book_id}-{surah}-{keys[0]}-{keys[-1]}",
                "from": local[0], "to": local[-1], "text": text,
            })
        chapters[surah] = units
    return {
        "source": source,
        "edition": (
            f"نسخة بحثية محلية من تصدير QUL رقم {edition_record['id']} عبر tafsir_api. "
            "نصّ المعاينة لم يُقابَل على نسخة الناشر، وتنبيهات القراءة أولية تنتظر مراجعة مختصّ. "
            "ألفاظ رواية حفص في التنبيهات من مشروع تنزيل (https://tanzil.net)."
        ),
        "provenance": {"slug": slug, "resource": edition_record["source"], "chapterHashesSha256": digest.hexdigest()},
        "chapters": chapters,
    }


def prepare_notes(readings):
    notes = {}
    for book, chapters in readings.items():
        if book not in SHORT_BOOKS:
            raise ValueError(f"Unexpected book for reading notes: {book}")
        for surah, verses in chapters.items():
            chapter_notes = []
            for ayah, spans in sorted(verses.items()):
                if not spans:
                    raise ValueError(f"Empty reading note at {book} {surah}:{ayah}")
                pairs = []
                spoken = []
                for span in spans:
                    qaloun, hafs = span["qaloun"], span["hafs"]
                    if not qaloun or not hafs or qaloun == hafs:
                        raise ValueError(f"Invalid reading span at {book} {surah}:{ayah}")
                    phrase = f"تقرأ في مصحفك ﴿{qaloun}﴾، ويشرح هذا التفسير لفظ رواية حفص «{hafs}»."
                    pairs.append(phrase)
                    spoken.append(span.get("spoken") or phrase)
                chapter_notes.append({
                    "ayah": ayah, "text": " ".join(pairs), "spoken": " ".join(spoken),
                    "spans": [{"qaloun": span["qaloun"], "hafs": span["hafs"]} for span in spans],
                })
            notes[book, surah] = chapter_notes
    return notes


def write_json(path, document):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(document, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")


def write_catalog(staging, books, notes, limits):
    if set(books) != set(BOOK_IDS):
        raise ValueError(f"Expected the five preview works, got {sorted(books)}")
    catalog = {"version": 1, "preview": True, "books": []}
    for book_id in BOOK_IDS:
        book = books[book_id]
        chapters = book["chapters"]
        available = []
        intros = []
        ids = set()
        for s, units in sorted(chapters.items()):
            if s not in limits:
                raise ValueError(f"Unknown surah in {book_id}: {s}")
            if not units:
                continue
            for u in units:
                lower, upper = u["from"], u["to"]
                if not u["id"] or u["id"] in ids or not u["text"].strip():
                    raise ValueError(f"Missing text or duplicate unit ID in {book_id} {s}: {u['id']}")
                ids.add(u["id"])
                if u.get("kind") == "intro":
                    if (lower, upper) != (0, 0) or s in intros:
                        raise ValueError(f"Invalid surah introduction in {book_id} {s}")
                    intros.append(s)
                elif not ((s == 1 and lower == upper == 0) or 1 <= lower <= upper <= limits[s]):
                    raise ValueError(f"Invalid Madani range at {book_id} {s}: {lower}-{upper}")
            available.append(s)
            chapter = {"units": units}
            if chapter_notes := notes.get((book_id, s)):
                for note in chapter_notes:
                    if not 1 <= note["ayah"] <= limits[s] or not any(u["from"] <= note["ayah"] <= u["to"] for u in units):
                        raise ValueError(f"Reading note without a passage at {book_id} {s}:{note['ayah']}")
                chapter["notes"] = chapter_notes
            write_json(staging / book_id / f"{s}.json", chapter)
        if not available:
            raise ValueError(f"No source passages for {book_id}")
        metadata = {k: v for k, v in book.items() if k != "chapters"}
        metadata.update(id=book_id, surahs=available, introSurahs=intros, shareable=False)
        catalog["books"].append(metadata)
    write_json(staging / "catalog.json", catalog)
    return catalog


def collect_books(research, index):
    """Read the available corpus; the caller chooses delivery and sharing settings."""
    if __package__:
        from .preview_commentaries import collect
        from .preview_readings import preview_readings
    else:
        from preview_commentaries import collect
        from preview_readings import preview_readings

    limits, mapping = load_mapping(research, index)
    editions = {row["slug"]: row for row in read_json(research / "editions.json")}
    books = {}
    for book_id, (slug, source) in SHORT_BOOKS.items():
        books[book_id] = short_book(research, book_id, slug, source, editions[slug], mapping)
    books.update(collect(research, mapping))
    notes = prepare_notes(preview_readings(research))
    return books, notes, limits


def build(output):
    destination = (output / "quran/tafsir").resolve()
    if BUILD.resolve() not in destination.parents:
        raise ValueError("Private tafsir previews must be written under android-app/app/build")
    books, notes, limits = collect_books(RESEARCH, read_json(INDEX))
    BUILD.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix="private-tafsir-", dir=BUILD) as temporary:
        staging = Path(temporary) / "tafsir"
        catalog = write_catalog(staging, books, notes, limits)
        destination.parent.mkdir(parents=True, exist_ok=True)
        backup = Path(temporary) / "previous"
        if destination.exists():
            # Only replace assets generated by this private preview tool.
            manifest = destination / "catalog.json"
            if not manifest.is_file() or read_json(manifest).get("preview") is not True:
                raise ValueError(f"Output already contains a different tafsir catalogue: {destination}")
            os.replace(destination, backup)
        try:
            os.replace(staging, destination)
        except OSError:
            if backup.exists():
                os.replace(backup, destination)
            raise
    for book in catalog["books"]:
        print(f"{book['id']}: {len(book['surahs'])} surahs, {len(book['introSurahs'])} introductions")


if __name__ == "__main__":
    sys.dont_write_bytecode = True
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=DEFAULT_ASSETS, help="Android asset root inside app/build")
    build(parser.parse_args().output)
