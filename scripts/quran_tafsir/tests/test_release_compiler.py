import hashlib
import json
import sqlite3
from contextlib import closing
from pathlib import Path
import tempfile
import unittest

from scripts.quran_tafsir import release


class ReleaseCompilerTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.output = self.root / "staged"
        self.manifest_path = self.root / "manifest.json"
        self.unit = {
            "id": "juzayy-67-13-14", "from": 13, "to": 14,
            "text": "A📖B", "quotedVerses": ["67:14"], "fromWord": 1, "toWord": 2,
            "highlights": [{"ayah": 13, "start": 1, "end": 3}],
        }
        self.review = {
            "numbering": "madani-later", "mushafSha256": release.sha256(release.INDEX),
            "reviewer": "Fixture reviewer", "reviewedOn": "2026-11-27",
            "chapters": {"67": {"units": [self.unit]}},
        }
        self.book = {
            "id": "juzayy", "edition": "Fixture edition", "source": "Fixture credit",
            "provenance": {"method": "Fixture confidential source annotation"},
            "master": self.write_pinned("master", b"private source fixture"),
            "grant": {**self.write_pinned("grant", b"private permission fixture"),
                      "status": "approved", "channels": ["free-app"], "shareable": False},
        }

    def write_pinned(self, name, contents):
        path = self.root / name
        path.write_bytes(contents)
        return {"file": name, "sha256": hashlib.sha256(contents).hexdigest()}

    def save_inputs(self):
        self.book["editorial"] = self.write_pinned("editorial.json", json.dumps(self.review).encode())
        self.manifest_path.write_text(json.dumps({"format": "tafsir-editorial-v1", "books": [self.book]}),
                                      encoding="utf-8")

    def compile(self, output=None):
        release.compile_release(self.manifest_path, output or self.output, release.INDEX)

    def downloaded_chapter(self, book, surah):
        path = self.output / "media" / "tafsir" / f"{book}.db"
        with closing(sqlite3.connect(path.as_uri() + "?mode=ro", uri=True)) as db:
            self.assertEqual(1, db.execute("PRAGMA user_version").fetchone()[0])
            raw, = db.execute("SELECT payload FROM surahs WHERE surah = ?", (surah,)).fetchone()
            metadata = dict(db.execute("SELECT key, value FROM meta"))
        return json.loads(raw), metadata

    def test_approved_subset_is_pinned_reproducible_and_keeps_its_metadata(self):
        self.save_inputs()
        self.compile()
        self.compile()
        second = self.root / "second"
        self.compile(second)
        def contents(root):
            return {p.relative_to(root).as_posix(): p.read_bytes() for p in root.rglob("*") if p.is_file()}
        files = contents(self.output)
        self.assertEqual(files, contents(second))
        catalog_path = "assets/quran/tafsir/catalog.json"
        db_path = "media/tafsir/juzayy.db"
        self.assertEqual(set(files), {catalog_path, db_path, "tafsir-stage.json"})
        stage = json.loads(files["tafsir-stage.json"])
        self.assertEqual(["juzayy"], stage["books"])
        self.assertEqual({
            "base/" + catalog_path: hashlib.sha256(files[catalog_path]).hexdigest(),
            "downloads/quran/tafsir/juzayy.db": hashlib.sha256(files[db_path]).hexdigest(),
        }, stage["files"])
        chapter, stored = self.downloaded_chapter("juzayy", 67)
        self.assertEqual([self.unit], chapter["units"])
        catalog = json.loads(files[catalog_path])
        self.assertIs(catalog["preview"], False)
        published, = catalog["books"]
        self.assertEqual(self.book["source"], published["source"])
        self.assertEqual(self.book["edition"], published["edition"])
        self.assertNotIn("provenance", published)
        self.assertEqual(self.book["provenance"], json.loads(stored["provenance"]))
        self.assertEqual([67], published["surahs"])
        self.assertIs(published["shareable"], False)
        self.assertEqual("quran_tafsir_juzayy", published["pack"])
        for key in ("baseId", "edition", "source"):
            self.assertEqual(published[key], stored[key])

    def test_all_five_downloads_keep_passages_glosses_and_reading_notes_out_of_apk_metadata(self):
        self.save_inputs()
        books = [self.book]
        counts = {s["number"]: s["verseCount"] for s in json.loads(release.INDEX.read_bytes())["surahs"]}
        note = {
            "ayah": 13, "text": "Fixture reading note", "spoken": "Fixture spoken note",
            "spans": [{"qaloun": "x", "hafs": "y"}],
            "targetBook": "juzayy", "targetUnit": self.unit["id"],
        }
        private_text = ["A📖B", note["text"], note["spoken"]]
        for bid in ("muyassar", "mukhtasar", "gharib", "ashur"):
            marker = bid + " private fixture passage"
            private_text.append(marker)
            if bid == "gharib":
                chapters = {"67": {"units": [{"id": "g1", "from": 13, "to": 13, "text": marker,
                                             "headword": "Fixture headword", "fromWord": 1, "toWord": 1}]}}
                private_text.append("Fixture headword")
            else:
                chapters = {}
                for s, last in counts.items():
                    units = [{"id": f"{bid}-{s}", "from": 1, "to": last, "text": marker}]
                    if bid == "ashur":
                        units.append({"id": f"intro-{s}", "kind": "intro", "from": 0, "to": 0,
                                      "text": "Fixture introduction"})
                    elif s == 1:
                        units.insert(0, {"id": "opening", "from": 0, "to": 0, "text": marker})
                    chapters[str(s)] = {"units": units}
                if bid in ("muyassar", "mukhtasar"):
                    chapters["67"]["notes"] = [note]
            editorial = self.write_pinned(f"{bid}.json", json.dumps(dict(self.review, chapters=chapters)).encode())
            books.append(dict(self.book, id=bid, editorial=editorial))
        self.manifest_path.write_text(json.dumps({"format": "tafsir-editorial-v1", "books": books}), encoding="utf8")
        self.compile()
        base = self.output / "assets"
        only_file, = [p for p in base.rglob("*") if p.is_file()]
        self.assertEqual("quran/tafsir/catalog.json", only_file.relative_to(base).as_posix())
        catalog_text = json.dumps(json.loads(only_file.read_bytes()), ensure_ascii=False)
        for marker in [*private_text, "Fixture introduction", "Fixture confidential source annotation"]:
            self.assertNotIn(marker, catalog_text)
        stage = json.loads((self.output / "tafsir-stage.json").read_bytes())
        for book in json.loads(catalog_text)["books"]:
            bid = book["id"]
            self.assertEqual("quran_tafsir_" + bid, book["pack"])
            self.assertIn(f"downloads/quran/tafsir/{bid}.db", stage["files"])
            chapter, _ = self.downloaded_chapter(bid, 67)
            if bid in ("muyassar", "mukhtasar"):
                self.assertEqual([note], chapter["notes"])
            elif bid == "gharib":
                self.assertEqual("Fixture headword", chapter["units"][0]["headword"])
            elif bid == "ashur":
                self.assertEqual("Fixture introduction", chapter["units"][1]["text"])

    def test_missing_clearance_cannot_generate_a_stage(self):
        for status, channels in (("pending", ["free-app"]), ("approved", ["desk-research"]),
                                 ("approved", "no-free-app-publication")):
            with self.subTest(status=status, channels=channels):
                self.book["grant"].update(status=status, channels=channels)
                self.save_inputs()
                with self.assertRaises(ValueError):
                    self.compile()
                self.assertFalse(self.output.exists())

    def test_changed_private_file_cannot_replace_existing_release(self):
        self.save_inputs()
        self.compile()
        original = (self.output / "tafsir-stage.json").read_bytes()
        for filename in ("grant", "master", "editorial.json"):
            with self.subTest(filename=filename):
                path = self.root / filename
                saved = path.read_bytes()
                path.write_bytes(saved + b" ")
                with self.assertRaisesRegex(ValueError, "hash mismatch"):
                    self.compile()
                path.write_bytes(saved)
                self.assertEqual(original, (self.output / "tafsir-stage.json").read_bytes())

    def test_utf16_ranges_and_verse_spans_are_checked_in_the_normal_entry_point(self):
        for change in ({"highlights": [{"ayah": 13, "start": 1, "end": 2}]}, {"from": 15, "to": 14},
                       {"from": 0}, {"quotedVerses": ["67:990"]}, {"unknown": True}):
            with self.subTest(change=change):
                self.review["chapters"]["67"]["units"] = [dict(self.unit, **change)]
                self.save_inputs()
                with self.assertRaises(ValueError):
                    self.compile()
                self.assertFalse(self.output.exists())


if __name__ == "__main__":
    unittest.main()
