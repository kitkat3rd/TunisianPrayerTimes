"""Link a concise reading note to the particular Ibn Juzayy explanation inspected.

The editorial table contains only identifiers, comparison fingerprints and
audit reasons. It does not contain the source paragraphs. A book can contain
the verse while discussing an entirely different subject.
"""

import hashlib
import json
import re
import unicodedata
from pathlib import Path


TABLE = Path(__file__).resolve().parents[1] / "quran-data" / "tafsir-juzayy-reading-targets.json"
DIGITS = str.maketrans("٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹", "01234567890123456789")


def fingerprint(text):
    # Allow formatting changes around the published prose. Retain letters,
    # vowels and word order: they carry the very distinctions under review.
    normalized = unicodedata.normalize("NFC", text.translate(DIGITS))
    return hashlib.sha256(" ".join(normalized.split()).encode("utf8")).hexdigest()


def span_fingerprint(spans):
    pairs = [[span["qaloun"], span["hafs"]] for span in spans]
    return fingerprint(json.dumps(pairs, ensure_ascii=False, separators=(",", ":")))


def add_reading_targets(books, notes):
    """Apply verified Ibn Juzayy targets ahead of the secondary Ibn Ashur lookup.

    Return a per-verse audit for the private build report. Preserve all other
    fields of a unit or note and independently verify every note's word pairs.
    """
    table = json.loads(TABLE.read_text(encoding="utf8"))
    chapters = books.get("juzayy", {}).get("chapters", {})
    report = {}
    for (book, surah), chapter_notes in notes.items():
        if book not in ("muyassar", "mukhtasar"):
            continue
        units = {unit["id"]: unit for unit in chapters.get(surah, [])}
        for note in chapter_notes:
            ayah = note["ayah"]
            reference = f"{surah}:{ayah}"
            reviewed = table.get(reference)
            if reviewed is None or reviewed["words"] != span_fingerprint(note["spans"]):
                report[reference] = "The word pair or verse requires a new target assessment."
                continue
            report[reference] = reviewed["reason"]
            if "unit" not in reviewed:
                continue
            unit = units.get(reviewed["unit"])
            if not unit or not unit["from"] <= ayah <= unit["to"]:
                report[reference] = "The assessed passage is absent from this edition."
                continue
            body = unit["text"]
            positions = {}
            for paragraph in re.finditer(r"[^\n]+(?:\n(?!\n)[^\n]+)*", body):
                positions.setdefault(fingerprint(paragraph[0]), []).append(paragraph.span())
            if any(len(positions.get(key, [])) != 1 for key in reviewed["paragraphs"]):
                report[reference] = "The assessed explanation has changed in this edition."
                continue
            note.update(targetBook="juzayy", targetUnit=unit["id"])
            existing = unit.get("highlights", [])
            targets = []
            for key in reviewed["paragraphs"]:
                start, end = positions[key][0]
                # Kotlin selects and scrolls using UTF-16 offsets.
                targets.append({"ayah": ayah, "start": len(body[:start].encode("utf-16-le")) // 2,
                                "end": len(body[:end].encode("utf-16-le")) // 2})
            unit["highlights"] = [h for h in existing if h["ayah"] != ayah] + targets
    return report
