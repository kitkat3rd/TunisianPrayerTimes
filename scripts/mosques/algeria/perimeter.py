"""Carry the observed extremities of a mosque across revisions and duplicate merges."""
import hashlib
import json
import re

from shapely.geometry import LineString, Point, Polygon, shape


def street_edge(observation):
    """Preserve distinct road ends if an obsolete mapped way connects them."""
    if isinstance(observation, dict):
        line = shape(observation)
        if line.geom_type != "MultiLineString" or len(line.geoms) < 2:
            raise ValueError("Expected distinct observed street segments")
    else:
        line = LineString(observation)
    if line.is_empty or not line.is_valid or not line.is_simple or line.is_closed:
        raise ValueError("Invalid street edge")
    return line


def geometry_digest(geometry):
    encoded = json.dumps(geometry, sort_keys=True, separators=(",", ":"))
    return hashlib.sha256(encoded.encode()).hexdigest()


def removed_areas(geometry, prior):
    """Identify every previous boundary losing ground, including merged sites."""
    if not prior:
        return {}
    current = shape(geometry)
    return {key: geometry_digest(old) for key, old in prior.items()
            if old != geometry and not current.covers(shape(old))}


def check_change(key, review, prior, comparison):
    """An earlier approved area can be excluded only after a visible comparison.

    An old outline can contain a neighbouring building or have an imagery
    offset. Never union it blindly with its replacement. The evidence binds
    the old and new outlines to the exact comparison the reviewer saw.
    """
    removed = removed_areas(review["geometry"], prior)
    if not removed:
        return
    if (not comparison or comparison.get("id") != key
            or comparison.get("after") != geometry_digest(review["geometry"])
            or comparison.get("removedFrom") != removed):
        raise ValueError(f"Unreviewed loss of mosque area at {key}")


def displaced_label_evidence(directory, review, old_key, old, decision):
    """Bind a misplaced address to the reviewed mosque without joining unrelated roofs."""
    key = review["key"]
    tag = decision.get("map", "")
    if (not re.fullmatch(r"places-[a-zA-Z0-9_-]+", tag)
            or not old_key.startswith("pin/") or old.get("links") or old.get("requiredPoints")
            or not old["inventory"]["pins"] or old_key not in review["links"]
            or not review.get("requiredPoints") or not review.get("note")
            or decision.get("from") != old_key or decision.get("to") != key
            or decision.get("sheet") != review["sheet"]
            or decision.get("before") != geometry_digest(old["geometry"])
            or decision.get("after") != geometry_digest(review["geometry"])
            or not decision.get("reason", "").strip()):
        raise ValueError(f"Unverified change of address for {old_key}")
    folder = directory / "review" / "sheets"
    registration = folder / (tag + ".json")
    image = folder / (tag + ".png")
    view = json.loads(registration.read_bytes())
    if (view.get("provider") != "Google street map" or not view.get("tiles")
            or decision.get("mapSha256") != hashlib.sha256(image.read_bytes()).hexdigest()
            or decision.get("registrationSha256") != hashlib.sha256(registration.read_bytes()).hexdigest()):
        raise ValueError(f"Missing or changed address comparison for {old_key}")
    return registration, image


def check_shoreline(review, site, administrative, generalized):
    """Resolve a signed, site-specific discrepancy with the generalized coast."""
    record = review["shorelineReview"]
    key = review["key"]
    area = administrative[record["commune"]]
    detailed = shape(area["geometry"])
    polygon = shape(review["geometry"])
    marker = Point(site["center"])
    national = next(shape(a["geometry"]) for a in administrative.values()
                    if a["tags"].get("admin_level") == "2")
    if (record["key"] != key or record["sheet"] != review["sheet"]
            or record["geometry"] != geometry_digest(review["geometry"])
            or area["tags"].get("admin_level") != "8"
            or area["tags"].get("name:ar") not in site["place"]
            or not review.get("note") or not record.get("finding")
            or not polygon.covers(marker) or not national.covers(polygon)
            or not detailed.covers(polygon) or generalized.covers(polygon)
            or record["sourceInGisco"] != generalized.covers(marker)):
        raise ValueError(f"Unresolved shoreline discrepancy for {key}")


class PerimeterHistory:
    def __init__(self):
        self._points = {}

    def record(self, key, review):
        # A later survey may reuse labels, for example "tower" on another side
        # of the mosque. Retain each distinct observation by coordinates.
        marks = dict(self._points.get(key, {}))
        for owner in review.get("mergedOwners", {}):
            marks.update(self._points.get(owner, {}))
        if "requiredPoints" in review:
            current = {tuple(xy): label for label, xy in review["requiredPoints"].items()}
            if len(current) < 2:
                raise ValueError(f"Incomplete perimeter observations for {key}")
            marks.update(current)
        if marks:
            self._points[key] = marks
            self.require_coverage(key, shape(review["geometry"]))
        for owner in review.get("mergedOwners", {}):
            self._points.pop(owner, None)

    def require_coverage(self, key, polygon):
        for location, label in self._points.get(key, {}).items():
            if not polygon.covers(Point(location)):
                raise ValueError(f"Missing observed {label} at {key} {location}")


def check_exterior(key, g):
    if g.is_empty or not g.is_valid or g.geom_type != "Polygon" or g.interiors:
        raise ValueError(f"Expected a single valid exterior for {key}")


def app_exterior(key, polygon):
    """Check the exact corners Android reads after TPT3 coordinate rounding.

    Close, parallel sides of a narrow notch can cross after encoding even
    when the full-precision polygon is valid. Send that trace for redrawing.
    """
    unit = 10_000_000  # build_detection_index.py and MosqueCoverage.kt
    ring = []
    for x, y in list(polygon.exterior.coords)[:-1]:
        corner = round(x * unit) / unit, round(y * unit) / unit
        if not ring or corner != ring[-1]:
            ring.append(corner)
    if ring and ring[0] == ring[-1]:
        ring.pop()
    if not 3 <= len(ring) <= 256 or len(set(ring)) != len(ring):
        raise ValueError(f"Unusable corners after Android rounding at {key}")
    encoded = Polygon(ring)
    check_exterior(f"{key} after Android rounding", encoded)
    return encoded
