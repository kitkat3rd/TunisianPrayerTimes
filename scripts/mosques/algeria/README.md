# Algerian mosque catalogue

Algeria is for **source data and local review only**. All Android variants use the Tunisian catalogue alone. The Android build excludes both raw catalogues from packaged assets. The Algerian source stays at `android-app/app/src/main/assets/mosques/algeria-mosques.geojsonl` for the survey tools. Each line is a GeoJSON Feature.

- A reviewed mosque has one closed polygon with a single outer ring. The report uses `polygonEligible` to distinguish a mapped site from a search pin. The export sets `automaticSilencingEligible` to false for every Algerian record regardless of its survey status.
- A search-only entry appears as a pin in the local report. A misplaced source pin is preserved in the evidence. The exported map marker of a reviewed mosque is moved into the hall when necessary.
- New discoveries appear in the report once a reviewer identifies the mosque and verifies its boundary. Duplicate references can be attached to a single owner after review. Site-specific name corrections belong in `display-names.json`. The report retains the original name and alternative spellings for search.

## Inspect the current data

Open `mosque-dataset/review.html` in a browser. The report reads local files under `mosque-dataset/review-data` and imagery under `work/algeria-mosques-20261212/review`. Search by Arabic or Latin name, locality, coordinates or review code. Select the image provider when a second source is available. The map can display a different season or camera angle. The same exported polygon is drawn on both images.

The report counts published catalogue entries. A search-only pin, a candidate under investigation and a second label for a known mosque are different things. Coverage of the known inventory cannot establish the true number of mosques in Algeria. The current-work count concerns the active survey, which may include corrections to previously mapped sites.

Search for `construction`, `chantier` or `قيد البناء` to see sites where a reviewer recorded visible building work. This can include a new wing beside a finished hall. The observation describes the survey imagery. It gives no opening date. Entries in `construction-visible.json` pair the site with the specific review sheet. Reconsider the observation when replacing that sheet.

When cloud hides the building, a reviewer can select a clear Esri Wayback edition for comparison with Google. The local registration records the exact edition and its tiles. The edition date describes the archive release. The image capture date can still be unknown. Both Esri services count as the same provider.

If Google imagery is obscured, use a clear view from a separate capture. At [Aït Daoud](../../../mosque-dataset/review.html#id=DZ%2Fpin%2F622f6652e5102c6f), the review pairs Esri with Bing aerial. The report uses Bing only when the saved comparison specifies it. The original tile addresses, receipts, hashes and map coordinates are preserved. Compare the surroundings and camera angle before relying on the second image. Two services sometimes share a capture.

On some comparison views the source button also says **Image offset**. This means the same building and nearby fixed features appear in different positions across the two images. The survey uses matching image details to find cases to inspect. A reviewer checks the roofs, nearby streets and other fixed features before recording a difference in `review/image-offsets.json`. The report verifies the comparison image and both frame references. A change to the outline or either frame retires the note until the new pair is reviewed. Switching views keeps the coordinates fixed.

The survey also uses [Foursquare OS Places](https://opensource.foursquare.com/os-places/) from the [6 February 2025 archive](https://source.coop/fused/fsq-os-places) to look for missing locations. The local extract selects the relevant row groups, keeps Algerian candidates and matches names and locations to other evidence. The review discards duplicate markers and unrelated places. A directory entry cannot establish a boundary. See the [original Foursquare notice](fsq/NOTICE.txt) and [Apache License 2.0](fsq/LICENSE.txt).

## Review a boundary

Read the mosque investigation guide before starting. Keep the original survey and all earlier review packets intact.

1. Establish which building the worship site occupies. Use its surroundings and independent locations to resolve displaced labels. Check for schools, dwellings, construction, disused buildings, cemeteries and duplicate names.
2. Start wide enough to see the whole property and surrounding streets. Before drawing, mark the extremities of the actual roof, arcades, low side rooms, entrance wings, minaret bases and enclosed courts. Trees and courtyards inside the site stay inside the polygon. Distinguish the base of a leaning tower from the position of its cap in an oblique image.
3. Draw the exterior at full resolution. Inspect the final overlay on both registered views. Every new or changed outline now requires the two views with different providers, the exact reviewed geometry and a record of the marked components. Amber indicates a competing wall estimate extending past the new trace. Red identifies previously approved area being removed. Neither colour is permission to extend across a street or to remove a wing.
4. Redraw if anything is missing. Compare both images against any disputed lane. Where a road vector is displaced, keep the original way and the measured street evidence. If both approaches stop at the mosque, record their visible ends separately. The street evidence can contain several lines. Each mosque still has a single exterior. Leave uncertain locations or outer limits unresolved.
5. Freeze only the visually supported decisions. The local review workflow binds the imagery registration and marked components to the reviewed shapes. `perimeter.py` carries marked points through future revisions and merges. `required-areas.json` also protects specifically identified points, lines and footprints. A later change that excludes part of a prior outline needs comparison evidence tied to both geometries. An earlier marked feature still has to be covered. The export checks the original perimeter and the coordinates after Android rounds them to 0.0000001 degrees. A crossing or lost feature at either precision requires a correction.

These safeguards preserve observed features. They cannot detect every unrecorded room or resolve imagery offsets without inspection.

An outline can cover just one wing. The review shows large roof estimates from either image alongside the closest building matches. At Omar ibn al-Khattab in El Amria (B1733), the two building maps agreed on only about 5 m² beyond the old boundary. Looking out to the surrounding streets revealed a second range, a courtyard and both minaret bases. Inspect each possible extension and keep public space and neighboring property outside. See the [wide comparison](../../../work/algeria-mosques-20261212/review/sheets/rev-hand-wu4iaTall.jpg).

The local structural review compares OpenStreetMap building parts, domes, towers and roof sections to the current outlines. Review the uncovered area against both registered views. Examples include the tower at Si Ahmed in Béchar (way 433443211) and the separate high school across the street from Sidi Kettani in Constantine. Only manually matched components go into `required-areas.json`. All geometry in each protected component has to stay inside the single exterior.

Look beyond the roof even after every mapped component is covered. For [Zainab bint Muhammad in Ouled Moussa](../../../mosque-dataset/review.html#id=DZ%2Fpin%2F42285e0ed79e978b) the freestanding eastern minaret was missing from the building estimates. Its protected base was traced on the archive view. The different release dates help distinguish the tower from a rooftop and its shadow. The comparison still requires a second provider.

The aerial survey also looks for features resembling previously marked towers and domes on both images. It ranks locations for inspection only. In [the same group](../../../work/algeria-mosques-20261212/review/sheets/geo-wzoomcutTa1ie.jpg) the reviewer found a second prayer hall at A2480 and an unrelated water tower at C2559. Check each suggestion against the building, local labels and visible access.

If a duplicate pin was previously assigned to a separate building, keep the gap between the buildings clear. Retiring that mistaken outline requires an explicit address correction tied to both geometries, the registered street map, the comparison of the lost area and both satellite views. This procedure cannot retire a site with protected observations.

A rejected building can be outside the frame of the real mosque. At [El Magrane](../../../mosque-dataset/review.html#id=DZ%2Fway%2F1443015583), a separate image shows the original shop roof below the [two views of the mosque](../../../work/algeria-mosques-20261212/review/sheets/rev-hand-wfr4linkD.jpg). When reassigning such a pin, keep the previous decision, the photograph tied to its original place identifier and the reason for the match in `review/reinstatements`. The exporter checks those files against the frozen review, including the original and revised shapes. The report shows a single mosque under all matched names.

Two labels can identify the same prayer room while the limits of the room remain unknown. In that case `review/pin-matches.json` records the original names and positions, the reason for linking them and the comparison files. The report keeps one searchable pin with the alternate names. Any later boundary decision requires its own review.

When a former building has disappeared, keep the address searchable. For example, [Bouzegza mosque](../../../mosque-dataset/review.html#id=DZ%2Fway%2F324443223) has a [documented change from a domed building to rubble and open ground](../../../work/algeria-mosques-20261212/review/sheets/gp4cleared.jpg). A `siteClearedInImagery` decision in `review/withheld.json` preserves the old geometry digest, original observations, comparison, earlier and later archive editions and a separate provider. The exporter checks those files and their tiles before retaining a pin. Select the image credit to compare the cleared site with its former building. The old geometry remains in the review history.

On the Mediterranean coast a generalized shoreline may place a built headland offshore. Retain the GISCO result. A site-specific correction must identify the commune, record the discrepancy and show the whole polygon and source point within both the detailed commune and Algeria on the two registered views.

Before replacing the source, the exporter reads the staged file and compares every identifier and exact polygon against the frozen survey. A missing site, a changed outline or an enabled silencing flag stops the export. The report independently checks the source hash and the geometry it displays.

## Rebuild from local evidence

Use PowerShell at the repository root with Python 3.12 and Shapely 2.1. The existing survey includes its local packages under `vendor`. Regenerating the catalogue requires the separate survey files, including the unmodified inventory, supplementary locations, signed-off decisions, registrations, review packets and comparison images.

```powershell
$survey = 'work/algeria-mosques-20261212'
$asset = 'android-app/app/src/main/assets/mosques/algeria-mosques.geojsonl'
$env:PYTHONPATH = "$survey/vendor"
py -3.12 scripts/mosques/algeria/report/imagery.py --update
py -3.12 scripts/mosques/algeria/export.py $survey $asset
```

The standard export checks the review evidence, applies corrections and explicit duplicate links, checks the final boundaries and writes the local source data. It records counts and both source hashes in `export.json` in the survey directory and refreshes the local report. Run `report/build.py` alone for report changes. Run `report/imagery.py` without `--update` for a fresh scan after removing or replacing registered images.

`inventory.py` is for preparing a **new survey directory** from the original listings and an OpenStreetMap PBF, using pyosmium 4.3.1. It cannot recreate the visual decisions. The preliminary listings remain in `E:\algeria\algeria_mosques_final.json`. Source attributions are in the mosque assets' `LICENSE.txt`.

