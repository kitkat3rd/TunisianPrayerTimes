"""Refresh the bundled active-mosque index from the public OpenStreetMap inventory."""

import json
from pathlib import Path


ROOT = Path(__file__).resolve().parent
source = ROOT.parent / "data/mosques/all-sources.geojson"
target = ROOT / "app/src/main/assets/nearby-mosques.json"

with source.open(encoding="utf-8") as file:
    features = json.load(file)["features"]

mosques = []
for feature in features:
    properties = feature["properties"]
    if properties.get("sourceDataset") != "osm" or properties.get("classification") != "active_mosque":
        continue
    coordinate = properties.get("coordinate")
    if not isinstance(coordinate, list) or len(coordinate) != 2:
        continue
    name = next(
        (value.strip() for key in ("nameAr", "name", "nameFr")
         if isinstance(value := properties.get(key), str) and value.strip()),
        "",
    )
    mosques.append([name, *coordinate, feature["id"]])

if not mosques:
    raise SystemExit("The inventory contains no active OpenStreetMap mosques.")

rows = ",\n".join(json.dumps(mosque, ensure_ascii=False, separators=(",", ":")) for mosque in mosques)
target.write_text(f"[\n{rows}\n]\n", encoding="utf-8", newline="\n")
