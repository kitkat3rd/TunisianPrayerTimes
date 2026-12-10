import copy
import hashlib
import json
import tempfile
import unittest
import zipfile
from pathlib import Path

from scripts.quran_tafsir import packaging


def digest(data):
    return hashlib.sha256(data).hexdigest()


def _varint(value):
    encoded = bytearray()
    while value >= 128:
        encoded.append((value & 127) | 128)
        value >>= 7
    encoded.append(value)
    return bytes(encoded)


def _field(number, value):
    if isinstance(value, str):
        value = value.encode()
    return _varint((number << 3) | 2) + _varint(len(value)) + value


def _element(name, ns="", attrs=(), children=()):
    # The same Resources.XmlNode / XmlElement format as the manifest inside a finished AAB.
    element = _field(3, name)
    if ns:
        element += _field(2, ns)
    for namespace, key, value in attrs:
        pair = _field(2, key) + _field(3, value)
        if namespace:
            pair += _field(1, namespace)
        element += _field(4, pair)
    element += b"".join(_field(5, child) for child in children)
    return _field(1, element)


def manifest(name, mode="on-demand", pack_type="asset-pack"):
    dist = "http://schemas.android.com/apk/distribution"
    delivery = _element("delivery", dist, children=[_element(mode, dist)])
    module = _element("module", dist, attrs=[(dist, "type", pack_type)], children=[delivery])
    return _element("manifest", attrs=[("", "split", name)], children=[module])


class TafsirPackagingTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.catalog = {"version": 1, "preview": False, "books": []}
        self.layout = {"cdn": "https://example.test/", "packs": []}
        self.files = {}
        self.payloads = {}
        for book in sorted(packaging.BOOKS):
            name = "quran_tafsir_" + book
            payload = ("database of " + book).encode()
            compressed = ("archived database of " + book).encode()
            self.payloads[book] = payload, compressed
            sha, archive_sha = digest(payload), digest(compressed)
            asset = f"quran/tafsir/{book}.db"
            self.files["downloads/" + asset] = sha
            self.catalog["books"].append({
                "id": book, "pack": name, "source": "Publisher", "edition": "Fixture edition",
                "masterSha256": sha, "baseId": sha, "shareable": False, "surahs": [1],
            })
            self.layout["packs"].append({
                "name": name, "kind": "tafsir", "delivery": "play", "cdnPublished": True,
                "bytes": len(payload), "files": [{"path": asset, "bytes": len(payload), "sha256": sha}],
                "archive": {"key": f"v1/packs/{name}-{archive_sha[:12]}.zip", "bytes": len(compressed), "sha256": archive_sha},
            })
        self.catalog_path = self.root / "tafsir-catalog.json"
        self.packs_path = self.root / "packs.json"
        self.stage_path = self.root / "tafsir-stage.json"
        self.output = self.root / "generated"
        self.stage = self.pin_catalog()

    def pin_catalog(self):
        raw = json.dumps(self.catalog).encode()
        self.files[packaging.CATALOG] = digest(raw)
        self.catalog_path.write_bytes(raw)
        self.packs_path.write_text(json.dumps(self.layout), encoding="utf-8")
        self.stage_path.write_text(json.dumps({"version": 1, "books": sorted(packaging.BOOKS), "files": self.files}), encoding="utf-8")
        return packaging.load_stage(self.stage_path)

    def archive(self, suffix, extra=None, layout=None, omit=None):
        files = {packaging.CATALOG: self.catalog_path.read_bytes(),
                 packaging.PACKS: json.dumps(self.layout if layout is None else layout).encode()}
        if suffix == ".aab":
            for book, (payload, _) in self.payloads.items():
                name = "quran_tafsir_" + book
                files[name + "/manifest/AndroidManifest.xml"] = manifest(name)
                files[name + "/assets.pb"] = b"assets descriptor"
                files[f"{name}/assets/quran/tafsir/{book}.db"] = payload
        if omit:
            files.pop(omit)
        files.update(extra or {})
        result = self.root / ("test" + suffix)
        with zipfile.ZipFile(result, "w") as archive:
            for path, data in files.items():
                archive.writestr(path.removeprefix("base/") if suffix == ".apk" else path, data)
        return result

    def verify(self, artifact, stage=None):
        stage = stage or self.stage
        expected = packaging.check_pack_catalog(json.dumps(self.layout).encode(), stage)
        packaging.check_archive(stage, artifact, expected)

    def test_fresh_checkout_with_only_metadata_can_build_and_purges_stale_generated_text(self):
        stale = self.output / "quran/tafsir/muyassar/1.json"
        stale.parent.mkdir(parents=True)
        stale.write_bytes(b"stale chapter")
        packaging.prepare(self.stage, self.catalog_path, self.packs_path, self.output)
        generated, = [f for f in self.output.rglob("*") if f.is_file()]
        self.assertEqual("quran/tafsir/catalog.json", generated.relative_to(self.output).as_posix())
        self.assertEqual(self.catalog_path.read_bytes(), generated.read_bytes())
        for suffix in (".apk", ".aab"):
            self.verify(self.archive(suffix))

    def test_preparation_and_artifact_verification_reject_unapproved_or_raw_catalogs(self):
        self.catalog_path.write_bytes(self.catalog_path.read_bytes() + b" ")
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            packaging.prepare(self.stage, self.catalog_path, self.packs_path, self.output)
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            self.verify(self.archive(".apk"))
        self.catalog["books"][0]["units"] = [{"text": "private chapter"}]
        stage = self.pin_catalog()
        with self.assertRaisesRegex(ValueError, "metadata"):
            self.verify(self.archive(".aab"), stage)

    def test_rejects_absent_surplus_misdelivered_or_unpinned_download_descriptors(self):
        changes = [
            lambda ps: ps.pop(),
            lambda ps: ps.append(copy.deepcopy(ps[0])),
            lambda ps: ps[0].update(delivery="cdn"),
            lambda ps: ps[0].update(cdnPublished=False),
            lambda ps: ps[0]["files"].append(copy.deepcopy(ps[0]["files"][0])),
            lambda ps: ps[0]["files"][0].update(sha256="0" * 64),
            lambda ps: ps[0]["archive"].update(key="v1/packs/latest.zip"),
        ]
        for change in changes:
            layout = copy.deepcopy(self.layout)
            change(layout["packs"])
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.verify(self.archive(".apk", layout=layout))
        for missing in (packaging.CATALOG, packaging.PACKS):
            with self.subTest(missing=missing), self.assertRaisesRegex(ValueError, "Missing tafsir entries"):
                self.verify(self.archive(".aab", omit=missing))

    def test_extra_raw_or_renamed_book_payload_cannot_reach_apk_or_bundle(self):
        book, zipped = self.payloads["ashur"]
        samples = [
            ("base/assets/quran/tafsir/ashur.db", book),
            ("base/assets/quran/tafsir/muyassar/1.json", b"old chapter"),
            ("base/assets/work/tafsir-research/source.html", b"source"),
            ("base/res/raw/asset.bin", book),
            ("base/assets/downloads/file.bin", zipped),
        ]
        for path, contents in samples:
            for suffix in (".aab", ".apk"):
                with self.subTest(path=path, suffix=suffix), self.assertRaises(ValueError):
                    self.verify(self.archive(suffix, {path: contents}))
        rogue = {"quran_tafsir_unknown/manifest/AndroidManifest.xml": manifest("quran_tafsir_unknown")}
        for suffix in (".apk", ".aab"):
            with self.subTest(suffix=suffix), self.assertRaises(ValueError):
                self.verify(self.archive(suffix, rogue))

    def test_bundle_requires_each_database_exactly_in_its_own_module(self):
        path = "quran_tafsir_ashur/assets/quran/tafsir/ashur.db"
        with self.assertRaisesRegex(ValueError, "Missing tafsir entries"):
            self.verify(self.archive(".aab", omit=path))
        with self.assertRaisesRegex(ValueError, "Incorrect Play database bytes"):
            self.verify(self.archive(".aab", {path: self.payloads["juzayy"][0]}))
        misplaced = {"quran_tafsir_juzayy/assets/quran/tafsir/ashur.db": self.payloads["ashur"][0]}
        with self.assertRaisesRegex(ValueError, "Unexpected tafsir Play module entry"):
            self.verify(self.archive(".aab", misplaced, omit=path))
        with self.assertRaisesRegex(ValueError, "Play module in standalone APK"):
            self.verify(self.archive(".apk", {path: self.payloads["ashur"][0]}))

    def test_bundle_checks_the_compiled_manifest_split_type_and_delivery_mode(self):
        name = "quran_tafsir_ashur"
        path = name + "/manifest/AndroidManifest.xml"
        for bad in (manifest(name, "install-time"), manifest(name, "fast-follow"), manifest("other"),
                    manifest(name, pack_type="feature"), b"on-demand"):
            with self.subTest(manifest=bad[:15]), self.assertRaises(ValueError):
                self.verify(self.archive(".aab", {path: bad}))
        with self.assertRaisesRegex(ValueError, "Missing tafsir entries"):
            self.verify(self.archive(".aab", omit=path))

    def test_packaged_cloudflare_descriptor_must_match_the_canonical_layout(self):
        layout = copy.deepcopy(self.layout)
        layout["cdn"] = "https://other.example.test/"
        with self.assertRaisesRegex(ValueError, "differs from the published layout"):
            self.verify(self.archive(".apk", layout=layout))
        layout = copy.deepcopy(self.layout)
        pack = layout["packs"][0]
        alternate = digest(b"another archive")
        pack["archive"].update(sha256=alternate, key=f"v1/packs/{pack['name']}-{alternate[:12]}.zip")
        with self.assertRaisesRegex(ValueError, "differs from the published layout"):
            self.verify(self.archive(".aab", layout=layout))

    def test_stage_rejects_legacy_embedded_approved_payload_and_missing_book_pin(self):
        self.files["base/assets/quran/tafsir/ashur/1.json"] = "0" * 64
        with self.assertRaisesRegex(ValueError, "one pinned database"):
            self.pin_catalog()
        del self.files["base/assets/quran/tafsir/ashur/1.json"]
        del self.files["downloads/quran/tafsir/ashur.db"]
        with self.assertRaisesRegex(ValueError, "one pinned database"):
            self.pin_catalog()
