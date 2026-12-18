"""Prepare a local reviewer shortlist from independent mosque listing points."""

import argparse
from collections import Counter, defaultdict
from dataclasses import dataclass
import hashlib
import json
import math
from pathlib import Path
import sqlite3
import unicodedata


ROOT = Path(__file__).resolve().parents[1]
CATALOGUE = ROOT / "android-app/app/src/main/assets/mosques/tunisia-mosques.geojson"
STATUSES = ("candidate", "uncertain", "likely_covered", "duplicate", "unlocated")
RADIUS_M = 250
CELL_DEGREES = 0.02
EARTH_RADIUS_M = 6_371_008.8


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def point(value):
    if not isinstance(value, (tuple, list)) or len(value) < 2:
        return None
    lon, lat = value[:2]
    if not all(type(v) in (float, int) and math.isfinite(v) for v in (lon, lat)):
        return None
    return (lon, lat) if -180 <= lon <= 180 and -90 <= lat <= 90 else None


def normalized_name(value):
    chars = unicodedata.normalize("NFKD", value.casefold())
    return " ".join("".join(
        char if char.isalnum() else " " for char in chars
        if not unicodedata.combining(char) and char != "ـ"
    ).split())


def feature_collection(path):
    with path.open(encoding="utf-8-sig") as stream:
        data = json.load(stream)
    if not isinstance(data, dict) or data.get("type") != "FeatureCollection" or not isinstance(data.get("features"), list):
        raise ValueError(f"{path.name} must be a GeoJSON FeatureCollection")
    return data["features"]


def inventory_points(path, source):
    if path.suffix.casefold() in (".db", ".sqlite", ".sqlite3"):
        label = source or "Mosque-provided timetable inventory, Tunisia"
        db = sqlite3.connect(path.resolve().as_uri() + "?mode=ro", uri=True)
        try:
            rows = db.execute(
                "SELECT id, name, longitude, latitude FROM mosques "
                "WHERE countryCode='TN' ORDER BY id"
            ).fetchall()
        finally:
            db.close()
        return label, [(str(key), name or "", point((lon, lat))) for key, name, lon, lat in rows]

    if not source or not source.strip():
        raise ValueError("Supply --source with the independent GeoJSON inventory's provenance")
    records = []
    for i, feature in enumerate(feature_collection(path), 1):
        key = feature.get("id")
        if type(key) not in (str, int) or not str(key).strip():
            raise ValueError(f"Inventory feature {i} needs a stable source id")
        geometry = feature.get("geometry")
        if geometry is not None and geometry.get("type") != "Point":
            raise ValueError(f"Inventory feature {i} must be a Point or have no location")
        name = (feature.get("properties") or {}).get("name") or ""
        if not isinstance(name, str):
            raise ValueError(f"Inventory feature {i} has an invalid name")
        records.append((str(key), name, point((geometry or {}).get("coordinates"))))
    return source.strip(), records


def grid_cells(bounds):
    left, bottom, right, top = (math.floor(v / CELL_DEGREES) for v in bounds)
    for x in range(left, right + 1):
        for y in range(bottom, top + 1):
            yield x, y


def offsets(origin, position):
    lon, lat = origin
    dx = math.radians(position[0] - lon) * EARTH_RADIUS_M * math.cos(math.radians(lat))
    dy = math.radians(position[1] - lat) * EARTH_RADIUS_M
    return dx, dy


def ring_distance(origin, ring):
    previous = offsets(origin, ring[-1])
    inside = False
    nearest = math.inf
    for vertex in ring:
        a, b = previous
        c, d = previous = offsets(origin, vertex)
        dx, dy = c - a, d - b
        length_sq = dx * dx + dy * dy
        fraction = min(1., max(0., -(a * dx + b * dy) / length_sq)) if length_sq else 0.
        nearest = min(nearest, math.hypot(a + fraction * dx, b + fraction * dy))
        if (b > 0) != (d > 0) and a - b * dx / dy > 0:
            inside = not inside
    return inside, nearest


@dataclass
class Venue:
    key: str
    name: str
    aliases: set
    pin: tuple | None
    polygons: list
    usage_unverified: bool

    def evidence(self, origin, query_name):
        pin_distance = math.hypot(*offsets(origin, self.pin)) if self.pin else math.inf
        distance = pin_distance
        inside = False
        for rings in self.polygons:
            membership = [ring_distance(origin, ring) for ring in rings]
            contains = membership[0][0] and not any(hole[0] for hole in membership[1:])
            inside |= contains
            distance = min(distance, 0. if contains else min(gap for _, gap in membership))
        return distance, {
            "catalogue_id": self.key, "name": self.name, "distance_m": round(distance, 1),
            "pin_distance_m": round(pin_distance, 1) if self.pin else None,
            "inside_outline": inside, "name_matches": bool(query_name and query_name in self.aliases),
            "usage_unverified": self.usage_unverified,
        }


class Catalogue:
    def __init__(self, path):
        self.venues = {}
        self.cells = defaultdict(set)
        for feature in feature_collection(path):
            key = str(feature.get("id") or "")
            if not key or key in self.venues:
                raise ValueError(f"Missing or repeated catalogue id: {key!r}")
            properties = feature.get("properties") or {}
            name = properties.get("name") or key
            aliases = {normalized_name(properties[k]) for k in ("name", "nameAr", "nameFr") if properties.get(k)}
            aliases.update(normalized_name(name) for name in properties.get("searchAliases", []) if name)
            geometry = feature.get("geometry") or {}
            kind = geometry.get("type")
            coords = geometry.get("coordinates")
            pin = point(properties.get("coordinate"))
            polygons = []
            if kind == "Point":
                pin = pin or point(coords)
            elif kind in ("Polygon", "MultiPolygon"):
                polygons = [coords] if kind == "Polygon" else coords
                if not polygons or any(not rings or any(
                        len(ring) < 3 or any(point(v) is None for v in ring) for ring in rings
                ) for rings in polygons):
                    raise ValueError(f"Invalid catalogue outline for {key}")
            elif kind:
                raise ValueError(f"Unsupported catalogue geometry for {key}")
            usage_unverified = (
                properties.get("status") == "needs_review"
                or properties.get("useEvidence") == "review_required"
                or properties.get("classification") in {
                    "unconfirmed_use", "name_only_candidate", "inactive_or_construction",
                    "shrine_or_mausoleum_review", "conflicting_use",
                }
            )
            self.venues[key] = Venue(key, name, aliases, pin, polygons, usage_unverified)
            # A verified building can lie well away from its original listing pin.
            if pin:
                for cell in grid_cells((*pin, *pin)):
                    self.cells[cell].add(key)
            for rings in polygons:
                lons, lats = zip(*(v[:2] for v in rings[0]))
                for cell in grid_cells((min(lons), min(lats), max(lons), max(lats))):
                    self.cells[cell].add(key)

    def neighbors(self, position, name):
        lon, lat = position
        dy = math.degrees(RADIUS_M / EARTH_RADIUS_M)
        dx = dy / math.cos(math.radians(lat))
        keys = set()
        for cell in grid_cells((lon - dx, lat - dy, lon + dx, lat + dy)):
            keys.update(self.cells.get(cell, ()))
        query_name = normalized_name(name)
        matches = [self.venues[key].evidence(position, query_name) for key in keys]
        return [row for distance, row in sorted(matches, key=lambda x: (x[0], x[1]["catalogue_id"]))
                if distance <= RADIUS_M]


def compare(catalogue_path, inventory_path, source=None):
    catalogue_digest, inventory_digest = digest(catalogue_path), digest(inventory_path)
    if catalogue_digest == inventory_digest:
        raise ValueError("The inventory is the catalogue itself; supply an independent source")
    catalogue = Catalogue(catalogue_path)
    source, records = inventory_points(inventory_path, source)
    signatures = defaultdict(set)
    pin_identities = defaultdict(set)
    for key, name, coordinate in records:
        signatures[key].add((name, coordinate))
        if coordinate is not None:
            pin_identities[coordinate].add(normalized_name(name) or key)
    seen = set()
    first_listing = {}
    totals = Counter(dict.fromkeys(STATUSES, 0))
    rows = []
    for key, name, coordinate in records:
        nearby = []
        duplicate_of = None
        signature = (coordinate, normalized_name(name))
        if len(signatures[key]) > 1:
            status, reason = "uncertain", "Conflicting records share this source ID"
        elif key in seen:
            status, reason = "duplicate", "Repeated identical inventory record"
            duplicate_of = key
        elif coordinate is None or not (7 <= coordinate[0] <= 12 and 30 <= coordinate[1] <= 38):
            status, reason = "unlocated", "Missing coordinates or outside Tunisia's broad coordinate bounds"
        else:
            nearby = catalogue.neighbors(coordinate, name)
            strong = [n for n in nearby if n["inside_outline"] or n["distance_m"] <= 15
                      or (n["name_matches"] and n["distance_m"] <= 120)]
            if signature[1] and signature in first_listing:
                status, reason = "duplicate", "Repeated source name and coordinates under another ID"
                duplicate_of = first_listing[signature]
            elif len(pin_identities[coordinate]) > 1:
                status, reason = "uncertain", "Several inventory names share this exact pin; verify their locations"
            elif key in catalogue.venues:
                status, reason = "uncertain", "Shared catalogue/source ID; verify independence and identity"
            elif not nearby:
                status, reason = "candidate", "No catalogue pin or outline within 250 m"
            elif len(strong) == 1 and strong[0]["usage_unverified"]:
                status, reason = "uncertain", "The matching catalogue feature has unverified mosque use"
            elif len(strong) == 1:
                status, reason = "likely_covered", "One strong spatial or name match; confirm the building"
            else:
                status, reason = "uncertain", "Nearby candidates need building-level review"
            first_listing.setdefault(signature, key)
        seen.add(key)
        totals[status] += 1
        rows.append({
            "source_id": key, "name": name, "longitude": coordinate[0] if coordinate else None,
            "latitude": coordinate[1] if coordinate else None, "status": status, "reason": reason,
            "nearby": nearby[:5], "duplicate_of": duplicate_of,
        })
    return {
        "format": "mosque-inventory-review-v1", "catalogue_digest": catalogue_digest[:16],
        "inventory": {"source": source, "sha256": inventory_digest},
        "radius_m": RADIUS_M, "totals": dict(totals), "rows": rows,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--catalogue", type=Path, default=CATALOGUE)
    parser.add_argument("--inventory", type=Path, required=True, help="Local mosque timetable SQLite or independent point GeoJSON")
    parser.add_argument("--source", help="Provenance label for the inventory (required for GeoJSON)")
    parser.add_argument("--output", type=Path, required=True, help="New local reviewer JSON file")
    args = parser.parse_args()
    try:
        report = compare(args.catalogue, args.inventory, args.source)
        with args.output.open("x", encoding="utf-8") as output:
            json.dump(report, output, ensure_ascii=False, allow_nan=False, separators=(",", ":"))
            output.write("\n")
    except (OSError, sqlite3.Error, ValueError) as error:
        parser.exit(1, f"Inventory comparison failed: {error}\n")
    print(json.dumps(report["totals"], sort_keys=True))


if __name__ == "__main__":
    main()
