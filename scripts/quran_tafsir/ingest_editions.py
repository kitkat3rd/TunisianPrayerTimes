"""Cache the verse index of Ibn Ashur under work/ for comparison with the print master.

The saved GitHub tree fixes the blob IDs for all 114 chapters. A local copy
with the same bytes is reused. Every HTTPS request uses the project's proxy.
"""

import argparse
import base64
import hashlib
import http.client
import json
import ssl
from concurrent.futures import ThreadPoolExecutor
from contextlib import closing
from pathlib import Path
from urllib.parse import urlsplit


PROJECT = Path(__file__).resolve().parents[2]
RESEARCH = PROJECT / "work" / "tafsir-research"
INDEX_TREE = "2c613b45b7e3d8bb8b5e8ee3c04d332a2d667e97"
REPO_API = "https://api.github.com/repos/spa5k/tafsir_api"
AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/156.0.0.0 Safari/537.36"


def through_proxy(url):
    request = urlsplit(url)
    if request.scheme != "https" or request.port not in (443, None):
        raise ValueError(f"Expected an HTTPS edition source, got {url}")
    with closing(http.client.HTTPSConnection(
        "127.0.0.1", 8888, timeout=45, context=ssl.create_default_context(),
    )) as connection:
        connection.set_tunnel(request.hostname, 443)
        path = request.path + ("?" + request.query if request.query else "")
        connection.request("GET", path, headers={"User-Agent": AGENT})
        response = connection.getresponse()
        if response.status != 200:
            raise OSError(f"{url} returned HTTP {response.status}")
        return response.read()


def blob_id(data):
    return hashlib.sha1(f"blob {len(data)}\0".encode("ascii") + data).hexdigest()


def cache_ashur_index(root):
    tree_path = root / "verify/gh_tahrir_ls.json"
    if tree_path.is_file():
        snapshot = tree_path.read_bytes()
        if hashlib.sha256(snapshot).hexdigest() != "8328f72bcb260782c3e683a937234210751c2990b364250cc0677c9c6fc460ee":
            raise ValueError("Unexpected local git snapshot")
        tree = json.loads(snapshot)
        chapters = [entry for entry in tree if entry["name"].endswith(".json")
                    and entry["name"][:-5].isdigit()]
    else:
        tree = json.loads(through_proxy(f"{REPO_API}/git/trees/{INDEX_TREE}"))
        if tree["sha"] != INDEX_TREE or tree["truncated"]:
            raise ValueError("Incomplete or incorrect Git tree")
        chapters = [
            {
                "sha": entry["sha"], "name": entry["path"], "size": entry["size"],
                "git_url": entry["url"],
                "download_url": "https://raw.githubusercontent.com/spa5k/tafsir_api/"
                "main/tafsir/ar-tafseer-tahrir-al-tanwir/" + entry["path"],
            }
            for entry in tree["tree"]
            if entry["type"] == "blob" and entry["path"].endswith(".json")
            and entry["path"][:-5].isdigit()
        ]
    if {int(entry["name"][:-5]) for entry in chapters} != set(range(1, 115)):
        raise ValueError("The snapshot must enumerate every surah")

    cached = {}
    for pattern in ("verify/spa5k/*.json", "full/ar-tafseer-tahrir-al-tanwir/*.json",
                    "tafsir-dl/ta*.json", "dl_q1/ashur*.json"):
        for path in root.glob(pattern):
            cached[blob_id(path.read_bytes())] = path

    out = root / "authorized/ashur-indexed"
    out.mkdir(parents=True, exist_ok=True)

    def chapter(entry):
        path = out / entry["name"]
        existing = path if path.exists() else cached.get(entry["sha"])
        data = existing.read_bytes() if existing else b""
        reused_existing = existing == path and blob_id(data) == entry["sha"]
        if blob_id(data) != entry["sha"]:
            try:
                data = through_proxy(entry["download_url"])
            except OSError:
                data = b""
        if blob_id(data) != entry["sha"]:
            record = json.loads(through_proxy(entry["git_url"]))
            data = base64.b64decode(record["content"])
        if len(data) != entry["size"] or blob_id(data) != entry["sha"]:
            raise ValueError(f"Edition blob mismatch in {entry['name']}")
        number = int(path.stem)
        records = json.loads(data)
        if not records or any(row["surah"] != number for row in records):
            raise ValueError(f"Unexpected chapter in {path}")
        if not reused_existing:
            path.write_bytes(data)
        return {
            "surah": number, "url": entry["git_url"], "bytes": len(data),
            "sha256": hashlib.sha256(data).hexdigest(), "entries": len(records),
        }

    with ThreadPoolExecutor(max_workers=6) as pool:
        files = sorted(pool.map(chapter, chapters), key=lambda entry: entry["surah"])
    info = {"edition": "QUL resource 25, spa5k/tafsir_api verse index",
            "gitTree": INDEX_TREE,
            "files": files}
    (out / "sources.json").write_text(json.dumps(info, indent=2) + "\n", encoding="utf-8")
    print(f"{len(files)} chapters, {sum(f['entries'] for f in files)} indexed entries in {out}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--research", type=Path, default=RESEARCH)
    cache_ashur_index(parser.parse_args().research)
