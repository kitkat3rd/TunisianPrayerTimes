"""Locate Algerian mosque listings, preserving source identity and all screening decisions.

This step prepares research inputs. It cannot grant silencing approval.
Run with Python 3.12+, pyosmium 4.3.1 and Shapely 2.1.
"""

import argparse
from collections import Counter, defaultdict
from hashlib import sha256
import json
from math import cos, hypot, radians
from pathlib import Path
import re
import unicodedata

import shapely
from shapely.geometry import Point, shape

ROOT = Path(__file__).resolve().parents[3]
ASSETS = ROOT / "android-app/app/src/main/assets/mosques"
TUNISIA = ASSETS / "tunisia-mosques.geojson"
ARABIC = re.compile("[ء-ي]")
# The source flag also matches جامعة and الجامعية, and misses several local spellings.
MOSQUE = re.compile(
    r"(?<![ء-ي])(?:ال)?(?:مسجيد|مسجد|مصل[ىي]\b|جامع\b)|"
    r"\b(?:m[ou]s+qu?ee?s?|m[aeuo]s+d?j[aie]de?|l?d?j[ae]m[ae]+[a3]?|"
    r"mou?s+[ae]ll?a|musall?a|salle de priere|prayer room|t[ai]mezgu?ida)\b|ⵜⴰⵎⵣⴳⵉⴷⴰ"
)
OTHER = re.compile(
    r"^(?:ال)?(?:مدرس[ةه]|جمعي[ةه]|محل|محلات|بوابة|موقف|مدخل|مكتبة|جزار|قرب|بجانب|"
    r"اقامة|سكن|تحت|مؤسسة|موقع|ارضية|قطعة ارض|ساحة|شارع|مقهى|مقبرة|روضة|محطة|طريق|بن جامع|"
    r"معهد|ابتدائية|صيدلية|مسكن|دار الوضوء|مئذنة|منارة|مراحيض|حمام|ملعب|فندق|مخبزة)\b|"
    r"\b(?:university|universite|school|ecole|mausoleum|mausolee|cimetiere|cemetery|"
    r"minaret|minarate|museum|musee|association|parking|station|boutique|jardin|hotel|gare|"
    r"librairie|bus stop|restaurant|shop|pharmacie|boulangerie|ruins?|demolished)\b"
)
PLANNED = re.compile(
    r"(?:مشروع|ارضية|قيد (?:البناء|الانجاز|الانشاء)|في طور|تحت الانشاء|طور البناء|"
    r"مسجد مستقبلي|مخصص لبناء|اطلال|مهجور|مشيد مستقبلا)|\b(?:projet|future?|construction|proposed|abandoned)\b"
)
GENERIC = {"جامع", "مسجد", "المسجد", "الجامع", "المصلى", "مصلى", "mosquee", "mosque", "masjid", "mosquees"}


def normalized(s):
    folded = unicodedata.normalize("NFKD", s.lower())
    return " ".join("".join(c if c.isalnum() else " " for c in folded
                            if c != "ـ" and not unicodedata.combining(c)).split())


def screening(title):
    s = normalized(title)
    if not MOSQUE.search(s):
        return "unclear_title"
    if OTHER.search(s) or PLANNED.search(s):
        return "check_other_use"
    return "mosque_title"


def fingerprint(path):
    with path.open("rb") as f:
        from hashlib import file_digest
        return file_digest(f, "sha256").hexdigest()


def write(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":"), allow_nan=False),
                    encoding="utf-8", newline="\n")


def extract(pbf, directory):
    import osmium
    processor = osmium.FileProcessor(pbf).with_locations().with_areas().with_filter(
        osmium.filter.TagFilter(("amenity", "place_of_worship"), ("building", "mosque"),
                               ("amenity", "mosque"), ("boundary", "administrative"),
                               ("religion", "muslim"), ("building:use", "mosque"),
                               ("place_of_worship", "mosque"), ("building", "musalla"),
                               ("amenity", "prayer_room")))
    geom = osmium.geom.WKBFactory()
    sites, admin = {}, {}
    for o in processor:
        if o.is_way() or o.is_relation():
            continue
        tags = dict(o.tags)
        boundary = tags.get("boundary") == "administrative"
        if boundary and not o.is_area():
            continue
        kind = "node" if o.is_node() else ("way" if o.from_way() else "relation")
        key = f"{kind}/{o.id if o.is_node() else o.orig_id()}"
        g = shapely.from_wkb(geom.create_multipolygon(o) if o.is_area() else geom.create_point(o))
        if g.geom_type == "MultiPolygon" and len(g.geoms) == 1:
            g = g.geoms[0]
        (admin if boundary else sites)[key] = dict(tags=tags, geometry=shapely.geometry.mapping(g))
    write(directory / "osm-admin.json", admin)
    write(directory / "osm-sites.json", sites)
    write(directory / "osm-source.json", {"sha256": fingerprint(pbf),
                                         "timestamp": processor.header.get("osmosis_replication_timestamp")})


class Areas:
    def __init__(self, regions):
        self.labels = [r["tags"] for r in regions]
        self.tree = shapely.STRtree([shape(r["geometry"]) for r in regions])

    def at(self, point):
        ids = sorted(self.tree.query(point, predicate="intersects"))
        return self.labels[ids[0]] if ids else {}


def clean(value):
    return " ".join("".join(c for c in value if unicodedata.category(c) not in {"Cc", "Cf"})
                    .replace("🕌", " ").split()).strip(" -,;،*")


def names(tags):
    return list(dict.fromkeys(clean(part) for key in ["name:ar", "name", "name:fr", "name:en",
                                                       "alt_name", "alt_name:fr", "alt_name:ar",
                                                       "alt_name:en", "name:kab", "loc_name"]
                              for part in tags.get(key, "").split(";") if clean(part)))


def worship(tags):
    if (tags.get("religion") not in {None, "muslim"} or
        tags.get("building") in {"ruins", "construction", "shrine", "house", "mausoleum", "chapel"} or
        tags.get("historic") in {"ruins", "tomb", "archaeological_site"} or
        tags.get("building:part") or tags.get("tower:type") or tags.get("man_made") or
        tags.get("landuse") in {"cemetery", "residential"} or tags.get("tourism") == "museum" or
        any(tags.get(k) == "yes" or f"{k}:amenity" in tags
            for k in ("disused", "abandoned", "demolished", "proposed", "construction", "ruins"))):
        return False
    label = normalized(tags.get("name", ""))
    if (OTHER.search(label) or PLANNED.search(label) or
        (re.search(r"\b(?:ضريح|مقام|زاوية|الزاوية|زاويه|tombeau|zaouia|zawiya|shrine|marabout)\b", label)
         and not MOSQUE.search(label))):
        return False
    if tags.get("amenity") == "place_of_worship":
        return tags.get("religion") == "muslim" or bool(MOSQUE.search(label)) or tags.get("building") == "mosque"
    return (tags.get("amenity") in {"prayer_room", "mosque", None}
            and (tags.get("building") == "mosque" or tags.get("amenity") == "mosque")
            and any(MOSQUE.search(normalized(n)) for n in names(tags)))


def metres(p, geometry):
    # Local tangent approximation for short distances only.
    nearest = shapely.shortest_line(p, geometry).coords[-1]
    return hypot((nearest[0] - p.x) * cos(radians(p.y)), nearest[1] - p.y) * 111_200


def site_label(labels):
    useful = [s for s in labels if normalized(s) not in GENERIC]
    preferred = next((s for s in useful if ARABIC.search(s) and not re.search("[A-Za-z]", s)), None)
    if preferred:
        return preferred
    return (useful or ["مسجد"])[0]


def prepare(listings, directory):
    raw = json.loads(listings.read_bytes())
    if not raw or len({r["fid"] for r in raw}) != len(raw):
        raise ValueError("Missing or repeated source identity")
    osm = json.loads((directory / "osm-sites.json").read_bytes())
    adm = json.loads((directory / "osm-admin.json").read_bytes())
    country, = [shape(v["geometry"]) for v in adm.values() if v["tags"].get("ISO3166-1") == "DZ"
                and v["tags"].get("admin_level") == "2"]
    shapely.prepare(country)
    communes, wilayas = [Areas([v for v in adm.values() if v["tags"].get("admin_level") == level
                               and v["tags"].get("name:ar")]) for level in ("8", "4")]
    old = json.loads(TUNISIA.read_bytes())["features"]
    owners = [f["id"] for f in old]
    previous = shapely.STRtree([shape(f["geometry"]) for f in old])

    def existing(geometry):
        for i in sorted(previous.query(geometry, predicate="dwithin", distance=.00025)):
            other = previous.geometries[i]
            if geometry.intersects(other) or metres(geometry.representative_point(), other) <= 12:
                return owners[i]
        return None

    sites, decisions, links = {}, {}, {}
    outlines = {}
    for key, r in osm.items():
        t = r["tags"]
        if not worship(t):
            continue
        g = shape(r["geometry"])
        if not g.is_valid or g.is_empty or not country.covers(g):
            continue
        if legacy := existing(g):
            links[key] = legacy
            continue
        outlines[key] = g
    # Prefer the actual building to an overlapping enclosing land parcel or node.
    def priority(k):
        t = osm[k]["tags"]
        return (outlines[k].geom_type == "Point", t.get("building") not in {"yes", "mosque"},
                t.get("amenity") != "place_of_worship", -outlines[k].area, k)
    keys = sorted(outlines, key=priority)
    tree = shapely.STRtree([outlines[k] for k in keys])
    for key in keys:
        g = outlines[key]
        hits = []
        for i in sorted(tree.query(g, predicate="intersects")):
            other = keys[i]
            if other not in sites:
                continue
            b = outlines[other]
            if g.geom_type == "Point" or g.intersection(b).area > .55 * min(g.area, b.area):
                hits.append(other)
        if hits:
            links[key] = hits[0] if len(hits) == 1 else "multiple_buildings"
            if len(hits) == 1:
                sites[hits[0]]["osm"].append(key)
            continue
        center = g.centroid if g.covers(g.centroid) else g.representative_point()
        sites[key] = {"osm": [key], "pins": [], "center": [center.x, center.y]}

    keys = sorted(sites)
    tree = shapely.STRtree([outlines[k] for k in keys])
    groups = defaultdict(list)
    for r in raw:
        pin = Point(r["lon"], r["lat"])
        if not country.covers(pin) or re.search(r"\b(?:Tunisia|Mali|Niger|Libya|Morocco)$", r["addr"] or ""):
            decisions[r["fid"]] = "foreign"
        elif screening(r["title"]) != "mosque_title":
            decisions[r["fid"]] = screening(r["title"])
        elif legacy := existing(pin):
            decisions[r["fid"]] = "existing:" + legacy
        else:
            groups[tuple(pin.coords[0])].append(r)

    unmatched = {}
    for xy, group in sorted(groups.items()):
        pin = Point(xy)
        near = sorted((metres(pin, tree.geometries[i]), keys[i])
                      for i in tree.query(pin, predicate="dwithin", distance=.0007))
        matches = [(d, k) for d, k in near if d <= 18]
        if len(matches) > 1 and matches[0][0] == 0 < matches[1][0]:
            matches = matches[:1]
        if len(matches) == 1:
            target = matches[0][1]
            for r in group:
                sites[target]["pins"].append(r["fid"])
                decisions[r["fid"]] = "on_map:" + target
        elif len(matches) > 1 or len({normalized(r["title"]) for r in group}) > 1:
            for r in group:
                decisions[r["fid"]] = "ambiguous_location"
        else:
            key = "pin/" + min(sha256(r["fid"].encode()).hexdigest()[:16] for r in group)
            unmatched[key] = {"osm": [], "pins": [r["fid"] for r in group], "center": xy}
            for r in group:
                decisions[r["fid"]] = "pin:" + key

    # An identical or generic title within one small building may be a repeated listing.
    # Retain original coordinates, including pins lying just outside a mapped building.
    raw_by_id = {r["fid"]: r for r in raw}
    point_keys = sorted(unmatched)
    points = shapely.STRtree([Point(unmatched[k]["center"]) for k in point_keys])
    for key in point_keys:
        row = unmatched[key]
        p = Point(row["center"])
        title = normalized(raw_by_id[row["pins"][0]]["title"])
        candidates = []
        for i in points.query(p, predicate="dwithin", distance=.0004):
            k = point_keys[i]
            if k not in sites:
                continue
            distance = metres(p, points.geometries[i])
            other = normalized(raw_by_id[sites[k]["pins"][0]]["title"])
            if distance < 6 or (distance < 22 and (title == other or title in GENERIC or other in GENERIC)):
                candidates.append((distance, k))
        if candidates:
            target = min(candidates)[1]
            sites[target]["pins"].extend(row["pins"])
            for fid in row["pins"]:
                decisions[fid] = "repeat:" + target
        else:
            sites[key] = row

    for key, row in sites.items():
        p = Point(row["center"])
        commune, wilaya = communes.at(p), wilayas.at(p)
        labels = list(dict.fromkeys([s for other in row["osm"] for s in names(osm[other]["tags"])] +
                                    [clean(raw_by_id[fid]["title"]) for fid in sorted(row["pins"])]))
        row["name"] = site_label(labels)
        row["aliases"] = [s for s in labels if s != row["name"]]
        row["place"] = list(dict.fromkeys(t["name:ar"].removeprefix("ولاية ")
                                          for t in (commune, wilaya) if t.get("name:ar")))
        row["latin"] = list(dict.fromkeys(t[k] for t in (commune, wilaya)
                                         for k in ("name:fr", "name:en") if t.get(k)))
        row["wilaya"] = wilaya.get("name:ar")
    if len(decisions) != len(raw):
        raise ValueError("Unaccounted source listing")
    write(directory / "sites.json", sites)
    write(directory / "decisions.json", decisions)
    write(directory / "osm-links.json", links)
    print("Source decisions", Counter(v.split(":")[0] for v in decisions.values()))
    print("Sites", len(sites), "by origin", Counter((bool(r["osm"]), bool(r["pins"])) for r in sites.values()))
    print("Missing locality", sum(not s["place"] for s in sites.values()))
    print("Source hashes", fingerprint(listings), fingerprint(TUNISIA))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("listings", type=Path)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--pbf", type=Path, help="Omit only when using cached OSM extractions")
    args = parser.parse_args()
    args.directory.mkdir(exist_ok=True, parents=True)
    if args.pbf:
        extract(args.pbf, args.directory)
    prepare(args.listings, args.directory)
