"""Write the app's mosque catalogue: one small file with the names and the outline of every approved mosque.

The review record (GeoJSON) stays in the repository. The app reads only the file written here.

Layout: "TPT3", the first 8 bytes of the SHA-256 of the review record files, the count of mosques
(4 bytes, big-endian), then one record a mosque, sorted by identifier.
  A record: identifier, names, outline. Each has its length in bytes in front of it (a varint).
  Names: UTF-8 lines. Line 1 is the town (it can be empty). Line 2 is the Arabic name that the app shows.
      The other lines are spellings that the search also accepts.
  Outline: the count of parts; for each part the count of rings (the first is the exterior, the rest are
      holes); for each ring the count of corners, then each corner as its latitude step and its longitude
      step from the corner before it (the first corner of a mosque from 0, 0). A step is in units of
      1e-7 degree (about 1 cm) and is a zigzag varint.
"""
import hashlib
import json
from pathlib import Path
import re
import struct
import sys

ARABIC = re.compile("[؀-ۿ]")
# A word of Latin or Tifinagh letters, with the digits and signs written in it ("Jame3", "d'", "648F+CQ6"),
# and the numbers that follow it ("Habib 2").
OTHER_SCRIPT = re.compile("[0-9+]*[A-Za-zÀ-ɏⴰ-⵿][A-Za-zÀ-ɏⴰ-⵿0-9+'’]*(?:\\s+[0-9]+\\b)*")
UNIT = 10_000_000  # steps in one degree


def varint(value):
    out = bytearray()
    while value > 0x7F:
        out.append(value & 0x7F | 0x80)
        value >>= 7
    out.append(value)
    return bytes(out)


def step(value):
    return varint(value << 1 if value >= 0 else (-value << 1) - 1)


def sized(payload):
    return varint(len(payload)) + payload


def clean(text):
    return " ".join(text.split()) if isinstance(text, str) else ""


def outline(feature):
    geometry = feature["geometry"]
    assert geometry["type"] in ("Polygon", "MultiPolygon")
    polygons = geometry["coordinates"]
    if geometry["type"] == "Polygon":
        polygons = [polygons]
    payload = bytearray(varint(len(polygons)))
    last = (0, 0)
    for polygon in polygons:
        payload += varint(len(polygon))
        for ring in polygon:
            assert ring[0] == ring[-1]
            corners = []
            for lon, lat in ring[:-1]:
                corner = (round(lat * UNIT), round(lon * UNIT))
                if not corners or corner != corners[-1]:
                    corners.append(corner)
            if corners[-1] == corners[0]:
                corners.pop()
            # The app refuses a ring that has the same corner twice.
            if not 3 <= len(corners) <= 256 or len(set(corners)) != len(corners):
                raise ValueError(f"Unusable ring after rounding: {feature['id']}")
            payload += varint(len(corners))
            for corner in corners:
                payload += step(corner[0] - last[0]) + step(corner[1] - last[1])
                last = corner
    return bytes(payload)


def read_arabic_names(path):
    """Catalogue name -> Arabic name, for the mosques whose record has no Arabic spelling."""
    names = {}
    for line in path.read_text(encoding="utf8").splitlines():
        if line and not line.startswith("#"):
            shown, arabic = line.split("\t")[:2]
            names[clean(shown)] = clean(arabic)
    return names


def arabic_part(name):
    """The Arabic words of a name that has two scripts: "Mosquée Al Quds جامع القدس" gives «جامع القدس»."""
    edges = " -–—|/_.,:;،"
    text = re.sub(r"\(\s*\)", " ", OTHER_SCRIPT.sub(" ", name).replace('"', " "))
    text = clean(text).strip(edges)
    bracketed = re.fullmatch(r"\(([^()]*)\)", text)
    if bracketed:
        text = bracketed.group(1)
    elif text.count("(") != text.count(")"):
        # A bracket whose other half was with the Latin words.
        text = text.replace("(", " ").replace(")", " ")
    return clean(text).strip(edges)


def names(key, props, arabic_names):
    listed = []
    for name in (props.get("nameAr"), props.get("name"), props.get("nameFr"), *(props.get("searchAliases") or ())):
        # A mosque with no name has its identifier in brackets after the word for "mosque".
        name = clean(clean(name).removesuffix(f"({key})"))
        if name and name not in listed:
            listed.append(name)
    shown = next((arabic_part(name) for name in listed if ARABIC.search(name)), None)
    if shown is None and listed and arabic_names is not None:
        shown = arabic_names.get(listed[0])
        if not shown:
            raise ValueError(f"No Arabic name for {listed[0]!r}: add a line to the names file")
    lines = [clean(props.get("locality"))] + ([shown] if shown else []) + [name for name in listed if name != shown]
    return "\n".join(lines).encode()


def build(sources, destination, names_file=None):
    arabic_names = read_arabic_names(names_file) if names_file else None
    digest = hashlib.sha256()
    ids, rows = set(), []
    for source in sources:
        raw = source.read_bytes()
        digest.update(raw)
        if source.suffix == ".geojsonl":
            features = (json.loads(line) for line in raw.splitlines())
        else:
            features = json.loads(raw)["features"]
        for feature in features:
            key = feature["id"]
            if not key or key in ids:
                raise ValueError(f"Missing or duplicate mosque ID: {key}")
            ids.add(key)
            props = feature["properties"]
            if props.get("automaticSilencingEligible") is True:
                if props.get("polygonEligible") is not True:
                    raise ValueError(f"Unusable automatic outline: {key}")
                rows.append((key, names(key, props, arabic_names), outline(feature)))
    if not rows:
        raise ValueError("Empty mosque catalogue")
    rows.sort()
    destination.parent.mkdir(exist_ok=True, parents=True)
    with destination.open("wb") as stream:
        stream.write(b"TPT3" + digest.digest()[:8])
        stream.write(struct.pack(">I", len(rows)))
        for key, text, shape in rows:
            stream.write(sized(key.encode()) + sized(text) + sized(shape))


if __name__ == "__main__":
    arguments = sys.argv[1:]
    names_file = None
    if arguments[0] == "--names":
        names_file, arguments = Path(arguments[1]), arguments[2:]
    build([Path(name) for name in arguments[:-1]], Path(arguments[-1]), names_file)
