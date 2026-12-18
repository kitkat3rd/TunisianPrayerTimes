"""Index registered local tiles for comparison and for locations still awaiting review."""
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
import argparse
import json
import math
import os
from pathlib import Path
import time


PROVIDERS = {"Esri World Imagery": "e", "Google satellite": "g", "Bing aerial": "b"}
REVIEW = Path(__file__).resolve().parents[4] / "work/algeria-mosques-20261212/review"
CACHE = REVIEW / "atlas-views.json"


def view(reg):
    if not reg or not reg.get("tiles"):
        return None
    frame = [PROVIDERS[reg["provider"]], reg["zoom"], *reg["origin"], reg["side"], reg["side"]]
    if "wayback" in reg:
        # A Wayback release is an edition of the same imagery service.
        # It is neither the capture date nor another independent provider.
        if frame[0] != "e" or type(reg["wayback"]) is not int or reg["wayback"] < 1:
            raise ValueError("Invalid World Imagery archive reference")
        frame.append(reg["wayback"])
    return frame


def registration(path):
    try:
        reg = json.loads(path.read_bytes())
    except (OSError, ValueError):
        return None
    if (reg.get("provider") not in PROVIDERS or not reg.get("id")
            or reg.get("tileSize") != 256 or reg.get("projection") != "EPSG:3857"
            or any(v.startswith("9eafd300d6") for v in reg.get("tiles", {}).values())):
        return None
    frame = view(reg)
    if not frame:
        return None
    # A third provider is selected for one inspected site. Use it only from
    # that site's signed comparison, never as an automatic replacement.
    if frame[0] == "b":
        return None
    _, z, x, y, w, h = frame[:6]
    prefix = f"wayback/{frame[6]}/" if "wayback" in reg else ""
    if prefix and not path.name.endswith(".archive.json"):
        return None
    if any(f"{prefix}{z}-{i}-{j}.jpg" not in reg["tiles"]
           for i in range(x // 256, (x + w - 1) // 256 + 1)
           for j in range(y // 256, (y + h - 1) // 256 + 1)):
        return None
    return reg["id"], frame


def index(update=False):
    # Registrations are immutable. Incremental refreshes pick up additional
    # views while the national survey runs. Rebuild if files are removed.
    started = time.time()
    since = 0
    by_id = defaultdict(list)
    if update and CACHE.is_file():
        since = CACHE.stat().st_mtime - 60
        by_id.update(json.loads(CACHE.read_bytes()))
    with os.scandir(REVIEW / "imagery") as folder:
        files = sorted(Path(f.path) for f in folder if f.name.endswith(".json")
                       and (not since or f.stat().st_mtime >= since))
    print(len(files), "registrations to read", flush=True)
    with ThreadPoolExecutor(6) as pool:
        for i, record in enumerate(pool.map(registration, files)):
            if record:
                key, frame = record
                if frame not in by_id[key]:
                    by_id[key].append(frame)
            if i and i % 10000 == 0:
                print(i, "registrations read", flush=True)
    if not by_id:
        raise ValueError("No registered overheads found")
    tmp = CACHE.with_suffix(f".{os.getpid()}.tmp")
    tmp.write_text(json.dumps(by_id, separators=(",", ":")), encoding="utf-8")
    # Use the start, not the end of the scan, so concurrent arrivals are
    # included next time even if a large scan takes several minutes.
    os.utime(tmp, (started, started))
    tmp.replace(CACHE)
    print(len(by_id), "locations with local imagery")


def provider(frame):
    return PROVIDERS[frame[7]] if frame[0] == "n" else frame[0]


def views(row, candidates):
    # Keep the exact approved view first. Only offer a comparison if the
    # second source can show the complete perimeter at its original position.
    initial = row.get("view")
    if not candidates:
        return
    points = row["geometry"]["coordinates"][0] if "geometry" in row else [row["at"]]
    xy = [((lon + 180) / 360, (1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2)
          for lon, lat in points]
    # An explicitly selected archive replaces a cloud-obscured Esri view.
    # Keep the original survey and the other provider independently available.
    def preference(frame):
        chosen = frame[0] == "e" and len(frame) == 7
        return chosen, frame[1], frame[4]

    for frame in sorted(candidates, key=preference, reverse=True):
        if initial and provider(initial) == provider(frame):
            continue
        _, z, x, y, w, h = frame[:6]
        size = 256 * 2**z
        if not all(x <= u * size < x + w and y <= v * size < y + h for u, v in xy):
            continue
        if not initial:
            row["view"] = initial = frame
        else:
            row["alternate"] = frame
            return


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--update", action="store_true", help="Index only newly registered views")
    index(parser.parse_args().update)
