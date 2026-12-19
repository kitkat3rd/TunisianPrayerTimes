import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

if __package__:
    from . import reading_targets
else:
    import reading_targets


class ReadingTargetsTest(unittest.TestCase):
    def test_only_the_reviewed_meaning_and_unique_explanation_get_a_link(self):
        words = [{"qaloun": "أ", "hafs": "ب"}]
        paragraph = "An independently checked explanation."
        record = {
            "1:3": {
                "words": reading_targets.span_fingerprint(words),
                "reason": "Explain the two forms.",
                "unit": "passage",
                "paragraphs": [reading_targets.fingerprint(paragraph)],
            },
        }
        with TemporaryDirectory() as directory:
            path = Path(directory) / "targets.json"
            path.write_text(json.dumps(record), encoding="utf8")
            with patch.object(reading_targets, "TABLE", path):
                for body, spans, expect_link in [
                    ("😀\n\n" + paragraph, words, True),
                    ("Different wording.", words, False),
                    (paragraph + "\n\n" + paragraph, words, False),
                    (paragraph, words + [{"qaloun": "ج", "hafs": "د"}], False),
                ]:
                    with self.subTest(body=body, spans=spans):
                        unit = {"id": "passage", "from": 2, "to": 4, "text": body}
                        note = {"ayah": 3, "spans": spans}
                        books = {"juzayy": {"chapters": {1: [unit]}}}
                        reading_targets.add_reading_targets(books, {("muyassar", 1): [note]})
                        self.assertEqual(expect_link, note.get("targetBook") == "juzayy")
                        if expect_link:
                            self.assertEqual(4, unit["highlights"][0]["start"])
                            self.assertEqual("passage", note["targetUnit"])


if __name__ == "__main__":
    unittest.main()
