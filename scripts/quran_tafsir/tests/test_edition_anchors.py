import unittest

from scripts.quran_tafsir.edition_anchors import annotate_commentary_anchors
from scripts.quran_tafsir.release_quotes import QuranQuoteIndex


class EditionAnchorsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        words = [(2, 1, "جملة أولى لها معنى"), (2, 2, "ثم لها معنى مختلف"),
                 (2, 3, "وهذه جملة تكررت هنا"), (3, 1, "وهذه جملة تكررت ثانية")]
        cls.index = QuranQuoteIndex({"entries": [{"surah": s, "ayah": a, "text": t} for s, a, t in words]})

    def annotate(self, text, **extra):
        unit = {"from": 1, "to": 3, "text": text, **extra}
        result = annotate_commentary_anchors(unit, 2, self.index)
        self.assertEqual(result["text"], text)
        return {h["ayah"]: text.encode("utf-16-le")[h["start"] * 2:h["end"] * 2].decode("utf-16-le")
                for h in result.get("highlights", ())}

    def test_marks_local_discussion_with_kotlin_offsets(self):
        text = "🔎 شرح «جملة أولى لها» بدايته.\nثم قال في قوله: ثم لها معنى مختلف أي له سياق."
        self.assertEqual(self.annotate(text), {1: "جملة أولى لها", 2: "ثم لها معنى مختلف"})

    def test_skips_headings_other_voices_and_ambiguous_phrases(self):
        text = "﴿جملة أولى لها معنى﴾\n\n" + "س" * 75 + "\nوقرأ آخر «ثم لها معنى مختلف».\n" + "س" * 75
        self.assertEqual(self.annotate(text), {})
        self.assertEqual(self.annotate("وفي كلامه «وهذه جملة تكررت» شرح آخر."), {})
        self.assertEqual(self.annotate("وذكر كلمة «جملة» بالخصوص."), {})

    def test_preserves_reviewed_highlight_and_leaves_joins_unassigned(self):
        text = "شرح «جملة أولى لها» ورد هنا.\nونقل «لها معنى ثم لها» وصول الكلام."
        self.assertEqual(self.annotate(text, highlights=[{"ayah": 1, "start": 0, "end": 3}]), {1: "شرح"})

    def test_external_introductory_cue_protects_other_verse_without_highlighting(self):
        body = "ومثله قوله تعالى: ثم لها معنى مختلف أي إن الكلام يتصل بهذا."
        unit = {"from": 0, "to": 0, "kind": "intro", "text": body, "quotedVerses": ["4:12"]}
        result = annotate_commentary_anchors(unit, 1, self.index)
        self.assertEqual(result["quotedVerses"], ["2:2", "4:12"])
        self.assertNotIn("highlights", result)
        self.assertEqual(result["text"], body)


if __name__ == "__main__":
    unittest.main()
