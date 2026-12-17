import hashlib
import json
import sqlite3
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


SCRIPT = Path(__file__).with_name("compare_inventory.py")


def collection(features):
    return {"type": "FeatureCollection", "features": features}


def building(identifier, name, longitude, latitude):
    edge = 0.0003
    corners = [
        [longitude - edge, latitude - edge], [longitude + edge, latitude - edge],
        [longitude + edge, latitude + edge], [longitude - edge, latitude + edge],
        [longitude - edge, latitude - edge],
    ]
    return {
        "type": "Feature", "id": identifier,
        "properties": {"name": name, "coordinate": [longitude, latitude], "automaticSilencingEligible": True},
        "geometry": {"type": "Polygon", "coordinates": [corners]},
    }


def inventory_record(identifier, name, point):
    return {
        "type": "Feature", "id": identifier, "properties": {"name": name},
        "geometry": {"type": "Point", "coordinates": point} if point is not None else None,
    }


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


class CompareInventoryTest(unittest.TestCase):
    def setUp(self):
        private_dir = tempfile.TemporaryDirectory()
        self.addCleanup(private_dir.cleanup)
        self.directory = Path(private_dir.name)
        self.catalogue = self.directory / "catalogue.geojson"
        self.catalogue.write_text(json.dumps(collection([
            building("TN00001", "مسجد النور", 10.1, 36.8),
            building("TN00002", "مسجد الزيتونة", 10.2, 36.8),
            building("TN00003", "مسجد التوبة", 10.2001, 36.8),
        ]), ensure_ascii=False), encoding="utf-8")
        self.output = self.directory / "review.json"

    def compare(self, input_path, *extra):
        return subprocess.run(
            [sys.executable, "-B", str(SCRIPT), "--catalogue", str(self.catalogue),
             "--inventory", str(input_path), "--output", str(self.output), *extra],
            capture_output=True, encoding="utf-8", errors="replace", timeout=30,
        )

    def write_inventory(self, records):
        path = self.directory / "inventory.geojson"
        path.write_text(json.dumps(collection(records), ensure_ascii=False), encoding="utf-8")
        return path

    def test_triage_preserves_provenance_and_ambiguous_nearby_buildings(self):
        inventory = self.write_inventory([
            inventory_record("ref-1", "مسجد النور", [10.1, 36.8]),
            inventory_record("ref-2", "Independent listing", [10.20005, 36.8]),
            inventory_record("ref-3", "مسجد غير مدرج", [10.4, 36.8]),
            inventory_record("ref-3", "مسجد غير مدرج", [10.4, 36.8]),
            inventory_record("ref-4", "Location unavailable", None),
        ])
        catalogue_digest, inventory_digest = digest(self.catalogue), digest(inventory)
        result = self.compare(inventory, "--source", "Independent example")
        self.assertEqual(result.returncode, 0, result.stderr)
        report = json.loads(self.output.read_text(encoding="utf-8"))
        self.assertEqual(report["format"], "mosque-inventory-review-v1")
        self.assertEqual(report["catalogue_digest"], catalogue_digest[:16])
        self.assertEqual(report["inventory"]["source"], "Independent example")
        self.assertEqual(report["inventory"]["sha256"], inventory_digest)
        self.assertEqual(report["totals"], {status: 1 for status in
                         ["likely_covered", "uncertain", "candidate", "duplicate", "unlocated"]})
        rows = {row["status"]: row for row in report["rows"]}
        self.assertEqual(rows["likely_covered"]["nearby"][0]["catalogue_id"], "TN00001")
        self.assertEqual({match["catalogue_id"] for match in rows["uncertain"]["nearby"]},
                         {"TN00002", "TN00003"})
        self.assertEqual(rows["candidate"]["name"], "مسجد غير مدرج")
        self.assertEqual(rows["candidate"]["longitude"], 10.4)
        self.assertIsNone(rows["unlocated"]["latitude"])
        self.assertEqual(digest(self.catalogue), catalogue_digest)
        self.assertEqual(digest(inventory), inventory_digest)

    def test_search_alias_is_evidence_for_one_canonical_site(self):
        mosque = building("TN00173", "Adel Mosque", 10.1, 36.8)
        mosque["properties"]["searchAliases"] = ["Mosquée Adel"]
        self.catalogue.write_text(json.dumps(collection([mosque])), encoding="utf-8")
        inventory = self.write_inventory([inventory_record("old", "Mosquée Adel", [10.1, 36.8])])
        result = self.compare(inventory, "--source", "Test inventory")
        self.assertEqual(result.returncode, 0, result.stderr)
        matches = json.loads(self.output.read_text(encoding="utf-8"))["rows"][0]["nearby"]
        self.assertEqual([("TN00173", True)], [(m["catalogue_id"], m["name_matches"]) for m in matches])

    def test_shared_coordinates_distinguish_different_names_from_repeated_listing(self):
        point = [10.4, 36.8]
        inventory = self.write_inventory([
            inventory_record("ref-1", "El Nour", point),
            inventory_record("ref-2", "El Houda", point),
            inventory_record("ref-3", "EL NÔUR", point),
        ])
        result = self.compare(inventory, "--source", "Independent example")
        self.assertEqual(result.returncode, 0, result.stderr)
        report = json.loads(self.output.read_text(encoding="utf-8"))
        rows = {row["source_id"]: row for row in report["rows"]}
        self.assertEqual(rows["ref-1"]["status"], "uncertain")
        self.assertEqual(rows["ref-2"]["status"], "uncertain")
        self.assertEqual(rows["ref-3"]["status"], "duplicate")
        self.assertEqual(rows["ref-3"]["duplicate_of"], "ref-1")

    def test_unverified_or_inactive_catalogue_match_stays_available_for_review(self):
        flagged = [
            ("TN00004", 10.1, {"status": "needs_review"}),
            ("TN00005", 10.2, {"useEvidence": "review_required"}),
            ("TN00006", 10.3, {"classification": "inactive_or_construction"}),
        ]
        sites, references = [], []
        for catalogue_id, longitude, fields in flagged:
            name, point = f"Site {catalogue_id}", [longitude, 36.8]
            site = inventory_record(catalogue_id, name, point)
            site["properties"].update(fields, coordinate=point, automaticSilencingEligible=False)
            sites.append(site)
            references.append(inventory_record(f"source-{catalogue_id}", name, point))
        self.catalogue.write_text(json.dumps(collection(sites)), encoding="utf-8")
        result = self.compare(self.write_inventory(references), "--source", "Independent example")
        self.assertEqual(result.returncode, 0, result.stderr)
        report = json.loads(self.output.read_text(encoding="utf-8"))
        rows = {row["source_id"]: row for row in report["rows"]}
        for catalogue_id, _, _ in flagged:
            with self.subTest(catalogue_id=catalogue_id):
                row = rows[f"source-{catalogue_id}"]
                self.assertEqual(row["status"], "uncertain")
                self.assertEqual([n["catalogue_id"] for n in row["nearby"]], [catalogue_id])

    def test_existing_review_or_catalogue_cannot_be_overwritten(self):
        inventory = self.write_inventory([inventory_record("ref-1", "Fixture", [10.1, 36.8])])
        for output in (self.output, self.catalogue, inventory):
            with self.subTest(output=output.name):
                if not output.exists():
                    output.write_bytes(b"Existing reviewer notes.")
                original = output.read_bytes()
                self.output = output
                result = self.compare(inventory, "--source", "Independent example")
                self.assertNotEqual(result.returncode, 0)
                self.assertEqual(output.read_bytes(), original)

    def test_timetable_inventory_compares_only_tunisian_records(self):
        db = self.directory / "mosques.db"
        with sqlite3.connect(db) as connection:
            connection.execute(
                "CREATE TABLE mosques(mosque_key INTEGER PRIMARY KEY, id TEXT, name TEXT, city TEXT, "
                "countryCode TEXT, longitude REAL, latitude REAL)"
            )
            connection.executemany("INSERT INTO mosques VALUES(?,?,?,?,?,?,?)", [
                (1, "local-id", "Mosque timetable", "Tunis", "TN", 10.4, 36.8),
                (2, "foreign-id", "Foreign timetable", "Paris", "FR", 2.3, 48.8),
            ])
        connection.close()
        original = digest(db)
        result = self.compare(db)
        self.assertEqual(result.returncode, 0, result.stderr)
        report = json.loads(self.output.read_text(encoding="utf-8"))
        self.assertEqual(len(report["rows"]), 1)
        self.assertEqual(report["rows"][0]["name"], "Mosque timetable")
        self.assertEqual(report["rows"][0]["status"], "candidate")
        self.assertEqual(report["inventory"]["sha256"], original)
        self.assertEqual(digest(db), original)


if __name__ == "__main__":
    unittest.main()
