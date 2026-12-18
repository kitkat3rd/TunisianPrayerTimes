"""Build the file:// review atlas from both source catalogues and the local review records.

No web service, background application or geocoder is required. The index contains
relative references to the original registered views, never copies of map images.
"""
import argparse
from collections import Counter
from functools import lru_cache
import hashlib
import json
import math
from pathlib import Path
import re
import time
from datetime import datetime, timezone
if __package__:
    from . import imagery
else:
    import imagery

HERE = Path(__file__).resolve().parent
PROJECT = HERE.parents[3]
OUTPUT = PROJECT / "mosque-dataset"
LOCAL = OUTPUT / "review-data"
ARCHIVE = OUTPUT / "polygon-catalog-2026-11-02"
ASSETS = PROJECT / "android-app/app/src/main/assets"
WORK = PROJECT / "work/algeria-mosques-20261212"
REVIEW = WORK / "review"
REVISION = "atlas-6"


def read(path):
    return json.loads(path.read_bytes())


def compact(obj):
    return json.dumps(obj, ensure_ascii=False, separators=(",", ":"), allow_nan=False)


def store(path, content):
    path.parent.mkdir(exist_ok=True, parents=True)
    tmp = path.with_suffix("." + str(time.time_ns()) + ".tmp")
    tmp.write_text(content, encoding="utf-8", newline="\n")
    for attempt in range(7):
        try:
            tmp.replace(path)
            return
        except PermissionError:
            if attempt == 6:
                raise
            time.sleep(.1 * 2 ** attempt)


def instant():
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


def activity(title, done=None, total=None, unit="places checked", running=True):
    info = {"at": instant(), "title": title, "done": done, "total": total, "unit": unit, "active": running}
    store(LOCAL / "activity.js", "window.mosqueWork(" + compact(info) + ");\n")


def batch_activity(key, total, title):
    pages = REVIEW / "recon"
    done = sum(len(read(p)["outcome"]) for p in pages.glob(key + "*.json")
               if re.fullmatch(re.escape(key) + r"\d+", p.stem))
    activity(title, done, total)


def legacy():
    path = ARCHIVE / "review-catalogue.js"
    if not path.exists():
        return {}
    raw = path.read_text("utf-8")
    return json.loads(raw[raw.index("{"):raw.rindex("}")+1])


def names(*args):
    return list(dict.fromkeys(str(s).strip() for s in args if s and str(s).strip()))


def landmark(chosen):
    path = WORK / chosen["registration"].replace("\\", "/")
    doc = read(path)["transform"]
    return ["n", doc["zoom"], *doc["worldPixelOrigin"], *doc["size"],
            path.parent.name + "/" + path.name.replace("registration.json", "native.png"),
            chosen["provider"]]


@lru_cache(maxsize=32)
def comparison_sheet(sheet, expected):
    """Use the precise second frame seen by the reviewer between tile index refreshes."""
    if not re.fullmatch(r"[a-zA-Z0-9_-]+", sheet):
        raise ValueError("Invalid comparison sheet")
    raw = (REVIEW / "sheets" / (sheet + ".changes.json")).read_bytes()
    if hashlib.sha256(raw).hexdigest() != expected:
        raise ValueError("Changed comparison sheet " + sheet)
    return json.loads(raw)


@lru_cache(maxsize=64)
def offset_comparison(tag, expected):
    """Only show a position warning for an inspected pair of atlas images."""
    if not re.fullmatch(r"[a-zA-Z0-9_-]+", tag):
        raise ValueError("Invalid image comparison")
    image = REVIEW / "sheets" / (tag + ".jpg")
    receipt = read(image.with_suffix(".json"))
    if receipt["sha256"] != expected or hashlib.sha256(image.read_bytes()).hexdigest() != expected:
        raise ValueError("Changed image comparison " + tag)
    return receipt["items"]


def research():
    reviews, frames, batches = {}, {}, []
    available = read(imagery.CACHE) if imagery.CACHE.is_file() else {}
    handoffs = sorted((read(p) for p in (REVIEW / "packets").glob("*/handoff.json")),
                      key=lambda d: d["frozen"])
    for batch in handoffs:
        results = read(WORK / batch["results"])
        batches.append([batch["frozen"], 0])
        for key, r in results.items():
            reg = r.get("registration")
            if reg:
                frames[key] = imagery.view(reg)
            elif r.get("views"):
                views = r["views"]
                preferred = next((v for v in views if key == "way/316295947" and
                                  v["registration"].endswith("osm-registration.json")), views[0])
                frames[key] = landmark(preferred)
                available[key] = [landmark(v) for v in views]
            reviews[key] = (r, len(batches) - 1, reviews.get(key, (0, 0, len(batches) - 1))[2])
    return reviews, frames, batches, available


def algeria():
    comparison_sheet.cache_clear()
    offset_comparison.cache_clear()
    notes = REVIEW / "image-offsets.json"
    offsets = read(notes) if notes.is_file() else {}
    corrections = REVIEW / "withheld.json"
    held = read(corrections) if corrections.is_file() else {}
    source = ASSETS / "mosques/algeria-mosques.geojsonl"
    exported = read(WORK / "export.json")
    if hashlib.sha256(source.read_bytes()).hexdigest() != exported["sha256"]:
        raise ValueError("The Algeria source catalogue and latest review export differ")
    reviews, frames, batches, available = research()
    rows = []
    without_pin = 0
    sites = read(WORK / "sites.json")
    for path in WORK.glob("extras-*.json"):
        sites.update(read(path))
    # Keep localities in both scripts. Aliases include alternate spellings and
    # alternate names from other listings that were matched to this mosque.
    with source.open(encoding="utf-8") as f:
        for line in f:
            entry = json.loads(line)
            key = entry["id"][3:]
            p = entry["properties"]
            if p["automaticSilencingEligible"] is not False:
                raise ValueError("Algeria must stay review-only at " + key)
            site = sites[key]
            record = {"id": entry["id"], "name": p["name"], "at": p["coordinate"],
                      "town": p["locality"], "latin": ", ".join(site["latin"]),
                      "region": site.get("wilaya") or (site["place"] or [""])[-1],
                      "aka": names(*p["searchAliases"], *site["place"], site["name"])}
            if p.get("sourceUrl"):
                record["url"] = p["sourceUrl"]
            if p["polygonEligible"]:
                r, batch, first = reviews[key]
                if r["geometry"] != entry["geometry"]:
                    raise ValueError("Review does not match source boundary for " + key)
                batches[first][1] += 1
                without_pin += not bool(r["literalPins"])
                record.update(geometry=entry["geometry"], date=r["inspectionDate"],
                              added=batch, code=r.get("code"), src=p.get("boundarySource"),
                              view=frames[key])
                if r.get("code"):
                    record["aka"].append(r["code"])
                if p.get("constructionVisibleInImagery"):
                    record["buildingWork"] = True
                    record["aka"].extend(["construction", "chantier", "قيد البناء", "طور الإنجاز"])
            candidates = available.get(key, [])
            if p.get("siteClearedInImagery"):
                decision = held[key]
                if p["polygonEligible"] or not decision.get("siteClearedInImagery"):
                    raise ValueError("Unmatched cleared site at " + key)
                # Show the cleared parcel and the earlier building in the same
                # map. Neither view gets a live boundary or contributes to progress.
                before, after = (read(REVIEW / decision["siteViews"][k]) for k in ("standing", "cleared"))
                if before["id"] != key or after["id"] != key:
                    raise ValueError("Wrong historical comparison at " + key)
                record.update(cleared=True, view=imagery.view(after), alternate=imagery.view(before))
                candidates = []
            if p["polygonEligible"]:
                # When a displaced label was corrected using a second listing,
                # the opposite view can be indexed under that listing. Keep the
                # final polygon and let views() require coverage of every vertex.
                window = (r.get("registration") or {}).get("windowFor")
                if window and window != key:
                    candidates = candidates + available.get(window, [])
            chosen_third = (p["polygonEligible"] and
                            r.get("secondView", {}).get("provider") == "Bing aerial")
            if not chosen_third:
                imagery.views(record, candidates)
            if p["polygonEligible"] and "alternate" not in record and r.get("secondView"):
                # The imagery index can lag a newly traced village or a wider
                # survey of a minaret. The frozen comparison already identifies
                # the exact opposite view. Also use it for an explicit third
                # source where clouds obscure the default comparison.
                proof = r["secondView"]
                comparison = comparison_sheet(r["sheet"], proof["comparison"])[r["code"]]
                other = comparison["otherRegistration"]
                if (comparison["id"] != key or other["provider"] != proof["provider"]
                        or other["id"] not in (key, window)):
                    raise ValueError("Mismatched comparison for " + key)
                imagery.views(record, [imagery.view(other)])
                if "alternate" not in record:
                    raise ValueError("Incomplete comparison for " + key)
            if p["polygonEligible"] and "alternate" in record and key in offsets:
                # Changed outlines or frames require a fresh visual comparison.
                note = offsets[key]
                inspected = {"id": key, "sheet": r["sheet"], "frames": [record["view"], record["alternate"]]}
                if all(note[field] == value for field, value in inspected.items()):
                    pairs = offset_comparison(note["comparison"], note["sha256"])
                    if pairs.get(record["code"]) != inspected:
                        raise ValueError("Mismatched image offset for " + key)
                    record["offset"] = True
            rows.append(record)
    counts = Counter(bool(q.get("geometry")) for q in rows)
    if counts[True] != exported["counts"]["confirmed_mosque_portion"]:
        raise ValueError("Incomplete Algeria atlas")
    return {"rows": rows, "batches": batches, "withoutPin": without_pin, "hash": exported["sha256"]}


def tunisia():
    source = ASSETS / "mosques/tunisia-mosques.geojson"
    app = read(source)["features"]
    d = legacy()
    archived = {r["id"]: r for group in ("full", "portions")
                for r in d.get(group, {}).get("features", [])}
    roster = {r["original"]["id"]: r for group in ("inventory", "standalone") for r in d.get(group, [])}
    govs = read(ASSETS / "gouvernorats.json")["gouvernorats"]
    gov_by_id = {str(g["id"]): g for g in govs}
    del_by_id = {str(s["id"]): (g, s) for g in govs for s in g["delegations"]}
    places = list(del_by_id.values())
    keys = {row["id"] for row in app}
    rows = []
    for row in app + [a for k, a in archived.items() if k not in keys]:
        key = row["id"]
        p = row["properties"]
        before = archived.get(key, {}).get("properties", {})
        ref = roster.get(key, {})
        o = {**before, **ref.get("original", {})}
        position = p.get("coordinate") or [o.get("lon"), o.get("lat")]
        if not all(isinstance(v, (int, float)) for v in position):
            g = row["geometry"]
            position = (g["coordinates"][0] if g["type"] == "Polygon" else g["coordinates"][0][0])[0]
        gov, sub = del_by_id.get(str(o.get("delegation_id")), (None, None))
        if not sub:
            gov, sub = min(places, key=lambda a: ((a[1]["lng"] - position[0]) * .82)**2 + (a[1]["lat"] - position[1])**2)
        gov = gov_by_id.get(str(o.get("gouvernorat_id")), gov)
        region = ref.get("governorate") or gov["nomFr"]
        city = o.get("delegation") or sub["nomFr"]
        address = str(o.get("addr") or "").replace(";", " ")
        record = {"id": key, "name": p.get("name") or o.get("name") or "مسجد",
                  "at": position, "region": region,
                  "town": ", ".join(names(o.get("neighborhood"), city, region)),
                  "latin": "، ".join(names(sub["nomAr"], gov["nomAr"])),
                  "aka": names(p.get("nameAr"), p.get("nameFr"), *(p.get("searchAliases") or []),
                               o.get("name"), sub["nomFr"], gov["nomFr"], address),
                  "date": d.get("lastInvestigated", {}).get(key)}
        if p.get("sourceUrl"):
            record["url"] = p["sourceUrl"]
        if key not in keys:
            record["archive"] = True
        if row.get("geometry", {}).get("type") in ("Polygon", "MultiPolygon"):
            record["geometry"] = row["geometry"]
        rows.append(record)
    return {"rows": rows, "publication": d.get("publication"),
            "hash": hashlib.sha256(source.read_bytes()).hexdigest()}


def build():
    dz = algeria()
    tn = tunisia()
    data = {"dz": dz, "tn": tn}
    payload = compact(data)
    version = hashlib.sha256((REVISION + payload).encode()).hexdigest()[:16]
    stamp = {"id": version, "at": instant()}
    store(LOCAL / "catalogue.js", "window.mosqueCatalogue(" + compact(stamp) + "," + payload + ");\n")
    if (HERE / "page.html").exists():
        page = (HERE / "page.html").read_text("utf8")
        for marker, file in [("<!-- STYLE -->", "page.css"), ("<!-- APPLICATION -->", "page.js")]:
            page = page.replace(marker, (HERE / file).read_text("utf8"))
        store(OUTPUT / "review.html", page)
    store(LOCAL / "version.js", "window.mosqueVersion(" + compact(stamp) + ");\n")
    print("Atlas", version, {k: len(v["rows"]) for k, v in data.items()}, "satellite views",
          sum(bool(r.get("view")) for r in dz["rows"]), "comparisons",
          sum("alternate" in r for r in dz["rows"]))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--work")
    parser.add_argument("--batch")
    parser.add_argument("--done", type=int)
    parser.add_argument("--total", type=int)
    parser.add_argument("--finished", action="store_true")
    args = parser.parse_args()
    if args.batch:
        batch_activity(args.batch, args.total, args.work)
    elif args.work:
        activity(args.work, args.done, args.total, running=not args.finished)
    else:
        build()
