# Handoff: validate the app's 2017 mushaf against the owner's printed copy

You are checking a drawing of a printed Qur'an (Naskh script, Qaloun narration) against photos of the printed book
it must reproduce. You need no prior context: everything you need is in this file and the folders it names.

**Write every file your checks produce (renders, contact sheets, lists, logs) under `mushaf-scratch\` in the repo
root.** It is a junction to `D:\Workspace\TunisianPrayerTimes\mushaf-scratch`, on a nearly empty 931 GB drive, and git
ignores it. Drive C: is running out of space: keep such files out of `%TEMP%` and `Downloads`.

## 1. What you are checking

The app (this repo, `android-app`) shows the Qur'an page by page as vector drawings: a "book" of fonts and page
layouts. The owner wants the app to reproduce **their own printed copy, a 2017 printing**, letter by letter and colour
by colour. The book was first traced from scans of a PDF of an earlier printing (`book_small`); since 2026-10-31 it
has been edited, using close-up photos the owner took of every page of their 2017 copy, into `book_2017`.

Your job: find every place where `book_2017` (what the app would show) still differs from the owner's copy, and
confirm the places it now matches. Judge with your eyes, the way a reader would: which ink each letter and mark is
in, its shape at reading size, its position. Pixel-exact equality is neither possible nor wanted.

Nothing here is committed or shipped. Do not change the book, the edits or the app (section 9).

## 2. The truth: the owner's 2017 copy

- **Close-up photos**, one per printed page 2 to 604 (603 photos, OnePlus, 2026-10-31):
  `C:/Users/barou/Downloads/quran-originals-2026-10-31b/` (never write into this folder). A photo's colours are
  shifted by the camera and differ between photo sessions: the print's red looks orange-red, its pale pink looks
  salmon or beige-pink, its grey looks mid-grey. Judge the ink class and the shape, never the exact shade.
- **The copy's own colour legend** (its appendix, page م2, photographed 2026-11-03; copies and a summary in
  `work/mushaf-photos-2017/appendix2017/`, README there). Three colours:
  - **grey**: «لكلّ ما لا يلفظ به», everything written but not pronounced;
  - **red**: «الغنّة والقلقلة», ghunna and qalqala only: the doubled nun and mim (نّ، مّ), the mim hidden before ba,
    the mim merged into a following mim, the small red mim of iqlab, and the qalqala letters ق ط ب ج د;
  - **pale pink inside a thin dark outline**: «أحكام مختلفة», other rules (the light ra, the minor imala of «التوراة»,
    the shadda and fatha of the light lam of Allah, small rings and marks).
  So a red ra is always wrong, and so is a grey letter that is pronounced.
- Ornaments (the page frame, the surah heading bands, hizb labels, verse rosettes) use a flat light pink; the
  frame's fans are palmettes of fine pink rays.
- Where a red letter meets a black one, the copy's red plate sits a little off its black on some pages (measured
  2026-11-05, every page: 30 of 597, in runs of neighbouring pages, e.g. printed 323, 435, 548): there the joints
  facing that way show a hairline of paper (0.6-1.25 px), the others touch. 99w_hairline opens them on those 30 pages
  (`synth2017/out/hairplate.json`); on the other pages the copy's joints touch, as the app's do. A seam the copy shows
  on a page not in hairplate.json, or one the app shows the copy does not, is a finding.

## 3. Where everything is

Repo root: `C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes` (branch `codex`). `work/` is git-ignored.

| What | Where |
|---|---|
| The book build (README step 11b explains it) | `work/mushaf-typeset/book_build/` |
| The 2017 book: page layouts, fonts, shared plates | `book_build/book_2017/` (`pages/page_001.json` … `page_603.json`, `fonts/`, `plates.json`) |
| The book before 2026-11-04's work (the 2026-11-03 evening build, files 10-96) | `book_build/book_2017_prev1104/` (and an identical `book_2017_prev1104_copy/`) |
| The book of 2026-11-04 evening (files 10-99j), before the night's three edits | `book_build/book_2017_prev1104e/` |
| The book of 2026-11-05 late night (70 files, through 99zf), before 99zg-99zo | `book_build/book_2017_prev1105i/` |
| The book of 2026-11-06 morning (79 files, through 99zo), before the seams' strips | `book_build/book_2017_prev1106/` |
| The book of 2026-11-06 afternoon (94 files, through 99zz_e), before the review's second round (99zz_f-u) | `book_build/book_2017_z24/` and z25-z29, which the round's writers read: removed 2026-11-06 night; rebuild any with `bookrs build book_small DST --upto=NN` (20-35 s) |
| The books the 99zi-99zo writers read (refs and measures) | `book_build/book_2017_z5/` (through 99zg: ink_review, thinmarks, moved_more, moved_verify, bg_side, side_check) and `book_build/book_2017_z6/` (one_grey, dot_pairs): removed 2026-11-06 night; rebuild with `bookrs build book_small book_2017_z5 --upto=99zh` (and z6 likewise) |
| The book the morning of 2026-11-03, before that day's last round | `book_build/book_2017_prev1103/` |
| The book before the owner's review was applied (files 10-91) | `book_build/book_2017t92/` |
| The scan trace before any 2017 edit | `book_build/book_small/` |
| The edits, applied in name order | `book_build/edits_2017/10_sukun.json` … `99zz_z_bites_relaid.json` (112 files), new drawings in `glyphs.json` |
| 2026-11-04's edit writers (files 97-99i), and 2026-11-06's (99zx-99zz_y: each script's header says what it does; since that night the book is built, checked and packed by the Rust tools in `book_build/rust/bookrs`, README step 12) | `work/mushaf-photos-2017/synth2017/` and `fix2017/` (READMEs); the before/after sheets for the owner in `synth2017/out/owner_sheets/` |
| What the app would load (not shipped yet) | `book_build/pack_2017/quran/book/` |
| Scans of the PDF the book was traced from | `C:/Users/barou/Downloads/Quran_Qaloun_pages/page_NNN.webp` |
| Photo pipeline: photo-to-page maps, best photo per page | `work/mushaf-photos-2017/pages2017/` (`maps/`, `res/`, `common.py`, `full.py`, README) |
| Edit writers for files 10-85, and `kit.py` (renders the book) | `work/mushaf-photos-2017/edit2017/` (README) |
| Edit writers for files 86-96, reviews, explanation sheets | `work/mushaf-photos-2017/fix2017/` (README, `explain_after/*.png`; the last fixes' sample sheets in `samples_1103/`) |
| **Your tools** | `work/mushaf-photos-2017/validate/` (`compare.py`, `changes.py`, `checks.py`, README) |
| The owner's review of pale letters drawn red (181 places) | answers `fix2017/review_pale_answers/answers.json`, places `fix2017/pale_review_map.json`; the review page https://claude.ai/artifact/KQa8Won2iWHw44FSrykuZf |

**Page numbers.** The book's page file `page_NNN.json` is book page `NNN` (1 to 603); the 2017 copy prints the
number **NNN + 1** on it (book page 1, al-Fatiha with al-Baqara 1-4, is printed page 2). Everything written for the
owner, and every tool in `validate/`, uses **printed** page numbers. The scripts in `fix2017` and `edit2017` use book
pages internally ("page" = book page, "printed" = book page + 1).

**Coordinates** are the book's scan pixels: a page is about 1830 x 2660, x to the right, y down.

## 4. How the book is made (read, do not rerun)

`python -I exp/edit_2017.py book_small book_2017` (in `book_build`) applies every file of `edits_2017/` in name
order to the scan trace. Ops recolour, delete, add or move glyphs; new drawings live in `glyphs.json`. An edit writer
read the book built with the files before its own (`--upto=NN` builds that). At handoff the book is built from 23
files:

| File | Ops | What it does (each was checked against the photos) |
|---|---:|---|
| 10_sukun | 735 | the sukun over a silent nun or ta drawn black |
| 20_signs | 29 | stop signs as the 2017 copy prints them |
| 30_letters | 12 | letter and vowel differences of the 2017 printing |
| 40_p317, 42_p121, 50_p354 | 16, 14, 444 | lines the 2017 copy lays out differently (printed 317, 121, 354-356) |
| 60_red_marks | 12,559 | marks the scans traced muddy, red as printed |
| 65_marks | 311 | marks moved where the copy prints them |
| 70_rings | 2,784 x 2 | red sukuns drawn as open rings |
| 75_outlined | 8,533 | about 4,000 letters and marks pale pink inside a thin dark outline |
| 80_fixes | 149 | single fixes from three page-by-page reviews |
| 85_frame | 3 | the frame and surah heading bands: fans as rays, one flat pink |
| 86_shapes | 4 | two word shapes from the photo (printed 207, 232) |
| 87_iqlab | 914 | the small red mim of iqlab, one drawing, 457 places |
| 88_lightra | 92 | 46 light ra words after a red letter, traced on the photo |
| 89_pale | 1,377 | mauve pieces made pale or flat; small sins and their strokes pale whole |
| 90_one_red | 1,569 | **one red for the whole book: F25448** (measured on the best photo, printed 394) |
| 91_counters | 33,198 | 16,599 red letters as their close-up prints them: loops opened, slimmer edges |
| 92_pale_review, 93_pale_review2 | 162, 2 | the owner's review: 82 letters drawn red that the copy prints pale |
| 94_grey_tips | 1,834 | 917 grey caps on red letters turned red where the photo prints red |
| 95_holes | 2,868 | 1,434 letters given the small counter the photo shows: 1,157 red (mostly mims), 277 grey (mostly the silent waw); grey cuts under 6 px^2 dropped (a sample showed them all wrong) |
| 96_pale_black | 66 | at 33 of the owner's pale places, parts of the letter the trace drew black and the photo prints pale joined its pale fill |
| **2026-11-04: every glyph of every page compared with the photos first** (`work/mushaf-photos-2017/synth2017/`, README) | | |
| 97_ornaments | 3 | the verse rosette, the sajda sign and the surah heading band as their photographed medians show them |
| 98_inks | 1,509 | glyphs in another ink than the print's (749 to pale with its outline, 50 to red) |
| 98b_pale_complete | 2,842 | 1,421 pale letters whose parts the trace drew black or grey, drawn pale whole |
| 98c_red_tips | 58 | grey and mauve tips and caps of red letters (the nuns' arm tips) red, before the thinning |
| 99_redweight | 63,694 | 31,847 red layers thinned where they meet the paper by their own measured excess (median 0.56 px a side, cap 1 px) |
| 99a_redweight2 | 8,422 | a second round: 4,211 red layers thinned again (measured on the thinned book; median 0.31 px more, at most 0.75) |
| 99aa_rims | 236 | rims the thinning left standing at a red shape's old edge (a rim the trace drew as a layer of its own) |
| 99b_holes_black | 1,762 | 881 black letters and marks given the counter the scans filled (small waws, sukun rings, pause marks); 679 of them were a new hole beside a too-small counter, joined into one (`holes_merge.py`) |
| 99c_inks_more | 720 | 359 letters drawn pale whole: grey or mauve where the print is pale (every basmala's slanted stroke among them), the remaining mauve |
| 99d_hizb | 837 | the 418 inline hizb markers: thin lines, the first k of the 8 cells pink (the hizb's eighths), the «حزب» oval; juz boxes black, printed 42's, 62's, 82's and 302's numbers redrawn (from the photo, or from other boxes' digits) |
| 99e_edge | 951 | the page-edge marker on 475 pages: thin lines, both rings' pink, its label (حزب, ثمن, ربع, نصف: from the scans' own traces, thinned), «الجزء»; each part placed through the page's whole placement matrix |
| 99e2_one_colour | 865 | **one letter, one colour** (the owner): 701 pieces of a letter the trace drew in a second ink, in the ink the photo shows (464 black to grey, 187 black to red, 35 grey to red, 10 mauve to red, 4 grey to black, 1 red to grey) |
| 99e3_redweight3 | 2,373 | the red letters near the page's sides no round thinned (measured against the black near them): 1,180 layers on 326 pages |
| 99e4_rosettes | 18 | the 9 verse rosettes the trace drew itself (dark bands, red blobs; no plate): the rosette every other verse has, their digits kept (printed 130, 141, 160, 385, 535, 576, 585 twice, 589) |
| 99e5_odd_inks | 1,370 | every piece in an ink the print does not use (lilac, mauve, tinted grey: the trace's lost colour) given black, grey, red or the pale style by its photo: 384 red (tips of red letters, red letters drawn dark pink), 294 pale letters drawn whole (pale letters drawn lilac-grey with pink patches), 48 grey |
| 99e6_marks | 532 | the pale oval ring (169: its counter open, as printed) and the double diamond (97: two sharp squares, not a peanut), drawn from the median of their photographed copies |
| 99e7_pale_parts | 616 | 308 pale letters drawn whole: 185 parts the trace drew black or grey that the photo reads pinkish (the «سـ» marks' teeth, tips) joined, 150 pinholes closed (of about 25 holes looked at, the only counter was a mim's that prints red) |
| 99e8_heading_pinks | 40 | the surah headings' leftover hot-pink and mauve pieces in the band's pink |
| 99e9_pale_red | 120 | 56 letters drawn pale that the print draws red (mims whole or by their stem, red dots, red slanted strokes: their pink reads 1.6-5.6 times their page's pale letters'; all 101 candidates looked at), and 4 pale drawings over a stroke pair split into the black and the red stroke the print has (printed 78, 340 twice, 497) |
| 99f_holes_red | 72 | 36 red counters the first pass missed, read on the thinned red (mims' heads, a waw's, doubled mims), a new hole beside a letter's own counter joined to it (holes_merge.py); verse rosettes left out (their bands read as grey letters) |
| 99g_holes_margin | 258 | 129 black counters near the page's sides (the first pass's close-ups failed there), each joined to the letter's own counter where beside it (the print has one larger counter); 16 letters whose new hole stayed apart from their counter (a figure 8) dropped (fix2017/drop_figure8.py) |
| 99h_furniture_inks | 261 | the page furniture's lilac and mauve pieces (frames' ornaments, margin text by the frame, marker crowns): red where they touch red or are dark margin text (the copy prints it red), else the ornaments' pink |
| 99i_heading_ends | 540 | the margin markers' crowns (a grey chevron over a diamond, a stem, a circle: drawn red and hot pink by the trace) in the coral the photos show (88), and the frames' red specks and hot-pink hearts in the frames' pink (452, printed 2 and 3's ornate frames included) |
| 99j_last | 9 | the last six mauve glyphs (relaid pages 354, 355: five red letters' tips and rims made red, a «سـ» mark drawn pale) and printed 200's double diamond in red, as the copy prints it |
| 99k_head_counters | 86 | the pale waws' looped heads with the counter the copy prints (39, printed 273's among them: measured on the photo where it shows the hole, else the clear heads' median hole), 3 pale mims the copy prints red with their counter (printed 82 twice, 530), printed 353's pale drawing split into a small red letter (its stroke and dot apart) and the pale bowl beside it; printed 184's waw's red fragments folded into the pale letter |
| 99l_edges | 33 | the page-edge markers' eighths: every marker a step on from the one before (12 showed the page before's label and pink: printed 25, 27, 51, 55, 59, 63, 99, 142, 354, 355 and the second markers of 140 and 302); the five markers the trace kept heavy drawn as the others (printed 2, 3, 309, 371, 536); the labels redrawn in glyphs.json: «ثمن» with the tha's three dots and the nun's dot, «ربع»'s and «نصف»'s counters open |
| 99m_frame5 | 1 | frame plate 5 (300 pages): the right band's section at rows 2040-2305 carried a black blob over the X ornament since 85_frame: redrawn as the left band's section mirrored (in glyphs.json), its grey sliver deleted |
| 99n_text_check | 294 | the text check's fixes (`work/mushaf-photos-2017/textcheck`, README there), each read on its photo (red ink is printed solid, the pale ink as a pale fill inside a thin dark outline): 26 pale drawings the copy prints red (ten tanween strokes of a hidden nun that 98_inks took for pale on the blurred photo, three iqlab mims, a red ba's sukun, the pale bowls drawn under seven red nuns, a red stroke's and a red waw's pale ends); red-weight rims clipped where they lay on a pale letter, and red pieces set into pale letters (cut out of the pale fill, the outline broken round them) moved into the letter: 83 red drawings redrawn, 43 pale letters redrawn whole with their outline; 4 stray red pieces deleted; the iqlab nun's grey dot 87_iqlab had deleted with the scan's grey layer restored (printed 455, 595) |
| 99o_photo_check | 574 | the photo checks' fixes (`textcheck/fix_photo.py` from `fix_photo_cases.json`, README there), 311 words, each looked at before, after and on its photo: 111 grey drawings the copy prints pale (light ras, the joining and starting vowels, the marks of «لله»/«بالله», shaddas) made pale with their outline; letters drawn in two inks made one: 74 black tips and teeth set into their pale letter, 42 black pieces of red letters made red, 37 of grey letters made grey (dashed grey nuns, waws' black dots); 8 red letters drawn inside a pale drawing split out by the scan's red (3 of them set in by 99n: printed 348, 419, 509); 14 red ras or red patches on pale ras made pale or trimmed; 6 ras drawn inside other drawings redrawn pale (printed 263, 457, 530, 556, and relaid 354, 355); 2 grey iqlab nuns drawn black (printed 42, 82); 3 specks of the scan the copy lacks deleted (printed 192, 194, 379); the salā after 24:36 «والآصال» added (relaid printed 354, its waqf data too) |
| 99p_red_holes | 3,532 | the owner, 2026-11-05: "fix these mims that dont have holes throughout the book": 1,766 red letters given the counter their close-up shows (`fix2017/holes_open.py`), mostly doubled and merged mims and red waws, also qaf heads and ṭa loops opened to the print's size. The trace had drawn such a counter as a lighter red layer that the one red (90) filled; 95/99f found only counters under 3 px. Read as a basin of the green and blue channels' darkness (a thin red rim stays dark there); a counter the book already draws is left unless the print's is twice its size; 72 places looked at (40 random, the 32 largest): all right |
| 99q_leftovers | 488 | section 7 items 2-3 (`fix2017/leftovers2017.py`): the red sin of printed 31 with its three teeth, the red waw of 135 (open head, thin tail), the red mim of 534 (its counter), the two red mims of 552 and 208 with their thin light stems, the red ba of 472 with its dot a separate diamond (each traced on its close-up), the heading band's corner wedge of 568 pink; and 237 red sukuns drawn as solid dots that the print rings (`fix2017/rings_again.py`), printed 175's among them: 227 where the dot is, 10 where the 2017 printing set the ring elsewhere (up to 19 px lower: printed 155, 175, 408, 525, 564, 599); all 23 moved 3 px or more and 16 random ones looked at: all right |
| 99r_dots | 21,615 | the owner, 2026-11-05: "The dots" (and "in the 2017 copy they are disjoint"): every letter's dot as the copy prints it, a square standing on a corner (half-diagonal 5.95 px, turned -9.5 deg, corners rounded 1.4 px; measured on the close-ups: 20 single dots and 10 pairs, a diamond fits better than a disc on all), a pair's two apart by a hairline (their middles 11.24 px apart at least). Black and grey: one `redraw` op (a new op of `exp/edit_2017.py`) for the 134 shared dot drawings (55,768 single dots, 39,893 pairs, 1,673 grey); red: 10,807 dots and pairs redrawn place by place (`fix2017/dots2017.py`). The larger round mark (0:984093 and 6 drawings like it, 549 places) is round in print: kept. Looked at: 8 examples of each kind and 18 random red ones, all right. Drawn again on 2026-11-06 at that size (`dots2017.py --drawings-only`, the ops unchanged): the kit's `path_ops` had dropped skia's conics, the diamonds' rounded corners, so every dot came out a sharp diamond of 55 px² where the measured one is 69 (the copy's dots carried 1.25 times their ink, its letters 0.95 times the book's) |
| 99s_pale_dots | 8 | the owner: "do The dots of pale letters". Every pale dot looked at on its close-up: the 98 pale pairs are the copy's double diamond (99e6), already as printed; of the 12 pale single dots, 8 are light ras' heads (round in print, left) and 4 are dots the copy prints in another ink, now the print's square on a corner: grey on printed 8, 55, 61 (their words' grey), red on 82 (`fix2017/pale_dots2017.py`) |
| 99t_weak_rings | 40 | the owner, 2026-11-05: the 19-22 red sukuns whose ring was too weak to be sure: each looked at, 20 rings in print (`fix2017/rings_again.py` + `rings_again_accept.json`) |
| 99ta_pale_458 | 2 | printed 458's «أَجْرࣲ»: the ra after the red jim, drawn red, is pale in the copy (and the scan): pale style, the jim red (`fix2017/pale_458.py`) |
| 99u_faint_holes | 140 | the owner: the red counters whose rim the close-up shows faintly: a light spot both the scan and the close-up read as paper, 1.5 px or more inside the red letter, ink round it on both; all 112 such spots looked at, 70 letters opened (`fix2017/holes_faint.py`, `holes_faint_review.json`) |
| 99v_blackweight | 1 | the owner: "Some black letters are slightly heavier than in your copy": read over the book, the black is as the print's (the shared mark drawings' medians centre on 0; a use reads heavy where the copy printed lighter); one redraw thins the 36 shared drawings heavier at three quarters of their uses (2,326 places; `synth2017/blackmarks.py`) |
| 99w_hairline | 942 | the owner: "The app joins red and black where your copy leaves a hairline of paper": the copy's red plate offset fitted per page from every joint (`synth2017/hairfit.py`, `inkpass.py`, `hairplate.py`); on the 30 pages where it is clear, 493 red drawings opened on the joints facing it (the page's black swept along the offset) |
| 99x_ra_wedges | 2,682 | the owner: the black wedges in light ras: 1,342 ras found on 504 pages, 1,341 drawn pale through (the 1,130 that came out clean first, then the 211 the first rule left: broken ras, a narrow neck, black kept in the outline), the joining letter's stroke ending at the ra's head where the close-up has it (`fix2017/ra_wedge.py`); 36 random ones looked at, all right, and every one of the 211 better or no worse |
| 99y_pale_pieces_red | 84 | the owner, 2026-11-05: "Yes, look for them" (red letters drawn pale, after printed 369's doubled mim): every piece of every pale drawing read on its own on the close-up (`fix2017/pale_pieces.py`: 5,909 pieces, redness against the red letters round it); the 82 that read 0.5 of the red or more (0.4 touching red) and the 15 small ones touching red under it, all looked at: 48 red in the copy (doubled mims' bodies and necks at 322, 334, 369; letters half pale at 5, 78, 399, 529, 593; pale tips and joins of red letters), drawn red with their outline, half a px over the red they join; 49 pale (ras and marks on warm photos) |
| 99ya_pale_528 | 2 | printed 528: the light ra at the word's end drawn red in one drawing with the word's doubled mim; pale whole in the copy (a red ra is always wrong here); the mim red (`fix2017/pale_528.py`) |
| 99z_red_review | 36 | the evening's red-piece review (`fix2017/red_pieces.py`: every red piece of the book, 34,183, read on the close-up; the 232 whose redness read under half the red letters' round them looked at one by one, most red in print, thin or on a pale photo): 7 red sukuns drawn as a solid oval or as a letter's dot (99r took the blob for one) where the copy prints the ring, 4 of them 15 to 21 px lower in the 2017 printing (printed 219, 293, 398, 527, 560, 593, 595); the counters of printed 152's small red waw and 295's red mim; a red pair drawn as one blob (597), a ragged red dot (297), a red dot drawn over the earlier trace's round black dot (340); two open tanweens' red strokes drawn as hairlines (291, 451); red slivers on light ras (419, 457); printed 340's light ra in «نَّصِيرࣲ» drawn black (`fix2017/red_review.py`) |
| 99zb_qaf_slits | 72 | red qafs starting their letters («أَقْرَبُ», «رَزَقْنَٰهُمْ», «صَدَقْتَنَا»): the copy sets the head on the stroke under it with a slit of paper between them, open at the left; the book's red trace closed it (holes_faint.py's spots under 6 red qaf heads, then all 459 red qaf bodies read: the slit where the close-up and the scan both read paper, reached from the paper at its left); the 36 cut whole, 14 px^2 or more, all looked at (`fix2017/qaf_slit.py`) |
| 99zc_moved_marks | 232 | vowel marks the 2017 printing sets a few px off the earlier printing's place (the book keeps the scans'): the book-wide glyph check of 2026-11-05 night (`synth2017/run_check.py`) reads a small mark as paper where it stands and finds it whole within 8 px, its word set on the photo first; 116 fathas, kasras and tanween strokes and sukun rings moved there (match 0.85 or more, word 0.85, 1.5 to 8 px: median 4.5), only where the mark at its new place touches no other ink; a letter's dots, letters and other signs left (a dot moves with its letter; printed 77's mim and 113's sign read wrong in the trial) (`synth2017/moved_marks.py`) |
| 99zd_iqlab_counters | 106 | the small red mim of iqlab drawn with a solid head where the copy opens it (a loop, its counter light on the close-up: printed 212 found on the red-piece sheets): of 549 such mims the book drew 486 with their counter, 62 solid; 53 given the counter of the drawn mim whose head fits theirs best (heads matched over 1 px of play, 0.85 overlap or more; touching red drawings taken as one letter), kept 0.5 px inside; two left where the close-up reads dark there, seven where no head fits (`fix2017/iqlab_counters.py`) |
| 99ze_dot_rings | 4 | red dots (99r's diamond) where the copy prints a red sukun's open ring: all 11,733 red diamonds read on the close-up, the ring drawings and the diamond matched round each (real dots fit the diamond 0.85-0.95, a ring under 0.6); 2 fit a ring clearly better, their middle light (printed 594; printed 128, where a half disc of the trace's blob was kept in the jim's drawing, cut from it): the ring where the close-up has it (`fix2017/dot_rings.py`) |
| 99zf_red_strokes | 162 | red strokes (the open tanweens' red stroke and other red fatha-like strokes with a black twin beside them, parallel, within 25 px): over the book as wide as their twins (982: median 0.99 of the twin's width, the middle 80% 0.85 to 1.18); the 72 at 1.2 or more (in print as thin as the twin or thinner) and the thin tapered ones (0.72 or less: a sliver where the print has a stroke) drawn as the twin's drawing, red, on the red stroke's middle: 81 (`fix2017/red_strokes.py`) |
| 99zg_red_ovals | 166 | red pieces of 55-240 px², round, without a counter, each looked at on its close-up: 58 red sukuns the copy prints as its open ring and the trace drew solid (near the page's sides and on the relaid pages), 25 letter dots traced as a round blob or a teardrop: the ring drawing that fits the close-up best (on a relaid page the ring nearest the oval's size), or 99r's diamond on the piece's inscribed circle; all 83 looked at on the built book (`fix2017/ovals_fix.py`) |
| 99zh_red_redraw | 4 | red letters the trace broke, redrawn from the scan's shape with the counter of the best-fitting well-drawn red letter round them: printed 262's mim of ghunna (a solid head, a jagged stroke) and 565's qaf (a blob with a hole) (`fix2017/red_redraw.py`) |
| 99zi_thin_marks | 92 | black marks drawn thinner only where two photos of the page read them thin: the page-by-page photo of 2026-10-31 and the owner's spreads of 2026-10-30, read the same way (`synth2017/thinmarks.py` write with `thin_alt.py`; the ink across a stroke, or in its place, over its line's typical; 0.8 or less on the photo that picked it, 0.75 or less on the spreads, where chance gives that 0.3-0.5 %), by the lesser of the two reads: 50 uses. Its first version (3,326 ops, 2,441 uses) thinned on one photo's read: on the spreads those marks read as their line (1-D 1.01, 2-D 0.98 of it, against 0.75), the two photos' reads correlating 0.27; undone 2026-11-06, late (kept in `edits_2017_reverted/`) |
| 99zj_qaf_valleys | 84 | 42 red qafs' slits carried on where the close-up's dip runs on past the book's slit by more than the blur (2.25 px, calibrated on 99zb's 36), as tall as the book's slit at its tip; the other red qafs' dips end within the blur of the book's slit (`fix2017/qaf_valley.py`) |
| 99zk_ink_review | 198 | every other-ink verdict and every re-check and side-check place, looked at (`fix2017/ink_review.py`): marks the copy prints pale, red, black or grey otherwise; letters in one ink (black bits of grey strokes, grey tips and feet of red letters, a grey nun's bowl and a grey mim drawn inside black drawings on printed 332 and 340, a red letter's pale lower half on 504 drawn as one red shape, the dots of seven unpronounced nuns and tas grey); the open kasratan's red stroke drawn as its black twin where the trace broke it (556) or drew it heavy (354, twice); the light ras and light-lam marks the relaid pages drew grey (354, 356); four marks 99zi's 2-D read had taken for thin black, grey in the copy (340, 556, 522, 338); printed 111's ya pair traced as one three-lobed blob, the print's two diamonds; 63 tiny specks and the scan's scratches deleted; printed 434's grey mim tail drawn on; 553's broken shadda, 253's mim, 299's ra head; printed 322's heading spelt «الأنبئاء» as the 2017 print has it (Nafi's hamza: the «المائدة» heading's hamza on the tooth, the ya's dots out, the fatha raised); and from the binding side's unsettled reads (2026-11-06, `synth2017/side_dark2.py`: the spine against the black marks of its own size, the copy's grey 0.29-0.38): the black layers of three marks the copy prints grey (printed 42, 135, 272), the open tanween's second stroke grey where its nun is assimilated (112, 231, 299), two light ras' black tips and a pale stroke's dark hooks merged into their pale mark (221, 397, 137); its 17 thinned marks (12 vowels read lighter, printed 29's first alif, four strokes) undone 2026-11-06, late: on the spreads they read 0.85-1.04 of their line |
| 99zl_one_grey | 8,430 | one grey for the text, as light as the copy prints it (0.70 dark: 999999; the book drew 93 shades); the glyphs 99zk deletes, recolours or moves left to it (`fix2017/one_grey.py`) |
| 99zm_juz_digits | 20 | the juz cartouches' digits' counters opened where the copy's ink encloses paper (printed 102, 142, 162, 182, 362, 382, 392, 431, 451, 472) (`fix2017/juz_digits.py`) |
| 99zn_dot_pairs | 601 | dot pairs the book drew as one blob: 300 red pairs (99r took only pairs that part when eroded, dots under 95 px²), 32 shared black drawings (240 places), the waqf sign «قلى»'s qaf dots (35 drawings of a bar, 542 places: the copy prints two dots 3.88 px apart), all the print's diamonds, drawn at the measured size; and the headings' pairs (8 shared drawings, 222 places: the copy dips between the dots, 0.72-0.77, where the drawing blurred the same dips 0.85-0.94; cut at the waist by a 0.5 px hairline) (`fix2017/dot_pairs.py`) |
| 99zo_moved_marks2 | 432 | marks the 2017 printing sets elsewhere, each read against its line (`synth2017/line_place.py`: the line matched on the page's photo, the window round the mark registered on the book's ink within 40 px, the mark's own room left out, at its squeeze across; then the mark found within 10 px) and each move looked at on that registered close-up: the re-check's 467 marks and 99zc's 116 moves on the current book (`moves_verdicts.json`: 41 moved, 258 in place, 104 within 2.5 px, 176 left where the book has them: the photo does not settle them), and every waqf sign read whole with its dots on the book before 99zo (`sign_line.py`: 4,276; 44 set where the copy has them, «ج» and «صلى» and «قلى» raised, lowered or across by 2.5-10 px). The earlier read (`moved_verify.py`: the mark's neighbourhood matched with the mark in it) had raised six signs without their dots and printed 550's 2.6 px too far: redone (`synth2017/moved_more.py --line`) |
| 99zp_seams | 3,038 | the light lines where a draw's pieces meet edge to edge (the app draws each glyph anti-aliased, and the paper shows through between two half-covered pixels): in the words, the page furniture and the plates (the frames' bands), for one ink or two: each join read at 16 px a book px (exact covers: 0.12 lighter than the union at 4 px or more) and a strip of ink laid along it, 1 px either side, inside the ink, in the ink drawn first (under the darker piece); 1,026 joins of one ink, 2,012 of two (black and pale 640, black and red 512, black and pink 364, ...) (`synth2017/seams_fix.py`) |
| 99zq_seams2 | 12 | the joins 99zp's strips made with a third piece and those its 96 px boxes cut (plates 2, 5 and 6; printed 31, 64, 232, 408, 443, 514), and printed 523's red join of 0.5 px, which the tracer drops (drawn from its outline) (`seams_fix.py`, second pass on the book built with 99zp) |
| 99zr_seams3 | 1,162 | joins on a quarter px: the 4 px grid 99zp read them on splits their pixels cleanly, so they read whole there, yet show at 2 or 3 px a book px and at the phone's own scales (printed 97's red «يَّدْعُونَ» 0.25 lighter at 2 and 3 px, none at 4 and 8); each join now read on that grid and on it moved half its pixel (`seams_fix.py`, third pass) |
| 99zs_seams4 | 7 | the last seams `seams.py` confirmed with exact covers at 2 px a book px: short red joins at the ink's edge (printed 107, 154, 156, 195, 301, 442, 443), each read on the 2, 3 and 4 px grids and on each moved half a pixel and covered over the light pixels and 1 px round them (`synth2017/seam_spots.py`) |
| 99zt_seams5 | 12 | the joins the strips made with a third piece, found by a full dry run of `seams_fix.py` on the book built with 99zr and 99zs: the frames' greys on printed 2 and 3 and on plates 5 and 6, black furniture on printed 217 and 430, red joins on printed 364, 508, 544 |
| 99zu_fold_retakes | 32 | marks by the binding the owner's flat retakes of 20 fold pages place elsewhere (2026-11-06: `work/mushaf-photos-2017/retakes_fold/`, aligned by `retakes_fold_kit/`; `synth2017/line_place.py` on them, the frame drawn in the window): of the 47 marks there 16 moved 2.5-7 px (each read with the window registered, the mark found, its book place clearly worse, the same place found from the book place moved 4 px, and looked at; strokes also by their ink's centroid), 31 in place; six of the 16 are 99zc's moves that 99zo had set back as unmeasurable (`synth2017/retake_moves.py`) |
| 99zv_fold_retakes2 | 80 | the same for the other 118 fold pages (the owner's second batch of flat retakes, each photo matched to its page by its SIFT features, `retakes_fold_kit/ident.py`): of their 128 marks 40 moved 2.5-10 px, 88 in place; judged by `synth2017/retake_judge.py` (the read, the shift test and the ink's own centroid together: 23 moved and 53 in place by every test, checked first against the first batch's 47 with no disagreement) and the other 52 looked at on the retake's close-up (17 moved: read and centroid agreeing, or the close-up plain; 35 in place: within 2.5 px, or faint and pale marks whose ink's centroid sits within 1.5 px of the drawing's). Red marks too: the red plate's own shift on a page is under 1 px in the copy (`synth2017/out/hairfit_measure.json`) |
| 99zw_seams6 | 1 | the strip where a mark 99zv moved now meets its word's letter edge to edge (printed 419, 1.2 px) (`seams_fix.py`'s dry run on 99zv's pages) |
| **2026-11-06, the independent review's findings fixed** (`validate/out/review_1106/`) | | |
| 99zx_marker | 762 | the page-edge marker (plate 3, 475 pages): the juz box drawn again from the median of the 64 sharpest photos (`synth2017/marker_box.py`, threshold 0.55: the box closed by its bottom edge, its word whole with its dots, lines 2.3-2.5 px as their summed darkness gives), a redraw of 99e_edge's em_plate; each page keeps its own juz number, cut back to the number's room (the word's pieces its trace carried are the plate's now); on 128 pages whose number the trace spoiled (a 4 as a wedge, a 9 as a 0, a 0 lost) the juz's soundest page's number instead (`marker_numbers.py`: per juz, the number with its digits' counters that matches the others best) |
| 99zy_frames | 3 | the frame plates: the small dots inside the bands' C-curls pink, not grey (plate 5: 124, plate 6: 132; `frame_dots.py`, `frame_fix.py`: each grey piece cut round them as an outline, the dots drawn again pink); plate 6 (301 pages): above the page number two curls rising from an unbroken line, and the top band's whole facing C-curls, the black the plate lacked added from the scans' median over 60 pages (`frame_median.py`) |
| 99zz_a_notes | 26 | the margin note naming the Tawrat (13 pages): its ra pale, as the copy prints it; found by printed 50's ra as a template in the note's lower part, cut out of the traced piece holding it, drawn pale with its outline (`notes_fix.py`) |
| 99zz_b_moves | 3 | three of 99zo's moves at the line's end with the window under 0.75, read again with the frame drawn: printed 112's grey dot back where it was (both photos), printed 84's dot 3 px left (the close-up at 0.94), printed 369's mark back (the spreads at 0.93) |
| 99zz_c_ra_fill | 2,578 | the light ras 99x drew pale through, whole: 1,289 of the 1,341 drawn again with the paper between the pale head and the black stroke (gaps under 3 px) and in the head filled, its notches closed, its outline 1.1 px inside the new edge and none along other ink; on 120 of them the black the trace left on the ra (a tail's tip, a sliver in the head: under 8 px^2, touching no other black) taken into it (`ra_fill.py`) |
| 99zz_d_slits | 2,159 | slits of paper under 1.5 px between two pieces of one ink, bridged where the scans (the earlier printing, the trace's source) print the place solid (1,532 red, 462 pale fill, 148 grey, ...; `slits.py`, `slit_fix.py`); 845 the scans print open stay; black and the pale letters' outline left out |
| 99zz_e_gp99c | 18 | nine nuns 99c drew pale (silent before ya, iqlab: written, not pronounced, the legend's grey), grey without an outline: the photos read their strokes as the page's grey letters (`gp99c.py`; the bowls among 99c's 255 letters looked at, printed 25, 50, 57, 61 three times, 63 twice) |
| 99zz_f_red_holes | 266 | red letters the book drew solid where the copy opens a counter (doubled mims, waws, qafs: printed 25, 90, 121, 354, 356 and 75 more pages): 135 counters cut as the scan's hole at 0.75 of the letter's ink level (the book's own red counters measure as that hole: median 15.2 px^2 against 14.75 on 72), 0.5 px of ink kept round, where the close-up reads the counter lighter; on the relaid pages each word found on the scan first and every one looked at; 14 at a red-black join or under 2 px^2 left out after a look (`synth2017/scan_counters.py`) |
| 99zz_g_singles | 8 | printed 305: the three-line margin note under the page-edge marker the 2017 copy does not print, deleted; its bracketed note's nun red, its ra pale; printed 229's two tanween strokes' drawings (2:990114, 2:990117) without their stray specks (a redraw) |
| 99zz_h_two_ink | 1,065 | black pieces of red, grey and pale letters (1-30 px^2, touching no other black) that the close-up reads as the letter's ink: 527 pieces on 276 pages in their letter's own ink (red strokes' black tips, black patches in grey letters, the pale letters' black tips and caps, these with the pale outline along their own edge, the letter's own outline opened at the join and the paper there filled) (`two_ink.py`; the 64 riskiest and 96 more looked at, 19 left out) |
| 99zz_j_relaid | 59 | the relaid pages (printed 121, 317, 354, 355, 356), which the photo passes skip: 8 marks pale on every other page drawn grey there (the light lam's fatha, the joining kasra) pale with their outline; the margin notes' closing brackets moved down to their notes (354: 99 px with the alif's dot; 356: 125 and 119 px); 121's iqlab dot the grey diamond, a red speck in its pale ra gone; 354's red nuns' grey tips red, a red sliver under a pale ra gone; 356's note 1 nun dot red, note 2 ya's two dots two small diamonds, the frame fans' solid pink pieces gone (the plate's rays show); 14 black pieces of coloured letters looked at against the scan at the word's place (`relaid_fix.py`) |
| 99zz_k_small_dots | 236 | 118 red dots the red weight pass (99_redweight) thinned to small round blobs (12-42 px^2, under the 40 px^2 99r_dots took): the print's diamond (`small_dots.py`; one stroke's tip left) |
| 99zz_l_small_pairs | 116 | 58 red dot pairs the same pass thinned to one bar (40-125 px^2, 12-24 px long, along the line, standing apart): two diamonds 11.3 px apart (`small_dots.py pairs`; 12 bars were worn shaddas, 99zz_q) |
| 99zz_m_two_ink2 | 223 | two_ink.py's pieces of 30-150 px^2 on the book built with 99zz_k: 104 kept by a stricter read (a grey letter's piece under half the page's black and at most 1.35 times its letter's darkness) and a look at all 186 (`two_ink.py`, TI_FILE two_ink_150_z25.json) |
| 99zz_o_pale_marks | 2 | printed 90's shadda over the light ra: pale with the pale outline (`pale_marks.py`: the one black mark near a pale letter the scan prints pink in its middle) |
| 99zz_p_ra_heads | 444 | 165 light ras whose head was a black ring round a paper counter inside the black word (printed 575's four, 430's, 541's, ...): the ring cut from the word, the head a pale knob in the pale outline, the counter filled (`ra_heads.py`: counters touching a pale letter and the black, the ring read pale on the close-up; 179 found, 14 left out after a look) |
| 99zz_q_singles2 | 46 | twelve red shaddas the red weight pass wore to blobs (printed 17, 63, 127, 134, 211, 212, 258, 266, 435, 506, 520, 601): the book's shadda drawing (0:984258) in red; printed 63's qaf dots two diamonds; 229's red ta 0.75 px thinner and its margin note's waw thinner, with its counter, its tail tip red, a speck gone; 249's red tail joined; 305's black sukun ring closed and red sukun ring even; 90's grey lam stem and grey nun arm grey up to the black letters, its red jims' grey tips gone (`singles2.py`) |
| 99zz_r_diamonds | 1,032 | the hizb markers' small diamonds filled with the cells' pink where their ring has pink cells (4,128 diamonds: 374 inline markers, 658 page-edge rings) (`diamonds.py`) |
| 99zz_s_thin_rings | 1 | the hizb markers' rings (hz_ring, em_page_r0, em_page_r1: every marker) as thin double lines with a light core, as the copy prints them (`thin_rings.py`: each band as its two edges, 1.1 px) |
| 99zz_u_seams | 121 | the light seams this round's pieces left where they meet edge to edge (`synth2017/seams.py` on the book built with 99zz_r: 32 units on 31 pages, 26 pale, 1 red, and the new diamonds' pink against the black): strips along the joins (`seams_fix.py --pages=... --plates=none --edit=99zz_u_seams --prefix=su_`) |
| 99zz_v_ra_pockets | 1,551 | the paper left between a pale letter and the black it joins (the second independent review: printed 24's, 244's, 346's, 412's light ras): in every word with a pale letter, the paper its ink encloses (a pocket) or that a 1.75 px closing of the pale and the black fills (a gap), touching both, of 0.75-30 px^2, read as ink on the close-up: filled pale 0.5 px under the inks round it, the pale outline opened along it and drawn again along the filled letter's own edge, never along the black; all the pockets, and the gaps only where looked at (a third of the gaps read as false bridges); 447 pages (`synth2017/ra_pockets.py`) |
| 99zz_w_juzbox | 2 | plate 3 (the page-edge marker, 475 pages): the juz box's word as the 11-04 build drew it (99zx's median redraw had lost the jim's bowl, ran a stroke into the box's bottom edge and scattered its dots), its knob without the square, 0.35 px thinner: `zz_em_plate_c` in place of `zx_em_plate_b` (a redraw), and the word's dots and hamza marks added to the plate as printed 260's pieces (a plate edit) (`synth2017/juzbox_fix.py`) |
| 99zz_x_singles3 | 109 | the second independent review's single findings (`validate/out/review_1106b/`): the margin notes on a surah's opening letters («الر»، «طه»، «حم» ...) the 2017 copy does not print, deleted on 18 pages (each looked at beside its photo), and printed 305's leftover marks; plate 6's bottom drawing without the black bar 99zy laid on the page-number box (301 pages); printed 87's margin note the 2017 copy adds (three lines under the bracketed word of 4:58, typeset in Noto Naskh Arabic and fitted to the photo: `synth2017/note87.py`); the hizb rings' numbers 99zx dropped on 18 pages put back; printed 4's silent nun grey and its grey tanween whole; 87's red tanween strokes thinner; red counters cut in printed 51, 112 and 317's heads; printed 112's line-5 ya red; printed 123's grey waw heads grey whole (the black square the trace's colour split took from each); 299's grey stem foot and 584's grey bowl grey; 244's fatha moved 8 px right and 3 px up; the inline hizb numbers 48 (printed 477) and 46 (456), traced merged, as the same numbers' drawings from printed 478 and 455; 262's red dots smaller; four light ras on the relaid 317 filled pale (`synth2017/singles3.py`) |
| 99zz_y_bites | 842 | the black bites the old tracer's colour split took out of grey and red letters where a black letter touches them (it calls grey ink black within 2 px of black: a square of black in the letter, the letter's own drawing notched round it; printed 123's waw heads were two): `synth2017/bites.py` found 3,456 black regions inside a coloured letter's outline and ringed by its ink, 1,078 read as the letter's ink on the close-up; the Rust `bookrs bites` took those of 4 px^2 or more (grey) and 3 (red), 458, each looked at on before / after / photo sheets, and left out 7 (heading hatching, a digit 7, two odd leftovers): 451 bites in 421 words. The black drawing traced again at 16 cells a px without the bite (the seam strips over the join with it), within 0.09 px; the bite in the letter's ink, 0.75 px wider over the letter and under the black, so no light seam shows at either edge |

## 5. Your tools (`work/mushaf-photos-2017/validate/`)

Run from that folder, with `python -I`, CPU only. Outputs go to `validate/out/`.

- **Compare a page or a place with the photo**:
  - `python -I compare.py 455` writes the whole printed page 455 in 6 bands, the app above the photo.
  - `python -I compare.py 347 600 440 330 160 --before book_2017_prev1103 --scan` writes one region (x y w h in
    scan px) as BEFORE | APP | PHOTO | SCAN.
  - `python -I compare.py --spots spots.json [--before BOOK]`: each spot `[printed, X, Y]` or
    `{"printed", "X", "Y", "W", "H", "note"}`; sheets of 6 rows.
  The photo is laid on the book through the pipeline's map, then moved onto the book by a local match. When that
  match is weak the panel says "weak match": the photo may be offset there, judge with care.
- **Find what changed between two builds**, by ink class: a red letter turned pale, a grey cap turned red, a hole
  opened, a stroke slimmed. A pure shade change, such as the one red, does not show:
  `python -I changes.py --from book_2017_prev1103 --to book_2017 [--pages 2-604] [--procs 4]` writes
  `out/changes_<from>__<to>.json`, one entry per place: printed page, layer (`text`, or `frame` for the frame and
  heading bands), centre X Y, box W H, area, main transition (e.g. `red -> pale`). It prints counts per transition.
  A sample of its entries is a spots file as it is: `compare.py --spots FILE --pad 15 --before book_2017_prev1103`
  (the transition becomes the row's note; small boxes grow to 90 x 60 px of context).
- **Whole-book checks**: `python -I checks.py book_2017 --two-tone` gives the red colours (expect exactly one,
  F25448), the glyph counts per ink class and the red shapes still drawn in two tones (`out/two_tone_book_2017.json`,
  a spots file).
- In `book_build`: `python -I exp/missing_ink.py book_2017 OUT.json` lists ink the scan has and the book lacks
  (4 workers; its `page` is the book page, printed - 1). Most of these components are deliberate, places where the
  2017 copy differs from the scan (marks moved, loops opened, lines relaid): compare the count and the pages with
  the baseline named in section 11.
  `BOOK_DIR=book_2017 python exp/book_pack.py check pack_2017` (without `-I`) reads the app pack back.

## 6. How to validate

Work in this order and keep notes as you go (section 10).

1. **Whole-book checks** (5 min): `checks.py`, then the pack read-back. One red only; the counts plausible.
2. **The owner's review**: the 91 places answered "pale" (`answers.json` values `pale`, places in
   `pale_review_map.json`: book page, box) must now be pale pink inside a dark outline wherever the copy prints pale
   ink, and red wherever it prints red (one letter can be both: the owner's first remark was "top left of the box is
   red, bottom right is pale"; c071, «ٱَ۬لْأَيْدِۖ», printed 454, surah 38 verse 16, is that case). The 89 answered "red" must
   stay red. Start with any place the owner has marked "Still wrong" on the review page (section 11).
3. **Today's changes**: run `changes.py --from book_2017_prev1103 --to book_2017` on all pages. For each text
   transition (`red -> pale`, `grey -> red`, `red -> paper` from slimming and opened holes, and so on) look at 20
   random places or all of them if fewer, BEFORE | APP | PHOTO. For each place: is the APP closer to the PHOTO than
   BEFORE was? Does it match the print?
4. **Page sweep**: compare 30 whole pages chosen at random, plus the relaid pages (printed 121, 317, 354, 355, 356)
   and the pages with the most changes. At reading zoom, list every difference you see. Zoom on doubtful places with
   the region mode.
5. **Targeted checks** of the rules in section 2: red letters that are not ghunna or qalqala letters; grey letters
   that are pronounced; pale letters drawn red or grey (section 7, item 5).

What counts as a difference worth reporting, most important first:
- a letter or mark in the wrong ink class (red where the copy is pale, grey where it is red, black where it is pale,
  solid where the copy draws an outlined pale shape, a hole the copy has and the app fills);
- a missing or extra letter, mark or dot, or one clearly misplaced;
- a shape visibly different at reading size (a tooth missing, a loop closed, a stroke far too heavy).
Not worth reporting: shade differences, the red/black hairline, 1 px of weight, blur, anything the photo is too soft
or too offset to show (say UNSURE instead).

## 7. Known differences (already found; confirm or refute, do not rediscover)

1. **Frame fans** (pink palmettes in the page frame and the surah heading bands): drawn as rays from the print, but
   about 1 in 5 opens from the wrong end (the spade-shaped corner fans), and density varies. The owner: fans need not
   be 100% right. Report only a fan drawn solid or in the wrong colour.
2. **Trace shapes left**: fixed 2026-11-05 (99q): printed 31's red sin, 135's waw, 534's mim, 552's and 208's mim
   stems, 472's ba dot, 175's red sukun (a ring now, where the copy has it). And every letter's dot since 99r: the
   book drew them round (a pair one blob), the copy prints squares standing on a corner, a pair's two apart by a
   hairline. A dot drawn round, or two dots touching, is a finding; the larger round mark (0:984093, a disc in print)
   stays round on purpose. Until 2026-11-06 the diamonds came out 20 % small (a lost corner rounding); a dot clearly
   smaller than the copy's is a finding.
3. **Ornament pink missing**: the rosette cell (printed 333) was already right; the heading band's corner wedge (568)
   pink since 99q. Known and left on purpose: in the side bands' heart motif the frame plates' thin dark lines along
   the pink petals stop about 10 px short of the dot (printed 600, 546: every page, plates 5 and 6); the owner,
   2026-11-05: "not important to fix". (Two tries in `fix2017/frame_vlines.py` were wrong and are not applied.)
   Do not report it.
4. **Two-tone red shapes**: 24 red shapes on 14 pages carried a second tone at handoff (`checks.py --two-tone`).
5. **Pale letters drawn grey or black**: fixed book-wide on 2026-11-04 (98b, 99c: every grey or mauve glyph the
   check read pale, the basmalas' slanted stroke); confirm on samples.
6. **Grey caps not read**: fixed 2026-11-04. The close-ups failed beside the page's frame (the photo's frame lies off
   the book's there); they now match the text alone there, and 99e2 makes every piece of a letter the ink its photo
   shows (the owner: "my copy never mixes colors on the same letter"; no photo of the copy shows a letter in two
   inks). A letter still drawn in two inks, other than the pale style's fill and outline, is a finding.
7. **Black letters** come from the scan trace of the earlier printing. Measured over the book (2026-11-05): as heavy as
   the print's on average; the 36 shared mark drawings heavier at most of their uses thinned (99v). A mark that looks
   heavier at one place is where the copy printed lighter (the same drawing reads lighter elsewhere): not a finding.
8. **Red stroke weight**: thinned book-wide on 2026-11-04 to the print's (99, 99a, and 99e3 for the letters near the
   page's sides, measured against the black near them: the photos are softer there). A red letter clearly heavier
   than its print at reading size is a finding.
9. **Relaid pages** (printed 121, 317, 354-356) were laid out anew; the whole-book passes left them out. Looked at
   whole on 2026-11-04 night beside the copy: the line breaks, the moved lines, the margin notes and the markers sit
   as the copy has them (the photo's warp is off on these pages: judge positions within each image).
10. **The page-edge labels**: fixed 2026-11-04 night (99l): «ثمن» has the tha's three dots and the nun's dot, «ربع»
    and «نصف» their counters; every marker's label and pink follow the book's eighths (480 markers).
11. **Inks the print does not use**: none left (99e5 in the words, 99h and 99i in the furniture, 99j the last six on
    the relaid pages). A letter in lilac, mauve or a pink other than the pale style's, the ornaments' pinks or the
    coral of the margin markers' crowns, is a finding.
12. **Pale letters**: every hole in a pale letter was closed (99e7), then the pale waws' looped heads given the counter
    the copy prints (99k: 39 waws, printed 273's among them; the 75 round-headed pale letters looked at one by one).
    A pale letter with a looped head drawn solid where the copy shows a hole is a finding.
13. **Small pale marks** redrawn from their photographed copies (99e6): the oval ring with its counter, the double
    diamond as two squares (printed 200's in red, 99j).
14. **Frame hearts and corner fans**: their hot-pink middles are now the frames' light pink (99i); the copy may draw fan
    rays there, the app a solid shape (the owner: fans need not be exact; the photos are soft at the page's edge).
15. **Frame plate 5** (300 pages): a black blob over the right band's X ornament (rows 2040-2305) fixed 2026-11-04
    night (99m). A shape in the frame that the scans and the copy do not have is a finding: look at the frame on
    several pages, a plate's fault repeats on every page that uses it.
16. **The text checks** (2026-11-04, late night; `work/mushaf-photos-2017/textcheck/README.md`): every verse number
    read right (6,214); every waqf sign the book draws sits on the word the app's `quran/waqf.json` gives it, with its
    kind (the data corrected: 34:3's SLA after «لتأتينكم», and the 25 lazim mims the scans and the copy print, which the
    waqf pipeline could not see); the red letters follow the copy's rules (red = ghunna and qalqala; a rule joining
    two words painted only when the reader reads on, a word-end qalqala only where he stops): the 16 words left are
    rule gaps or the copy's own (2:1 at the paired dots, 34:22's dal black on the scan and the photo); the dots and
    vowel marks differ from the scans only where the copy does (moved marks, marks the 2017 printing removed or added)
    but for two iqlab dots, restored (99n). A mark, a red letter or a black one that contradicts these and the photo
    confirms is a finding.
17. **The photo checks** (2026-11-04, late night, second round; `textcheck/README.md`, 99o): every grey and pale
    drawing's colour read on its own page's photo (pale ink is pink inside a thin dark outline, grey solid and neutral;
    a page's grey and pale set its own scale, the photos' casts differ), every drawing's ink (black, grey, pale, red)
    and every pair of touching drawings of two inks (one letter, one ink), the dots and vowel marks against the photo
    (the scans' were checked before), and the five relaid pages line by line, waqf signs included. A grey drawing
    reading 0.2 to 0.35 of the way to pale is kept grey unless its word is pale in most of its other places. Pieces
    under 8 px² of another ink on a letter were left (not visible). A drawing whose ink the photo reads otherwise is a
    finding.
18. **Red qafs' slit** (99zb): a red qaf starting its letters has its head on the stroke under it with a slit of paper
    between them, open at the left. Cut on the 36 where the close-up and the scan both read it whole, and carried on
    for 42 more (99zj) where the close-up's dip runs past the book's slit by more than the blur; the others' dips end
    within the blur of the book's slit, as the copy prints them.
    Black qafs come from the scan trace of the earlier printing and keep their slit.
19. **Marks the 2017 printing set elsewhere**: some marks sit a few px off the earlier printing's place in the copy
    (printed 451's open tanween 9 px lower; the waqf signs «ج» and «صلى» 5-8 px higher on several pages). Red
    sukuns found so are moved (99q, 99z), 99zc's strokes and rings, and 99zo's 73 marks read against the ink round
    them (dots and signs too) with 11 of 99zc's moved on. At a line's end (150 px from the text block's sides) no
    reading holds across: the photo squeezes towards the binding (the two tests lean opposite ways there), so marks
    there keep the scan's place across (34 of 99zc's set back) and moves there are not findings unless up or down.
    A mark a few px off, of the right shape and ink, is not a finding. 2026-11-06, late: every one of these read again
    against its line with the window registered round it, the mark left out (`synth2017/line_place.py`; 99zo now):
    176 of the re-check's and 99zc's marks are not settled by the photos (the ink round them registers under 0.75,
    mostly by the binding): they keep the book's place, listed in `synth2017/moves_verdicts.json`. Read twice more
    (`fold_rel.json`): a wider search (25 px, squeezed to 0.6, blurred to 2.5 px) registers their windows but places
    marks of known place wrong 7 % of the time, and read against the glyphs within 30 px of the mark (0.7 % wrong on
    the known) the neighbours are not found on the fold's close-up or disagree; the five read off all stand at a
    line's very end by the binding. 175 left (printed 179's «صلى» piece was set with its sign): the photos cannot
    place them. The owner's flat retakes of 20 of their pages (2026-11-06) place their 47: 16 moved (99zu), 31 in
    place. The marks the earlier reads failed on there failed mostly on the page frame, which the window lacked
    (`line_place.py` now draws the plates), but on the page-by-page photos even with it 7 of their 11 'off' reads are in
    place on the retakes: by the binding only a flat photo places a mark. The owner retook the other 118 pages the same
    day: of their 128 marks 40 moved (99zv), 88 in place. Every one of the 579 now has its place: 98 moved (99zo 42,
    the retakes 56), 377 in place (119 on the retakes), 104 within 2.5 px.
20. **Grey marks**: the text's greys are one grey since 99zl, 999999, as light as the copy prints them (0.70 dark;
    the book drew 93 shades). The copy's grey is a screen (section 2): its thin strokes break up on a photo and read
    lighter and thinner there. Judge the grey's ink class and shape, not its weight or shade.
21. **The open tanween's second stroke is grey where its nun is assimilated** (idgham: «بَارِزَةࣰ وَحَشَرْنَٰهُمْ»,
    «مَّنضُودࣲ مُّسَوَّمَةً», «هُدࣰى», ...): the copy prints it grey, not pronounced (the legend's grey). The book draws
    it so; 99zk fixed five the trace drew black. Not a finding.
22. **Stroke weight**: a mark one photo reads lighter or thinner than its line is not a finding by itself. Read again
    on a second photo of the page (the owner's spreads of 2026-10-30: `synth2017/thin_alt.py`), the marks the
    page-by-page photos read thin read as their line (99zi's first 752 on 41 pages: 1.01 and 0.98 of it, against 0.75;
    the two photos' reads correlate 0.27), so 99zi now thins only what both read thin. By the binding the ink in a
    mark's place reads light for every mark on both photos (the gutter), and the strokes read across there read as
    their line on the spreads (82: median 1.00, none 0.8 or less): those marks keep the scan's weight (`scan_weight.py`:
    the trace keeps it). A mark there read lighter is a finding only if a flat photo shows it.

## 8. Pitfalls

- **Printed page = book page + 1.** Off-by-one here sends you to the wrong photo.
- **Photo alignment**: the maps can be a few pixels off near page edges and corners (10 to 40 px within 80 px of the
  text block's sides on printed 404-447: a mark there cannot be judged from the map; printed 404 and 447 were
  retaken flat on 2026-11-05 and checked, see section 11); `compare.py` corrects locally
  and flags weak matches. The relaid pages (printed 121, 317, 354-356) were laid out anew and align less well: on
  printed 355 the map puts the text two lines off, on 354 it drifts a line by the bottom. Match each line of the
  book on the whole photo page (`textcheck/relaid_find.py`); printed 355's first two lines and 356's first fall
  outside the map: read them on the original photo, turned (`ROTATE_90_COUNTERCLOCKWISE`).
- **Rotation tags**: a viewer's rotation re-saved `IMG20261031110901.jpg` (printed 578) on 2026-11-04 18:16 with EXIF
  orientation 8, and OpenCV turned it on reading: every photo check of printed 578 read the page sideways until
  `orig2017c/common.read` read photos as stored (`IMREAD_IGNORE_ORIENTATION`). A page whose checks all fail at once:
  look at its photo's header first.
- **Blur and colour** vary from photo to photo (some pages were shot in warm light). Judge ink class and shape only.
- The frame's pink is a halftone screen: it looks grainy on close-ups.
- **Do not use the scan as the truth.** It is an earlier printing, the source of the trace; where it and the photo
  disagree, the photo wins.
- Anti-aliasing and the photo's blur make every edge soft: a 1 px difference is not a difference.
- The detectors used so far were fooled by the red/black hairline (it reads like a pale letter's light middle), by
  pale fills inside grey letters and the grey screen's texture (they read like holes), and by thin black lines, which
  read light on a blurred photo (a first black-to-pale pass took a verse rosette's frame). Expect the same if you
  write a detector: test redness as well as darkness, and look at every result.

## 9. Rules for you

- Do not change `edits_2017/`, `book_2017/`, `pack_2017/`, the app or anything in Downloads. Do not commit or push.
  If you think something should be fixed, report it with evidence; the owner decides.
- CPU only, never the GPU. At most 4 worker processes: 12 kept the disk at 100%. The owner runs other jobs on this
  machine (a `tiles.com` server, the mosque dataset's `prepare_*` scripts): never stop or slow them on purpose.
- Run Python with `-I`. Write your files in `validate/out/` or a scratch folder, never into the photo or scan folders.
- Arabic you quote comes from the book's own text (the `text` field of a unit in the page JSON), never retyped.
  Western digits (0-9) only in anything you write for the owner.
- When the photo cannot show it, say UNSURE. Do not guess.

## 10. Report

Write `validate/out/findings.json`, one entry per place:
`{"printed", "X", "Y", "W", "H", "what": "red where the copy is pale", "app", "print", "severity": "high|medium|low|unsure", "known": "item of section 7 or null", "sheet": "out/spots_NNN.png"}`
and sheets for every finding (`compare.py --spots`). End with a short summary in plain words for the owner: how
many places checked in each step of section 6, how many matched, the differences by kind with two or three
examples each, and what you could not judge. Show sheets, not just numbers: the owner reads pictures.

## 11. Status at handoff (2026-11-08, 05:10): book_rt10, fifth build

`book_rt10d` (`pack_rt10`; nothing committed; `book_2017` still ships) is the fifth build (`finish_rt.sh 10 8` from
`book_rt8c`, 04:19-04:54). Since the third build:
- the photo reading was biased: each reading aligned the photo on the new book's drawing alone, which pulls the photo
  onto the new shape wherever the two books draw a letter apart (printed 556's red jim, 2 px). `tails`, `residuals` and
  the photo sheets now align the photo on the ink both books draw; by the page frame, where the photos' maps drift
  5-10 px, they align over 10 px and read only at a correlation of 0.5 or more (else UNREAD, a fault). A deep
  difference on a relaid page is now a fault (RELAID) until its box is reviewed, and the reviewed fixes' boxes in
  `fixes/expect.txt` count as reviewed (README step 13);
- the sharper reading found 12 faults, each settled on `book_2017` | new book | photo: printed 556's red jim, whose body
  the print sets as a straight bar where the trace drew a curve 2 px low, is now `book_2017`'s (`refglyphs` with
  `fixes/ref_glyphs.txt`, a new pass after `dropglyphs`); two tails by the frame the photo prints and the trace left
  short are drawn (`fixes/tails_draw.txt`: printed 17's grey tail, printed 231's red mim tail, which `book_2017` ends in
  grey); eight stroke ends the new book draws longer than `book_2017`, where the photo's faint end runs as far, stay
  as traced (`fixes/tails_skip.txt`: printed 5, 29, 108, 110, 137, 324, 369, 417). Printed 108's mim was also tried
  as `book_2017`'s and left: its tail ends 2 px short in a notch;
- at 16x the fourth build (03:32-04:08) showed a notch of paper about 1 px across where a piece drawn in another ink
  than `book_2017`'s met the new stroke (printed 231's tail; printed 90's lam at both ends of the bridge): such a piece
  now takes `book_2017`'s stroke of that ink along the join too, and the fifth build draws both as one smooth stroke.

The final checks of the fifth build:
- `bookcheck` PASS: no whole-book failure (no residual fault, no pale gap, no thin stroke `tails` would still draw),
  all 95 reviewed spots, the photo check's 184 notes the reviewed baseline, none new or gone;
- `residuals`: 336 differences against `book_2017`, 0 faults (183 the new book's ink the photo prints, 3 ink only
  `book_2017` draws, 95 + 11 edges and tips, 20 covered, 24 reviewed);
- `missing`: 18,012 components against `book_2017`'s 17,973: the 115 the new book adds are all classed (95 edges, the
  new black 0.5 px a side thinner as the photos print it; 20 under half a px^2), none unexplained; 20 of `book_2017`'s
  are gone;
- `unitdiff`: no piece in another word; its 24 lost and 197 gained pieces are all among the residuals' classes;
- against the first build (`book_rt10d_prev`): 351 patches, 344 inside the regions the fixes drew (with the 24 fathas'
  boxes), the other 7 the same as the third build's (printed 3's fatha back in place, the bare outlines gone); against
  the fourth build (kept as `book_rt10d_v4`): every page layout byte for byte the same, only `tails.otf` differs;
- `twoink` 0; `pack_rt10` (layouts 4.16 MB, fonts 25.78 MB) reads back on all 603 pages; on the Pixel 6 (debug build
  carrying the pack; font scale and density put back to 1.8 / 460) printed 556's jim, 17's and 231's tails, 108's mim
  and 90's lam render as in the photos; report version 7.

Outside the book, for the owner: the scans archive (`quran_pages-d5487aab36c9.zip`, built) is not on the download server
until it is uploaded with credentials that can write to the bucket `tunisian-quran-assets` (the token sent got 401, the
R2 keys 403, 2026-11-07); which book ships is the owner's choice.

## Status earlier (2026-11-08, 03:00): book_rt10, third build

`book_rt10d` (`pack_rt10`; nothing committed; `book_2017` still ships) was built again from the transfer on
(`finish_rt.sh 10 8` from `book_rt8c`, 2026-11-08 02:23-03:00), after a check that sorts every difference against
`book_2017` (`residuals`, README step 13) found 15 faults in the second build:
- three pale sukun rings with a second, bare outline (printed 594's «ٱُ۬لنَّجْدَيْنِ», 602's «خَوْفِۢ» and
  «ٱَ۬لْبَيْتِ»): where the 2017 copy sets the ring elsewhere than the scan, transfer laid `book_2017`'s ring in the
  copy's place and dropped the new ring's fill, but kept its outline. A new pale outline now goes with its fill (828
  such outlines: the other 825 lay under `book_2017`'s own outline of the same ring or dot and showed nothing);
- four strokes the photo prints that the new trace broke, read below the photo bar or in another ink
  (`fixes/tails_draw.txt`): the grey lam of «وَاجْعَل» (printed 90), broken between its stem and its bowl, which
  `book_2017` bridges in black (now grey), and grey ends on printed 285, 352, 431;
- eight places that are not faults, each looked at on `book_2017` | new book | photo at 8 px a book px
  (`fixes/tails_skip.txt`): grey blobs at a join, under a fatha and in a heading band, a red tongue in a counter, and
  two alifs, all ink `book_2017` alone draws; two red strokes the new book draws where the photo prints them too
  faintly to read by colour.
The third build: `residuals` sorts its 343 differences against `book_2017` (the missing-ink check's components and
each word's ink) and finds no fault: 90 on the relaid pages, 194 the new book's ink the photo prints (most of them
light ra heads `book_2017` draws broken), 19 edges and tips (the new black 0.5 px a side thinner, as the photos print
it), 18 covered, 6 by the frame, 4 ink `book_2017` alone draws, 12 reviewed. `bookcheck` (now with the residuals'
faults among its whole-book rules) PASS: no whole-book failure, all 95 reviewed spots, the photo check's notes the
reviewed 184, none new or gone. Against the first build: 346 differences, 339 inside the regions the fixes drew, the
rest printed 3's fatha back in place and the three bare outlines gone. On the Pixel 6 the lam, the rings and the grey
ends render as in the photos (font scale and density put back to 1.8 / 460). Report version 6.

The second build (2026-11-08 01:21-01:58) had fixed, against the first (`book_rt10d_prev` / `pack_rt10_prev`, kept
for comparison), what the new checks against `book_2017` found there:
- `transfer` slid 25 fathas 6-9 px up their own slant (printed 278 «يُنَزِّلُ», 3, 9, 18, 114 ...): `book_2017`'s
  heavier black filled half a mark's ring, so a mark in place passed for one sunk in another letter, and a long mark
  slid along itself stays four fifths on its own ink. A glyph lying four fifths or more on `book_2017` ink no other new
  glyph draws now stays. The 233 other moves (sukuns and fathas the 2017 printing sets about 10 px lower than the scans)
  were looked at against the photos: right;
- the tracer broke or shortened thin strokes the scans print light (printed 8's grey letter of «نَجَّيْنَٰكُم» in three
  pieces, a third short; grey alif ends; red and fatha ends): `tails` (after `dropglyphs`) draws the missing part from
  `book_2017` where the photo reads ink there, running on 8 px (grey) or 5 px (red) along the stroke so the join does not
  show: 85 pieces (65 grey, 12 red, 8 black), 47 left where the photo reads paper (`book_2017`'s own bridges to red dots,
  black tips on red letters, alifs it draws too long), none by the page frame. `fixes/tails_skip.txt`: printed 54's
  iqlab mim, where `book_2017` draws a larger head than the print and laid over the new one made a head with two
  counters;
- `palehead` closed only the gaps on pages with something else to fix (it left the page early): the gaps between a
  pale letter's head and the stroke it joins are now closed on every page (361 letters drawn again for them), with the
  fine grid's slivers and the hairline channel at the stroke filled and the fill grown under whatever stroke it meets;
  `gapfill` covers the last sliver the redrawn outlines leave (printed 295); a fourth `oneink` gives a gap the print
  fills with the other letter's ink that letter's ink (printed 594's red notch); `fixes/pale_heads.txt` takes printed
  594's black crescent at a pale diamond dot into the dot;
- five passes and checks stopped one page short (`palehead`, `paleedges`, `palecounters`, `bookcheck`, `glyphboxes`
  ran over files 1-602): the last page (printed 604) is now in all of them;
- checks added: `unitdiff`/`unitsheet` (which word each piece goes with, against `book_2017`: no piece in another
  word, so large text lays every word out with its own marks), `seams` with `SEAMS_ALL=1` (seams across inks: 2 in one
  ink and 39 across inks against `book_2017`'s 3 and 176, each an edge row a tenth of a px lighter, none visible),
  `missing` against `book_2017`'s list (18,008 components against 17,973; the 115 the new book adds are relaid lines,
  pale letters the check does not count as ink, and `book_2017`'s own specks), and in `bookcheck` no pale gap left and,
  with `--ref=book_2017 --tails-skip=fixes/tails_skip.txt`, no thin stroke `tails` would still draw.

The final rechecks of `book_rt10d`: `bookcheck` PASS (no whole-book failure, all 95 reviewed spots, the photo check's
184 notes all reviewed: the baseline lost two, printed 28's, which the gap closing fixed, and printed 214's, a thin red
mark the check no longer flags); `twoink` 0; the first build against the second (`inkdiff`, held against the glyphs the
fixes drew): 337 differences, 335 inside the fixes and printed 3's fatha back in place; 24 of the gap closings looked
at against the photos; `pack_rt10` (layouts 4.16 MB, fonts 25.78 MB) reads back on all 603 pages; on the Pixel 6 (debug
build carrying the pack; font scale and density put back to 1.8 / 460) the pages render whole with the fixes; report:
`docs/mushaf-retrace-report.html` (then at version 5; the file holds its last version, 7). `book_2017` has faults the
new book does not: light ra heads broken or missing (most of `unitdiff`'s 203 pieces only the new book draws), printed
142's grey stroke.

## Status earlier (2026-11-07, evening): book_rt10, first build

`book_rt10d` (`pack_rt10`; nothing committed; `book_2017` still ships) is `book_rt8`'s trace carried on with every fix
so far (README step 13; run: `finish_rt.sh 10 8` from `book_rt8c`; the steps from the digits on were run again with
`resume_rt.sh 10`, reusing its photo check, once `palehead`'s bare-outline rule was narrowed and `dropglyphs` added).
New since `book_rt9`:
- `transfer` drops the new trace's pale outline round a letter the 2017 photo passes drew again (91: book_rt9 drew a
  second, rounder outline round the ya's diamond dots of «عَلَيْهِ» and the like and round light ra, printed 6, 141,
  594; `dupale` lists two outlines or two fills of one word whose boxes overlap: none left with two outlines);
- `palehead` (after `inkscan`): 52 pale letters whose head, or a bit of it, the trace drew black where they join a
  black letter are drawn again pale with their outline: 47 bits from `twoink`'s pale mode (`TWOINK_PALE=1`; printed
  556's ra tail drawn as a black crescent among them), six whole black heads the photo and the scan both read like
  the page's pale letters (printed 281, 333, 353, 367, 546, 551), and reviewed boxes in `fixes/pale_heads.txt`
  (printed 551's head drawn with its stroke in one black glyph; 546's, 101's and 417's heads left short of their
  stroke; 227's head with a hole in its fill); `fixes/pale_keep.txt` keeps six pieces (black strokes' edges where a
  pale outline peeks out under them, an alif's end); printed 21's fatha, made pale by the transfer without the 2017
  outline, gets its outline back. After it the pale mode finds only six whole black letters touching pale ones and
  the six kept;
- `palecounters` lists every hole in a pale letter (252 on book_rt10) with the scan's and the photo's pinkness in
  it; small holes blur pink in both, so each was looked at: the counters of the 2017 pale sukun rings and of pale
  waw heads (lin waw: «ٱلْمَوْتِ», «ٱلْيَوْمَ», «خَوْفٍ») stay; 52 holes in light ra heads and tails and thin pale
  strokes, which your photos print solid (printed 422 «رِزْقًا», 261 «وَأَنذِرِ», 217 «ٱلْمُنذَرِينَ»), are filled
  (`fixes/pale_heads.txt`, `paper` boxes; most are in `book_2017` too);
- `fixes/print_inks.txt` also makes printed 556's shadda over «وَّاسْتَغْنَى» grey and printed 152's red waw's tail
  end red (an old edit's black blob);
- `dropglyphs fixes/drop_glyphs.txt` (after `digits`): three pale ra where a 2017 edit left its old outline beside its
  new one, in both books (433's draws a line through the tail; 429's and 333's stop short of the head);
- a regression check, the run's last step (`bookcheck`, README step 13): whole-book rules (no letter in two inks, no
  black bit in a pale letter outside the reviewed keep list, no pale letter with two outlines, no word glyph in an
  ink the print does not use), every reviewed fix held as an expectation (`fixes/expect.txt`, 91 lines), and the
  photo check's notes against the 186 reviewed ones (`fixes/photocheck_baseline.json`): it fails on any of them.
  The owner asked for it after book_rt9's 91 doubled outlines slipped past every check; its first run caught the
  hole boxes left unfilled on pages with nothing else to fix and two black tips under light ra heads;
- a comparison of book_rt9 and book_rt10 (`inkdiff`, each difference held against the letters the fixes drew:
  `glyphboxes`): 168 differences, 166 inside the fixes, one intended (printed 594's old round outline), and one
  regression: printed 142's grey stroke beside «لَّا» (a scan artifact a 2017 edit copied; book_rt9's photo check
  flagged it, book_rt10's did not). The owner confirmed it is not in the copy; it and the three other specks the
  photo check takes out are now in `fixes/print_inks.txt` with TO `none`, and the regression check lists reviewed
  photo notes that disappear;
- the final rechecks of `book_rt10d`: `bookcheck` PASS (no whole-book failure; all 94 reviewed spots hold; the photo
  check's 186 notes are the reviewed ones, none new, none gone); `twoink` 0; the pale mode finds only six whole black
  letters touching pale ones and the six kept; no pale letter with two outlines; no word glyph in an odd ink; book_rt9
  → book_rt10: 167 differences, all inside the fixes; `pack_rt10` (layouts 4.16 MB, fonts 25.78 MB) reads back on all
  603 pages; on the Pixel 6 (debug build, `-PquranFonts=pack_rt10`; font scale and density restored to 1.8 / 460) the
  checked pages render whole with the fixes; report: `docs/mushaf-retrace-report.html` (then at version 4; the file
  holds its last version, 7);
- speed (the owner: "use 10 threads not 14", then "rewrite it"): the runs use 10 threads; the two-ink analysis works
  on flat masks round each glyph and draws the frame only near the words (`twoink_page_fast`; `twoinkab` against the
  old code on the whole book in both modes: the same 110 pieces, one tie between two inks now broken by name); a
  two-ink pass of the book takes 74 s instead of about 200 s. Measured: tiny-skia's rasterizing was 3% of the old
  check; the frame's few page-sized pieces are most of what is left.

Open: publishing the scans archive (owner); the owner's decision on the new book.

## Status earlier (2026-11-07, afternoon): book_rt9

`book_rt9d` (`pack_rt9`; nothing committed; `book_2017` still ships) is `book_rt8`'s trace carried on with every fix
since `book_rt6` (README step 13; run: `finish_rt.sh 9 8` from `book_rt8c`, then a second `oneink` pass and
`inkfix`):
- black thinned 0.5 px where it meets the paper (`weightfit`: the scans print letters 0.44 px and fathas 0.54 px a
  side heavier than the print; after it 0 to -0.25 px), hairlines and counter walls kept;
- `photocheck`: every glyph of every page against its photo (lined up block by block, then glyph by glyph): no wrong or
  missing letter or mark; its 191 findings are the camera's blur on thin red marks, a photo set's warm cast and the
  page frame, except the compact extras (scan specks the print does not have), which `dropextras` takes out (4);
- letters in one ink (`twoink`/`oneink`): 66 pieces of a word's glyph lay inside a letter of another ink (red blots
  in pale letters, black ones in grey letters, slivers of a pale fill between black or red strokes); all now take
  their letter's ink (two passes, fonts `oneink.otf`, `oneink2.otf`);
- `transfer` no longer adds a `book_2017` piece that only puts a hair out of the new letter (54: printed 135's nun);
- grey glyphs your photo and the scan both read pink (`inkfix`, from `PHOTOCHECK_STATS`): 8 small grey bits where a
  grey letter meets a red one are that red letter's end (printed 31, 32, 70, 134, 523, 531), and printed 572's ra tail
  and 602's small ring are pale letters (both books drew them grey): drawn pale with their outline, 602's counter
  where the scan and the photo show it;
- the reader's "download failed" card no longer covers a debug build that carries the book (`QuranAssets.bookBundled`);
  a release build still needs the rebuilt scans archive `quran_pages-d5487aab36c9` published (404 today);
- `pack_rt9`: layouts 4.16 MB, fonts 25.79 MB (the four small fix fonts included), all 603 pages read back; `twoink`
  finds no piece in another ink left; on the Pixel 6 (debug build, `-PquranFonts=pack_rt9`) printed 53, 82, 117,
  135, 509, 572 and 602 render whole, 602's sukun over the ya of «وَالصَّيْفِ» a pale ring with its outline;
- report: `docs/mushaf-retrace-report.html` (then at version 3: the fixes above beside your photos; the file holds its
  last version, 7);
- the 2017 edit `99c_inks_more` drew 359 letters pale from its photo readings: all looked at one by one (`editboxes`
  + `PHOTOSHEET_SCAN=1`: scan | book | photo); nine tanween dammas the scan and the photos print grey (printed 26, 27
  twice, 28, 29, 51, 53, 54, 307; «غَفُورٌ رَّحِيمٌ»: the tanween merged into the next letter, not pronounced) are now
  grey (`setgrey fixes/grey_tanween.txt`; the shipping `book_2017` still has them pale); the other 350 are pale in the
  photos as drawn, or grey in the book already;
- the final whole-book rechecks of `book_rt9d`: `twoink` finds no piece in another ink; `photocheck` 186 notes, all
  read: blur on thin red marks, where red and grey ink overlap at a join (it reads dark), a photo set's warm cast, the
  page frame, and relaid pages (printed 354-356 are set two lines earlier than the scans; the photos' maps bend toward
  the scan's lines there, so the check reads other text); no grey glyph left that the photo and the scan both read
  pink;
- the scans archive is built (`android-app/quran-assets/build/quran_pages-d5487aab36c9.zip`) and still answers 404 on
  the CDN: it goes up with `quran_assets.py publish` and the owner's Cloudflare credentials.

Open: publishing the scans archive (owner); the owner's decision on the new book.

## Status earlier (2026-11-07, morning): book_rt6

The whole book traced again with every fix below (`book_rt6`, `pack_rt6`; nothing committed; `book_2017` still ships):
- rebook 20 min on 4 threads (a piece the plates leave in parts is traced part by part: the frame's letters had a
  page-sized grid), cluster 10 min (173,868 shared drawings), transfer 3.5 min, digits 6 min (11,536 verse-ring and
  636 hizb-ring digits from the photos), pack 30.5 MB (layouts 4.17 MB, fonts 26.29 MB), all 603 pages read back;
- `inkdiff book_2017 book_rt6d`: 91,628 patches (book_rt4: 109,352); the 24 largest are all where the new book
  follows the photos (grey letters `book_2017` bites black, pale letters it fills with black strokes);
- `bookrs sources book_rt6d book_2017`: 684,209 glyphs, 75.0% the new trace, 23.2% `book_2017`'s drawings (110,044
  diamond dots, the furniture, the hizb rings, the photo-set signs and rings), 1.8% digits from the photos;
- red area against the photos (`redprobe`, 13 test pages): the new book 1.276, `book_2017` 1.274;
- on the Pixel 6 (debug build, `-PquranFonts=pack_rt6`): printed 3, 71, 121, 331 and 559 render with the right inks,
  rings, markers and frames. The reader lays its "pages not on the device" card over every page: the rebuilt scans
  archive `quran_pages-d5487aab36c9` answers 404 on the CDN (not published; the owner's credentials);
- the fixes since book_rt4 (README step 13): `edit_ops.rs` (OP_WINS 18 files: what they delete, the scan's copy of a
  mark they set again, is left out; the hints moved back to the scan's places: unit moves, mark moves, marks set again
  by a delete and an add, undone last first); hints registered on each piece (up to 2 px); a 2017 counter needs a
  one-ink ring and keeps a 3-cell wall; grey joins split where the scan prints the grey lighter; transfer keeps a grey
  letter grey where `book_2017` draws a fifth of it grey; a `book_2017` glyph added where no kept new glyph draws it;
  each red join thinned to `book_2017`'s red area (0-1.5 px, counters' walls and hairlines kept); a pale letter's
  holes filled unless a 2017 counter, no dome counters in pale letters; pieces given to words never ornaments;
- the report the owner was sent: `docs/mushaf-retrace-report.html` (then 15 side-by-sides; the file holds its last
  version, 7);
- the photos: `bookrs photosharp` reads every photo set's edges 1.3 to 2 times as wide as the scans' (scans 1.75 px,
  the sets 2.8-3.4 px, the sharpest photo 2.3 px; the WhatsApp copies are the originals made softer). An AI enhancer
  was tried (the owner: "ai enhancer can be used if they match 100% the book page"; gpt-image-2.6-sunburst, the
  owner's OpenAI key): `bookrs imgtest` (marks, inks, edges within 0.5 scan px, the enhanced image seen through the
  camera's blur) found every mark and ink kept but 2.4% of its ink over 0.5 scan px off; held to the photo (`imgfuse`)
  it passes (0.02%) with halos round the strokes. Not used.

Open: publishing the scans archive; a page-by-page check against all the photo sets together; fathas and black marks
about 0.5 px heavier than the photos (as `book_2017`); printed 550's jim dot; the owner's decision on the new book.

## Status earlier (2026-11-07, night): the book traced again

The owner chose (2026-11-06 night) to trace the whole book again from the scans with a new tracer in Rust and redo
every later step in Rust (README step 13; `book_build/rust/bookrs`). `book_2017` stays the book to ship until the
re-traced one is checked as at least as good. Built so far (nothing committed):
- the tracer (`bookrs retrace`), checked on printed 3, 50, 112, 123 and 317 against `book_2017` and the photos: grey
  letters without black bites, red letters one red with their counters, the light ra pale inside its thin dark
  outline, thin red tails without black tips, counters as wide as the photos show them;
- `rebook` (the new pieces given to `book_small`'s units; the whole book in 35 min on 4 threads: 673,978 glyphs,
  65,242 specks of 2.8 px on average left out as before), `cluster` (shared drawings; on two pages 4 patches of a
  pixel or two against the unclustered book), `transfer` (the 2017 decisions: unit moves, colours, added and removed
  marks, the photo-read type), `digits` (the ring numbers from the photos' consensus), `inkdiff` and `cmp` to compare;
- the 2017 book's inks are the tracer's hints (`rebook --hint=book_2017`): where it draws red or pale, a flat core
  takes that ink and the spot is never a counter (the scans lose a pale letter's colour: its head read as a paper hole
  in a black ring). Not on the relaid pages (printed 121, 317, 354-356);
- on printed 3, 50 and 123 the transferred book against `book_2017`: 455 patches of 3 px^2 or more, all slivers at
  joins and edges, most where the new book follows the photo better (grey letters joined to black, counters).
- the whole book (2026-11-07, `book_rt2`: rebook with hints 50 min on 3 threads; cluster 10 min: 160,901 shared
  drawings in 22.9 MB at a 0.5 px fit; transfer 2 min; digits 4-14 min): with the hints only 2,589 glyphs needed a
  2017 colour (9,333 without) and 82 a 2017 pale outline (4,505 without); 404 marks registered where the 2017 book
  sets them (a glyph a quarter to three quarters over 2017 paper, or sunk in a 2017 stroke, moved up to 12 px where
  four fifths of it land on 2017 ink no other glyph draws and the ink ends round it); 11,549 verse-ring digits and
  629 hizb-ring digits drawn from the consensus of the photos (the hizb numbers read on the photo at their own size,
  0.69 of the verses', two-digit drawings parted at their thinnest column);
- red width read on the photos (`bookrs redprobe`, 536 red glyphs on 10 pages): book_2017 draws 1.24 times the
  photo's half-strength red, the new book 1.28: the same within a tenth of a px a side (no red-weight pass needed);
- `inkdiff book_2017 book_rt2t` on every page: 96,554 patches of 3 px^2 or more, nearly all edge slivers; the largest
  were a red mim joined to a grey letter traced one ink (fixed: a join the hints ink in two is two letters; book_rt3
  traced with it), the hizb rings (now the 2017 book's whole, their numbers in the photos' digits), moved marks
  (registered);
- packed (`bookrs trim`, `sortdraws`, `pack`, `packcheck`; every draw sorted lightest first then by glyph id, each
  unit's box grown round its glyphs' origins, as the QBP3 layouts need): pages 4.15 MB, fonts 24.13 MB, plates
  22 KB, about 28.3 MB on a phone (book_2017's pack: 30.1 MB); all 603 pages read back, the largest move 0.016 px.

Open: book_rt3 (with the two-ink fix) through cluster, transfer, digits, pack; the Pixel 6; a dot the 2017 edits
moved with its letter where the 2017 dot is a blob of another shape (printed 550's jim) stays at the scan's place.
Black marks (fathas, sukuns) are as thick as the scans print them, as in `book_2017` (the 2017 print's are thinner:
a weight pass read on the photos is still to do).

## Status earlier (2026-11-06, night)

- `book_2017` built from the 111 files of `edits_2017/` (215,748 ops, 102,018 new drawings) by the Rust build
  (`book_build/rust/bookrs`: `bookrs build`, 20-35 s against 3-4.5 min). On the 110 files before 99zz_y its output was
  the Python build's byte for byte: every page file, the names lists, every outline. New since the late status: 99zz_v
  (ra pockets), 99zz_w (the juz box), 99zz_x (the second review's single findings, printed 87's margin note), 99zz_y
  (451 black bites in grey and red letters).
- Checks, all in Rust (the owner, 2026-11-06 night: never Python again; each Python step is ported, then run. Since
  2026-11-08 the rule is no Python unless there is no other way, because Python is very slow):
  - seams (`bookrs seams`, 30 s; about 40 min in Python): no seam, but 3 red joins at the threshold (1 px^2, 0.123
    against 0.12);
  - missing ink (`bookrs missing`, 101 s): 17,973 components (`book_build/missing_2017_1106rs.json`). On one book the
    Rust check reads within the two rasterizers' edge pixels of the Python one: 18,402 against 18,293, 421 pages the
    same count, most others one or two apart. Compare Rust against Rust;
  - trim and same (`bookrs trim book_2017 book_2017_trimA`, `bookrs same ...`): every outline no page or plate draws
    emptied, every used glyph the same charstring and outline, 25 pages pixel for pixel the same;
  - pack (`bookrs pack pack_2017 --book=book_2017_trimA`, `bookrs packcheck ...`; on the same book byte for byte what
    the Python packer wrote): pages 4.34 MB, fonts 25.78 MB, plates 22 KB, about 30.1 MB on a phone.
- The appendix is removed (the owner, 2026-11-06: "remove the appendix, keep only the quran"): the app holds the
  Quran's 603 pages alone, and `pack_2017` carries no scans.
- The photo panels of every sheet so far, and every photo read, used the photo resampled to one sample a scan px
  (full.py's warp_full blurs it first) and enlarged: softer than the photos are (3072 x 4096, about 1.5 photo px a
  scan px).
- Decided (the owner, 2026-11-06 night): the book is to be traced again from the scans by a new tracer in Rust, and
  every later step redone in Rust. The old tracer (`scripts/mushaf_typeset/trace.py`) has three faults:
  - it decides black or grey by the darkest ink in a 5 px window, so grey letters take square black bites where they
    touch black;
  - it counts paper half as dark as nearby ink as ink, and drops holes under 3 scan px^2, so small counters close;
  - it traces each digit from its own blurred scan.

  This book stays the one to ship until the re-traced one is checked as at least as good.

## Status earlier (2026-11-06, late)

- `book_2017` built from the 87 files of `edits_2017/` (204,076 ops, 89,592 new drawings): the morning's 79 with
  99zp-99zt, the seams' strips, 99zi rewritten (only what two photos read thin), 99zk without its thinning, 99zu and 99zv
  (56 marks the owner's flat retakes of all 138 fold pages place elsewhere) and 99zw (one strip). Kept: `book_2017_prev1106` (the morning's 79 files), `book_2017_prev1105i` (70), and the
  writers' inputs `book_2017_z5` and `book_2017_z6` (section 3). Nothing committed; on a phone only in a debug build
  (below); the app as published still loads the scans.
- Seams: every place where two pieces meet edge to edge, of one ink or two, in the words, the furniture and the plates,
  carries a strip of ink over the join (99zp 3,038, 99zq 12, 99zr 1,162, 99zs 7, 99zt 12). Read on this book with exact
  covers: `seams_fix.py` (4 px a book px, and that grid moved half a pixel) finds none; `seams.py` (2 px a book px)
  finds none, none unread. The first count, 1,529 units on z8, was mostly skia's own edge pixels (its union's path and
  the pieces' drawn a little apart at the ink's edge): 1,457 of them, 1,439 listed as 'edge_only' on this book (no join); 72
  were joins, all covered.
- `checks.py book_2017 --two-tone`: one red, F25448, on all 50,586 red glyphs (the red strips with them); no two-tone red
  shape (of 34,665).
- `exp/missing_ink.py`: 18,293 components (`book_build/missing_2017_1106f.json`): against the build before the
  retakes' moves (`missing_2017_1106d.json`, 18,291, as the builds before the strips and the thinning's undoing) every
  change is at a moved mark: the scan's mark at the old place of 15, and 13 components gone where the moved marks now
  cover the scan's ink at their new place.
- `pack_2017` packed from `book_2017_trimA` (2026-11-06, the owner: "go for 32.7 MB with nothing lost"): `book_2017`
  with the 114,749 outlines no page or plate draws emptied (`exp/trim_refit_2017.py trim`). `trim_refit_2017.py same`
  proves it draws what `book_2017` draws: the same page, relaid and plates files, cmaps, units per em and font
  matrices, each of the 167,970 glyphs a page or plate uses the same charstring program and outline, and 25 pages
  drawn from both pixel for pixel identical. Pages 4.30 MB, fonts 24.84 MB (36.11 before), plates 26 KB: 33.02 MB on a
  phone with the 18 appendix scans (44.29 before), 26.78 MB to download; every page read back. Judge `book_2017`: what
  it draws is the pack's.
- The app's `QuranLibraryTest` (the waqf count 4,331 with the 2017 printing's signs) passes, 14 of 14 (2026-11-06).
- On the Pixel 6 (2026-11-06, a debug build bundling `pack_2017`): 11 pages the phone drew (printed 2, 3, 50, 121, 230,
  297, 333, 355, 419, 568, 604) against the same pages drawn by `exp/refit_pages.render` (what every check here
  draws), fitted affine and compared by colour: no difference but thin frame lines falling one pixel row apart and
  specks of 6-10 phone px. The appendix page from its scan, the large-text rows and landscape drawn as expected
  (`book_build/README.md` 11d). What you judge on the PC is what the phone shows.
- **Independent review, 2026-11-06 (seven agents, none told the edits' conclusions; `validate/out/review_1106/`
  A-G, findings.json or verdicts.json each, with sheets): open.** 16 random pages (A-D: printed 17, 25, 63, 90, 118,
  119, 161, 228, 229, 260, 305, 348, 430, 480, 494, 575), the relaid 121, 354, 356 (E), and 65 places sampled from
  the 8,896 changes since `book_2017_prev1104e` (F, G: 53 right, 11 wrong, 1 unsure). The main text's inks are mostly
  right; what is wrong, each checked on its sheets:
  - plate 3 (the page-edge marker, 475 pages): the juz box's word broken, without its dots, its bottom edge gone, a
    square knob: 99e_edge's drawing (right in `book_2017_prev1104`); juz digits drawn solid (4, 9);
  - plate 6 (301 pages): the ornament above the page number (a white star notch for two curls and pink dots) and
    the top band's facing C-curls (tips only), from the trace; plates 5 and 6: the dots in the C-curls grey for pink;
    the markers' and hizb rosettes' diamonds black or white for a thin outline filled pink;
  - margin notes: the «ٱلتورىة» note's ra black on all 15 (pale in the copy); printed 305's red nun and pale ra drawn
    pink/grey, and a three-line note there the 2017 copy does not print; the relaid 354/356 notes' brackets at the
    earlier printing's places;
  - light ras (99x's 1,341): 973 leave 2 px^2 or more of paper between the pale head and the black stroke
    (`synth2017/ra_gaps.py`, `ra_gaps_2017.json`), some heads keep paper holes, and some keep black (a ring, patches, tail tips:
    printed 90, 229, 260, 430, 575);
  - paper slits inside one ink where two pieces meet (printed 593's red stroke; `synth2017/slits.py` -> `slits_2017.json`: 3,803 candidates on 590 pages, 1,476 of 1 px^2 or
    more, 1,045 of them red, 463 of 2 px^2 or more; not each looked at);
  - the relaid pages (121, 317, 354-356) were left out of the book-wide passes (91, 95, 99b, 99p, 99u, 99zb, 99x on
    354/356, the red thinning): 24 red letters solid where the copy opens a counter, heavier red, the light lam of
    Allah's marks grey for pale;
  - scattered, about 3 a page: letters in two inks (grey with black arms, pale or red with black ends), red counters
    the copy opens drawn solid (doubled mims, ta loops), dot pairs drawn as one blob, sukun rings misshapen, silent and
    iqlab nuns 99c made pale (the legend: grey), a shadda over a light ra black;
  - 99zo's moves at the line's end with the window under 0.75: printed 112's grey dot moved 10 px wrong (both photos;
    read again with the frame drawn: 7-9 px back), 84 and 369 likely; the other five as they are.
- Stroke weight (2026-11-06, late): read again on a second photo of each page (the owner's spreads of 2026-10-30,
  `synth2017/thin_alt.py`, 413 pages), the marks the page-by-page photos read thin read as their line there: 99zi now
  thins only the 50 uses both photos read thin (2,388 of its 2,502 picks read as their line on the spreads; 42 are not
  read there), and 99zk's 17 thinned marks are undone. The binding side's 658 verdicts (`synth2017/side_verdicts.json`,
  each with its evidence): 1 drawn thinner (both photos), 81 as drawn by the second photo, 118 two dots (99zn), 28 «ج»
  dots as drawn, 7 in another ink (99zk), 182 as drawn by a read, and 241 at the binding's edge at the scan's weight:
  there no photo reads the ink in a mark's place (on the spreads every mark by the gutter reads light), and the strokes
  read across read as their line on the spreads (82: median 1.00, none 0.8 or less).
- Marks set elsewhere (`synth2017/moves_verdicts.json`, 579: the re-check's 467 and 99zc's 116): 42 moved (99zo), 56
  moved by the flat retakes (99zu, 99zv), 258 in place and 119 more on the retakes, 104 within 2.5 px (under the
  read's precision). None left.
- Settled with these: the binding side's 146 marks the photo could not place (among the 658: the «قلى» dots, the «ج»
  dots, the headings' pairs, the colour fixes, the four strokes `stroke_read.py` read: as drawn, no second photo reads
  them thin).
- Mark places by the binding: the 175 marks the photos could not place, all read on the owner's flat retakes of
  their 138 pages (2026-11-06, two batches: `work/mushaf-photos-2017/retakes_fold/`): 56 moved (99zu 16, 99zv 40),
  119 in place. None is left (`synth2017/retake_pages.json`).

## Status earlier (2026-11-06, morning)

- `book_2017` built from the 79 files of `edits_2017/` (202,140 ops, 85,987 new drawings): 99zg-99zo on the 70-file
  book. Kept: `book_2017_prev1105i` (the 70 files), and the writers' inputs `book_2017_z5` and `book_2017_z6` (section
  3). Nothing committed; not on any device; the app still loads the scans.
- The letters' dots: 99r's diamonds had come out 20 % small (the kit's `path_ops` dropped skia's conics); drawn again
  at the measured size, 99zn's too, the ops unchanged.
- `checks.py book_2017 --two-tone`: one red, F25448, on all 48,949 red glyphs; no two-tone red shape (of 34,665).
- `exp/missing_ink.py`: 18,409 components (`book_build/missing_2017_1106.json`): 51 new against the late night's
  18,384, all meant (45 marks 99zo moved: the scan's mark at its old place; printed 322's heading, its fatha raised and
  the ya's dots out; 111's third lobe; 340's pale shadda; 575's ring; a 20 px² sliver on relaid 356), 30 no longer
  missing (99zc's marks set back, the dots at full size). It also caught 99zg dropping three red bas with their dot
  (printed 54, 473, 603: the trace had joined the dot to the letter): drawn again in 99zk.
- `pack_2017` packed from this build: pages 4.28 MB, fonts 35.39 MB, plates 25 KB; every page read back.
- The glyph check's black->grey verdicts, all accounted for (3,354): 1,632 as black as their line (the photo); 412
  thinned by 99zi; 170 typical against their own line; 2 greys; the 784 thinmarks could not read, read by bg_side:
  532 as black as their word, 19 fixed in 99zk (seven grey dots of unpronounced nuns and tas, 12 thinner vowels), 17
  as dark as their page. Not measurable: 424 within 150 px of the sides (the photo squeezes upright strokes thin
  there) and 146 the photo could not place near the binding. red->pale 826: accounted for earlier.
- 99zi's thinning read again: the 467 marks the re-check found off their place and 29 2-D reads whose spine reads
  under 0.55 of the black round them are left as drawn (read where the copy has no mark, or of another ink).
- Moved marks: 99zo (73, and 99zc's 11 moved on and 34 set back). At a line's end no reading holds across.
- Light seams (synth2017/seams.py): where a unit's pieces of one colour meet edge to edge, the app's glyph-by-glyph
  drawing leaves a lighter line when zoomed in (1,529 units on z8, 2.5 px long at the median, 25 % lighter at 2 px a
  book px); none shows at the book's size. A renderer drawing each unit's pieces of one colour as one path would
  remove them all (the app's code: not done).

## Status earlier (2026-11-05, late night)

- `book_2017` built from the 70 files of `edits_2017/` (189,705 ops, 85,106 new drawings): the night's book (66 files)
  with 99zc_moved_marks, 99zd_iqlab_counters, 99ze_dot_rings and 99zf_red_strokes. Kept: `book_2017_prev1105h` (66
  files: 99z_red_review and 99zb_qaf_slits on the evening's book), `book_2017_prev1105g` (64 files, before 99z),
  `book_2017_prev1105f`, `book_2017_prev1105e`, `book_2017_tu`. Nothing committed; not on any device; the app still
  loads the scans.
- `checks.py book_2017 --two-tone`: one red, F25448, on all 48,820 red glyphs; no two-tone red shape (of 22,942).
- `exp/missing_ink.py`: 18,384 components (`book_build/missing_2017_1105zf.json`): 91 new against the night's 18,293,
  all meant: the scan's mark where a moved mark stood (99zc, the 2017 printing sets it elsewhere) and printed 594's
  ring. Before 99zc: 18,293 (`missing_2017_1105zb.json`: three new, meant).
- `pack_2017` packed from this build: pages 4.28 MB, fonts 35.27 MB, plates 25 KB; every page read back.
- The book-wide glyph check of the night (`synth2017/out/glyphs_book_2017`, on the 66-file book): 11,459 verdicts
  other than the app's in the text; what they hold is in `synth2017/README.md` (moved marks, relaid printed 356,
  thin red marks, the grey screen); the 2026-11-04 run kept as `out/glyphs_book_2017_1104`.

## Status earlier (2026-11-05, night)

- `book_2017` built from the 66 files of `edits_2017/` (189,201 ops, 85,036 new drawings): the evening's book with
  99x_ra_wedges at all 1,341 ras (99y and 99ya done again on it), then 99z_red_review and 99zb_qaf_slits. Kept:
  `book_2017_prev1105g` (64 files, before 99z), `book_2017_prev1105f` (99x at 1,130 ras), `book_2017_prev1105e`
  (62 files), `book_2017_tu` (through 99u). Nothing committed; not on any device; the app still loads the scans.
- `checks.py book_2017 --two-tone`: one red, F25448, on all 48,888 red glyphs; no two-tone red shape (of 22,942).
- `exp/missing_ink.py`: 18,293 components (`book_build/missing_2017_1105zb.json`): three new against the evening's
  18,290, all meant: the scan's ring where printed 293's and 593's red sukuns stood (the copy prints them 21 and 8 px
  lower), and printed 340's light ra (dark in the scan, light in the copy).
- `pack_2017` packed from this build: pages 4.28 MB, fonts 35.26 MB, plates 25 KB; every page read back.
- A book-wide glyph check against the photos (`synth2017/run_check.py 2-604`, cache `out/glyphs_book_2017`) was
  running at handoff time; the earlier run is kept as `out/glyphs_book_2017_1104`.

## Status earlier (2026-11-05, afternoon)

- `book_2017` built from the 64 files of `edits_2017/` (188,671 ops, 84,350 new drawings): 99t_weak_rings,
  99ta_pale_458, 99u_faint_holes, 99v_blackweight, 99w_hairline, 99x_ra_wedges, 99y_pale_pieces_red and
  99ya_pale_528 on the midday book. Kept: `book_2017_prev1105e` (62 files, before 99y), `book_2017_prev1105d` (the
  midday book, 56 files), `book_2017_tu` (through 99u, the base 99w and 99x were computed on). Nothing committed; not
  on any device; the app still loads the scans.
- `checks.py book_2017 --two-tone`: one red, F25448, on all 48,892 red glyphs; no two-tone red shape (of 22,940).
- `exp/missing_ink.py`: 18,289 components (`book_build/missing_2017_1105y.json`): against the midday book's 18,294,
  two new (the scans' black wedge in a light ra the copy prints pale through: printed 157 and 326) and seven gone
  (82, and six letters 99y made red where the scan's red was: 5, 78, 334, 369, 399, 593).
- `pack_2017` packed from this build: pages 4.28 MB, fonts 35.12 MB (34.26 at midday), plates 25 KB; every page
  read back.
- Printed 369's doubled mim (its body drawn pale) is red since 99y. Ras the ra fix left as they were (211: broken
  ras, a narrow neck, black that stayed in the outline): `fix2017/ra_wedge_log.json`, clean false.
- The machine's C: drive filled up (0 bytes free) during the afternoon while other jobs ran; the session's old
  drawings backups were deleted (the two newest kept: glyphs.json.bak_before_99v, _99x).

## Status earlier (2026-11-05, midday)

- `book_2017` built from the 56 files of `edits_2017/` (185,200 ops, 80,223 new drawings): 99p_red_holes,
  99q_leftovers, 99r_dots and 99s_pale_dots on the late night's book. Kept: `book_2017_prev1105c` (55 files, before
  99s), `book_2017_prev1105b` (54, before 99r), `book_2017_prev1105` (52, before 99p), `book_2017_p` (99p alone).
  Nothing committed; not on any device; the app still loads the scans.
- The owner's retakes of printed 404 and 447 (2026-11-05, flatter: `work/mushaf-photos-2017/retakes_1105/`, aligned by
  `retakes1105_kit/run.py`: 0.984 and 0.999): every mark within 90 px of both sides of the text block matches the book
  (sheets in `mushaf-scratch/2026-11-05_to_11-08/edges/`, a junction to drive D:). The other pages of printed
  404-447 keep the old photos' limit.
- Seen while checking the pale dots, not fixed: in light ras that join a black letter (printed 34, 104, 138, 170, 185,
  197, 499, 552 and like them) the trace drew the black letter's stroke on into the ra, a black wedge between the ra's
  pale head and its tail; the copy's ra is pale through.
- 99r_dots needs the build's new `redraw` op (`exp/edit_2017.py`, 2026-11-05): every use of a drawing, in the pages'
  units and furniture and in the plates, drawn with another; its red ops come before it in the file.
- `checks.py book_2017 --two-tone`: one red, F25448, on all 48,859 red glyphs; no two-tone red shape (of 22,945).
- `exp/missing_ink.py`: 18,294 components (`book_build/missing_2017_1105r.json`) against 18,298 before 99r and 18,296
  before 99p: no letter lost (the diamonds sit on the scans' dots better than the round drawings did).
- `pack_2017` packed from this build: pages 4.28 MB, fonts 34.26 MB, plates 25 KB; every page read back.
- The new drawings' names: since 2026-11-04 they fill two fonts (book_3, book_4): an edit writer names a glyph with
  `names.ref_fn(book)` (holes_open.py first named book_3's glyphs by their code and book_4's by book_3's names; its
  cache was mapped right by `fix2017/holes_cache_refs.py` before 99p was written).
- Open: the black wedges in light ras (above). Left on purpose: the frame plates' V lines (section 7 item 3) and the
  fans (item 1). Every 99p/99q/99r/99s change kind was looked at on samples (fix2017/README, 2026-11-05): nobody
  else has.

## Status earlier (2026-11-04, late night, second round)

- `book_2017` built from the 52 files of `edits_2017/` (159,557 ops, 77,721 new drawings): the late night's book plus
  99o_photo_check (the photo checks, item 17 of section 7). The late night's book is kept as `book_2017_prev1104o`.
  Nothing committed; not on any device; the app still loads the scan pages (`packs.json` names `quran_pages`).
- The app's waqf data: `quran/waqf.json` 4,331 signs (24:36's salā added through `scripts/mushaf_waqf/overrides.json`),
  QuranLibraryTest's count 4,330 -> 4,331 (not run), docs/adhkar-sources.md.
- `checks.py book_2017 --two-tone`: one red, F25448, on all 51,005 red glyphs; no two-tone red shape (of 30,152).
  Glyphs by class: black 615,647, grey 12,193, red 51,005, pale ink 5,594; pale fill 5,800, outline 5,878.
- `exp/missing_ink.py`: 18,296 components (`book_build/missing_2017_1104o.json`) against 18,288: the 8 new are the
  printed 192 speck deleted and black pieces the copy prints pale (printed 230, 340, 390, 408, 422).
- `pack_2017` packed from this build: pages 4.19 MB, fonts 33.79 MB, plates 25 KB; every page read back (largest move
  0.0156 px).
- Every change of 99o was looked at before | after | photo (`textcheck/out/fr_*.png`, `fr2_0.png`); the relaid
  pages' lines in `textcheck/out/rf_354_*` … `rf_356_*`, `relaid_121_*`, `relaid_317_*`. Nobody else has checked
  them: start there.
- 2026-11-05, a blind check of this build: 6 pages drawn at random (printed 102, 133, 156, 175, 422, 435; 90 lines,
  795 words) read two lines at a time, app above photo at 0.92 (`textcheck/blind_lines.py OUTDIR 0.92 PAGES`): no
  letter or ink different from the copy. At that zoom it did not see section 7 item 2's printed 175 sukun (7:195
  «يُبْصِرُونَ», X 1113 Y 2250: a solid red dot about 15 px above the copy's ring), still there: judge marks' places
  and rings at 2x or more.

## Status earlier the same night (2026-11-04, late night)

- `book_2017` built from the 51 files of `edits_2017/` (158,983 ops, 77,317 new drawings): the night's book plus
  99n_text_check (the text checks, item 16 of section 7). The night's book is kept as `book_2017_prev1104n`.
  Nothing committed; not on any device; the app still loads the scan pages (`packs.json` names `quran_pages`).
- The app's waqf data changed with it: `quran/waqf.json` 4,330 signs (34:3, the 25 lazim mims; built by
  scripts/mushaf_waqf/build.py from overrides.json), QuranLibraryTest's count 4,305 -> 4,330, docs/adhkar-sources.md.
  The Adhkar quotes and passages verify unchanged (`build_explanation_quotes.py --check`, `build_passages.py --check`).
- `checks.py book_2017 --two-tone`: one red, F25448, on all 50,956 red glyphs; no two-tone red shape (of 30,151); no
  other ink. Glyphs by class: black 615,859, grey 12,294, red 50,956, pale ink 5,594; pale fill 5,677, outline 5,757.
- `exp/missing_ink.py`: 18,288 components (`book_build/missing_2017_1104n.json`) against the night's 18,291; words
  4,681 (4,684): none lost.
- `pack_2017` packed from this build: pages 4.19 MB, fonts 33.71 MB, plates 25 KB; every page read back (largest move
  0.0156 px).
- Every change of 99n was looked at before | after | photo (`textcheck/out/fix_after_*`, `into_zoom_*`,
  `fix_ra_zoom2.png`, `fix_last.png`, `dots_after.png`; the owner's sheet `textcheck/out/owner_text_check.png`).
  Nobody else has checked them: start there.

## Status earlier the same night (2026-11-04, night)

- `book_2017` built from the 50 files of `edits_2017/` (158,689 ops, 77,146 new drawings): the evening's book plus
  99k_head_counters, 99l_edges, 99m_frame5. The evening's book is kept as `book_2017_prev1104e`. Nothing committed;
  not on any device; the app still loads the scan pages (`packs.json` names `quran_pages`).
- `checks.py book_2017 --two-tone`: one red, F25448, on all 50,937 red glyphs; no two-tone red shape (of 30,148); no
  mauve or other ink left, the frame plates included (their last four mauve lines grey, 99m). Glyphs by class: black
  615,859, grey 12,292, red 50,937, pale ink 5,594; pale fill 5,702, outline 5,751, frame pink 699.
- `exp/missing_ink.py` (on the same edits less 99m's four recolours): 18,291 components (`book_build/missing_2017_1104b.json`)
  against 18,265 at evening: words 4,684 (4,690: none lost), the page-edge furniture up where the five markers the
  trace kept heavy now have the print's thin lines.
- `pack_2017` packed from this build: pages 4.19 MB, fonts 33.68 MB, plates 25 KB; every page read back (largest move
  0.0156 px).
- The night's fixes were each checked on before | after | copy | scan sheets (`synth2017/out/owner_sheets/night_1104_*`,
  README there): the 17 markers changed, the labels on ordinary pages, the 43 heads, the frame band. The waw
  counters were also judged by five independent reviewers (`fix2017/heads/head_review_agents.json`). Nobody else has
  checked the night's fixes: start there.

## Status earlier the same day (2026-11-04, evening)

- `book_2017` built from the 47 files of `edits_2017/` (158,567 ops, 77,059 new drawings). Nothing committed; not on
  any device; the app still loads the scan pages (`packs.json` names `quran_pages`).
- `checks.py book_2017 --two-tone`: one red, F25448, on all 50,934 red glyphs; no two-tone red shape (of 30,143). No
  mauve or other glyph left; glyphs by class: black 615,856, grey 12,293, red 50,934, pale ink 5,575 (the ornaments'
  pinks and the marks' light pinks); pale fill 5,705, outline 5,753, frame pink 700.
- `exp/missing_ink.py book_2017`: 18,265 components (`book_build/missing_2017_1104.json`) against 6,135 before. The
  words are unchanged (4,690 against 4,675; the 43 new word components looked at are the lighter rosette bands beside
  verse numbers, pale letters lighter than the scan, thinned red: no letter dropped); the rise is where the ornaments
  were made as light as printed (verse rosettes 107 -> 9,659, heading bands 16 -> 2,082, the page-edge furniture
  1,306 -> 1,802).
- `pack_2017` packed from this build: pages 4.19 MB, fonts 33.66 MB (27.46 before: the day's new drawings), plates
  25 KB; every page read back (the largest move of a glyph 0.0156 px). The packer needs every unit's box and glyph
  origins on the page: 46 drawings of 99d were re-anchored at their ink (`synth2017/reanchor_hz.py`).
- The day's fixes were each checked on sample sheets against the photos (mauve3 sheets, named in the READMEs); the
  owner's before | after | copy sheets per kind are in `synth2017/out/owner_sheets/`. Nobody else has checked them.

## Status the day before (2026-11-03, 22:00)

- `book_2017` built from the 23 files above (70,459 ops, 30,660 new drawings). Nothing committed; not on any device;
  the app still loads the scan pages (`android-app/app/src/main/assets/quran/packs.json` names `quran_pages`).
- `checks.py book_2017 --two-tone`: one red, F25448, on all 50,499 red glyphs; 24 two-tone red shapes on 14 pages (of
  32,831 red shapes). Glyphs by class: black 616,743, grey 13,188, red 50,499, pale ink 2,625, mauve 687, other 13;
  pale fill 4,715, outline 4,770, frame pink 45.
- `exp/missing_ink.py book_2017`: 6,135 components; compare with `book_build/missing_2017_1103n.json` (this build).
  The build before files 92-96 gave 6,132 (`missing_2017_1103l.json`); the few new ones are deliberate (the scan's
  dark ink where the app now draws a pale fill: printed 340 and 597).
- `pack_2017` packed from this build: pages 4.20 MB, fonts 27.46 MB, plates 32 KB; every page read back (the largest
  move of a glyph 0.0155 px).
- Reviews behind the book: three page-by-page photo reviews (to 2026-11-03), four review rounds of the afternoon's
  fixes (`fix2017/review_final*/`: items, verdicts), the owner's review of 181 places, and my own samples of the
  evening's fixes (`fix2017/samples_1103/`: 24 + 12 opened holes, 8 grey tips, all 33 black-to-pale places). Nobody
  else has checked the evening's fixes (files 92-96) yet: start there.
- The owner's review page (https://claude.ai/artifact/KQa8Won2iWHw44FSrykuZf) shows each place as copy | app now |
  app before and lets the owner mark it "Still wrong". Read the marks with the ArtifactData tool: collection
  `still_wrong`, doc ids c001-c181, field `wrong` (true: still wrong); none at the time of writing. The answers are in
  collection `decisions`, field `v` (pale, red or unsure).
