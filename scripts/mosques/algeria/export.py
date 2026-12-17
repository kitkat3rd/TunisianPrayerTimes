"""Build the Algerian source catalogue from the inventory and frozen review decisions.

Location pins provide search results. A pin, its nearest building and an OSM tag
cannot on their own grant approval. This survey is for local review only.
"""
from argparse import ArgumentParser
from collections import Counter
from functools import cache, lru_cache
from hashlib import sha256
import json
from pathlib import Path
import re
import time

import shapely
from shapely.geometry import Point, shape

from inventory import TUNISIA, fingerprint, site_label, write
from perimeter import (PerimeterHistory, app_exterior, check_change, check_exterior, check_shoreline,
                       displaced_label_evidence, geometry_digest, street_edge)
from screen import withheld


DISPLAY_NAMES = json.loads(Path(__file__).with_name("display-names.json").read_bytes())
REQUIRED_AREAS = json.loads(Path(__file__).with_name("required-areas.json").read_bytes())
BUILDING_WORK = json.loads(Path(__file__).with_name("construction-visible.json").read_bytes())


def checked_comparison(directory, files, key, review, evidence_hash, evidence_json):
    """Match the second view and any area removed to the same inspected outline."""
    proofs = [review[field] for field in ("secondView", "removalReview") if field in review]
    if not proofs:
        return None
    sheet = review["sheet"]
    if not re.fullmatch(r"[a-zA-Z0-9_-]+", sheet):
        raise ValueError(f"Unknown comparison sheet for {key}")
    for extension, field in ((".jpg", "overlay"), (".changes.json", "comparison")):
        relative = "review/sheets/" + sheet + extension
        path = directory / relative
        expected = files.get(relative) or files.get(path.resolve().as_posix())
        if any(proof[field] != expected for proof in proofs) or evidence_hash(path) != expected:
            raise ValueError(f"Changed comparison evidence for {key}")
    item = evidence_json(path)[review["code"]]
    if item["id"] != key or item["after"] != geometry_digest(review["geometry"]):
        raise ValueError(f"Comparison is for another outline at {key}")
    if "secondView" in review:
        first = review["registration"]
        other = item["otherRegistration"]
        if (other["provider"] == first["provider"] or other["provider"] != review["secondView"]["provider"]
                or other["id"] not in (key, first.get("windowFor")) or not other["tiles"]):
            raise ValueError(f"Second imagery registration does not match {key}")
    return item


def checked_address_match(directory, files, review, prior, comparison, evidence_hash, evidence_json):
    """Keep the original address, street photographs and rejected roof tied to a later match."""
    old = prior["key"]
    documents = review["reassignedPins"][old]
    original = comparison["formerAddresses"][old]
    before = geometry_digest(prior["geometry"])
    if (original["before"] != before or original["sheet"] != prior["sheet"] or not original["crop"]
            or comparison["removedFrom"].get(old) != before or not review.get("secondView")
            or not review.get("removalReview") or not review.get("requiredPoints")):
        raise ValueError(f"Incomplete original location review for {old}")
    folder = directory / "review"
    for relative, expected in documents.items():
        path = folder / relative
        if not path.resolve().is_relative_to(folder.resolve()):
            raise ValueError(f"Unknown address evidence path for {old}")
        signed = files.get("review/" + relative) or files.get(path.resolve().as_posix())
        if expected != signed or expected != evidence_hash(path):
            raise ValueError(f"Changed address evidence for {old}")
    receipt = f"reinstatements/{prior['code']}-{review['sheet']}.json"
    if receipt not in documents:
        raise ValueError(f"Missing address decision for {old}")
    decision = evidence_json(folder / receipt)
    if (decision["id"] != old or decision["target"] != review["key"]
            or decision["priorGeometry"] != before or decision["outline"] != comparison["after"]
            or not decision["priorReview"].get("keepPin") or not decision["reason"].strip()
            or not decision["evidence"].items() <= documents.items()):
        raise ValueError(f"Unmatched earlier decision for {old}")
    for name in decision["evidence"]:
        if name.startswith("place-ids/") and name.endswith("-evidence.json"):
            gallery = evidence_json(folder / name)
            if (gallery["key"] == old and gallery["fid"] in prior["inventory"]["pins"]
                    and any(documents.get("place-ids/" + item["file"]) == item["sha256"]
                            for item in gallery["gallery"])):
                return
    raise ValueError(f"No matched photograph for {old}")


def reviewed(directory):
    # Each immutable sheet can cover many mosques. Read its digest once during
    # this export and compare it with every individual packet and receipt.
    # A subsequent export always starts with an empty cache.
    evidence_hash = cache(fingerprint)

    @lru_cache(maxsize=48)
    def evidence_json(path):
        return json.loads(path.read_bytes())

    accepted, redirects = {}, {}
    observations = PerimeterHistory()
    comparisons_required = False
    pairs_required = False
    packets = [(json.loads(path.read_bytes()), path)
               for path in (directory / "review/packets").glob("*/handoff.json")]
    for packet, receipt in sorted(packets, key=lambda row: row[0]["frozen"]):
        # Older frozen packets predate the side-by-side change overlay.
        # Once the survey adopts it, don't allow a revision to opt out.
        comparisons_required |= packet.get("revisionReview") == 1
        pairs_required |= packet.get("pairedReview") == 1
        manifest = directory / packet["manifest"]
        if fingerprint(manifest) != packet["manifestSha256"]:
            raise ValueError(f"Changed evidence manifest {receipt}")
        files = json.loads(manifest.read_bytes())
        supplements = [name for name in files if re.fullmatch(r"extras-\d+\.json", name)]
        for name in [packet["results"], packet["validation"], "sites.json", *supplements]:
            if evidence_hash(directory / name) != files[name]:
                raise ValueError(f"Changed review input {name}")
        results = json.loads((directory / packet["results"]).read_bytes())
        checks = json.loads((directory / packet["validation"]).read_bytes())["checks"]
        if sorted(results) != sorted(packet["ids"]) or set(results) != set(checks):
            raise ValueError(f"Incomplete review roster {receipt}")
        for key, r in results.items():
            c = checks[key]
            if "requiredPoints" in r:
                relative = "review/" + r["requiredPointsFile"]
                path = directory / relative
                digest = files.get(relative) or files.get(path.resolve().as_posix())
                if (digest != evidence_hash(path) or not r["requiredPoints"]
                        or evidence_json(path)[r["code"]] != r["requiredPoints"]):
                    raise ValueError(f"Unmatched perimeter observations for {key}")
            if "streetEdgeReview" in c or "curbReview" in r:
                # Keep the original displaced street records. Accept only the
                # reviewed overlay with a measured, separate road edge for
                # every disputed way and the exact same mosque geometry.
                evidence = r["curbReview"]
                survey = c["streetEdgeReview"]
                name = evidence["tag"]
                if (survey["comparison"] != name or not re.fullmatch(r"street-[a-zA-Z0-9-]+", name)
                        or {i for i, _ in survey["originalWayConflicts"]} != set(survey["observedStreetEdge"])
                        or not survey["observedStreetEdge"] or survey["clearances"] != evidence["measured"]):
                    raise ValueError(f"Incomplete street comparison {key}")
                for suffix in (".jpg", ".json", "-measured.jpg", "-measured.json"):
                    image = name + suffix
                    relative = "review/sheets/" + image
                    digest = files.get(relative) or files.get((directory / relative).resolve().as_posix())
                    if digest != evidence["hashes"][image] or evidence_hash(directory / relative) != digest:
                        raise ValueError(f"Changed street evidence {key}")
                data = directory / "review/sheets" / (name + "-measured.json")
                item = evidence_json(data)["entries"][r["code"]]
                if (item["footprint"] != r["geometry"] or item["decision"]["id"] != key
                        or item["primary"]["provider"] == item["context"]["provider"]
                        or item["curbs"] != survey["observedStreetEdge"]):
                    raise ValueError(f"Unmatched street comparison {key}")
                for way, edge in item["curbs"].items():
                    if (survey["clearances"][way]["clearance"] <= 0
                            or shape(r["geometry"]).intersects(street_edge(edge))):
                        raise ValueError(f"Unresolved street at {key}")
            previous = accepted.get(key)
            changed = previous is None or previous["geometry"] != r["geometry"]
            if pairs_required and changed and not (r.get("secondView") and r.get("requiredPoints")):
                raise ValueError(f"Missing second view or perimeter observations for {key}")
            comparison = checked_comparison(directory, files, key, r, evidence_hash, evidence_json)
            if c.get("gisco") is False or "shorelineReview" in r:
                # The country overview can cut through a built headland. Retain
                # that disagreement and require the complete detailed survey.
                if (not comparison or "secondView" not in r or c["gisco"]
                        or c["detailedCommune"] != r["shorelineReview"]["commune"]):
                    raise ValueError(f"Missing coastal survey for {key}")
                address = f"review/coast/{r['code']}.json"
                for relative in (address, "osm-admin.json", "gisco-dz.geojson"):
                    path = directory / relative
                    expected = files.get(relative) or files.get(path.resolve().as_posix())
                    if evidence_hash(path) != expected:
                        raise ValueError(f"Changed coastal survey for {key}")
                if evidence_json(directory / address) != r["shorelineReview"]:
                    raise ValueError(f"Wrong coastal survey for {key}")
                check_shoreline(r, r["inventory"], evidence_json(directory / "osm-admin.json"),
                                shape(evidence_json(directory / "gisco-dz.geojson")["geometry"]))
            if comparisons_required and (previous or r.get("mergedOwners")):
                before = {k: accepted[k]["geometry"]
                          for k in (key, *r.get("mergedOwners", {})) if k in accepted}
                check_change(key, r, before, comparison if r.get("removalReview") else None)
            if previous or "previousGeometrySha256" in r:
                # Corrections replace only the exact reviewed outline they addressed.
                prior = json.dumps(previous["geometry"], separators=(",", ":"), sort_keys=True) if previous else None
                if prior is None or r.get("previousGeometrySha256") != sha256(prior.encode()).hexdigest():
                    raise ValueError(f"Stale or repeated outline for {key}")
            if (r["key"] != key or r["decision"] != "approved"
                    or r["finalOverlayAndDetailInspected"] is not True
                    or r["automaticSilencingEligible"] is not True
                    or c["valid"] is not True or c["inside_country"] is not True or c["tn_overlap"]
                    or c["roads"] or c["other_pins"] or not r["note"].strip()):
                raise ValueError(f"Unresolved or duplicate decision {key}")
            # A wider view can show that two previously separate roofs belong
            # to a single hall. Retire only the exact, explicitly linked owner.
            for duplicate, digest in r.get("mergedOwners", {}).items():
                prior = accepted.get(duplicate)
                if (not prior or duplicate == key or duplicate not in r.get("links", [])
                        or prior.get("links") or duplicate in results):
                    raise ValueError(f"Unresolved prior identity for {duplicate}")
                encoded = json.dumps(prior["geometry"], separators=(",", ":"), sort_keys=True)
                if sha256(encoded.encode()).hexdigest() != digest:
                    raise ValueError(f"Changed building for {duplicate}")
                if duplicate in r.get("reassignedPins", {}):
                    checked_address_match(directory, files, r, prior, comparison, evidence_hash, evidence_json)
                if not shape(prior["geometry"]).intersects(shape(r["geometry"])):
                    # A second pin may have selected a separate house. Never
                    # extend a mosque through the gap to absorb that mistake.
                    decision = r.get("displacedReferences", {}).get(duplicate)
                    if (not decision or not r.get("secondView") or not comparison
                            or comparison["removedFrom"].get(duplicate) != digest
                            or not r.get("removalReview") or duplicate in REQUIRED_AREAS):
                        raise ValueError(f"Separate building for {duplicate}")
                    record = directory / "review" / "address-corrections" / f"{r['code']}-{prior['code']}.json"
                    if evidence_json(record) != decision:
                        raise ValueError(f"Changed address decision for {duplicate}")
                    for evidence in (record, *displaced_label_evidence(directory, r, duplicate, prior, decision)):
                        relative = evidence.relative_to(directory).as_posix()
                        expected = files.get(relative) or files.get(evidence.resolve().as_posix())
                        if evidence_hash(evidence) != expected:
                            raise ValueError(f"Changed address evidence for {duplicate}")
                del accepted[duplicate]
            observations.record(key, r)
            accepted[key] = r
            for linked in r.get("links", []):
                if linked in redirects and redirects[linked] != key:
                    raise ValueError(f"Duplicate owner for {linked}")
                redirects[linked] = key
    if not accepted or redirects.keys() & accepted.keys():
        raise ValueError("Missing or conflicting reviews")
    return accepted, redirects, observations


def check_boundaries(tunisia, accepted, observations):
    missing = REQUIRED_AREAS.keys() - accepted.keys()
    if missing:
        raise ValueError(f"Missing corrected mosque sites {missing}")
    ids, polygons, encoded = [], [], []
    for key, review in accepted.items():
        g = shape(review["geometry"])
        check_exterior(key, g)
        app = app_exterior(key, g)
        observations.require_coverage(key, app)
        # A registered roof observation is an inclusion constraint. It does
        # not generate an outline or extend one through a neighbouring street.
        for label, place in REQUIRED_AREAS.get(key, {}).items():
            observed = shape(place) if isinstance(place, dict) else Point(place)
            if not g.covers(observed) or not app.covers(observed):
                raise ValueError(f"Missing {label} at {key}")
        if not 4 <= len(g.exterior.coords) <= 257:
            raise ValueError(f"Ring size outside editor limits for {key}")
        ids.append(key)
        polygons.append(g)
        encoded.append(app)
    check_overlaps(tunisia, ids, polygons)
    check_overlaps(tunisia, ids, encoded)


def check_overlaps(tunisia, ids, polygons):
    tree = shapely.STRtree(polygons)
    for i, g in enumerate(polygons):
        for j in tree.query(g, predicate="intersects"):
            if i < j and not g.touches(polygons[j]):
                raise ValueError(f"Overlapping Algerian owners {ids[i]}, {ids[j]}")
    for f in tunisia:
        if f["geometry"] and len(tree.query(shape(f["geometry"]), predicate="intersects")):
            raise ValueError(f"Existing site conflict at {f['id']}")


def feature(key, row, review, extra_names):
    lon, lat = row["center"]
    if not (-9 < lon < 12 and 18 < lat < 38) or not re.fullmatch(r"(?:node|way|relation)/\d+|pin/[0-9a-f]{16}", key):
        raise ValueError(f"Unexpected location or ID for {key}")
    location = "، ".join(row["place"])
    label = row["name"]
    if extra_names:
        label = site_label([label, *extra_names])
    # Preserve a real label on generic pins without inventing a mosque name.
    if label == "مسجد" and row.get("aliases"):
        if any(s in ("مصلى", "المصلى") for s in row["aliases"]):
            label = "مصلى"
    aliases = dict.fromkeys(row["aliases"] + extra_names + row["latin"])
    # These adjoining rooms share a single outline. Keep both room labels
    # searchable and name the shared building inclusively.
    for pair, combined in (
        ({"مصلى النساء", "مصلى الرجال"}, "مصلى الرجال والنساء"),
        ({"مصلى الطالبات", "مصلى الطلبة"}, "مصلى الطلاب والطالبات"),
    ):
        if label in pair and pair <= {row["name"], *extra_names}:
            aliases[row["name"]] = None
            label = combined
    # Correct a spelling, recover a name from a relocated address, or prefer
    # the original Arabic spelling to a transcription. Never change identity
    # or eligibility based on a name. Preserve earlier spellings in both scripts.
    if key in DISPLAY_NAMES:
        if label not in {"مسجد", "مصلى", "المسجد", "جامع", "مسجد."}:
            aliases[label] = None
        label = DISPLAY_NAMES[key]
    aliases.pop(label, None)
    mapped = review is not None
    coordinate = [round(lon, 7), round(lat, 7)]
    props = dict(name=label, locality=location, searchAliases=list(aliases),
                 coordinate=coordinate, polygonEligible=mapped, automaticSilencingEligible=False,
                 status="confirmed_mosque_portion" if mapped else "point_only",
                 boundaryCoverageStatus="reviewed_building" if mapped else "boundary_unavailable")
    if row["osm"]:
        props["sourceUrl"] = "https://www.openstreetmap.org/" + row["osm"][0]
    if mapped:
        props["boundarySource"] = review["source"]
        # A construction observation belongs to the reviewed images. A new
        # survey can show a completed building, so never infer today's status.
        if key in BUILDING_WORK and BUILDING_WORK[key] == review.get("sheet"):
            props["constructionVisibleInImagery"] = True
        geometry = review["geometry"]
        geom = shape(geometry)
        if not geom.covers(Point(coordinate)):
            # Use a point on the reviewed hall for the map. Retain the actual source
            # coordinates in the decision packet, even when the marker was misplaced.
            point = max(shapely.get_parts(geom), key=lambda p: p.area).representative_point()
            props["coordinate"] = [round(point.x, 8), round(point.y, 8)]
    else:
        geometry = dict(type="Point", coordinates=coordinate)
    return dict(type="Feature", id="DZ/" + key, properties=props, geometry=geometry)


def check_source(path, accepted):
    """Compare every saved outline to its frozen survey before replacing the source."""
    remaining = set(accepted)
    with path.open(encoding="utf-8") as stream:
        for line in stream:
            row = json.loads(line)
            key = row["id"].removeprefix("DZ/")
            props = row["properties"]
            if props["automaticSilencingEligible"] is not False:
                raise ValueError(f"Algeria is for review only at {key}")
            if props["polygonEligible"] is True:
                if key not in remaining or row["geometry"] != accepted[key]["geometry"]:
                    raise ValueError(f"Unexpected or changed mosque boundary at {key}")
                remaining.remove(key)
            elif row["geometry"]["type"] != "Point":
                raise ValueError(f"Unexpected search pin geometry at {key}")
    if remaining:
        raise ValueError(f"Missing reviewed mosque boundaries starting with {min(remaining)}")


def reviewed_pin_matches(directory, sites, accepted, links, excluded):
    """Keep distinct source references to one *unmapped* site searchable together."""
    path = directory / "review/pin-matches.json"
    if not path.exists():
        return {}
    matches = {}
    used = set()
    checked = cache(fingerprint)
    for group in json.loads(path.read_bytes()):
        owner = group["owner"]
        refs = group["references"]
        if (owner not in refs or len(refs) < 2 or used.intersection(refs)
                or not group["reason"].strip() or not group["evidence"]):
            raise ValueError(f"Incomplete or conflicting pin review for {owner}")
        used.update(refs)
        for key, snapshot in refs.items():
            row = sites[key]
            if (row.get("reviewOnly") or row["name"] != snapshot["name"]
                    or row["center"] != snapshot["center"] or not (row["pins"] or row["osm"])):
                raise ValueError(f"Unmatched original listing for {key}")
        for name, digest in group["evidence"].items():
            if (not re.fullmatch(r"[a-zA-Z0-9_-]+\.(?:png|jpg)", name)
                    or checked(directory / "review/sheets" / name) != digest):
                raise ValueError(f"Changed pin comparison for {owner}")
        # A later polygon or exclusion has its own identity checks. Never
        # suppress a listing or transfer a match across that decision.
        if any(k in accepted or k in links or k in excluded for k in refs):
            continue
        matches.update({k: owner for k in refs if k != owner})
    return matches


def check_cleared_site(directory, key, decision, prior):
    """Keep the former building and its observations in the revision history.

    Withdrawing the complete footprint requires an explicit comparison of the
    standing building, the cleared parcel and a second provider at that site.
    """
    if (not prior or not decision.get("keepPin") or prior.get("links")
            or prior["sheet"] != decision["formerSheet"]
            or geometry_digest(prior["geometry"]) != decision["previousGeometrySha256"]
            or prior.get("requiredPoints", {}) != decision["formerMarks"]):
        raise ValueError(f"Stale building history at {key}")
    folder = directory / "review"
    files = decision["evidenceFiles"]
    for relative, expected in files.items():
        path = folder / relative
        if not path.resolve().is_relative_to(folder.resolve()) or fingerprint(path) != expected:
            raise ValueError(f"Changed site comparison for {key}")
    if decision["comparison"] not in files:
        raise ValueError(f"Missing site comparison at {key}")
    frames = []
    for role in ("standing", "cleared", "other"):
        relative = decision["siteViews"][role]
        if relative not in files:
            raise ValueError(f"Missing {role} view at {key}")
        frame = json.loads((folder / relative).read_bytes())
        tiles = "gtiles" if frame["provider"] == "Google satellite" else "tiles"
        if (frame["id"] != key or not frame["tiles"]
                or any(files.get(tiles + "/" + name) != checksum
                       for name, checksum in frame["tiles"].items())):
            raise ValueError(f"Unmatched {role} view at {key}")
        frames.append(frame)
    before, after, other = frames
    if (not before.get("wayback") or not after.get("wayback")
            or before["release"] >= after["release"]
            or set(before["tiles"].values()) == set(after["tiles"].values())
            or before["provider"] != after["provider"] or other["provider"] == after["provider"]):
        raise ValueError(f"Missing distinct imagery of the site change at {key}")


def export(directory, output):
    sites = json.loads((directory / "sites.json").read_bytes())
    for path in sorted(directory.glob("extras-*.json")):
        additions = json.loads(path.read_bytes())
        if additions.keys() & sites.keys() or any(not v.get("reviewOnly") for v in additions.values()):
            raise ValueError(f"Unscreened additional sites or repeated identity in {path.name}")
        sites.update(additions)
    tunisia = json.loads(TUNISIA.read_bytes())["features"]
    accepted, links, observations = reviewed(directory)
    if not (accepted.keys() | links.keys()) <= sites.keys():
        raise ValueError("Unrecognized site in the review")
    # A subsequent identity correction takes precedence over a previously
    # accepted outline. Keep the original signed-off files intact for review.
    excluded = withheld(directory, sites)
    held = {k: accepted[k] for k in excluded if k in accepted}
    accepted = {k: v for k, v in accepted.items() if k not in excluded}
    cleared = set()
    # A wider view can disprove a building match without calling the original
    # mosque listing into question. Such a site can still be found on the map.
    corrections = directory / "review/withheld.json"
    if corrections.exists():
        for key, decision in json.loads(corrections.read_bytes()).items():
            if decision.get("siteClearedInImagery"):
                check_cleared_site(directory, key, decision, held.get(key))
                cleared.add(key)
            if decision.get("keepPin") is True:
                site = sites[key]
                if key not in excluded or not (site["pins"] or site["osm"]) or site.get("reviewOnly"):
                    raise ValueError(f"No original listing for {key}")
                excluded.remove(key)
    links = {k: v for k, v in links.items() if k not in excluded and v not in excluded}
    check_boundaries(tunisia, accepted, observations)
    pin_matches = reviewed_pin_matches(directory, sites, accepted, links, excluded)
    links.update(pin_matches)
    aliases = {}
    for key, target in links.items():
        row = sites[key]
        aliases.setdefault(target, []).extend([row["name"], *row["aliases"]])
        if key in pin_matches:
            aliases[target].extend(row["latin"])
            if key in DISPLAY_NAMES:
                aliases[target].append(DISPLAY_NAMES[key])
    seen = {f["id"] for f in tunisia}
    stats = Counter()
    staged = output.with_suffix(output.suffix + ".tmp")
    with staged.open("w", encoding="utf-8", newline="\n") as f:
        for key, row in sorted(sites.items()):
            if key in excluded or key in links or (row.get("reviewOnly") and key not in accepted):
                continue
            if key in accepted and accepted[key]["inventory"] != row:
                raise ValueError(f"Site details changed after review of {key}")
            item = feature(key, row, accepted.get(key), aliases.get(key, []))
            if key in cleared:
                item["properties"]["siteClearedInImagery"] = True
            if item["id"] in seen or not item["properties"]["name"].strip():
                raise ValueError(f"Duplicate or unnamed result {key}")
            seen.add(item["id"])
            stats[item["properties"]["status"]] += 1
            f.write(json.dumps(item, ensure_ascii=False, separators=(",", ":"), allow_nan=False) + "\n")
    check_source(staged, accepted)
    # On Windows an indexer may still hold the freshly written file open.
    for attempt in range(7):
        try:
            staged.replace(output)
            break
        except PermissionError:
            if attempt == 6:
                raise
            time.sleep(0.1 * (2 ** attempt))
    result = dict(counts=dict(stats), linked=len(links), pinMatches=len(pin_matches),
                  withheld=len(excluded), sha256=fingerprint(output),
                  tunisiaSha256=fingerprint(TUNISIA), total=len(seen))
    write(directory / "export.json", result)
    print(result)


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    export(args.directory, args.output)
    if args.output.resolve() == TUNISIA.with_name("algeria-mosques.geojsonl"):
        from report.build import WORK, build
        if args.directory.resolve() == WORK.resolve():
            build()
