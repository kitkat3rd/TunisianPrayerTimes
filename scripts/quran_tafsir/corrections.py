"""Publish a reviewed, cumulative tafsir corrections snapshot to a local directory.

Repeat --staged for each release.py output whose editions you want to serve.
--reviewed is a private JSON file:
{"version":1,"files":[{"book":"muyassar","baseId":"<edition SHA-256>","version":1,
"units":[{"id":"<existing unit ID>","text":"<corrected text>",
"reason":"<reason shown to readers>","date":"YYYY-MM-DD"}]}]}.
Supply every edition and every replacement the new index should serve. Upload the
content-addressed files before tafsir-corrections.json. The RSA signing key is
a release secret corresponding to the staged catalog's corrections.publicKey.
"""

import argparse
import base64
from contextlib import closing, contextmanager
from datetime import date
from hashlib import sha256
import json
import os
from pathlib import Path
import re
import sqlite3
import subprocess
import tempfile

if __package__:
    from .release import book_base_id, validate_text
else:
    from release import book_base_id, validate_text


INDEX = "tafsir-corrections.json"
BOOKS = {"muyassar", "mukhtasar", "gharib", "juzayy", "ashur"}
QUOTES = re.compile(r"﴿[^﴿﴾]*﴾|«[^«»]*»", re.DOTALL)
VERSE_ADDRESS = re.compile(r"(?<![0-9])[0-9]+\s*:\s*[0-9]+(?:\s*[-–]\s*[0-9]+)?")


def encoded(value):
    return json.dumps(value, ensure_ascii=False, separators=(",", ":")).encode("utf-8")


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def checked_book_id(record):
    book = record["id"]
    if book not in BOOKS:
        raise ValueError(f"Unknown staged book {book}")
    pack = record.get("pack")
    if pack is not None and pack != f"quran_tafsir_{book}":
        raise ValueError(f"Unexpected pack ID for {book}: {pack!r}")
    return book


def base_units(staged, record):
    """Read the same base the device will overlay, using the full pack if present."""
    book = checked_book_id(record)
    stored = {}
    if record.get("pack"):
        db = staged / "media" / "tafsir" / f"{book}.db"
        with closing(sqlite3.connect(f"{db.resolve().as_uri()}?mode=ro", uri=True)) as conn:
            chapters = [json.loads(payload) for payload, in conn.execute("SELECT payload FROM surahs")]
    else:
        directory = staged / "assets/quran/tafsir" / book
        chapters = [read_json(p) for p in sorted(directory.glob("[0-9]*.json"))]
    for chapter in chapters:
        for unit in chapter["units"]:
            unit_id = unit["id"]
            if unit_id in stored:
                raise ValueError(f"Duplicate base unit in {book}: {unit_id}")
            stored[unit_id] = unit
    if not stored or book_base_id(stored.values()) != record["baseId"]:
        raise ValueError(f"Staged text does not match the catalog's baseId for {book}")
    return stored


def prepare_patch(staged, record, entry):
    if set(entry) != {"book", "baseId", "version", "units"}:
        raise ValueError("Each corrections file needs book, baseId, version and units")
    book = entry["book"]
    if book not in BOOKS or book != record["id"]:
        raise ValueError(f"Unknown or unstaged book {book}")
    base_id = entry["baseId"]
    if base_id != record["baseId"] or not re.fullmatch("[0-9a-f]{64}", base_id):
        raise ValueError(f"Base ID mismatch for {book}")
    version = entry["version"]
    if type(version) is not int or not 1 <= version <= 2**31 - 1:
        raise ValueError("Correction versions must be positive 32-bit integers")
    originals = base_units(staged, record)
    replacements = {}
    if not isinstance(entry["units"], list):
        raise ValueError(f"Missing replacement list for {book}")
    for unit in entry["units"]:
        if set(unit) != {"id", "text", "reason", "date"}:
            raise ValueError("A correction must supply id, text, reason and date")
        unit_id = unit["id"]
        if unit_id not in originals or unit_id in replacements:
            raise ValueError(f"Unknown or duplicate replacement in {book}: {unit_id}")
        for field in ("text", "reason"):
            if not isinstance(unit[field], str) or not unit[field].strip():
                raise ValueError(f"Missing {field} for {book}/{unit_id}")
            validate_text(unit[field], f"correction {book}/{unit_id}: {field}")
        old = originals[unit_id]
        original, replacement = old["text"], unit["text"]
        if original != replacement:
            remaining = QUOTES.sub("", replacement)
            if (any(mark in remaining for mark in "﴿﴾")
                    or QUOTES.findall(original) != QUOTES.findall(replacement)
                    or VERSE_ADDRESS.findall(original) != VERSE_ADDRESS.findall(replacement)
                    or old.get("quotedVerses") and not QUOTES.search(original)):
                raise ValueError(f"Rebuild the reviewed edition for a changed quotation in {book}/{unit_id}")
        if date.fromisoformat(unit["date"]).isoformat() != unit["date"]:
            raise ValueError(f"Expected YYYY-MM-DD for {book}/{unit_id}")
        replacements[unit_id] = {key: unit[key] for key in ("id", "text", "reason", "date")}
    patch = {"book": book, "baseId": base_id, "version": version,
             "units": [replacements[k] for k in sorted(replacements)]}
    raw = encoded(patch)
    if len(raw) >= 100_000:
        raise ValueError(f"{book} corrections meet or exceed 100 KB; ship them in the next release")
    digest = sha256(raw).hexdigest()
    item = {"book": book, "baseId": base_id, "version": version, "bytes": len(raw),
            "sha256": digest, "path": f"{book}-{version}-{digest}.json"}
    return item, raw


def publish_file(path, content):
    """The visible file is always complete, including after a stopped or retried build."""
    fd, name = tempfile.mkstemp(dir=path.parent, prefix=".tmp-")
    tmp = Path(name)
    try:
        with os.fdopen(fd, "wb") as stream:
            stream.write(content)
            stream.flush()
            os.fsync(stream.fileno())
        os.replace(tmp, path)
    finally:
        tmp.unlink(missing_ok=True)


def edition(entry):
    return entry["book"], entry["baseId"]


def check_previous_snapshot(output, public_key, items, patches):
    index_path = output / INDEX
    if not index_path.exists():
        return
    envelope = read_json(index_path)
    payload = base64.b64decode(envelope["payload"], validate=True)
    with tempfile.TemporaryDirectory() as directory:
        public = Path(directory) / "public.der"
        sig = Path(directory) / "signature.bin"
        public.write_bytes(public_key)
        sig.write_bytes(base64.b64decode(envelope["signature"], validate=True))
        subprocess.run(["openssl", "dgst", "-sha256", "-keyform", "DER", "-verify", public,
                        "-signature", sig], input=payload, stdout=subprocess.DEVNULL, check=True)
    previous = {edition(item): item for item in json.loads(payload)["files"]}
    for item in items:
        old = previous.get(edition(item))
        if old is None or old["sha256"] == item["sha256"]:
            continue
        if item["version"] <= old["version"]:
            raise ValueError(f"Increment {item['book']}'s version when changing its corrections")
        if not re.fullmatch(r"[a-zA-Z0-9_.-]+\.json", old["path"]):
            raise ValueError("Unexpected path in previous index")
        old_bytes = (output / old["path"]).read_bytes()
        if sha256(old_bytes).hexdigest() != old["sha256"]:
            raise ValueError("Previous corrections differ from their signed hash")
        old_ids = {unit["id"] for unit in json.loads(old_bytes)["units"]}
        new_ids = {unit["id"] for unit in json.loads(patches[edition(item)])["units"]}
        if not old_ids <= new_ids:
            raise ValueError(f"Supply cumulative corrections for {item['book']}")


@contextmanager
def publishing_lock(output):
    output.mkdir(parents=True, exist_ok=True)
    with (output / '.publish.lock').open('a+b') as lock:
        if os.name == 'nt':
            import msvcrt
            lock.seek(0)
            msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
        else:
            import fcntl
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        yield  # Closing the handle releases the OS lock, including after a failed run.


def publish(stages, reviewed, key, output):
    actual_key = subprocess.check_output(["openssl", "pkey", "-in", key, "-pubout", "-outform", "DER"])
    editions = {}
    for staged in ([stages] if isinstance(stages, Path) else stages):
        catalog = read_json(staged / "assets/quran/tafsir/catalog.json")
        if catalog.get("version") != 1 or catalog.get("preview", False):
            raise ValueError("Use a version 1 cleared release catalog")
        public_key = base64.b64decode(catalog["corrections"]["publicKey"], validate=True)
        if actual_key != public_key:
            raise ValueError(f"The signing key does not match the catalog in {staged}")
        for record in catalog["books"]:
            editions[checked_book_id(record), record["baseId"]] = (staged, record)
    if not editions:
        raise ValueError("Supply a cleared staged edition")
    snapshot = read_json(reviewed)
    if snapshot.get("version") != 1 or not isinstance(snapshot.get("files"), list):
        raise ValueError("Expected version 1 with a list of corrections files")
    items = []
    patches = {}
    for entry in snapshot["files"]:
        pair = edition(entry)
        if pair in patches:
            raise ValueError(f"Duplicate corrections file for {pair}")
        if pair not in editions:
            raise ValueError(f"Missing staged edition for {pair}")
        staged, record = editions[pair]
        item, raw = prepare_patch(staged, record, entry)
        items.append(item)
        patches[pair] = raw
    items.sort(key=edition)
    payload = encoded({"version": 1, "files": items})
    args = ["openssl", "dgst", "-sha256", "-sign", key, "-sigopt", "rsa_padding_mode:pkcs1"]
    signature = subprocess.check_output(args, input=payload)
    signed = encoded({"payload": base64.b64encode(payload).decode("ascii"),
                      "signature": base64.b64encode(signature).decode("ascii")})
    with publishing_lock(output):
        check_previous_snapshot(output, actual_key, items, patches)
        for item in items:
            publish_file(output / item["path"], patches[edition(item)])
        publish_file(output / INDEX, signed)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--staged", action="append", required=True, type=Path)
    parser.add_argument("--reviewed", required=True, type=Path)
    parser.add_argument("--key", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    try:
        publish(args.staged, args.reviewed, args.key, args.output)
    except (KeyError, TypeError, ValueError, OSError, sqlite3.Error, subprocess.CalledProcessError) as exc:
        parser.exit(1, f"Corrections publication failed: {exc}\n")


if __name__ == "__main__":
    main()
