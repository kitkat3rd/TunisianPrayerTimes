# Mushaf vector POC: continuation, 12 November evening

This continues [the handoff](HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md) and follows [its review](REVIEW_MUSHAF_VECTOR_POC_2026-11-12.md). The work is in the C: copy, `mushaf-vector-poc-backup-2026-11-12/`. The E: tree (the state of 03:55) and D: were not touched. Nothing is committed.

## The process it runs on

The C: copy's code now carries the speed work of [the performance results](MUSHAF_VECTOR_POC_PERFORMANCE_RESULTS_2026-11-12.md), perf-1 to perf-18, every step checked for the same outputs:
- **One page written:** about 60 s on a quiet host, against 107 to 112 s before.
- **Five pages side by side:** 80 to 90 s (`out/run_write_parallel.sh` settings).
- **One photo strip:** 42.7 s for page 578 line 6, with the blur recovery on the card.

## State of the C: copy: one state, no pages written yet

Done at 19:13 at the owner's go-ahead ("Yes, start it"), for the review's findings 1 and 8:
- **Stale pages moved aside.** The 03:55 pages and the one-line p301 test are now in `out_written_w.mixed_0520/` (renamed, nothing deleted); `out_written_w/` is empty. The whole 03:55 pages remain in `out_written_w.r12a/` and on E:. `out/ruling.before_rerule.pkl` was checked to be the same file as `out/ruling.r12a.pkl`.
- **What the copy holds now:**
  - the sheet ruling and wide cuts of 05:05;
  - the heights table of 05:11 (newest constants);
  - the code with the review fixes: `rule.py` 47deb10c6d72a71c and `compose.py` d56b68d9c7ad1766 (before: `.r12b`, `.r12c`).
  - The squeeze files (`out/squeeze/`) and rosette poses (`cache/`) are still those of 02:47; the write chain makes them again, and its check refuses old ones.
- **`src/manifest.py`:**
  - `record`: SHA-256 of 64 sources, the settings, library versions, 405 inputs (photos, strips, traces, both cuttings, alphabet, heights, ruling, names, poses, squeeze) and the outputs. It also lists each page's text lines from the book text. The build id is a hash of sources, settings and inputs.
  - `verify --since=T`: every line, page, squeeze and pose file of the pages was written at or after T, and each page holds the book text's lines.
  - Manifests are in `out/manifests/`; the last is build `4fc644ef13aefe57`, "awaiting the owner's answer".
- **`out/run_rerule.sh` (before: `.r12b`):**
  - every command is checked, and the first failure writes FAILED into `out/log_rerule_done.txt`;
  - lines that moved more than 0.5 px are cut again;
  - converged = two rounds in a row with no line moved more than 0.5 px anywhere along it, at most 5 rounds;
  - the round limit is reported as NOT CONVERGED;
  - the heights table is not relearned inside the loop, so the anchors stay fixed while the ruling moves (review, section 5);
  - `rule.py` writes each round's movement per line to `out/rerule_last.json`, and refuses a named page with no readings before writing anything.
- **`out/run_write.sh` (before: `.r12b`):**
  - the performance work's settings (1 BLAS thread and 2 OpenCV threads a page, pages side by side);
  - every page job waited for by its own process id and its status checked;
  - `manifest.py verify` before and after the checks, then a manifest;
  - its done line says "written and checked, not accepted".
- **Deliberate failures, all caught:**
  1. The write chain on a page that does not exist. It failed at the squeeze step, and showed that `compose.py --poses` wrote an empty pose file for a missing page and exited as if all was well. Now it refuses (`sys.exit`), and the chain stops at the first step.
  2. The rerule chain on that page: it stopped in round 1, with the ruling unchanged and the 75 cut files still there.
  3. Old 03:55 page files put where new ones belong: `verify` named all 18 as old. The test files were removed again.

Not yet done from the review's first package: binding reviewed findings to the output they judged (finding 5), checking marks by the drawing actually written (finding 6), and the two SNAP bugs (findings 7 and 9).

## Finding 2 fixed: held-out rosettes on the slot's baseline

Fitting reads every observation at its line slot's index. The page writer asks the bend at `(slot + 0.81) * PITCH`, which is the same index. The held-out rosette tests asked it at the rosette centre's photographed height, a fraction of a line higher, in both rulers. That happened in `rule.py` lines 512 and 552 and in `hidden_rosettes`. All three now use `rule.baseline_y(slot)`. The version before is `src/rule.py.r12b`. The old ruler's preserved copy `src/rule.py.r12a` is left as it was; `src/dev/ruler_holdout.py` measures it with either convention.

**Known example** (`ruler_holdout.py --known-only`). Noise-free readings come from a sheet that the fit can hold exactly: linear across and down the page, 40 px from the first line to the last. Eight rosettes are hidden in turn:
- **At the slot's baseline:** every one is predicted to 0.00 px.
- **At the photographed centre:** they miss by 0.70 to 1.17 px. That is exactly the sheet's own change between the two heights, to 0.022 px.

**The five pages, both rulers, both conventions**. Artifacts:
- `rule.py` ac295987f733b882 with `heights.py` 041125ae0cd4bfd9 and `out/heights.pkl` d7fcee22f65737c4 (the newest constants);
- `rule.py.r12a` 3ec678e81fcb3402 with its ink vote;
- the first cutting `out_parts/` and `out/rosettes.pkl` e5fde669597d3a9b.

The figures are not those of the saved third-round ruling (`out/ruling.pkl` d9568fcde18e9a4d), which used older constants.

| Hidden rosettes (64 on the five pages) | typical | 95 % | worst |
|---|---|---|---|
| old ruler, at the baseline (correct) | 4.54 px | 10.92 px | 13.10 px |
| old ruler, at the photographed centre (the old test) | 4.76 | 11.72 | 13.38 |
| sheet, at the baseline (correct) | 2.83 | 6.28 | 10.26 |
| sheet, at the photographed centre (the old test) | 2.44 | 5.36 | 8.91 |

The handoff's figures (2.4, 5.4, 8.9 px) are the last row: the sheet measured the wrong way. Measured the right way, the sheet is still better than the old ruler on four pages: p578 2.72 against 6.48 px typical, p104 2.25 against 3.22, p394 2.99 against 4.24, p301 1.07 against 4.49. On p007 it is worse: 4.13 against 3.82 typical, worst 10.26 against 7.24.

## Finding 3 fixed: line ends with everything hidden, every end reported

`rule.hidden_ends` now hides the joins, the letters and the rosettes of each 320 px end, and reports every end, including one with nothing in it. `rule.end_summary` counts measured and unsupported ends. An end is measured by its letters, or by its joins if it has no letters. For the sheet with the newest constants:

| Page | Ends measured | typical | worst | Unsupported (nothing in them) |
|---|---|---|---|---|
| 578 | 27 | 3.2 px | 15.6 px (L1 right, no letters, 3 joins) | L9 left, L10 left, L10 right |
| 104 | 29 | 2.9 | 10.8 (L3 right) | L15 left |
| 7 | 28 | 3.1 | 8.5 (L2 left) | L10 left, L11 left |
| 394 | 29 | 2.3 | 7.3 (L15 right) | L12 right |
| 301 | 30 | 2.5 | 8.0 (L8 right) | none |

Page 578 line 1's right end is "measured" only by three joins. Joins at a line's end are often a bowl's bottom (handoff, section 7), so I count that end as unsupported in substance.

## Page 578 line 1: what the photo says, and the question

The 480 px without a letter reading are «كلا بل». Along that right end I measured the ink's bottom edge in strip rows, on flat strokes only, since a bowl or a tail need not end on the baseline:
- **A**, the flat base of the kaf of «كلا»: 272 to 273;
- **B**, the flat joins of «العاجلة»: 274 to 277;
- the old ruling passes at about 270 there; the sheet at about 286, 13 to 16 px low.

So on the photo «كلا» stands level with «العاجلة», within about 3 px, and the old ruling agreed there while the sheet does not. The sheet is pulled down by the readings under «تحبون» and by the lines below. One of those readings is an isolated nun's bowl, and that bowl dips below the line by its form. I do not count that as a word set off the line.

Pictures (C: copy, `review/2026-11-12c/`):
- `p578_L01_question.png`: the photo only, with A and B marked;
- `p578_L01_right.png`: the right end with the old ruling (orange), the sheet (green), joins (red) and letter readings (cyan);
- `p578_L01_whole.png`: the whole line, the same marks.

**Question for the owner, book in hand:** on page 578 line 1, do A and B stand on one straight line, that is, is the bottom of the kaf's base in «كلا» level with the bottom of the joins of «العاجلة»?

If yes, the unsupported stretch continues level from the last readings it has, the old ruling's shape there is right, and the sheet must be held there. If not, the photo's bend at that corner is real, and I measure by how much.

## The owner's answer, and the five pages ruled and written (19:20 to 20:05)

**Answer** (owner, book in hand): A and B on page 578 line 1 are level ("Yes, level").

**The landmark.** It is recorded as an observation, not as a fix for one word, in `src/landmarks.json`, with:
- **what it is:** the bottom of the flat base of the kaf of «كلا», a baseline reading like a join's bottom edge;
- **the evidence:** the owner's answer and the question picture;
- **how it was measured:** the lowest ink per column from x 2740 to 2772, median strip row 272.0. It is calibrated on B, where the same measure reads 0.83 px above the joins' own readings. So y = 236.62 page px, sd 1 px.

`rule.landmarks(tag)` reads it, and `fit_sheet(..., Rv=)` takes it as a reading the robust fit never down-weights, weighing `W_LAND / sd²`. How far the fit missed it, by weight: 2.6 px at 6, 0.9 at 20, 0.4 at 50 (kept), 0.1 at 200. `hidden_ends` hides it like everything else and reports `landmark_px`. Without it, the ruling would miss it by 15.2 px. With it:
- line 1 from x 1900 to the frame runs from 240.3 to 239.2, level, where the sheet alone fell to 251.9;
- the joins of «العاجلة» fit better (−1.6 to +0.5 px);
- the low readings near «تحبون» now stand 4 to 5 px off;
- line 2's right-end readings move about 1 px; the other lines 1.2 px at most;
- the hidden rosettes are unchanged (typical 2.81 px against 2.72; `src/dev/landmark_test.py`).

**Ruling** (`out/run_rerule.sh`, heights table fixed): converged in 5 rounds. The largest line move per round was 13.19, 2.15, 0.52, 0.009 and 0.0 px. Round 1 cut 45 lines again, round 2 two, round 3 one. Final report: hidden rosettes on the five pages 2.9 px typical, 6.4 px at 95 %, 10.3 px worst. Line ends, everything hidden, per page: p007 3.1 / 8.5 px, p104 3.2 / 8.5, p301 2.5 / 8.0, p394 2.1 / 7.3, p578 3.2 / 8.2 (typical / worst). Unsupported ends: 2, 1, 0, 1 and 4, among them p578 L1 right, whose only reading is the landmark. Manifest build `18194c71153bf65b`.

**Writing** (`out/run_write.sh`, the optimized chain): poses, squeeze, five pages side by side, verification, checks and manifest in 225 s. Every line, page, squeeze and pose file was verified fresh. The pages: 73 lines, 5,272 shapes, 6,786 parts; ink 51 % learned as is, 28 % bent, 15 % own trace, 5 % joins.

**Checks: 479 open at first, 13 after fixing the check itself (review, finding 6).** `inventory.written_page` named a mark from the alphabet's stored assignment (cut file, piece number) before the drawing actually written. Every line of the C: copy had been cut after the 01:38 learn, so those numbers named other pieces. It now judges the drawing written. The stored grouping is used only for a part written as its own trace, and only if the part under that number still fits the group's form and size. The version before is `src/inventory.py.r12c`. That took "Every mark the text asks for" from 413 to 5, "Every opening kept" from 41 to 0, and "Joined pieces" from 17 to 0. The 13 left, NOT resolved:
- 5 places at the right margin of p104 line 1 (written ink where the photo shows paper, x 2789 to 2804), and the 2 places of the madda under glare on p394 line 2. All were filed at 03:55. Their filing keys are coordinates, so the new ruling's move reopened them: the review's finding 5 behaving as it should. They need a look, not re-filing.
- 4 missing marks: hamzas on alifs (p394 line 12 twice, p301 line 11) and an eased fatha (p007 line 1). These lines were not cut again today; their cuts date from the morning's 05:05 run. My guess, not yet checked: that cutting lost the marks parted from their letters (`out/neck_cuts.pkl`).
- 1 unnamed 1,043 px² shape over «كلّا» (p578 line 1).
- p578 line 10, the basmala slot (not a text line): its joins end 13.5 px off its ruled baseline. Both its ends have nothing to measure.

**Pictures, old (03:55) beside new.** `src/dev/line_compare.py` draws four bands in the written frame:
- the photo as the old build straightened it;
- the photo as the new build straightened it;
- the old written line;
- the new written line;

each with a straight guide at its own baseline, for the whole line and both ends enlarged. My first version drew the rulings over the record's photo, which is already straightened, so the bend counted twice. Corrected before use. Pictures: `review/2026-11-12c/p578_L01_old_new.png`, `p578_L02_old_new.png`, `p578_L06_old_new.png` (C: copy).

**Measured on the written lines** (`src/dev/line_bottoms.py`: the bottom of the black ink against the line's own baseline, per 100 px, new minus old, negative = higher now):
- **Line 2:** the right end with «إلى» rises 4 to 10 px. Its flat joins sit at 0 to +4 px in both builds, as before. This is the owner's original fault.
- **Line 6:** the first word rises 10 to 16 px (handoff: it sat 14 to 17 px low). The rest moves 1 to 4 px, and 4 to 7 px around x 2000 to 2300.
- **Line 1:** the right end moves 1 to 4 px. That is the old ruling's shape, which the owner's answer confirms; the 05:05 sheet had put it 13 to 16 px low. The left end moves +8 px. That is rosette 21: the words there («ناضرة») stay within 0 to 3 px.
- **Rosettes:** a rosette stands at one height over its line in the print. The tops of the 20 rosettes on lines 1 to 8, measured from their own baselines, had an sd of 6.1 px and a range of 23.5 px at 03:55, and now 3.4 and 11.5. Line 1's three now lie within 2.5 px; they were 12 px apart. The rosettes take part in the fit, so this agrees with the held-out test but does not replace it.

Not done: the owner's 4x look at these pages; the 13 open items above; SNAP (typing on the baseline) and its two bugs; binding reviewed findings to the output they judged (finding 5). `rule.py`'s message "moved by more than 1 px" now means 0.5 px (`VPOC_RECUT_PX`); the text is fixed in the next code change, so that the source of the ruling build stays as run.

## The 13 open items worked through (owner: "Fix the 13 first"; 20:00 to 20:31)

The checks now read 0 open, build `13fe323807cc6d2b`. That is not acceptance: the owner has not looked at these pages at 4x.

| Items | What they were | What was done |
|---|---|---|
| 5, p104 line 1, x 2789 to 2804 | The eighth marker's right rim at the spine: drawn as true round geometry, while the page curls there (photo 5 % narrower). Filed at 03:55; reopened only because the new ruling moved the places off their 10-px keys. | Looked at again (`review/2026-11-12c/reopened_p104_L01.png`), same difference. Filed under the new keys as **[accepted difference]**, citing the old keys and the area now measured. |
| 2, p394 line 2 | The madda under glare, filed at 03:55, reopened the same way. | Looked at again (`reopened_p394_L02.png`). Filed as **[unresolved source]**: a retake without glare would settle it. |
| 4 missing marks: hamzas on alifs (p394 L12 twice, p301 L11), an eased fatha (p007 L1) | The trace runs each mark into its letter. At 03:55 they were apart only because those lines' wide cuts (E:, 11 November 22:48) came from a cutting rule since dropped. Every cut since then, the 05:05 one included, kept them joined. The marks' areas are exactly the 03:55 pieces': 468, 815, 631 and 884 px². | `inventory.py unmerge --written` (new): finds marks run into their letters from the written pages' identities, not from the stale table. All four were found by their neck and parted (`out/neck_cuts.pkl`: 23 lines with cuts; before: `neck_cuts.r12c.pkl`); the three lines were cut again. |
| 1, p578 L1, a 1,043 px² shape over «كلّا» | The alif's arm of «لا», traced as a shape of its own. It is written whole from drawing 205, as at 03:55, and follows the photo. The mark check counts every free shape as a candidate mark. | Filed as **[accepted: letter part, not a mark]** (`p578_L01_shape_2692.png`), with the doubt: whether the arm touches the lam at its foot in print. Letter bodies are not yet named (review, milestone D). |
| 1, p578 slot 10 (the basmala) | No text, so no letter readings, and its first cutting reads the bowls of «بسم الله الرحمن الرحيم» as joins. The sheet set it 13.5 px below its flat strokes (`p578_L10_old_new.png` shows it). | `rule.settle_off_text`: a slot without text sits where its wide cutting's joins lie densest, as the old ruler's refine did; text slots keep the sheet. It settled over rounds at −13.5, −16.7, −18.6, −18.6, −18.6 px; straightened, it now agrees with 03:55 within 0 to 2 px. |

**The round.** The three lines were cut again and their letters read (`heights.py collect`). The ruling converged in 5 rounds (largest moves 13.48, 3.18, 1.77, 0.0, 0.0 px), and the five pages were written and checked in 324 s in all: 73 lines, 5,276 shapes, 6,790 parts, ink 51 / 28 / 15 / 5 %. Lines 1, 2 and 6 of p578 moved as measured above, against 03:55. The pictures are redrawn, with the basmala added (`p578_L10_old_new.png`).

**Files changed in this round:**
- `rule.py`: `settle_off_text`, `_text_slot`, and the message text (now says 0.5 px).
- `inventory.py`: `unmerge(written=)` and `--written`.
- `reviewed.json`: 8 entries added, 71 in all; backups `.r12c` and `.r12d`.
- `out/neck_cuts.pkl`.

The review's finding 5 is still open: filing is still by coordinates rounded to 10 px. These eight filings carry their state in their text, which the code does not read.

## The viewer rebuilt for the owner's 4x look (owner: "Yes, rebuild it"; 20:33 to 20:45)

`MUSHAF_VECTOR_POC.html` in the C: copy, 26.2 MB, built in 24 s from build `13fe323807cc6d2b`: 75 lines, 5 pages, 720 drawings. The 03:55 viewer is kept beside it as `MUSHAF_VECTOR_POC.r12a.html`; E: holds it too, same hash. The viewer's own text was brought up to date:
- **`src/viewer_intro.html`** (before: `.r12c`): its paragraph on straight lines described the old ruler (page polynomial, each line's leftover, the ink vote). It now describes the sheet, the four kinds of reading (joins, letters, rosettes, the owner's verified reading), the tests, and that slots without text sit on their flat strokes.
- **`src/viewer_limits.html`** (before: `.r12c`): the note "a rosette at a line's end is not tested" is replaced by the ruling's numbers and by a new limit: words are not yet typed on the baseline.

**Checked in the Browser pane**, served from the C: copy at http://localhost:8767 (a new entry `mushaf-vector-poc-c` in `.claude/launch.json`; the old one serves the failing D: folder and was not used):
- no console errors; the old ruling text is gone and the new is there;
- every line card, scrolled into view in turn, holds its drawings (73 cards, 4,128 placed drawings), and the other two, p578 slots 9 and 10, hold the photo as designed;
- the page view draws.

**Not checked by eye:** the pane was hidden, so the page painted nothing and screenshots came out blank. The owner's look on the phone is the visual test.

## Marks written from the text: a small POC (owner: "using logical assumptions, build a small POC"; 21:00 to 22:00)

**Why.** The owner asked what the grey stroke under the ذ of «يومئذ» (p578 L1) is, and the answer was right: the tanwin's nun stroke, grey because the nun merges into the nun of «نّاضرة». But the pipeline had written it cut in half, and no check saw it. The pipeline draws what the photo shows and uses the text only to check names afterwards. The mark's middle lies 3 px into line 2's slot, so line 2 wrote it, moved it with line 2's correction (3.6 px off its letter) and cut its upper 19.7 of 42 px at the edge of line 2's canvas. At 03:55 the same happened with 10 px cut.

**The tanwin rule, learned from the print** (`src/dev/tanwin_survey.py`, all 86 tanwins of the five pages):

| Follows | Text writes | Second stroke |
|---|---|---|
| throat letter (izhar) | stacked | black, 14 of 14 |
| ل ر (idgham) | staggered | grey, 5 of 5 |
| ي ن م و (idgham with ghunna) | staggered | grey, 20 of 21 |
| any other letter (ikhfa) | staggered | red, 11 of 14 |
| verse end | either | black, 32 of 32 |

The 4 exceptions are not yet looked at.

**The POC** (`src/poc_textfirst.py` 1cb70ffaad012aa3; results in `review/2026-11-12d/`; nothing written into the pipeline's folders):
- **What should be there:** the 192 mark strokes the text asks for on page 578 lines 1 to 3. Letter parts (kaf arm, ta stem, lam-alif) stay with the bodies. A tanwin is two strokes, the vowel and the nun stroke, the nun stroke inked by the rule above. Other marks take the photo's ink; no rule has been learned for them yet.
- **How each stroke is drawn:** from its kind's master, the one nearest the print in length (median 1.2 px off, at most 14.2 px; the margin is 1 mm, 22 px). It is placed at the printed shape's centre, mapped into the frame of ITS WORD's line, never clipped. Bodies stay as the pipeline wrote them.
- **Assumptions (to be studied):** length within 1 mm (the owner's example); place within 2 px; identity, ink, stroke count and line exact.

**The test** compares what should be there with what was written, stroke by stroke:
- present;
- right ink;
- written by its word's line;
- whole, within 85 % of its master's area or more;
- holes as many as its kind's master;
- in place, within 2 px;
- the photo agrees: overlap with the photographed ink at least 0.5, the threshold set from the mark's own darkness.

| | Strokes failing | Which |
|---|---|---|
| The pipeline's pages (20:28 build) | 3 of 192 | «يومئذ» nun stroke: line, cut (0.59), place (13 px), photo; small mim of «يومئذٍ» (L2): photo; dot of «مَن» (L3): place 5.8 px |
| This POC | 2 of 192 | small mim: photo (both versions draw it well; the photo check misses its faint red tail); dot of «مَن»: photo 0.45 |
| The POC with two planted defects | 4 | the stroke cut in half: cut, place, photo; the stroke moved 4 px: place; nothing else changed |

On the POC, every stroke is whole (1.04 to 1.10 of its master), within 0.5 px of its printed place, holes as its master, photo overlap median 0.82. Picture: `review/2026-11-12d/poc_p578_L01_yawmaidhin.png` shows the double kasra under the ذ written whole: black, then grey staggered below.

**Still wrong, and why:** the dot of «مَن» is grey (the nun merges into the ra) and drawn right, but placed low in both versions. Its cut shape carries a neck spur, so the printed centre the POC trusts is pulled down. Next: fit each master to the photo's own ink locally instead of trusting the cut shape's centre.

**My mistakes in building it, corrected before reporting:**
- areas divided by 9 (units);
- a stroke's centre taken from its Bézier control points (biased by a few px);
- grey strokes thresholded with the black ones;
- outlines of a neighbouring stroke counted in;
- a renderer that filled each outline alone, which made the pipeline's damma heads look solid in my first pictures. The test measured their holes: all present, as in print. I had told the owner they were filled. That was wrong.

**Not shown:**
- letter bodies;
- other pages;
- ink rules for marks other than the tanwin;
- placement from letter anchors (still from the photo);
- the owner's look.

## Milestone 1: the marks of the five pages from the text (owner: "continue with this new process until you finish the book"; 22:00 to 22:20)

`src/textfirst_marks.py` (d7e5b3081befee81), results in `review/2026-11-12e/`: `textfirst_marks_report.json`, every mark in `rows_TAG.json`, the strokes in `strokes_TAG.pkl`, failure close-ups `fails_TAG_NN.png` (photo; pipeline red; text-first blue). Nothing is written into the pipeline's folders. Five pages in 1 min 42 s.

**Result on the five pages: 3,755 strokes the text asks for.**

| | Failing |
|---|---|
| Text-first | 1, a question for the owner (below) |
| Text-first, in letter bodies | 14 small waw and ya of the silah (the print joins them to the letter 76 and 87 % of the time): milestone 2 |
| Pipeline (03:55 chain, 20:28 build), on checks that do not depend on the text-first strokes | 41: 21 merged (a mark traced as one shape with its letter, mostly hamzas run into their alif), 12 written by another line, 8 cut, 1 ink, 1 holes, 1 photo |
| Planted in the text-first strokes of page 578 | all 4 caught: half cut away (cut, place, photo), moved 4 px (place), black written grey (ink, ink-photo), a fatha written as a dot (cut, photo, length); nothing else changed |

Picture: `review/2026-11-12e/p578_L01_yawmaidhin_textfirst.png`. Under the ذ of «يومئذٍ» the double kasra comes from the alphabet: a black vowel stroke and a grey nun stroke, each whole and in the print's place. Bands: the photo; the strokes painted over the faded photo; the strokes alone.

**What the first run got wrong, found by looking at its failures (all fixed and re-run):**
- **The test's photo measure picked the wrong ink.** It took the ink component nearest the window's middle: for a small jim, its own dot; for a pale sukun, its eye. Now it takes the components lying mostly on the fitted master, and closes a ring's inside unless that inside is paper.
- **A sign given as two shapes under one name.** «ۚ» is a small jim and its dot, so the dot could take the jim's master. Now the larger printed shape is the letter and the smaller its dot, each with masters of its own size.
- **Marks set high or low had no photo window.** 35 marks left their line's photo band and passed with no witness. Now the window is put together from the next band, and off-page pixels are paper.
- **The crop dropped the band's fractional top** (the band starts at a non-whole Y0), a vertical offset of up to 1 px. Fixed; the median fit shift fell from about 0.9 to 0.5-0.75 px.
- **Masters chosen by correlation were short.** The fathas were all one master, about 1 mm short: normalised correlation favours a short master lying inside a long stroke. Now each candidate is slid to its best place, and the one with the largest overlap over union with the photo's whole stroke is kept.
- **A master with a loop its kind lacks** (a madda) is no longer a candidate: identity is exact.
- **The ink was not witnessed.** A mark without a rule took the cut's ink label, and a pale sukun cut as black was drawn black. Now the ink is the print's colour (below), and every written ink is checked against the photo's.
- **The tanwin rule fell through to ikhfa for letters it never saw.** Now it applies only to the letters it was learned on.
- **The photo check was overlap ≥ 0.5,** too tight for a dot 11 px wide. Now: within 1 px (the photo's own edge), at least 80 % of the ink on each side lies on the other. Every text-first mark measured 0.81 or more; the planted cut 0.77, the planted dot 0.50.
- **New check: length** along the printed stroke's own axis, margin 1 mm (22 px). Text-first strokes run from −14 to +7 px (0.5th and 99.5th percentiles).

**The print's ink colour** (`photo_ink` in the script). It was learned on the 3,755 marks, using those where the cut and the pipeline agree. Measured on the core of the mark's photographed ink, in CIELAB:
- red: a* 34 to 46;
- pale: a* 6 to 10, and light;
- black and grey: a* about 0. Black is darker than 0.55 of the paper's lightness (all but 1 of 3,486); grey is lighter than 0.6 (all 37).

The cut's label was wrong for 4 pale marks (labelled black). A black mark under a warm colour cast reads a* 4 to 5, so pale also requires the mark to be light.

**The tanwin rule, two findings** (the earlier table's exceptions; I have not seen the other pages):
- **A stop sign in the word gives black.** Page 104 line 12 has a jim sign before a ya: rule grey, print black. Page 7 line 1 has sad-lam-ya before a ta: rule red, print black. The print shows the tanwin as read at a stop, as at a verse end. Now in the rule.
- **Before a wasl, the print is pale.** Page 578 line 4, «يومئذٍ ٱلمساق»: the nun is voiced to join, and the stroke is pale (pink with a dark edge). This is one case only, so it is drawn as printed and not yet a rule.

**The one failure, a question for the owner.** Page 394 line 8, «أمةٍ شهيدا» (28:75): ikhfa before ش. The rule says red, and the print is pale. Five other kasratan before an ikhfa letter on these pages are red. I know of no reading rule that sets this one apart. Close-up: `review/2026-11-12e/fails_p394_01.png`, the "kasratan" tile.

**Printed ink no token claims:** the rosette digits (drawn by the rosette process), and one shape on page 578 line 1 already reviewed as part of a letter (2690, 170). Both belong to milestone 2.

**What this does not show yet:**
- the bodies: these strokes sit with the pipeline's bodies;
- placement from the letters' anchors: the place still comes from the photo, fitted within 6 px of the cut;
- the pale marks drawn with their ring (the strokes carry their ink as a name);
- pages other than these five;
- the owner's look.

Zero failures is not "right".

## Milestone 2 begun: lines typed from their text (13 November, 00:00 to 00:15, after a night of building)

`src/textfirst_bodies.py` (the typing, its test and the alphabet's naming by alignment), `src/textfirst_inks.py` (body inks by rule), and in `src/dev/`: `textfirst_page.py` (a page written from the text, beside its photo), `body_tiles.py`, `body_ink_survey.py`. Results are in `review/2026-11-12f/`: `bodies_report.json` (every body), `bodies_TAG_LNN.pkl` and `.png` (each line), `page_TAG_z1.png` (the five pages), `page_p578_L01-04_x*_z2.png`, `named_by_alignment.png` and `tiles_*.png`. New names are in `out/names_aligned.pkl`, rejected masters in `out/masters_rejected.json` (earlier versions kept beside them). Five pages take about 5.5 min.

**How a line is typed.** The text gives the line's words in reading order, each word's joined pieces, and each piece's letters in their forms (skeleton and place: alone, first, middle, last). Lam then alif is one ligature body. Each form is a master from the alphabet (`names.py` by_form, corrected and completed by alignment, below). Each master is blurred as the photo blurs and scaled by the line's local squeeze. It may also be scaled 0.88 to 1.12 in height: the print varies a letter's depth, and that stays inside the 1 mm margin. A master with join ports stands on the ruled baseline by its ports' bottom, within 4 px. One without ports (an alone form) is searched from its ink's bottom, 12 px above to 45 px below the baseline. The library's "base" for such drawings is the ink's bottom, not the baseline, and standing a waw or a ra on it put the tail on the line.

A dynamic programme chooses where each form stands, in reading order. A body earns what it explains of the line's squared error (sum of T² minus 2·T·I). A join is a flat stroke between two bodies of a piece. Gaps between pieces and words cost nothing. Rosettes stand where the record found them. The milestone-1 marks are first taken out of the photo. Every form the text asks for is placed: none can be skipped, none added. Where the alphabet has no master, the form becomes a free stretch of 15 to 130 px, listed as "no master".

**The test of a body.** Every photo ink pixel goes to the nearest typed body or join, within 12 px. A body is judged on its own share: within 1 px, how much of its ink lies on its photo ink and how much of its photo ink lies under it. The bar is 0.8, as for the marks. The test also records the print's colour of the body, and the line's photo ink that no body explains (the letter zone only, rosettes and the page frame left out).

**Result on the five pages** (`bodies_report.json`):

| | p578 | p104 | p007 | p394 | p301 | all |
|---|---|---|---|---|---|---|
| bodies typed (a unit counts once) | 475 | 491 | 560 | 504 | 535 | 2,565 (2,707 letters, 256 of them in 114 units) |
| agree with the photo (≥ 0.8) | 402 | 417 | 487 | 386 | 467 | 2,159 (84 %) |
| under the bar | 52 | 40 | 52 | 93 | 43 | 280 (11 %) |
| no master in the alphabet | 21 | 34 | 21 | 25 | 25 | 126 (5 %) |
| median agreement | 0.962 | 0.969 | 0.971 | 0.950 | 0.973 | 0.966 |
| letter-zone ink no body explains | 13 % | 19 % | 13 % | 29 % | 13 % | 18 % |

(These numbers come from the last run, 01:14 (`bodies_report_run12.json`), with 20 units, the rosettes taken out, and names.py's masters kept as candidates after the alignment's. The alignment's list had replaced names.py's whole; masters it never contradicted were lost, among them the final mim with its head, #113 and #200. The check then dropped both by the photo, 10 of 10 and 9 of 15 uses failing. The first full run without units gave 2,615 bodies, 81 % agreeing.)

**Rosettes, corrected at 00:45.** The rosette's ink is now taken out of the photo before typing, and no letter may overlap a rosette. My first try made page 578 worse (347 under the bar) because of two errors of mine:
- I had assumed the record's rosette places were in the photo's frame and moved them by the squeeze, 3 to 12 px. They are already in the line's frame: their middles match the ring in the band to 1 px.
- I took the rosette's width from own.MARKER_HALF (2 × 118 px). That is a search half-width; the ring measures 175 px in the bands.

With both corrected: 294 under the bar.

The 126 bodies with no master: ha first 44, kaf middle 35, kaf last 20, ba alone 6, sin last 6, and a few rare forms.

Under the bar, by form: tooth first 48, final ya 40, tooth middle 37, alif alone 28, mim last 27, kaf first 22, ha middle 21, nun last 18.

The close-ups (`tiles_nun_last.png`, `tiles_ya_last.png`, `tiles_kaf_first.png`, `tiles_lamalif_last.png`) show three causes:
- **Letters the print fuses.** There is no flat join between them, so the pipeline left them in one part: «تحـ» (tooth + ha), final ya after lam or qaf, the kaf + lam-alif of «كلا». The library has no drawing for most of these units. «تحـ» on page 578 line 1 is a part the pipeline wrote from its own trace.
- **A body typed where the print has other letters.** These sit next to a form with no master, whose free stretch lets its neighbours slide.
- **A version of a letter the masters do not cover.** A deeper or shallower bowl, beyond the height variants.

**The alphabet named by alignment** (`learn()`; `named_by_alignment.png`). Where the typed line puts a form, the pipeline's part found there votes for the drawing that wrote it, under three rules:
- its join ports are those of the form's place;
- it crosses the letter zone over the baseline;
- it is 0.6 to 1.6 times as wide as the text's advance for that letter says.

A drawing takes the form most of its votes give, with at least 2 votes and 60 %. Where `names.py` had named it otherwise, the name with more votes wins. This found:
- lam-alif alone #35 (25 of 25 votes; `names.py` had counted it "lam first");
- lam-alif last #234, #286, #292;
- qaf alone #391, #732; sin first #86; ta middle #166; kaf first #210, #293, #663;
- and confirmed the main names (alif alone #6, 67 of 67; lam first #11, 44 of 44).

Units are runs of 2 or 3 fused letters, voted the same way. The first pass gave 8; the strongest is «لله» (lam, lam, heh as one drawing, #48: 14 of 14 votes). A second pass gave 20 in all (`units_by_alignment.png`). It estimates the run's stretch also from the text alone (the run's right edge, the width its advances give), and accepts a single vote when the library saw the drawing 3 times or more. Most of the new units carry a final ya («لى», «بى», «فى», «ـبى»). In use: «لله» 15 times at a median agreement of 0.99; «ـبر» 18 at 0.94; «لى» 12 at 0.94; «ـبى» 12 at 0.93. Two single-vote units are wrong by eye (tooth + tooth, #190 and #162, are ha-like wedges), each used once or twice. Names now accumulate across passes: a unit typed whole casts no vote for itself, and the second pass first lost the earlier units until the merge was added.

The width rule was added after the first pass named a ha's head (#20) "ha first" and a sin's last tooth (#23) "sin first". It says how wide the text says the letter is.

**Masters checked against the print** (`masters_rejected.json`). A master whose median agreement over its uses (4 at least) is under the bar is dropped from its form, but only while the form keeps another master. The last master of a form is kept: its failures point at a fused unit the alphabet lacks, not at a wrong name. Dropped: tooth middle #66, final ya #14 (a tooth), nun last #1442, alif last #127, kaf first #293, #483, #663, final mim #113, #200.

The first version of this rule dropped every master of a form in turn (all three kaf-first masters, both final ya, nun last #36). Those failures came from fused neighbours and from a test that counted a neighbour's error against a body.

**Body inks by rule, learned from the print** (`src/dev/body_ink_survey.py`, rules in `src/textfirst_inks.py`). Counted on the typed bodies' photo colour:

| What the text says | Print |
|---|---|
| nun or mim with shadda | red (nun 36 of 42, mim 17 of 19) |
| nun sakin before an ikhfa letter | red, 37 of 38 |
| nun sakin before lam or ra | grey, 4 of 4 |
| nun sakin before ya, nun, mim, waw | grey, 5 of 7 |
| nun sakin before ba | grey, 1 of 1 |
| mim sakin before mim | grey, 3 of 3 |
| mim sakin before ba | red, 2 of 2 |
| qalqala letter with sukun | red, 26 of 30 |
| qalqala letter at a stop | red, 5 of 5 |
| ra with kasra | pale, 12 of 18 |
| a word starting with ya, nun, mim or waw after a tanwin or nun sakin | red: the letter receiving the ghunna, e.g. the ya of «يومئذ» after «وجوهٌ» |
| nun or mim sakin otherwise | black (14 of 14, 42 of 42) |

I looked at the doubtful cases in the photo. The "ra with kasra" printed black (4 of the 6) are pale in the print, and my measure read their dark edge. The nun of «نّاضرة» is red, as the rule says. The final ى before the rosettes is black: the typed body sat on the rosette's grey ring. A body is now written in its rule's ink. The photo's class is only checked against it: 58 bodies differ, mostly where the body is placed badly.

**Pictures:**
- `review/2026-11-12f/page_p578_L01-04_x1400-2844_z2.png` and `..._x0-1450_z2.png`: page 578 lines 1 to 4, the photo on the left, written from the text alone on the right. Red frames mark bodies under the bar. Blue marks what the pipeline traced where no master exists (it catches little: the trace's outlines are whole words).
- In it, the nun of «مَن» is a grey nun from the alphabet, smooth, joined to a black mim. The ya of «يومئذ» is red, the qaf of «بالساق» red.
- The ha family is missing (the ح of «تحبون», the ج of «العاجلة» and «وجوه»), and so are the final ى of «إلى» and «التراقي» and the kaf of «كلا».

**My mistakes tonight, found and fixed** (each fix re-run):
- The first cost charged a body only for mismatch near itself, so a tooth standing in for a ya won by being small. It is now the line's whole squared error.
- The test box counted neighbours' errors against a body.
- Join strokes were not in the attribution.
- The "unexplained ink" first counted the rosettes and the page frame (43 %, then 25 %, now 20 % of the letter zone).
- A learning pass read the names file it was writing, and a failed patch let it overwrite the good file. It was restored from the copy kept just before. A learning pass now refuses to read its own output unless told.
- Port-less forms stood on their ink's bottom.
- The letter-to-marks walk drifted where the text holds a small hamza piece.

**The alphabet weighed by the whole book** (`src/dev/alphabet_worklist.py` → `review/2026-11-12f/alphabet_worklist.md`, from the census of all 603 pages' text):
- At most 80 % of the book's 322,534 letters have a form that typed well on the five pages (80 % or more of 5 or more uses agreeing). This is an upper bound, since a form can still fail in a context it has no master for.
- 15 % have a form that typed poorly; 5 % have no master.
- The contexts failing most here, with their count in the book: kaf middle before mim («ـكم», 15 of 15 failing, 2,197 in the book), tooth first before ha (10 of 10, 1,408), kaf first before alif (10 of 11, 880), kaf middle before tooth (8 of 8, 629).
- The pipeline wrote these from its own trace: the library has no drawing for them. The cut parts exist (`out_parts_w`, with their fields and ports relative to the part's centre, `parts.py` 462). Making masters of them is the next step: the sharpest copy, its witnesses, the name by alignment. I did not start it tonight, because one long part's port values do not yet fit my reading of them (page 394 line 1, part 44: both ports on the same side of its centre).

**Not done:**
- The alphabet's missing units. On five pages each fused pair has too few copies to name. The other pages (375 lines on E:) are not ruled, and the aligner needs a ruled baseline.
- Joins take black. The ink of a join between a black and a grey letter is not measured.
- Pale bodies are drawn as fill and edge, from masters learned in black.
- Rosettes are not drawn.
- The test does not yet compare a body's height and width with the print's within the 1 mm margin, beyond the agreement.
- Nothing is in the viewer, and the owner has not looked.

## 13 November morning: the book's own rules, and the first page of option (a)

**The owner's answers:**
- the marks look fine;
- «أمةٍ شهيدا» is red in the book;
- pale before a wasl is a rule (pages 577, 276, 259);
- the ra of «بِقَٰدِرٍ» is pale because it is «مرققة», and the sukun of «عليك» is pale;
- the margins are to be judged once a whole page is written;
- go with option (a).

**The book's own rules.** I read the 16 photos of the book's appendix (`work/mushaf-photos-2017/appendix2017/`) and wrote them up in `MUSHAF_BOOK_RULES_2026-11-13.md`, with what the print showed when they were applied. I should have started from these instead of counting colours on the pages. The rules now give the inks:
- grey for letters merged into the next one;
- red for ghunna (including the receiving letter) and qalqala;
- pale for a light ra, the light lam of «الله», the lin sukun at a stop, and the tanwin before a wasl;
- red for the small mim of iqlab.
The photo only checks them. Marks: no difference left (the one, «أمةٍ شهيدا», is the photo's error). Letters: 48 differences, mostly on badly placed bodies; every one I looked at is my measure, not the print.

**Option (a), page 43 (photo IMG20261031085405), `out/run_newpage.sh`:** photo and vector stage for all 15 lines went through (about 9 min). The re-ruling did not converge (lines 13 to 15 moved 24 to 41 px each round), and I stopped the chain before writing. The cause:
- The owner's thumb covers the frame's bottom-right corner in this photo. The frame was traced 214 px too high there, the page map is skewed, and each line's strip sits up to a quarter-line too high on the right.
- So the rosettes are cut off at the strip's bottom and none is found (the detector scores 0.31 against 0.75 on page 578), and the bottom lines cannot settle.
- The five pages came from the later retakes (frames up to 7,807 px); the original photos (4416×5888) are held by hand.
- The ruling saved before (`out/ruling.before_newpages_20261113.pkl`) is kept; page 43's own entry in `out/ruling.pkl` is from this failed run.

Next for (a): trace the frame so that a covered corner is rebuilt from the three seen ones and the straight edges (the photo stage, `page.find_frame2`), check it on page 43, then run the census pages that have a known photo (4, 37, 43, 150, 232, 346, 508, 530, 592).

## 13 November late morning: finishing the five written pages first

The owner asked why I had moved to new pages while the written ones still had errors. They were right: the five pages come first. Option (a) waits until they are finished, and then it needs the photo fitted to the book's fixed page template.

**Drawings for the missing forms, from the five pages' own copies** (`src/textfirst_learn_pages.py`). The forms the alphabet lacks or draws wrong are typed free: the ha family, the kaf forms, final mim and ya, the first tooth, and a few letters standing alone. Each copy found on the pages is compared with the others. The drawing is the sharpest copy the others vouch for: one per variant, and a variant needs two copies at least.

Three mistakes in the first version, each found by looking at the copies:
1. **The "blobs" were slivers.** A free stretch costs nothing, so the typing shrinks it to its least width (15 px, every one on page 578 lines 1 and 2). The space goes to the gaps, and the "copy" was a corner of a neighbour (the jim of «الزوجين» came out as a piece of the waw). Now the stretch comes from the drawn neighbours: the left port of the letter read before, and the right port of the letter read after. An open end (a word's start, a letter alone) is found by the ink, within 2.2 times the text's advance. Next to a letter with no drawing, the copy is left out (75 such stretches).
2. **The copies were the old drawings.** I cut them from the written record's layers. On page 578 line 1, 83 of that record's 106 pieces are the old library's shapes ("whole") and 12 are "bent"; only 11 are the photo's own. The copies agreed with each other partly because they were the same old drawing. Now they come from the vector stage's trace of the photo (`out_traced`), moved into the written frame the way milestone 1 does it: across by the line's squeeze, down by the ruling's bend. No shift is left on four lines checked (p578 L8, p394 L6, p301 L12, p104 L3).
3. **Ports.** The port was looked for at the neighbour's own column, inside the neighbour's masked ink, so the first teeth had no port. Its height was then read at the join's tapered tip (0.4 px). Now the port sits at the join's real end, with its height read 4 px further in: 13 to 19 px, like the library's.

Result: 302 copies, 25 forms or runs, 36 drawings. The copies now agree with each other far better than the first version's: final mim 0.79 (12 copies; it was 0.28), final kaf 0.90 and 0.72, first ha 0.74 (it was 0.26). The first tooth falls into 7 variants: its shape depends on the next letter. Doubts:
- #60004 (a small blob, 10 copies agreeing at 0.89) and #60005 (a flat wedge) may be cut pieces, not teeth;
- #60006 carries a neighbour's thin stroke;
- 9 drawings stand on one copy (forms seen once on these pages), flagged and vouched for by nothing.

**Inks found wrong on the way, and fixed:**
- **A fused unit was always black** (the unit carried no ink). 18 of the 114 units on the five pages join letters of two inks: the red ba of «صبرا», «خبرا», «إبراهيم»; the pale lam of «لله» (five times); the red nun of «إنّي»-type words (four times). A unit is now typed only where its letters share one ink. Elsewhere the letters are typed one by one, each in its own ink (`units_for`). Doubt: «لله» is a ligature in the print, and the single letters may not fit it.
- **Joins were all black.** Measured on the print (`src/dev/join_ink_survey.py`, joins between two well-typed letters): a join takes the ink of the letter it leaves in reading order. Leaving a red letter, it is red in 37 of 39; entering a red letter, black in 28 of 28; entering a pale letter, black in 5 of 5. Leaving a pale or grey letter: no sample, so the same rule is assumed.
- **Rosettes were not drawn.** The page now draws the fitted rosette (`src/rosette.py`: the grey and pink one after a verse, the dark one after a surah's last verse) where the written record placed it. Doubt: its number is still the photo's own trace; there is no digit alphabet yet.
- **The pale letter's edge:** drawn as in the book, a thin dark edge round the pink (seen at 4x on «بِقَٰدِرٍ»).

**Round 2 and the typing (10:15 to 10:35).**
- Copies are now compared as the body test compares a body with the photo: ink within 1 px of the other's ink, with the same bar of 0.8. Plain overlap over union punished the camera's stroke-width differences too hard. The first tooth then falls into 4 variants instead of 7.
- A joined side of a copy ends in a 6 px stub at its port. The flat join beyond it is the line's justification, and the typing draws it between the ports. My first rule for "flat" (ink no higher than 20 px over the baseline) ate the first tooth's tick, so its main variant came out as a small block. Now the limit is 17 px, the join's own height, and the first tooth agrees at a median of 0.967.
- Round 2 frees again the forms that still fail. It also frees every letter joined to a following ha, which the print stands on the ha's head, so that the pair is learned whole: lam+ha («الحقّ», 4 copies at 0.96), and tooth+ha, sin+ha, sad+ha.
- Scripts: `src/textfirst_learn_pages.py` (round 2: `VPOC_ROUND2=REPORT`), `out/run_round2.sh REPORT NAME` (extract the five pages side by side, choose, type, merge the reports), `src/dev/compare_reports.py OLD NEW` (counts with each drawing's own source spot left out), `src/dev/fail_tiles.py REPORT` (close-ups of the failures whose neighbours pass).

| Five pages | run15 (13 Nov, morning) | run18 (now) |
|---|---|---|
| bodies (source spots left out) | 2,565 | 2,548 |
| failing the photo | 280 | 235 |
| with no drawing | 126 | 4 |
| agreeing at 0.8 or more | 88.5 % | 90.8 % |

Drawings from the pages, away from their source spot: first tooth 165 uses (median 0.967), first ha 39 (0.926), final mim 36 (0.952), final kaf 19 (0.915). Weak: first kaf and middle kaf (half to two thirds agree well), final ya (two thirds).

**What the pages show at 1x and 4x (`review/2026-11-12f/page_TAG_z1.jpg`):** every page is written from the text, with marks, rosettes and inks by the book's rules. It is not yet "no difference at 4x". Of the 235 failures, half sit beside a failing neighbour. The rest fall into these kinds (`fail_tiles.png`):
1. **Stretched letters (kashida).** The print justifies a line by stretching letters: the kaf's base and top stroke («عليـــكم», «لكـــم», «كـــلّ», «شركـــاء», «كـأس»), the sin, the join. My drawings have a fixed width, so a stretched kaf loses its top stroke and a stretched word breaks apart (page 394; page 578 lines 14 and 15). This is the largest kind left.
2. **Shapes that change with the letter before them.** The final ya's swash after sin or ghayn («عيسى», «فبغى»); the flat final mim («جهنّم»); the first kaf with a long base.
3. **Placement.** Some alifs and waws stand off their print («إنّا», «وءاتوا», «وكذّبوا»).
4. **Fused groups seen once on five pages:** the fa on the ha («فخلق», «فجعلناه»: two copies, the second stretched 25 %, so two variants of one copy each), «إنّك». Nothing vouches for them: they need more pages, or the owner's photo.

**Doubts, written down** (the first two settled at 11:00, below):
- «لله» is now typed letter by letter (its lam pale). Whether single letters fit the print's ligature is not checked at 4x.
- A join leaving a pale or grey letter takes that ink by assumption: no sample on the five pages.
- The rosettes' numbers are still the photo's own trace.
- The surah heading and the basmala band (page 578, lines 9 and 10) are not drawn: their own process, not begun.
- 9 drawings stand on one copy (forms seen once on these pages).

## Next

1. (Done at 19:13, above.) One coherent copy with a manifest, and run scripts that stop on a failed job.
2. Rule the five pages with the endpoint decision (`PY=<python 3.14> bash out/run_rerule.sh`). Convergence means two rounds in a row with no line moving more than 0.5 px, at most five rounds.
3. Write page 578 with the optimized chain. Show lines 1, 2 and 6 whole, old (03:55) beside new, with every end enlarged.
4. SNAP (typing on the baseline) only after its two bugs (findings 7 and 9) are fixed. Then show line 2 both ways, as promised in the handoff.

## 13 November, 11:00: the doubts settled from the photos already taken

The owner offered targeted photos (a few words or a line) to settle a specific doubt, never a retake of the book. Each doubt was first looked at in the photos already taken, at 4x on the five pages' bands, or at 10x on the camera originals of other pages (`work/mushaf-photos-2017/originals`, every page laid on its scan, read only). None needed a new photo:
- **The light lam of «الله»:** the letter is black; the book shows the light lam on its marks (shadda, fatha, the full kasra before it), pale. The rule was wrong: it coloured the letter. Fixed in `textfirst_inks.word_inks` and `allah_light`, and in `textfirst_marks`. «لله» is again one drawing in one ink.
- **A join leaving a grey letter is grey:** page 6 line 7, «أَنۢبَأَهُم», at 10x.
- **The qalqala ba before a ra is red** («صبرا», «خبرا», «بالصبر»); the nun of «نّاضرة» is red. My measure was wrong, not the rule.
- Found on the way, over the whole text: the article's lam after «وَلِـ», «فَلِـ» was greyed, and the ain of «فَنِعٜمَّا» (ikhtilas) was merged. Merging is now limited to the appendix's pairs and a letter into itself.

`MUSHAF_BOOK_RULES_2026-11-13.md` carries the corrections (Letters, Marks, Joins, "Checked at 4x").

run19 (the five pages typed again with the corrected rules): ink differences fell from 62 to 56, failing the photo 233. The ink differences left are my measure on misplaced bodies (page 394) or on thin pale strokes.

## 13 November, noon: does the ink weight vary from line to line? (with the owner)

The owner sees, in the book, line 5 of page 104 («قبل ورسلا لم نقصصهم عليك...») sharper and bolder than line 4, and asked whether the calligrapher did it on purpose or by human inconsistency. Two new photos (OnePlus, 13 Nov 11:15 full page and 11:16 bottom half, pulled read-only to the scratchpad `photos_1113/`), plus the 11 Nov retake of page 104. **Never the scan:** the owner says it is heavily processed, and its edge sharpness was identical on every line (`memory: never-use-the-scans`).

Measured, each photo in its own frame (the full photo levelled by its text lines; the bottom photo laid on it, photo to photo; scripts `photos_1113/stems3.py`):
- **Width of the upright stems** (alif, lam, kaf), from the ink integral across the stroke, in thousandths of the line pitch: line 4 = 27.1, line 5 = 27.8 (+3 %). Over the page, the two photos of 13 Nov do not agree on which lines are wider (they differ by up to 10 % between photos), so no line-to-line width pattern stands out from the measurement's noise.
- **Blackness** (the ink's lightness over the paper's, lower = blacker): line 4 = 0.238 and line 5 = 0.193 in the 13 Nov photo; 0.175 and 0.079 in the 11 Nov retake. Both photos, taken on different days, put line 5 much blacker than line 4, and lines 2 to 4 are the greyest of the page in both. Elsewhere the two photos differ (lighting, focus), so a single photo's blackness carries the camera too.

My reading (with doubt): the stroke **widths** are the calligrapher's and do not change between lines 4 and 5; what changes is how much **ink** the press laid there. An offset plate is all or nothing: the calligrapher's pen could only make strokes wider or narrower, never greyer. A denser ink film looks blacker, sharper and bolder to the eye. So it is likely neither intention nor the calligrapher's inconsistency, but the printing. Not yet excluded: a crease or glare on the paper above line 5. The owner's test: tilt the book under the light; if line 4 stays greyer from every angle, it is the ink.

For the process:
- The drawings keep one solid black, as decided ([mushaf-solid-smooth-symbols]): the line-to-line density is not drawn.
- The photo colour test must judge a letter's ink against its own line's black, not a page-wide level. On page 394, black letters read grey because that page's ink is lighter. To do.
- The grey join (page 6) re-checked in the original photo's own frame (IMG20261030153456, 8x, no scan): grey up to the ba's tooth; and the red mim of «فلمّا» carries its red to the alif's foot.

**The owner's tilt test (13 Nov):** "line 4 does not change if i change the angle". Not glare: the press laid less ink on lines 2 to 4 of page 104. Settled: the ink's density varies from line to line (the printing); the stroke widths do not (the calligrapher's pen). The drawings keep one solid black; the photo test judges ink against its own line's black.

**The owner's direction on weight (13 Nov, "leaning towards"):** the calligrapher's plate without the press's variations. Every letter is drawn at one book-wide stroke weight; the line-to-line ink density is not drawn. The plan:
1. measure each drawing's stroke width (thousandths of the line pitch) and bring all drawings to the book's typical width, since a drawing cut from a heavily inked line comes out bolder;
2. the colour test compares a letter's ink with its own line's black;
3. measure width line by line on the other written pages, two photos each, and show the owner any line wider in both beyond the noise.
Not started: the owner asked to wait.

## 13 November afternoon: the drawings at the print's weight, the ink measured faithfully

The owner: "go ahead with the 3 steps", with subagents allowed (Opus 5.5, extra effort). The colour test and the line-by-line widths went to two agents; the even weight was done here. All runs in their own folders (`review/2026-11-13-*`, set by the new `VPOC_OUT_DIR`); the main folder `review/2026-11-12f` is untouched.

**The drawings were bolder than the print** (`src/dev/stroke_weight.py`, `src/dev/mark_weight.py`). Each stroke was measured at half its own darkness, on the five pages' photo bands:
- the print's upright stems are 8.9 page px book-wide (pages 8.3 to 9.3);
- the letters' drawings measure 10.2 to 10.7 px;
- the black marks measure 10.0 px drawn against 7.8 printed, the red marks 12.8 against 10.2.

Seen at 8x on alifs: the drawn outline sits outside the printed edge on both sides. The tracer that made the alphabet set every edge about 0.6 to 1.1 px too far out. This is what the owner saw at 4x ("my letters look bolder"); my earlier answer, that the areas matched, compared against a looser ink edge and was wrong.

**Thinning** (`src/thin.py`, `out/drawing_weight.json`):
- A letter drawing whose stems are measured is brought to 8.9 px; any other is thinned by the uses-weighted median, 0.87 px per side. Black and red marks are thinned by 1.11 px per side.
- No part loses more than a quarter of its own thickness per side (rings and hairlines keep their shape).
- The anchors (ports, ink bottom) are read from the drawing as it was, so no letter moves; the joins thin with their letters.
- Grey and pale marks are not thinned: the measure does not hold for them, because at half depth only a pale mark's thin dark edge counts. Thinning them broke the pale kasras of «بِاللَّهِ» and «لِلَّهِ» (overlap 0.86 to 0.50). To measure later, from their outer edge.
- `VPOC_NO_WEIGHT=1` restores the drawings as they were.

**The ink map** (`textfirst_bodies.ink_map`, which feeds the typing and the tests). Before, the ink was a fixed colour distance from one paper colour per band; its 0.5 cut lay outside the stroke's half depth on well-inked lines, which hid the drawings' boldness, and inside it on lightly inked ones. Now:
- each stroke is measured against its own darkness (the edge at half its depth);
- the paper is estimated where each pixel is. The colour-test agent found page 394's line ends lying in the spine's shadow: the paper darkens there, and the old map counted it as ink.
- `VPOC_INK_ABS=1` restores the old map.

**The colour test** (the agent's work, in `photo_ink` and `test_line`): grey versus black is now judged by the position between the line's own black and its paper, t = (L50 - Lblack)/(Lpaper - Lblack); grey from t 0.40 and pale from t 0.25, both set from the five pages' well-placed bodies. The agent's findings:
- The line's black ranges from 0.065 to 0.387 of the paper.
- Five red letters read black because their body's core is mostly the black join beneath (the print reds only the tooth); a share-of-red-pixels test would catch them. Not done.
- The ya of «عليك» / «إليك» at a stop (p104 L05, L08) is printed pale, and the rules have no pale case for the letter, only for its sukun. To check at 4x.
- «ٱلنَّارِۖ» (p007 L03): the ra with a kasra before a stop sign is printed black (the stop reading, a heavy ra after an alif). To check against more cases before it becomes a rule.

**Five pages, typed again** (`review/2026-11-13-weight4`):

| | run19 (morning) | now |
|---|---|---|
| failing the photo | 234 | 206 |
| agreeing at 0.8 or more | 90.8 % | 91.9 % |
| drawn ink on paper / print uncovered (medians) | 1.8 % / 3.8 % | 3.0 % / 2.7 % (balanced) |
| colour differences | 56 | 35 |

Page 394 changed most (82 failing to 32). Marks: 12 fail the text-first checks: 10 long fathas over stretched words (the print's fatha is about 20 px longer than the drawing; kashida work) and the 2 known colour cases. Their overlap with the photo rose from about 0.78 to 0.85-0.88.

Seen on page 394 at 1x (weight4): the hizb marker inside a line (line 11, the medallion «40» before «إِنَّ قَٰرُونَ») is not drawn; the typing leaves its gap. A drawing of its own is needed, like the rosettes.

**Line-by-line pen width, two or more photos per page** (the line-width agent; `scratchpad/photos_1113/step3/`, tables and crops there). The photos per page: the 11 Nov retake and a 30 Oct camera original; for page 104 also the two 13 Nov photos. Measured as each line's upright-stem width over its page's median line, in each photo's own frame. The agent's method changes from stems3: stems found on a copy slanted to the alif's lean; rosettes left out; widths in linear light too.
- No line's pen width differs from its page beyond the noise: the largest z is 2.6, none reaches 3, and 1 to 3 lines above z 2 are expected by chance among 68.
- A line about 10 % different would likely have shown; 5 to 9 % cannot be told from noise. The noise comes from the photo (3.5 to 7 % per photo), the few stems per line (2 to 9 %), and drifts across the 30 Oct photos (about 10 %, top to bottom).
- Page 104 lines 4 and 5 (the owner's case): line 5 over line 4 is +6 %, -5 %, +6 % in three photos. No width difference; line 5 is blacker in the retake and the 13 Nov photo.
- Settled with the owner's choice: the pen's weight is one book-wide width, and the drawings are brought to it.
- Seen on the crops: the ya of «إِلَيْكَۖ» (page 104 line 8) is pale pink in all four photos. At a stop, the book colours the lin letter itself, not only its sukun (the colour agent found the same on p104 L05). A rule to add after checking the appendix (م9: «خوف», «البيت», «الصيف»).

## 13 November: the lin letter at a stop, and the dots (owner: "Yes, check and add")

- **The appendix, م9** (photo 08), section «مدّ اللين»: «وأبرزناه باللون», with a pale pink swatch. Its examples «خَوْفٌ», «الْبَيْتُ», «الصَّيْفُ» show the waw or ya itself pale, with its sukun.
- **On the five pages:** 3 lin letters at a stop, all with the ya pale (body, dots and sukun) at 4x: «عَلَيْكَۚ» (p104 L5), «إِلَيْكَۖ» (p104 L8, p394 L14). The 58 other sakin و/ي after a fatha are not at a stop; those looked at are black («إِلَيْكَ» p104 L1, «أَوْحَيْنَا»).
- **Rule added** (`textfirst_inks.word_inks`): the lin letter at a stop is pale (same condition as `lin_sukun`).
- **Dots:** they now take their letter's ink by rule (`textfirst_marks.py`). 929 of 929 dots on the five pages agree with the print: 805 black, 110 red, 11 grey, 3 pale.
- **Typed again** (`review/2026-11-13-weight5`): 206 failing, 91.9 % agreeing (unchanged); colour differences 36. The ya of «عَلَيْكَۚ» now matches. The two «إِلَيْكَۖ» read black in the photo test: their bodies are typed slightly off (agreement 0.77-0.78), partly on the black lam beside them. At 4x they are pale; the rule stands, the test's reading is wrong there.

## 13 November evening: stretched letters (kashida), first part (owner: "yes")

**What the print does** (seen on the photos):
- A first kaf stretches its **base**, between its small upturned tip and its upright. The slanted top stroke keeps its length («كَمَا», «وَكَلَّمَ» p104, «كَافُورًا» p578). These stretched first kafs are a different shape from the ordinary one, whose slanted stroke spans the whole base.
- A middle kaf in «ـكم» stretches its base **and** a flat top bar together («عَلَيْكُمْ», «لَكُمُ», «بُرْهَٰنَكُمْ», p394).
- The final kaf is never stretched.

**Built** (`textfirst_bodies`):
- A drawing of a first or middle kaf (or a run holding one) stretches at `stretch_region`: its longest run of columns that are the base alone, or the base under a flat bar (drifting under about 7°). Those columns are repeated L page px; the rest stays as drawn. Ports to the right of the cut move with it.
- The typing tries L in `STRETCH` (0 to 250 px), and each added px is paid `STRETCH_PAY` = 0.6 of what a perfectly matched base column earns. Unpaid, the typing stretched «كَمَا» 180 px onto the final kaf of «إِلَيْكَ».
- The stretched version is a candidate of its own beside the unstretched one. Taking the best of both at each place first made 21 lines worse: the unstretched kaf was lost where a stretch scored better on its own ink.
- Pictures, the test and the joins follow the stretch (`template(did, s, sy, L)`, `outline(did, L)`). Switches: `VPOC_NO_STRETCH=1`, `VPOC_STRETCH_PAY`.

**Learning the stretched kafs** (`textfirst_learn_pages`): the width rule had thrown out every stretched copy. For kaf forms the copies are now kept, and their stretchable part is cut down to `CANON` = 8 px, with the two ends realigned so no step is left. Copies stretched by different lengths then compare: two stretched first-kaf variants were accepted, 5 and 4 copies at 0.87 and 0.88. The re-learning also split the first tooth into doubtful variants (+25 failures), so only the kaf forms are taken from it (`out/merge_kaf_drawings.py`: the morning's drawings, plus the re-learned kaf forms, ids +1000).

**Five pages** (`review/2026-11-13-stretch5`): 196 failing (206 without stretch), 92.3 % agreeing. Stretched: «كَانَ» (2), «كَمَا», «وَكَلَّمَ», «كَافِرِۢ», «تَكْفُرُواْ», «كُلِّ», at 0.86 to 0.97. Failing first kafs went from 13 to 4. Before/after: `review/2026-11-13-stretch5/kaf_stretch_before_after.jpg`.

**Not yet:**
- The flat «ـكم» with its long top bar is never chosen; the stacked «ـكم» comes with a long join instead (p394 L1, L3, L5, L6, L9). The flat drawing's stretchable base runs into its incoming join at the edge, which `stretch_region` now excludes, and its top is too short to reproduce the print's long flat bar.
- «شُرَكَآءِىَ» (p394 L7) is still broken.
- The fatha over a stretched word is not stretched yet (10 'length' failures among the marks).

**Continued (owner: "Yes, continue"):**
- **The stretched middle kaf's shape** (seen at 3x on p394): a long horizontal loop, «⊂». The base and a flat top bar run parallel, joined by a rounded turn at the right (next to the previous letter), and open at the left, where the base flows into the mim. Not the ordinary kaf with a slanted top.
- **Learned whole with the letter before** (`VPOC_R2_BEFORE=ha,kaf`): a letter joined to a following kaf is freed with it, so «ـيكم», «ـلكم», «ـيك», «ـلك» are learned as one piece. New and vouched: «عَلَيْكَ» (4 copies, 0.97), the «ـلك» of «ذَٰلِكَ» (2, 0.89), the stretched «عَلَيْكُمْ» of p394 (2, 0.84).
- `stretch_region` now prefers a flat bar over the base (slope under 0.15, at least 6 px) to the base alone, and never takes a run touching a drawing's ink ends.
- `out/merge_kaf_drawings.py` takes the re-learned drawings for kaf forms and any run holding a kaf, and keeps a morning drawing wherever the new set has none for that form. Without that, the middle kaf alone had lost its drawings: 18 letters with none.
- **Five pages** (`review/2026-11-13-stretch7`): 190 failing with each drawing's own source spot left out (206 without stretch), 92.4 % agreeing, 4 letters with no drawing. 18 kafs stretched, most fitting at 0.84 to 0.98.

**Still wrong** (p394, `review/2026-11-13-stretch7/page_p394_L01-09_written.jpg`):
- «عَلَيْكُمْ» (L1, L3) and «لَكُمُ» (L5) are drawn without the kaf's top bar. Cause: the learner cuts join strokes at a copy's edge, and the kaf's rounded turn sits there. Severed from the base, the bar becomes a second piece, and "a letter's body is its largest piece" drops it. Next: for a stretchable kaf, keep a second large piece lying over the base, and do not cut the join rows across the kaf's turn.
- «شُرَكَآءِىَ» (L7) is still broken.
- Fathas over stretched words are not lengthened yet.

## 13 November, late evening: the flat «ـكم», «شُرَكَآءِىَ», the lone hamza, the fatha's length (owner: "Yes, continue")

**Correction to the note above:** the copies did keep the kaf's bar; the debug masks show it whole. The «ـكم» failed for these reasons, each fixed:

1. **The base was looked for in the wrong place.** `stretch_region` looked for the base in a band around the ruled baseline. On p394 the joins hang 3 to 21 px under the ruled line, so the base fell out of the band, and «لَكُمُ» was cut in its bar alone. The learner now takes a copy's base from its own ink: the 85th percentile of the bottoms of its lowest strokes no thicker than a join. The median was wrong too: on an upright kaf most columns are its long slanted top. In the typing, the base is judged by its bottom edge.
2. **What stretches.** The print stretches the flat kaf past its head: the slanted head keeps its shape at the left end, and only the bar and the base to its right lengthen (p394 L1 against p007 L4, the same word stretched and not). I briefly let columns with three strokes (head, bar, base) stretch; that stretched the head, and I reverted it.
3. **How it stretches: a ramp, not a repeated column.** The print's bar rises gently from the head to the turn, away from the base. One repeated column left the bar flat and 5 px under the print over 125 px, and the typing stopped at a 46 px stretch where the print has 135. The learner now rebuilds a stretched copy's region as a straight ramp of 8 px: each stroke runs from the region's first column to its last, at the thickness of the region's usual column (`textfirst_bodies.ramp_columns`). The drawing stores the ramp's columns (`stretch_join`); the typing draws the same ramp longer (`stretched_field`), so the rise comes back with the length.
   - Two earlier versions failed. The first moved the cut's right part to make the lowest strokes meet, which put the flat «لَكُمُ» 8 px off its own print. The second left the two parts unmoved, and the thinning ate the 13 px step between them, bar and base.
4. **«ـكم» learned on its own.** An older drawing (#60051) had been learned from p394 L1 before stretched copies could be read: a long base and a mim, without the kaf's head and bar. At its own source spot it scored well, so it was chosen there. Now every copy of a tooth or a lam + «ـكم» is also cut at the join between them (`textfirst_learn_pages.tail_copy`), so the «ـكم» of different words vouch for one drawing.
   - Flat «ـكم»: 5 copies at 0.83 (p394 «عَلَيْكُمُ» ×2, «لَكُمُ», «وَلَعَلَّكُمْ», «بُرْهَٰنَكُمْ»).
   - Upright «ـكم»: 2 copies at 0.90 (p104).
   - The stacked «عَلَيْكُمْ» of p007, where tooth and kaf are fused with no join between them, stays a run.
   - `out/merge_kaf_drawings.py` keeps a morning drawing beside the re-learned ones unless it was learned from a copy now known to be stretched (#60051), or a re-learned drawing of its form comes from the same spot. Without that, the stacked «ـكم» (#60050) had gone, and 7 letters failed.

**The lone hamza on the line** («شُرَكَآءِىَ», «وَءَاتَيْنَا», «شَىْءٍ», «جَآءَكُمُ»...) was drawn by neither stage. The marks' inventory gives it no token, and the typing skipped it as a "small piece". There are 16 on the five pages, all missing until now. It is now a body (form `hamza alone`), learned from its own copies: 8 of 8 agree at 1.00, and the 16 are typed at 0.98 to 1.00.

**The fatha's length.** The 10 'length' failures were a symptom: the commonest fatha drawing was short everywhere. The shortfall was 7.6 px (median) before the thinning and 10.9 px after it (eroding a tapered stroke pulls its tips back more than its sides).
- **Change:** a fatha or kasra whose print is more than 8 px longer than its drawing now also tries the drawing lengthened along its own axis: both tapered ends kept, the middle cross-section swept across the gap, in 2 px steps (`textfirst_marks.lengthened`). The photo fit chooses as before.
- **Result:** 840 of 1,106 fathas and 41 of 373 kasras took a longer version, mostly by 8 to 12 px; over stretched letters by 20 to 24 px. The fatha length is now 1.8 px short (median), and agreement rose from 0.946 to 0.998, with none worse. Marks failing: 2 of 3,755 (ink-photo, p394).
- Previous marks state: `review/2026-11-12e/before_long_fatha/`.

**Five pages** (`review/2026-11-13-stretch11`, marks with the longer fathas):
- 187 letters fail with each drawing's own source spot left out (stretch7: 190; weight5, before any stretch: 206), 92.6 % agree at 0.8 or more, 4 have no drawing.
- On p394 (`review/2026-11-13-stretch11/kaf_hamza_before_after_p394.jpg`: photo, before, now): «عَلَيْكُمُ» (L1, L3) and «لَكُمُ» (L5) are drawn with their flat kaf (head, long bar, base), where before they had a base and no kaf. «شُرَكَآءِىَ» (L7) has its kaf stretched 150 px (the print's is about 135) and its hamza.

**Still wrong:**
- «بُرْهَٰنَكُمْ» (p394 L9) takes the flat «ـكم» at 180 px but agrees only 0.775.
- «كَانَ» (p578 L15) now fails at 0.774: the stretched first-kaf variant (9 copies) is now drawn from «وَكَفَىٰ» (p104 L9), no longer from «كَانَ» (p394 L10).
- **Vertical placement** (new finding, not fixed): about 40 % of joined letters sit at the ±4 px limit of their vertical shift (`DY`), in both directions and scattered along each line. «لَكُمُ» on p394 L5 fits the print best 12 px lower than the typing may put it. At 4x, 4 px or more shows. The next step is a baseline per line from the print's own joins and bases, instead of the ruled line ± 4 px. That changes every letter, so it waits for the owner's word.
- Drawing ids change with every learning run (the merge adds 1000). Nothing may be keyed by them across runs.

## 13 November, night: the history reviewed, and E1 (the checks tested)

- **The review.** A review of all 18 attempts since 27 October is in `poc-review-2026-11-13/MUSHAF_POC_REVIEW_2026-11-13.md`. Two outside reviews (GPT-6 Astra, Claude Fable 5.2), three rounds, took it into account. All agree: test the checks first, then the owner's policy and calibration, then a locked pilot.
- **E1** (owner: "Start both"): `mushaf-vector-poc-backup-2026-11-12/review/2026-11-13-e1/E1_REPORT.md`.
  - The per-letter test used until tonight catches **20 %** of 216 planted defects. It passes the headless ain (drawing #77) all three times it is used. It is retired as a quality measure, and every "failing letters" figure above is void as a measure of quality.
  - Uncovered or extra ink without attribution, plus edge distance, plus colour by strips, catch **91 %**. Their false alarms are not measured yet.
- **The drawing audit:**
  - 7 drawings in use are not the letter they are filed as: #77, #28, #60037, #263, #153, #135 and #87, about 51 uses on the five pages.
  - 6 more are suspect.
- **The quarantine applied** (owner: "continue"): the 7 drawings are out (`out/masters_quarantine.json`), and the five pages were retyped into `mushaf-vector-poc-backup-2026-11-12/review/2026-11-13-q1`. All 51 uses are real letter shapes now. Uncovered photo ink went down 3 % and drawn ink on paper up 6 % (the replacement final mim #60047 is bolder than the print's). Details: `E1_REPORT.md` section 6.
- **E2 prepared** (owner: "prepare e2"): the folder is `mushaf-vector-poc-backup-2026-11-12/review/2026-11-13-e2`, and the page is `e2.html`, published as a private page. Its answers are kept in the page's own store, collection `answers`, one document per item.
  - **Part 1, 14 decisions:**
    - book-wide stroke weight;
    - bend, wear and show-through removed;
    - dots and colours;
    - how much a vowel mark's length may differ;
    - stroke ends and openings kept;
    - the baseline;
    - shapes taken from one occurrence;
    - no averaged drawings;
    - how a page is judged;
    - what the ban on the scans covers;
    - a draft letter asking the publisher for the original files (only the owner can send it);
    - who proofreads;
    - the owner's total time.
  - **Part 2, 24 blind items** in shuffled order. Each item is two drawings side by side, or one that switches when tapped:

    | Change | Items |
    |---|---|
    | No change | 6 |
    | Outline ±0.5 or ±1 px | 5 |
    | Letter moved 1 to 4 px | 7 |
    | Mark shortened 3 to 22 px | 4 |
    | Lower end shortened 3 or 6 px | 2 |

    The answer key is `e2_key.json` and never goes into the page. The page is rebuilt with `build_e2.py`.
  - **Doubt:** the pictures are sized for the app's 4× on the assumption that the page fills the screen width (about 3,000 page pixels across). If the app's 4× is measured differently, the sizes are off by that ratio.
  - **Next:** when the owner has answered, read the answers, map them to the key, set the checks' tolerances from what was seen, and write the policy down.

## 13 November, night: E2 answered; joins, the ra's tail, and three letter families repaired

The owner answered E2 and slept until 05:00 ("until then you can discuss with astra max effort but standard speed"). Astra was consulted three times: rounds 4 to 6, max effort, standard speed.

- **E2** (`mushaf-vector-poc-backup-2026-11-12/review/2026-11-13-e2/E2_REPORT.md`):
  - side by side, the owner saw none of the geometric changes tried;
  - by switching, 1 px of outline and 2 px of placement were seen, and accepted;
  - on 15 of the 24 items the owner wrote, unprompted, about the joins ("ridges", "disjoints") and wrong shapes, so **joins are a gate**;
  - E2 took about 3 hours against the 20 minutes planned.

  Decisions:
  - approved: one book weight; bend, wear and show-through removed; dots and colours; no averaging;
  - vowel marks may differ up to 1 mm; the baseline is where the print puts it;
  - pages are judged both side by side and by switching;
  - reuse only where it can't be seen; the scans: the owner relaxed the rule, but Astra says they are no evidence;
  - the publisher: not now; the owner proofreads (about one day);
  - stroke ends: undecided until a picture (card 1 below).
- **The night's work** (`mushaf-vector-poc-backup-2026-11-12/review/2026-11-13-joins/NIGHT_REPORT.md`):
  - **joins** are bridged from each side's own edges (`src/joins_bridge.py`), with a no-op path; the collar rebuild was shelved;
  - **a ر's tail** may run 70 px under the next piece (`VPOC_TAIL_LO`);
  - **new checks:** C4 (join continuity), C5 (parts a drawing lacks at every use) and C6 (teeth counted on the assembled word);
  - **the learner kept only the largest piece** and cut through a sin's last tooth. Fixed behind switches; sin first and middle, lam-alif last and kaf last re-learned into new files (`out/masters_from_pages.night.pkl`).

  On the five pages, against this morning:
  - uncovered photo ink −12.2 %, ink on paper +2.7 %, edges off 1,839 → 1,795;
  - seams 0 %;
  - initial and medial sins with the photo's tooth count: 23 → 59 of 79.

  Defaults unchanged, nothing committed.
- **Astra round 6:** tonight's state is frozen as an experimental checkpoint (`review/2026-11-13-relearn/MANIFEST.json`), not a validated release.
  - The 10 sin-first "shortfalls" are a check-window artifact: the teeth are present, about 3 px wider than the print.
  - 5 joins keep gaps of 1.5 px or less.
  - Missing parts are caught; for the kaf, complete letters are flagged too, so it needs part-local checks.
- **Astra round 7, the plan for the next session** (NIGHT_REPORT §8):
  1. finish the measurement packet;
  2. one pass on the 5 gaps;
  3. the conditional P/W/O pilot on verified placements.

  In parallel: an overlap-aware reranker, classifying long connectors, quarantining the wrong jim.
- **For the owner at 05:00:** `mushaf-vector-poc-backup-2026-11-12/review/2026-11-13-e3/e3.html`, published as a private page. Three cards:
  - pointed ends;
  - the joins of «قَالَ» and «عِبَادِنَا»;
  - the repaired «رُّسُلࣰا» and «رَبِّكَ».

## 14 November, 04:50: E3 answered, so joins must come from the print

`mushaf-vector-poc-backup-2026-11-12/review/2026-11-13-e3/E3_REPORT.md`.

- **The bridge is rejected.** The owner, on two words, called it thick strokes added on the disjoints, unnatural and ugly. Flat bars were already rejected in E2.
- **The one natural join** (sin into lam-alif) came from a drawing learned whole from the print. So joins must come from the print, as whole joined groups, never synthesized between letters.
- **The kaf's sign and the lam-alif's alif are correct.** The learned sin-lam-alif unit has a broken first tooth, a learner fault.
- **Ends:** unsure. Preserved provisionally.
- **Sunburst** (OpenAI's image model, `gpt-image-2.6-sunburst`, decision delegated to me): it becomes the cleaner of the pilot's O arm (groups from their own occurrence), with every output checked against the photo and the text, and colours from the fixed palette. Tests: `review/2026-11-13-sunburst/SUNBURST_TEST.md`.
- **Astra round 8** was asked how to restructure the pilot around this.
