"""Create isolated, signed 1448 test feeds for the phone and TV release rehearsal."""

import argparse
import base64
from datetime import datetime, timezone
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
from time import perf_counter

from sign_lunar_dates import sign_directory, verify_envelope


YEAR = 1448
FEED_PATH = Path("data/official-islamic-dates/v2")
MANUAL = Path(__file__).with_name("manual_lunar_date.py")
# This deliberately fictional article is transcribed offline. It must never be fetched or published.
TEST_SOURCE = "https://www.tap.info.tn/fr/rehearsal-fixture-only/1448-eid-fitr"


def build(output: Path, private_key: Path, public_key: Path) -> None:
    if output.exists() and any(output.iterdir()):
        raise ValueError("Choose an empty directory for the device test feeds.")
    output.mkdir(parents=True, exist_ok=True)
    if any(key.resolve().is_relative_to(output.resolve()) for key in (private_key, public_key)):
        raise ValueError("Store test keys outside the served directory.")

    with tempfile.TemporaryDirectory() as sandbox:
        work = Path(sandbox)
        source = work / "data" / "official-islamic-dates"
        source.mkdir(parents=True)
        record = source / f"{YEAR}.json"
        record.write_text(json.dumps({
            "hijriYear": YEAR, "revision": 1, "ramadanStart": None,
            "eidFitrDate": None, "eidAdhaDate": None,
        }), encoding="utf-8")

        stages = (
            ("empty", None, None, None),
            ("confirmed", "announce", "2027-03-09", "mardi 9 mars 2027"),
            ("corrected", "correct",  "2027-03-10", "mercredi 10 mars 2027"),
            ("withdrawn", "withdraw", "2027-03-10", "mercredi 10 mars 2027"),
        )
        for revision, (stage, operation, date, wording) in enumerate(stages, 1):
            submitted = datetime.now(timezone.utc)
            started = perf_counter()
            if operation:
                quote = (f"Le mufti de la République tunisienne a annoncé que le {wording} "
                         "sera le premier jour de l’Aïd el-Fitr en Tunisie.")
                if operation == "withdraw":
                    quote = ("Le Mufti de la République tunisienne a retiré son communiqué fixant "
                             "l’Aïd el-Fitr en Tunisie au 10 mars 2027.")
                args = [sys.executable, "-B", str(MANUAL), "--repo-root", str(work),
                        "--event", "eid_fitr", "--year", str(YEAR), "--operation", operation,
                        "--date", date, "--source", TEST_SOURCE, "--evidence-mode", "reviewed-excerpts",
                        "--statement-date", "2027-03-08", "--quote",
                        quote,
                        "--body-file", str(work / f"{stage}.md")]
                if operation == "withdraw":
                    args.extend(["--withdrawal-basis", "mufti-retraction", "--reason", "Simulated retraction for the isolated test feed."])
                subprocess.run(args, check=True)
            target = output / stage / FEED_PATH
            sign_directory(source, target, private_key, public_key)
            signed = verify_envelope((target / record.name).read_bytes(), public_key)
            expected = date if operation in {"announce", "correct"} else None
            if signed["revision"] != revision or signed["eidFitrDate"] != expected:
                raise ValueError(f"Unexpected record for {stage}: {signed}")
            elapsed_ms = round(1000 * (perf_counter() - started))
            print(f"{stage}: submitted {submitted.isoformat()}, staged revision {revision} "
                  f"at {datetime.now(timezone.utc).isoformat()} ({elapsed_ms} ms)")

        # Replay a valid older publication, and then change one byte in a valid signature.
        shutil.copytree(output / "confirmed", output / "stale")
        invalid = output / "invalid" / FEED_PATH / record.name
        invalid.parent.mkdir(parents=True)
        envelope = json.loads((output / "withdrawn" / FEED_PATH / record.name).read_bytes())
        signature = bytearray(base64.b64decode(envelope["signature"]))
        signature[-1] ^= 1
        envelope["signature"] = base64.b64encode(signature).decode("ascii")
        invalid.write_text(json.dumps(envelope), encoding="ascii")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", required=True, type=Path, help="Empty directory to serve on loopback.")
    parser.add_argument("--test-public-key", required=True, type=Path)
    parser.add_argument("--test-private-key", required=True, type=Path)
    args = parser.parse_args()
    try:
        build(args.output, args.test_private_key, args.test_public_key)
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        parser.exit(1, f"{error}\n")
