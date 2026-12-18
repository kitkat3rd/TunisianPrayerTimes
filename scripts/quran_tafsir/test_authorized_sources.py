import unittest

if __package__:
    from . import authorized_sources as sources, preview
else:
    import authorized_sources as sources
    import preview


class NativePassageGroupingTest(unittest.TestCase):
    def test_equal_words_in_separately_numbered_entries_do_not_join(self):
        rows = [
            {"source_from": 1, "source_to": 1, "text": "A"},
            {"source_from": 2, "source_to": 2, "text": "A"},
        ]
        self.assertEqual([(1, 1), (2, 2)], list(sources.published_passages(rows)))

    def test_shared_heading_on_the_final_row_includes_both_paragraphs(self):
        rows = [{"source_from": 1, "source_to": 1}, {"source_from": 1, "source_to": 2}]
        self.assertEqual([(1, 2)], list(sources.published_passages(rows)))


@unittest.skipUnless(
    (preview.RESEARCH / "authorized/kfgqpc/muyassar.json").is_file()
    and (preview.RESEARCH / "authorized/mukhtasar/quranenc/114.json").is_file(),
    "The two private source editions are required for this corpus check",
)
class AuthorizedEditionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.limits, cls.mapping = preview.load_mapping(preview.RESEARCH, preview.read_json(preview.INDEX))
        cls.books, _ = sources.collect_concise(preview.RESEARCH, cls.mapping, cls.limits)

    def test_complete_numbered_mushaf_and_separate_basmala(self):
        expected = {(s, a) for s, limit in self.limits.items() for a in range(1, limit + 1)} | {(1, 0)}
        for book in self.books.values():
            chapters = book["chapters"]
            actual = {(s, a) for s, rows in chapters.items() for row in rows
                      for a in range(row["from"], row["to"] + 1)}
            self.assertEqual(expected, actual)
            self.assertEqual((0, 0), (chapters[1][0]["from"], chapters[1][0]["to"]))

    def test_publisher_overlap_and_shared_headings(self):
        official = sources.load_muyassar(preview.RESEARCH)
        chapters = self.books["muyassar"]["chapters"]
        for surah, ayah, bounds in [(11, 82, (81, 82)), (11, 83, (82, 82)),
                                    (56, 49, (52, 52)), (56, 50, (52, 53))]:
            entry = next(u for u in chapters[surah] if u["id"] == f"muyassar-{surah}-{ayah}-{ayah}")
            self.assertEqual(bounds, (entry["from"], entry["to"]))
            self.assertEqual(official[surah][ayah - 1]["text"], entry["text"])
        joined = next(u for u in chapters[28] if u["id"] == "muyassar-28-33-34")
        self.assertEqual(official[28][32]["text"], joined["text"])
        split = next(u for u in chapters[68] if u["id"] == "muyassar-68-21-22")
        body = split["text"].encode("utf-16-le")
        for mark in split["highlights"]:
            selected = body[2 * mark["start"]:2 * mark["end"]].decode("utf-16-le")
            self.assertEqual(official[68][mark["ayah"] - 1]["text"], selected)

    def test_digital_edition_cross_reference_has_the_local_verse_number(self):
        entry = next(u for u in self.books["mukhtasar"]["chapters"][37] if u["id"] == "mukhtasar-37-31-31")
        self.assertIn("(سورة ص، الآية 83)", entry["text"])
        self.assertEqual(["38:83"], entry["quotedVerses"])


if __name__ == "__main__":
    unittest.main()
