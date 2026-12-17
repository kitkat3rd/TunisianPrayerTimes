"""Offline release checks for the same signed annual records served by GitHub Pages."""
import base64
import json
import subprocess
import tempfile
import unittest
from pathlib import Path

import prepare_islamic_date_pr as reviews
import rehearse_lunar_dates as rehearsal
import sign_lunar_dates as publisher
from lunar_revision import check_transition, next_revision

ROOT = Path(__file__).resolve().parents[1]
FIXTURES = ROOT / "test-data/islamic-calendar"


class SignedPublicationTest(unittest.TestCase):
    def setUp(self):
        cleanup = tempfile.TemporaryDirectory()
        self.addCleanup(cleanup.cleanup)
        self.root = Path(cleanup.name)
        self.source = self.root / publisher.DATA_DIRECTORY
        self.source.mkdir(parents=True)
        self.output = self.root / "site" / "v2"
        self.record = {**json.loads((FIXTURES / "1447.json").read_bytes()), "revision": 1}

    def test_rehearsal_runs_the_manual_publisher_and_signs_every_device_phase(self):
        private, public = self.genkey("device-rehearsal")
        rehearsal.build(self.output, private, public)

        def read(stage):
            return (self.output / stage / rehearsal.FEED_PATH / "1448.json").read_bytes()

        for stage, rev, eid in (("empty", 1, None), ("confirmed", 2, "2027-03-09"),
                               ("corrected", 3, "2027-03-10"), ("withdrawn", 4, None)):
            with self.subTest(stage=stage):
                row = publisher.verify_envelope(read(stage), public)
                self.assertEqual((1448, rev, eid), (row["hijriYear"], row["revision"], row["eidFitrDate"]))
        self.assertEqual(read("confirmed"), read("stale"))
        with self.assertRaises(ValueError):
            publisher.verify_envelope(read("invalid"), public)

    def save(self):
        (self.source / "1447.json").write_text(json.dumps(self.record), encoding="utf-8")

    def genkey(self, name, curve="P-256"):
        key = self.root / (name + "-private.pem")
        public = self.root / (name + "-public.pem")
        publisher.openssl("genpkey", "-algorithm", "EC", "-pkeyopt", "ec_paramgen_curve:" + curve, "-out", key)
        public.write_bytes(publisher.openssl("pkey", "-in", key, "-pubout"))
        return key, public

    def test_approved_payload_and_withdrawal_reach_the_reader(self):
        private, public = self.genkey("rehearsal")
        for rev, adha in [(1, "2026-05-27"), (2, "2026-05-28"), (3, None)]:
            with self.subTest(revision=rev):
                self.record.update(revision=rev, eidAdhaDate=adha)
                self.save()
                publisher.sign_directory(self.source, self.output, private, public)
                envelope = (self.output / "1447.json").read_bytes()
                decoded = publisher.verify_envelope(envelope, public)
                self.assertEqual(rev, decoded["revision"])
                self.assertEqual(adha, decoded["eidAdhaDate"])
                self.assertEqual(self.record["ramadanStart"], decoded["ramadanStart"])
                self.assertEqual(json.loads(publisher.build_payload(self.record)), decoded)

    def test_android_contract_fixtures_have_valid_signatures_and_dates(self):
        public = FIXTURES / "test-verification-key.pem"
        for rev, filename, expected in [
            (1, "signed-1447.json", "2026-05-27"), (2, "signed-1447-correction.json", "2026-05-28"),
            (3, "signed-1447-withdrawal.json", None),
        ]:
            verified = publisher.verify_envelope((FIXTURES / filename).read_bytes(), public)
            self.assertEqual((rev, expected), (verified["revision"], verified["eidAdhaDate"]))

    def test_published_bytes_must_fit_the_android_downloader(self):
        valid = (FIXTURES / "signed-1447.json").read_bytes()
        with self.assertRaisesRegex(ValueError, "size limit"):
            publisher.verify_envelope(valid.ljust(8193, b" "), FIXTURES / "test-verification-key.pem")

    def test_legacy_metadata_and_event_timestamps_are_also_part_of_publication_checks(self):
        for addition in ({"lastUpdated": "unknown"}, {"sourceUrl": "https://example.test/"},
                         {"lastUpdated": "2026-02-30T12:00:00Z"}):
            with self.subTest(addition=addition), self.assertRaises(ValueError):
                publisher.build_payload({**self.record, **addition})
        original = {key: value for key, value in self.record.items() if key != "eidAdhaUpdated"}
        for stamp in (None, "2025-05-17T00:00:00Z", original["lastUpdated"]):
            corrected = {**original, "revision": 2, "eidAdhaDate": "2026-05-28", "eidAdhaUpdated": stamp}
            with self.subTest(stamp=stamp), self.assertRaisesRegex(ValueError, "timestamp"):
                check_transition(original, corrected)
        corrected["eidAdhaUpdated"] = "2026-05-17T20:00:00.000000001Z"
        check_transition(original, corrected)

    def test_tampered_payload_and_wrong_pin_do_not_publish(self):
        private, public = self.genkey("rehearsal")
        _, other = self.genkey("another")
        self.save()
        with self.assertRaises(ValueError):
            publisher.sign_directory(self.source, self.output, private, other)
        self.assertFalse(self.output.exists())
        publisher.sign_directory(self.source, self.output, private, public)
        envelope = json.loads((self.output / "1447.json").read_bytes())
        self.record["eidAdhaDate"] = "2026-05-28"
        envelope["payload"] = base64.b64encode(publisher.build_payload(self.record)).decode()
        with self.assertRaises(ValueError):
            publisher.verify_envelope(json.dumps(envelope).encode(), public)

    def test_missing_fields_wrong_revision_and_key_curve_are_rejected(self):
        for addition in ({"revision": 0}, {"revision": True}, {"revision": 2147483648},
                         {"eidAdhaDate": "2026-05-30"}):
            with self.subTest(addition=addition), self.assertRaises(ValueError):
                publisher.build_payload({**self.record, **addition})
        with self.assertRaises(ValueError):
            publisher.build_payload({k: v for k, v in self.record.items() if k != "eidFitrDate"})
        _, public = self.genkey("wrong", "P-384")
        with self.assertRaises(ValueError):
            publisher.checked_public_key(public)

    def test_inconsistent_neighboring_years_do_not_replace_the_served_feed(self):
        private, public = self.genkey("rehearsal")
        self.save()
        publisher.sign_directory(self.source, self.output, private, public)
        published = (self.output / "1447.json").read_bytes()
        # Each event falls within the three-day limit. Together they leave only 260 days in nine months.
        self.record.update(ramadanStart=None, eidFitrDate=None, eidAdhaDate="2026-05-30", revision=2)
        self.save()
        next_year = {"hijriYear": 1448, "revision": 1, "ramadanStart": "2027-02-05",
                     "eidFitrDate": None, "eidAdhaDate": None}
        (self.source / "1448.json").write_text(json.dumps(next_year), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "29 or 30"):
            publisher.sign_directory(self.source, self.output, private, public)
        self.assertEqual(published, (self.output / "1447.json").read_bytes())
        self.assertFalse((self.output / "1448.json").exists())

    def test_independent_review_updates_increment_the_published_base(self):
        before = {**self.record, "eidAdhaDate": None, "eidFitrDate": None}
        pending = {**before, "eidAdhaDate": "2026-05-27", "revision": next_revision(before)}
        main = {**before, "eidFitrDate": "2026-03-20", "revision": next_revision(before)}
        merged = reviews.merge_record("1447.json", before, main, pending)
        self.assertEqual(3, merged["revision"])
        self.assertEqual("2026-03-20", merged["eidFitrDate"])
        self.assertEqual("2026-05-27", merged["eidAdhaDate"])

    def test_withdrawal_survives_an_unrelated_pending_update(self):
        before = {**self.record, "eidAdhaDate": None}
        base = {**before, "revision": 3, "eidAdhaUpdated": "2026-05-20T19:45:00Z"}
        pending = {**before, "revision": 2, "eidFitrDate": "2026-03-21"}
        result = reviews.merge_record("1447.json", before, base, pending)
        self.assertIsNone(result["eidAdhaDate"])
        self.assertEqual(base["eidAdhaUpdated"], result["eidAdhaUpdated"])
        self.assertEqual(4, result["revision"])
        with self.assertRaisesRegex(ValueError, "withdrawn"):
            reviews.merge_record("1447.json", before, base, {**before, "eidAdhaDate": "2026-05-27"})

    def git(self, *args):
        subprocess.run(["git", "-C", str(self.root), *args], check=True, capture_output=True)

    def commit(self, message):
        self.git("add", "-A")
        self.git("-c", "user.name=Rehearsal", "-c", "user.email=test@example.invalid", "commit", "-qm", message)

    def test_history_rejects_reusing_a_revision_or_removing_a_published_year(self):
        self.git("init", "-q")
        self.save()
        self.commit("publish known year")
        good = subprocess.check_output(["git", "-C", str(self.root), "rev-parse", "HEAD"]).decode().strip()
        self.record.update(eidAdhaDate=None)
        self.save()
        self.commit("withdraw without increasing revision")
        with self.assertRaisesRegex(ValueError, "revision"):
            publisher.check_history(self.root)
        self.record.update(revision=2, eidAdhaUpdated="2026-05-20T12:15:30Z")
        self.save()
        self.commit("repair the rejected change in a higher revision")
        publisher.check_history(self.root)
        self.git("checkout", "-qb", "deletion-case", good)
        (self.source / "1447.json").unlink()
        self.commit("delete year")
        with self.assertRaisesRegex(ValueError, "deleting"):
            publisher.check_history(self.root)
        self.save()
        self.commit("restore the year and withdraw the incorrect date")
        publisher.check_history(self.root)


if __name__ == "__main__":
    unittest.main()
