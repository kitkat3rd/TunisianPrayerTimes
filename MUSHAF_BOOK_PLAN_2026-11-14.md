# Finishing the 2017 mushaf: the long-term plan

14 November 2026, written in the letters-and-joins session at the owner's request: "i want a long term plan towards
finishing the book".

This is my proposal, not a settled plan:
- the numbers are my tools' readings or my extrapolations, with their sources;
- the order and the time guesses are my judgment, and my guesses have run short before (E2 was planned at 20 minutes
  and took 3 hours);
- the owner decides the method, the photos and the publishing.

## 1. What "finished" means

The goal is the one in `HANDOFF_MUSHAF_FONTS.md` §1: the owner's 2017 printing as a book the app draws itself, so
zoom and large text work as they do on normal text.

**A page is finished when:**
- it is written from its text:
  - every letter, mark and ornament from a named drawing of the print;
  - every join from that page's print;
  - every ink by the book's rules (`MUSHAF_BOOK_RULES_2026-11-13.md`);
- no difference from the photo of the 2017 copy can be seen at 4x on the phone, the owner's definition
  (`HANDOFF_MUSHAF_FONTS.md` §1.2):
  - this covers content, one ink per letter, whole strokes, open counters, joins, mark places, furniture and layout;
  - the print's own noise, the page's bend, wear and show-through are never reproduced;
- every spot that no photo settles is marked undecided, until a targeted photo settles it.

**The book is finished when** all 603 pages are, in the app's book format, checked on a phone, and published with the
owner's OK.

## 2. Where it stands, 14 November

| Part | State | Where it is recorded |
|---|---|---|
| Page map, ruling, straightening | Built for the five pages and 370 harvested lines. Lines within 1.7 px for 95 % of them, by my measure. | `MUSHAF_VECTOR_POC_2026-11-10.md`, rounds 5 to 11 |
| Marks from the text | Done on the five pages: 3,755 strokes. | `MUSHAF_TEXT_FIRST_REPORT_2026-11-13.md` |
| Inks | Rules from the book's own appendix. | `MUSHAF_BOOK_RULES_2026-11-13.md` |
| Letter bodies (alphabet and typing) | The five pages are typed (checkpoint typing2), but not right yet. | `review/2026-11-13-relearn/`, `review/2026-11-14-letters/LETTERS_JOINS_REPORT.md` |
| Joins | The native junction from each page's print, the ribbon where it abstains. The owner saw no repair on 3 words, 11 joins. | `review/2026-11-14-letters/` |
| Verse rosette, eighth marker | Drawn as fitted geometry. | `MUSHAF_VECTOR_POC_2026-11-10.md`, round 7 |
| Surah headings, frame, page numbers, margin markers | Not checked by me in the written pages. | |
| Whole-word arm (the other session) | The image model's cleaned word, fitted. | `review/2026-11-14-pilot/PILOT_REPORT.md` |
| Speed | Python. Some steps are already in Rust. | `MUSHAF_VECTOR_POC_PERFORMANCE_RESULTS_2026-11-12.md` |
| App side | The font book format, the reader and large-text rows exist, uncommitted. | `HANDOFF_MUSHAF_FONTS.md` §5 |

What keeps the letter bodies from being right:
- **One drawing per form misses the print's second shapes.** The middle tooth is round everywhere, while some printed
  teeth carry an upright bar (owner, 14 Nov).
- **Placement:** about 40 % of joined letters sit at the ±4 px vertical limit (13 Nov), and many letters sit 1 to 3 px
  off the print at joins (14 Nov).
- **Fused groups and stretched letters** are only partly learned.

The other parts in more detail:
- **Joins still open:** the joins both methods refuse (a sin into a ya's tail, stacked letters, joins between two inks)
  still fall back to the bridge.
- **Whole-word results:** the owner judged it the same as the print on 21 of 30 words (v1), 10 of 20 (v2) and 9 of 20
  (v3). In v3, 26 MP pages gave 7 of 10 and 12 MP pages 2 of 10.
- **Speed:** the writing stage alone takes about 1 minute a page (p578) after the speed work; the strips and the
  typing come on top of that.

## 3. How big the rest is

| | On the five pages | The book |
|---|---|---|
| Words | | about 90,450 (the pilot's count) |
| Letter bodies | | 322,534 (the text census) |
| Joins | 1,179 | about 142,000 |
| Marks | 3,755 | about 453,000 |
| Middle teeth | 210 | about 25,000 |

How these were reached:
- Book figures without a source are the five pages times 120.6. The five pages may not be typical, so treat them as
  orders of size.
- The census found that the five pages' forms cover 96.9 % of the book's letter bodies.
- It also found that 47 pages hold every form; the first are pages 239, 567, 446, 108 and 521, numbered as the census
  numbered them (`src/census.py`).
- In 399 lines, 8 % of the parts but 26 % of the ink were seen only once (round 6). That is the long tail the alphabet
  must cover, or hand to a fallback.

## 4. The approach (my recommendation)

- **The backbone is letters and joins.** Each page is typed from its text with the print's own drawings: one real
  copy each, never an average. It is joined with the print's own joins and coloured by the book's rules.
  - Every letter of a form keeps one smooth shape: the owner's "calligrapher's plate".
  - The process knows what it draws, so a photo's flaw cannot become a new shape.
  - Shared drawings keep the book small and let large text reflow.
- **The fallback is a whole word.** It is used where the alphabet has no drawing (a fused group seen too rarely), or
  where a typed word fails its checks.
  - The word is drawn by the other session's whole-word arm and checked the same way.
  - Each use is recorded, with its reason.
- **The photo places, chooses and witnesses.** It says where each drawing sits, which shape it takes (round or barred
  tooth) and how each join runs, and it judges the result. Its noise, blur, bend and show-through are never drawn.
- **The checks follow the owner's eye.** Each check is set on the owner's verdicts and tested with planted faults.
  "No open items" never stands for "right": twice, every check read zero and the page was still wrong (round 12).

This keeps the owner's decisions of 11 to 13 November (text first, one copy never an average, one book weight, no
damage) and the 14 November review (joins from the print).

**Choosing this backbone over the whole-word arm, or the reverse, is the owner's call.** The other session is
building the whole-word arm.

**The owner's decision (14 Nov, afternoon, in the whole-word session, relayed by it):** "i want to run both directions
in parallel, letter and joins and whole words." So neither track is dropped. This session goes on with letters and
joins; the other goes on with whole words. Which one carries the book is left until both have results to compare.

## 5. The phases

Each phase ends with a gate the owner passes. The sizes are guesses. Added up, they come to about 5 to 7 months, most
of it in Phase 5's reviews and photos.

### Phase 1: the five pages, finished

The pages are printed 7, 104, 301, 394 and 578.

**Why first:**
- they are already typed and cover 96.9 % of the book's forms;
- finishing them tests every part from text to phone before anything is scaled.

**Work:**
1. **Second shapes.** Start with the barred middle tooth (210 middle teeth on these pages). Then do every form where
   the print has a second shape:
   - compare each occurrence with its photo, and find the differences that repeat;
   - learn one real copy per shape;
   - let each occurrence take the shape its photo shows.
2. **Placement.** Measure each letter's offset from the print. The joins already measure it at every join. Then fix
   the drawing's anchors, or the typing's placement, whichever the offsets point to.
3. **Joins.** Use the native junction everywhere, and settle the joins both methods refuse. With the bridge gone, a
   join is either from the print or listed.
4. **The whole page:**
   - marks, inks, surah headings, the frame, page numbers and margin markers;
   - a first conversion to the app's book format, to see the pages on the Pixel 6 early.
5. **Review.** The owner reviews at 4x, one page per session of at most 15 minutes.

**The owner's part:** five page reviews, and small picture questions when a doubt can't be settled from the photos.

**Done when:** the owner sees no difference at 4x on all five pages, or each remaining difference is listed with its
cause and its fix.

**Size:** 1 to 2 weeks.

### Phase 2: the alphabet for the whole book

**Work:**
1. Run the 47 census pages through the chain. Learn the missing forms and second shapes there, one real copy per shape,
   vouched for by other copies.
2. Forms and fused groups seen too rarely go to the whole-word fallback, each listed.
3. Make a specimen sheet: every drawing beside 3 of its copies, for the owner, in parts.

**Photos:**
- Measure the sharpness of the census pages' existing photos first.
- Ask, as a targeted list, only for the pages below the bar. In round 7, the strong-light retakes measured 0.7 to 1.0
  px of blur, against 1.1 to 1.4 for the others.

**The owner's part:** the targeted photos, and the specimen sheet, at most 15 minutes per part.

**Done when:** every form and shape the census lists has a reviewed drawing, or a recorded fallback.

**Size:** 2 to 3 weeks.

### Phase 3: the chain in Rust

**Why:** the owner's rule is no Python unless there is no other way, and whole-book passes repeat many times.

**Work:**
- Port the frozen chain into `bookrs`, stage by stage: page map, ruling, typing, joins, marks, inks, rendering and
  checks.
- Check each stage against the Python output on the five pages: identical, or within a stated tolerance. That is how
  the speed work went, one step at a time.
- A stage that no longer changes can be ported while Phase 2 runs.

**Done when:** the five pages come out the same from Rust, and a page takes under a minute. The minute is a target, not
a measure.

**Size:** 2 to 4 weeks.

### Phase 4: 20 pages from across the book

**The pages:** taken from every part of the book. They include:
- both 12 MP and 26 MP photos;
- fold pages;
- surah starts;
- the relaid pages (printed 121, 317, 354 to 356).

**Work:**
- Run them end to end and count fault classes.
- Fix classes, never single spots.
- Ask for a targeted photo where a doubt remains.
- Above all, measure joins and placement on soft 12 MP photos, which nothing has tested yet.

**The owner's part:** 20 page reviews, in batches of 4 or 5.

**Done when:** two batches in a row show no new fault class.

**Size:** 2 weeks.

### Phase 5: the book, in batches of about 50 pages

**Each batch:**
- run, then the automatic checks;
- the owner reviews a sample (5 pages, for example) and every spot the checks flag;
- every fix is a class, rerun on the pages it touches, with non-regression checks on the pages already accepted;
- pages whose photo fails the quality bar get a targeted retake request, in groups.

**Done when:** all 603 pages are accepted.

**Size:** about 12 batches. Most of the time goes to reviews and photos: at one batch a week, about 3 months.

### Phase 6: into the app

**Work:**
- The book format:
  - shared letter drawings as glyphs;
  - joins and marks per word;
  - plates for the frame and ornaments;
  - binary page layouts.
- A size target: the earlier font book was 85 MB on the phone.
- Large-text rows.
- A check on the Pixel 6.
- Publishing, with the owner's OK and working CDN credentials. The ones sent on 7 November were refused.

**Done when:** release builds download the book.

**Size:** 1 to 2 weeks, with the format already tried on the five pages in Phase 1.

## 6. The owner's part

**Decisions:**
1. The backbone: letters and joins, or whole words. Decided for now on 14 Nov: both run in parallel (section 4).
2. Photos: targeted lists only, never the whole book again (the owner, 13 Nov).
3. The review rule: 4x on the phone, every page in Phases 1 and 4, then a sample per batch with every flagged spot.
4. Publishing.

**Time** (a guess):
- review sessions of at most 15 minutes; the pilot's reviews took 15 to 43 minutes, and E2 took 3 hours;
- about 1 to 2 hours in Phase 1, 2 hours in Phase 2, 2 hours in Phase 4, and 6 to 10 hours spread over Phase 5.

## 7. Running it

- **Storage.** Whole-book outputs go to E:, where the owner pointed when D: failed. C: is nearly full, and D: is
  read-only (`d-drive-hardware-errors`).
- **Machine.** 10 threads when the machine is free, fewer while another session runs. The graphics card is allowed.
- **Two sessions:**
  - this one builds letters and joins; the other builds the whole-word arm;
  - each reads the other's outputs and writes only its own;
  - this document is where the two meet.
- **Records.** Every decision is written down with its evidence, in local files.

## 8. Risks, and what would change the plan

1. **Soft photos.** The whole-word arm fell to 2 of 10 on 12 MP pages. Joins and placement have not been tried on a
   soft photo; Phase 4 tests that. If they fail, the worst pages get targeted retakes, ranked by need.
2. **The alphabet's long tail.** Fused groups too rare to learn go to the whole-word fallback. How many there are
   decides that arm's cost and its review load.
   - The pilot's cost was about 1,600 input and 1,300 output tokens per word.
   - At 10 % of the book that would be about 15 and 12 million tokens: my arithmetic, prices not looked up.
3. **Placement.** If per-letter offsets are not systematic, the typing needs a per-line baseline from the ink, which is
   open since 13 Nov.
4. **Review capacity.** 603 pages can't all be reviewed in full at 4x, so the checks must agree with the owner. In the
   pilot they agreed on 11 or 12 of 19 words. If they do not improve, Phase 5 slows to the owner's pace.
5. **Generative output.** The fallback is untrusted: every word is checked against the text and the photo.
6. **Drives.** D: is failing. Keep a second copy of everything the book depends on.
7. **Time.** The sizes above are guesses, and my guesses have run short before.

## 9. The next two weeks (Phase 1, in order)

1. The barred middle tooth: sort the teeth, learn a barred drawing, choose per occurrence. Show the owner a few words
   before re-typing.
2. Second shapes in other forms, found by differences that repeat. The owner sees one sheet per form before any new
   drawing goes in.
3. Placement offsets: measured, then fixed where they are systematic.
4. The five pages with the new joins. Count the joins that fall back to the bridge.
5. The joins both methods refuse.
6. The page furniture: headings, frame, page numbers, markers.
7. The five pages in the app's format on the Pixel 6.
8. The owner's review, one page per session.

**Dropped:** the native collars (Astra, round 9). The native junction draws the corners they were meant for. They come
back only if step 5 turns up a joint that needs them.

## Status

### 14 November, afternoon: Phase 1 begun

The work is in `mushaf-vector-poc-backup-2026-11-12/review/2026-11-14-letters/`. The details are in
`LETTERS_JOINS_REPORT.md` there, section "Phase 1, 14 Nov".

1. **The barred middle tooth: done, pending the owner's look.**
   - The print's middle teeth come in two shapes, round or with an upright bar, and the alphabet had only the round one.
   - A barred drawing was learned from one copy (p301 L1; 26 of 33 clean barred copies vouch for it).
   - The typing now picks it where the photo shows a bar: 73 of 210 teeth. It agrees with my sorting on 87 %.
2. **Second shapes in other letters: found, waiting for the owner.**
   - The candidates are the final kaf (drawn wrong at most of its 18 uses), the nun, the final mim, the first tooth and
     the ha family (`shapes/`).
3. **Placement: within what the owner sees.**
   - 77 % of letters are within 1 px of the print's trace in both directions; 90 % within 2 px vertically.
   - No drawing and no line is off by the same amount everywhere. In E2 the owner saw no move of 4 px or less.
4. **The five pages rendered with the native junction first** (`pages4/`): 1,058 joins native, 27 ribbon, 74 still the
   bridge.
   - Red and grey letters are now joined from the print.
5. **The joins both methods refuse are typing faults:** the letter there is not the print's.
   - 80 words, listed in `pages3/fallback_words.json`, go to the whole-word fallback.
6. **The furniture is not drawn yet:** surah heading bands, the basmala, the frame and page numbers.
   - The middle ha is the biggest gap in the letters. Its only drawing (#130) was a fragment; it is set aside in my runs,
     and 11 middle has now show in blue. Most of its pairs need copies from more pages (Phase 2).
7. **The app format on the Pixel 6:** not started.
8. **The owner's review:** `review_p1/page/index.html` (the tooth, the joins on p301 lines 1–5, the final kaf); answers
   are saved with the page.

**Found while doing step 6, the furniture:**
- **The basmala has no text in the book data.** It is a placeholder unit, even on the Fatiha's page, where verse 1 is
  a different verse, as Qaloun counts.
  - In the print it is presumably the same line every time. If so, it is best drawn as a plate: learned once from the
    sharpest basmala, checked against the others, and placed at each surah start.
  - The heading band is likewise a plate, with a surah name and two numbers in it.
  - Both need photos of other surah starts; p578 has the only one among the five pages. So they move to Phase 2, with
    the frame and page numbers, as one "ornaments" step.
- **The app format (step 7) needs each word traced to outlines.** The joins are drawn on a raster today. It also needs
  a writer for the app's binary page layouts, whose tools live on the failing D: drive.
  - This is a larger piece than planned; it moves to Phase 3, with the Rust port.

### 14 November, evening: Phase 2 begun

1. **Census pages and their photos** (`review/2026-11-14-letters/census/census_photos.json`).
   - All 47 census pages have a close-up (31 Oct).
   - The close-up kit's maps name each photo by its scan page, which is the printed number minus 1. Checked on the
     known printed 578.
2. **Sharpness, by my edge-blur measure** (`census/sharpness.json`, `src/dev/letters_photo_sharp.py`).
   - The close-ups split by camera size: 26 MP blur 0.80–0.99 scan px; 12–13 MP 1.39–1.63, about 60 % softer.
   - Of the 603 close-ups, 314 are 26 MP and 289 are 12–13 MP.
3. **A page list from sharp photos only** (`census/census_sharp.json`).
   - With the five pages (their strong-light retakes) plus 38 pages with 26 MP close-ups, every letter form of the book
     is covered except 5.
   - Those 5 are rare (16 letters in the whole book) and lie only on soft pages. Retakes of 5 pages would cover them:
     printed 67, 90, 108, 204, 294. That is a targeted request, for later.
4. **The chain runs in an isolated copy** (`mushaf-vector-poc-backup-2026-11-12/sandbox-letters/`, git-ignored), so
   no shared file of the original tree changes.
   - One thread per process (3 at once). The graphics card is not used.
   - First page: printed 239.

**How the written pages become the app's book** (read in `android-app/.../quran/QuranPrintFont.kt`, 14 Nov):
- **The app's book is units, glyphs and plates.**
  - A unit is a word, rosette, sajda sign, hizb ring, heading or basmala.
  - Each unit is drawn by glyphs: a font, a code point in the private-use area, a position and a colour, drawn
    lightest first.
  - Plates are shared drawings, each placed through its own affine matrix: the rosette, the sajda sign, the heading
    band, the frame of each side.
  - Coordinates are the scans' pixels (1830 × 2654). Page layouts are the range-coded 'QBP3' files, with the book's
    shared tables in `plates.json`.
- **This fits the letters-and-joins backbone.**
  - Each alphabet drawing becomes one shared glyph, so the alphabet is a font used across the whole book. Marks are
    their drawings' glyphs, and the basmala and heading band are plates.
  - Only the joins (one traced outline per joint) and the whole-word fallbacks are glyphs used once.
  - Our frame (the photos' canonical page, 2,844 px wide) maps to scan pixels by one scale per page side.
- **What must be built:**
  - a writer of the units, glyphs and plates from the written pages;
  - the fonts (CFF) from the drawings' outlines;
  - the 'QBP3' coder. `book_pack.py` and `bookrs pack` do it today, but both live on the failing D: drive; port or
    copy them first.

### 14 November, late afternoon: the census batch and the first ornament

**The census pages through the chain** (sandbox; summary in `sandbox-letters/out/census_runs.txt`):
1. **Page 239, end to end, in 12 min 43 s.** 558 letters typed; 7 have no drawing yet; the photo refuses 72; the
   median agreement with the photo is 0.955.
2. **Two mistakes of mine, both fixed.**
   - The to-do list had Windows line ends, so every photo path ended in a carriage return. Page 239 worked only
     because I typed its path by hand.
   - I gave every photo turn 0. 18 of the 38 photos lie sideways or upside down. Each photo's turn now comes from the
     close-up kit's map and the photo's EXIF (`src/dev/letters_census_turns.py`). The map only tells which way is up:
     nothing is drawn from the scans.
3. **The frame finder, built on the five pages, failed on census photos in two ways.**
   - A surah heading band right under the top frame line (page 342): the trace breaks where the two borders touch.
   - Side lines that stop short of the corners (page 454): the top or bottom line is searched in the wrong place.
   - Fallbacks in the sandbox's `page.py`, used only where the old code raises, so pages that already worked are
     unchanged.
4. **A frame check before a page runs** (`src/dev/letters_census_frames.py`, `census/frames.json`, one overlay per
   page).
   - 32 of the 38 pages pass. On 4 of them (pages 232, 313, 319 and 529) the large curl is the page's own; I passed
     them by eye.
   - 6 are held back: on 531, 285 and 377 the page's top is at the photo's edge; on 331, 157 and 464 the bottom line
     runs into the text (a hand covers the frame on 157 and 464). Page 531 had already run: its rosettes landed
     36 px off (page 239: 3.5 px) and its letters failed.
   - These 6 wait for a better frame finder or a retake. Their forms are not yet counted as lost.
5. **The batch now runs the 31 other pages, one at a time** (about 13 minutes each, about 7 hours).

**The owner's rule for decorations (14 Nov, in the whole-word line review, relayed by that session):** "the verse marker
should be one single master and be reused everywhere, this is the same for all decorations, use the sharpest pictures
for the decorations". So rosettes, hizb and sajda marks, the frame's parts, the heading band and the basmala are each
ONE master from the sharpest photo, placed everywhere; only their contents change (a verse number, a surah's name).
- In the written pages the rosettes are already two shared drawings (`src/rosette.py`: after a verse; after a surah's
  last, dark), and the digits and the basmala are single masters.
- In the app-format test below, each rosette is still traced per occurrence: it must become one plate placed by its
  matrix, as the current book places its rosette.
- Also from that review: a word near the spine leans 1 to 2 degrees less than the page (the photo's squeeze,
  `src/dev/page_tilt.py` in the whole-word session). The page map's leftover warp; open.

**The ornaments** (`review/2026-11-14-letters/ornaments/`):
- **The flattened page with its margins** (`src/dev/letters_canon.py`): the chain's own map, carried past the frame.
- **The frame** (`src/dev/letters_frame.py`, `frame_geometry.json`): not drawn yet. What I measured:
  - Odd and even pages have the same corners and the same header layout: the surah's cartouche on the left, the
    juz's on the right. So one frame plate serves every page, with each page's header texts and number.
  - The straight lines, outward from the centre of the inner line, on the top and bottom: the inner line (about
    15 px wide), a thin line at 25.4 px (8 px wide), the outer line at about 151.5 px (8 to 9 px wide).
  - The left and right bands read narrower, most of all on the spine side. Either the map squeezes near the spine or
    the design differs: not settled.
  - The side motif repeats every 173 px or so. On the top and bottom a motif alternates with its mirror.
- **The basmala is one drawing, so it is a plate.**
  - Seven copies on six pages, each 1,656 to 1,719 px wide, have the same shapes. Laid on the sharpest, they differ
    by a median 1.9 to 2.7 px. Where they differ more, one end drifts while the middle holds: the flattening's
    leftover warp, not another drawing (`basmala/basmala.json`, `basmala_sheet.jpg`).
  - The basmala has no text line in the book data, only a box measured on the scans, which is not used. Its slot
    follows from the text: the slots no text line takes hold the heading, then the basmala.
  - The plate is page 578's trace (the sharpest copy, edge blur 1.57 px), 41 shapes (`plates/basmala.pkl`).
  - One grey speck inside a pale mark was dropped: the basmala has no grey ink.
  - The black is thinned to the book's weight like the letters (0.872 px a side). The pale marks are kept as traced.
  - Check sheet, my look only: `plates/basmala_check.jpg`. The owner has not seen it.
  - On the written pages: `src/dev/letters_page.py --plates=1` places it in its slot (`pages5/page_p578_z2_j8.png`).
- **The digits, learned from the verse rosettes' numbers** (`src/dev/letters_digits.py`, `ornaments/digits/`).
  - The text names every digit before it is looked at: a rosette's number is its verse's.
  - From 7 pages: 149 digit copies, every digit from 0 to 9. Each drawing is one copy; its other copies agree with it
    at a median overlap of 0.95 to 0.98 (`digits_specimen.jpg`).
  - A number sits centred in its rosette (within 2 px), its digits 4.25 px apart.
  - `letters_page.py --digits=1` types each rosette's number from the text with these drawings, at the book's weight,
    in place of the photo's trace. The page numbers, header numbers and heading stars can use the same digits.
- **The frame and the heading band need sharper photos.**
  - An ornament tracer (`src/dev/letters_ornament.py`) separates black and red ink by the photo's own ink colours.
    The repeats of the side motif agree (`frame_tile/repeats.jpg`).
  - But at these photos' blur a black line 1.5 px wide reads as grey, and the pink fans' petals merge. Choosing ink
    pixel by pixel gives a grey rim on black leaves and a leaf in two inks: the faults the owner rejects.
  - The frame is one drawing on all 603 pages, so a few sharp close-ups settle it. Asked for in
    `review/2026-11-14-letters/PHOTO_REQUEST_2026-11-14.md`, with the whole-page retakes the letters need (printed 67,
    90, 108, 204, 294, 285, 464).
- **Six substitute census pages** (printed 370, 245, 363, 18, 251, 367; `census/census_substitutes.json`) cover 10 of
  the 12 forms lost with the held-back pages. All passed the frame check; they run after the main batch.

**Running in the background** (sandbox, at most 4 processes together):
- `out/run_census_letters.sh` (31 pages), then `out/run_census_letters_subs.sh` (the 6 substitutes), started by a
  waiter when the first ends. Summary: `out/census_runs.txt`.
- `out/run_census_extract_follow2.sh`: cuts each finished page's letter copies for the learning
  (`review/census_learn/follow.log`), and ends only after the substitutes batch.
- `out/run_census_night.sh`, unattended once the follower ends (`review/census_learn/night.log`):
  1. the learning pass over the five pages and every census page whose typing agrees with its photo (median 0.92 or
     more): `out/masters_census.pkl`;
  2. the specimen sheets (`review/census_learn/specimen/`) and the owner's review page
     (`review/2026-11-14-letters/review_p3/page/`, to publish);
  3. the five pages typed again with the new drawings and written with pale rims (`typing5/`, `pages6/`), with counts
     against `typing4/` and `pages4/`.
- A trial on the first ten pages (17:05) ran the learning and the sheets end to end: 709 copies, 67 drawings.

**Pale joints** (Phase 1's open item): 19 joints on the five pages touch a pale letter; the ribbon draws 10, the bridge
9. The fault was the painting: each pale letter's dark rim was drawn before the joins, so a join added to it had no rim
and a rim line crossed the joint. `letters_page.py --palerim=1` draws the rim once, round all the pale ink left
visible after the joins (`review/2026-11-14-letters/palerim/compare.jpg`, page 104 lines 5 and 8). The next renders use
it.

**The owner's answers, 14 Nov evening** (both review pages):
- Tooth: "partly". The pictures are too small to judge; the last row is "way off". That row is page 578 line 3,
  «وَقِيلَ»: the whole word is off, not only the tooth (our qaf taller and heavier, the ya's tooth a wide hump where the
  print has a small rise). Next reviews show bigger pictures.
- Joins block, page 301 lines 1–5: "some", with "many many mistakes like missing letters, letters that are too small,
  unexplainable strokes". What I found there:
  - Sizes: the typing picked each letter's height (0.88, 1.0 or 1.12) to fit the photo's ink: 62 of 193 letters at
    0.88, 27 at 1.12. That breaks the owner's rule that a letter's size comes from its drawing.
  - Typed again with every drawing at its own size (`letters_type.py`, `VPOC_ONE_SIZE=1`): the zay of «جَاوَزَا»
    is drawn again, «انصبا» comes to the print's size, and the photo refuses 18 letters instead of 21
    (`review/2026-11-14-letters/onesize_L12_part1.jpg`). Adopted for the five pages' re-typing tonight.
  - The owner on that picture: "it is closer, you fixed ز but there is also an issue with the width of ذ".
  - The final dal's drawing (#22) is too short everywhere: on the five pages all 62 final dals have the print's ink
    running past its left end, by a median of 31 px. Its tail was most likely cut where it ran under the next
    letter.
  - Stretching #22 along its tail (`src/dev/letters_stretch.py`) is not the answer. At «هَٰذَا» each stretched
    column earns half of what a matched column should, because the print's tail is thinner than our base. So the
    long final dal is its own drawing.
  - It is relearned from the print's own copies: the final dal is freed in tonight's learning
    (`out/run_census_night.sh`).
  - A quick run on the five pages came first (`out/masters_dal.pkl`): 39 of 43 copies agree on one drawing
    (agreement 0.95, made from «يَشْهَدُونَۚ», page 104 line 9). Typed with it at one size, «هَٰذَا»'s dhal reaches as
    far left as the print's (`review/2026-11-14-letters/dal_hadha_3.jpg`: print, one size, new dal). The short
    drawing still wins where the print's dal is short.
  - The owner on that picture: "Yes, it matches". The relearned final dal is accepted.
  - A trap found on the way: the learning writes only the drawings it learned, and the typing loads one drawings
    file. Typed with the new file alone, a page loses the drawings learned before (the barred tooth went back to the
    round one). `src/dev/letters_merge_masters.py` merges a new set onto the old, the newly learned forms replacing
    theirs. Tonight's re-typing uses the merged set (`out/masters_census_all.pkl`).
  - The final ra and some waws may be short too (about half their uses), but the ink past their ends may partly be
    the next letter. Not settled.
  - Left: letters with no drawing (the census drawings come tonight), gaps between some letters, a heavier look than
    the print, and the rosette's ring (the print's is one dark grey band; ours is light grey with black edges, so
    its master must be redrawn from the sharpest photo, by the owner's rule).
  - Lines 1–5 checked word by word against the print (`review/2026-11-14-letters/L12_part1-3.jpg`,
    `L35_part1-3.jpg`). What the "missing letters" and "unexplainable strokes" most likely are:
    - The middle ha family has no drawing yet: the ح of «ٱلْحُوتَ» and «ٱلْبَحْرِ», the ج of «عَجَبࣰا» and the خ of
      «ٱلصَّخْرَةِ» show only a small blue piece (the photo's own ink, kept where no drawing exists). It is freed in
      tonight's learning.
    - A missing alif in «ٱلْحُوتَ» (line 3). The print draws the alif wasla with a short stroke on its right whose
      height follows the vowel the text writes on it: fatha at the top, damma in the middle, kasra at the foot. All
      36 copies cut from the five pages agree (`wasla_fatha.jpg`, `wasla_damma.jpg`, `wasla_kasra.jpg`). The typing
      chose among four alif drawings by the photo alone and never offered the middle stroke (#39): 18 of the 19 damma
      waslas on the five pages came out as a bare alif (#6), and «ٱلْحُوتَ»'s took the foot stroke (#38) and was put
      on its lam. Fixed: the text now chooses the drawing (`src/dev/letters_type.py`, `WASLA`); that alif agrees
      with the photo at 0.97 (0.77 before) and stands under its dot (`owner_fix1_wasla_alif.jpg`). The dot above
      it is the print's own (the vowel to start on), not an extra stroke.
    - Letters crushed at a line's end: «ءَاثَارِهِمَا» (line 4) and «سَفَرِنَا» (line 1). The typing scores a drawing
      only where its whole frame lies inside the line's band (`cv2.matchTemplate`, valid positions). The final alif
      of «ءَاثَارِهِمَا» is about 60 px from the band's end, and its frame needs 100 px. So the last letters moved a
      whole letter to the right, and the heh covered the pale ra.
    - Fixed: for the scoring, the band is padded with blank paper. The frame's vertical rule (6 to 8 columns of
      full-height ink at each end of every band) is left out of the scoring: once the band was padded, it pulled an
      end letter onto it (35 px too far left in a sandbox test).
    - Both fixes are in `letters_type.py` and in the sandbox's `textfirst_bodies.py`. So tonight's learning cuts its
      line-end copies from the right places, and most final forms are learned from line ends
      (`owner_fix2_line4_end.jpg`, `owner_fix3_line1_end.jpg`).
    - On lines 1–5 the photo now refuses 15 letters instead of 18; 25 letters agree under 0.85 instead of 28.
    - Not fixed yet: the red ن of «فَإِنِّى» (line 2). The first tooth's drawing (#8) is too big for the print's
      short tooth between the ا and the ى: it covers its neighbours (agreement 0.60) and comes out black. The first
      tooth is freed in tonight's learning.
    - Also not fixed: the red mim of «مِّنْ» (line 5, twice) agrees at only 0.48 to 0.55. Its size is close to the
      print's. The low score may come from red ink reading lighter than black in the photo (not checked).
  - The owner on those after pictures: "Still wrong". Overlays of ours on the print (`ov_fix1-3.png`, `ovB_*.png`)
    show what remains:
    - The middle ha is still missing in «ٱلْحُوتَ». A quick learning of the ha family from the five pages
      (`out/run_ha_quick.sh`, `out/masters_ha.pkl`) draws it now; tonight's census learning replaces that set.
    - Our letters are heavier than the print. Measured with a sum that no blur changes (each side's darkness over its
      own full ink, `src/dev/letters_ink_mass.py`), ours lays 7 to 23 % more ink on the five pages. That is about
      0.6 page px a side on a 7.5 px stroke.
    - The weight file's target (8.9 px stems) probably reads the print's stems too wide. My first measure said 40 %
      too much ink, but it was biased the other way: it took the edge at half the darkest dots' ink, and the stems
      are lighter than the dots.
    - `letters_page.py` gets `VPOC_EXTRA_THIN` (page px a side, letters and joins; the typing is unchanged). At 0.6,
      page 301 lines 1–5 go from 15.5 % to 7.1 % too much ink, and the black letters lie on the print's in the
      overlay. Tonight's five-page render uses 0.6 (`out/run_retype_five.sh`).
    - First try left a white seam at every join: the native joins are cut against the letters as `letters_lib`
      draws them, and `letters_lib` loads its own copy of the typing module, which was not thinned. Its copy now
      gets the same thinning; the seams are gone (`now_fix3_line1_end.jpg`).
    - The ه of «ءَاثَارِهِمَا»: the print stacks it over the م (the ه raised about 30 px, the م under its foot). Each of
      our four ه drawings is held on the line by its join port, so none can stand there. This needs a ه-م pair drawing
      learned from the print's own pairs, the way the letter before a ha is learned with it (`VPOC_FREE_BEFORE`).
    - Surveyed on the five pages (`review/2026-11-14-letters/mim_pairs_sheet.jpg`, 85 pairs): before a middle or
      final م the print stands the letter above the م, not beside it on the line: «لم» (23), teeth «تم», «ثم», «نم» (25),
      «هم» (15), «كم» (8), «عم» (5), «سم» (4), «حم» (3). It is the print's general way, not one word.
    - The fix: learn each pair as one drawing (`VPOC_FREE_BEFORE=ha,mim` with the middle and final م freed). Not
      tried yet: it changes what tonight's learning makes, so it waits for the owner's word.
    - The initial م of «مِن» (#1179), a bigger blob with a tail dropping down where the print has a flat black stroke
      into the red ن, the final ن's upright and the tail of «عَلَىٰٓ»'s ى: all three forms are relearned tonight.
  - A preview of tonight's learning (`out/run_census_preview.sh`: the five pages and the 14 census pages done by
    19:22, with the night's exact settings; their copies are cut, so the night run skips them): 1,380 copies in 77
    forms or runs, 107 drawings.
    - On page 301 lines 1–5 (`typing_preview2`, `pages_preview2`), «ٱلْبَحْرِ» gets its ح from a learned «بح» pair. The
      ح of «ٱلْحُوتَ», «عَجَبࣰا» and «ٱلصَّخْرَةِ» still has no drawing: «لح» is learned but not chosen there, «عج» and
      «صخ» not learned.
    - The photo refuses 18 letters (16 with the five pages' own ha set). No clear gain on these five lines yet; the
      full night set has more pages.
    - A bug found on the way, fixed: the night script exports the learning's `VPOC_FREE_BEFORE=ha`, and the re-typing
      inherited it. The typing then strips the letter before every joined ح of its own drawing (10 letters without a
      drawing in the first preview, against 3). `out/run_retype_five.sh` now unsets the learning's settings.
  - **The night run, 15 Nov 02:40–03:49** (`out/run_census_night.sh`, log `review/census_learn/night.log`):
    - 41 pages learned from (pages 529 and 370 left out, agreement 0.876 and 0.891): 2,849 copies in 96 forms or runs,
      157 drawings (`out/masters_census.pkl`). The specimen and the owner's review page are built
      (`review/2026-11-14-letters/review_p3/page/`, 14 parts), not published.
    - Merged onto the earlier set (`out/masters_census_all.pkl`), the five pages typed again (`typing5`) and written
      (`pages6`, 0.6 px thinner).
    - Letters with no drawing: 15 → 7 on the five pages.
    - Letters the photo refuses: 212 → 264, on every page; page 578 alone goes 55 → 86.
    - Nearly all of the rise is two newly learned forms: the first tooth (29 → 72) and the first kaf (3 → 19).
      Others improved: the bare alif (9 → 0, the wasla rule), the final kaf (11 → 2), the final alif (6 → 1),
      the middle mim (5 → 1).
    - The merge drops a form's old drawings when the new set has the form. For these two forms the old drawings fitted
      better: the old first tooth #60036 had 80 uses and no refusal; two new ones were refused at 32 of 35 and 8 of
      9 uses. The typing loads the newest drawings first and offers 4 per form, so the old ones were never tried.
    - Fixed (15 Nov 03:55): `letters_merge_masters.py` keeps a form's old drawings beside the new
      (`VPOC_MERGE_KEEP_BOTH=tooth:first,kaf:first`, `out/masters_census_all_kb.pkl`). The re-typing offers up to 12
      drawings for those forms (`RETYPE_MORE=...,tooth:first,kaf:first VPOC_N_MORE=12 out/run_retype_five.sh`), so
      the photo chooses.
    - Result (`typing6`, `pages7`): letters with any fault 212 → 198 (264 last night); no drawing 15 → 7. Pages 7,
      104, 301 and 394 are each better than before the night; page 578 is worse (55 → 64; it was 86).
    - The rest of the rise is spread thin (middle tooth +7, final ra +3, first lam +3, first ha +3): no single cause.
    - For later learning runs: keep every form's old drawings beside the new, and let the photo choose.
  - **15 Nov, 04:00–05:00, page 301's remaining faults** (the goal was still running; nothing published but the
    review page below, nothing committed):
    - A letter left empty now pays 500 in the typing (`letters_type.py`, `MISSING_PAY`). The typing scores only ink,
      so an empty letter was free, and the learned «لح» pair lost to "lam alone, ha empty" by 62. «ٱلْحُوتَ» is now
      whole (`now2_line3_start.jpg`).
    - Stacked م pairs learned from the five pages (`out/run_mimpairs_quick.sh`, `out/masters_mimpairs.pkl`: 76
      copies, 22 drawings) and merged. «هِمَا» still has no pair: the initial ه before a middle م is not among them.
    - Every form relearned last night keeps its old drawings beside the new ones (`VPOC_MERGE_KEEP_BOTH` over the
      night's whole list).
    - Damaged drawings left out (`src/dev/letters_drop_ragged.py`, raggedness 1.08 or more:
      `review/2026-11-14-letters/ragged_census.png`): 15 census drawings and 4 pairs. Among them are a first mim that
      is only its hook, the first tooth refused 32 times in 35, and staircase-cut pairs. #60026, a final mim cut
      together with neighbouring ink, is set aside by id (the screen missed it).
    - The fragments had scored well against the photo, because they cover little paper; by eye they are wrong.
    - Result on the five pages (`typing11`, `pages12`): letters with a fault 212 → 188, letters with no drawing
      15 → 5.
    - Still wrong on page 301: «إِلَى» (the census's new final ى pushes the lam onto the alif), the raised ه of
      «هِمَا», and «بح» drawn larger than the print's.
    - The owner's review page of the clean census alphabet (142 drawings, 14 parts, answers saved with the page) is
      `review/2026-11-14-letters/review_p3/page_clean/`, published privately.
    - A bug fixed on the way: the first clean page showed some drawings beside another drawing's copies. The
      specimen pairs drawings with their evidence by order, so a left-out drawing must take its evidence entry with it.
    - **Best so far (15 Nov ~06:30, `out/run_best_five.sh` → `typing15`, `pages16`): on the five pages 177 letters
      with a fault and none empty (212 and 15 before the night).**
      - The stacked م pairs were learned from all 41 pages (`out/run_mimpairs_41.sh`: 865 copies, 85 drawings,
        9 damaged left out).
      - A learned pair is preferred by 300 over the same letters typed one by one (`VPOC_UNIT_BONUS`): the print
        fuses those letters, and a pair drawn from its copies is closer to it than two singles set side by side.
        Pairs used: 144 → 205.
      - Page 301 lines 1–5 by eye: «ٱلْحُوتَ» whole; «إِلَى» right again (a learned «لى» pair); every «مِّنْ» has its
        red م (`p301_L1-5_part1-3_now.jpg`).
      - Still off on page 301: the red ن of «فَإِنِّى» drawn as a small mark; the ه of «هِمَا» not raised (no
        initial-ه-before-middle-م pair on the 41 pages).
      - The pair learning also brings single middle ha drawings. Alone they let the typing set «ٱلْحُوتَ»'s lam on its
        alif; the pair preference fixes that.
    - **Phase 1, step 3 (placement), measured (`src/dev/letters_offsets.py` on `typing15`,
      `review/2026-11-14-letters/offsets_typing15.json`):**
      - Each letter's outline is lined up with the photo's ink that its neighbours don't explain, within ±8 px:
        1,734 letters on the five pages (page 578 only 164: fewer clear peaks there).
      - Median offset +0.03 px across and −0.04 px down. 3 % of letters are off by 2 px or more across, 10 % in height.
      - No drawing is off by the same amount over its uses (1.5 px or more, 4+ uses, spread under 1.5): nothing
        systematic to fix in the anchors. The letters that are off are off one by one.
    - **Phase 1's "done when", second half (each remaining difference listed with its cause and fix):**
      `review/2026-11-14-letters/REMAINING_DIFFERENCES.md` (`src/dev/letters_faults_list.py` on `typing15`).
      - The 177 letters the photo refuses or whose ink disagrees, each with a likely cause (set by rules, not judged
        one by one): shape 119 (a second shape of the form; first tooth 26, final ra 21, middle tooth 17,
        final ya 15), coloured ink 29 (red and pale letters, where the photo measure is weak), colour 17, stacked
        pair 12.
      - Also the differences found only by eye: «هِمَا»'s raised ه, «فَإِنِّى»'s red ن, the rosette ring's shade, the
        last 7 % of weight, and the page furniture.
      - The first half, the owner seeing no difference at 4x, waits for the owner.
    - Tried and dropped: letting the next piece of a word overlap the previous one by 10 px instead of 30
      (`VPOC_GAP_LO=-10`, off by default). «إِلَى» on page 301 came right, but the print does tuck a lam under its
      alif on page 578 («أَلَمْ», «ٱلْمَوْتَىٰ», «إِلَىٰ»): those got worse, one lam from 0.85 to 0.05. In «إِلَى» the
      new final ى (#60011) is what pulls the lam onto the alif.
- Final kaf: "fine". It is not redrawn.
- Basmala and digits: "same as the print". Both accepted.
- Photos: "later". The owner asked whether today's OnePlus photos help and whether yellow light is fine.
  - The 14:11 photo (page 55 whole, daylight): 1.45 photo px per page px, edge blur 1.28 page px.
  - The 17:44 photo (page 104, lower two thirds): 2.04 photo px per page px, blur 1.05 page px. Its grey halftone
    dots show, which helps tell grey from black.
  - Neither has the 3 times more detail the frame's finest lines need: that takes closer shots, a quarter page each.
  - Yellow light: a uniform cast is corrected by the paper, but dim light means a longer exposure, noise and the
    phone's smoothing, which wipe out thin lines. Daylight or a strong white lamp is better.

**What a page costs today, for Phase 3** (5 census pages, `out/log_newpage_*.txt`):
- About 12 minutes a page: the photo stage about 2 min on 3 processes, line tracing about 3.6 min on 3, cutting,
  ruling and writing about 4 min (mostly 1 process), marks and letters about 2.5 min on 1.
- About 25 CPU-minutes a page, so about 250 CPU-hours for the book: 25 hours on 10 threads.
- Line tracing (45 % of the CPU) and the photo stage (25 %) are the port's first targets. Both are stable code. The
  typing still changes with Phase 2's alphabet, so it is ported last. The Phase 3 target, under a minute a page, needs
  about 25 times less.

**The app's book format, read 14 Nov (for Phase 6, and Phase 1's "five pages on the Pixel 6"):**
- The current book (`work/mushaf-typeset/book_build/book_2017`, from the scans) is five OTF fonts, `plates.json` and
  one JSON per page. A unit (word, rosette, heading, basmala...) holds glyphs `[font, code point, x, y, colour]` and
  plates `[id, a, b, c, d, e, f]` (an affine matrix), in scan px. The app draws a glyph at a text size of 1000 / 4, so
  a glyph point (u, v) in font units lands at (x + u / 4, y - v / 4).
- The owner's Rust tool writes such fonts itself (`font::write_otf`, CFF; code point U+F0000 + glyph id) and packs a
  book folder for the app (`bookrs pack`: plates.json with the layout tables, the fonts, QBP3 pages).
- A sandbox copy of the crate (`sandbox-letters/bookrs_letters/`) adds `glyphfont IN.json OUT.otf`: one OTF from
  glyph outlines in font units. The owner's crate is not changed.
- The app reads the book from the APK or from a downloaded pack in its private folder. But the committed pack list
  (`assets/quran/packs.json`) has no book pack, so this build shows the font book only when it is bundled: a phone
  test needs an app build with the test book inside. That build should come from a separate worktree, under its own
  package name, after the census batch: the shared checkout's assets stay untouched, and a Gradle build would exceed
  this session's 4 threads while the batch runs.

**The five pages in the app's format, a first version** (`src/dev/letters_book.py`, `sandbox-letters/book_letters/`):
- Each page is written flat (`letters_page.py --zoom=3`, every ink one flat colour of the book's palette). Each ink's
  outlines are traced, and each outline group becomes one glyph of a new font, `book_5.otf`, written with the owner's
  writer.
- Glyphs go to the text's units by place: a word by its typed letters' span, a rosette by its hub, the basmala by its
  slot. A dark rosette's number is a hole in the paper's colour.
- Our page px map to the app's canvas by one scale and two offsets, from the text lines' baselines (within 0.7 to
  1.2 px) and the lines' right ends: a display alignment.
- Ours: the words, joins, marks, rosettes, numbers and the basmala. Still the current book's, from the scans: the
  frame, the header and the surah heading band.
- Packed with the owner's packer (`sandbox-letters/pack_letters/`) and read back: every glyph within 0.016 px. The
  packer's last check wants the app's `pages.json` to hold as many pages as the book; it holds 621 against 603, a
  mismatch of the current tree, not of this book.
- A page of it as the app draws it: `bookrs render` (the owner's renderer).
- **Second version, one master per decoration** (the owner's rule above; `letters_book.py --masters`): the rosette
  (two masters: after a verse; a surah's last, dark) and the basmala are plates placed by a matrix, the verse numbers
  ten shared digit glyphs. The five pages need 5,464 glyphs, 819 fewer. Two rosettes on a line are the same drawing
  moved (fit residual 0.0 px), so one plate loses nothing. The packer wants one lightness run in rising glyph order: a
  number's digits are listed by glyph, not left to right.
- Corrected the same day: the dark rosette is a dark ring round a paper hub, its number black (page 578, verse 39). I
  had made it white for a while.
- Not a whole-book alphabet font yet: words are glyphs used once, traced from the render. The alphabet as shared
  glyphs (Phase 6) needs the typed letters placed as glyphs or plates with their scale.
