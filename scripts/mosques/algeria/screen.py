"""Site identity decisions that also apply to earlier snapshots of the review."""

import json


def unsubstantiated_import(directory, sites):
    # In one small settlement the same worship tags were assigned to virtually
    # the whole building inventory, including dwellings, sheds and farm structures.
    # Preserve the independently located named mosque in the same import.
    sources = json.loads((directory / "osm-sites.json").read_bytes())
    bulk = {"amenity": "place_of_worship", "building": "yes", "religion": "muslim",
            "source": "microsoft/BuildingFootprints"}
    return {
        key for key, site in sites.items()
        if site["place"] == ["طفراوي", "وهران"] and site["name"] == "مسجد"
        and not site["pins"] and not site["aliases"]
        and -0.502 < site["center"][0] < -0.481 and 35.500 < site["center"][1] < 35.512
        and sources.get(key, {}).get("tags") == bulk
    }


def withheld(directory, sites):
    excluded = unsubstantiated_import(directory, sites)
    path = directory / "review" / "withheld.json"
    if path.exists():
        for key, row in json.loads(path.read_bytes()).items():
            if not row.get("reason", "").strip() or sites[key]["center"] != row["center"]:
                raise ValueError(f"Missing explanation or changed address for {key}")
            excluded.add(key)
    return excluded
