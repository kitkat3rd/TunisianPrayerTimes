import base64
import hashlib
import json
from pathlib import Path
import shutil
import sqlite3
import subprocess
import sys
import tempfile
import unittest

from scripts.quran_tafsir import corrections


@unittest.skipUnless(shutil.which("openssl"), "publishing requires OpenSSL")
class CorrectionsTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.key = self.root / "private.pem"
        self.out = self.root / "publication"
        self.reviewed = self.root / "reviewed.json"
        self.dir = self.root / "assets/quran/tafsir"
        self.chapter = self.dir / "muyassar/1.json"
        self.chapter.parent.mkdir(parents=True)
        units = [{"id": "u1", "text": "نص"}, {"id": "u2", "text": "معنى"}]
        self.chapter.write_bytes(corrections.encoded({"units": units}))
        self.base_id = corrections.book_base_id(units)
        subprocess.run(["openssl", "genpkey", "-algorithm", "RSA", "-pkeyopt", "rsa_keygen_bits:2048",
                        "-out", self.key], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        public = subprocess.check_output(["openssl", "pkey", "-in", self.key, "-pubout", "-outform", "DER"])
        self.catalog = {"version": 1, "corrections": {"publicKey": base64.b64encode(public).decode()},
                        "books": [{"id": "muyassar", "baseId": self.base_id}]}
        self.save_catalog()
        self.unit = {"id": "u1", "text": "بيان", "reason": "تصحيح مطبعي", "date": "2026-11-27"}

    def save_catalog(self):
        (self.dir / "catalog.json").write_bytes(corrections.encoded(self.catalog))

    def publish(self, units, version=1):
        entry = {"book": "muyassar", "baseId": self.base_id, "version": version, "units": units}
        self.reviewed.write_bytes(corrections.encoded({"version": 1, "files": [entry]}))
        corrections.publish(self.root, self.reviewed, self.key, self.out)

    def test_cumulative_signed_index_and_safe_retries(self):
        self.publish([self.unit])
        self.publish([self.unit])
        envelope = corrections.read_json(self.out / corrections.INDEX)
        payload = json.loads(base64.b64decode(envelope["payload"]))
        entry, = payload["files"]
        raw = (self.out / entry["path"]).read_bytes()
        self.assertEqual(len(raw), entry["bytes"])
        self.assertEqual(hashlib.sha256(raw).hexdigest(), entry["sha256"])
        self.assertEqual([self.unit], json.loads(raw)["units"])
        second = dict(self.unit, id="u2")
        with self.assertRaisesRegex(ValueError, "Increment"):
            self.publish([self.unit, second])
        with self.assertRaisesRegex(ValueError, "cumulative"):
            self.publish([second], 2)
        self.publish([self.unit, second], 2)
        current = (self.out / corrections.INDEX).read_bytes()
        with self.assertRaisesRegex(ValueError, "Increment"):
            self.publish([self.unit], 1)
        self.assertEqual(current, (self.out / corrections.INDEX).read_bytes())

    def test_rejects_invalid_replacements_and_mismatched_base(self):
        for units in ([dict(self.unit, id="missing")], [self.unit] * 2, [dict(self.unit, date="2026-02-29")],
                      [dict(self.unit, text="م" * 55_000)], [dict(self.unit, reason=" ")]):
            with self.subTest(reason=units[0]["reason"], count=len(units)), self.assertRaises(ValueError):
                self.publish(units)
        self.chapter.write_bytes(corrections.encoded({"units": [{"id": "u1", "text": "تعديل"}]}))
        with self.assertRaisesRegex(ValueError, "baseId"):
            self.publish([self.unit])
        self.assertFalse((self.out / corrections.INDEX).exists())

    def test_rejects_preview_and_wrong_signer(self):
        self.catalog["preview"] = True
        self.save_catalog()
        with self.assertRaisesRegex(ValueError, "cleared"):
            self.publish([])
        self.catalog["preview"] = False
        self.catalog["corrections"]["publicKey"] = base64.b64encode(b"another-key").decode()
        self.save_catalog()
        with self.assertRaisesRegex(ValueError, "signing key"):
            self.publish([])

    def test_pack_is_authoritative_and_quotation_mapping_survives_correction(self):
        book = "ashur"
        units = [{"id": "intro", "text": "المقدمة"},
                 {"id": "passage", "text": "تفسير ﴿كلمة﴾", "quotedVerses": ["2:3"]}]
        path = self.root / "media/tafsir/ashur.db"
        path.parent.mkdir(parents=True)
        db = sqlite3.connect(path)
        with db:
            db.execute("CREATE TABLE surahs(surah INTEGER PRIMARY KEY, payload TEXT)")
            db.execute("INSERT INTO surahs VALUES (1, ?)", (json.dumps({"units": units}),))
        db.close()
        record = {"id": book, "baseId": corrections.book_base_id(units), "pack": "quran_tafsir_ashur"}
        self.assertEqual(set(corrections.base_units(self.root, record)), {"intro", "passage"})
        fix = dict(self.unit, id="passage", text="شرح ﴿كلمة﴾")
        data = {"book": book, "baseId": record["baseId"], "version": 2, "units": [fix]}
        corrections.prepare_patch(self.root, record, data)
        fix["text"] = "شرح ﴿كلمتين﴾"
        with self.assertRaisesRegex(ValueError, "quotation"):
            corrections.prepare_patch(self.root, record, data)

    def test_corrects_downloadable_muyassar_from_sqlite_with_reading_notes(self):
        # The fixture's older JSON contains other unit IDs. The signed patch must
        # instead address the selected SQLite edition and leave its notes intact.
        book = "muyassar"
        unit = {"id": "packed-verse", "text": "بيان"}
        chapter = {"units": [unit], "notes": [{"ayah": 3, "text": "تنبيه القراءة"}]}
        db_path = self.root / "media/tafsir/muyassar.db"
        db_path.parent.mkdir(parents=True)
        db = sqlite3.connect(db_path)
        with db:
            db.execute("CREATE TABLE surahs(surah INTEGER PRIMARY KEY, payload TEXT)")
            db.execute("INSERT INTO surahs VALUES (1, ?)", (json.dumps(chapter),))
        db.close()
        self.base_id = corrections.book_base_id([unit])
        record = {"id": book, "baseId": self.base_id, "pack": "quran_tafsir_muyassar"}
        self.catalog["books"] = [record]
        self.save_catalog()
        before = db_path.read_bytes()
        fix = dict(self.unit, id=unit["id"], text="البيان")
        self.publish([fix])
        raw = base64.b64decode(corrections.read_json(self.out / corrections.INDEX)["payload"])
        item, = json.loads(raw)["files"]
        self.assertEqual([fix], corrections.read_json(self.out / item["path"])["units"])
        self.assertEqual(before, db_path.read_bytes())

        for invalid in ("quran_tafsir_ashur", "different", ""):
            with self.subTest(pack=invalid):
                record["pack"] = invalid
                self.save_catalog()
                with self.assertRaisesRegex(ValueError, "Unexpected pack ID"):
                    self.publish([])

    def test_serves_multiple_ashur_editions_and_withdraws_only_the_omitted_one(self):
        stages = []
        entries = []
        for name, text in (("old", "بيان"), ("new", "إيضاح")):
            stage = self.root / name
            catalog_dir = stage / "assets/quran/tafsir"
            catalog_dir.mkdir(parents=True)
            source = [{"id": "intro", "text": text}, {"id": name, "text": "شرح"}]
            database = stage / "media/tafsir/ashur.db"
            database.parent.mkdir(parents=True)
            with sqlite3.connect(database) as db:
                db.execute("CREATE TABLE surahs(surah INTEGER PRIMARY KEY, payload TEXT)")
                db.execute("INSERT INTO surahs VALUES (1, ?)", (json.dumps({"units": source}),))
            db.close()
            base_id = corrections.book_base_id(source)
            record = {"id": "ashur", "baseId": base_id, "pack": "quran_tafsir_ashur"}
            (catalog_dir / "catalog.json").write_bytes(corrections.encoded(dict(self.catalog, books=[record])))
            entries.append({"book": "ashur", "baseId": base_id, "version": 1,
                            "units": [dict(self.unit, id=name)]})
            stages.append(stage)

        def write_snapshot(files):
            self.reviewed.write_bytes(corrections.encoded({"version": 1, "files": files}))

        def served():
            envelope = corrections.read_json(self.out / corrections.INDEX)
            return json.loads(base64.b64decode(envelope["payload"]))["files"]

        write_snapshot(entries)
        subprocess.run([sys.executable, corrections.__file__, "--staged", stages[0], "--staged", stages[1],
                        "--key", self.key, "--reviewed", self.reviewed, "--output", self.out], check=True)
        self.assertEqual({item["baseId"] for item in entries}, {item["baseId"] for item in served()})
        for item in served():
            patch = corrections.read_json(self.out / item["path"])
            expected, = [entry for entry in entries if entry["baseId"] == item["baseId"]]
            self.assertEqual(expected, patch)
        write_snapshot([entries[0], entries[0]])
        with self.assertRaisesRegex(ValueError, "Duplicate"):
            corrections.publish(stages, self.reviewed, self.key, self.out)
        write_snapshot([entries[0]])
        with self.assertRaisesRegex(ValueError, "Missing staged"):
            corrections.publish(stages[1], self.reviewed, self.key, self.out)
        write_snapshot([entries[1]])
        corrections.publish(stages, self.reviewed, self.key, self.out)
        self.assertEqual([entries[1]["baseId"]], [item["baseId"] for item in served()])


if __name__ == "__main__":
    unittest.main()
