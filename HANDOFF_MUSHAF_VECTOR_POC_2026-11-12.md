# Handoff: mushaf vector POC

Written 12 November 2026, about 05:20, when the owner stopped the work. It is meant for a session that knows nothing of
this one: the goal, what was done, what worked, what did not, where things stand, and the next step.
The long round-by-round record is `MUSHAF_VECTOR_POC_2026-11-10.md` at the repository's root; this page is enough to
start from.

## 1. The goal

The owner of the TunisianPrayerTimes app wants to ship **a mushaf where zooming works as if it is normal text**: the
pages of their own printed copy (a 2017 printing in the Qaloun reading) as vector drawings, made from their own
photos of the book. Three earlier attempts by other agents failed (an ink reconstruction of page 104, a letter font,
a raster restoration of page 578).

The session goal, set by the owner on 11 November and still in force:

> build a complete alphabet and build a larger POC. there has to be No remaining issues for the POC to be considered done.

**It is not met.** What "right" means to the owner, in their words over the two days:

- A page is right when no difference from the 2017 photo shows at 4x on the phone.
- "A single symbol should have one single smooth solid color and no marks." No grey or white traces, no ink damage
  copied, no stray marks, one ink for one letter.
- A symbol is learned from its sharpest clean copy, never from an average.
- "Is your process aware of what it is drawing?" The process must know what it draws: letters by name, the letters'
  dots as diamonds, the Quranic dots round.
- 12 November: "you will type the verse from the alphabet, and when you type you will respect a baseline."
- The owner does the review rounds themself. In this work their words are "an opinion and never an instruction",
  and "you are the owner, the decision is yours": the session decides and goes on, shows its evidence, and says what
  it is unsure of.

## 2. The approach, in one page

The photos teach the print's alphabet; a page is then written from that alphabet. The photo of the page gives each
shape's place and ink, and judges the result.

| Step | Program (`src/`) | Result |
|---|---|---|
| Photo to a flat page: the printed frame is found and made a rectangle of 2844 x 4527 px (22.1 px per mm, 15 line slots) | `page.py`, `strip.py`, `run_line.py` | one strip a line, `out/TAG_Lnn.strip.pkl` |
| Trace: blur measured and undone, one ink per stroke (black, grey, red, pale), outlines | `label.py`, `vectorize.py`, `trace.py`, `symbol.py`, `own.py`, `text.py` | `out_traced/TAG_Lnn.pkl` |
| First cutting (joins on a shape's own baseline); it gives the baseline readings | `parts.py` with `VPOC_CUT=base` | `out_parts/` |
| Ruling: the photo's bend up and down is found and taken out, line by line | `rule.py` | `out/ruling.pkl` |
| Second (wide) cutting: every joined word is cut into letter parts at its joins | `parts.py`, `alphabet.py collect` | `out_parts_w/` |
| The alphabet: copies of the same part grouped; the drawing is ONE copy, the sharpest clean one | `alphabet.py learn`, `clean.py` | `out/alphabet_w.pkl` |
| Drawn forms: dot, two dots, round dot, verse rosette, eighth marker are geometry, not traces | `dots.py install`, `rosette.py`, `wheel.py` | in the alphabet, `out/wheel_geo.pkl` |
| Names: the text says which mark each free shape is; marks run into letters are parted | `inventory.py collect / name / unmerge`, `names.py` | `out/mark_names.pkl`, `out/neck_cuts.pkl` |
| Squeeze across the page (near the spine), measured from the letters | `squeeze.py` | `out/squeeze/` |
| Writing a page: a learned drawing where one fits, the shape's own trace otherwise; the photo is asked at every doubt | `compose.py`, `write.py`, `byphoto.py` | `out_written_w/` |
| Checks by fault class; looked-at places are filed | `checks.py`, `photocheck.py`, `src/reviewed.json` | `out_written_w/checks.pkl` |
| Viewer | `build_viewer2.py` | `MUSHAF_VECTOR_POC.html` |

The words of each line come from the app's book data (`work/mushaf-typeset/book_build/book_2017/pages/page_NNN.json`,
NNN = printed page minus 1; read only). The photos: 603 of 31 October in `C:/Users/barou/Downloads/quran-originals-2026-10-31b`,
and sharper retakes of the five pages in `retakes/`. It is all Python (numpy, OpenCV, scipy). The standing rule "no
Python unless no other way" still holds for whole-book runs: a port is expected before scaling up.

## 3. What has been done

- **10 November:** 13 lines of five pages traced as outlines. Viewer `MUSHAF_VECTOR_POC_round5.html`.
- **11 November, rounds 2 to 5:** the owner's first reviews. One ink per symbol; the words of each line from the
  text; first learning of free shapes; all 15 lines of five pages (7, 104, 301, 394, 578).
- **Rounds 6 to 9:** joined words cut into letters; lines 6 to 9 of 75 more pages harvested for the alphabet
  (375 lines in all); the alphabet (736 drawings); the ruling; the squeeze; new sharp photos of all five pages;
  rosette and eighth marker as fitted geometry.
- **Rounds 10 and 11:** writing by name begins. Dots are drawn forms. Every mark is named by the text and checked
  against it. Open check items went from 91 to 10.
- **Round 12 (12 November, 00:05 to 03:55):** the last 10 items closed; a new check that lays each written line on
  its photo found 41 more places (wrong numbers in the eighth markers, ink where the photo shows paper), all fixed
  or filed. **State at 03:55: five pages written, all 13 check rows at 0 open, 63 places filed, viewer built.**
  Numbers: 73 text lines, 5,276 shapes, 6,772 parts, 661 words; ink 51 % from a learned drawing as it is, 28 %
  learned and bent, 15 % each shape's own trace, 5 % joins; 3,756 marks asked for by the text, all answered.
- **12 November, 04:15 to 05:15:** the owner's first review point (the baseline) taken up. The fault is real and
  understood; a new ruling was built and half tested; **nothing was written with it**. The owner then stopped the work.

The owner's ten review points of 11 November (pictures in `review/2026-11-12/owner_points_*.png` of the E: tree):
2, 3, 5, 6, 8 look right to me now; 7 is fixed; 9 the black cap is gone; 4 the colour is right, the start of the
stroke a little blunt; **1 (baseline of page 578 line 2) is not fixed; 10 (every drawing of the alphabet smooth) is
partly done.** The owner has not looked at the new pages.

## 4. What worked

| What | Why I trust it |
|---|---|
| The flat page from the printed frame (corners, then the frame lines' own bend) | The frame's lines measure level to 1 px over the whole width on all five pages. |
| A drawing is one copy: the sharpest clean one that other sharp copies vouch for; of those the smoothest | The owner refused averages. Rough drawings (burr over 0.05, seen 5 times or less) are never written from. |
| "Never worse than the trace": a part is replaced by a learned drawing only where the photo agrees | Guards lay the written line on its photo twice (before ruling, and after the outlines are made). |
| Cutting joined words at joins that lie on the ruled baseline | Before that the cutter cut the flat bottoms of bowls 390 times; the cut-off tips were the owner's "stray ink". |
| Geometry is drawn, not traced: the dot (a diamond 20 x 20 px turned 10 degrees), two dots, the round dot, the verse rosette (two masters), the eighth marker | Fitted on sharp copies and confirmed on others. The marker's line weights were measured (4 to 5 px). |
| Marks named by the text, page by page, one to one (`inventory.py`) | It found real faults a count had hidden, and lets a mark be written from its kind's drawing. |
| A check that asks the photo alone (`photocheck.py`) and enlarged pictures of written edges over the photo (`dev/edge_overlay.py`) | They found what every earlier check missed. |
| Pale letters: fill plus a 2 px ring, 0.6 px slimmer (the owner's pick "B", book in hand); where pale meets black, the photo's pink decides | Measured on ten strokes; agreed with the owner's eye, not mine. |
| The squeeze across from the letters' spread against their drawings | Up to 10 % near the spine, different from line to line. |
| Sharp photos in strong light (page 301 at 12:24: blur 0.7 to 1.0 px) | Light matters more than megapixels. |
| Small picture questions to the owner with the book in hand | Settled the hairline between a mark and its letter, the pale ring, and this morning the baseline fault. |
| New, 12 November: **letters as baseline readings** (`heights.py`) | Neighbouring letters agree about the baseline to about 2 px (median 1.5 to 2.0 over 1,800 pairs). Not yet proven on a written page. |

## 5. What did not work

| Tried | What happened | What stands instead |
|---|---|---|
| Fixing the spots the owner showed | The same class came back elsewhere. | Count each fault class over all lines; done at zero. |
| Averaging the copies of a symbol | Soft, grey edges; the owner refused it. | One sharpest clean copy. |
| Ink decided stroke by stroke, with fixed levels from one page | Two inks in one letter; a red mim broken on another photo. | One ink per symbol; red and pink measured per photo. |
| Straightening a line from its own ink; a tilt per line from free letters (`place.py`); a warp from rosettes alone (`grid.py`) | Tilts unsure by several px; hidden rosettes 5 to 16 px off. | Ruling from join baselines and rosettes (`rule.py`). |
| Joins rebuilt as flat quads; small learned pieces fitted inside shapes | Wedges and blocky seams. | A shape keeps its own trace where no drawing fits. |
| Cutting unlearned chunks where the alphabet knows one side; parting letters at a narrow neck | 1 good cut in 55; sound letters cut. | Dropped. The unlearned ink is rare forms seen once, not chunks. |
| Matching shapes blindly | The dot was learned as a blob, merged with the round dot; a three-dot search picked a shadda. | Drawn forms; three dots are a two-dot mark and a dot. |
| Replacing every rare mark drawing by its kind's common one | 469 stroke ends unwritten on the sharpest page: marks come in lengths. | A kind's drawing replaces a copy only if it writes all of the copy's photographed ink. |
| "The shorter border wins" where two inks meet in a part | Parallel cuts inside black letters. | The cheaper of a straight cut and the copy's own boundary, charged for moving it. |
| Telling a harvested photo's page from one line | 10 pages misnamed, 6 photos read upside down. | All four lines vote (`dev/which_page.py`). |
| A graphics-card version of the likeness search | Same groups, no gain; the card is the owner's server's. | Off. |
| My eye on thin dark lines in blurred photos | Twice wrong (the pale ring, the marker's lines). | Measure, then let the owner judge. |
| Reading "0 open checks" as "right" | Twice the zeros were there and the page was wrong. | Look at enlarged pictures; the owner judges. |
| **The ruling at a line's ends**: one polynomial for the page's bend, a cubic for each line, an ink "vote" | **The owner's baseline fault** (section 7). | Open. |
| This morning: a bend pinned to zero at the frame lines | Fitted worse: the lines' shape is already large one line under the frame. | Dropped. |
| This morning: letting each line tilt freely in the new ruling | A hidden line end was predicted 23 px off. | Tilt kept small. |
| Five page jobs writing at once on D:; rewriting a source file in place there | Hardware errors; `compose.py` emptied (rebuilt). | Section 9. |

## 6. Where things stand

**Finished and consistent: the state of 03:55.** It is whole on E: (and on D:): pages in `out_written_w/`, viewer
`MUSHAF_VECTOR_POC.html` (26 MB, 5 pages, 720 drawings), checks 0 open.

**Open, known before this morning:**

- The owner's review of the five pages.
- The alphabet is not complete: 15 % of the ink is forms seen once, written as their own trace (rougher than print
  on a soft photo). A count over the book's text (`census.py`) says the five pages hold forms covering 96.9 % of the
  book's letter bodies, and that 47 pages show every form (the first: 239, 567, 446, 108, 521, 107, 112, 95, 164, 36).
  Sharp strong-light photos of such pages are what would complete it. Letter bodies are not yet all named; marks are.
- The owner's tenth point: the remaining drawings of ra, mim and waw have not been gone through one by one.
- A grey letter written by name takes the black letter's form and looks heavier than the photo's grey (a grey nun's
  stroke: about 8 px on the photo, about 14 px written). The photo check judges grey within 3 px only.
- The pointed end of a pale letter is drawn darker and blunter than the photo's tip (also the owner's fourth point).
- The basmala and the surah heading of page 578 are shown as the photo, not drawn.
- A madda on page 394 line 2 lies under glare; a retake of that corner would settle it.
- Faint grey shapes are told from the other side's ink by rules; the sure test needs photos of the backs
  (pages 8, 103, 302, 393, 577).
- Only text lines, the two verse rosettes and the eighth marker are drawn: no frame, no margin signs.

**Open since this morning: the baseline (next section).**

## 7. The baseline: the fault, what I built, what is unsolved

**The owner, book in hand, 12 November:** on page 578 line 2 "the base of the letter is aligned with the nun and
the za of «ناظرة»; yours is not, by a visible margin". The word is «إلى», the first word at the line's right end.

**Measured.** On the photo «إلى» stands level with «ربها» and «ناظرة». The baseline the line was straightened by
rises about 14 px over the last 300 px, so the written «إلى» sits about 9 px low. Picture:
`review/2026-11-12b/p578_L02_baseline_before_now.png` (C: copy). It is a class, not a spot: with the same ruling
page 578 line 6's first word sits 14 to 17 px low and the line wobbles by 5 px between x 2000 and 2700; line 8's
right end is 10 to 16 px off; lines 5 and 7 about 5 px. I had reported line 2 as even: I had measured it by quarters
of a line, which hides the last 100 px.

**Cause** (the ruling as of 03:55, kept as `src/rule.py.r12a`). The baseline was read on the joins between letters
only. Joins are few at a line's ends, flat bowl bottoms pass for joins, and a word such as «إلى» has none. At the
page's sides nothing held the polynomial, the line's cubic, or the vote.

**Built this morning** (C: copy only):

1. `src/heights.py`. Every part of all 80 pages is resolved against the alphabet (34,400 parts; 31,300 from a
   learned drawing; `out/heights_copies.pkl`). For each drawing: how high the letter stands over the baseline, read
   at its steadiest point (top, ink centre or bottom: an alif keeps its foot), and how tightly its copies keep it
   (`out/heights.pkl`). Mark drawings are left out. A part written from such a drawing is a baseline reading at its
   own place: about 30 a line on the five pages (2,238 in all).
2. `rule.fit_sheet`. The bend as one sheet: 11 B-splines across the page, power 4 down it. A line keeps a free
   offset and a small tilt; no curve of its own, no vote. It reads joins, rosettes and letters. Two tests are built
   in: every rosette hidden in turn, every line end hidden in turn (`rule.hidden_ends`).
3. `out/run_rerule.sh`: rule, cut the moved lines again, resolve again; three rounds at most.

**What speaks for it:** a hidden rosette is predicted within 2.4 px typically, 5.4 px for 95 %, 8.9 at worst (the
old ruling: 4.8, 11.7, 13.4). A hidden line end: 2.5 px typically, 4.6 px for 90 %, 10.8 at worst (97 ends). In the
first trial the alif of «إلى» went from 9 px low to 1 px, and the right ends of lines 5 to 8 came right by 6 to 14 px.

**What is wrong with it:**

- **Page 578 line 1, right end.** From x 2361 to the frame (480 px, «كلا بل») no join and no letter holds the
  line, and the sheet runs about 13 px low; the old ruling looked right there. My reading: the last readings before
  the gap are two parts of a final nun that hangs 13 px low in a stacked word («تحبون»), and the lines below pull
  the same way. Tried without success: smoothness down the page (`rule.MU`, 0.3 to 1000), powers 1 to 4 down the
  page, a fit that starts stiff and is let go (`rule.STIFF`). The corner stays 6 to 12 px low.
- **Not settled between rounds:** after three rounds 5 lines still moved by more than 1 px (page 578 line 1: 5.9).
- **No page is written with it; no check has run on it.**
- The constants now in the code (`heights.NEED = 2`, `TIED = 8.0`, `rule.MU`, `rule.STIFF`) were changed after the
  ruling in `out/ruling.pkl` was made (that one used `NEED = 5`, `TIED = 4.5`, no `MU`, no stiff start).

**The owner's idea, which goes further.** "You will type the verse from the alphabet, and when you type you will
respect a baseline." Today the alphabet decides a letter's shape, and the photo its place, up and down too. In the
owner's design the alphabet decides the height as well, so a typed letter cannot leave the line. The 2 px
measurement supports it. What limits it: 15 % of the ink has no drawing, marks float over their letters, and a few
words are set off the line on purpose (stacked words). A first step is written and **never run**: `VPOC_SNAP=1` in
`compose.py` (block "TYPED ON THE BASELINE" in `write_line`, and `snap_at`): each connected shape whose letters say
it stands off the ruled baseline, by 12 px at most, is set back on it as one piece; a shape with no such letter
follows the one it stands over. With it on, the checks that lay the page on its photo would flag every moved shape,
because the photo view is not moved with it; that is not built. I told the owner I would show line 2 both ways
(words keeping their offsets, and every word set on the line). Not done.

## 8. The next step

1. **Bring the C: copy to one state** (it is mixed now, see section 9): either back to 03:55, or forward.
2. **Settle the evidence-free stretch** (page 578 line 1's right end). Not tried: such a stretch continues level;
   or the old vote's two ink readings are used there and only there. The cheapest test is a question to the owner
   with the book: is «كلا» at the start of page 578 line 1 level with «العاجلة»? The photo says yes.
3. **Rule until no line moves, write the five pages, run the checks**, and look at whole-line pictures, old beside
   new, at every line end, before believing a number. Lines 2 and 6 of page 578 first.
4. **Show the owner line 2 both ways.** Their choice decides whether pages are typed on the baseline. If so: move
   the photo view with the shapes so the checks keep their meaning, and name the letter bodies so the 15 % has less
   to hide in.
5. Then the older open items of section 6, and more sharp pages for the alphabet.
6. Write this morning's work into `MUSHAF_VECTOR_POC_2026-11-10.md` and the viewer's notes once it has produced a
   page (both still describe the vote).

## 9. Where everything is

| Copy | Path | State |
|---|---|---|
| E: (full, 21 GB) | `E:\Workspace\TunisianPrayerTimes\mushaf-vector-poc\` | All 80 pages, the state of 03:55. Consistent. Copied from D: at 04:44 to 04:57, no file failed. Its `src/` does not have this morning's changes. |
| D: (original) | `D:\Workspace\TunisianPrayerTimes\mushaf-scratch\vector-poc\` (the repo's `mushaf-scratch` junction) | Same content. **The drive is failing; do not write.** |
| C: (working, five pages) | `C:\Users\barou\Desktop\Workspace\TunisianPrayerTimes\mushaf-vector-poc-backup-2026-11-12\` | The newest source. **Mixed**, below. |

The C: copy, file by file:

| File or folder | State |
|---|---|
| `src/rule.py` | New (sheet, letters). The 03:55 version is `src/rule.py.r12a`. |
| `src/heights.py` | New. |
| `src/compose.py` | The 03:55 version plus the `VPOC_SNAP` option (inert unless set). Backup `src/compose.py.r12a`. |
| `src/dev/` | New tools: `ruling_picture.py` (a line's photo with its ruled baseline; `--ruling=FILE` adds another ruling, `--letters` the letters' readings), `vote_look.py`, `baseline_look.py`, `frame_look.py`, `sheet_scan.py`, `ends_compare.py`. `sheet_try.py` is the dropped frame-pinned trial. |
| `out/ruling.pkl` | Five pages ruled with the sheet (third round, 05:05); the other 75 pages keep the old ruling. |
| `out/ruling.r12a.pkl` | The ruling the 03:55 pages were written with. |
| `out_parts_w/` | All 75 lines **cut again** for the new ruling. The old cuts are on E:. |
| `out/heights_copies.pkl`, `out/heights.pkl` | Made this morning; the second with the newest constants. |
| `out_written_w/` | **Still the pages of 03:55**, except `p301_page.pkl` (line 15 only, a one-line test). |
| `out_written_w.r12a/` | The pages of 03:55, whole. |

So on C: the written pages belong to the old ruling while the ruling and the cuts are new; `checks.py` there would
compare things that do not belong together.

- **Back to 03:55 on C:** copy `out/ruling.r12a.pkl` over `out/ruling.pkl`; copy the five pages' files of
  `out_parts_w/` from E:; copy `src/rule.py.r12a` over `src/rule.py`; copy `out_written_w.r12a/*` over
  `out_written_w/`. Or work in the E: tree, which is that state.
- **Forward on C:** after step 2 above, from the copy's root, one after another:

```bash
python src/heights.py learn
```

```bash
bash out/run_rerule.sh
```

```bash
bash out/run_write.sh
```

```bash
python src/checks.py --list
```

```bash
python src/build_viewer2.py
```

`run_rerule.sh` logs to `out/log_rerule_N.txt`; `run_write.sh` writes five pages side by side (about 15 minutes; on
D: use `run_write_one_by_one.sh`). To resolve all 80 pages again, needed only after a new alphabet:
`VPOC_PARTS_ALL="E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/out_parts_w" python src/heights.py collect`.
The older chains (new photos, relearn, naming) are in `README.md`.

Other places: pictures of the twelfth round in `review\2026-11-12\` (E: and D:); the session's patch scripts
(`patch_r11m.py` to `patch_r12c.py`, `recover_compose.py`) in
`C:\Users\barou\AppData\Local\Temp\claude\32b31a36186cbb33\b4d85c13-c19b-4492-8d61-552887614930\scratchpad\`, a
folder that may not outlive the session. **Nothing is committed to git**, and nothing should be without the owner asking.

**The drives.** D: (a 1 TB WD disk on USB) logs Windows System events 153, 154 and 51 of provider `disk`: about 225
on 8 November, 160 on the 9th, 1,000 on the 10th, 1,400 on the 12th, and about 6 a minute even when this work does
not touch it. E: (a 466 GB disk on a JMicron USB bridge) has logged none since it was attached on 9 November; the
owner pointed to it. C: has about 70 GB free. To look:
`Get-WinEvent -FilterHashtable @{LogName='System'; ProviderName='disk'; StartTime=(Get-Date).AddHours(-2)}`.

## 10. Rules in force

- Never bypass the Windows proxy or the sandbox. Never touch the repo's `work/` junction itself (reading under it is fine).
- No writing on D:. Elsewhere results are written beside their file and moved over it (`compose.dump_safely`).
- The machine is shared (the owner's jobs, a tiles server, a file server on port 8765 that serves the D: folder):
  few processes, with thread limits (`OPENBLAS_NUM_THREADS=1` or 2). The graphics card is the owner's server's first.
- The owner's phone is read-only over adb.
- When the owner asks to see a step, show the cheap picture first and wait for their word before a long run on it.
- Fix classes, not spots. Write with doubt. Commit only when asked. Western digits. Documents cite local files.

## 11. What I am not sure of

- Whether a first word that stands low on the photo is the photo's bend or the hand's own placing. With one photo
  of a page the two cannot be told apart at a line's end; the sheet shares the end's shape among all fifteen lines,
  which is a judgment, not a measurement.
- Whether the sheet is better than the old ruling inside the lines and not only at their ends. The hidden rosettes
  say so; no written page has shown it.
- Whether setting every word on the line would look more like the book or less. The owner once said the baseline
  "varies sometimes by one millimeter" from word to word; my 2 px figure is for neighbouring letters only.
- The low nun on page 578 line 1: I call it a letter set off the line on purpose. I have not seen the book.
- Whether the five pages stand for the book. Every rule was tuned on them and on lines 6 to 9 of 75 others.
