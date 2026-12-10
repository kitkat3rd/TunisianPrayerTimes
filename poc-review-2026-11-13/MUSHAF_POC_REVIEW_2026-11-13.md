# Mushaf vector edition: review of the 18 attempts, and a recommendation

13 November 2026, evening. A read-only review written for the owner at the main session's request. I wrote only
inside `poc-review-2026-11-13/`; nothing else was changed, nothing was run beyond light read-only scripts over
existing outputs (Appendix A), and the scans were not opened.

**How to read this.** Every number is what a cited document, or one of my own small scripts, reports. The documents'
tools had faults that were found late, again and again (section 4.1), and my scripts are quick and rough. The
judgments (root causes, what is reusable, the recommendation) are mine and may be wrong. Paths are relative to the
repository root `C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/` unless written in full. `work/` is a junction
to `E:\Workspace\TunisianPrayerTimes\work`; `mushaf-scratch/` is a junction to the failing D: drive.

---

## 0. In short

**What 18 attempts established, as I read them.**
- Tracing the print's ink gives the best likeness. Every head-to-head comparison went to the traced ink (attempts 12,
  13, 15). It never gave clean, one-ink letters at joins between inks, and every repair loop on a trace went in
  circles (attempts 4, 7, 10, 16, 17).
- Writing from the text gives the best identity, completeness and colour. The marks of attempt 18 are the strongest
  positive result of the whole history: 3,755 strokes written from the text, 2 failing, and every planted defect caught.
  Typing letter bodies from a fixed alphabet with synthesized joins gives a visibly different hand, and the per-letter
  test cannot see much of it. On one picture made to show the kaf fix, I found an ain drawn without its head that the
  test scores 0.987 (section 3, A18).
- Nothing so far had **one authority for each property**. Where two sources decided the same thing, the work went in
  circles: scan trace against photo edits for joins (A7), pixel colour against letter identity for ink (A4, A10, A16,
  A17), the alphabet against the photo for geometry (A18).

**What I recommend** (section 5). Keep text-first as the semantic skeleton: which letters, marks and inks, decided by
the text and the book's appendix. Make the **connected ink group** (a word or a piece of a word written in one pen
stroke) the unit of geometry, and fit it to its own photo ink through one observation model: the flattened page, plus
attempt 17's blur recovery. Each group then takes the cleanest candidate that passes a tolerance τ: a master (the
sharpest clean copy) with a stiff, bounded warp and a stretch, or else a cleaned outline of this occurrence. Ink is
then cut inside the group's single outline, at the letter boundaries the text gives, so each letter has one ink by
construction. Judge pages by blob-level and contour tests that have been shown to catch planted defects, never by the
per-letter 0.8 score. τ is the one dial the owner sets. A loose τ lets the masters carry most of the book; a tight τ
makes it mostly cleaned occurrence outlines, an attempt-4-style book rebuilt from the photos. The architecture is the
same either way.

**The three decisive experiments** (section 6):
1. **Test the test** (no owner time, about half a day). Put the per-letter test, a blob test and a contour test through
   200 planted defects plus the known real ones. A check that accepts a headless ain cannot vouch for anything.
2. **Owner calibration, side by side at 4x** (about 15 owner minutes). The owner's 30 October blind test switched
   images in place, usually a stricter judgment than comparing with a photo side by side (not measured here). This test sets τ and confirms the
   normalization policy (weight, wear, bend, tips).
3. **Group-fit pilot on held-out groups** (1.5-2 days of agent time, about 20 owner minutes). 30 connected groups chosen
   in advance, 20 of them outside the five development pages. Three arms: current typing, master plus bounded warp,
   cleaned occurrence outline. Each is fitted on one photo and tested on a second photo of the same page.

**Decisions only the owner can make** (section 7): the normalization policy and the judging mode (side by side or
switching), τ, the owner-hours budget for review, whether glyphs that come from the photo rather than the alphabet
are acceptable, and whether to ask the publisher for the 2017 printing's digital files.

---

## 1. Units, scales and the visibility threshold

Two pixel scales appear in the documents:
- **scan px**: the pixels of the scans, used by attempts 1-7 and by the owner's blind test of 30 October.
- **page px**: the flattened photo frame of attempts 17-18, 2844 x 4527 px for the text frame, 22.1 px per mm, line
  pitch about 300 px (`HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md:39`; memory note `mushaf-vector-poc.md`, fifth round).
- 1 scan px is about 1.9 page px (`MUSHAF_VECTOR_POC_2026-11-10.md:93`). So 0.28 scan px ≈ 0.5 page px, 0.5 scan px ≈
  1 page px, 1 scan px ≈ 2 page px.

**The owner's blind test of 30 October** (memory note `mushaf-size-study-2.md`; `HANDOFF_MUSHAF_FONTS.md:150-156`):
- at 4x, **switching in place**, outline changes of 0.5 scan px were never seen (0/4) and 1 scan px always (4/4);
- at reading size, nothing up to 1 scan px was seen (0/12), but 2 and 4 px were.

In page px: invisible at about 1, visible at about 2. The owner's definition of "right" compares a rendering with **a
photo**, which is side by side, a different and usually less sensitive judgment than switching in place. Nobody has
measured the side-by-side threshold. It matters a great deal for the choice between masters and occurrence geometry
(sections 5 and 6).

Attempt 18 works in page px. Its photo test tolerance (1 px) is about 0.5 scan px, its vertical limit (±4 px) about 2
scan px, and "1 mm" is 22 page px.

---

## 2. Corrections to the inventory

1. **Attempts 1-7 against the handoff's numbering.** `HANDOFF_MUSHAF_FONTS.md` §1.1 (lines 84-122) lists seven
   items. Its item 4, "the print was typeset", is a measurement, not an attempt. Your item 4 is its item 5, your 5 its
   6, your 6 its 7. Your 7, the Rust re-trace, is its §4.2. That matches your list once item 4 is read this way.
2. **"This is what the app ships" (attempt 4) is not quite right.** `book_2017` is the candidate to ship. It was
   bundled into debug builds on the phones, but no book pack is published (`HANDOFF_MUSHAF_FONTS.md` §10, line 530).
   The app's pack list still names the scan pages: `android-app/app/src/main/assets/quran/packs.json` lists
   `quran_pages` and no book pack. The app code that draws the book (`quran/QuranPrintFont.kt`,
   `ui/QuranFontPageView.kt`, `quran/QuranReflow.kt`) is committed.
3. **"Copies of one word measured within 0.28 px" needs care.** The 0.28 figure is scan px, measured on the scans,
   black ink only, and it is the distance from most «فى» to their *nearest twin*
   elsewhere in the book (`docs/mushaf-typeset-plan.md:39-41`). It does not mean that all copies of a word agree. For
   «الله», distinct drawings sit 0.68 scan px from their nearest copy (median). One
   shared drawing for all 2,151 copies leaves a largest gap of 0.72 scan px (median), 1.22 px (90th percentile) and
   2.27 px (worst) (`work/mushaf-typeset/book_build/letterfont/README.md:9-11, 36-38`). In page px that is about
   1.4 / 2.3 / 4.3: above the switching threshold for most copies. All of it was measured on the scans, which the owner
   has since excluded as evidence. It stands as a strong hint about the print's structure, to be confirmed on photos
   (experiment E5).
4. **Attempt 16 is found.** `C:/Users/barou/Documents/Default Project/MUSHAF_PAGE578_HANDOFF_2026-11-10.md`, with
   outputs in the same folder. Its scratch folder was `C:/Users/barou/AppData/Local/Temp/opencode/mushaf578`, so it was
   probably made by the opencode agent (my inference from the folder name).
5. **Attempts 8-15 were probably Codex.** The documents mention `web__run`, `view_image` and `node_repl`/`@oai/sky`,
   which are OpenAI agent tools (`MUSHAF_WORK_SUMMARY_2026-11-09.md:32`; `MUSHAF_TRIAL_PROGRESS.md:489`). This
   supports your guess.
6. **Two attempts missing from the list**, both small:
   - a generative AI enhancer, tested on 2026-11-07 under the rule "ai enhancer can be used if they match 100% the book
     page". `bookrs imgtest` found every mark and ink kept, but 2.4 % of the ink more than 0.5 scan px off. It was not
     used (`HANDOFF_MUSHAF_2017_VALIDATION.md:624-628`).
   - The owner's own tries with a generative model, which changed the content: page number 604 instead of 578, verse 6
     instead of 5 (`MUSHAF_PAGE578_HANDOFF_2026-11-10.md:18`).

   Both confirm that generative models are out.
7. **The second review round.** `astra_r2.md` arrived and is used below. `fable_r2.md` is empty: the call stopped at its
   token limit while still thinking (`fable_r2.log`). A retry, `fable_r2b.md` (17:02), arrived while I was finishing
   and is taken into account in 5.4 and section 6.

---

## 3. The attempts, one by one

### A1. Traced ink drawn as vector paths (27 Oct, Claude)
- **Method.** Each page's traced ink (potrace at 4x on the scans) drawn as paths by the first large-text reader.
- **Produced.** The reader code `QuranVectorPage`/QVP, since removed (memory note `mushaf-large-text-plan.md`).
- **Evidence.** The owner's words: "not bad but not perfect, performance is bad" (`HANDOFF_MUSHAF_FONTS.md:84-85`).
  No measurement survives.
- **Why it stopped.** Speed, and the owner's turn to "a font solution".
- **Proved.** Traced ink looks close to the print. Raw paths drawn per frame are too slow on the phone.
- **Reusable.** Nothing directly.

### A2. The KFGQPC Qaloun font typeset at the print's positions (27 Oct, Claude)
- **Method.** `scripts/mushaf_typeset` set each word in KFGQPC Qaloun V3 at its printed place and width, stretched
  where the print stretches.
- **Produced.** `work/mushaf-typeset/evidence/1_forms.png` (the forms the font lacks); the grouping guide.
- **Evidence.** A picture of missing forms: compact short words, stacked groups, the long kaf
  (`docs/mushaf-typeset-plan.md:26-33`). Trustworthy as far as it goes: it is a qualitative picture, not a count.
- **Why it stopped.** It is another typeface.
- **Proved.** A generic Qur'an font is not this print. Later confirmed at length by A11-A14.
- **Reusable.** Its use as a guide to which marks belong to which word (used through A4). The KFGQPC permission
  (memory note `kfgqpc-font-permission.md`) still allows building on it if needed.

### A3. Word glyphs, one font per page (27-28 Oct, Claude)
- **Method.** As the King Fahd Complex makes its QCF fonts: each printed word's traced ink is one glyph per ink, at
  private-use code points. 621 page fonts.
- **Produced.** The app's font-page reader (`quran/QuranPrintFont.kt`, `ui/QuranFontPageView.kt`, `QuranReflow`),
  and the «حجم الخط» size control.
- **Evidence.** On the Pixel 6, turning pages was 12.3-12.6 % janky against 11.9 % for the scans; large-text rows 1.0 %
  (memory note `mushaf-large-text-plan.md`). The fonts took 439 MB on a phone.
- **Why it stopped.** Size, and the finding of A4 that the print reuses drawings.
- **Proved.** Word-glyph fonts render as fast as images, reflow whole words, and never cut a word.
- **Reusable.** The whole app side: page view, reflow in rows, hifz features on rows. This is solved infrastructure.

### A4. Ink pieces shared across the book: `book_small` → `book_2017` (28 Oct-6 Nov, Claude)
- **Method.** Every connected piece of one ink traced from the scans and clustered with its copies by a strict
  structural test (whole pieces, sub-pixel FFT at 4x, IoU ≥ 0.8, no difference patch of 2 scan px² once slivers are
  opened). Plates for the frame, rosettes and heading bands. Then 112 edit files (215,758 ops) brought the scan
  trace to the 2017 printing from the owner's photos.
- **Produced.**
  - `work/mushaf-typeset/book_build/book_small`, `book_2017`, `pack_2017` (README there, steps 1-13).
  - Edits in `book_build/edits_2017/`. The folder holds 141 entries, `glyphs.json` among them; I did not reconcile
    that with "112".
  - The 0.5 px refit and trim: about 33 MB on a phone (memory note `mushaf-size-study-2.md`).
  - `docs/mushaf-size-study.html`.
- **Evidence and how far to trust it.**
  - 632,710 pieces became 134,382 drawings. Checked unit by unit against each copy's own trace: median 1.4 px², worst
    word 33 px² (`docs/mushaf-typeset-plan.md:81-88`).
  - Prototype 2 passed blind proofreading: 46 "same", 2 for the rebuilt pages, 0 for the page fonts, on 24 places
    (`docs/mushaf-typeset-plan.md:65-69`).
  - The 2017 edits were read on the photos, but two independent reviews on 6 Nov found many faults that the author's
    checks had passed: the juz box broken on 475 pages, a dot moved, silent nuns made pale
    (`HANDOFF_MUSHAF_FONTS.md:588-590`).
  - So: good evidence that the format works; weak evidence that the drawing is right.
- **Why it stopped.** The owner's rule of 8 Nov, "do not use the scans", and the join faults (A7).
- **Root cause, as I judge it.** The geometry came from the scans of an earlier, processed printing. Ink was decided
  per traced piece, so a letter that touches another ink split. The photos were used only to edit after the fact,
  which gave two sources of truth.
- **Proved.**
  - A page as runs of shared glyphs is small and fast.
  - Whole-word reflow works.
  - A 0.5 scan px refit is invisible (the owner's blind test).
  - On the scans, common short words are copies of a few drawings, while long groups are mostly unique (97 % of word
    bytes are drawings used once, which I read as justification stretch: `docs/mushaf-typeset-plan.md:89-91`).
- **Reusable.**
  - The book format, packing, refit and plates.
  - The edits as a **catalogue of where the 2017 printing differs from the text data and the scans**: the 11:81 ring,
    relaid pages 354-356, waqf overrides, the 6,214 rosettes checked. These are content facts read from the photos.
  - The waqf data, `scripts/mushaf_waqf/`.
  - `bookrs` (Rust) for clustering, packing and checks.

### A5. A letter font cut from the print (29 Oct, Claude; measured, not built)
- **Method.** The once-used word drawings cut where the ink is one pen stroke thick: 429,765 letter parts, clustered
  by the strict test (`exp/letter_cut.py`, `exp/letters3.py`, `exp/peel.py`).
- **Evidence.** Saving 13.1 % of word bytes. Letters shared only their **heads (2-7 px)**; the stroke into the next
  letter is drawn for that neighbour (`docs/mushaf-typeset-plan.md:70-75, 113-122`). Measured on the scans.
- **Why it stopped.** The saving was small and cut edges would sit inside words.
- **Proved (on the scans).** A letter alphabet of this print must be **contextual**: letter-and-join glyphs per
  neighbour class. This bears directly on A18, whose joins are flat strokes between independently placed letters.
- **Reusable.** The finding, and `peel.py` as a method to re-run on photos.

### A6. A letter font with generated joins: the owner's proof of concept on 4 pages (30 Oct, Claude)
- **Method.** Letter parts clustered at 0.5 px. Each cluster drawn from a template, the **mean ink of its copies**.
  Joins as bands, top and bottom edges as splines (10 values, within 0.15 px). Parts with no template kept their own
  outline. Pages 3, 151, 333, 590 (`work/mushaf-typeset/book_build/letterfont/README.md`).
- **Evidence.**
  - Words came back within 0.35 scan px (median), 99 % under 1 px; at 1 px, 99 % within 1.23 px.
  - The pages looked the same at 300 %.
  - Saving 3.5 % at 0.5 px against 68 % for the refit (`docs/mushaf-size-study.html` §5).
  - Measured on the scans, in-sample, by outline distance.
- **Why it stopped.** It was judged on **size**, and the refit won.
- **Root cause.** Copies of a letter differ by about half a scan px, so templates covered only 37-41 % of parts.
- **Proved, and easily missed.** This is the only letter-based attempt that **kept likeness**, and it did so because
  it was a hybrid: shared templates where they fit within the bound, own outlines everywhere else, joins as fitted
  bands. Its templates were averages, which the owner refused later (11 Nov), so its drawings cannot be reused as they
  are.
- **Reusable.** The hybrid principle; band joins (two splines per join).

### A7. The whole book re-traced in Rust: `book_rt10` (6-8 Nov, Claude)
- **Method.**
  - A new tracer in Rust (`work/mushaf-typeset/book_build/rust/bookrs`, `retrace.rs`): inks by nearest flat core,
    one-ink vote, pale as fill plus band.
  - Then a transfer of `book_2017`'s decisions and about 25 repair passes (`twoink`, `oneink`, `redjoins`,
    `palehead`, `tails`, `bridges`...) and checks (`bookcheck`, `residuals`, `photocheck`, `inkdiff`, `unitdiff`).
  - Six builds.
- **Produced.** `book_build/book_rt10d` (sixth build), `pack_rt10`, `docs/mushaf-retrace-report.html`.
- **Evidence.** The sixth build **fails its own check**: 45 new photo-check notes at red/black joins
  (`HANDOFF_MUSHAF_FONTS.md:488-496`). The author's own record (§11.1-11.2, lines 538-594) lists:
  - 337 red heads drawn black;
  - black bites in grey, pale and red letters;
  - 973 of 1,341 light ras with a gap;
  - 52 pale letters with black heads;
  - regressions in places just called clean.
- **Why it stopped.** "do not use the scans. only use my pictures of the 2017 copy", then the owner took the work
  over: no reliable fix in 13 days for joins between inks, breaks, and letters in two colours.
- **Root cause.** The author's own guess (§11.3, line 598-601) is two sources of truth for every join: the re-trace
  and the photo-checked `book_2017`. I agree, and add that ink was a pixel property decided on the trace, not a
  property of the letter.
- **Proved.**
  - Repair passes on a trace converge only class by class, and each new class appears at joins.
  - Checks must be judged by their sensitivity, not their zero.
  - The lesson recorded in memory note `mushaf-retrace-in-rust.md` (its 2026-11-08 03:00 entry): every remaining
    difference needs a recorded class with evidence, enforced by a check.
- **Reusable.**
  - `bookrs`, fast (16 s against 40 min for one check): trace, cluster, render, `inkdiff`, `unitdiff`, `photosharp`,
    seams.
  - Aligning the photo on the ink both compared drawings share, not on one of them (§13, line 642).

### A8. The 36-page acceptance trial (8 Nov, Codex)
- **Method.** Photo pixels classified into inks, with descreening of grey. Exact-mask fonts, and guarded curve fitting
  for the regression cases. 36 pages, 81 source candidates, 60 diagnostic crops.
- **Produced.** `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/trial-36-v9/` (`review.html`,
  `regression/regression-results.json`); the inventory `recovered-d-evidence/trial-36-v1/sources.json`.
- **Evidence.** 16 photo regression cases pass; **zero complete pages accepted**
  (`MUSHAF_TRIAL_PROGRESS.md:551-562`). The last full visual review of the 60 crops was V5.
- **Why it stopped.** The owner narrowed the work to page 104. The error table (lines 584-599) reads like A7's:
  - black letters with pink or grey edges;
  - thin red and pale marks lost;
  - red and pale merged;
  - grey turned into black dots;
  - grey ribbon blotches.
- **Proved.** Classifying ink per pixel from photos meets the same join and colour faults as tracing the scans.
- **Reusable.**
  - The challenge-page list (2, 9, 34, 41, 90, 104, ...) and the held-out list (lines 619-625). Both have informed
    development, so neither is fresh.
  - The regression-first discipline.

### A9. Page 104 ink reconstruction, POC 1 (8 Nov, Codex)
- **Method.** Native-photo extraction. 133 word/sign fonts plus 45 furniture fonts. A cylindrical page model, with a
  lens model added, and flattening applied on the phone.
- **Produced.**
  - `.../mushaf-trial-safe/full-page-003/`, `rosette166-delivery-001/` and `flat-delivery-003/`, with
    `oneplus-results/reader-screen.png`.
  - The isolated app `com.tunisianprayertimes.mushaftrialpages`.
- **Evidence.** 28 native ink/hole probes pass and 196/196 frame samples are straight on both phones. The independent
  geometry gate **fails**: landmarks disagree by up to 0.0171 of the page against a 0.01 bound
  (`MUSHAF_TRIAL_PROGRESS.md:495-527`).
- **Why it stopped.** Superseded by POC 2, using a sharper photo.
- **Proved.** Delivery of vector fonts with flattening works on both phones. By that landmark measure, flattening from
  one photo is uncertain at the 1 % level, which on a 3000 px text block is tens of px. That is a different measure from A17's hidden-rosette
  test, so not directly comparable.
- **Reusable.** Its delivery tests and its synthetic known-camera geometry tests.

### A10. Page 104 ink reconstruction, POC 2 and the repair loop (8-9 Nov, Codex)
- **Method.**
  - A new master from the sharper `IMG20261108160815.jpg`.
  - Flat vector **coverage contours plus an exact partition into single-colour paint regions**, bound to a five-ink
    palette.
  - Then a regression-first repair loop whose numbered artifacts ran past 450 for this one page: red nun joins, pale
    ya joins, pale ra bodies, grey marks, diamond dots.
- **Produced.**
  - `.../mushaf-trial-safe/poc2-delivery-009/` (on both phones), working artwork `p104-dot-candidate-407`, geometry
    candidate `p104-border-warp-candidate-453`.
  - Ledger `p104-repair-ledger.json`.
  - Handoff `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/MUSHAF_PAGE104_POC_SUMMARY_2026-11-09.md`.
- **Evidence.**
  - Version 407 passes 337/337 source probes and 3,421/3,421 contour checks; 453 passes 3,409/3,421 contours and 24/28
    frame rules.
  - Seven ledger groups of visual findings stay open: tapers and lumpy junctions, stray flecks, seven damaged verse
    markers, border motif, margin medallions (summary lines 275-289).
  - Its likeness is the best measured: the unchanged ink170 beat the edition letter font on 9 of 10 words of line 11
    (A15).
  - The comparison is in-sample, with a 3 px tolerance, against the same photo the ink was refined on, so it favours
    tracing.
- **Why it stopped.** Paused by the owner, with open visual findings and failed geometry gates.
- **Root cause.** Likeness came from the photo's own ink. Cleanliness had to be repaired item by item, because the
  shapes did not know what they were.
- **Proved.** One coverage contour per component, with an internal paint partition, is a sound rendering model for
  mixed-ink words: no seams, no underprint. Repairing traced ink one source-backed regression at a time is slow: more
  than 450 numbered artifacts for one page, and seven groups of findings still open.
- **Reusable.** The coverage-plus-partition model; the regression-first ledger; the native renderer checks; the
  photographed border measurements (a 2D patch matcher written but never run on photos, summary lines 156-173).

### A11. Four existing fonts compared (8 Nov, Codex)
- **Method.** All 124 words of page 104 shaped by HarfBuzz in KFGQPC Qaloun V3, Amiri Quran, DigitalKhatt Madina and
  Old Madina (`.../mushaf-trial-safe/letter-workbench-003/viewer/index.html`).
- **Evidence.** A coverage table (`PLAN_MUSHAF_2017.md:82-93`): missing glyphs on the page 1, 1, 12 and 12 words. Visual
  differences in all fonts. "No font has been selected as an exact match."
- **Proved.** No existing font is this print.
- **Reusable.** The HarfBuzz shaping harness; DigitalKhatt as an architectural reference for justification.

### A12. KFGQPC adaptation (8 Nov, Codex)
- **Method.** KFGQPC outlines redrawn toward the photo, one form at a time (final kaf, damma, small alif, sad,
  lam-alif). All 124 words shown.
- **Produced.** `.../mushaf-trial-safe/kfg-font-010/`, `kfg-full-page-002/viewer/index.html`, the phone app
  `com.tunisianprayertimes.mushaftrialletters`.
- **Evidence.** All 124 words screened: **85 with specific unfinished issues**, plus global differences in
  proportions, weight and mark spacing. "The later full-page comparison shows the ink-piece reconstruction currently
  wins on likeness" (`MUSHAF_TRIAL_PROGRESS.md:317-332`).
- **Proved.** Adapting a generic font one form at a time does not converge on this print.

### A13. Controlled two-line letter-font trial (8 Nov, Codex)
- **Method.** Six contextual forms and four OpenType alternates fitted on line 5, reused on line 4.
- **Evidence.** **The visual gate fails**: interword overlaps (197 and 14 px), a jeem/fatha collision, a broad-yeh word
  497 units wide against a 437-unit slot, inherited forms visibly different. "has not beaten the ink-piece
  reconstruction's likeness" (`MUSHAF_TRIAL_PROGRESS.md:302-315`).
- **Proved.**
  - Contextual alternates are technically fine.
  - Widths and marks are coupled to the print's layout, so a font with natural advances cannot reproduce fixed lines.
- **Reusable.** Its preserved failures.

### A14. Second letter-font attempt (8 Nov, Codex)
- **Method.** Sixteen direct forms refined, with stroke weights measured from the photo; two print-specific marks
  (`.../mushaf-trial-safe/kfg-refine-proof-008/index.html`).
- **Evidence.** 243 engineering assertions pass. "overall superiority to the ink-piece reconstruction has not been
  demonstrated" (`MUSHAF_TRIAL_PROGRESS.md:288-300`).
- **Proved.** Engineering checks pass long before likeness does.

### A15. Edition-specific letter font (9 Nov, Codex)
- **Method.**
  - Semantic Bézier masters authored by hand and fitted to the photo, placed explicitly per word, with an edition
    layer for printed differences.
  - 401 masters and 897 components for 88 words: close to authoring each word.
- **Produced.** `.../mushaf-trial-safe/edition-font-128/edition.ttf`, `edition-proof-026/index.html`,
  `edition-verification-037/verification.json` (9,594 assertions, accepted = false).
- **Evidence** (`MUSHAF_WORK_SUMMARY_2026-11-09.md:15, 173-188`):
  - on line 11, isolated words, the ink reconstruction has lower contour error on 9 of 10 words; on line 10, 5 of 9;
  - the metric counts mismatches beyond 3 source px and drops components under 10 px;
  - both methods were refined on that photo, so the comparison is in-sample.
- **Why it stopped.** Paused by the owner, with 36 words left.
- **Root cause.** Even near-per-word authored masters differ from the occurrence more than the trace does. The metric
  also measures likeness to the photo, wear and blur included, which the owner wants removed. Part of the trace's win
  is therefore likeness to things that should not be drawn.
- **Proved.** On likeness to the photo, traced ink beats even edition-specific letter forms. Explicit ownership (which
  ink belongs to which word and letter), an edition presentation layer and source-validated landmarks are worth
  having.
- **Reusable.** The edition layer for printed differences, and the source-ownership masks for overlapping words.

### A16. Page 578 raster restoration (10 Nov, probably opencode)
- **Method.**
  - A 3-D page model (flat on the left, curved toward the spine), refined until the frame lines are straight.
  - The right border mirrored from the left.
  - Tonal clean-up (version 2), then "ink" mode (version 3): watershed regions classified black, grey or paper, and a
    separate red and pink pass.
- **Produced.** `C:/Users/barou/Documents/Default Project/`: `mushaf-page-578-photographic.png` (v1),
  `mushaf-page-578-restored.png` (v2), `mushaf-restore-tools-v3-ink-wip/` (v3, with `verify.mjs` and `pinkcheck.mjs`),
  and the handoff named above.
- **Evidence.**
  - v1, a flattened, gently cleaned photo: the owner wrote "The result is amazing. Improve the visual quality now."
    (handoff line 60).
  - v2: seven complaints, starting with white or grey traces in black letters and ending with "Every letter should
    have perfect inking" (lines 31-38).
  - v3 is not shown to the owner. Its own check finds 51 spurious black clusters (filled counters of sukun and damma),
    44 missing clusters, red letters broken where they join black, and title-panel frames erased (lines 270-364).
- **Why it stopped.** Paused by the owner, with known defects. A raster cannot zoom like text.
- **Root cause.** As in A8 and A10: ink by pixel regions, and repairs by rule. It is also not vector, so it can never
  meet the goal.
- **Proved.**
  - The owner likes a faithful flattened photo (v1).
  - Frame lines straighten to about 0.5 px with a 3-D model, and the frame proportion is stable to focal-length
    guesses: W/H 0.6275-0.6292 (line 414).
  - The covered right border is the left one mirrored (correlation 0.64-0.91, lines 415-419).
  - A check with the wrong filter (`peak > 0.7`) hid every plain black counter (lines 268, 439).
- **Reusable.**
  - The 3-D flattening idea for curved pages.
  - The mirrored-border evidence.
  - **`verify.mjs`'s blob-level categories**: lost and added marks, counters closed and opened, strokes joined and
    broken, spurious and missing clusters. This is the right shape for a page test (section 5).

### A17. Vector outlines drawn from the photos, with a learned alphabet (10-12 Nov, Claude)
- **Method** (`HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md` §2; memory note `mushaf-vector-poc.md`):
  - photo to flat page from the printed frame;
  - **blind blur kernel per 320 px from the two-level nature of print, and a deconvolution constrained to stay between
    paper and ink**;
  - one ink decision per stroke centre line;
  - outlines by noise-aware splines;
  - an alphabet from 80 pages (375 lines), each drawing ONE sharpest clean copy vouched for by others;
  - drawn geometry for dots, round dots, rosettes and the eighth marker;
  - marks named by the text;
  - ruling from joins, rosettes and letters;
  - writing "never worse than the trace": a learned drawing (as is, or bent up to 4 px) where the photo agrees, the
    shape's own trace otherwise.
- **Produced.** `E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/` (the 03:55 state, 21 GB, viewer
  `MUSHAF_VECTOR_POC.html`), and the C: copy `mushaf-vector-poc-backup-2026-11-12/` with later changes.
- **Evidence.**
  - Synthetic test with a known answer (`MUSHAF_VECTOR_POC_2026-11-10.md:86-93`): the blind recovery's edge error is
    0.16 px mean, 0.50 px at the 95th percentile and 0.75 px at the 99th, against 0.32 / 1.00 / 1.75 for a threshold.
    5 of 6 small openings were kept. This is the best-founded geometric number in the history. Its weakness: the
    "truth" is a sharp zone of a photo.
  - Ink: 51 % written as learned, 28 % learned and bent, 15 % own trace, 5 % joins.
  - Hidden rosettes predicted 2.83 px typical, 6.28 px at the 95th percentile, 10.26 worst, measured the right way
    (`MUSHAF_VECTOR_POC_CONTINUATION_2026-11-12.md:59-66`).
  - "Twice the zeros were there and the page was wrong" (handoff line 113).
- **Why it stopped.**
  - The owner's points: the baseline at line ends, smoothness, colour mixing.
  - Then the owner's question about a grey tanwin stroke on page 578 line 1 that the pipeline had cut in half and no
    check had seen (`MUSHAF_VECTOR_POC_CONTINUATION_2026-11-12.md:177-179`). Hence text-first.
- **Root cause.** Geometry and identity both came from the photo, and the text only checked afterwards. Ink was still
  decided from pixels, per stroke. The 15 % own trace was rough on soft photos.
- **Proved.**
  - Blur recovery works on these photos.
  - Strong-light retakes are much sharper: page 301 measures 0.7-1.0 px against 1.3-2.7 for the 31 Oct close-ups.
  - Letters are better baseline readings than joins alone.
  - The print's copies of a shape vary by about 3 % in size and a few px in tails, per shape (memory note
    `mushaf-vector-poc.md`, sixth round, on photos).
  - Learned drawings plus bending can carry about 80 % of the ink.
- **Reusable (much).**
  - `src/page.py`, `label.py`, `vectorize.py`, `trace.py` (deblur, inks, outlines).
  - `rule.py` (sheet ruling, landmarks, hidden-rosette and hidden-end tests).
  - `dots.py`, `rosette.py`, `wheel.py` (drawn geometry).
  - `inventory.py` (marks named by the text).
  - `photocheck.py` and `dev/edge_overlay.py`.
  - `census.py`, `manifest.py`, the harvest of 80 pages, and the Rust kernels from the speed work
    (`MUSHAF_VECTOR_POC_PERFORMANCE_RESULTS_2026-11-12.md`; `mushaf-vector-poc-backup-2026-11-12/rust`).

### A18. Text-first (12 Nov 21:00 to now, Claude)
- **Method.**
  - Marks written from the text with masters fitted to the photo (milestone 1).
  - Letter bodies typed per line by dynamic programming over the text's letter forms: masters on the ruled baseline by
    their join ports, dy within ±4 px, heights 0.88-1.12, a stretch for kaf forms, flat joins between ports
    (milestone 2).
  - Inks by the appendix's rules (`MUSHAF_BOOK_RULES_2026-11-13.md`).
  - Missing forms learned from the five pages' own copies.
  - Drawings thinned to the measured stem width (8.9 page px).
  - Code: `mushaf-vector-poc-backup-2026-11-12/src/textfirst_*.py`, `thin.py`.
- **Produced.** `review/2026-11-12e` (marks), `review/2026-11-12f` and `review/2026-11-13-*` (bodies; latest
  `2026-11-13-stretch11`).
- **Evidence.**
  - **Marks:** 3,755 strokes asked for by the text; 2 fail; 4 kinds of planted defect all caught; 929 of 929 dots in
    their letter's ink (`MUSHAF_BOOK_RULES_2026-11-13.md:70-72`). Strong evidence, because the test is defined by the
    text and was itself tested.
  - **Inks by the appendix's rules:** no difference on marks except one photo misreading, which the owner settled.
    Letters: 48 differences, mostly the measure misreading misplaced bodies.
  - **Bodies:** 187 of about 2,546 fail the per-letter test, with each drawing's own source spot left out; 92.6 % agree
    at ≥ 0.8. In-sample and lenient, as both reviews say.
  - **What I found** (Appendix A):
    - The test attributes photo ink to the nearest typed body or join. Photo ink nearer to a neighbour, a join, or
      more than 12 px from every body counts against no letter (`src/textfirst_bodies.py:798-860`).
    - In the latest run, the initial ain of «عَلَيْكُمُ» on page 394
      line 1 is drawn **without its head**. Drawing #77 is only the lower stroke, and the process's own overlay paints
      the photo's ain head red, meaning uncovered. That ain scores **0.987** and passes
      (`poc-review-2026-11-13/evidence/p394_ain_zoom.png`).
    - This is the picture the work made to show the kaf fix
      (`review/2026-11-13-stretch11/kaf_hamza_before_after_p394.jpg`), and the doc does not mention the ain.
    - Over the process's own 73 line overlays, I count **281 blobs of uncovered photo ink of at least 400 page px²**
      (about 0.8 mm²), on 70 of 73 lines; 62 of them are at least 1,000 px².
    - I looked at 8. Two are eighth-marker wheels, known not drawn yet. Six are letter-level errors visible at 1x:
      kafs set 20-30 px off their print, a red word typed off its place, a word whose kaf and ya pass at 0.86 and 0.88
      while the photo's word lies uncovered (`evidence/blobs4.png`, `evidence/blobs4b.png`).
    - My count is rough and includes artefacts of my zone estimate (a frame rule on page 578 line 15, for one). It
      supports one conclusion: the per-letter number cannot stand for a page's quality.
  - **Placement:** 41 % of joined letters sit at the ±4 px bound; 79 % of dy's variance is explained by the drawing
    (`scratchpad/followup_common.md`). In the latest report I count 725 of 2,546 bodies at |dy| = 4.
  - **Weight:** the masters were 0.6-1.1 px too far out on each side, now thinned. Eroding a tapered stroke pulls its
    tips back: the fatha was 10.9 px short after thinning, now lengthened (`MUSHAF_VECTOR_POC_CONTINUATION_2026-11-12.md:503-518, 610-612`).
  - An earlier 4x crop of page 104 line 14, before the thinning, shows the typed grey nun with a different arm and a
    notch at its join with the black mim (`evidence/p104_man_photo.jpg` against `p104_man_render.jpg`).
- **Where it stands.**
  - Five pages, all written from the 11 Nov strong-light retakes, the best photos of the book. The rest of the book has
    the 31 Oct close-ups: softer, and 289 of 603 at 12 MP.
  - The first new page, page 43, failed at intake because a thumb covered a frame corner
    (`MUSHAF_VECTOR_POC_CONTINUATION_2026-11-12.md:403-409`).
- **Root cause of the remaining failures, as I judge it.** The geometry of a hand-set, justified print is decided by a
  fixed alphabet placed with a few discrete freedoms, and its joins are synthesized as flat strokes between ports. A5
  measured that the print draws each join for its neighbour, on the scans. A6 and the 2,151-copy measurement measured
  that a single drawing per word misses copies by 1-4 page px. So a visible error floor is expected, and the test,
  which attributes ink by proximity, hides part of it.
- **Proved.**
  - Text-first is right for what is on the page and in which ink. Marks from masters fitted locally pass almost
    perfectly.
  - The book's appendix predicts the inks.
  - Kashida behaves as the work found: the first kaf stretches its base; the middle kaf in
    «ـكم» stretches base and bar as a gentle ramp; the final kaf
    never stretches.
  - Stroke width does not vary between lines; ink density does.
- **Reusable.**
  - The text inventory and ink rules (`textfirst_inks.py`), the marks stage (`textfirst_marks.py`, with lengthened
    marks), and the census and alphabet worklist.
  - The DP typing, as an initializer and aligner.
  - The kashida knowledge and the stem-width measurement.
  - The join-ink rule: a join takes the ink of the letter it leaves, 37 of 39.

---

## 4. Cross-cutting findings

### 4.1 Failure modes that recur

| Failure mode | Where it appeared | What it tells |
|---|---|---|
| **Joins between inks**: a letter in two inks, black bites, red heads drawn black, threads of paper at joins | A4, A7 (337 red heads; "circles"), A8, A10 (red nun joins, pale ya joins), A16 (red letters broken at black joins), A17 (waw with pale head) | Every approach that decides ink from pixels fails here. The print's change of ink is a property of **letters** (a join takes the ink of the letter it leaves: `MUSHAF_BOOK_RULES_2026-11-13.md:74-79`), and only the text knows letters. |
| **Letter fonts losing on likeness** | A2, A6 (on size; it kept likeness only as a hybrid), A11-A15 (ink wins 9/10 on line 11, 5/9 on line 10), A18 (a different hand at 4x) | A fixed alphabet does not reach occurrence likeness. Caveat: the comparisons are in-sample and against the photo's own ink, wear and blur included, so they favour tracing. |
| **Checks passing while pages fail** | A4 (two reviews on 6 Nov), A7 (`bookcheck` PASS, then 12x looks found new classes), A10 ("the user correctly challenged the earlier visual verification"), A16 (`peak > 0.7` hid counters), A17 ("twice the zeros"), A18 (headless ain at 0.987; 281 uncovered blobs) | Every check so far measured what it was built for and missed the next class. Attribution by proximity, tolerance bands, minimum blob sizes and filters each hid real faults. **A check is trustworthy only after it has been shown to fail on planted defects of the classes that matter.** |
| **In-sample evaluation** | A10 and A15 (both refined on the same photo), A14 ("both lines were used for refinement"), A8 (held-out pages "have informed development"), A18 (the five pages give the masters and the test) | No attempt was ever judged on material it had not seen. |
| **Rectification at the edges** | A9 (geometry gate fails), A16 (hand-typed start points per photo), A17 (line ends 9-17 px off; hidden ends up to 10.8 px), A18 (page 43 thumb; dy at its bounds) | Flattening from one photo is good in the middle and weak at line ends, the spine and covered corners. Landmarks the owner confirmed with the book in hand helped (A17's «إلى» and «كلا» answers). |
| **Repairs class by class, going in circles** | A7 (25 passes), A10 (450+ numbered artifacts on one page), A16 (rules on rules), A18 (a new drawing for each failing class on the same five pages) | When the representation is wrong, every fix is local, and the next class appears at the next join or the next page. |
| **Wear, blur and show-through copied** | A16 v2 (grey traces), A17 (soft-zone rounding, grey show-through as marks), A10 (flecks) | Traces reproduce the photo. Cleanliness needs knowledge of the shape (a master, a topology, a smoothing prior), which only a semantic layer gives. |
| **Weight and tips** | A17 (grey letter by name 14 px against 8), A18 (masters 15-25 % bolder; tips shortened by thinning) | Weight must be normalized on a width model (centre line plus half-width), never by eroding outlines. |

### 4.2 Established, and only believed

**Established**, meaning measured more than once or checked by the owner; my confidence varies and is given:

- The owner's thresholds (switching in place): 0.5 scan px (≈1 page px) invisible at 4x; 1 scan px (≈2 page px)
  visible (owner's blind test). High confidence for switching; **unknown for side by side**.
- Traced ink beats letter fonts on likeness to the photo (A12, A13, A15). Medium-high: consistent but in-sample, with a
  trace-friendly metric.
- Pixel-decided ink fails at joins (A4, A7, A8, A10, A16, A17). High.
- The book's appendix rules predict the inks: 929/929 dots; marks agree except one photo misreading. High, on five
  pages.
- Marks written from the text with locally fitted masters pass: 2 of 3,755 fail, planted defects caught. High, on five
  pages.
- Blind blur recovery halves the edge error on a synthetic test (A17). Medium: one test, built from the photo itself.
- Stroke width does not vary between lines (+3 %, within the noise); ink density does (owner's tilt test). Medium-high.
- The masters' tracer sat 0.6-1.1 px too far out on each side (A18, at 8x on alifs). Medium-high.
- Strong light gives much sharper photos than megapixels do (A17: page 301 at 0.7-1.0 px). Medium.
- The per-letter 0.8 test passes letters with missing parts (my ain example; Fable's arithmetic). High for the example
  I checked.

**Only believed:**

- The print was typeset by a calligraphic engine reusing drawings (A4). The evidence is scan-based, from samples, with
  no publisher confirmation. A17 saw about 3 % size variants per shape on photos.
- Joins are drawn per neighbour (contextual): A5, on the scans.
- A fixed alphabet cannot reach "invisible at 4x" (both reviews). Plausible, and supported by the 2,151-copy
  measurement in scan px, but never measured on held-out photos against a side-by-side threshold.
- A stiff per-group warp closes most of the gap (Fable). Untested, although A17's "bent" drawings (28 % of ink,
  bend ≤ 4 px) are partial evidence that bounded bending of masters is often enough.
- The census's 47 pages hold every form (A17/A18). Text-based only: it says nothing about visual variants.
- The photos suffice everywhere. Unknown: soft zones, 12 MP pages, the spine, thumbs.
- The red and black plates are misregistered (Fable). Unmeasured hypothesis.

### 4.3 My synthesis: one authority per property

The attempts that went in circles had two sources of truth for one property. The ones that worked had one:

| Property | Its authority | Who broke this |
|---|---|---|
| What is on the page: letters, marks, waqf, rosette numbers | the text data, plus a recorded, owner-checked **edition layer** where this printing differs (A4's catalogue, A15's annotations) | A17 (photo shapes named afterwards) |
| Which ink each letter and mark is in | the appendix rules (`MUSHAF_BOOK_RULES_2026-11-13.md`), with the photo only checking | A4, A7, A8, A10, A16, A17 (ink from pixels) |
| Where each thing is, and its shape | the photo, through **one** observation model (flattening plus blur recovery), within τ | A18 (alphabet decides geometry); A7 (scan trace and photo edits both decide) |
| How clean it is: edge quality, weight, dot shapes, tips | the owner's normalization policy, carried by masters, drawn geometry and a width model | A10, A16, A17 (photo decides edges, so wear is copied) |

### 4.4 The owner's requirements, quoted from the sources

Quoted verbatim from the files named. A few are the documents' records of the owner's choice rather than the owner's
own sentence; those are marked "as recorded".

**The goal and the standard**
- 27 Oct: "the perfect solution is a font solution", one "that looks exactly like the original mushaf"
  (`HANDOFF_MUSHAF_FONTS.md:58`).
- 30 Oct: "the important factor is that the words stay similar to a human eye" (`HANDOFF_MUSHAF_FONTS.md:61`).
- 31 Oct: "the app should ship the 2017 mushaf", "i am ok with recoloring" (`HANDOFF_MUSHAF_FONTS.md:64-65`).
- 8 Nov, as recorded: "a page is right when no difference from the photo can be seen at 4x zoom on the phone"; "the
  page is not accepted until a retake settles every undecided place" (`HANDOFF_MUSHAF_FONTS.md:153-154, 179-180`;
  memory note `mushaf-page-right-definition.md`).
- 11 Nov: "build a complete alphabet and build a larger POC. there has to be No remaining issues for the POC to be
  considered done" (`HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md:17`).
- 12 Nov, as recorded: "you will type the verse from the alphabet, and when you type you will respect a baseline."
  (`HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md:27`).
- 12 Nov: "i believe this is the right direction so continue with this new process until you finish the book"; "a
  kasra that is one millimiter shorter is no problem at all" (`MUSHAF_TEXT_FIRST_PLAN_2026-11-12.md:3`).
- Large text: "No word is ever cut." (`docs/mushaf-typeset-plan.md:19`, the rule of the owner's request of 27 Oct).

**The sources**
- 8 Nov: "do not use the scans. only use my pictures of the 2017 copy." (`HANDOFF_MUSHAF_FONTS.md:67`).
- 13 Nov: "never use the scanned version, it is heavily processed" (memory note `never-use-the-scans.md`).
- 13 Nov: "if you need pictures that target specific locations like a few words or a line, say so; this should not
  turn into retaking the whole book; it should be aimed at clarifying doubt about specific cases to improve the
  automatic process." (memory note `mushaf-targeted-photos.md`).
- 29 Oct: "dont hesitate to ask for pictures from my mushaf when needed" (memory note `owner-mushaf-2017.md`).
- "the show through is ink from the next page, do not reproduce this" (memory note `mushaf-photo-show-through.md`).
- The book's appendix (`MUSHAF_BOOK_RULES_2026-11-13.md:13-17`):
  - grey: «لكلّ ما لا يلفظ به»;
  - red: «الغنّة والقلقلة»;
  - pale: «أحكام مختلفة».

**How symbols are drawn** (memory notes `mushaf-solid-smooth-symbols.md` and `mushaf-know-what-you-draw.md`)
- "this is the mistake that i warned you against earlier, that a single symbole should have one single smooth sold
  color and no marks".
- "the original photo also has the page bending because the book is old but we should not reproduce this in our book.
  we should not reproduce imperfections and damage".
- "for the alphabet learning, use the sharpest pictures, dont average because averaging means taking in damaged ink
  and blurry pictures".
- 13 Nov: "i am leaning towards the calligrapher's plate without the press's variations."
- "shouldn't the process know what it is drawing, isnt this the only way that can fix most classes of mistakes ...".
- "there are two cases for dots, the normal 27 arabic letters should have diamonds, and there are cases for the quranic
  calligraphy that use round dots."

**How the work is done**
- "add a tone of doubt for your decisions ..."; "even what you measured should have a tone of doubt" (memory note
  `doubt-in-my-findings.md`).
- "show me the rotation first before proceeding"; "i am stopping the task, rotate the pictures, get validation from me
  before continuing" (memory note `owner-validates-before-long-runs.md`).
- "should be no python unless there is no other way because python is very slow" (memory note `never-use-python.md`).
- In the POCs: "an opinion and never an instruction", "you are the owner, the decision is yours"
  (`HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md:28-29`); "there is no constrains on what we should do, we can rewrite the
  whole pipeline if needed, you are the owner" (`MUSHAF_TEXT_FIRST_PLAN_2026-11-12.md:3`).
- Codex record: "Every defect must have a preserved failing regression before its correction." (described as the
  user's requirement, `MUSHAF_WORK_SUMMARY_2026-11-09.md:24`).
- Generative tools: "ai enhancer can be used if they match 100% the book page" (memory note `mushaf-page-assets.md`).
  The 578 work records "Never use a generative image model." as a user rule (`MUSHAF_PAGE578_HANDOFF_2026-11-10.md:18`).

**Conflicts among these requirements** (the owner should settle them; section 7):
1. **"No difference from the photo at 4x" against the normalizations.** One even weight, no wear, no bend, smooth solid
   symbols, diamond dots where the photo shows a blob: all of these are intended differences from the photo. Literal
   identity with the photo is therefore impossible by the owner's own rules. What is needed is a written list of
   allowed differences (Astra makes the same point).
2. **Tolerance.** The owner allows "a kasra one millimeter shorter" (22 page px), while the blind test saw 1 scan px
   (about 2 page px) at 4x. Perhaps the owner judges marks' lengths loosely and outlines strictly; nobody has asked.
3. **The baseline.** "respect a baseline" against the owner's own observation that the baseline "varies sometimes by
   one millimeter" (`HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md:298`) and the deliberately lowered or stacked words.
4. **"Type the verse from the alphabet"** against the evidence that alphabet geometry loses on likeness (A11-A15, A18),
   and against the 4x rule if τ is tight.
5. **"Similar to a human eye" (30 Oct) against "no difference at 4x" (8 Nov).** The later one presumably governs, but
   the 30 Oct remark was the owner's look at one shared «الله» against four copies, in a
   study where one shared drawing missed its copies by up to 2.27 scan px, and the owner judged them similar.
6. **Process rules differ by agent.** Codex worked under "no Python", "no subagents" and regression-first. The Claude
   POCs worked under "zero constraints", with subagents allowed since 13 Nov. The standing rule remains "no Python
   unless no other way".
7. **Photos.** "full page plus a close-up" retakes (`HANDOFF_MUSHAF_FONTS.md:212`) against the 13 Nov rule: targeted
   retakes only.

---

## 5. The right solution, as I judge it

### 5.1 The architecture

Five layers. Each property has one authority (4.3).

**Layer 1: the page's content (text-first, from A18).**
- From the text data: lines, words, letters and their joined forms, marks.
- Plus an **edition layer**: every place where the 2017 printing differs from the text data, recorded with photo
  evidence and the owner's answer. A4's edits catalogue is the starting point; A15 shows the record format.
- Inks by the appendix's rules, including the join rule (a join takes the ink of the letter it leaves).
- Output: for each line, an ordered list of connected groups, each with its letters, the inks along it, and its
  marks.

**Layer 2: the observation model (from A16 and A17).**
- Page flattening from the frame, with a 3-D curve toward the spine (A16).
- The sheet ruling with letters as readings, plus owner landmarks (A17).
- A covered corner rebuilt from the three seen ones and the straight edges: the open item from page 43.
- A per-region blur kernel and the constrained deconvolution (A17), giving the photo's ink at sub-pixel edges, with
  chroma read at its own lower resolution.
- One model for the whole page. Every comparison goes through it, and no comparison deforms the photo toward a
  candidate.

**Layer 3: geometry per connected group (new; it combines A17's engine with A18's typing).**
- **Initialize** with A18's DP: identity, letter positions, stretch, after Astra's port audit.
- **Candidate a: master composite**, the sharpest clean copies, with a per-group vertical offset, a stretch parameter
  (A18's ramp), and a stiff, bounded smooth warp fitted to the recovered ink.
  - The warp is evaluated on the stroke centre line, and each outline point moves with its centre-line point (Fable,
    round 2), so it cannot change weight or follow ink spread.
  - Starting guard-rails, to be tested: knots 2-4 stroke widths apart, displacement capped at about a quarter of a
    stroke width (Astra) to 3 px (Fable), strain within about 2 %.
  - A group's letters move together.
- **Candidate b: cleaned occurrence outline.** The recovered ink of this group, traced with noise-aware splines (A17),
  then cleaned by what the text and masters know:
  - counters and openings as the letters have them (holes the letters lack are closed; real counters kept);
  - stroke widths set to the book weight on a centre-line model, so tips keep their length;
  - dots and round dots replaced by the drawn forms;
  - local spots of wear replaced by the master's edge where the master fits there.
- **Choose the cleanest candidate that passes τ**, judged against the recovered ink: two-way contour distance at the
  95th percentile ≤ τ, maximum ≤ 2τ, and no blob-level difference (5.1, layer 5).
- A candidate-b outline that passes every automatic check is accepted like any other. It is not a person per
  occurrence, a fair worry of Fable's round 2. Only groups that fail a check, or lie where the photo cannot resolve
  them, go to the owner's queue, in batches. A candidate-b outline is promoted to a master once a second, independent
  copy agrees with it.
- The joins are the print's own in both candidates: from the group master, or from the occurrence. No join is
  synthesized between independently placed letters.

**Layer 4: ink inside the group (from A10 and A18).**
- One coverage outline per group, cut into ink regions **at the letter boundaries Layer 1 gives**: the cut lies
  across the stroke at the master's port, or at the join entry for candidate b.
- So each letter has one ink by construction, and no pixel colour decides an ink.
- The photo's chroma only checks where the colour changes, within about 2 px, since chroma has half resolution
  (A17).
- Rendered as A10 does it: a partition with no underprint. A lighter region may tuck 0.5 px under a darker one along
  the internal cut only, to avoid seams in Android's per-glyph drawing (A4 found seams; to be checked on the phone).

**Layer 5: delivery and acceptance (from A3, A4, A16, A17).**
- The book format of A3/A4: fonts, page runs, plates, drawn rosettes and wheels. Identical drawings shared by A4's
  strict test, then the 0.5 px refit.
- **Page acceptance** by tests with proven sensitivity (experiment E1):
  - **blob level**: uncovered or extra ink components, counters opened or closed, strokes joined or broken;
    `verify.mjs`'s categories (A16) without attribution;
  - **contour level**: P95 and maximum per group;
  - **semantic**: the inventory of the text, inks and dots;
  - then the owner's 4x look on a sample of pages, plus every page that has a queued exception.

**τ is the dial.**
- If the owner's side-by-side τ is about 2-3 page px, candidate a will pass for most groups (A17 already wrote about
  80 % of the ink from learned drawings with bends up to 4 px). The book is then mostly masters.
- If τ is about 1 page px, candidate b will dominate, and the book becomes an attempt-4-style ink book rebuilt from
  the photos, but clean and with semantic ink.
- The code is the same either way.

### 5.2 Why this, and not the alternatives

- **Not the current direction alone (A18 as the final geometry).** A fixed alphabet with synthesized joins contradicts
  two measurements: A5's contextual joins and the 0.7-2.3 scan px spread of copies around one shared drawing. Its test
  hides part of the gap. Continuing to add drawings on the same five pages is the pattern of A7 and A10.
- **Not tracing alone (A4, A10, A17 without semantics).** Its failures (joins between inks, wear, two inks in a letter)
  are exactly what Layers 1 and 4 remove by construction.
- **Not a font proper (A11-A15).** Lost on likeness five times. The app does not need a Unicode font: a page as runs of
  shared drawings already reflows whole words (A3/A4).
- **Not a raster (A16).** It cannot zoom like text. Its flattening and its checks are worth keeping.
- **A6 already showed the hybrid principle** (shared templates where they fit, own outlines elsewhere, fitted joins)
  keeping likeness within 1 scan px for 99 % of words. Its templates were averages, which this architecture replaces
  with the sharpest copy plus a bounded warp.

### 5.3 What to reuse, from where

| Component | From | State |
|---|---|---|
| Text inventory, edition layer, ink rules, marks from masters, census | A18 (`textfirst_marks.py`, `textfirst_inks.py`, `census.py`), A4 (edits catalogue), A15 (annotation records) | working on five pages |
| DP typing as initializer, kashida ramp, stem-width measurement | A18 (`textfirst_bodies.py`) | working; ports to audit |
| Flattening, ruling, landmarks, hidden-end tests | A17 (`page.py`, `rule.py`), A16 (3-D curve, mirrored border) | working on retakes; covered corner open |
| Blur recovery, outlines | A17 (`label.py`, `vectorize.py`, `trace.py`; Rust kernels) | tested on one synthetic case |
| Drawn geometry: dots, round dot, rosettes, wheels | A17 (`dots.py`, `rosette.py`, `wheel.py`) | working |
| Masters (sharpest copy, vouched) and bending | A17 (`alphabet.py`), A18 (`textfirst_learn_pages.py`) | to re-vet: some were cut between unstable neighbours |
| Coverage plus paint partition | A10 (`scripts/mushaf_2017/src/scene.rs`) | working on page 104 |
| Blob-level page checks | A16 (`verify.mjs` categories), A17 (`photocheck.py`, `edge_overlay.py`), A7 (`bookrs residuals`, `unitdiff`) | to rebuild against the recovered photo |
| Book format, pack, refit, plates, reader, reflow | A3, A4 (`book_build`, app code, committed) | working |
| Fast raster and vector tools | A7 (`bookrs`, Rust) | working |

### 5.4 Where I disagree

**With Fable (round 1; round 2 in `fable_r2b.md` corrects some of it).**
- "Photograph the whole book now, twice per page": against the owner's rule of 13 Nov. Fable withdrew it in round 2,
  together with "RAW on a stand". Two photos already exist for some pages: the five pages have the 31 Oct close-up and
  the 11 Nov retake, and page 104 has four.
- Round 2's warp design is the one I would use. The field is evaluated on the stroke centre line and each outline point
  moves with its centre-line point, so width, terminals and ink spread cannot change. That is the width model I ask for
  in Layer 3.
- Round 2's decisive experiment (one page, two photos: a photo-to-photo floor F, copies C, masters R, the owner's
  visibility T from 120 blind crops) is close to my E2 and E5. I add the cleaned-occurrence arm, because every
  head-to-head so far went to traced geometry.
- Round 2 rejects occurrence outlines as an escape hatch because "this cannot mean a person per occurrence". Agreed for
  hand-made outlines. Candidate b here is automatic and checked like a master; only failures reach the owner.
- Round 2 drops the per-line baseline curve, on the strength of the 79 % / 5 % split. I agree for now, with Astra's
  caution that "line" explaining 5 % does not exclude an error that varies along x within a line. A17's measured line
  ends were 9-17 px off, so keep the line-end test.
- "after that, the limit is the quality of the photos": overconfident. A4, A7, A10 and A17 show the hard parts are ink
  at joins and cleanliness, which are not photo limits.
- "control points about two stroke widths apart ... the masters' weight survives": Astra is right that smoothness and
  area do not preserve weight. Weight must be held by a width model.
- The copy-to-copy test is useful, but the project already has a strong answer from A4/A6 on the scans and A17 on
  photos: short units repeat as a few drawings, long groups do not. Re-measuring it on photos (E5) is cheap. It is not
  the go/no-go: τ is.

**With Astra (rounds 1 and 2).**
- "estimate a canonical contour jointly from aligned, reliable copies": conflicts with the owner's "dont average". I
  keep the owner's rule: one sharpest clean copy, the others only vouch, and the warp adapts it to each occurrence.
- The 22,500-failing-letters extrapolation counts the wrong unit. The owner judges pages, and the per-letter score
  both misses errors (the ain) and flags harmless ones. Count owner-visible differences per page (E4).
- I agree with its order of work (ports, then placement, then warp, then occurrence outlines). I would run the
  occurrence-outline arm in parallel, not last, because the history says it is the arm most likely to reach
  likeness.

**With both reviews.**
- They saw only attempt 18. They did not know that letter fonts lost five times on likeness (A11-A15), that the
  owner's threshold came from a switching test, that A17 already bent masters (28 % of ink), or that A6 kept likeness as
  a hybrid. These facts move the recommendation from "add a warp stage to text-first" to "make the group the unit and
  let τ decide between master and occurrence".
- Both call the evaluation lenient. It is worse than lenient: attribution by proximity makes it **blind to omitted
  parts** (the headless ain at 0.987).

**With the current direction (A18).**
- Stop growing the alphabet on the five pages until E1 and E2 are done: its KPI is unreliable, and new drawings cut
  "between typed neighbours" inherit misplacement (Astra).
- Replace erosion thinning with width normalization.
- Keep the marks stage and the ink rules as they are. They are the best work in the history.
- The five pages use the best photos of the book. Results there overstate the rest.

---

## 6. The decisive experiments

They are ordered so that the owner's time is spent last and least. Total owner time is about 55 minutes. All are
light on the machine; none needs a whole-book run.

### E1. Test the test (no owner time; about half a day of agent time)
- **Inputs.**
  - The latest outputs (`review/2026-11-13-stretch11`, 73 lines).
  - **200 planted defects** on rendered lines: a letter's head removed (ain, fa, qaf, mim); a tooth deleted; a whole
    letter shifted 2, 3, 4 page px; a letter swapped for another drawing of similar size; a dot deleted or moved 3 px;
    an ink changed (black to red, grey to black); a tail shortened 6 px; a stroke thickened 1 px a side.
  - The known real faults: the headless ain on page 394 line 1, the kafs and the off-place words of Appendix A.
- **Measures.** For each check (the current per-letter test; a blob test over the line with no attribution; a
  per-group contour distance at P95 and maximum): planted defects caught by class, and false alarms on 50
  owner-accepted crops (the owner's earlier "look right" points of A17 can serve).
- **Thresholds.** A check may vouch for a class only if it catches **all** planted defects of that class above τ and
  every known real one. My expectation, unverified: the per-letter test fails the head-removal and shift classes.
- **Decision.** Retire any check that fails, as a KPI. Everything after E1 is judged only with checks that passed.

### E2. Owner calibration, side by side at 4x (about 15 owner minutes; half a day of agent time)
- **Inputs.** 24 crops shown on the phone at 4x, in the view the owner will judge pages with (photo and rendering side
  by side), randomized and blind:
  - planted contour offsets of 0.5, 1, 2, 3, 4 page px;
  - tips shortened by 3, 6, 10 px;
  - weight ±0.5 and ±1 px a side;
  - a whole letter moved 2, 4, 6 px;
  - one example each of the intended normalizations (even weight, straightened bend, filled wear, diamond dot);
  - 4 identical controls, and 4 switching-in-place controls to tie back to the 30 Oct test.
- **Measures.** Which crops the owner calls "different", and which normalizations the owner calls acceptable.
- **Outputs.** τ for side-by-side judging; the normalization policy confirmed in the owner's words; which judging mode
  is the standard. The 30 Oct blind-test page in `work/mushaf-typeset/book_build/letterfont/` (`blind_test.src.html`)
  can be adapted.
- **Decision.** τ ≥ 2 page px means masters carry most groups; τ ≈ 1 means occurrence outlines carry most.
- **A fuller version** is Fable's round-2 T: 120 blind crops, half with shifts of 0.5-3 px, T = the size seen 75 % of the
  time, about 40 owner minutes. Start with the short one; extend only if the answer sits near a decision boundary.

### E3. Group-fit pilot on held-out groups (1.5-2 days of agent time; about 20 owner minutes)
- **Inputs.**
  - 30 connected groups, **chosen and listed before any fitting**.
  - 10 from the five development pages; 20 from at least 3 pages outside them, and outside the 80 harvested pages
    where possible.
  - At least 8 groups on pages with two photos.
  - A mix: common short words, stretched kaf words, a red/black and a grey/black word, a pale letter, a ha-family
    stack, a word at a line end, a word by the spine.
- **Arms.**
  - **A**: current typing.
  - **B**: master plus per-group offset, stretch and bounded warp (Layer 3, candidate a).
  - **C**: cleaned occurrence outline (Layer 3, candidate b).
- **Measures per group.**
  - Contour P95 and maximum against the recovered edge of photo 1 (fitted) and of **photo 2** (held out; registered
    on the surrounding ink, never on the group).
  - The E1-validated blob checks.
  - Ink cuts against the photo's chroma change, within 2 px.
  - The owner's blind side-by-side judgment of the 30 groups (photo, B, C in random order).
- **Thresholds.** A group passes if P95 ≤ τ and maximum ≤ 2τ on photo 2, no blob fault, and the owner calls it
  "same". An arm passes if at least 27 of 30 groups pass.
- **Decision.**
  - A passes: keep the typing, and fix the test and ports only.
  - B passes where A fails: the warp is the main path.
  - B fails and C passes: occurrence outlines are the main path, with masters as cleaners.
  - All fail on photo 2 but pass on photo 1: the observation model overfits; fix it before anything else.
  - Nothing resolves a group: a targeted retake, or "unverifiable".

### E4. One fresh page, frozen code (about 1 day of agent time; about 15 owner minutes)
- **Inputs.** One page outside the five and the 80, chosen by the census for variety (one of the 47 pages that show
  every form, such as 239 or 567), photographed already. The winning arm of E3; no new fixes after seeing it.
- **Measures.** The owner's count of visible differences at 4x; spots needing a retake; queued exceptions; owner
  minutes; machine time.
- **Thresholds for scaling up** (my proposal; the owner decides):
  - at most 3 visible differences, all of known classes;
  - at most 10 owner minutes for the page;
  - the extrapolated total within the owner's budget. Every minute per page is about 10 hours over 603 pages (Astra).

### E5. Copies against photos, on photos (no owner time; about 2 hours; can run beside E1)
- **Inputs.** Page 104's four photos and the five pages' two photos each. The repeated short words on the five pages,
  such as «لله», typed 15 times as one drawing
  (`MUSHAF_VECTOR_POC_CONTINUATION_2026-11-12.md:331`), and «الله».
- **Measures.** Contour P95 between two photos of the same occurrence (registration), against the same between two
  copies of a word (rigid plus uniform scale).
- **Use.** It says what share of the book can be shared drawings at τ, and so bounds the size and the master policy.
  It is not a go/no-go.

### E6. One question to the publisher (about 5 owner minutes)
Ask the publisher (probably Hannibal, Tunis; unconfirmed, memory note `mushaf-size-study-2.md`) whether the 2017
printing's digital typesetting files or vector PDF exist, and whether they could be shared under the same no-income
terms as the King Fahd Complex's font. A4 measured copies too similar to be hand-drawn, on the scans, which suggests a
digital setting. If the files exist, the photo work becomes a check rather than the source. This is cheap, and only the
owner can do it.

---

## 7. Risks, open questions, and the owner's decisions

### Decisions only the owner can make
1. **The normalization policy, in writing.** Which differences from the photo are intended: book-wide weight, no wear,
   no bend, solid symbols, drawn dots, mark lengths within some bound. Without it, "no difference at 4x" contradicts
   the other rules (4.4, conflict 1).
2. **The judging mode and τ.** Side by side against a photo, or switching in place. Set by E2.
3. **Whether glyphs that come from the photo are acceptable.** Cleaned occurrence outlines, not typed from the
   alphabet. The owner asked to "type the verse from the alphabet". If τ is tight, most glyphs will be occurrence
   outlines checked against the text, not typed.
4. **The owner-hours budget** for review and targeted retakes, and whether every page gets an owner look at 4x or a
   sample does.
5. **What the app shows meanwhile.** The pack list still names the scans (`quran_pages`). `book_2017` is scan-based,
   which the owner has excluded as evidence. A flattened-photo raster like A16 v1 ("amazing") is a stop-gap that zooms
   only as an image.
6. **Asking the publisher (E6).**

### Risks
- **The photos.**
  - Soft zones (blur 1.3-2.7 px on the 31 Oct close-ups); 289 pages at 12 MP; the spine; thumbs over the frame
    (page 43).
  - Blur recovery was tested once.
  - Expect targeted retakes in strong light for soft lines. Each costs owner time.
- **Rectification at line ends** stays at a few px. With τ about 1 px, a group could pass its shape test and still sit
  misplaced. Placement needs its own budget against the owner's 4x look, and owner landmarks where nothing else holds
  a line end.
- **Text against print.** The process draws the text. A sign or spelling the data lacks (A18's lone hamza; A15's
  printed stops) is drawn by nobody unless the edition layer records it. Blob tests catch uncovered ink, which is why
  they come first.
- **Global regressions.** Changing a shared master changes every use. Every master change must re-run its uses'
  checks: a provenance ledger (Astra; A10's ledger, A17's manifest).
- **Rendering seams** in Android's per-glyph drawing at internal ink cuts. Measure on the phone early (A4 found seams;
  A10's partition avoided them in its own renderer).
- **Scale and speed.** The pipeline is Python. The owner's rule wants Rust before whole-book runs. `bookrs` (A7) and the
  speed work's Rust kernels (A17) cover part of it.
- **The checks themselves.** Every earlier "zero open" was wrong at some point. E1 must come before any number is
  reported to the owner as quality.
- **Proofreading.** A mushaf needs a letter-by-letter reading by a qualified reader before anyone relies on it (Fable).
  No attempt has budgeted for it.
- **D: is failing.** Some evidence (`mushaf-scratch/`) lives only there or on E:. Keep runs on C: or E:, as the current
  work does.

### Open questions I could not settle
- Whether the print really reuses drawings: the publisher (E6), and photos (E5).
- Whether the join cut position can be read reliably from half-resolution chroma at τ.
- How many groups have no clean candidate at all: E3 and E4 will show.
- Whether the red and black plates are misregistered by a page-wide offset. Measure cheaply on the five pages (the
  red-against-black offset at red joins) before modelling it.

---

## Appendix A. What I measured for this review (read-only, my scripts in `poc-review-2026-11-13/evidence/`)

1. **The headless ain.**
   - `review/2026-11-13-stretch11/bodies_report_p394.json`, line `p394_L01`, word 5: the ain (form ain-first),
     drawing #77, agree 0.987, dy +4, uncovered 0.026; the lam 0.94; the ya-kaf-mim unit 0.914.
   - The overlay picture `bodies_p394_L01_0_2844.png` paints in red the photo ink the typed line does not cover
     (`src/textfirst_bodies.py:875-877`). It shows the ain's head red, and the typed ain without a head.
   - Crops: `evidence/p394_ain_zoom.png` (photo; overlay; typed), `evidence/p394_L01_word5.png`,
     `evidence/p394_ain2.jpg`.
   - Mechanism, from the code (`src/textfirst_bodies.py:808-845`): photo ink goes to the nearest typed body or join, or
     to none beyond 12 px. A body is judged only on its share.
2. **Uncovered-ink blobs** (`evidence/blobs.mjs`; about a minute; it decodes each line picture with ffmpeg and reads
   panel 2).
   - Red pixels (R > 180, G and B < 60) in the letter zone: 150 px above to 50 px below the row of densest typed ink,
     45 px margins.
   - Results over 73 lines: 2,260 blobs ≥ 30 px², 974 ≥ 100, 596 ≥ 200, **286 ≥ 400**.
   - Leaving out marker-sized and rule-like blobs: 281 ≥ 400 on 70 lines, 62 ≥ 1,000.
   - Error sources: the zone guess; frame rules; the eighth-marker wheels (not drawn yet); the photo's other-line ink
     inside the zone. I looked at 8 of the largest (`evidence/blobs4.png`, `evidence/blobs4b.png`): 2 wheels, 6
     letter-level errors.
3. **Rows near those blobs** (`evidence/rep*.mjs`):
   - p578 line 15, kaf-first 0.774 (fails);
   - p394 line 4, kaf-middle 0.551 and ya 0.763 (fail);
   - p301 line 8, kaf-first 0.864 and ya 0.883 (pass), fa with no drawing;
   - p578 line 7, a red word's mim 0.794 and nun 0.758 (fail).

   So some of the visible errors are counted, and others pass.
4. **Unexplained ink in the latest run** (`evidence/rep4.mjs`): 5.8 % of letter-zone photo ink lies beyond 12 px of
   every typed body (pages 4.4-6.8 %). The night report had 18 %.
5. **dy at the bound:** 725 of 2,546 bodies at |dy| = 4 in `bodies_report_all.json`.
6. **The pre-thinning 4x crop of page 104 line 14**: `evidence/p104_man_photo.jpg` and `evidence/p104_man_render.jpg`,
   from `review/2026-11-12f/page_p104_L14-15_x1500-2840_z4.jpg`.

Nothing in `mushaf-vector-poc-backup-2026-11-12/` was written; all reads were of existing files.

## Appendix B. Main sources read

- **Attempts 1-7:**
  - `HANDOFF_MUSHAF_FONTS.md`, `docs/mushaf-typeset-plan.md`, `HANDOFF_MUSHAF_2017_VALIDATION.md` (sections 4 and
    11);
  - `work/mushaf-typeset/book_build/letterfont/README.md`;
  - `docs/mushaf-size-study.html` §5;
  - memory notes `mushaf-retrace-in-rust.md`, `mushaf-large-text-plan.md`, `mushaf-size-study-2.md`.
- **Attempts 8-15:**
  - `MUSHAF_WORK_SUMMARY_2026-11-09.md`, `PLAN_MUSHAF_2017.md` (lines 1-124), `MUSHAF_TRIAL_PROGRESS.md` (lines
    269-647);
  - `E:/Workspace/TunisianPrayerTimes/mushaf-trial-safe/MUSHAF_PAGE104_POC_SUMMARY_2026-11-09.md`.
- **Attempt 16:** `C:/Users/barou/Documents/Default Project/MUSHAF_PAGE578_HANDOFF_2026-11-10.md`.
- **Attempt 17:**
  - `MUSHAF_VECTOR_POC_2026-11-10.md` (opening and method), `HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md`;
  - `REVIEW_MUSHAF_VECTOR_POC_2026-11-12.md` (state, feasibility);
  - memory note `mushaf-vector-poc.md`.
- **Attempt 18:**
  - `MUSHAF_TEXT_FIRST_PLAN_2026-11-12.md`, `MUSHAF_TEXT_FIRST_REPORT_2026-11-13.md`, `MUSHAF_BOOK_RULES_2026-11-13.md`;
  - `MUSHAF_VECTOR_POC_CONTINUATION_2026-11-12.md` (whole);
  - `mushaf-vector-poc-backup-2026-11-12/src/textfirst_bodies.py` (constants and test);
  - the review folders named above.
- **Reviews:** `astra_brief.md`, `fable_r1.md`, `astra_r1.md`, `followup_common.md`, `astra_r2.md`, `fable_r2b.md`
  (and the empty `fable_r2.md`), all in `C:/Users/barou/AppData/Local/Temp/claude/32b31a36186cbb33/a32cc329-a9cd-4b12-9f10-11d057a219bb/scratchpad/`.
- **Memory notes** in `C:/Users/barou/.claude/projects/C--Users-barou-Desktop-Workspace-TunisianPrayerTimes/memory/`:
  the `mushaf-*.md` files, `owner-mushaf-2017.md`, `never-use-the-scans.md`, `owner-validates-before-long-runs.md`,
  `doubt-in-my-findings.md`, `never-use-python.md`, `kfgqpc-font-permission.md`.

Not read in full: `MUSHAF_VECTOR_POC_2026-11-10.md` after its first rounds, the performance documents,
`docs/mushaf-retrace-report.html`, most of `MUSHAF_TRIAL_PROGRESS.md` before line 269, and the D: backups.
