"""Verify the discovery-only APK and the same books delivered on demand by Play or the CDN."""

import argparse
import hashlib
import json
import re
import sys
import tempfile
import zipfile
from pathlib import Path, PurePosixPath
from urllib.parse import urlsplit
from xml.etree.ElementTree import Element


CATALOG = "base/assets/quran/tafsir/catalog.json"
PACKS = "base/assets/quran/packs.json"
PACK_LAYOUT = Path(__file__).resolve().parents[2] / "android-app/app/src/main/assets/quran/packs.json"
BOOKS = {"muyassar", "mukhtasar", "gharib", "juzayy", "ashur"}
BOOK_FIELDS = {"id", "pack", "source", "edition", "shareable", "surahs", "introSurahs", "masterSha256", "baseId"}
DIGEST = re.compile(r"[0-9a-f]{64}")
DIST = "{http://schemas.android.com/apk/distribution}"


def db_asset(book):
    return f"quran/tafsir/{book}.db"


def load_stage(path):
    stage = json.loads(path.read_bytes())
    books, files = stage["books"], stage["files"]
    if stage["version"] != 1 or not isinstance(books, list) or len(books) != len(BOOKS) or set(books) != BOOKS:
        raise ValueError("The release stage must identify all five approved tafsir books")
    expected = {CATALOG} | {f"downloads/{db_asset(book)}" for book in books}
    if not isinstance(files, dict) or set(files) != expected:
        raise ValueError("The stage needs one pinned database per book and one public base catalog")
    if any(not isinstance(value, str) or not DIGEST.fullmatch(value) for value in files.values()):
        raise ValueError("Invalid SHA-256 in the tafsir stage")
    return stage


def check_catalog(data, stage):
    if hashlib.sha256(data).hexdigest() != stage["files"][CATALOG]:
        raise ValueError("Tafsir catalog does not match its approved SHA-256")
    catalog = json.loads(data)
    if catalog.get("version") != 1 or catalog.get("preview") is not False:
        raise ValueError("Expected a non-preview discovery catalog")
    if set(catalog) - {"version", "preview", "books", "corrections"}:
        raise ValueError("Unrecognized field in the tafsir discovery catalog")
    if "corrections" in catalog and set(catalog["corrections"]) != {"indexUrl", "publicKey"}:
        raise ValueError("Unexpected corrections metadata in the tafsir catalog")
    if sorted(b["id"] for b in catalog["books"]) != sorted(stage["books"]):
        raise ValueError("Catalog book IDs do not match the approved stage")
    for book in catalog["books"]:
        if set(book) - BOOK_FIELDS or book.get("pack") != "quran_tafsir_" + book["id"]:
            raise ValueError(f"Unexpected discovery metadata or missing download for {book['id']}")
        for field in ("baseId", "masterSha256"):
            if not DIGEST.fullmatch(book[field]):
                raise ValueError(f"Invalid {field} for {book['id']}")
        for field in ("surahs", "introSurahs"):
            numbers = book.get(field, [])
            if not isinstance(numbers, list) or any(type(n) is not int or not 1 <= n <= 114 for n in numbers):
                raise ValueError(f"Invalid {field} for {book['id']}")
        if not isinstance(book["source"], str) or not isinstance(book["edition"], str) or type(book["shareable"]) is not bool:
            raise ValueError(f"Invalid edition metadata for {book['id']}")


def check_pack_catalog(data, stage):
    """Bind each app-visible download to its exact approved DB and a content-addressed archive."""
    expected = {"quran_tafsir_" + book: book for book in stage["books"]}
    downloads = {}
    layout = json.loads(data)
    cdn = urlsplit(layout["cdn"])
    if cdn.scheme != "https" or not cdn.hostname or cdn.username or cdn.password:
        raise ValueError("Invalid tafsir CDN endpoint")
    for pack in layout["packs"]:
        name, files = pack["name"], pack["files"]
        if (pack.get("kind") != "tafsir" and not name.startswith("quran_tafsir_")
                and not any(f["path"].startswith("quran/tafsir/") for f in files)):
            continue
        if name not in expected or name in downloads or pack.get("kind") != "tafsir" or pack.get("delivery") != "play":
            raise ValueError(f"Unexpected, duplicate or missing Play delivery for tafsir pack: {name}")
        if set(pack) - {"name", "kind", "delivery", "bytes", "files", "archive", "cdnPublished"}:
            raise ValueError(f"Unrecognized download metadata for {name}")
        if pack.get("cdnPublished", True) is not True:
            raise ValueError(f"CDN download unavailable for {name}")
        asset = db_asset(expected[name])
        if (len(files) != 1 or set(files[0]) != {"path", "bytes", "sha256"} or files[0]["path"] != asset
                or files[0]["sha256"] != stage["files"]["downloads/" + asset]):
            raise ValueError(f"Wrong file list or database hash for {name}")
        archive = pack["archive"]
        digest = archive["sha256"]
        if (set(archive) != {"key", "bytes", "sha256"} or type(pack["bytes"]) is not int
                or pack["bytes"] <= 0 or files[0]["bytes"] != pack["bytes"]
                or type(archive["bytes"]) is not int or archive["bytes"] <= 0 or not DIGEST.fullmatch(digest)
                or archive["key"] != f"v1/packs/{name}-{digest[:12]}.zip"):
            raise ValueError(f"Invalid size or content-addressed archive for {name}")
        downloads[name] = pack
    if downloads.keys() != expected.keys():
        raise ValueError(f"Missing tafsir downloads: {', '.join(sorted(expected.keys() - downloads.keys()))}")
    return layout["cdn"], downloads


def prepare(stage, catalog_path, packs_path, output):
    """Copy only verified public metadata, replacing any stale generated book files."""
    check_pack_catalog(packs_path.read_bytes(), stage)
    catalog = catalog_path.read_bytes()
    check_catalog(catalog, stage)
    output.mkdir(parents=True, exist_ok=True)
    library = output / "quran" / "tafsir"
    library.parent.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=output.parent) as scratch:
        prepared = Path(scratch) / "catalog"
        prepared.mkdir()
        (prepared / "catalog.json").write_bytes(catalog)
        previous = Path(scratch) / "previous"
        if library.exists():
            library.rename(previous)
        try:
            prepared.rename(library)
        except OSError:
            if previous.exists():
                previous.rename(library)
            raise


def _varint(data, pos):
    value = 0
    for shift in range(0, 70, 7):
        if pos == len(data):
            break
        byte = data[pos]
        pos += 1
        value |= (byte & 127) << shift
        if byte < 128:
            return value, pos
    raise ValueError("Malformed Android manifest protobuf varint")


def _message_fields(data):
    # AAB manifests use AAPT2's Resources.XmlNode. Its XML strings and child messages
    # are length-delimited. Skip scalar fields such as line numbers and resource IDs.
    fields = {}
    pos = 0
    while pos < len(data):
        key, pos = _varint(data, pos)
        number, wire = divmod(key, 8)
        if not number:
            raise ValueError("Invalid Android manifest protobuf field")
        if wire == 0:
            _, pos = _varint(data, pos)
        elif wire == 2:
            size, pos = _varint(data, pos)
            fields.setdefault(number, []).append(data[pos:pos + size])
            pos += size
        elif wire in (1, 5):
            pos += 8 if wire == 1 else 4
        else:
            raise ValueError("Invalid Android manifest protobuf wire type")
        if pos > len(data):
            raise ValueError("Truncated Android manifest protobuf")
    return fields


def _xml_name(fields, namespace_field, name_field):
    if len(fields.get(name_field, [])) != 1 or len(fields.get(namespace_field, [])) > 1:
        raise ValueError("Ambiguous name in compiled manifest")
    name = fields[name_field][0].decode("utf-8")
    if namespace_field in fields:
        namespace = fields[namespace_field][0].decode("utf-8")
        if namespace:
            return "{" + namespace + "}" + name
    return name


def _manifest_element(node):
    fields = _message_fields(node)
    if 1 not in fields:  # XmlNode.text
        return None
    if len(fields[1]) != 1 or 2 in fields:
        raise ValueError("Ambiguous element in compiled manifest")
    source = _message_fields(fields[1][0])
    element = Element(_xml_name(source, 2, 3))
    for raw in source.get(4, []):  # XmlElement.attribute
        attribute = _message_fields(raw)
        name = _xml_name(attribute, 1, 2)
        if name in element.attrib or len(attribute.get(3, [])) > 1:
            raise ValueError("Duplicate attribute in compiled manifest")
        element.set(name, attribute.get(3, [b""])[0].decode("utf-8"))
    for raw in source.get(5, []):  # XmlElement.child
        child = _manifest_element(raw)
        if child is not None:
            element.append(child)
    return element


def check_play_manifest(data, module):
    root = _manifest_element(data)
    if root is None or root.tag != "manifest" or root.get("split") != module:
        raise ValueError(f"Incorrect compiled Play split manifest for {module}")
    declaration = root.findall(DIST + "module")
    if len(declaration) != 1 or declaration[0].get(DIST + "type") != "asset-pack":
        raise ValueError(f"{module} is not a Play asset pack")
    delivery = declaration[0].findall(DIST + "delivery")
    if (len(delivery) != 1 or [child.tag for child in delivery[0]] != [DIST + "on-demand"]
            or len(delivery[0][0]) != 0
            or declaration[0].get(DIST + "onDemand", "true") != "true"):
        raise ValueError(f"{module} must use on-demand Play delivery")


def entry_digest(archive, entry):
    digest = hashlib.sha256()
    with archive.open(entry) as stream:
        while chunk := stream.read(1024 * 1024):
            digest.update(chunk)
    return digest.hexdigest()


def check_archive(stage, path, expected_layout=None):
    if expected_layout is None:
        expected_layout = check_pack_catalog(PACK_LAYOUT.read_bytes(), stage)
    _, expected_downloads = expected_layout
    apk = path.suffix == ".apk"
    expected = {CATALOG, PACKS}
    if not apk:
        for module, pack in expected_downloads.items():
            expected.add(f"{module}/manifest/AndroidManifest.xml")
            expected.add(f"{module}/assets/{pack['files'][0]['path']}")
    payloads = {}
    for pack in expected_downloads.values():
        file = pack["files"][0]
        for item in (file, pack["archive"]):
            payloads.setdefault(item["bytes"], set()).add(item["sha256"])

    found = set()
    with zipfile.ZipFile(path) as archive:
        for entry in archive.infolist():
            if entry.is_dir():
                continue
            name = ("base/" if apk else "") + entry.filename
            module, _, member = name.partition("/")
            if name in expected:
                if name in found:
                    raise ValueError(f"Duplicate tafsir entry in {path.name}: {entry.filename}")
                found.add(name)
                if name == PACKS:
                    if check_pack_catalog(archive.read(entry), stage) != expected_layout:
                        raise ValueError(f"Tafsir download metadata differs from the published layout in {path.name}")
                elif name == CATALOG:
                    check_catalog(archive.read(entry), stage)
                elif member == "manifest/AndroidManifest.xml":
                    check_play_manifest(archive.read(entry), module)
                else:
                    approved = expected_downloads[module]["files"][0]
                    if entry.file_size != approved["bytes"] or entry_digest(archive, entry) != approved["sha256"]:
                        raise ValueError(f"Incorrect Play database bytes in {path.name}: {entry.filename}")
                continue
            if module.startswith("quran_tafsir_"):
                if module not in expected_downloads or member != "assets.pb" or name in found:
                    raise ValueError(f"Unexpected tafsir Play module entry in {path.name}: {entry.filename}")
                found.add(name)
            if apk and entry.filename.startswith("quran_tafsir_"):
                raise ValueError(f"Play module in standalone APK: {entry.filename}")
            relative = PurePosixPath(member.casefold())
            parts = relative.parts
            raw = member.startswith(("assets/", "res/raw/", "res/raw-"))
            if raw and ({"tafsir", "tafsir-research", "tafsir-release"} & set(parts)
                        or relative.name.startswith("quran_tafsir_")
                        or (set(parts) & BOOKS and relative.suffix in {".json", ".txt", ".db", ".zip"})
                        or (relative.stem in BOOKS and relative.suffix in {".db", ".sqlite", ".zip", ".json", ".txt", ".xml"})
                        or (member.startswith("assets/quran/") and relative.suffix in {".db", ".sqlite"})):
                raise ValueError(f"Misplaced tafsir payload in {path.name}: {entry.filename}")
            # The shrinker can rename a resource. Hash size matches to catch an extra copy anywhere.
            if entry.file_size in payloads and entry_digest(archive, entry) in payloads[entry.file_size]:
                raise ValueError(f"Misplaced tafsir payload in {path.name}: {entry.filename}")
    missing = expected - found
    if missing:
        raise ValueError(f"Missing tafsir entries in {path.name}: {', '.join(sorted(missing))}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stage", required=True, type=Path)
    commands = parser.add_subparsers(dest="command", required=True)
    prep = commands.add_parser("prepare")
    prep.add_argument("--catalog", required=True, type=Path)
    prep.add_argument("--packs", required=True, type=Path)
    prep.add_argument("--output", required=True, type=Path)
    checker = commands.add_parser("verify")
    checker.add_argument("--packs", type=Path, default=PACK_LAYOUT)
    checker.add_argument("artifact", type=Path)
    args = parser.parse_args()
    stage = load_stage(args.stage)
    if args.command == "prepare":
        prepare(stage, args.catalog, args.packs, args.output)
    else:
        path = args.artifact
        archives = sorted(path.rglob("*.apk")) if path.is_dir() else [path]
        if not archives or any(p.suffix not in {".apk", ".aab"} for p in archives):
            raise ValueError(f"No APK or app bundle at {path}")
        expected_layout = check_pack_catalog(args.packs.read_bytes(), stage)
        for artifact in archives:
            check_archive(stage, artifact, expected_layout)
        print(f"Verified tafsir catalog, Cloudflare descriptors and book placement in {', '.join(p.name for p in archives)}")


if __name__ == "__main__":
    try:
        main()
    except (KeyError, TypeError, ValueError, OSError, zipfile.BadZipFile) as error:
        sys.exit(f"Tafsir packaging: {error}")
