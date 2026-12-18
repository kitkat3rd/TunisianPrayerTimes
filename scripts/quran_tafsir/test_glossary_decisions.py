from pathlib import Path
import tempfile
import unittest

if __package__:
    from . import glossary_decisions, preview
else:
    import glossary_decisions
    import preview


class GlossaryDecisionsTest(unittest.TestCase):
    def test_a_different_glossary_never_inherits_edition_decisions(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "other.json"
            path.write_bytes(b"[]")
            lookup = glossary_decisions.verified_gloss_decisions(path, path)
            self.assertIsNone(lookup(2, 168, 168, 1, 168, 10))

    @unittest.skipUnless(
        (preview.RESEARCH / "authorized/kfgqpc/gharib.json").is_file(),
        "Requires the publisher edition",
    )
    def test_decisions_apply_to_a_single_gloss_and_word_and_leave_disputed_readings_out(self):
        source = preview.RESEARCH / "authorized/kfgqpc/gharib.json"
        alignment = preview.RESEARCH / "round2/gharib/out/hafs_qaloun_words.json"
        lookup = glossary_decisions.verified_gloss_decisions(source, alignment)
        self.assertIsNotNone(lookup(2, 51, 51, 1, 51, 6))
        self.assertIsNone(lookup(2, 51, 51, 1, 51, 3))
        # These words can change the object modified or the meaning of the verb.
        for surah, ayah, entry, word in [(2, 259, 7, 52), (4, 154, 5, 12),
                                        (77, 23, 1, 0), (85, 22, 1, 2)]:
            self.assertIsNone(lookup(surah, ayah, ayah, entry, ayah, word))


if __name__ == "__main__":
    unittest.main()
