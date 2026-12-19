"""Compile private, authorized editorial inputs for an Android tafsir release.

Usage: python scripts/quran_tafsir/release.py private/manifest.json new-output

The manifest is {"format":"tafsir-editorial-v1","books":[...]}.
Each book has id, edition, source (display credit), master, editorial, and grant.
master and editorial are {"file":"relative private file","sha256":"..."}.
grant has those keys plus status="approved", channels=["free-app"] (or each
of "play","apk","cdn"), and shareable=true/false. The file contains the actual
clearance record. Free-app permission covers delivery of assets for the app.

An optional top-level corrections object has a configured HTTPS indexUrl and
the Base64-encoded DER SubjectPublicKeyInfo publicKey used by the APK.

Each editorial JSON has numbering="madani-later", mushafSha256 (the app index),
reviewer, reviewedOn (ISO date), and chapters. Mechanically validated project
imports declare validation="source-alignment" and list their checks separately
from human editorial signoff. chapters maps decimal surah
numbers to {"units":[...],"notes":[...]}. An already mapped, reviewed unit has
id, from, to, text and optionally citation, kind, fromWord, toWord, highlights,
quotedVerses and headword (required for the glossary). A reading note has ayah,
text, spoken, spans ([{"qaloun":"...","hafs":"..."}]), and optionally a linked
targetBook and targetUnit. Offsets in highlights are exclusive-end UTF-16
character offsets, as used by Compose. Verse spans are inclusive. Intro units
have kind="intro" and from=to=0. Only al-Fatiha has a regular basmala unit at 0.

The distributable discovery metadata is assets/quran/tafsir/catalog.json.
Each approved work has its own downloadable media/tafsir/<id>.db, including
its passages, notes and edition metadata. Review the generated catalog and
tafsir-stage.json before adopting the catalog and its pins. This is a local
compiler. Reuse a matching build or choose a fresh output directory.
"""

import argparse
import base64
from datetime import date
import hashlib
import json
from pathlib import Path
import re
import sqlite3
from tempfile import TemporaryDirectory
from urllib.parse import urlsplit


ROOT = Path(__file__).resolve().parents[2]
INDEX = ROOT / "android-app/app/src/main/assets/quran/index.json"
BOOKS = ("muyassar", "mukhtasar", "gharib", "juzayy", "ashur")
CONCISE = ("muyassar", "mukhtasar")
DISPLAY_MARKS = re.compile(r"[\u0660-\u0669\u06f0-\u06f9یک\u200e\u200f\u061c\u2066-\u2069]")
EDITOR_MARKS = re.compile(r"\[\[|\]\]|\[\s*ص\s*[:\-]|\(\s*ص\s*[-:]|راجع\s+ج\s*\d+\s+ص\s*\d+")
MARKS = re.compile(r"[\u064b-\u065f\u0670\u06d6-\u06ed\u08d3-\u08ff]")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def json_bytes(value):
    return (json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(",", ":")) + "\n").encode()


def read_json(path):
    def unique(pairs):
        result = {}
        for key, val in pairs:
            require(key not in result, f"{path}: duplicate JSON key {key!r}")
            result[key] = val
        return result

    return json.loads(path.read_text(encoding="utf-8-sig"), object_pairs_hook=unique)


def sha256(path):
    digest = hashlib.sha256()
    with path.open("rb") as source:
        for chunk in iter(lambda: source.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def book_base_id(units):
    digest = hashlib.sha256()
    for unit in sorted(units, key=lambda u: u["id"]):
        digest.update(json_bytes([unit["id"], unit["text"]]))
    return digest.hexdigest()


def validate_text(value, where):
    require(isinstance(value, str) and value.strip(), f"{where}: empty text")
    require(not DISPLAY_MARKS.search(value), f"{where}: unexpected digit, letter or direction control")
    require(not EDITOR_MARKS.search(value), f"{where}: editorial apparatus in display text")
    require(not any(ord(c) < 32 and c not in "\n\t" for c in value), f"{where}: control character")


def pinned(root, entry):
    relative = Path(entry["file"])
    path = (root / relative).resolve(strict=True)
    require(not relative.is_absolute() and path.is_relative_to(root), f"input outside manifest directory: {relative}")
    require(sha256(path) == entry["sha256"], f"source hash mismatch: {relative}")
    return path


def number(value, low, high, where):
    require(type(value) is int and low <= value <= high, f"{where}: expected integer in {low}..{high}")


def validate_highlights(unit, where):
    highlights = unit.get("highlights", [])
    require(isinstance(highlights, list), f"{where}: bad highlights")
    body = unit["text"].encode("utf-16-le")
    for h in highlights:
        number(h["ayah"], unit["from"], unit["to"], where)
        number(h["start"], 0, len(body) // 2 - 1, where)
        number(h["end"], h["start"] + 1, len(body) // 2, where)
        # Reject endpoints inside a surrogate pair.
        body[h["start"] * 2:h["end"] * 2].decode("utf-16-le")


def unit_record(raw, book, surah, counts, word_counts):
    allowed = {"id", "from", "to", "text", "headword", "citation", "kind", "fromWord", "toWord", "quotedVerses", "highlights", "anchor"}
    require(isinstance(raw, dict) and not raw.keys() - allowed, f"{book}/{surah}: unrecognized unit fields")
    uid = raw["id"]
    require(isinstance(uid, str) and re.fullmatch(r"[A-Za-z0-9:._-]+", uid), f"{book}/{surah}: bad unit ID")
    where = f"{book}/{surah}/{uid}"
    kind = raw.get("kind", "passage")
    if kind == "intro":
        require(book == "ashur" and raw["from"] == raw["to"] == 0, f"{where}: invalid intro")
    else:
        require(kind == "passage", f"{where}: expected passage or intro")
        number(raw["from"], 0 if surah == 1 else 1, counts[surah], where)
        number(raw["to"], raw["from"], counts[surah], where)
        require(raw["from"] != 0 or raw["to"] == 0, f"{where}: separate the opening basmala")
    for key in ("text", "headword", "citation"):
        if key == "text" or key in raw:
            validate_text(raw[key], where)
    if book == "gharib":
        exact = "fromWord" in raw and "toWord" in raw
        verse_only = raw["from"] == raw["to"] and "fromWord" not in raw and "toWord" not in raw
        # The glossary adapter retains a verse-only entry only when every
        # possible occurrence has that same displayed Qaloun wording and gloss.
        require("headword" in raw and (exact or verse_only),
                f"{where}: glossary needs a headword and an unambiguous verse or word span")
    if "anchor" in raw:
        require(raw["anchor"] == "verse" and book == "gharib" and verse_only, f"{where}: invalid verse-level anchor")
    for key, verse_key in (("fromWord", "from"), ("toWord", "to")):
        if key in raw:
            number(raw[key], 1, word_counts[(surah, raw[verse_key])], where)
    if raw["from"] == raw["to"] and "fromWord" in raw and "toWord" in raw:
        require(raw["fromWord"] <= raw["toWord"], f"{where}: reversed word span")
    refs = raw.get("quotedVerses", [])
    require(isinstance(refs, list), f"{where}: bad quotedVerses")
    for ref in refs:
        require(isinstance(ref, str) and re.fullmatch(r"[1-9]\d{0,2}:(0|[1-9]\d{0,2})", ref), f"{where}: bad quotation reference")
        s, a = map(int, ref.split(":"))
        require((s, a) in word_counts and (a != 0 or s == 1), f"{where}: unknown quotation reference {ref}")
    validate_highlights(raw, where)
    return raw


def note_record(note, surah, counts, book):
    where = f"{book}/{surah}: reading note"
    fields = {"ayah", "text", "spoken", "spans", "targetBook", "targetUnit"}
    require(book in CONCISE and isinstance(note, dict) and not note.keys() - fields, where)
    number(note["ayah"], 1, counts[surah], where)
    validate_text(note["text"], where)
    require(isinstance(note["spans"], list) and note["spans"], f"{where}: missing spans")
    for span in note["spans"]:
        require(isinstance(span, dict) and {"qaloun", "hafs"} <= span.keys() <= {"qaloun", "hafs", "spoken"}, f"{where}: invalid span fields")
        for side in span.values():
            validate_text(side, where)
        require(span["qaloun"] != span["hafs"], f"{where}: identical words")
        if MARKS.sub("", span["qaloun"]) == MARKS.sub("", span["hafs"]):
            require("spoken" in note and note["spoken"] != note["text"], f"{where}: missing spoken distinction")
    if "spoken" in note:
        validate_text(note["spoken"], where)
    require(("targetUnit" in note) == ("targetBook" in note), f"{where}: incomplete link")
    if "targetBook" in note:
        require(note["targetBook"] in ("juzayy", "ashur") and isinstance(note["targetUnit"], str),
                f"{where}: invalid target")
    return dict(note)


def prepare_book(root, book, mushaf_hash, counts, word_counts):
    bid = book["id"]
    require(bid in BOOKS, f"unknown book {bid!r}")
    for k in ("edition", "source"):
        validate_text(book[k], bid)
    grant = book["grant"]
    channels = grant["channels"]
    require(isinstance(channels, list) and all(isinstance(c, str) for c in channels),
            f"{bid}: expected a list of authorized channels")
    require(grant["status"] == "approved" and ("free-app" in channels or {"play", "apk", "cdn"} <= set(channels)),
            f"{bid}: distribution channels are not cleared")
    require(type(grant["shareable"]) is bool, f"{bid}: share permission must be explicit")
    pinned(root, grant)
    pinned(root, book["master"])
    review = read_json(pinned(root, book["editorial"]))
    require(review["numbering"] == "madani-later" and review["mushafSha256"] == mushaf_hash,
            f"{bid}: wrong verse numbering or mushaf revision")
    if review.get("validation") == "source-alignment":
        require(isinstance(review.get("checks"), list) and review["checks"], f"{bid}: missing source checks")
    else:
        require(isinstance(review["reviewer"], str) and review["reviewer"].strip(), f"{bid}: review is unsigned")
    date.fromisoformat(review["reviewedOn"])
    chapters, by_id, intros = {}, {}, []
    for key, data in review["chapters"].items():
        surah = int(key)
        require(key == str(surah) and surah in counts, f"{bid}: invalid surah {key}")
        require(isinstance(data.get("units"), list), f"{bid}/{key}: expected units")
        require(not data.keys() - {"units", "notes"}, f"{bid}/{key}: unexpected chapter fields")
        units = [unit_record(u, bid, surah, counts, word_counts) for u in data["units"]]
        covered = set()
        for unit in units:
            uid = unit["id"]
            require(uid not in by_id, f"{bid}: duplicate unit {uid}")
            by_id[uid] = (surah, unit)
            if unit.get("kind") == "intro":
                require(surah not in intros, f"{bid}/{surah}: duplicate introduction")
                intros.append(surah)
            else:
                covered.update(range(unit["from"], unit["to"] + 1))
        if bid in CONCISE:
            require(covered == set(range(0 if surah == 1 else 1, counts[surah] + 1)), f"{bid}/{surah}: incomplete verse coverage")
        notes = [note_record(n, surah, counts, bid) for n in data.get("notes", [])]
        require(len({n["ayah"] for n in notes}) == len(notes), f"{bid}/{surah}: combine spans in one note per verse")
        chapters[surah] = {"units": units, "notes": notes} if notes else {"units": units}
    require(by_id, f"{bid}: no units to ship")
    if bid in CONCISE or bid == "ashur":
        require(chapters.keys() == counts.keys(), f"{bid}: expected all 114 surahs")
    if bid == "ashur":
        absent = set(counts) - set(intros)
        # A source without an identifiable introduction opens only verified ones.
        require(absent == set(review.get("unavailableIntroSurahs", [])), "ashur: account for every introduction")
    meta = dict(id=bid, source=book["source"], edition=book["edition"], shareable=grant["shareable"],
                baseId=book_base_id(unit for _, unit in by_id.values()), surahs=sorted(chapters),
                masterSha256=book["master"]["sha256"])
    if "provenance" in book:
        meta["provenance"] = book["provenance"]
    meta["pack"] = f"quran_tafsir_{bid}"
    if intros:
        meta["introSurahs"] = sorted(intros)
    return meta, chapters, by_id


def write_database(path, chapters, meta):
    path.parent.mkdir(parents=True, exist_ok=True)
    db = sqlite3.connect(path)
    try:
        with db:
            db.execute("PRAGMA user_version=1")
            db.execute("CREATE TABLE surahs(surah INTEGER PRIMARY KEY CHECK(surah BETWEEN 1 AND 114),payload TEXT NOT NULL)")
            db.executemany("INSERT INTO surahs VALUES(?,?)", ((s, json_bytes(chapters[s]).decode()) for s in sorted(chapters)))
            db.execute("CREATE TABLE meta(key TEXT PRIMARY KEY,value TEXT NOT NULL)")
            for key, value in sorted(meta.items()):
                stored = value if isinstance(value, str) else json_bytes(value).decode().rstrip("\n")
                db.execute("INSERT INTO meta VALUES(?,?)", (key, stored))
    finally:
        db.close()


def tree_hashes(root):
    return {p.relative_to(root).as_posix(): sha256(p) for p in sorted(root.rglob("*")) if p.is_file()}


def compile_release(manifest, output, mushaf):
    source = read_json(manifest)
    require(source.get("format") == "tafsir-editorial-v1" and "preview" not in source, "expected a private approved editorial manifest")
    quran = read_json(mushaf)
    counts = {s["number"]: s["verseCount"] for s in quran["surahs"]}
    require(len(counts) == 114 and sum(counts.values()) == 6214, "unexpected Madani verse total")
    words = {}
    for e in quran["entries"]:
        key = (e["surah"], e["ayah"])
        words[key] = words.get(key, 0) + len(e["text"].split())
    mushaf_hash = sha256(mushaf)
    books = {}
    for book in source["books"]:
        bid = book["id"]
        require(bid not in books, f"duplicate book {bid}")
        books[bid] = prepare_book(manifest.resolve().parent, book, mushaf_hash, counts, words)
    for _, chapters, _ in books.values():
        for s, data in chapters.items():
            for note in data.get("notes", []):
                target = note.get("targetBook")
                if not target:
                    continue
                if target not in books:
                    del note["targetBook"], note["targetUnit"]
                    continue
                anchor = books[target][2].get(note["targetUnit"])
                require(anchor is not None and anchor[0] == s and anchor[1]["from"] <= note["ayah"] <= anchor[1]["to"],
                        f"reading note at {s}:{note['ayah']} points outside a released explanation")
    output = output.resolve()
    output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=output.parent, prefix=".tafsir-build-") as temporary:
        stage = Path(temporary) / "stage"
        assets = stage / "assets" / "quran" / "tafsir"
        assets.mkdir(parents=True)
        pins = {}
        catalog = {"version": 1, "preview": False, "books": []}
        if "corrections" in source:
            cfg = source["corrections"]
            require(isinstance(cfg, dict) and cfg.keys() == {"indexUrl", "publicKey"}, "invalid corrections configuration")
            url = urlsplit(cfg["indexUrl"])
            require(url.scheme == "https" and url.hostname and not url.username and not url.password and not url.fragment,
                    "corrections index requires an HTTPS URL")
            require(base64.b64decode(cfg["publicKey"], validate=True), "empty corrections public key")
            catalog["corrections"] = cfg
        for bid in sorted(books):
            meta, chapters, _ = books[bid]
            database = stage / "media" / "tafsir" / f"{bid}.db"
            write_database(database, chapters, meta)
            pins[f"downloads/quran/tafsir/{bid}.db"] = sha256(database)
            # Detailed source inventories may contain private editorial material.
            # Only this explicit set of discovery fields goes into the APK.
            public_fields = ("id", "source", "edition", "shareable", "surahs", "introSurahs", "pack", "masterSha256", "baseId")
            catalog["books"].append({key: meta[key] for key in public_fields if key in meta})
        if books:
            (assets / "catalog.json").write_bytes(json_bytes(catalog))
        pins.update({"base/assets/quran/tafsir/" + path: digest for path, digest in tree_hashes(assets).items()})
        (stage / "tafsir-stage.json").write_bytes(json_bytes({"version": 1, "books": sorted(books), "files": pins}))
        if output.exists():
            require(output.is_dir() and tree_hashes(output) == tree_hashes(stage), f"existing output differs; choose a new directory: {output}")
        else:
            stage.rename(output)


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("manifest", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--mushaf", type=Path, default=INDEX)
    args = parser.parse_args()
    try:
        compile_release(args.manifest, args.output, args.mushaf)
    except (ValueError, KeyError, TypeError, OSError, sqlite3.Error) as error:
        parser.exit(1, f"tafsir release: {error}\n")
    print(f"Prepared {args.output} (pins: tafsir-stage.json)")


if __name__ == "__main__":
    main()
