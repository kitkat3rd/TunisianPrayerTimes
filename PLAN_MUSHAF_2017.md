# Plan to ship the 2017 Mushaf faithfully

Prepared 2026-11-08. Scope: the owner's printed Qaloun Mushaf, its original page layout, and readable enlargement with whole words reflowed across the screen.

## Active revision: contextual letter fonts, 2026-11-08

### Current active goal and edition-layout decision

**Latest checkpoint:** `edition-proof-025/index.html` has78 rebuilt words, covering all body words on lines1–10;46 remain unfinished. Font120 preserves the previous69 words exactly. The nine new words have original-reviewed contextual forms, explicit colour ownership and an unprinted-stop presentation with canonical text unchanged. Regressions repair exposed joining caps, a short red/black attachment, the full long waw tail and the small red meem. The8573 assertions and920 SVG checks do not establish full-page visual identity. Working ink170 and all prior benchmark images remain unchanged; benchmark007 adds line10. Same-coordinate contour diagnostics favour the font on4/9 line10 words and ink on5/9, so overall superiority is still unproven. Continue with ten line11 words84–93 using references018, `edition-line11-before-001` and `edition-line11-source-review-001`; review ownership, colours and print-specific marks before drawing. Never copy candidate artwork into the comparison baseline. The original-only geometry trial `edition-frame-metric-002` remains unadopted; resolve full-page geometry, frame and palette before final acceptance.

**Current source work:** the latest Pixel6 photo is preserved at `capture-pixel6-20261109-173312/`; it looks flatter but has fewer pixels across the page. It is an additional original, not an accepted replacement geometry. References019 fixes five line11 crop boxes. Genuine overlapping word rectangles require source ownership masks; the new comparison backend passes its synthetic regression and all existing renderer checks, but real91/92/93 masks and the extra printed85 mark remain pending. See the newest progress section before drawing.

**Previous checkpoint, 2026-11-09:** `edition-proof-004/index.html` under the E: trial root contains twelve rebuilt words, with 112 still unfinished. Four words on line 1 now extend the eight-word line-5 specimen. New regression-first fixes cover detached-alif ownership, displaced yeh dots, black/red coverage and an interword collision discovered only after assembling the page. The current font is `edition-font-018`; `edition-verification-004` has 195 passing extension/regression assertions and proves line 5 is unchanged. The full-page visual goal remains active; this checkpoint does not establish equivalence to the book. See the newest progress section for precise evidence and remaining pen-tip/hamza differences.

The user explicitly set the goal to keep fixing and reviewing **page 104** until the letter-font result beats the ink-piece reconstruction and visually matches the original book. Continue autonomously within that page; the earlier bounded experiments are history, not a reason to stop after another partial proof. Every discovered error must first have a preserved failing non-regression test. Do not equate passing probes, font validity or aggregate scores with visual identity.

The current architecture separates reusable semantic letter/mark outlines from fixed-edition positions. The new source-positioned line is in `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/edition-proof-002/index.html`; the complete page provides context, with only the eight words of line 5 newly rebuilt. The other 116 words remain unfinished. The TTF preserves original mappings and adds private aliases for reviewed edition forms; canonical text and HarfBuzz occurrence ownership stay separate and immutable. Generic Unicode font shaping alone does not reproduce this layout.

The new eight-word checkpoint passes 406 targeted checks, including additional defects caught during final enlarged review. Its previous failures, photographs, intermediate fonts and repaired ink comparison are preserved. Read the newest section of `MUSHAF_TRIAL_PROGRESS.md` for exact paths and boundaries. The ink version still scores better on the fixed-coordinate contour diagnostic; neither that score nor the font's clean curves settles visual acceptance.

Next, carry the semantic master vocabulary and source-based placement onto the rest of page 104. First preserve full-word failures and inspect every source crop; learn contextual variants where one shared shape cannot represent the photograph. Review complete lines at reading size and enlarged size, including all colour regions, stop signs, counters, disconnected letters and interword gaps. Keep source geometry independent of the candidate. Resolve frame regularity and rectification before calling the page visually equivalent. Only after the full page is accepted should the 36-page trial resume.

The browser's refusal to open local proof URLs is a security boundary. Native Rust rendering and local image inspection are available; do not route the blocked page through raw CDP, another browser surface or a local-server workaround. This does not require user intervention to continue the font and proof work.

### Current implementation: authorised KFGQPC adaptation POC

**Latest checkpoint:** `kfg-full-page-002/viewer/index.html` now shows all 124 page-104 words in 15 lines; the user's existing `kfg-font-003/viewer/index.html` redirects there after its original HTML was backed up. Font `kfg-font-010` revises the five reported cases and adds missing small-high-yeh coverage. Both phones have the updated native word-comparison POC (`kfg-android-010`). See `MUSHAF_TRIAL_PROGRESS.md` for exact source regressions, hashes and test counts.

The user correctly challenged the earlier visual verification. Font validity, colour/shape contracts and a few source probes did not establish that the remaining words matched the print. All 124 word pairs have now received comparative visual screening; the viewer records zero accepted words and shows specific remaining issues. The latest font/viewer is a review proof, not a faithful completed page.

#### Decision after comparing the full pages

**Second attempt, 2026-11-08:** at the user's request, the refinement continues in `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/kfg-refine-proof-008/index.html`. It resolves the measured word overlaps, jeem/fatha collision and excessive width, refines sixteen direct forms and adds two print-specific mark glyphs. Independent source thickness measurements and preserved failing regressions guide the changes; 243 engineering assertions, 64 native browser raster comparisons and the measured line checks pass. Both lines were used for refinement, so this is not an independent validation result. The viewer offers three-way enlarged inspection for every word. Overall visual superiority remains unproven; continue judging shape, spacing and print fidelity separately from engineering tests.

**Controlled trial result, 2026-11-08:** the authorised two-line experiment is available at `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/kfg-line-proof-008/index.html`. Six source-guided forms and four contextual alternates improve selected letters, and two forms reuse on line 4. The actual TTF renders correctly in the browser and the colour regressions pass. The complete lines still fail the acceptance gate: two interword overlaps on the reuse line, a stop-sign/vowel collision, inconsistent widths, and visibly different inherited forms. The ink-piece version remains closer overall. Keep this as research; do not expand it to 36 pages or replace the complete-page proof. See `MUSHAF_TRIAL_PROGRESS.md` for preserved failures and verification boundaries.

The experiment also demonstrated why independent reference ownership and explicit contextual widths matter: old word boxes included neighbouring letters; replacing a kaf globally broke compact contexts; changing a glyph advance alone was overridden by its cursive anchor; and simple vertical colour cuts removed ink. Each discovered mechanism has preserved failure evidence and regression coverage. The outstanding visual failures remain failing acceptance tests, not waived checks.

The ink-piece reconstruction currently looks substantially closer to the 2017 source. The letter-font approach has potential for smoother, consistent and reusable forms, with explicit letter/mark ownership, but it has not demonstrated superior fidelity. KFGQPC remains a different typeface. Achieving the book's appearance would require an edition-specific contextual alphabet, metrics, mark conventions and justification behaviour, potentially retaining only parts of KFGQPC as the underlying implementation.

The current full-page renderer chooses one smaller font size to fit KFGQPC's natural word widths and redistributes gaps. This contributes to the visual difference. Its retained line breaks do not mean that it preserves the print's typographic size, word positions or density. Do not use this compromised layout as evidence that letter fonts intrinsically cannot match the page, or as proof that more small outline edits will suffice.

Before further page-wide adaptation, use a **controlled difficult-line gate**. Keep the source's text size, baseline and word positions; reconstruct the necessary contextual forms and marks at those metrics; use the same source geometry and palette for the letter-font and ink-piece candidates. Include mixed-colour joins, the reported damma/small-alif/lam-alif cases, enclosed counters, and a second occurrence not used to design the forms. Compare source fidelity, smoothness, missing/extra marks and correction stability at reading size and 4x inspection. Adopt the letter route more broadly only if it demonstrably improves this specimen without changing the edition's appearance. If it cannot, prioritise correcting the visually stronger ink reconstruction while retaining the font work as research.

The next prerequisite is a source-reviewed edition presentation layer over the immutable canonical text: wasl encoding, printed shadda/dagger-alif conventions and stop-sign placement. The raw-text proof has known differences here. Then review the contextual kaf/yeh variants, combined shadda/damma forms and remaining materials. Each correction requires a failing source regression first, and every affected context must remain unaccepted until reviewed. Do not mistake an unchanged glyph run or a zero `.notdef` count for correct printed wording or typography.

#### Initial one-form proof — retained for provenance

The owner confirmed publisher permission already obtained and explicitly instructed adapting KFGQPC for a POC. The first handoff records permission for free use when the app makes no money. Proceed on that authorisation; do not repeatedly ask the owner to resolve the embedded generic licence text. Original attribution/licence records remain in the distinctly renamed experimental derivative. No publication has occurred. KFGQPC is now the current POC base; DigitalKhatt remains an architectural reference.

**An actual adapted TrueType font now runs on both phones.** The scope is a 24-word specimen and one redesigned contextual final kaf, not an adapted complete page or edition.

- Font: `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/kfg-font-003/font/qaloun-2017-poc.ttf` (255,544 bytes).
- Interactive comparison: `kfg-font-003/viewer/index.html` under the same scratch root, with original photo, original/adapted fonts and the downloadable TTF.
- Latest APK: `kfg-android-002/mushaf-letter-poc.apk`, installed as **Mushaf Letter POC**, package `com.tunisianprayertimes.mushaftrialletters`. This is separate from the prayer app and both earlier page POCs.
- Current native proof: `kfg-device-003/oneplus` and `/pixel6`. Initial-screen evidence: `kfg-visible-after-001/oneplus` and `/pixel6`; the adapted specimen is visible first on both devices at their unchanged accessibility settings.

The adaptation redraws final-kaf glyph 198 as the print's upright compact form, including its internal small-kaf contour. Smooth curves were authored against the original crop of `p104-semantic-104`; no segmented ink pieces, old scans or reconstructed outlines were imported. Its advance changes from 1940 to 1616 font units; the upper-mark attachment anchor moves upward by 475 units. Original cmap, GSUB and GDEF tables are byte-identical, and the other 1,350 glyph outlines remain unchanged. The ayn is an unchanged control; the black ayn/red nun paint regression still passes.

A complete audit of 21,548 unique canonical tokens finds 465 using the changed form and 21,083 with identical shaped output. This verifies isolated reuse, not that all 465 occurrences should use the compact form. Before expansion, inspect those contexts and retain/add an extended alternate wherever the print needs one.

Validation now includes 14 source/design assertions, seven font-structure/corpus checks, 40 colour/joining regressions across five fonts, two earlier feature/cache checks, and five browser gates. Source failures were recorded before fixes. Visual review caught a bowl thinner than the photo: `kfg-bowl-before-001` records 3.375–5 source pixels, against independent original-photo measurements in `kfg-bowl-measure-002`. The correction gives 8.875–9.375 pixels at the same four sections, with unchanged bounds of 7–12. These point/strip constraints are not a full contour acceptance test. The invalid initial SFNT table ordering was also reproduced before correction; all other outlines and shaping rules are checked for preservation.

On **each** phone, 48 native Unicode shaping comparisons match the frozen HarfBuzz glyph runs, 192 native raster cases show visible ink without clipping at four scales, and 16 colour cases preserve black/red cores without a coloured underprint outside red glyph coverage. OnePlus is API 37 and Pixel 6 is API 36. The POC uses API-31+ native glyph APIs; API 26 remains untested. The native specimens and actual on-screen results were inspected. Specimen zoom allows horizontal inspection of a word; it is not a new whole-page reflow implementation.

Two delivery failures also have regression evidence: `kfg-component-before-001` catches the ADB remote shell expanding the inner-class receiver's dollar sign; the quoted-component check now passes. `kfg-visible-before-001` catches the adapted image initially below the viewport; after reordering, both visible-screen tests pass. Earlier failed files are retained.

Next: review more contextual forms and marks, add source-backed material assignments beyond the two colour specimens, then assemble a complete flat page before expanding acceptance. Full-page fidelity and independent flattening remain unaccepted. Preserve the separately delivered ink-piece POCs as comparisons.

The owner requested a letter-font investigation because the ink-piece reconstruction continued to make errors. **Use a semantic, contextual letter font as the next development direction. Do not continue scaling up the ink-piece pipeline.** The earlier plan below remains historical evidence; its decision to defer letter fonts and its extraction-centred production steps are superseded by this section. Source authority, independent geometry, exact Qaloun semantics, regression-first fixes and final device acceptance remain requirements.

The earlier experiments did not disprove this approach. One substituted KFGQPC Qaloun V3, a different typeface; another cut scan-derived word drawings into reusable parts and judged compression. Neither recovered a reviewed contextual alphabet and shaping rules for this edition.

### What has now been built and checked

An interactive comparison uses all 124 canonical words on printed page 104, four actual character fonts, and the sharper OnePlus original. It shapes each complete word through HarfBuzz, preserving contextual forms, mark placement and source clusters. It uses font curves directly; no extracted POC1/POC2 contours or old scan outlines become artwork. The earlier POC supplies only provisional photo crop coordinates and its source-only flattening, both explicitly unaccepted for final geometry.

- Comparison: `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/letter-workbench-003/viewer/index.html`.
- Coverage audit: `letter-audit-001/results/audit.json` under the same scratch root. Canonical text remains byte-for-byte unchanged; no font fallback, substitutions or removed marks are hidden.
- Current browser evidence: `letter-browser-003/browser-tests.json`, including source/candidate screenshots. All 124 words were navigated for all four fonts; every supported word produced visible ink, and unsupported words displayed blocking errors.

| Font | Actual font bytes | Distinct glyphs used on page 104 | Glyph occurrences | Words with a missing glyph on this page | Unique canonical words with a missing glyph across the book |
| --- | ---: | ---: | ---: | ---: | ---: |
| KFGQPC Qaloun V3 | 261,328 | 139 | 948 | 1 / 124 | 527 / 21,548 |
| Amiri Quran 1.003, original upstream font | 136,920 | 192 | 1,065 | 1 / 124 | 1,280 / 21,548 |
| DigitalKhatt Madina, default instance | 2,592,120 | 144 | 1,239 | 12 / 124 | 3,908 / 21,548 |
| DigitalKhatt Old Madina, tested OTF | 1,728,016 | 137 | 1,239 | 12 / 124 | 3,908 / 21,548 |

These are coverage counts for the **unmodified canonical encoding**, not counts of incorrect Quran words. Some gaps need an explicit encoding adapter; others need glyphs. Even zero missing glyphs would not establish correct Qaloun mark conventions or the printed edition's spelling, waqf signs, colours and layout. For example, the source crop for the word identified by `p104-semantic-65` contains a printed stop sign that the raw token does not include. The existing waqf data and orthography conversion are evidence to review against the 2017 photos, not rules to adopt blindly.

Visual checks of the black-ayn/red-nun specimen, the first word, `p104-semantic-65`, and the final kaf in `p104-semantic-104` confirm smooth reusable curves but visible typeface differences. The KFGQPC final kaf in the latter sample is materially different from the print. DigitalKhatt supplies closer-looking options in that sample; this is a qualitative observation, not a measured overall ranking. The comparison exposes distinct optional alternates: 825 additional runs on 123 page words for Madina, and 898 on 124 words for Old Madina. These are single-feature experiments, not accepted choices or a complete search of feature combinations. No font has been selected as an exact match.

The Madina binary has `LTAT` and `RTAT` variable axes; the tested Old Madina OTF has no variable axes. A regression verifies that axis changes invalidate cached curves. A global stretch setting can also alter ascenders, so it must not be treated as a universal word-width knob. The full DigitalKhatt layout system and its extended shaping engine have not been integrated or tested here.

### Production architecture to pursue

1. **Keep source meaning separate from typography.** Store immutable canonical token IDs and text, then a versioned, source-reviewed edition layer for spelling presentation, marks, waqf placement and material assignments. Every display character/mark must map back to its source or an explicit edition annotation. Record rather than silently resolve disagreements.
2. **Design a small contextual alphabet.** A glyph represents a known initial, medial, final or isolated letter form, an anchored mark, or a necessary reviewed ligature. Add explicit neighbour-dependent joins, compact forms, stacked forms and approved elongation variants. A connected stroke is not a semantic letter. Do not manufacture glyphs by arbitrary vertical cuts, cluster by pixel similarity alone, or stretch an entire word until its box fits.
3. **Use the 2017 photos to select and refine the forms.** Begin with a cross-word atlas of repeated letters and marks. Compare multiple occurrences and neighbouring contexts. A source photograph guides smooth curve design; paper texture and reverse-page ink must never become a character's outline. Existing fonts are shaping/design references, not accepted replacement artwork. Check original production font assets if they become identifiable, without making progress depend on publisher outreach.
4. **Shape the whole word before painting.** Preserve glyph IDs, positions and mark anchors when applying the fixed palette. Colour comes from reviewed letter/mark identity, not a pixel classifier. A mixed-colour ligature must have explicit colourable components or an equivalent contextual construction in the font. The current prototype deliberately blocks such a conflict. Do not break the word into independently shaped colour runs or paint the whole ligature with the first character's colour. Pale fills and dark outlines remain explicitly distinct shapes.
5. **Separate layout from glyph design.** Preserve the edition's reviewed word positions and line breaks for page view. For enlargement, reflow intact shaped words with all their marks. Use reviewed alternate forms or bounded kashida parameters where necessary. Keep the standard frame as a shared vector asset; variable headings, folios and margin signs remain separate. A font cannot correct a curved reference photo: flattening still needs independent validation.
6. **Keep runtime predictable.** Prefer standard OpenType substitutions/positioning plus explicit page layout data. If per-glyph variable forms need more control, shape and instance the finite book offline, retain canonical mappings, and verify the resulting Android glyph runs. Do not assume stock Android reproduces a custom DigitalKhatt justification engine. Repeated letters can share font data while whole words remain the unit of reflow.

The default decision is an edition-specific contextual font, with DigitalKhatt as the strongest architectural reference and the KFGQPC font retained as a useful Qaloun baseline. Which existing outline family, if any, is suitable for adaptation remains a visual and provenance question. There is no evidence yet that one can be shipped unchanged.

### Next acceptance work, in order

1. Freeze a 24-word development set from the 2017 photos covering joins, stacked forms, compact kaf/lam-alif, detached dots, stacked vowels, Qaloun-specific signs, and red/black, grey and outlined pale treatments. Choose separate occurrences for validation; a glyph used to design a form cannot also be its only acceptance reference.
2. Resolve the edition/encoding differences on that set with tests pinned to canonical IDs and photo evidence. Include missing-glyph, dropped-mark and wrong-stop-sign negative controls. Build the smallest contextual glyph set needed to reproduce those words. Establish marks and joins before solving full-page justification.
3. Prove reuse: a correction to one glyph must improve its other appropriate occurrences without altering incompatible contexts. Verify holes, dots, joins and colour boundaries at reading sizes and 4x zoom. Each newly found defect gets a failing test and preserved output before the repair.
4. Assemble one complete page 104 from the reviewed font and semantic layer. Verify source coverage, flat layout, fixed palette and shared frame. Test whole-word reflow at 150%, 200% and 300% on the OnePlus and Pixel, with actual native font rendering; the present browser workbench is not that device proof.
5. Expand to the 36-page trial only after the complete page passes. Use fresh held-out pages for final acceptance: the original held-out sample has already informed earlier development.

### Regression evidence for this investigation

`letter-colour-before-001` preserves the unsafe baseline failures before the guarded painting implementation. The current suite passes 32 checks across four fonts: whole-word joining stays unchanged, the black ayn and red nun keep their paints, a duplicate pink underprint and incorrect pink replacement are rejected, arbitrary inks and incomplete mappings are rejected, unsupported glyphs block output, and conflicting ligature colours cannot be guessed.

`letter-browser-001` then exposed a genuine rendering issue: direct coloured Canvas fills dropped a few very low-coverage edge samples compared with the same glyphs rasterized in black. The fix rasterizes font coverage independently of paint and composites explicit solid inks without changing the paths. The unchanged raster checks now pass at 1x, 1.5x, 2x and 3x for all four fonts: exact black/red cores, no coloured pixels outside the red glyph coverage, and no missing covered samples. This is font rasterization; it does not infer colours or contours from photo pixels.

`letter-features-before-001` preserves two further failures: the feature argument was passed in the wrong HarfBuzz API form, and varying a font left stale curves in the cache. Both checks now pass in `letter-features-after-001`, along with the rerun colour suite. The browser checks also verify that choosing an alternate uses a distinct shaped run. These tests establish bounded engineering properties, **not complete page fidelity**. Only two word specimens currently have source-reviewed colour assignments.

Primary references fetched through the required machine proxy: [HarfBuzzJS](https://github.com/harfbuzz/harfbuzzjs), [HarfBuzz cluster documentation](https://harfbuzz.github.io/working-with-harfbuzz-clusters.html), [DigitalKhatt Madina font](https://github.com/DigitalKhatt/madinafont), [Old Madina font](https://github.com/DigitalKhatt/oldmadinafont), and [Mushaf Analyzer](https://github.com/DigitalKhatt/mushafanalyzer). The last project's letter/context research supports the design direction; its segmentation output is not imported as trusted artwork. The font commits, downloaded licences and hashes are preserved in `letter-research-001` and the viewer's provenance data. All downloaded pages used `127.0.0.1:8888`; only the local browser-control WebSocket was direct.

## Earlier reconstruction plan — retained for history

**Build a new master directly from the 2017 photographs, preserve complete strokes before assigning their colours, and compile the accepted artwork into fonts. Keep the existing reader and its word and verse interactions. Retire the scan reconstruction and repair chain as the production method.**

The immediate deliverable should be a small, demonstrably correct specimen with an independently checked comparison process. Another complete book build would be premature. Neither `book_2017` nor `book_rt10d` is an accepted master from which correctness can be inherited.

This is an implementation plan, not a claim that the new reconstruction method has already succeeded. Its first gates deliberately test the uncertain parts before committing to all 603 pages.

## 1 What the finished reader must do

- Reproduce printed pages 2–604 of the owner's copy, including its letters, marks, ink classes, verse numbers, headings, margins and ornaments. The appendix informs interpretation but is excluded from the reader.
- Preserve each printed page's layout in page view. Enlarged reading reflows whole words with their marks; inseparable touching groups stay together. Page boundaries and verse identities remain those of this edition.
- Show no unresolved content error or visible reconstruction defect at the owner's agreed inspection condition: 4x page zoom on the test phone. Also inspect every offered reading size from 100% to 300%.
- Preserve search, playback following, selection, excerpts, bookmarks and Hifz reveal and cover behaviour.
- Install and work offline from a verified release pack, including on the oldest supported Android version. The current app minimum is API 26.

The photos are the authority. Normalising ink shades and removing photographic paper texture are allowed; changing a letter, a colour class, a real gap, a counter or a mark's position is not. A pale letter with a dark outline is one printed treatment containing two paints. “One letter, one colour” must not erase that outline or impose a simplistic pixel rule.

**An undecided region prevents that page's acceptance.** Recording it is necessary but does not resolve it. The handoff contains both that rule and a looser suggestion allowing listed uncertainties; this plan uses the stricter rule.

The old 0.5 px result is a useful observation from a particular blind test, not a universal error budget. A tiny missing dot or an opened join can matter more than a larger smooth displacement. Express geometric measurements in both source coordinates and projected phone pixels, and validate their significance with the actual display conditions.

## 2 What failed and what must change

The following findings combine the handoff with inspection of the current files. They explain the replacement strategy; they do not establish that every historic defect has the same cause.

| Finding | Consequence | Decision |
|---|---|---|
| Both candidate books descend from the earlier scans. The re-trace transfers decisions from one reconstruction onto another. | A successful transfer can preserve an older error; agreement between books cannot establish fidelity to 2017. | Generate new geometry and layout from the 2017 sources. Use old books only to locate suspected problems and suggest metadata. |
| The pipeline repeatedly applies `redjoins`, `oneink`, `palehead` and gap repairs, interleaved with colour sorting. | Geometry, colour ownership and overlap rules are being corrected at different times. A later pass can undo an earlier decision. | Represent a stroke's complete shape and its colour boundaries together, in one editable master. |
| `pack.rs:614` explicitly rejects a draw sequence in which black is not last. | A storage convention restricts how artwork can be composed. It is not a property of the printed copy. | Give composition an explicit representation. Do not cut correct artwork merely to satisfy the old packing rule. |
| `photocheck.rs:50` and `:184` align blocks and then glyph surroundings using the candidate drawing itself. | Moving or reshaping a mark can partly disappear into the alignment used to judge it. | Freeze reference geometry from photographs before evaluating candidate artwork. |
| `photocheck.rs:37` returns an empty findings list when a photo cannot be loaded. | At this entry point, missing evidence looks like no detected fault. | Report missing coverage as a failure with its own status, never an empty success. |
| `finish_rt.sh:65` explicitly converts the final check's failure to success. The script uses `set -e` without `pipefail` while piping commands through output filters. | A run can end normally despite a failed check or an earlier failing command in a pipeline. | Propagate every required stage's failure. Produce an accepted-pack marker only after all gates pass. |

The saved comparison `mushaf-scratch/2026-11-05_to_11-08/ba/br280z.png` visibly illustrates different defects at the same colour junction in the two reconstructions. It is useful diagnostic material, but its warped photo is not a new independent reference.

Two additional priorities follow. First, a faster tracer cannot restore information that an unclear photograph does not contain. Second, a smaller font cannot make an incorrect drawing correct. Source quality and fidelity come before runtime and download optimisation.

## 3 Preserve the useful work

Retain the reader's general separation between artwork, word units, page placement and verse identity. `QuranPrintFont.kt`, `QuranFontPageView.kt` and `QuranReflow.kt` already provide much of the required infrastructure. Their existing tests are valuable regression coverage, although they do not prove that the artwork matches the book.

Keep the old books, source photographs, repair decisions and reports as immutable historical material. Import useful decisions as **review candidates with a source reference**, never as already accepted geometry. In particular, the old photo maps and highlight rectangles must not become unquestioned coordinates for the new master.

Create new production tooling under `scripts/mushaf_2017/`, with small manifests and schemas suitable for version control. Put generated artwork, source derivatives, reports, caches and build outputs under `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/`. The owner explicitly approved this replacement after D: produced repeated hardware I/O errors; the original D: destination is retired. Leave the `work` junction and its contents intact. Before any later modification of historical material, make and verify a snapshot; this plan does not require modifying it.

Use Rust for the processing pipeline and existing native libraries where helpful. Use Node or PowerShell for small orchestration tasks. Respect the existing preference against Python; rewriting sound native functionality solely to change its wrapper is not a priority. Configure 10 workers for parallel passes, without interfering with other jobs.

Fetch web pages only through the machine's required HTTP and HTTPS proxy at `127.0.0.1:8888`. Do not fall back to an unproxied web tool if retrieval fails. WebSocket connections remain outside that proxy, as instructed.

## 4 Establish an independent source master

### Recover original artwork only if it really belongs to this edition

Spend at most one working day identifying the edition and typesetter from the physical book's title and imprint material and looking for its original production files. Do not assume the speculative publisher or typesetting engine named in earlier notes is correct.

An exact production PDF with vector outlines or the actual layout assets could remove much of the reconstruction work. A generic Qaloun font, a different printing, or a font without the edition's placement data would not. Any candidate must be checked against the photographs, including the known layout changes and difficult colour joins, and have usable distribution terms. The 2017 photos remain the authority. Publisher files would be an alternative input to the compiler only after that verification, not permission to resume using the old scans.

Do not make this investigation a dependency on an unanswered publisher request. If suitable files are not already obtainable, proceed with photographs. Contacting anyone would be a separate, explicit user action; no outreach is part of this planning task.

### Inventory and orient the photographs

Create a source manifest containing, for every printed page:

- The original file paths and SHA-256 hashes for the close-up, spread and relevant retakes.
- Verified printed page identity and the explicit mapping to the app's page index. The current convention is app page = printed page minus 1; photo sequence numbers are a different identifier.
- The orientation transform, selected still image, usable page region, and any obstruction, clipping, glare, blur or fold distortion.
- Which source supplies each region and which independent photograph can verify it.

Verify page identity against the photographed page number and content sequence, rather than accepting the previous scan matcher as proof. One inspected raw photo, printed 280, is displayed upside down; orientation therefore needs an explicit recorded decision. Neither always applying EXIF nor always ignoring it is a sufficient rule.

Decode the full-resolution still. Preserve originals unchanged, including metadata. Low-resolution previews may help navigation and initial alignment, but must not determine final small marks. Do not use generative enhancement or inferred high-resolution detail.

### Flatten the page without borrowing another edition's geometry

Use page edges, the frame and line structure visible in the photos to estimate perspective and page curvature. Rectify into a page-local coordinate system. Use stable anchors around a feature when refining a local region; do not fit that feature to the candidate font drawing.

Freeze these transforms before comparing different artwork candidates. Validate them on landmarks withheld from fitting and, where available, a different photograph of the same page. Keep native photo crops beside rectified crops so distortion remains visible. A flexible warp with an excellent fitting score is insufficient evidence by itself.

Derive all page layouts anew. The historically identified pages 121, 317 and 354–356 are mandatory challenges, not the complete list of pages permitted to differ from the earlier scans.

### Measure whether each source is sufficient

Judge local sharpness and colour separation at difficult joins, small counters, dots, pale outlines, the fold and the frame. Establish the resolvable detail using real close-ups and retakes. Do not infer adequacy from the camera's megapixel count or a single average sharpness score.

Use the sharpest suitable photograph for a region; combine evidence from another only after registration is verified. Blind averaging can blur a correct mark. Show-through is a separate nuisance signal, not a fifth foreground ink and not something to remove with a global darkness threshold.

When two materially different shapes both fit the available evidence, leave the region unresolved and request a specific retake. Supply the printed page, highlighted location and reason. Prefer a stable camera above a safely flattened page, diffuse illumination and original files. Test that setup on one difficult page before requesting a batch. Do not ask the owner to photograph the entire book again unless the quality audit actually requires it.

**Source gate:** every region needed for the specimen has a usable reference and page geometry is independently checked. No specimen page is accepted while any of its regions remains unresolved.

## 5 Reconstruct strokes and colours together

### Use a semantic master before making font glyphs

The editable master should contain these objects:

| Object | Required information |
|---|---|
| Page | Printed identity, source transforms, dimensions, line baselines and ordered units. |
| Word or tied group | Stable ID, verified text and verse references, bounds, mark ownership and permitted reflow boundary. |
| Ink shape | Complete outer contour, holes and intentional gaps; its source region and review state. |
| Colour regions | Boundaries inside that shape; black, grey, red or outlined pale treatment; ownership where letters touch. |
| Furniture | Frame, heading, rosette, number or margin content with its own identity and placement. |
| Decision | Source crop, reason, reviewer, master revision and unresolved status where applicable. |

A connected ink component is not necessarily a letter, and a letter may have several disconnected marks. Keep those concepts separate. There is no need to solve the entire publisher's contextual alphabet to preserve a printed word. Use whole connected groups wherever that avoids inventing joins.

Obtain Quran text programmatically from the existing source data, preserving its characters and marks. Treat that text as a semantic cross-check, not permission to alter a photographed letter. Audit the Qaloun verse mapping and page fragments against the 2017 copy; a correct total count can still conceal a duplicated or omitted verse. Never type vowelled Quran passages into fixtures or review notes by hand.

### Recover the whole ink shape before splitting it into paints

For each word region:

1. Estimate paper illumination and the page's foreground ink classes from clearly identified examples. Use colour and darkness together; distinguish weak genuine ink from paper and show-through.
2. Estimate the union of the printed strokes across all inks. Preserve observed holes, separations and thin connections. Do not independently threshold each colour and then try to bridge the resulting cracks.
3. Partition the foreground into ink regions, using confident interior samples and jointly fitted boundaries. Adjacent colours share one boundary rather than two independently traced edges.
4. Fit smooth outlines to the evidence while preserving topology. The fitting tolerance must protect the smallest meaningful marks. Keep uncertainty in the source model instead of committing a hue near 0.5 to an arbitrary ink class.
5. Review ambiguous colour ownership and shapes against the photos. A recitation rule can flag an implausible result; it cannot override visible printed evidence or substitute for a needed retake.

Implement the simplest deterministic segmentation that passes the specimen. Seeded region segmentation and constrained outline fitting are reasonable starting methods, not a claim of solved automatic extraction. The hard test is mixed-ink joins and faint marks under real photographic blur.

Provide a small review editor early. It needs the raw crop, rectified crop, reconstruction, contours and colour regions, with stable IDs and a short edit history. A reviewer should be able to adjust a boundary, restore a hole, classify an ink or attach a mark directly in this master. Such an edit triggers regeneration of that object; it must not append another overlapping patch glyph.

Allow source-grounded manual tracing for rare exceptions. If manual repair is common, measure why and improve capture or segmentation before scaling. A book requiring hand reconstruction of most words needs a revised cost estimate, not an increasingly elaborate patch chain.

## 6 Compile the artwork into fonts without reintroducing seams

Keep vector outlines in ordinary OpenType fonts and keep Unicode text and verse identities separately. The font is the efficient delivery representation of accepted artwork; it does not need to be a general-purpose Arabic keyboard font.

Use direct glyph drawing for single-ink components. **For touching colours, use one composited component with a single outer coverage mask.** Its internal colour regions supply opaque colour inside that silhouette; the silhouette determines coverage against the page background. Intentional holes and printed gaps remain holes in the silhouette.

This matters because two separately anti-aliased shapes can reveal background at their meeting edge even when their mathematical boundaries agree. Sharing a contour alone does not prove the displayed join is seamless. Conversely, arbitrary overlap can hide a gap while contaminating the neighbouring letter's colour.

The first rendering experiment should encode the silhouette and colour-region masks as font outlines, compose them together at the required display scale, and cache the result for visible units. Internal boundaries should blend the two inks, rather than blend each separately against paper. Apply the component's outer coverage once. The implementation must demonstrate correct edge colours, pale outlines and holes on Android; this is a proposed solution to test, not an assumed property of a save-layer operation.

These caches are generated from scalable font geometry at runtime, not crops of the source photographs. Invalidate or regenerate them for scale and palette changes; bound memory and avoid allocating for the entire book. Test fractional positioning, reflow, zoom and Hifz reveal opacity, which can expose compositing faults hidden in a static page.

Introduce a versioned page-layout extension, provisionally QBP4, for the component and composition information. Preserve QBP3 decoding for existing data. Do not reinterpret the same bytes under different rules. Keep single-ink units on the existing fast path, and update the font page view and excerpt renderer through a shared drawing interface.

OpenType already models colour glyphs as compositions of outlines, including layers and, in COLR version 1, richer composition operations. That supports the separation of geometry from composition; it does not establish Android compatibility or repair bad input artwork. Native COLR support is therefore not a launch dependency. See the [OpenType COLR specification](https://learn.microsoft.com/en-us/typography/opentype/spec/colr). Correct glyph origins, transformed bounds and clipping also need explicit tests; [FreeType's bitmap conventions](https://freetype.org/freetype2/docs/glyphs/glyphs-7.html) explain these relationships.

**Rendering gate:** known-correct synthetic shapes and reviewed real components render without added gaps, wedges, lost counters or colour contamination on the Pixel 6 and an API 26 test environment. Measure the cost before extending this approach to all pages.

## 7 Make validation independent and capable of failing

Build the checker alongside the first specimen. Keep its reference transforms and annotations independent of the reconstruction being evaluated. Reusing a decoder or image library is fine; accepting a repair because the same heuristic no longer detects its own target is not an independent test.

Use four kinds of evidence:

1. **Content and ownership:** verify ordered word IDs, verse endings, split verses, headings and every visible mark's assignment. Retain the expected 603 pages and 6,214 numbered verses as sanity checks, then verify the full sequence. Test reflow for stranded marks and incorrect tied groups.
2. **Structure:** compare preserved holes, intentional separations, connections, small marks and ink boundaries. Small regions must not disappear merely because they fall below a difference-area filter. Inspect both missed ink and extra ink.
3. **Appearance:** compare the final composited render with the fixed photo references, allowing measured illumination and camera blur. When projecting a render back into a photograph, keep the camera transform and blur estimate fixed across candidates. Show original photo crops as well as diagnostic overlays.
4. **Delivered behaviour:** compare the editable master, compiled font, decoded packed page and actual Android rendering. A correct master does not prove a correct font or pack. Include excerpts and Hifz overlays, not just full pages.

Prove that the checker detects defects by deliberately injecting missing dots, displaced vowels, wrong inks, open joins, closed counters, doubled outlines, swapped ring digits and missing photo coverage. Use several severities, including small changes that broad image scores can overlook. Include unchanged controls to measure false alarms. Synthetic fixtures have exact truth; reviewed photographic fixtures test relevance to this book. Neither replaces the other.

Record detection results per fault class and the unresolved queue. Every seeded defect that changes content or is visible at the agreed display condition must be caught by the appropriate check or review. If it is missed, improve validation before accepting a specimen. Do not claim that passing these cases proves the absence of all possible errors.

Use a reviewer other than the person making a difficult correction where possible, with Qaloun competence for content and numbering. If that person is the owner, present focused evidence and aggregate decisions rather than repeatedly asking them to inspect whole builds. Randomised A/B comparisons with unchanged controls can supplement this review, but do not make two wrong candidates an acceptable pair.

Review every completed page for content and appearance; sampling alone cannot accept the full book. Use magnified diagnostic views to investigate flagged regions and 4x phone views to judge visible fidelity. Store the accepted master hash and report hash per page. A change to a shared drawing invalidates acceptance of every page using it.

**Acceptance gate:** no unresolved region, no outstanding confirmed defect, complete source coverage, passing content and structural checks, and recorded visual review for the exact candidate being accepted. A broad baseline whitelist is not an acceptance mechanism.

## 8 Execute in bounded stages

| Stage | Work | Required result before proceeding |
|---|---|---|
| 0 Preserve and isolate | Record the existing state, source inventory and tool versions. Create a separate working area and ensure failure propagation in the new runner. | Reproducible inputs; no historical book overwritten; missing evidence or a failed check stops acceptance. |
| 1 Test the hardest assumptions | Inspect source quality and build approximately 60 crops spanning mixed joins, pale outlines, small marks and counters, weak grey strokes, ornaments and clean controls. Include synthetic rendering fixtures. | Capture, reconstruction and rendering failures can be distinguished. The compositing experiment passes before full pages are attempted. |
| 2 Produce a real specimen | Reconstruct the 24 challenge pages below. Reserve 12 additional pages selected reproducibly across the book and photographic sessions as a held-out set. | All 36 pages satisfy the acceptance gate, with runtime, size and human review effort recorded. |
| 3 Establish production throughput | Process another 50 pages in batches of 10, including previously unseen layouts and lighting conditions. | No recurring systematic defect; measured exception rate and review cost support finishing the book. Otherwise repair the method and rerun affected checks. |
| 4 Complete the master | Process the remaining pages with the same frozen stages and per-page review. Request only necessary retakes. | All 603 pages accepted, with coherent text, layouts, markings and source provenance. |
| 5 Optimise and integrate | Deduplicate, simplify where proven safe, compile final fonts and layouts, and rerun affected proofs. Integrate downloads and exercise the full reader. | Optimisation preserves the accepted artwork; device and pack checks pass. |
| 6 Prepare and publish | Build the release candidate, verify installation and recovery, prepare the exact pack manifest and release evidence. | A concrete reviewed release is ready for the owner's publishing approval, followed by download verification after publication. |

The initial challenge pages are printed **2, 9, 34, 41, 90, 104, 112, 121, 127, 138, 142, 185, 197, 231, 280, 317, 354, 355, 356, 404, 415, 447, 552 and 556**. These are chosen from reported failure locations and layout challenges; the list does not assert that every current candidate still fails there.

Select the 12 held-out pages before tuning. If their failures inform a revised algorithm, keep them as regression cases and select a fresh held-out set. Freeze the specimen, acceptance criteria and test conditions in a manifest so “looks better” cannot replace the original gate.

Budget the first experiment as a short investigation, roughly 2–3 working days after sources are inventoried, rather than another whole-book campaign. If a join remains ambiguous, improve the source. If the shape is right but Android rendering is wrong, fix composition. If extraction repeatedly damages clear strokes, change segmentation or route those cases through reviewed manual tracing. Do not add another global repair pass and advance anyway.

After the 36-page specimen and 50-page production trial, estimate completion from measured data:

`remaining effort = routine page review + exception correction and re-review + retake handling + integration and release work`

Use the distribution of page effort, including difficult pages, rather than only an average. As a scale illustration, 5 minutes of review per page is already about 50 hours for 603 pages; 10 minutes is about 100 hours, before corrections. These are arithmetic scenarios, not measured throughput. Automation should reduce that burden through trustworthy extraction and focused review, not hide it behind a clean count.

## 9 Optimise only after fidelity is established

Start with independent word or component drawings. Share byte-identical outlines and proven identical decorations first. Do not cluster shapes merely because they have the same text or a high overlap score. A shared rosette ornament must never inherit another verse's digits; frame and heading templates must keep variable content separate.

Treat an approximate merge or outline simplification as an artwork change. Check topology, colour regions and every affected occurrence against its accepted master and evidence. If the proposed change alters a meaningful mark, retain the original. Prefer a larger correct pack to a smaller uncertain one.

Use font subroutines, lossless layout compression and removal of unused glyphs before altering drawings. Split fonts as required by the actual format limits. Measure total download size, installed size, load latency, frame times and cache memory on the specimen before setting budgets. The handoff's roughly 30 MB pack is a comparison point, not a requirement that justifies compromising fidelity.

A recovered contextual letter font can be investigated later if the remaining size warrants it. Reverse engineering the publisher's complete shaping engine is not on the path to the first faithful release.

## 10 Finish the release as carefully as the artwork

Derive selection rectangles, verse highlights, excerpt bounds and reflow ownership from the accepted master. Audit existing Hifz data that stores page geometry and define any required compatibility mapping before changing coordinates. Do not carry scan-based rectangles across silently.

Run the relevant existing font, layout, reflow, excerpt, Hifz and pack tests, with targeted additions for the new composition contract and failure cases. Test page turns, all offered sizes, maximum zoom, dark presentation where supported, long tied groups, process restart and offline use. Check that enlarged text remains useful on narrow screens rather than shrinking entire rows to preserve the old printed line.

Use the Pixel 6 as the physical test device and an API 26 environment for minimum-version compatibility. Record device settings before tests and restore them afterwards; the handoff records font scale 1.8 and density 460 as the Pixel 6 defaults. Use explicit device serials and keep tests silent. Do not touch the other phones for this work without their existing authorisation.

Version the book, font files, layout tables and semantic geometry together. Verify hashes and file coverage; install atomically so a partial download cannot mix revisions. Exercise interruption, resume, corrupt files, insufficient storage and rollback to the last complete compatible pack. Never silently combine the 2017 text or layout with page artwork from the older edition.

The current `packs.json` contains page-image and audio packs, but no book pack. Prepare `quran_book` and the matching compatible app release only after acceptance. The handoff reports earlier credential failures; check the actual publishing route when preparing release rather than assuming those credentials now work. Keep pack production separate from upload so authorisation problems do not trigger artwork rebuilds.

The final review bundle must identify the exact pack and app hashes, page acceptance coverage, remaining issues, device results, size and performance, source attribution and rollback path. The remaining issues list must be empty for content, visible fidelity and unresolved sources. Publishing and committing remain separate owner-authorised actions.

After publication, fetch the distributed pack, verify its hash, and install it through the release download path. A locally bundled debug book is not evidence that shipping has succeeded.

## 11 First work package

Begin with the source manifest, the fixed-reference crop viewer and the mixed-colour rendering experiment. Produce a report that answers five concrete questions:

1. Can the existing 2017 photographs resolve the difficult features at the intended display size?
2. Can the new reconstruction preserve the complete stroke and assign its ink regions correctly without repair passes?
3. Can Android draw those components without inventing seams, wedges or lost holes?
4. Does the checker catch deliberately introduced failures and reject missing evidence?
5. How much human correction and review does an accepted page actually require?

Only then proceed to the 36-page specimen. This makes the first investment prove the path to a faithful book instead of producing another untrusted full-book candidate.

## Sources and inspection boundaries

The local basis is `HANDOFF_MUSHAF_FONTS.md`, the opening source and acceptance guidance in `HANDOFF_MUSHAF_2017_VALIDATION.md`, the existing typesetting plan, the Rust pack and photo-check code, the pipeline script, the Android font and reflow code, and the current pack manifest. Selected photographs and the saved printed-280 comparison were inspected. This planning review did not independently proofread the whole book or execute a new reconstruction or device test.

The OpenType and FreeType references linked above were fetched through the machine's required proxy. Their documentation supports the font and rendering concepts; the proposed photographic reconstruction and runtime composition still require the specimen tests described here.
