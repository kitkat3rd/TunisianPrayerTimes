import json
import unittest
from functools import lru_cache
from pathlib import Path

if __package__:
    from .preview_readings import BOOKS, _same_passage, edition_readings
else:
    from preview_readings import BOOKS, _same_passage, edition_readings


RESEARCH = Path(__file__).resolve().parents[2] / "work/tafsir-research"


class PassageComparisonTest(unittest.TestCase):
    def test_typography_may_change_but_distinguishing_vowels_must_match(self):
        self.assertTrue(_same_passage("معنى، الكلمة.", "مـعنى\nالكلمة"))
        self.assertFalse(_same_passage("عَلِمَ", "عُلِمَ"))
        self.assertFalse(_same_passage("عبارة", None))


@unittest.skipUnless((RESEARCH / "round3/kfgqpc/verdicts83.json").is_file(), "needs the local research archive")
class EditionReadingTest(unittest.TestCase):
    @staticmethod
    @lru_cache(maxsize=None)
    def chapter(book, surah):
        path = RESEARCH / "full" / BOOKS[book] / f"{surah}.json"
        return {row["ayah"]: row["text"] for row in json.loads(path.read_text(encoding="utf8"))}

    def test_each_book_uses_its_own_decisions_and_preserves_reading_order(self):
        for book in BOOKS:
            notes, _ = edition_readings(RESEARCH, book, lambda s, a: self.chapter(book, s).get(a))
            self.assertEqual(book == "muyassar", 9 in notes[2])
            self.assertEqual(book == "mukhtasar", 2 in notes.get(10, {}))
            self.assertIn("spoken", notes[1][3][0])
            spans = notes[43][18]
            self.assertEqual(2, len(spans))
            self.assertTrue(spans[0]["qaloun"].startswith("ع"))
            self.assertEqual(2, len(notes[40][26][0]["hafs"].split()))
            self.assertNotIn(3, notes[72])

    def test_missing_physical_source_cannot_supply_a_note_for_that_verse(self):
        def override(surah, kufi):
            if (surah, kufi) == (40, 26):
                return None
            return self.chapter("muyassar", surah).get(kufi)

        notes, changes = edition_readings(RESEARCH, "muyassar", override)
        self.assertNotIn(26, notes[40])
        self.assertIn("40:26", changes)


if __name__ == "__main__":
    unittest.main()
