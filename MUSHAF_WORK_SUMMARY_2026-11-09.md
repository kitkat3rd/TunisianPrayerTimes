# 2017 Mushaf reconstruction — standalone continuation handoff

Updated 2026-11-09. This document replaces the short summary with enough operational context for an agent that has not read the conversation. The checkpoint, file existence, hashes and saved verification reports were re-read while preparing this handoff. Reconstruction work was not resumed to write it.

**Status and actual objective**

The user paused the goal. **Do not resume reconstruction merely because you read this document.** Resume when the user asks to continue. The goal is not complete:

> Use page 104 to keep fixing and reviewing until the letter-font reconstruction beats the ink-based reconstruction and visually matches the original 2017 book.

The broader project is a faithful digital Mushaf based on the user's physical 2017 Qaloun edition. A 36-page acceptance trial was authorized earlier, but remains unfinished. The immediate task has narrowed to proving the method on page 104 before expansion. The latest user requests concerned retrieving better phone photos and documenting the paused work.

The current letter-font candidate contains **88 of 124 body words**, all body words on lines 1–11. Another **36 body words on lines 12–15 remain unfinished** and appear using earlier proof artwork. Verse ornaments are separate from body-word counts; semantic IDs have gaps and run beyond 124. A complete-page image is not a completed reconstruction.

Font 128 passed its full engineering suite, but **the letter approach has not demonstrated overall visual superiority**. On line 11, the unchanged ink reconstruction has lower contour error on 9/10 words; the font wins on one. Tests and visual acceptance are separate.

**Environment, permissions and non-negotiable working constraints**

- Repository/workspace: `C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes`.
- Tool sources: `C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/scripts/mushaf_2017`.
- All experiment outputs belong under `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe`. The examples below call this `TrialRoot`.
- Use fresh numbered output directories. Never overwrite original photos, earlier candidates, source annotations, failures, reports or proof snapshots. A failed directory is still evidence and must not be recycled.
- The original handoff required D:, but repeated disk errors led the user to explicitly authorize the E: folder. **No D: writes; no work-junction changes.** The older handoff's storage instruction is superseded.
- **Every defect must have a preserved failing regression before its correction.** The user explicitly required this after earlier colour-mixing errors. Verify the expected landmark against an original photo first; a test that merely repeats the implementation is insufficient.
- Original photographs are drawing authority. The ink reconstruction is an immutable comparator, never a source of glyph outlines. Earlier comparison panels had accidentally included candidate patches; that invalidated their independence. Do not repeat it.
- Preserve exact canonical Qaloun text, numbering, shaping records and character ownership. Do not normalize to generic Arabic or Hafs. Edition-specific printed differences need explicit presentation records with photographic evidence.
- Keep a finite palette and explicit ink ownership. Prevent coloured underprint beneath black glyphs and unintended seams at mixed-colour joins. The page frame must eventually be consistent throughout the book; it is not yet accepted.
- No Python. Use existing Rust tools for raster work and Node/PowerShell for orchestration. If Rust changes are needed, build offline with `-j 10` into a fresh E: target directory. Do not install dependencies or rewrite the working native binaries casually.
- No subagents, unrelated Android changes, APK installations, commits or external publication are part of the current authorized work.
- The user explicitly reported permission to use/adapt KFGQPC and authorized the POC. Do not ask again for that same permission. This does not establish broader redistribution rights beyond the recorded permission.
- A previous attempt to automate the local proof in a browser was refused. Do not work around that refusal through browser/CDP/server alternatives. Use native renders, `view_image`, static HTML/SVG checks and user review. This checkpoint has no new browser or device-render validation.
- For HTTP/HTTPS, never bypass `http://127.0.0.1:8888`; never use `web__run`. Keep TLS verification enabled. Use the exact User-Agent `Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/156.0.0.0 Safari/537.36`. WebSockets remain direct. The separate mosque-research exception for `arcgisonline.com` and its subdomains is irrelevant to this work. No network access is needed for the next steps.
- Keep the user informed during long work. Do not ask for confirmation for already authorized reversible work after the goal resumes. Do not claim success from assertion counts or silently relax acceptance criteria.

The shell is PowerShell. Node currently reports v24.21.0 and Cargo 1.81.0. Use single-quoted PowerShell here-strings for Node scripts; backslash-quote is not PowerShell escaping. Native command failures do not automatically stop a sequence: check `$LASTEXITCODE` or use Node `execFileSync`. Avoid long blocking waits, giant JSON dumps, and broad camera-file listings.

**Which checkpoint is authoritative**

All locations in the following table are absolute. The distinctions between built, verified and published are deliberate.

| Role | Location / current state |
|---|---|
| Best current font | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-font-128/edition.ttf` |
| Current design input | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-line11-design-013/design.json` |
| Compilation base for that design | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-font-120` — do not compile the same line-11 design on top of font 128 |
| Full verified bundle | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-verification-037/verification.json` — passed, 9,594 assertions, 184 reports, accepted=false |
| Current line-11 verification | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-verification-037/line11/verification.json` — 900 assertions, 32 reports |
| Built complete-page viewer | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-proof-026/index.html` — built, final package checks pending |
| Stable user-facing entry | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/kfg-font-003/viewer/index.html` — still redirects to proof 025 |
| Previous published proof | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-proof-025/index.html` — font 120, 78 rebuilt words, lines 1–10 |
| Current source inventory | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-page-references-021/inventory.json` |
| Independent working ink | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/p104-restored-170/compiled` |
| Current ink line images | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-ink-benchmark-008` — lines 1–11 and word36 |
| Fair isolated-word comparison | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-line11-comparison-002/comparison.json` — font 128 versus unchanged ink170 |
| Next-line starting evidence | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-line12-before-001` — eight provisional source words and old-font baseline, no new artwork |
| Handoff preservation bundle | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-handoff-20261109-001` |

Font 128 contains **401 masters, 897 drawing components, 686 canonical shaped slots and 3 additional printed annotations** for 88 body words. The latest extension adds 35 masters, 84 components, 66 canonical slots and one annotation to font 120. It preserves the earlier 78 words' canonical records, masters, placements, materials and native pixels exactly.

Important SHA-256 identities:

| Artifact | SHA-256 |
|---|---|
| font128 edition.ttf | `94e5d6e63b403c50ae86c91a82a22546462daeb4a84fe2371d3388a5f351107d` |
| current native renderer | `d83033864ce28aabeb587dfbce2645d5c14cf1e9b47f8f263404dc331f9b568d` |
| canonical-source-001/index.json | `53346593cb666fc3e5162284016a6499cc27dff1a3d65109e4f186038c3069e3` |
| fixed source-flat.png | `0ca0ed3858e4394d8e500d817cc57e8f86cb2727450bb6bcc66289fd399181c8` |
| ink170 master/master.json | `314bd8dd159177c9293ac10145d0606b2d44fbf725ca0456ca6b680ac3312d12` |
| final line11 design013 | `7f0869c47ab36f0c493981e3a84f55ae68e0270808c9a17b0590e7f598bfea2c` |
| verification037/verification.json | `dedf498e37affc0b1a70513ebc184ed1c74561d536be762733460c0757e70fe7` |

The handoff bundle's `checkpoint.json` records 17 current artifact paths and hashes. Its `tool-source/` freezes **520 tool source files**, with `tool-source-manifest.json`. This preservation was done as part of writing the handoff; it does not mean proof026's package checks or publication were completed. The previous short summary is saved there as `summary-before.md`.

The repository's existing ignore rules cover these script sources; much of the work is local rather than Git-tracked. Preserve the E: evidence and source snapshots. Do not infer that an empty Git diff means there is no implementation. Do not blindly restore the snapshot over newer work; compare it first. The two older documents `MUSHAF_TRIAL_PROGRESS.md` and `PLAN_MUSHAF_2017.md` have not yet been updated to this checkpoint. This handoff plus the actual verification files supersede their current-state paragraphs. `HANDOFF_MUSHAF_FONTS.md` is historical context, not an instruction to repeat the failed approach.

**Architecture: what “letter-font” means here**

The initial KFGQPC Qaloun V3 font is a different typeface from the user's 2017 edition. Small global edits and natural-width font fitting did not reproduce the book. The current approach retains canonical shaping/ownership but authors edition-specific contextual letter and mark outlines, with explicit fixed-page placements and ink assignments.

This is not yet a general-purpose Unicode font that reproduces the edition by simply typing a verse. It needs the **TTF plus its edition placement/material layer**. The fixed page uses the photograph's coordinates; font advances alone do not control the printed layout. Reflow and book-wide justification are not solved.

The main artifacts in each `edition-font-NNN` directory are:

- `data.json`: canonical words, named masters, semantic placements, canonical slots, annotation slots, palette, material fields and pinned renderer.
- `edition.ttf`: compiled appended glyphs, with existing shaping preserved. New glyph aliases are internal rendering details, not replacement Quran text.
- `scene.json`: actual compiled-font drawings and material fields for native rendering.
- `vectors.json`: corresponding vector drawings, used for native/font round-trip checks.
- `new-scene.json` / `new-vectors.json`: the newly extended line.
- `line5-scene.json` / `line5-vectors.json`: retained original difficult-line regression.

Master `ops` are semantic Bezier paths in local source-pixel units. Compilation multiplies x by 10 and y by -10 to produce font coordinates. A placement maps local coordinates back to the page using `x + local_x * ((font_scale ?? 0.1) / 0.1)` and the corresponding y expression. Changing placements, scale, master control points, source boxes and ownership are different operations; do not conflate them to make a comparison pass.

The fixed source page is 3580×5330. Canonical records come from `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/semantics-001/p104.json` and the pinned `canonical-source-001/index.json`. Use these records or `semantic-runs.json`; do not manually retype vowelled Arabic from screenshots. The underlying semantic font is `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/kfg-refine-font-007/qaloun-2017-refined.ttf`.

The active palette is black `#000000`, red `#F25448`, grey `#999999`, pale `#E6C0C8`, outline `#404040`, with white paper in the reconstruction. Pale forms may explicitly have a dark outline; that is intentional. Mixed-colour connected words use one overall coverage mask and reviewed paint regions. Do not independently overlap coloured glyph layers or introduce positive-area coloured ink beneath black.

Printed edition differences are separate from canonical text:

- Unprinted high stops: words25,40,56,70,82 keep their canonical slots with explicit unprinted presentation records.
- Word67 prints a jeem stop through an explicit edition-form replacement.
- Additional annotations: word65 printed stop; word73 shadda/fatha; word85 shadda/fatha. These are separate records, not fabricated canonical occurrences.
- Word85 annotation ID: `2017-p104-word85-printed-shadda-fatha`, after codepoint4, one complete two-contour black glyph. Evidence: `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-word85-print-before-001/display-review-v2.json`, SHA `90d692d9a1f304d87bb3c690425549dab10c00555f28eef10bdc17ebee1bc2bc`.

That word85 record pins two original photographs, the exact unchanged canonical word, source validation and a failing baseline. The latest OnePlus flash photograph supplies the second original. Word85 has the same canonical shaping as word73, but its printed placement and contextual forms still require source review.

**Code map and runtime dependencies**

All modules below live in `C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/scripts/mushaf_2017`.

| File/module | Purpose and caution |
|---|---|
| `letter-font-core.mjs` | E: root, canonical data, HarfBuzz shaping, fresh-directory guard. Uses the already vendored and integrity-checked HarfBuzz package under `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/letter-research-001`. No package install needed. |
| `edition-extend.mjs` | Compile a prior font plus a new design into a fresh font directory. Rejects accidental changes to reused masters and duplicate authored words. |
| `edition-fit.mjs`, `edition-fit-model.mjs` | Fit source-authored curves to original-photo masks. Optional explicit mask-config JSON; without it the fitter defaults to the old line5 source. Never omit the correct source input for a new line. |
| `edition-material-contract.mjs`, `edition-occurrence-routing.mjs` | Validate ink/style and canonical component ownership. |
| `edition-display-contract.mjs`, `edition-annotation-contract.mjs` | Explicit print differences and original-photo evidence. |
| `edition-revision-contract.mjs`, `edition-revision-history.mjs` | Deliberate source-backed revisions to earlier authored words. Do not mutate a shared master silently. |
| `edition-native.mjs` | `rendererFor(fontDir)` reads the candidate's pinned binary; do not assume all old candidates use the newest renderer. |
| `src/bin/edition-proof.rs` | Native TTF/vector render, crop/zoom, material masks, landmark probes, pixel difference and contour comparison. |
| `edition-extension-verify.mjs` | Full regression suite, now including complete line11. Existing reports contain exact child commands/report paths. |
| `edition-line11-verify.mjs` | Current 900-assertion line11 suite including the final fa/ra fixes. |
| `edition-line11-check.mjs` | Fast subset; explicitly pass smooth-reference005. Its default is an older design reference and is not the correct final comparison. |
| `edition-line11-local-test.mjs`, `edition-line11-union-test.mjs` | Local shape regions and connected-letter/counter checks. |
| `edition-line10-cap-test.mjs` | Reused generic cap-containment checker; pass `edition-line11-caps.json` explicitly for line11. |
| `edition-line11-ownership.mjs`, `edition-line11-source-owners.mjs` | Original-only neighbour exclusions for source comparison, not drawing input. |
| `edition-line11-contours.mjs` | Isolated canonical-word targets with appropriate source exclusions. |
| `edition-line11-ink-compare.mjs` | Same isolated-word comparison against unchanged ink170 compiled fonts. |
| `edition-working-ink.mjs`, `edition-working-ink-test.mjs` | Pins ink170 and benchmark008; checks all 11 lines, prior image bytes and word36. |
| `edition-full-viewer.mjs`, `edition-word-svg.mjs` | Assemble full page and line views. Current builder uses references021 and benchmark008. |
| `edition-artifacts.mjs` | Exact font/layout/renderer hashes bind verification to its tested bundle. Never copy a pass report onto a changed candidate. |
| `edition-publish-entry.mjs` | Requires passing proof reports, saves the old entry, tests the stale entry, then switches the local entry and verifies it. This is not external publication. |
| `freeze-run.mjs` | Freeze tool sources once in a given proof/run directory; refuses to replace a prior snapshot. |

Current native renderer:
`E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/cargo-edition-owned-source-target/release/edition-proof.exe`.

The prior renderer at `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/cargo-edition-plain-field-target/release/edition-proof.exe` and the older one at `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/cargo-edition-target/release/edition-proof.exe` remain untouched. Ink comparison uses its existing compositor at `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/cargo-benchmark-target/release/mushaf2017-trial.exe`, not candidate artwork.

**Original photos and geometry status**

| Reference | Location and status |
|---|---|
| Fixed source used for design/tests | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/poc2-master-004/master/source-flat.png`. Provisional existing flattening; not proof of final geometric accuracy. |
| Raw source for that reference | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/capture-20261108-160815/IMG20261108160815.jpg`, 2590×3946, SHA `11988e0201225d9c1e325c77af353174745e8f00ac6add5671c3579f84dc7a6a`. |
| Older independent raw photo | `C:/Users/barou/Downloads/quran-originals-2026-10-31b/IMG20261031090412.jpg`, SHA `fb3f2d185af205b74879e607e0576da09f1aee3ca133dc154463f5fab440d80f`. Its aligned review is `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-geometry-reference-primary-002/reference.png`. |
| New Pixel6 original | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/capture-pixel6-20261109-173312/PXL_20261109_173312648.jpg`, 2268×4032, 2,002,651 bytes, SHA `7523911cf7f94c09efde78afd801c69a8a26eaad35eab5df380465aa2a92f8a0`. |
| Latest OnePlus original | `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/capture-oneplus-20261109-184209/IMG20261109184209.jpg`, 3072×4096, 5,233,362 bytes, SHA `d7ffbec11572dac537cba60c8ea0ebe9e32d571bbf650e666b8e5529f82acaaf`. Dark room, flash on, as reported by the user. |

Both new captures have matching device/local hashes and accompanying `capture.json`, `review.json`, decoded-original PNG, source/orientation manifests and detail crops. No phone originals were modified or deleted. The OnePlus photo fills more of the image with the page than the Pixel shot; all 15 lines and the frame are visible, with no obvious glare obscuring reviewed text. Some perspective/curvature and show-through remain. No measured sharpness superiority, colour calibration, registration or flattening was accepted. Do not call these photos flat or silently replace the fixed source with them.

The latest OnePlus directory includes `line5-detail.png` for the reported yeh joints and `line11-right.png` for the printed word85 marks. Proof026 includes an unchanged full-resolution copy, `latest-oneplus-original.jpg`, linked from its navigation. The main side-by-side reference remains the older fixed source.

ADB: `C:/Users/barou/AppData/Local/Android/Sdk/platform-tools/adb.exe`. Pixel6 was USB serial `19031FDF6005C6`; OnePlus model CPH2747 used `adb-3B15BM001KQ00000-u8sABS._adb-tls-connect._tcp`. Verify current device identity before using a serial, particularly wireless ADB. No further phone action is required just to resume local proof checks.

The original-only geometry experiment `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-frame-metric-002` remains unadopted. Future flattening must be established independently from original page/frame geometry. Do not warp a photograph toward the candidate to reduce disagreement. Final frame regularity, page proportions, palette and repeatability across captures remain acceptance work.

**How comparison works, and what it cannot prove**

The native `compare` operation classifies source and candidate ink within fixed regions. For each source ink pixel, it counts a miss only if there is no candidate ink within a Euclidean radius of 3 source pixels; it similarly counts extra candidate ink more than 3 pixels from source ink. The reported value is:

`symmetric_difference = (missing_beyond_3px + extra_beyond_3px) / (source_ink_pixels + candidate_ink_pixels)`.

It is **not** a percentage of wrong letters, wrong page area or raw RGB disagreement. It does not optimize alignment. Source material regions account for intentional grey/pale/faded red ink; candidate unexpected pigment is still counted. The classifier removes connected components smaller than 10 pixels in this diagnostic, so it cannot certify tiny marks or specks. Local probes, exact semantics, colour guards and visual review are essential.

`edition-contour-test.mjs` uses the existing 3% limit with the 3-pixel tolerance. Do not widen either to get a pass. In particular, the fa–ra white notch passed broad contour checks because it was small; it needed its own original-validated pixel regression. Assertion totals include overlapping checks, not thousands of independent human visual approvals.

Words91/92/93 overlap in the photograph. A rectangular word box includes actual neighbouring ink. The current renderer optionally accepts `source_ownership_mask`, a full-source-size 0/255 exclusion mask, to remove only independently reviewed foreign source foreground. It never excludes extra candidate ink. Invalid/nonbinary/empty ownership is rejected.

**Critical invariant: use these masks only with a target containing one canonical word.** Applying them to a full-line/page target containing neighbours makes the comparison invalid. `edition-line11-contours.mjs` renders isolated targets. The full-page report deliberately has no such exclusions and is a separate contextual diagnostic. Do not merge these scores or compare differently scoped runs.

Line11 masks are at `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-line11-ownership-001`, with pinned source hashes and component ownership in `ownership.json`. They were derived from original black cores and original foreground connectivity; no candidate or ink-reconstruction raster supplies them. The native change affected comparison only: `edition-owned-renderer-verification-001` passed 64 guards, including exact previous renderings and 124 prior comparison measurements.

The latest fair comparison is `edition-line11-comparison-002/comparison.json`: the same region/material/ownership rules and isolated targets are used for both approaches. Approximate diagnostic percentages are:

| Word ID suffix | Letter font128 | Ink170 |
|---|---:|---:|
| 84 | 0.976% | 0.316% |
| 85 | 0.048% | 0.000% |
| 86 | 0.630% | 0.000% |
| 87 | 0.125% | 0.006% |
| 88 | 0.022% | 0.000% |
| 89 | 0.590% | 0.109% |
| 90 | 1.090% | 4.630% |
| 91 | 0.886% | 0.000% |
| 92 | 0.231% | 0.000% |
| 93 | 0.016% | 0.000% |

Zero here means no counted disagreement beyond the tolerance, not identical outlines. Both methods have been refined against this source, so this is not independent held-out validation. The ink method's closeness to that source is not evidence of clean semantic ownership or generalization. The font's smoothness and ownership advantages are likewise not proof of superior visual fidelity.

**Recent regressions, corrections and evidence**

All evidence directories below are under `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe`. Preserve failures, including failures in test/reference preparation; do not erase them after a corrected candidate passes.

| Defect / failure mechanism | Preserved evidence | Current result |
|---|---|---|
| Word84 crop stole85's alif/wasl; other line11 crop errors | `edition-line11-reference-before-001/checks.json`, 11/18 | References019 correct five boxes; 18/18. References020/021 change review metadata only. |
| Correct isolated word falsely penalized for neighbouring source ink | `edition-source-ownership-before-001`, 1/7 synthetic guards | New comparison backend passes7/7; earlier rendering/measurements preserved by64 guards. |
| Real words91/92/93 still include foreign source components | `edition-line11-ownership-before-001/checks.json`, 10/13 | Explicit original-only exclusions pass13/13. |
| Missing line11 ink/style ownership | `edition-line11-materials-before-001/checks.json`, 70/158 |158/158. Red nun84; pale kasra89 and shadda/fatha90; other canonical components black. |
| Printed shadda/fatha above85's lam absent from canonical rendering | `edition-word85-print-before-001`, source5/5, old target0/5 | Explicit annotation supported by two original photos; final5/5. |
| Wrong ha92 contextual form, missing counters, fa86/meem87/lam87 details | `edition-line11-check-001`, `edition-line11-details-before-001` | Correct two-counter ha and other forms; counter/enclosure and detail checks pass. |
| Exposed artificial glyph closing edges | `edition-line11-caps-before-001/checks.json`, 5/29 |29/29 current cap-containment checks. Containment alone does not prove a natural join. |
| Nun84 too thin; kaf89 bar/join geometry wrong | `edition-nun84-source-001`, `edition-kaf89-bars-before-001`, `edition-kaf89-join-before-001` | Source cores, true paper gap and local contours preserved in current candidate. |
| Fa86 right edge too thin; yeh91 raised shoulder missing despite whole-word pass | `edition-line11-local-before-001/checks.json`, font12522/24 | Source-based corrections; font12824/24 local regions. |
| Tiny white notch at fa–ra91 join missed by broad tests | `edition-fa91-notch-before-001`: source5/5, font1270/5 | Font1285/5; included in full verification037. |
| Incorrect ra91 throat/tail, extra black beside descending tail | `edition-ra91-shape-before-001`: source5/5, font1270/5 | Font1285/5; source-backed pen-curve correction, not copied ink paths. |
| Viewer/benchmark still lacked line11 | `edition-line11-proof-before-001/checks.json`, old proof0250/10; `ink-checks.json`, old benchmark12/13 | Builder and benchmark updated; **final proof026 checks still pending**. |

The final line11 subset passes geometry48/48, smooth170/170, counters14/14, materials158/158, ownership13/13, original landmarks140/140, hidden caps29/29, local contours24/24 and connectivity/counter unions16/16. Full line11 verification037 includes these plus source checks, annotation contracts, previous78 preservation, spacing and native font/vector round trips at1× and4×, for900 total assertions.

Landmark preparation also had errors. `edition-line11-landmarks-before-001` retains initial source seeds; `edition-line11-landmarks-before-002/source-review.json` records source-only corrections, including three manually reviewed anatomical corrections. The final source passes140/140; the initial target baseline28/140. Do not move expected points toward a candidate or use a neighbouring letter just because its pixel is darker.

**Line11 working files and version traps**

- Crop `[450,3515,3000,390]`, semantic word IDs84–93, line_hint10.
- Starting originals/old target: `edition-line11-before-001`; source crops/components: `edition-line11-source-review-001`.
- Current source boxes are in references021. The five changes made in019 were84 `[3272,3598,120,237]`,85 `[3011,3549,265,281]`,91 `[828,3580,361,230]`,92 `[653,3579,212,281]`,93 `[486,3572,175,221]`. All119 other boxes and all124 canonical/shaping records were preserved.
- Use `edition-line11-smooth-reference-005` for the final smoothness checks. The verifier already does so. Earlier references have superseded topology.
- `edition-line11-caps.json` currently has29 closing edges. For historical reruns, use the historical cap spec saved with its failure evidence; path-segment indices changed during repair.
- `edition-line11-design-006` contains only a failure record: the bounded cap helper could not hide a bad join. Do not treat it as a design or widen the bound; the source-backed join was reauthored.
- The helper `edition-line11-hide-caps.mjs` is specific to unpublished line11 masters, protects base120, and bounds moves to12 source pixels per endpoint per pass. Do not apply it indiscriminately to a new line. Final yeh85 closure also has a tested manual+0.5px correction; blindly rerunning the helper can undo it.
- Fonts121–127 are preserved intermediate candidates. Font127 passed the old suite but still had the final fa/ra91 problems. Font128/design013 is the current best candidate.
- `edition-line11-verification-001` is the older font127/880-assertion report. Use **verification037/line11** for font128/900 assertions.
- `edition-line11-check-008`, `edition-line11-local-004`, `edition-line11-union-008` correspond to font128. The current verifier repeats these guards in its own output tree.
- `edition-line11-review-001` depicts font123, and `edition-line11-final-review-001` depicts font127. Do not present those as final128. `edition-ra91-review-001/word91.png` is the corrected128 close-up; `edition-proof-026/font-11.png` is the current whole line.
- Word92 needs the two-counter medial ha; a solid descending-ha context is wrong. Word93 needs the crossed lam-alif form; do not substitute the detached form used elsewhere. Word86 needs its long initial kaf even though a prior word has the same text.

**First actions after the user resumes: finish the pending checkpoint**

1. Read `edition-handoff-20261109-001/checkpoint.json`, the actual font128/data.json, proof026/proof.json and verification037/verification.json. Confirm the state has not changed since this handoff. No reconstruction process was intentionally left running at pause; both full verifiers and the viewer build returned exit0. Do not kill unrelated Node processes.
2. Complete the pending proof026 checks below. They inspect/package the already verified candidate; there is no need to rerun the complete font suite without a new change or unresolved concern. Save reports only to absent paths.
3. Compare all first ten displayed font PNGs byte-for-byte with proof025, and the working ink images with benchmark008. The full verification already checks previous78 native text pixels; displayed-asset checks are a separate pending step.
4. Review the actual128 whole-line render and relevant close-ups against the original at reading size and enlargement. If a new defect appears, preserve a source-validated failing test before correcting it. Keep proof026 immutable and build a new numbered candidate/proof after a change.
5. Once package checks pass, freeze proof026 tool sources once and switch the stable entry with the existing publisher script. The planned next entry-update directory is017 if still absent. Do not set accepted=true. Update the old progress/plan documents to describe the actual final checkpoint.
6. Continue with line12 and remaining words, then address whole-page geometry/frame/palette and independent visual acceptance. Keep the scope honest: finishing11 lines is not completing the page or36-page trial.

The following commands are **instructions for resumed work, not claims that they already ran**. They use absolute paths and abort before overwriting a check report:

```powershell
Set-Location -LiteralPath 'C:\Users\barou\Desktop\Workspace\TunisianPrayerTimes'
$TrialRoot = 'E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe'
$ScriptRoot = 'C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/scripts/mushaf_2017'
$FontDir = "$TrialRoot/edition-font-128"
$ProofDir = "$TrialRoot/edition-proof-026"

function Invoke-FreshMushafCheck {
    param([string]$Script, [string]$Report, [string[]]$Inputs = @())
    if (Test-Path -LiteralPath $Report) { throw "Inspect existing report; do not overwrite: $Report" }
    & node "$ScriptRoot/$Script" @Inputs $Report
    if ($LASTEXITCODE -ne 0) { throw "Check failed: $Script" }
}

Invoke-FreshMushafCheck 'edition-svg-test.mjs' "$ProofDir/svg-checks.json" @($ProofDir, $FontDir)
Invoke-FreshMushafCheck 'edition-proof-assets-test.mjs' "$ProofDir/asset-checks.json" @($ProofDir)
Invoke-FreshMushafCheck 'edition-line6-proof-test.mjs' "$ProofDir/line6-proof-checks.json" @($ProofDir)
Invoke-FreshMushafCheck 'edition-line7-proof-test.mjs' "$ProofDir/line7-proof-checks.json" @($ProofDir)
Invoke-FreshMushafCheck 'edition-line8-proof-test.mjs' "$ProofDir/line8-proof-checks.json" @($ProofDir)
Invoke-FreshMushafCheck 'edition-line9-part-proof-test.mjs' "$ProofDir/line9-proof-checks.json" @($ProofDir)
Invoke-FreshMushafCheck 'edition-rest-line9-proof-test.mjs' "$ProofDir/rest-line9-proof-checks.json" @($ProofDir)
Invoke-FreshMushafCheck 'edition-line10-proof-test.mjs' "$ProofDir/line10-proof-checks.json" @($ProofDir)
Invoke-FreshMushafCheck 'edition-line11-proof-test.mjs' "$ProofDir/line11-proof-checks.json" @($ProofDir)
Invoke-FreshMushafCheck 'edition-working-ink-test.mjs' "$ProofDir/working-ink-checks.json"

for ($lineNumber = 1; $lineNumber -le 10; $lineNumber++) {
    $oldHash = (Get-FileHash -Algorithm SHA256 -LiteralPath "$TrialRoot/edition-proof-025/font-$lineNumber.png").Hash
    $newHash = (Get-FileHash -Algorithm SHA256 -LiteralPath "$ProofDir/font-$lineNumber.png").Hash
    if ($oldHash -ne $newHash) { throw "Previously displayed line changed: $lineNumber" }
}
for ($lineNumber = 1; $lineNumber -le 11; $lineNumber++) {
    $expectedHash = (Get-FileHash -Algorithm SHA256 -LiteralPath "$TrialRoot/edition-ink-benchmark-008/line-$lineNumber.png").Hash
    $shownHash = (Get-FileHash -Algorithm SHA256 -LiteralPath "$ProofDir/ink-$lineNumber.png").Hash
    if ($expectedHash -ne $shownHash) { throw "Working ink comparator changed: $lineNumber" }
}
```

Record these byte-comparison outcomes in a fresh report, together with the hashes, before completing the checkpoint. Check that proof026's `latest-oneplus-original.jpg` has the original SHA listed above. Static tests cover asset existence and JavaScript syntax, not actual browser interaction. Native and SVG representations have separate checks.

After those checks and visual review, freeze and update the local entry:

```powershell
& node "$ScriptRoot/freeze-run.mjs" $ProofDir
if ($LASTEXITCODE -ne 0) { throw 'Proof tool snapshot failed' }
& node "$ScriptRoot/edition-publish-entry.mjs" $FontDir $ProofDir "$TrialRoot/edition-entry-update-017"
if ($LASTEXITCODE -ne 0) { throw 'Stable entry update failed' }
```

The publisher requires all named proof reports. It saves the previous entry, records its failing identity check against the new font, switches the link, and tests the new entry. If017 already exists, inspect its result and choose a fresh next directory rather than overwriting it. Any actual publication failure is a new issue to reproduce and fix, not a reason to bypass the guard.

**Commands for subsequent font work**

Run these from the repository root. Replace `NEW_*` with fresh E: paths; these are templates, not existing directories to reuse. Existing scripts often resolve other paths relative to the repository and hardcode reviewed evidence locations.

To reproduce the current candidate from its actual inputs, without modifying it:

```powershell
& node "$ScriptRoot/edition-extend.mjs" "$TrialRoot/edition-font-120" "$TrialRoot/edition-line11-design-013/design.json" "$TrialRoot/NEW_REPRODUCTION_FONT"
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
```

To validate a changed line11 candidate, first use focused checks, then the full suite once necessary fixes are complete:

```powershell
& node "$ScriptRoot/edition-line11-verify.mjs" "$TrialRoot/NEW_FONT" "$TrialRoot/NEW_LINE11_VERIFICATION"
if ($LASTEXITCODE -ne 0) { throw 'Line11 verification failed' }
& node "$ScriptRoot/edition-extension-verify.mjs" "$TrialRoot/NEW_FONT" "$TrialRoot/NEW_FULL_VERIFICATION"
if ($LASTEXITCODE -ne 0) { throw 'Full verification failed' }
& node "$ScriptRoot/edition-full-viewer.mjs" "$TrialRoot/NEW_FONT" "$TrialRoot/NEW_FULL_VERIFICATION" "$TrialRoot/NEW_PROOF"
if ($LASTEXITCODE -ne 0) { throw 'Proof build failed' }
```

For isolated line11 diagnostics and a fair ink comparison:

```powershell
& node "$ScriptRoot/edition-line11-contours.mjs" "$TrialRoot/NEW_FONT" "$TrialRoot/NEW_CONTOURS"
if ($LASTEXITCODE -ne 0) { throw 'Contour checks failed' }
& node "$ScriptRoot/edition-line11-ink-compare.mjs" "$TrialRoot/NEW_FONT" "$TrialRoot/NEW_CONTOURS" "$TrialRoot/NEW_COMPARISON"
if ($LASTEXITCODE -ne 0) { throw 'Comparison failed' }
```

For source/target review crops of any authored words:

```powershell
& node "$ScriptRoot/edition-word-review-assets.mjs" $FontDir "$TrialRoot/edition-page-references-021/inventory.json" '84,85,86,87,88,89,90,91,92,93' "$TrialRoot/NEW_WORD_REVIEW"
if ($LASTEXITCODE -ne 0) { throw 'Review crop build failed' }
```

To change the native renderer, only if required by a demonstrated defect:

```powershell
& cargo build --manifest-path "$ScriptRoot/Cargo.toml" --bin edition-proof --release --offline -j 10 --target-dir "$TrialRoot/NEW_NATIVE_TARGET"
if ($LASTEXITCODE -ne 0) { throw 'Native build failed' }
```

Pin the new executable in a new candidate and preserve the old one. Re-run relevant analytic regressions and verify unchanged native pixels/measurements before using it as evidence. Never substitute the binary beneath an existing hash-pinned verification.

**How to extend to line12 without repeating the failures**

Prepared evidence: `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-line12-before-001` contains `source.png`, `before.png`, `before-scene.json`, black/red source masks, `inventory.json` and exact `semantic-runs.json`. Crop `[450,3840,3000,370]`, line_hint11, eight body-word IDs **94,95,97,98,99,100,101,102**. ID96 is the verse marker, not a missing body word. The old-font rendering is the preserved initial baseline, not newly authored work.

No new line12 forms, accepted source ownership, colour contract, landmarks or passing tests have been created. Its current boxes are provisional:

| Word | Provisional source rect |
|---|---|
|94|`[2880,3918,519,246]`|
|95|`[2638,3907,310,259]`|
|97|`[2225,3876,162,279]`|
|98|`[1906,3906,311,258]`|
|99|`[1458,3909,434,212]`|
|100|`[924,3905,560,236]`|
|101|`[721,3907,203,222]`|
|102|`[483,3866,230,244]`|

Continue in this order:

1. Review original source ownership before drawing. Boxes visibly overlap in places; determine which tails/marks belong to which word. Pin any corrected reference separately and preserve the failing box/ownership regression.
2. Review every printed mark and ink against original photos. The photographed line suggests pale ra forms, a red nun in99 and a printed stop near the final word; these are **observations to verify**, not already accepted rules. Do not infer an unprinted/replacement stop solely from canonical glyph IDs or an old reconstruction.
3. Create source-validated landmarks, local join/counter regions, semantic colour guards and print records as needed. Run the old target and save its failures before authoring.
4. Author contextual reusable masters. Extend **font128** with only the new line12 words. Do not append the existing line11 design again. Preserve all88 earlier words unless a separately documented source-backed revision is necessary.
5. Pass source inputs explicitly to fitting. Keep shared reviewed forms locked unless their reuse context is correct. Fitting can create self-intersections, reverse tangents or expose semantic closing caps; check the compiled result, not just the design SVG.
6. Inspect complete connected words at reading size and enlarged scale. Add local positive/negative tests for observed defects even when whole-word metrics pass. Check counters, gaps, glyph-union connectivity, joins, colours and all printed marks.
7. Add line12-specific tests to the full verifier; it currently knows through line11. Extend source inventory, untouched ink benchmark, viewer, proof checks and entry guards deliberately. A successful build alone does not add validation coverage.
8. Preserve failures and freeze the final checked source bundle. Then continue lines13–15 and final whole-page review.

A new printed annotation definition can affect expected annotations for later fonts; scope contracts to applicable canonical words and preserve old regression fixtures. Do not make old fonts unexpectedly require a new page-wide annotation without a matching presentation.

**What worked, what did not, and the remaining acceptance boundary**

What worked: the original-driven contextual atlas, explicit canonical ownership, fixed edition placements, finite ink roles, compiled-font/vector comparison, exact preservation of earlier words, immutable comparison fonts and source-validated local regressions. New phone photos provided useful corroboration. The final fa/ra91 correction demonstrates why enlarged review and new failing tests must continue after broad checks pass.

What did not work: treating a generic KFGQPC shape as a visual match; shrinking/re-spacing its natural widths to fit the page; assigning colour from noisy ink fragments without semantic ownership; borrowing comparison artwork from the candidate; treating rectangular crops as complete ownership; assuming smooth curves/counter counts/whole-word tolerances guarantee correct joins. The ink-piece method remains closer on many contours, while carrying its own historical noise, colour and semantic weaknesses.

The user reported specific errors during development: black letters over pink underprint, rough ink edges, thin kaf connection, wrong damma, diagonal strike-through instead of the small vertical alif, inferior sad shape, wrong dotted/lam-alif word rendering, and incorrect pale yeh joins. Do not assume an error is fixed because canonical text is unchanged or there are no missing glyphs. The full regression suite and older progress document retain those earlier investigations; new contexts still need visual review.

Final acceptance still requires all124 words and edition marks, source-faithful overall layout, independently defensible page geometry, a consistent frame/palette, explicit visual review of the exact delivered candidate, and appropriate real-device rendering checks after that scope is resumed. There is no current complete-page or book-wide acceptance. No new Android or browser verification was performed for this letter-font checkpoint.

The preserved36-page inventory is `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/recovered-d-evidence/trial-36-v1/sources.json`. It contains36 pages and81 source candidates. The earlier held-out pages28,65,120,168,233,278,319,381,409,487,535,595 have already informed development: retain them as regressions, select genuinely fresh held-out material before claiming independent acceptance. Do not expand or ship the book merely because page104 has passed engineering tests.

Completion means the user's visual goal is actually achieved and required work is finished. Do not mark the goal complete, suppress remaining defects, or equate a new proof link with acceptance. If the current approach still falls short, report that plainly and use the photographic evidence to decide the next correction.

**Handoff preparation checks**

The35 distinct absolute file/directory references and38 named script references checked during preparation all existed. All7 PowerShell examples parsed successfully without being executed. No font tests, pending proof checks, reconstruction changes or stable-entry switch were performed as part of this documentation task. A copy of this completed handoff and its SHA-256 are preserved in the handoff bundle. The goal remains paused.
