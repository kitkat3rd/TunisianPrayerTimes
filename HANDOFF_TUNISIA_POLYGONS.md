# Handoff: Tunisia mosque validation and precise polygons

Updated **2026-10-29**. Filesystem/source/control snapshot checked at **09:57:52 UTC**.

**Start here:** the desktop-dataset experiment has **not activated**. It has processed **zero records and zero polygons**. A new helper passes 14 offline tests, but neither emulator has fresh readiness evidence and the capture/review workflow has not been tested end to end. Fix the preparation and helper gaps below before starting the ten-minute clock.

## 1. Goal and scope

The user's actual target is **`C:\Users\barou\Desktop\tunisia`**: visually validate mosque identity and draw precise, building/compound-following polygons. The dataset is unfinished but explicitly available for process testing and improvement. The user clarified that earlier work need not be respected; the old pipeline's restrictive machinery is not a requirement for this experiment.

- Use exactly **two `openai/gpt-6.1-sol-pro#max` processing subagents**, each exclusively owning one emulator.
- Run **600 seconds of new-case intake**, beginning only after both owners establish current readiness. Then drain admitted cases, stop both owners, and report. Preparation and drain time are not intake time.
- Keep source IDs, names, coordinates and metadata intact. Write experimental evidence and GeoJSON separately; do not update the desktop dataset or final catalog.
- Trace actual visible boundaries, not generous covering rectangles. Keep identity, compound scope and boundary uncertainty explicit. A precise-looking shape is not proof of identity, surveyed accuracy or legal property ownership.
- Preserve existing files and unrelated Android/Quran work. This handoff is not authorization to restart the live trial automatically.

Repository/command working directory:

```text
C:\Users\barou\Desktop\Workspace\TunisianPrayerTimes
```

## 2. Actual state and ownership

Experimental workspace: `work/mosques/tunisia-polygon-process-test-20261029/`.

It currently contains only `lane1/` preparation material. There is **no `manifest.json`, `window.json`, case directory or `closeout.json`**. The latest preparation tasks for both agents were cancelled; old session IDs are historical assignments, not evidence of a currently running owner.

| Lane | Exclusive device | Existing agent session | Reviewer label used by the helper |
| --- | --- | --- | --- |
| 1 | `emulator-5560` | `ses_e79102a9affeXZfXyKpUnMUisH` | `/root/v14_retry_reviewer_lane1` |
| 2 | `emulator-5554` | `ses_e79102a78ffeM6OD6QrG5qYJ74` | `/root/v14_retry_reviewer_lane2` |

Resume those two sessions if usable; do not add extra processing owners. If replacement is necessary, retire the old ownership and update/retest the helper's hard-coded lane/session mapping before initialization. Reviewer labels are just matching strings here, not old V14 authority registrations.

### Device blockers

- **Lane 1:** at `2026-10-29T09:38:57Z`, the actual SDK command `adb.exe -s emulator-5560 get-state` exited **1**, with `error: device 'emulator-5560' not found`. The probe stopped without retry. Boot ID, boot completion, viewport, proxy and foreground remain unobserved.
  - Findings: `work/mosques/tunisia-polygon-process-test-20261029/lane1/PREPARATION_FINDINGS.md`.
  - Receipt directory: `work/mosques/tunisia-polygon-process-test-20261029/lane1/preparation/health-20261029T093857Z-32a72e96/` (`readiness.json` and `01-get-state.actual-exit.json`, with raw stdout/stderr).
- **Lane 2:** the prior emulator exited **1** at `2026-10-29T09:08:53.401513+00:00`. Historical subsequent checks found its holder/emulator/QEMU generations absent. There is no fresh lane2 startup or readiness artifact in the new experiment workspace.
  - Exit receipt: `work/mosques/elastic-two-reviewer-15m-setup-20261029-v14/hardware/lane2-start/emulator-actual-exit.json`.
  - Previously assigned AVD: `Mosque_SSD_Fresh_2`, port `5554`. This is not a successful current startup recipe. Recheck ownership, actual generations and port/AVD occupancy before any retained-data launch; do not blindly replay it.

These are historical observations, not present-day health checks. Do not kill unknown processes, wipe AVD data, restart the shared ADB server, or operate the other lane's device. Record actual launch arguments, exits and errors; do not silently retry an uncertain launch.

An old ownership guard could interpret serial literals embedded in an inline PowerShell parent command as another owner. The exact original offending process was not retained. Prefer ordinary file-based CLI invocations with `--lane 1` or `--lane 2`, rather than embedding serial-heavy programs in inline shell commands.

## 3. Dataset to use

Recommended experimental source:

```text
C:\Users\barou\Desktop\tunisia\tunisia_mosques_v2_clean.json
```

At the latest check it contained **5,101 records and 5,101 unique original IDs**, SHA256:

```text
d28589d73e0676ece4fcbf3bd7f490f1c5799aa7ac36d6560da7eb4b261269b0
```

Important findings:

- The desktop `DATASET_README.md` count of 4,743 is outdated.
- `tunisia_mosques_final_v2.json` has 4,768 records, including 19 `rejected_no_evidence` records. It is **not** a superset of clean: 4,749 identical common records, 352 clean-only IDs, 19 final-only IDs.
- Both inspected JSON files are arrays of records with `id`, `fid`, `name`, numeric `lat`/`lon`, and other metadata. Neither contains polygon/geometry/vertex fields. The JSON does not explicitly declare a CRS; the helper assumes geographic longitude/latitude and outputs GeoJSON in that order.
- Clean's verification statuses are 4,873 `unverified_index_only`, 164 `confirmed_imagery`, and 64 `not_imagery_visible`. These are prior metadata, **not fresh visual evidence**. Unique IDs do not establish unique physical mosques.
- Administrative ID types are mixed; do not silently normalize them or require optional fields such as `source`.

Detailed schema and hashes: `work/mosques/tunisia-polygon-process-test-20261029/lane1/preparation/dataset-20261029T093857Z-b5d47174/schema-report.json`.

`lane1/candidate-suggestions.json` contains unvisited suggestions, not validated records or lane assignments. The new helper instead partitions a frozen snapshot by alternating original array positions: lane1 gets indices `0,2,4,...`; lane2 gets `1,3,5,...`. Explicit `capture --id` must still respect that partition.

Because the desktop dataset is evolving, recheck its count/hash before initialization. If it has changed, document the new snapshot rather than assuming this historical hash still applies.

## 4. New helper: offline-tested draft

Files:

- `scripts/mosques/tunisia_desktop_validation/polygon_trial_v2.py`
- `scripts/mosques/tunisia_desktop_validation/test_polygon_trial_v2.py`

The helper is independent of the legacy V14 runtime. It provides source snapshot initialization, disjoint lane admission, a 600-second intake window, device capture with actual ADB receipts, reviewer-drawn polygons, separate FINAL acknowledgment, deferral, drain/stop and experimental exports. It imports **NumPy** and **Pillow**.

Intended capture/georeferencing approach:

1. Capture the source listing and four GPS-anchor screenshots in one fixed camera.
2. Fit a local affine transform using three non-collinear anchors in Web Mercator; require an independent fourth check within 3 pixels and stable photographic patches.
3. Review the actual images and an unscaled grid labeled in original screenshot pixels. Trace vertices directly; do not reuse a displayed-image scale factor.
4. Convert the vertices to geographic coordinates, render `FINAL.png` and `FINAL-detail.png`, and inspect both separately before final acceptance.

This establishes only local camera consistency if it works. It does **not** establish absolute imagery accuracy, a guaranteed metre-level error, cadastral boundaries, or identity automatically. Review flags in JSON cannot substitute for actual image inspection.

### Verification completed

Both new files compile. This command was rerun successfully: **14 tests passed**.

```powershell
python -B -X utf8 -m unittest discover -s scripts/mosques/tunisia_desktop_validation -p test_polygon_trial_v2.py -v
```

Coverage includes projection/scale, affine calibration and fourth-check rejection, concave polygons, invalid vertices, exact cutoff, source partitioning, duplicate IDs and snapshot tampering. It does **not** cover a live emulator, GPS-dot detection on actual screenshots, native failure/drain behavior, or the complete capture/draw/finalize/close workflow.

### Must review/fix before live use

1. **Readiness is only a file-existence check.** `activate()` accepts any existing `laneN/ready.json`; it does not validate its contents, freshness, process generation, boot ID, ownership or manifest binding. There is no readiness CLI action. Add and test meaningful readiness validation; never create placeholder ready files or copy the failed lane1 probe as success.
2. **Foreground/satellite detection is insufficient.** The capture checks a Maps activity substring anywhere in `dumpsys activity`, not the actually resumed activity. It also does not explicitly switch to satellite imagery. Verify the correct foreground, imagery mode, GPS-dot visibility, camera stability and unclipped map area with current device evidence. Exercise the location-output parser and anchor extraction on real frames.
3. **Drawing can overwrite evidence on replay.** `draw()` saves `FINAL.png` and `FINAL-detail.png` before exclusive-create JSON writes fail on an existing draft. Add guards before any writes and a deliberate versioned revision path. Preserve earlier images/decisions; do not rerun drawing over an existing case. Review operations also lack the capture's lane lock, and that lock is only per trial, not global device ownership enforcement.
4. **Failure/stop semantics need integration tests.** An ADB timeout marks the device outcome unknown even after killing the host ADB client. `stop()` currently checks only that exit-receipt files exist, and it cannot record an early safety stop before cutoff. A `failure.json` still needs an explicit technical deferral to clear `status()` pending work. Test launch failure, timeout, unknown native effect, deferral, cutoff, both-owner stop and close; never turn unresolved effects into a clean-pause claim.
5. **Recheck the evidence chain.** Some operations trust loaded capture/draft/review JSON without revalidating every upstream pin. Verify snapshot, admission, capture, decision, images, draft and polygon consistency before acceptance/export, and add replay/tamper tests for the full workflow. Model/effort and owner fields record intent; they do not enforce the actual subagent configuration.

Do not repair the whole old pipeline to address these issues. The intended path remains a small, independently tested desktop polygon experiment.

## 5. Continuation runbook

**Commands below are for a future continuation, not actions performed by this handoff.** Run from the repository directory in PowerShell. Each processing owner uses only its assigned lane; root coordinates activation/close and must not compete for either device.

### A. Prepare, review and freeze the source

1. Read the lane1 findings and inspect the new helper. Establish fresh exclusive ownership and recover/prepare both emulators within the existing hardware authorization. If ownership or startup scope is uncertain, ask rather than kill or wipe anything.
2. Address the helper gaps above, add offline/integration coverage, and rerun the tests. Keep technical readiness/preflight evidence separate from processing credit.
3. Confirm the current source and initialize once. This writes only to the experimental workspace; it does not start the clock.

```powershell
$helper = 'scripts/mosques/tunisia_desktop_validation/polygon_trial_v2.py'
$trial = 'work/mosques/tunisia-polygon-process-test-20261029'
python -B -X utf8 $helper --help
python -B -X utf8 $helper init --trial $trial --dataset 'C:\Users\barou\Desktop\tunisia\tunisia_mosques_v2_clean.json'
```

Never overwrite/replay a partial initialization. Preserve the artifacts, investigate the failure, and use an explicitly chosen new trial directory if necessary. Supply that same `--trial` to every command and owner.

4. Both owners record **fresh successful** readiness, with actual command receipts, exact process/AVD/serial ownership, boot completion and ID, viewport, proxy/network configuration and actual Maps/imagery foreground. Bind readiness to the chosen manifest after implementing the validator. Old preparation artifacts are not ready files.

### B. Activate exactly once

Only root, after both owners and the revised readiness checks are genuinely ready:

```powershell
python -B -X utf8 $helper activate --trial $trial
python -B -X utf8 $helper status --trial $trial
```

`window.json` records actual activation and cutoff 600 seconds later. Do not backdate it, substitute old 900-second windows, restart the clock, or regenerate it after failure. Current `status` requires both manifest and window, so it is not a pre-initialization health command.

### C. Process only each owner's disjoint lane

Lane1's owner starts a case with:

```powershell
python -B -X utf8 $helper capture-next --trial $trial --lane 1
```

Lane2's owner independently uses the same command with **`--lane 2`**. Do not run both lanes from one processing owner. Finish or explicitly defer the current case before requesting another. Inspect command receipts on failure; do not replay uncertain device effects.

Each successful case lives at `laneN/cases/<original-id>/`. Actually display/read `listing.png`, all four `anchor-*.png` frames and the review grid before writing a decision. Confirm the listing/point corresponds to the visible mosque, identify at least two specific visual anchors, and distinguish the mosque building from its supported compound extent and neighboring parcels.

The manually written decision JSON must contain:

- `id`, exact own `reviewer` label, and `analystActuallyViewedImages` acknowledging real inspection only.
- `viewedImages`: the exact pinned objects `[capture.listing, *capture.frames]`, in that order.
- `visualAnchors`: at least two meaningful descriptions; `identityFinding`, `compoundScopeFinding`, `boundaryFinding`, and `uncertainty`: explicit nonempty findings.
- `identityConfirmed`: boolean; `boundaryConfidence`: `high`, `medium` or `low`.
- `pixelPolygon`: 3–80 traced `[x,y]` vertices in **original screenshot pixels**, not display-scaled coordinates, metres or an automatic covering box. The draft currently supports one exterior ring; do not fake holes or disconnected compounds.

For a successful lane1 capture, substitute the actual admitted ID below; create the decision only after visual review:

```powershell
$caseId = 'ACTUAL_ADMITTED_ID'
$caseDir = Join-Path $trial "lane1/cases/$caseId"
python -B -X utf8 $helper draw --trial $trial --lane 1 --id $caseId --decision "$caseDir/decision.json"
```

Then display **FINAL full and detail separately from the source review**. Write a new acknowledgment containing `id`, own `reviewer`, exact `finalImage`/`finalDetail` pins from `draft.json`, `actuallyViewedFinalSeparately`, boolean `acceptPolygon`, and an honest nonempty `finding`. Never manufacture these acknowledgments from file existence or script success.

```powershell
python -B -X utf8 $helper finalize --trial $trial --lane 1 --id $caseId --ack "$caseDir/final-ack.json"
```

Acceptance requires actual FINAL acceptance, confirmed identity and high boundary confidence; otherwise the helper records `needs_review_polygon`. For uncertainty or failed capture, write a deferral decision with `id`, own `reviewer`, `reason` (`identity_uncertain`, `boundary_uncertain`, or `technical_failure`) and a substantive `finding`, then:

```powershell
python -B -X utf8 $helper defer --trial $trial --lane 1 --id $caseId --decision "$caseDir/deferral.json"
```

Technical deferral requires an actual `failure.json`; visual uncertainty requires an actual capture. Lane2 substitutes its own lane, case directory and reviewer label throughout. Do not force a polygon just to improve throughput.

### D. Cutoff, drain, stop and close

At cutoff, admit **no new cases**. Finish or explicitly defer already admitted cases; report drain time separately. Each owner checks its actual native outcomes and records its own stop after the cutoff:

```powershell
# Lane1 owner only
python -B -X utf8 $helper stop --trial $trial --lane 1
```

```powershell
# Lane2 owner only
python -B -X utf8 $helper stop --trial $trial --lane 2
```

Only after both owners have stopped, no pending cases remain, and no native effects are unresolved, root runs:

```powershell
python -B -X utf8 $helper close --trial $trial
python -B -X utf8 $helper status --trial $trial
```

Expected separate outputs: `all-test-polygons.geojson`, `visually-validated-polygons.geojson`, `closeout.json`, per-lane `stopped.json`, and all case evidence/receipts. `stop` records reviewer cessation; it does not shut down the emulator or resume production. Exported polygons remain experimental, not automatically promoted catalog entries.

Report actual activation/cutoff, admissions, accepted polygons, uncertain polygons, deferrals/failures, drain duration, unresolved effects, evidence paths, input hash/preservation and observed process improvements. Do not claim new physical mosques, surveyed precision, a completed window or a clean stop unless supported. If readiness fails, report **blocked before activation**, not a zero-throughput completed trial.

## 6. Legacy work and preservation notes

- `scripts/mosques/scalable_processing_20261028_v14/` contains the older runtime plus **unfinished, abandoned retry/startup integration**. Do not use those drafts as the recommended continuation path.
- A historical V14 audit passed **438 tests**, recorded in `work/mosques/scalable-processing-engineering-20261028-v14/verification-20261029T082816006287Z/result.json` (SHA256 `839c96b665a4adcee0cc13922d8c5b0093b4db289c469114dfdf3eae02346f33`). Subsequent legacy edits changed the source bytes and the preparer's phase SHA pin was not updated. **That audit does not validate the current legacy drafts or the new helper.** The prior audited source inventory is `work/mosques/scalable-processing-engineering-20261028-v14/retry10m-v1/source-archive.json`.
- The earlier trial also never activated. Its truthful historical closeout is `work/mosques/scalable-processing-engineering-20261028-v14/live-trial-blocked-before-activation-v14.json`; do not reinterpret its old preflight captures as desktop-trial processing.
- Older desktop helpers (`polygon_capture_v1.py`, `build_polygons_v1.py`) generate approximate rectangles. The former also mixes radians with metres-per-degree in a scale calculation. Do not reuse their geometry as precise validated boundaries.
- At the latest check, `data/mosques/active-collection.json` remained **`paused_fenced`**, `humanPause: true`, `autoResume: false`, with **zero live collection jobs**. The new helper does not manage those production controls; keep them untouched.
- No staging, commits or pushes were performed for this work. **`/scripts/`, `/work/` and new `/docs/` files are ignored by Git**, so the helper/tests and evidence are local artifacts; a repository clone alone will not carry them. Preserve/copy them explicitly during handoff without force-adding unrelated data. This root-level handoff is intentionally outside those ignored directories.

**Immediate next action:** review and fix the small helper's readiness/replay/native-outcome gaps, then establish fresh readiness for both exclusive emulator owners. Do not start the 600-second window merely to finish this handoff.
