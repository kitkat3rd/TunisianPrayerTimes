import unittest

if __package__:
    from . import preview, preview_commentaries as books
else:
    import preview
    import preview_commentaries as books


class PublishedReferencesTest(unittest.TestCase):
    def test_cross_reference_to_a_split_verse_exposes_both_madani_verses(self):
        text, refs = books._juzayy_citations(
            "ذكر في [الملك: 9]", {"الملك": 67}, {(67, 9): (9, 10)}, (1, 1)
        )
        self.assertIn("9–10", text)
        self.assertCountEqual(["67:9", "67:10"], refs)


@unittest.skipUnless(
    (preview.RESEARCH / "authorized/kfgqpc/gharib.json").is_file()
    and (preview.RESEARCH / "authorized/ashur-shamela/passages.json").is_file(),
    "The private approved editions are required for these source checks",
)
class ScholarlyEditionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.limits, mapping = preview.load_mapping(preview.RESEARCH, preview.read_json(preview.INDEX))
        cls.books = books.collect_authorized(preview.RESEARCH, mapping)

    def test_juzayy_has_a_sourced_basmala_and_preserves_his_gap_at_mulk_six(self):
        data = self.books["juzayy"]["chapters"]
        self.assertEqual((0, 0), (data[1][0]["from"], data[1][0]["to"]))
        self.assertIn("JK001480", data[1][0]["citation"])
        self.assertFalse(any(u["from"] <= 6 <= u["to"] for u in data[67]))

    def test_ashur_covers_the_mushaf_and_keeps_introductions_outside_verse_content(self):
        for surah, limit in self.limits.items():
            units = self.books["ashur"]["chapters"][surah]
            intros = [u for u in units if u.get("kind") == "intro"]
            self.assertEqual([(0, 0)], [(u["from"], u["to"]) for u in intros], surah)
            covered = {a for u in units if u.get("kind") != "intro" for a in range(u["from"], u["to"] + 1)}
            self.assertEqual(set(range(0 if surah == 1 else 1, limit + 1)), covered)
        starts = [u for u in self.books["ashur"]["chapters"][67] if u.get("fromWord") == 5]
        self.assertTrue(any(u["from"] == 8 and u["to"] == 10 for u in starts))

    def test_glossary_accounts_for_every_source_headword_in_the_publisher_document(self):
        glossary = self.books["gharib"]
        report = glossary["coverage"]
        self.assertEqual(11385, sum(report["counts"].values()))
        units = [u for chapter in glossary["chapters"].values() for u in chapter]
        self.assertEqual(report["placedRows"], len(units))
        self.assertEqual(len(units), len({u["id"] for u in units}))
        for unit in units:
            if unit.get("anchor") == "verse":
                self.assertEqual(unit["from"], unit["to"])
                self.assertNotIn("fromWord", unit)
                self.assertNotIn("toWord", unit)


if __name__ == "__main__":
    unittest.main()
