"""Load the pinned QuranEnc Arabic edition of the Tafsir Center's al-Mukhtasar.

Run with --fetch to recreate the private source files in the research workspace.
The release builder calls load_mukhtasar offline.
"""

import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import http.client
import json
from pathlib import Path
import re
import ssl
from tempfile import TemporaryDirectory


MUKHTASAR_SOURCE = "https://quranenc.com/ar/browse/arabic_mokhtasar"
MUKHTASAR_EDITION = "النسخة العربية الرقمية المنشورة في موسوعة القرآن الكريم"
# Hash of the ordered [surah, ayah, source text] array, before extracting headings.
MUKHTASAR_SHA256 = "a9229c1a652cc757a75b31b8bd580783f5bf485d7d8a68d6a854040b1cecfab2"
_GROUP = re.compile(r"^([0-9]+) - ([0-9]+) - ")
_USER_AGENT = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/156.0.0.0 Safari/537.36"
)


def _source_dir(research):
    return Path(research) / "authorized" / "mukhtasar" / "quranenc"


def load_mukhtasar(research: Path) -> dict[int, list[dict]]:
    return _read_chapters(_source_dir(research))


def _read_chapters(source):
    raw_rows = []
    chapters = {}
    for surah in range(1, 115):
        source_rows = json.loads((source / f"{surah}.json").read_bytes())["result"]
        chapter = []
        for ayah, row in enumerate(source_rows, 1):
            if int(row["sura"]) != surah or int(row["aya"]) != ayah:
                raise ValueError(f"Unexpected source key at K{surah}:{ayah}")
            text = row["translation"]
            if not isinstance(text, str) or not text.strip():
                raise ValueError(f"Empty al-Mukhtasar passage at K{surah}:{ayah}")
            raw_rows.append([surah, ayah, text])
            start = end = ayah
            label = _GROUP.match(text)
            if label:
                start, end = (int(x) for x in label.groups())
                text = text[label.end():]
            elif surah == 36 and ayah in (4, 5):
                # Quranpedia book 2003 gives both entries the heading ٤ - ٥.
                # QuranEnc reproduces the same passage at each key without the heading.
                start, end = 4, 5
            if not (1 <= start <= ayah <= end <= len(source_rows)):
                raise ValueError(f"Invalid source span at K{surah}:{ayah}")
            chapter.append(dict(surah=surah, ayah=ayah, text=text, source_from=start, source_to=end))
        for row in chapter:
            members = chapter[row["source_from"] - 1:row["source_to"]]
            if any((m["source_from"], m["source_to"], m["text"]) !=
                   (row["source_from"], row["source_to"], row["text"]) for m in members):
                raise ValueError(f"Inconsistent source group at K{surah}:{row['ayah']}")
        chapters[surah] = chapter
    encoded = json.dumps(raw_rows, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    if len(raw_rows) != 6236 or hashlib.sha256(encoded).hexdigest() != MUKHTASAR_SHA256:
        raise ValueError("The al-Mukhtasar source differs from the checked QuranEnc edition")
    return chapters


def _download(research):
    source = _source_dir(research)
    source.mkdir(parents=True, exist_ok=True)
    tls = ssl.create_default_context()

    def fetch(surah, staging):
        # Explicitly connect via the project proxy and verify QuranEnc's TLS identity.
        connection = http.client.HTTPSConnection("127.0.0.1", 8888, context=tls, timeout=45)
        connection.set_tunnel("quranenc.com", 443)
        try:
            connection.request("GET", f"/api/v1/translation/sura/arabic_mokhtasar/{surah}",
                               headers={"User-Agent": _USER_AGENT, "Accept": "application/json"})
            response = connection.getresponse()
            if response.status != 200:
                raise ValueError(f"QuranEnc returned HTTP {response.status} for surah {surah}")
            raw = response.read()
            if not json.loads(raw).get("result"):
                raise ValueError(f"Missing source rows for surah {surah}")
            (staging / f"{surah}.json").write_bytes(raw)
        finally:
            connection.close()

    # Validate the candidate as a whole before replacing any saved source file.
    with TemporaryDirectory(dir=source.parent) as directory:
        staging = Path(directory)
        with ThreadPoolExecutor(max_workers=4) as pool:
            jobs = [pool.submit(fetch, surah, staging) for surah in range(1, 115)]
            for job in jobs:
                job.result()
        _read_chapters(staging)
        for chapter in staging.glob("*.json"):
            chapter.replace(source / chapter.name)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--research", type=Path, required=True)
    parser.add_argument("--fetch", action="store_true")
    args = parser.parse_args()
    if args.fetch:
        _download(args.research)
    chapters = load_mukhtasar(args.research)
    passages = sum(sum(r["ayah"] == r["source_from"] for r in chapter) for chapter in chapters.values())
    print(f"{len(chapters)} surahs, 6,236 Kufi keys, {passages:,} source passages; SHA-256 {MUKHTASAR_SHA256}")
