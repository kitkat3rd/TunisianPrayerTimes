import unittest

from scripts.quran_tafsir.release_quotes import QuranQuoteIndex


class QuranQuoteIndexTest(unittest.TestCase):
    def setUp(self):
        def row(surah, ayah, text, **extra):
            return {"surah": surah, "ayah": ayah, "text": text, **extra}

        self.index = QuranQuoteIndex({"entries": [
            row(1, 0, "بسم الله الرحمن الرحيم"),
            row(1, 1, "ٱلْحَمْدُ لِلَّهِ رَبِّ اِ۬لْعَٰلَمِينَ", searchText="الحمد لله رب العالمين"),
            row(2, 1, "كلمة وصلت"),
            row(2, 1, "من الصفحة"),
            row(2, 2, "إلى السطر التالي"),
            row(3, 3, "كلمة وصلت من الصفحة"),
            row(4, 1, "رأيت النور"),
            row(5, 1, "قال بسم الله الرحمن الرحيم"),
        ]})

    def annotate(self, text, surah=6, **fields):
        unit = {"from": 1, "to": 1, "text": text, **fields}
        return self.index.annotate(unit, surah).get("quotedVerses", [])

    def test_external_quote_and_split_verse_keep_edition_references(self):
        self.assertEqual(self.annotate("﴿الحمد لله رب العالمين﴾ «من الصفحة إلى السطر»",
                                       quotedVerses=["8:4"]), ["1:1", "2:1", "2:2", "8:4"])

    def test_ambiguous_quote_requires_local_disambiguation(self):
        sentence = "﴿كلمة وصلت من الصفحة﴾"
        self.assertEqual(self.annotate(sentence), [])
        self.assertEqual(self.annotate(sentence, surah=3, kind="intro", **{"from": 0, "to": 0}), ["3:3"])

    def test_brief_fragments_and_basmala_do_not_identify_other_verses(self):
        self.assertEqual(self.annotate("﴿رأيت النور﴾ {إلى السطر} «بسم الله الرحمن الرحيم»"), ["4:1"])
        self.assertEqual(self.annotate("الحمد لله رب العالمين"), [])


if __name__ == "__main__":
    unittest.main()
