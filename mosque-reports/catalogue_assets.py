"""Read the mosque review record with the same ordered bytes as the Android build, and the catalogue of an APK."""
import hashlib
import json
from pathlib import Path

DIRECTORY = Path(__file__).resolve().parents[1] / "android-app/app/src/main/assets/mosques"
NAMES = ("tunisia-mosques.geojson",)
# An APK built while the Algerian catalogue was in the app holds both files.
APK_NAMES = NAMES + ("algeria-mosques.geojsonl",)
# The file that the app reads now. An older APK holds the review record itself.
APP_FILE = "assets/mosques/catalogue.bin"


def snapshot(parts):
    digest = hashlib.sha256()
    by_id = {}
    for name, raw in parts:
        digest.update(raw)
        if name.endswith(".geojsonl"):
            features = (json.loads(line) for line in raw.splitlines())
        else:
            features = json.loads(raw)["features"]
        for feature in features:
            key = feature["id"]
            if not key or key in by_id:
                raise ValueError(f"Missing or duplicate catalogue identifier {key}")
            by_id[key] = feature
    return digest.hexdigest()[:16], by_id


def local_catalogue(override=None):
    if override is not None:
        return snapshot([(override.name, override.read_bytes())])
    return snapshot((name, (DIRECTORY / name).read_bytes()) for name in NAMES)


def varint(raw, at):
    value = shift = 0
    while True:
        byte = raw[at]
        at += 1
        value |= (byte & 0x7F) << shift
        if byte < 0x80:
            return value, at
        shift += 7


def app_catalogue(raw):
    """The app's catalogue file; scripts/mosques/build_detection_index.py gives its layout."""
    if raw[:4] != b"TPT3":
        raise ValueError("Unknown mosque catalogue file")
    enabled, at = {}, 16
    for _ in range(int.from_bytes(raw[12:16], "big")):
        size, at = varint(raw, at)
        key = raw[at:at + size].decode()
        at += size
        for _ in ("names", "outline"):
            size, at = varint(raw, at)
            at += size
        enabled[key] = True
    if at != len(raw):
        raise ValueError("Damaged mosque catalogue file")
    return raw[4:12].hex(), enabled


def installed_catalogue(apk):
    """The catalogue version of an APK and, for each mosque in it, whether its outline is in use."""
    if APP_FILE in apk.namelist():
        return app_catalogue(apk.read(APP_FILE))
    legacy, algeria = ("assets/mosques/" + name for name in APK_NAMES)
    names = [legacy, algeria] if algeria in apk.namelist() else [legacy]
    version, sites = snapshot((name, apk.read(name)) for name in names)
    return version, {key: bool(feature.get("geometry")) and feature["properties"].get("automaticSilencingEligible") is True
                     for key, feature in sites.items()}
