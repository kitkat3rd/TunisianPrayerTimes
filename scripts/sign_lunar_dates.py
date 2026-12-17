"""Sign reviewed annual date snapshots and verify the bytes a device will receive."""
import argparse
import base64
import datetime as dt
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile

from detect_tunisian_lunar_dates import EVENTS, validate_anchor_spacing, validate_override_record
from lunar_revision import DATE_FIELDS, check_metadata, check_transition, read_json, revision
from prepare_islamic_date_pr import DATA_DIRECTORY, git, tree_records

PAYLOAD_FIELDS = {"hijriYear", "revision", *DATE_FIELDS}
# RFC 5480 SubjectPublicKeyInfo for id-ecPublicKey, named curve prime256v1, uncompressed point.
P256_SPKI_PREFIX = bytes.fromhex("3059301306072a8648ce3d020106082a8648ce3d03010703420004")


def pack(data: dict) -> bytes:
    return json.dumps(data, sort_keys=True, separators=(",", ":"), ensure_ascii=True).encode("ascii")


def build_payload(record: dict) -> bytes:
    if not PAYLOAD_FIELDS.issubset(record):
        raise ValueError("A complete year requires a revision, year and three explicit date fields.")
    year = record["hijriYear"]
    revision(record)
    check_metadata(record)
    validate_override_record(record, year)
    return pack({key: record[key] for key in PAYLOAD_FIELDS})


def openssl(*args, data: bytes = b"") -> bytes:
    command = ["openssl", *map(str, args)]
    result = subprocess.run(command, input=data, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if result.returncode:
        raise ValueError(f"OpenSSL {args[0]} failed. Check key type, file format and signature.")
    return result.stdout


def checked_public_key(path: Path) -> bytes:
    der = openssl("pkey", "-pubin", "-in", path, "-outform", "DER")
    if not der.startswith(P256_SPKI_PREFIX) or len(der) != len(P256_SPKI_PREFIX) + 64:
        raise ValueError("The verification key must be an uncompressed P-256 public key in PEM format.")
    return der


def decode_base64(value: str) -> bytes:
    if not isinstance(value, str):
        raise ValueError("Expected a base64 string.")
    decoded = base64.b64decode(value, validate=True)
    if base64.b64encode(decoded).decode("ascii") != value:
        raise ValueError("Non-canonical base64 in signed record.")
    return decoded


def verify_envelope(envelope: bytes, public_key: Path) -> dict:
    outer = read_json(envelope)
    if set(outer) != {"payload", "signature"}:
        raise ValueError("Malformed signed envelope.")
    payload = decode_base64(outer["payload"])
    signature = decode_base64(outer["signature"])
    checked_public_key(public_key)
    with tempfile.TemporaryDirectory() as directory:
        sigfile = Path(directory) / "signature.der"
        sigfile.write_bytes(signature)
        openssl("dgst", "-sha256", "-verify", public_key, "-signature", sigfile, data=payload)
    record = read_json(payload)
    if set(record) != PAYLOAD_FIELDS:
        raise ValueError("Unknown or missing signed year field.")
    build_payload(record)  # Accept the signed UTF-8 bytes without imposing serializer field order.
    return record


def approved_payloads(records: dict[str, dict]) -> dict[str, bytes]:
    if not records:
        raise ValueError("No yearly date files to sign.")
    anchors = []
    payloads = {}
    for name, record in records.items():
        year = Path(name).stem
        if not re.fullmatch(r"[0-9]{4}", year) or int(year) != record.get("hijriYear"):
            raise ValueError(f"Year and filename disagree: {name}")
        payloads[name] = build_payload(record)
        for event in EVENTS.values():
            date = record[event.override_field]
            if date is not None:
                month = record["hijriYear"] * 12 + event.hijri_month
                start = dt.date.fromisoformat(date) - dt.timedelta(days=event.hijri_day - 1)
                anchors.append((month, start, f"{year}.{event.override_field}"))
    validate_anchor_spacing(anchors)
    return payloads


def sign_directory(source: Path, output: Path, private_key: Path, public_key: Path) -> None:
    public_der = checked_public_key(public_key)
    if openssl("pkey", "-in", private_key, "-pubout", "-outform", "DER") != public_der:
        raise ValueError("The signing key does not match the app's pinned public key.")
    inputs = {path.name: read_json(path.read_bytes()) for path in source.glob("*.json")}
    records = {}
    for name, payload in approved_payloads(inputs).items():
        signature = openssl("dgst", "-sha256", "-sign", private_key, data=payload)
        envelope = pack({"payload": base64.b64encode(payload).decode("ascii"),
                         "signature": base64.b64encode(signature).decode("ascii")}) + b"\n"
        verify_envelope(envelope, public_key)
        records[name] = envelope
    output.mkdir(parents=True, exist_ok=True)
    for name, envelope in records.items():
        temp = tempfile.NamedTemporaryFile(dir=output, delete=False)
        partial = Path(temp.name)
        try:
            with temp:
                temp.write(envelope)
            partial.replace(output / name)
        finally:
            partial.unlink(missing_ok=True)


def check_history(root: Path) -> None:
    """An approved year must never disappear or reuse a previously published revision."""
    if git(root, "rev-parse", "--is-shallow-repository").strip() == b"true":
        raise ValueError("Checking publication revisions requires full Git history.")
    def eligible(previous, current):
        for name in set(previous) | set(current):
            check_transition(previous.get(name), current.get(name))
        approved_payloads(current)

    # Failed deployments publish none of their years. Keep the last eligible snapshot as
    # the baseline, so an accidentally merged bad edit can be repaired by a later commit.
    previous = {}
    for sha in git(root, "rev-list", "--first-parent", "--reverse", "HEAD", "--", DATA_DIRECTORY).decode().splitlines():
        try:
            current = tree_records(root, sha)
            eligible(previous, current)
        except ValueError:
            continue
        previous = current
    working = {p.relative_to(root).as_posix(): read_json(p.read_bytes())
               for p in (root / DATA_DIRECTORY).glob("*.json")}
    eligible(previous, working)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    history = sub.add_parser("check-history")
    history.add_argument("--root", type=Path, default=Path.cwd())
    signing = sub.add_parser("sign")
    signing.add_argument("--source", type=Path, required=True)
    signing.add_argument("--output", type=Path, required=True)
    signing.add_argument("--public-key", type=Path, required=True)
    signing.add_argument("--private-key", type=Path,
                         help="Local rehearsal key. The approved job uses ISLAMIC_DATES_SIGNING_KEY_PEM.")
    args = parser.parse_args()
    try:
        if args.command == "check-history":
            check_history(args.root.resolve())
        elif args.private_key is not None:
            sign_directory(args.source, args.output, args.private_key, args.public_key)
        else:
            secret = os.environ.pop("ISLAMIC_DATES_SIGNING_KEY_PEM", "")
            if not secret:
                raise ValueError("Set the Pages environment signing key before publishing.")
            # The temporary directory is private and is always removed before artifact upload.
            with tempfile.TemporaryDirectory(dir=os.environ.get("RUNNER_TEMP")) as directory:
                key = Path(directory) / "date-signing.pem"
                key.write_text(secret, encoding="ascii")
                sign_directory(args.source, args.output, key, args.public_key)
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
