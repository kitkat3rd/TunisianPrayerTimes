# Handoff: the owner's 2017 mushaf as fonts, so the app can enlarge the Qur'an text

Written 2026-11-08 (morning). The owner stopped the work and took it over because I failed: in 13 days I found no
reliable fix for the joins between letters, the breaks between letters and letters drawn in two colours, and my
fixes kept causing regressions (section 11).

Read everything below with that in mind, the numbers included. The counts and measurements come from my own tools,
named beside them, and those tools had faults I found late: a photo alignment that leaned toward one book, a photo
check that read parts of glyphs the page hides, and a difference tool that skips small changes (sections 8, 10 and
11.2). Take each number as an estimate from a tool that may be wrong. The rest is my judgment: why a fault happens,
which approach is better, what the photos can or cannot show, what to do next. My judgments were often wrong in this
work. Check what matters to you yourself, on the photos and at 8-12x.

Everything named here is on this PC. Nothing in `work/` is in git (it is git-ignored, and `work/` is a junction to
`E:\Workspace\TunisianPrayerTimes\work`), and nothing of this work is committed or published. Back the folders up
before you change them.

> **Write your work files to `mushaf-scratch\`, not to drive C:.** C: is running out of space: about 58 GB were free on
> 2026-11-08, and only because this session's scratch (13 GB) and its sub-agent logs (8.8 GB) had just been moved
> off it. `mushaf-scratch\` in the repo root is a junction to `D:\Workspace\TunisianPrayerTimes\mushaf-scratch`, on
> D:, a 931 GB drive that is nearly empty, and git ignores it. Put there everything a run or a check writes: the
> pipeline's outputs (`S=…/mushaf-scratch/run`, section 6), renders and contact sheets (`bookrs cmp`,
> `bookrs photosheet`), reports, phone screenshots (section 9), logs and backups. Keep such files out of `%TEMP%`
> (a Claude session's scratch folder is there, on C:) and out of `Downloads`. The books themselves stay in `work/`
> (on E:); leave that junction as it is. Section 14 says which drive holds what.

Contents:
1. The goal, how the fonts came to be ink pieces, and what "right" means for a page
2. The photos, and how retakes were asked for
3. The other sources (scans, colour legend, text data)
4. The two books: `book_2017` and the Rust re-trace `book_rt10`
5. The book's format and how the app reads it
6. The tools
7. The re-trace pipeline, pass by pass
8. The checks
9. Checking on a phone
10. State at handoff: what is built, what is written but not built, what is open
11. Why the owner took the work over: what I failed to fix, my regressions, what I would do next
12. The owner's rules
13. Lessons and pitfalls
14. File index, and which drive holds what

---

## 1. The goal

**Build fonts from the owner's printed 2017 Qur'an (Qaloun narration, later madani) so that the app can increase
the Qur'an text size.** The owner photographed the copy; the first full set is
`C:\Users\barou\Downloads\quran-originals-2026-10-30`.

Why fonts, not page images:
- The app showed the mushaf as scanned page images (the published pack `quran_pages`, about 181 MB of WebP pages).
  An image can only be zoomed; a reader who needs large text has to pan across every line.
- With fonts, every printed word becomes glyphs the app draws itself. In "large text" the app lays the page's words
  out again in rows that fit the screen at 100-300 % (the menu item «حجم الخط» in the reading options), and never
  cuts a word. At 100 % it draws the whole page as the print lays it out.
- Turns on the way (the owner's words in quotes):
  - 2026-10-27: "the perfect solution is a font solution", one "that looks exactly like the original mushaf".
  - 2026-10-29: the fonts became one set for the whole book, because the print appeared to reuse the same type (my
    measurement, item 4 of 1.1): 121 MB instead of 439 MB of per-page fonts.
  - 2026-10-30: "the important factor is that the words stay similar to a human eye". I took this to mean that
    the small differences between the print's own copies of a word do not count, while visible faults (seams, broken
    counters, lost marks) do.
  - 2026-10-31: "the app should ship the 2017 mushaf" (the scans are of an earlier printing), and "i am ok with
    recoloring".
  - 2026-11-06: re-trace the whole book from the scans with a new tracer written in Rust (section 4.2).
  - 2026-11-08: "do not use the scans. only use my pictures of the 2017 copy."

What "done" means: every page drawn as the 2017 copy prints it (which ink each letter and mark is in, its shape at
reading size, its place; 1.2 drafts this for one page), checked against the photos; packed; seen on a phone; and the
pack published so release builds download it.

What already works in the app (uncommitted app code, see section 5): the font book renders, turns pages, reflows rows
in large text, and the hifz review features work on the rows. What is missing is a book whose drawing is right
everywhere and a published pack.

### 1.1 How the fonts were made: from a letter font to ink pieces

The fonts are not a letter font. Every glyph is a piece of the print's own ink, traced whole and shared wherever the
print repeats it. That was not the first plan. The details are in `docs/mushaf-typeset-plan.md` (sections "Why not a
letter font", "The print was typeset" and "The book"), `work/mushaf-typeset/book_build/letterfont/README.md`, and
section 5 ("A different kind of font") of the size study, `docs/mushaf-size-study.html`.

1. **The traced page drawn as vectors (2026-10-27).** The first large-text reader drew each page's traced ink as
   paths. The owner: "this is not bad but not perfect, performance is bad. the perfect solution is a font solution".
2. **An existing letter font (2026-10-27).** `scripts/mushaf_typeset` typeset each page in the King Fahd Complex's
   Qaloun V3 font, at each word's printed place and width, stretched where the print stretches. It followed the
   print line by line, but it is another typeface: the print uses forms the font does not have (compact short words,
   stacked letter groups, a long kaf; `work/mushaf-typeset/evidence/1_forms.png`). It was dropped as the drawing and
   kept as the guide that tells which marks belong to which word.
3. **Word glyphs, one font per page (2026-10-27).** As the Complex makes its own page fonts (QCF): each glyph is one
   printed word's traced ink in one ink (a word printed in black and red is two glyphs), at a private-use code point,
   and the app draws pages and rows as text. No word is ever cut. 621 page fonts, 439 MB on a phone.
4. **The print was typeset (2026-10-28).** The owner: "think really harder and deeper about clever solution to use
   letter font, there's a way I am certain." My measurements (black ink only, a sample of words, my own alignment
   and thresholds) suggested that copies of the same word are copies of a few drawings: most copies of a common short
   word had a twin within 0.28 px, closer than two prints of one frame plate (0.40 px), and 200 copies of the word
   Allah came out as 13 drawings. From this I concluded that the print was set by a calligraphic engine with its own
   type, and that the KFGQPC font failed because it is another typeface, not because a font cannot draw this print. I
   never identified the engine or confirmed this with the publisher.
5. **Ink pieces shared across the book (2026-10-29): what the app draws today.** Every connected piece of one ink in
   the words is traced whole and grouped with its copies by a strict test (whole pieces at one sub-pixel offset, and
   no difference patch of 2 scan px² once edge slivers are opened away). Under that test 632,710 pieces became 134,382
   drawings; a different test would give other numbers, and a merge it allows may still hide a real difference. A
   first prototype with a looser test failed blind proofreading (a word drawn as another, two-tone dots split), which
   is why the test is strict. The frame, verse rosettes, sajda signs and heading bands became shared plates. A page is
   a run of (glyph, place, ink): 121 MB instead of 439 MB, and about 30 MB packed today after the refit below and the
   trimming. 97 % of the words' bytes are drawings used once; my explanation, which I did not prove, is that the
   engine stretched letters to justify each line.
6. **A letter font cut from the print (2026-10-29: measured, not built).** The once-used word drawings were cut where
   the ink is one pen stroke: 429,765 letter parts. In my measurements letters shared only their heads (2-7 px); my
   reading was that the engine drew each letter with a join made for its neighbour. By my estimate it would have saved
   13.1 % of those words' bytes, and I judged the cut edges it would put inside the Qur'an's words not worth that
   saving.
7. **A letter font with generated joins (2026-10-30: the owner's proof of concept).** The owner: "implement the
   redesign approach 5. A different kind of font. make a POC on few pages before finishing the whole book." Shared
   letter templates and joins drawn as splines, on printed 3, 151, 333 and 590 (`book_build/letterfont`). By my
   measure the pages came back within 0.35 px a word (median; 99 % under 1 px), and they looked the same to me at
   300 %. But by my estimate it saved 3.5 % at a 0.5 px bound (22-28 % at 1 px), and nothing once the outlines were
   refitted. Refitting the outlines within 0.5 px, the owner's choice after a blind test on the Pixel 6, saved more
   (fonts 76.6 MB to 24.6 MB) and was applied instead. Four pages are a small sample; the result might differ on
   others.

Why I kept ink pieces, and why that may be wrong: on the pages I measured, copies of one letter differed by about half
a pixel, letters that overlap sideways could not be cut apart with vertical lines, and joins changed with the
neighbour and with the line's stretch. From that I concluded that a letter font would either move the ink, so that
the words stop matching the copy, or save almost nothing, and that ink pieces were the safer choice: they keep the
traced ink as it is, keep every word whole for reflow, and share whatever repeats. That conclusion rests on one
whole-book measurement of cut letters (item 6), a proof of concept on 4 pages (item 7), and my own way of cutting
letters. A better cutting method, another tolerance or a contextual letter font built with more care could change it;
I did not prove that a letter font cannot work. I also guessed that only the publisher's own typesetting engine would
give an exact and small letter font; I never checked that.

What ink pieces mean for the rest of this document, as I understand it: an ink piece is a connected area of one ink,
so a letter printed in one ink can come out of a trace as pieces of two inks where it touches a letter of another
ink. The owner saw this in a waw head on 2026-11-06 ("why does the head of the waw letter have mixed colors?"), and
by the owner's reading the 2017 copy never mixes inks within a letter. Most of the repair passes in section 7
(`twoink`, `oneink`, `redjoins`, `palehead`, `tails`, `bridges`) exist to make each letter one ink and whole again,
and those joins are where the work went in circles (section 11).

### 1.2 What "right" means for a page

This is for judging one page, such as a page made with a new approach. The owner's words and rules are its basis.
The owner settled two choices on 2026-11-08 (the view, and what happens when no photo can tell); the parts marked
"suggestion" are mine and wait for the owner's yes.

**The reference.** The owner's photos of the 2017 copy: the close-up of the page first, then any retake, then the
spread. Never the scans. Ink from the next page showing through is never part of the page.

**Where a difference counts.** On the phone, at the sizes the app offers: the page at 100 %, rows up to 300 %, and the
page pinch-zoomed up to 4x (`QuranScreen.kt`, line 4476). In the owner's blind test on the Pixel 6 (2026-10-30),
outlines changed by up to 0.5 px were never seen at 4x and changes of 1 px always were; at reading size, changes up to
1 px were never seen and 2 px were. **The owner's choice (2026-11-08): a page is right when no difference from the
photo can be seen at 4x zoom on the phone.** By that test, a difference of about 1 px or more counts and one under
0.5 px does not; between the two, the owner judges by eye. The test was about whole outlines changing, so it may not
hold for a thin thread of paper or a small mark. A PC at 8-12x is for finding differences, not for judging them.

**What must match the photo:**
1. Content: every letter, dot, vowel and other mark, waqf sign, ring and digit the copy prints, each drawn once, and
   nothing it does not print (no speck, no show-through, no doubled outline).
2. Ink: each letter and mark in the copy's ink class (black, grey, red, or pale inside its dark outline; the legend in
   section 3), and each letter in a single ink. The shade does not count: one red for the whole book is fine (the
   owner: "i am ok with recoloring").
3. Shape: each letter whole where the copy's stroke is whole and apart where the copy shows paper; counters open where
   the copy has a hole; stroke ends as long as the copy's; no notch, bite, wedge, seam or thread of paper that the
   copy does not have.
4. Joins: where two letters meet, the join as the copy prints it; where two inks meet, the change of ink where the
   copy makes it.
5. Place: each mark where the copy sets it, relative to its letter.
6. Furniture: the frame, the verse rings with their numbers, the surah heading and its name, the hizb markers and the
   page number, as the copy prints them.
7. Layout: the copy's lines and words, relaid pages included; in large text, no word cut.

**What does not count:** what no reader can see at those sizes: the print's own noise (ink spread, the small
differences between copies of a word, as the owner said on 2026-10-30), the exact shade of an ink, and edge detail
under the threshold above.

**When no photo can tell.** Where blur, the fold or the frame leave a place unclear on every photo of the page, mark
it undecided rather than guessing, and ask for a flat retake of that page. **The owner's choice (2026-11-08): the page
is not accepted until a retake settles every undecided place.**

**How to judge a page (suggestion):**
- Compare the whole page with its photo at 4x, word by word, then every place where two inks meet at 8-12x on a PC.
- Write each difference down with the printed page, the word, its place and a cut-out of book beside photo, as a
  fault, not a fault, or undecided.
- The page is right when no fault is left and every undecided place is listed.
- Have a second person, or a blind comparison, look before trusting it: my own "clean" was wrong several times
  (section 11).

## 2. The photos, and how retakes were asked for

### 2.1 The photo sets, in order

| When | Folder | What |
|---|---|---|
| 2026-10-30 (earlier) | `Downloads/quran-qaloon-later-madani` (98, printed 2-182), `Downloads/quran-200` (9, printed 183-200; no longer in Downloads on 2026-11-08) | 107 WhatsApp copies. Superseded: WhatsApp halves the resolution. |
| **2026-10-30** | **`Downloads/quran-originals-2026-10-30`** | **311 camera originals from the owner's OnePlus 15, two pages per photo (spreads), the whole Qur'an: 621 photo-pages cover all 603 pages.** Each file is an "O Live" photo: a still (3072x4096 at 15:00, 4416x5888 at 18:00 and 20:00), an HDR gain map, and a short video clip after the images; only the still is read. Pulled with adb (6.1 GB). |
| 2026-10-31 (07:09-07:13) | `Downloads/quran-originals-2026-10-31` | 9 camera originals, one page each: printed 53, 104, 137, 185, 354, 356, and 355 three times (a burst). The owner's own retakes (section 2.2). Kit: `work/mushaf-photos-2017/retakes/`. |
| 2026-10-31 | `Downloads/quran-originals-2026-10-31b` | 603 close-ups, one per printed page 2-604. The owner took them "to reach 100% certainty" after deciding the app ships the 2017 printing. The sharpest set; most edits of `book_2017` were read on these. |
| 2026-11-03 | `work/mushaf-photos-2017/appendix2017/` | The copy's own colour legend (appendix page), see section 3. |
| 2026-11-05 | `work/mushaf-photos-2017/retakes_1105/` | Retakes of printed 404 and 447 (marks by the page edge the maps could not place). |
| 2026-11-06 | `work/mushaf-photos-2017/retakes_fold/` | 138 flat retakes of pages whose marks sit by the binding (the fold): a first batch of 20 pages, then 118. |

The files are named by time (`IMG2026103xHHMMSS.jpg`). Which page each photo shows is found by matching it against
the scans (SIFT features: `ident.py` in each kit), and each photo is mapped onto its page (a homography, then a
thin-plate warp: `runall.py` -> `maps/`). Photo-to-page maps exist for all three sets: `originals/maps` (spreads),
`pages2017/maps` (close-ups), `retakes_fold_kit/maps` (fold retakes).

### 2.2 How retakes were asked for

The standing rule (from 2026-10-29, the owner: "dont hesitate to ask for pictures from my mushaf when needed"): when
a place is doubtful, ask for a photo of that page, **flat, straight on, in daylight, the full page plus a close-up**.
Photos dropped into the chat mid-turn are not saved as files; ask for them as files (or pull them from the phone).

The retakes, in order:
- **The owner's own retakes (2026-10-31, morning)**: with the decision to ship the 2017 copy, the owner wrote "i
  retook 53, 104, 137, 185. if you have doubts in any page or marks ask me and i will send you a picture." The
  nine photos also hold printed 354-356, the pages the 2017 printing sets out differently from the scans; the book's
  new layout of those three pages was checked on them (0.46-0.48 px rms over about 2,400 points a page, as my
  feature matching paired them).
- **Printed 404 and 447 (2026-11-05)**: on printed 404-447 my maps were 10-40 px off within 80 px of the text
  block's sides, so marks there could not be judged. One flatter photo each: every mark within 90 px of both sides
  matched the book, as I read them.
- **The fold pages (2026-11-06)**: on the spreads, the binding side curves away and is half resolution; 175 marks by
  the fold could not be placed (by my estimate, 13-17 % of reads there came out falsely "off"). I listed the pages
  most worth retaking (`work/mushaf-photos-2017/synth2017/retake_pages.json`, 138 pages, ranked by how many
  unsettled marks each holds).
  - First batch: the top 20 printed pages (297, 113, 291, 371, 399, 530, 7, 165, 176, 201, 204, 206, 207, 274, 284,
    292, 293, 329, 340, 358), 47 marks.
  - Second batch: the other 118 pages, sent as `work/mushaf-photos-2017/retake_list_2.txt`, which tells the owner:
    "one page per photo, the binding side pressed flat, from straight above, soft light with no shadow in the
    gutter, sharp near the fold", ascending page order, and which pages hold two marks.
  - Result, as I judged it on the retakes: of the 47 + 128 marks, 16 + 40 had moved 2.5-10 px and were moved
    (`edits_2017/99zu_fold_retakes.json`, `99zv_fold_retakes2.json`); I judged the rest in place.
- How they reached the PC: pulled from the OnePlus over wireless adb, never as WhatsApp copies. Pair once (the
  owner gives the pairing address and code), then `adb mdns services` finds the phone; in Git Bash set
  `MSYS_NO_PATHCONV=1` for `/sdcard/...` paths; always `adb -s <serial>`. Then: identify the page of each photo
  (`retakes_fold_kit/ident.py`, `IDENT_START=<first new index>`), align (`retakes_fold_kit/run.py PHOTO PAGE`), read.

If you need more retakes, ask the same way: list the printed pages, say what must be sharp (the fold, a corner, a
line), and ask for one page per photo.

### 2.3 What I believe the photos can and cannot tell

These are my working assumptions, not established limits. Some come from one measurement, some from a few cases;
better photos or a better way of reading them might prove them wrong.

- Sharpness: my tool `bookrs photosharp` measured the close-ups' ink edges as spread over 2.8-3.4 px (the scans
  1.75 px); another way of measuring might give other numbers. From that I assumed that a gap of 1-3 px between two
  strokes reads in a photo as partly ink, partly paper, and that a thread of paper under 1 px cannot be seen. I did
  not test these limits directly.
- Colour: the photos' colours shift with the session's light, so I judged the ink class (black, grey, red, pale
  pink) against the same page's own inks rather than by the exact shade. That can go wrong where inks are close, such
  as a pale letter beside a red one, or grey in a warm photo.
- Faint marks in the paper are the next page's ink showing through, as the owner said: never reproduce them.
- Near the page frame my photo maps drifted 5-10 px, and on the relaid pages (printed 121, 317 and 354-356, which the
  2017 printing sets out differently from the scans) they bent toward the scans' lines. There I judged by eye, which
  is less reliable.
- Aligning a photo on one book's own drawing pulled the photo onto that book's shape and hid differences (found
  2026-11-08: printed 556's jim). I then aligned on the ink **both** compared drawings share. I believe that is less
  biased, but I did not prove it unbiased.
- A photo viewer re-saved `IMG20261031110901.jpg` (printed 578) with an EXIF rotation on 2026-11-04, and OpenCV then
  read the page sideways: read photos as stored (`IMREAD_IGNORE_ORIENTATION`).

## 3. The other sources

- **Scans** of the PDF the book was first traced from: `Downloads/Quran_Qaloun.pdf` (180 MB) and its pages
  `Downloads/Quran_Qaloun_pages/page_NNN.webp`. An **earlier printing** than the owner's copy: it differs in places
  (the verse ring of 11:81 one word late, recolours, marks set a few px apart, five relaid pages, red about 0.56 px
  heavier a side by my measure). The
  first traces come from these scans; **by the owner's rule of 2026-11-08 they no longer decide anything** (section
  12).
- **The colour legend** (the copy's appendix): grey = written but not pronounced; red = ghunna and qalqala only;
  pale pink inside a thin dark outline = other rules (light ra, small rings and marks). As I read the legend, a red
  ra is never right and a grey letter that is pronounced is wrong; the legend is short, so it may have exceptions it
  does not show. Ornaments use a flat light pink.
- **Text data**: the Qur'an text and verse data in the app (`android-app/app/src/main/assets/quran/`), the waqf
  signs (`scripts/mushaf_waqf/`), the verse count of the later Madani counting (6,214).
- **KFGQPC fonts** were used only as a guide to group marks with their words (permission recorded: free to use if
  the app makes no money).

## 4. The two books

Both live in `work/mushaf-typeset/book_build/` (README.md there documents every step; read its step 12 and 13).

### 4.1 `book_2017`: the scan trace edited to the 2017 copy (the candidate to ship)

- `book_small` is the trace of the scans made 2026-10-29 by the Python pipeline (`scripts/mushaf_typeset/`): words
  grouped with their marks, shapes shared across the book (because I found the print typeset: item 4 of 1.1),
  plates for the frame, rosettes, heading bands.
- `book_2017` = `book_small` + 112 edit files (`book_build/edits_2017/10_sukun.json` ... `99zz_z_bites_relaid.json`,
  215,758 ops; new drawings in `edits_2017/glyphs.json`), each written from the photos between 2026-10-31 and
  2026-11-06. Every file is described in `HANDOFF_MUSHAF_2017_VALIDATION.md` section 4 (one row each).
- Built by the Rust tool: `bookrs build book_small book_2017` (20-35 s; `--upto=NN` builds up to an edit file).
  Trimmed (`book_2017_trimA`) and packed: `pack_2017/quran/book` (about 30 MB on a phone, no appendix).
- Its known state: two independent reviews (2026-11-06) found many places to fix, and I fixed most of them (rounds
  99zx to 99zz_y), as far as my checks show; section 11 explains why that is weak evidence. Its known weak spots:
  light ra heads broken or left as rings (99zz_c and 99zz_p fixed most of those I found), some grey letters the old
  tracer drew black, and shapes from the old trace.

### 4.2 `book_rt10`: the whole book re-traced in Rust (experimental)

On 2026-11-06 the owner chose to re-trace the whole book with a new tracer written in Rust and redo every later step
in Rust (word grouping, shared shapes, plates, the transfer of `book_2017`'s decisions). The aim was to remove the old
tracer's systematic faults (grey letters drawn black where they touch black, faint red ends turned black, small
counters filled, blurred digits).

- Pipeline: `book_build/scripts/finish_rt.sh 10 8` (section 7): starts from `book_rt8c` (the new trace, clustered),
  transfers `book_2017`'s decisions onto it, then runs about 25 repair and check passes. About 50-60 minutes at 10
  threads.
- The latest build is **`book_rt10d`, the sixth build of 2026-11-08 (06:47-07:45)**, packed to `pack_rt10`
  (pages 4.17 MB, fonts 25.81 MB). Earlier builds kept: `book_rt10d_v5` (fifth build), `book_rt10d_prev` (first).
- Its state: see section 10. Its regression check fails (45 new photo-check notes, all at red/black joins, and one
  rule for a fix not built yet).

### 4.3 Which is better: my judgment

Neither looked right everywhere to me. This comes from the checks and from the places I looked at; nobody has
compared the two books page by page, so it may be wrong:
- `book_rt10` looked better where the old tracer was wrong: grey letters joined to black, light ra heads `book_2017`
  draws broken, a scan speck `book_2017` drew (printed 142), 118 breaks `book_rt10` now bridges (section 7), printed
  9's ring.
- `book_2017` looked better at joins between inks: wherever a red, grey or pale letter meets a black stroke, the 2017
  edits were checked on the photos, while the re-trace re-decided those joins and had to be repaired back, pass after
  pass (section 11).

## 5. The book's format and how the app reads it

A book folder (`book_2017/`, `book_rt10d/`):
- `pages/page_001.json` ... `page_603.json`. **`page_NNN` is printed page NNN + 1** (file 1 = printed 2, al-Fatiha).
  Everything written for the owner uses printed numbers.
- Each page: `units` (one per word, sign, ring, heading; `kind` "w" for words), each with `glyphs`:
  `[font_index, code_point, x, y, "RRGGBB"]`, and `plates` for shared pieces; `furniture` (frame, page number).
- Coordinates are the scans' pixels: a page is 1830 x 2654, x right, y down. Font units are a quarter px
  (outline points are whole units, so every outline sits on a 0.25 px grid).
- `fonts/*.otf` (CFF): `type_*.otf`, `book_*.otf` (shared shapes), and one font per repair pass (`tails.otf`,
  `oneink.otf`, `palehead.otf`, `gapfill.otf`, `redjoin.otf`, `bridges.otf`, `rings.otf`, ...).
- `plates.json`: the fonts' names and the shared plates.
- Inks: black `000000`, grey `999999`, red `F25448` (one red for the whole book), pale fill `E6C0C8` with a dark
  outline `404040`. Each unit's glyphs are drawn lightest first (`bookrs sortdraws`); **the pack requires black
  glyphs last**, so nothing can be drawn over black.

The pack (`bookrs pack PACK --book=BOOK`, read back by `bookrs packcheck`): `PACK/quran/book/` with the fonts,
`plates.json` and binary page layouts `pages/page_NNN.bin` (format QBP3).

The app (code in `android-app`, uncommitted):
- `quran/QuranPrintFont.kt` (the book: fonts, layouts, plates), `ui/QuranFontPageView.kt` (draws a page, and the
  rows of large text), `quran/QuranReflow.kt` (lays words into rows), `ui/QuranScreen.kt` (the reader, the text size
  bar). Text size: the phone's own by default (1.4-3x the page when the phone's text is large), or one of seven
  chosen sizes from 100 % to 300 % (`QuranTextScales` in `QuranFontPageView.kt`), stored in the `quran_reader` prefs.
- A debug build carries a book with
  `gradlew.bat :app:assembleDebug -PquranFonts=C:\...\book_build\pack_rt10` (or `pack_2017`: the folder that holds
  `quran/book`; read at `android-app/app/build.gradle.kts` line 110); use Gradle's JBR 21
  (`JAVA_HOME=C:\Users\barou\.gradle\jdks\jetbrains_s_r_o_-21-amd64-windows.2`).
- A release build downloads packs listed in `android-app/app/src/main/assets/quran/packs.json` from the CDN
  (`https://tunisian-quran-cdn.baroudi-safwen.workers.dev/`, bucket `tunisian-quran-assets`). Today it lists only
  `quran_pages` (page images). Publishing a font book means laying out a `quran_book` pack (`scripts/quran_assets.py
  layout --book PACK_FOLDER`, the folder `bookrs pack` wrote), uploading it, and listing it. That script is Python
  and has no Rust version; the owner's rule is no Python unless there is no other way. The rebuilt page-image archive
  `quran_pages-d5487aab36c9.zip` is also not uploaded yet: the Cloudflare token and R2 keys sent on 2026-11-07 were
  refused (401, 403).

## 6. The tools

- **`bookrs`**, the Rust crate `work/mushaf-typeset/book_build/rust/bookrs` (sources in `src/`, about 20
  modules). Build: `cd .../rust/bookrs && CARGO_TARGET_DIR=target_c cargo build --release` (30-90 s); the binary is
  `target_c/release/bookrs.exe`. While a long run holds that exe, build a second one with `CARGO_TARGET_DIR=target_dev`.
  Run from `book_build` (book names are folder names there). Every command takes `--threads=N` (default 4):
  **use 10**. Most take `--pages=P,Q,...` in printed numbers (`missing` takes file numbers). There is no full usage
  list: the commands are the `Some("...")` arms of the `match` in `src/main.rs` (from line 72), and each calls a
  function whose doc comment (in `src/oneink.rs`, `src/photocheck.rs`, `src/transfer.rs`, `src/retrace.rs` and the
  others) explains it. README step 13 describes every pass and check.
- **Scripts** in `book_build/scripts/` (copied 2026-11-08 from the session's scratch folder). Outputs go to
  `$S/ba/`, with `S` defaulting to `book_build/run`. For new runs use a folder on D: through the repo's
  `mushaf-scratch` junction, and make its `ba` first. `S` must be an absolute path, because the script changes folder:
  `REPO=/c/Users/barou/Desktop/Workspace/TunisianPrayerTimes; mkdir -p $REPO/mushaf-scratch/run/ba`, then
  `S=$REPO/mushaf-scratch/run $REPO/work/mushaf-typeset/book_build/scripts/finish_rt.sh 10 8`. The books themselves
  are still written in `book_build` (on E:). The scripts:
  - `finish_rt.sh N [FROM]`: the whole re-trace pipeline (section 7); `resume_rt.sh N`: from `digits` on, reusing the
    first photo check's outputs.
  - `classify_diff.js INKDIFF.json OUT.json BOXES.json...`: which differences between two builds fall outside the
    regions the fixes drew ("nothing else moved"); boxes from `bookrs glyphboxes BOOK OUT.json FONT.otf...`.
  - `cmp_lists.js OLD.json NEW.json OUT.json missing`, `join_missing.js`: missing-ink lists compared, and classed.
  - `make_expect.js`: writes `fixes/expect.txt`'s generated part from the fix lists.
  - `phone_pages.sh SERIAL OUTDIR PAGE...`: screenshots of book pages on a phone (silent; sets the reader's last page).
  - `phone_spots10e.ps1`: crops spots from those screenshots (screen = 0.6285 x page px, top measured per screenshot;
    the page sits right or left by its parity: check the crops).
  - `bra_sheets.ps1`, `var_sheets.ps1`, `joins_sheets.ps1`, `joins_cmp_sheets.ps1`: contact sheets of `bookrs cmp`
    renders for review.
  - `build_report.sh`, `retrace_report.tmpl.html`, `fill_units.js`, `make_facts_v7.js`: the report page for the
    owner. `build_report.sh NEWBOOK SPOTS FACTS OPEN OUT.html` writes the page (proofs embedded); write it under
    `mushaf-scratch\`. The last one, version 7 (the fifth build), is kept as `docs/mushaf-retrace-report.html`.
- **Seeing a place**: `bookrs cmp BOOK_A BOOK_B PRINTED X0 Y0 X1 Y1 ZOOM OUT.png` draws A | B | photo;
  `bookrs photosheet BOOK FINDINGS.json OUT.png` with `PHOTOSHEET_BOOK2=book_2017` (A | B | photo, the photo aligned
  on the ink both draw), `PHOTOSHEET_TILE`, `PHOTOSHEET_K`, `PHOTOSHEET_COLS`. Look at joins at 12x: the problems
  I found mattered at 0.5-3 px. Write the pictures under `mushaf-scratch\`.
- **The photo kits** in `work/mushaf-photos-2017/` (`originals/`, `retakes/`, `pages2017/`, `retakes1105_kit/`,
  `retakes_fold_kit/`, `edit2017/`, `fix2017/`, `synth2017/`, `textcheck/`, `validate/`) are Python with OpenCV, and
  they wrote `book_2017`'s edits. **The owner's rule: no Python unless there is no other way, because Python is very
  slow.** The book's build, checks and comparisons are in Rust (`bookrs`). Identifying and mapping new photos
  (`ident.py`, `runall.py`) exists only in these kits.

## 7. The re-trace pipeline, pass by pass (`scripts/finish_rt.sh 10 8`)

**The script starts by deleting `book_rtNt`, `book_rtNd`, `book_rtNd_trim` and `pack_rtN`** (line 11): copy a
build you want to keep (as `book_rt10d_v5` was kept) before running it again. Without a second argument it also
re-traces from `book_small` (`rebook`, `cluster`); `finish_rt.sh 10 8` starts from the trace `book_rt8c`. Its outputs
go to `$S/ba/` (`S` defaults to `book_build/run`); the sixth build's run wrote them to the session scratch folder,
now `mushaf-scratch\2026-11-05_to_11-08\ba\` (section 14). The whole run takes about an hour (the sixth build:
06:47-07:45).

Each pass runs on `book_rt10d` in place unless noted, followed by `bookrs sortdraws`. Fix lists live in
`book_build/fixes/`: every line is a decision I reviewed, with its reason in a comment, and some may be wrong. The
counts below are what each pass reported in the sixth build's log (`run/ba/finish_rt10_v9.log`): they count what
the pass changed, not faults proven on the photos.

1. `transfer book_rt8c book_2017 book_rt10t`: `book_2017`'s decisions carried onto the new trace by place (inks,
   marks moved where the 2017 copy sets them, added and deleted marks, shapes the 2017 edits drew from photos):
   159,183 of `book_2017`'s glyphs added, 1,074 recoloured, 233 marks set where `book_2017` sets them. 128 s.
2. `digits book_rt10t book_rt10d`: 11,526 verse-ring digits and 654 hizb-ring digits drawn from the photos'
   consensus. 223 s.
3. `dropglyphs fixes/drop_glyphs.txt`: glyphs taken out by review (doubled outlines; printed 9's two diamonds).
4. `refglyphs book_2017 fixes/ref_glyphs.txt`: where I judged `book_2017`'s letter to be the print's and the trace's
   not, its glyph replaces the trace's (printed 556's red jim; printed 280's red ra, not built yet).
5. `rings fixes/rings.txt`: an oval ring drawn to a measure (printed 9). The list now holds the photo's measure; the
   sixth build still drew the scan's (section 10).
6. `tails --skip=fixes/tails_skip.txt --draw=fixes/tails_draw.txt`: thin strokes the trace broke or left short,
   drawn from `book_2017` where the photo reads ink: 91 pieces drawn, 38 left where the photo reads paper. 46 s.
7. `redjoins` twice (`fixes/redjoins_skip.txt`): places one book draws black and the other red; where the photo's hue
   reads `book_2017`'s ink, the book's glyph gives the place up and it is drawn in that ink: 337 places (whole red
   heads drawn black among them), then 2 more on the second pass. About 2 min each.
8. `bridges --skip=fixes/bridges_skip.txt --draw=fixes/bridges_draw.txt`: breaks the photo prints whole: grey breaks
   found automatically (about 105), the listed red breaks and one break by the frame (printed 415); 118 in all. 15 s.
9. `photocheck` (every glyph against its photo; `PHOTOCHECK_STATS` records levels) and `dropextras` (glyphs the photo
   does not show). 8 min.
10. `oneink` three times: a piece of a letter drawn in another ink is cut out or traced again and given the letter's
    ink. `inkfix`, `setgrey fixes/grey_tanween.txt`, `setink fixes/print_inks.txt`, `inkscan fixes/print_inks_scan.txt`.
11. `palehead fixes/pale_keep.txt fixes/pale_heads.txt`: pale letters whose head the trace drew black, and the paper
    between a pale head and the stroke it joins. `gapfill`: the last slivers. A fourth `oneink`. 4 min.
12. `twoink` (must report 0), `trim`, `pack pack_rt10`, `packcheck`.
13. `inkdiff book_2017 book_rt10d`, the final `photocheck`, and `bookcheck` (section 8). About 19 min.

## 8. The checks

The checks hold what I believed is right. A passing check means the book matches those beliefs, not that it matches
the print: an independent review found faults my checks had passed (section 11.2).

- **`bookcheck`** (the last step; fails with a list):
  - whole-book rules: no piece of a letter in another ink (twoink); no small black piece in a pale letter; no two pale
    outlines of one word overlapping; no glyph in an ink the print does not use; no paper between a pale letter and
    its stroke;
  - with `--ref=book_2017`: no thin stroke `tails` would still draw; every difference against `book_2017` in a class
    (`residuals`: LOST, EXTRA, MOVED, UNREAD and RELAID are faults); no break `bridges` would still draw; no red or
    black place `redjoins` would still change;
  - `fixes/expect.txt`: about 100 reviewed spots that must stay as fixed (`has:INK`, `no:INK`, `no:paper`,
    `noglyph:FONT.otf:CP`);
  - the photo check's notes must all be in the reviewed baseline `fixes/photocheck_baseline.json` (184 notes); a new
    note fails until looked at and the baseline updated.
- **Comparing two builds**: `bookrs inkdiff A B OUT.json`, then `classify_diff.js` with `glyphboxes` of the fix fonts:
  every difference must lie where a fix drew. Use it between two builds of the same book. Against `book_2017` it
  lists about a million patches (the sixth build: 1,046,422, of them 905,405 black to paper); the ones I looked at
  were nearly all thin rings along black edges. I believe that is because the re-trace draws black about 0.5 px
  thinner a side, but I did not check every patch. inkdiff skips patches under its minimum size: compare page files
  byte for byte too, and look at changed joins at 12x.
- **`residuals BOOK book_2017 OUT.json --skip --expect`**: every difference against `book_2017`, classed.
- **`missing`** (ink the scan prints that the book lacks) is scan-based: under the owner's photos-only rule it is no
  longer evidence.
- **Looking**: every claim of "clean" so far was later broken by a closer look at 8-12x. Look at the joins a fix
  draws, at samples of every class, and at the photo beside both books.

## 9. Checking on a phone

- Use the **Pixel 6 (serial 19031FDF6005C6)**; it is a test phone. Do not touch the Pixel 9; the owner's OnePlus only
  with the owner's go-ahead and a backup.
- Build the debug APK with `-PquranFonts=<pack folder>` (section 5); `adb -s 19031FDF6005C6 install -r <apk>`.
- Checks have changed the font scale (1.15, or 2.0 for large text) and the density (420); afterwards restore
  **font scale 1.8 and density 460**, the phone's normal settings:
  `adb -s 19031FDF6005C6 shell settings put system font_scale 1.8` and `adb -s 19031FDF6005C6 shell wm density 460`.
  No sound or vibration while testing; check the media volume after.
- `scripts/phone_pages.sh 19031FDF6005C6 OUTDIR PAGE...` (book page numbers = printed - 1; an OUTDIR under
  `mushaf-scratch\`, on D:), then crop.
- After a Gradle build: `gradlew.bat --stop` and end the KotlinCompileDaemon.

## 10. State at handoff (2026-11-08, 08:20)

All runs are stopped. Nothing is running.

**Built (the sixth build, `book_rt10d`, `pack_rt10`):** everything in section 7 except printed 280's fix.
`bookcheck` **failed**:
- 45 new photo-check notes, all on `redjoins`' patch glyphs at red/black joins. My diagnosis, not confirmed: the
  photo check reads each glyph's whole outline, and `redjoins`' red patches run 1 px under the black on purpose
  (hidden by it), where the photo reads black. I looked at all 45 (`run/ba/notes45.png`) and judged the new book to
  match `book_2017` at each; the changed check that should confirm this was never run (item 1 below).
- 1 reviewed spot failing: printed 280's new rule, whose fix is not in this build.
- The build's outputs: `book_build/run/ba/` (`bookcheck_rt10.txt`, `finish_rt10_v9.log`, the passes' logs); the
  run's complete outputs are in `mushaf-scratch\2026-11-05_to_11-08\ba\` (on D:).

**Written but not built or not validated** (all in `rust/bookrs/src` and `fixes/`):
1. `photocheck` now judges a glyph on the cells it shows (`photocheck.rs`, `page_check`). I expect it to remove the
   45 notes, but it has never been run. Run it on `book_rt10d_v5` first: its notes must equal the baseline's 184, or
   each difference must be explained. Then run it on the new build.
2. The seams pass (`oneink.rs` `seams_page`, `pub fn seams`): threads of paper inside a join of two inks where the
   photo reads ink (printed 280's kind). Built into `target_dev` only; never run. **It cannot be run yet:**
   `src/main.rs` matches `"seams"` twice, and the first arm (line 73, the older seam analysis, which writes
   `seams_rs_BOOK.json` into `work/mushaf-photos-2017/synth2017/out`) wins, so the new arm (line 980) is never
   reached. Give it its own name, add it to `finish_rt.sh` after `bridges`, run it dry (`SEAMS_DRY=1`), look at
   what it finds, then add a `bookcheck` rule.
3. `fixes/ref_glyphs.txt` line for printed 280 (the red ra cut at its black join: `book_2017`'s red stroke there) and
   its `expect.txt` rule.
4. `fixes/rings.txt`: printed 9's ring re-measured on the photo, as far as its blur allows (about 10 x 12.5 px,
   counter 4.5 x 7, at about (706.1, 2405.2)); the sixth build still has the scan's measure (13 x 16).
5. `fixes/bridges_draw.txt`: printed 415's reason now the photo's.
6. `redjoins`' class "even" (hue 0.45-0.55: the photo reads both inks evenly) still keeps the new trace's ink, which
   came from the scans. Under the photos-only rule, one option is to decide it by the photo's nearer ink (0.5)
   (`oneink.rs`, `redjoins_page`). I have not tried it, and where the hue is that even the photo may not be able to
   tell at all.

**Open, not started:**
- Scan-based decisions to revisit under the photos-only rule: the tracer itself (`book_rt10` traces the scans),
  `inkscan` (`fixes/print_inks_scan.txt`), `inkfix`'s scan test, and in `book_2017`'s history 99zz_d (slits bridged
  where the scans print solid) and 99zz_f (counters cut from the scan's hole).
- Red breaks: in my tries `bridges` could not tell red breaks from red specks and dots; 15 are listed by hand in
  `fixes/bridges_draw.txt` (printed 127's was closed by `redjoins` first; printed 280's needs its `refglyphs` fix).
  Red candidates reading 0.45 or more that were judged specks are in `run/ba/bridges_all3.json`.
- Black breaks: left out, because in my reading a black gap of 1-3 px between letters looks like a break in the
  photos' blur. I may have been wrong to leave them out.
- Marks by the fold and the frame: I could not settle positions within 2-5 px on my photo maps; better photos or a
  better alignment might.
- The phone check of the sixth build was not done (the fifth build's is in `run/ba/phone_sheet_v5.png`).
- Publishing: no font pack is published; the page-image archive upload is blocked on Cloudflare credentials.

## 11. Why the owner took the work over: I failed

The owner stopped the work on 2026-11-08 and took it over because I failed. In 13 days, from 2026-10-27 to
2026-11-08, I found no reliable fix for the faults below, and my fixes kept causing regressions: new faults, or old
ones back, often in places I had just called clean.

### 11.1 Faults I found no reliable fix for

The counts below come from my own tools, which miss some faults and count others wrongly. Read them as the rough size
of each problem, not as exact numbers.

- **Joins between letters of different inks.** Where a red, grey or pale letter meets a black one, the trace and my
  repairs got the join wrong again and again:
  - red heads drawn black (337 places in the sixth build alone);
  - black bites inside grey, pale and red letters (about four a page on 2026-11-06);
  - a black wedge where a black letter runs into a light ra that the copy prints pale all through (printed 34, 104,
    138, 170, 185, 197, 499, 552 and others like them);
  - threads of paper and notches along joins (printed 90's lam, 231's tail);
  - printed 280's red ra cut at its black join.

  The sixth build still fails its own check at red/black joins.
- **Breaks between letters and inside strokes:**
  - thin strokes broken or cut short (91 pieces drawn again in the sixth build);
  - breaks in grey strokes (118 bridged in the sixth build);
  - paper between a pale letter's head and the stroke it joins (973 of 1,341 light ras had such a gap on 2026-11-06;
    411 gaps filled in the re-trace);
  - slivers and slits of paper inside letters (thousands of candidates);
  - red breaks that no check tells apart from red specks (15 listed by hand).
- **One letter in two colours.** By the owner's reading the 2017 copy never mixes inks within a letter, but the
  trace often split a letter where it touches another ink:
  - the waw heads the owner asked about on 2026-11-06 ("why does the head of the waw letter have mixed colors?");
  - pale letters with a black head (52 in the re-trace);
  - grey letters drawn black where they touch black;
  - 70 pieces of letters in another ink in the re-trace.
- **Other faults found on the way** (most fixed in the end, many only after several tries):
  - light ra heads broken or left as bare rings;
  - red loops filled in where the copy has a hole (a pass opened 1,554), a small sin's teeth run together, red stems
    too heavy, dots stuck to their letter and a mark set too high (seven places that pass could not fix, 2026-11-03);
  - 181 places where the photos show a pale letter and the book drew it red;
  - marks set a few px off, 175 of them by the binding, which needed the owner's flat retakes;
  - a frame plate's ornaments wrong on 301 pages, ornament dots drawn grey instead of pink, and a margin note's ra
    drawn black on 15 pages;
  - blobby ring digits and merged hizb numbers (48, 46);
  - a speck in the scans drawn as ink (printed 142);
  - relaid pages that the book-wide passes skipped.

### 11.2 Regressions I caused

- 2026-10-28: an ornament tone change turned the black of 487 frame and ornament pieces into a dark-grey patchwork.
- Until 2026-10-28 evening: every font build silently filled holes (the Fatiha heading drawn as a black box, the
  centres of the hizb rings: 109 blocks on 70 pages).
- 2026-10-28: choosing a text size crashed the reader.
- 2026-10-29: the build installed on both phones drew 51 of 854 frame and heading parts from the wrong drawing (page
  552's juz cartouche lost its label). That afternoon the hizb-ring plate would have drawn one blurred number in all
  374 rings; it was caught before an install.
- Found 2026-10-30: the shared plates had dropped digits and letters (page 41's rosettes).
- 2026-11-06, found by an independent review: my edit 99e_edge broke the juz marker box on 475 pages, my edit 99zo
  moved printed 112's dot to a wrong place, and my edit 99c made silent and iqlab nuns pale. The review found many
  faults that my own checks had passed; my "no known issue" had been wrong.
- 2026-11-07 and 11-08, in the re-trace: the transfer slid 25 fathas 6-9 px up their own slant; the photo alignment
  leaned on one book and hid differences (printed 556's jim); my fix for thin strokes cut 1 px notches of paper at
  joins (printed 90, 231); my first red/black repair flipped places back and forth and left threads of paper; and
  printed 9's ring turned out to have been drawn as two diamonds by one of my edits.

### 11.3 Why it went in circles, and what I would do next

My guess at the cause, which I cannot prove: the approach. `book_rt10` re-traces everything from the scans and then
patches it back toward `book_2017`'s photo-checked decisions with about 25 passes, so every join ends up with two
sources of truth, and joins are where a tracer is weakest. It may also be that some joins are beyond what these photos
can settle at all; I do not know which.

What I would try next, with no evidence yet that it works: **start from `book_2017` and import from the re-trace
only the classes where the photos show `book_2017` wrong** (grey letters the old tracer drew black, broken light-ra
heads, scan specks, the ring digits, broken strokes, printed 9's ring), each import checked by the same photo-based
checks (`residuals`, `redjoins`, `bridges`, `photocheck`, `bookcheck`), which work on any book. That should keep the
joins the 2017 edits got right, though `book_2017`'s joins have faults of their own (11.1). It reverses the re-trace
decision of 2026-11-06, so it is the owner's call, and my record in this section is a reason to doubt this
recommendation too.

If you continue the re-trace instead: finish section 10's items 1-6, rebuild (`finish_rt.sh 10 8`), make
`bookcheck` pass, and look at every class of change at 8-12x before calling anything done.

## 12. The owner's rules

- Only the owner's photos of the 2017 copy decide; not the scans (2026-11-08).
- Work files go to `mushaf-scratch\` (the junction to D:), not to C:, which is running out of space; leave the `work/`
  junction as it is (2026-11-08).
- No Python unless there is no other way, because Python is very slow (2026-11-08).
- 10 threads for every pass (2026-11-07).
- Never write into the Downloads photo or scan folders.
- Western digits only, everywhere.
- Qur'an text with its vowel marks is never typed by hand, nor pasted from a tool's printed output: a script copies it
  from the source, the `text` field of a unit in the book's page JSON. `book_build/scripts/fill_units.js` does this:
  write `{{U:FILE:UNIT}}` where a word goes, and it puts that unit's text there. Typed text can look the same and
  still be other characters, such as a shadda typed after its vowel where the source stores it before. It then no
  longer matches the Qur'an data byte for byte, and searches, comparisons and quotations go wrong. 26 typed words in
  the grouping overrides and notes, and 17 words in the mushaf documents, had to be rewritten from the data.
- Keep each file's line endings (LF).
- Never reproduce the next page's show-through.
- The book has no appendix (Qur'an pages only).
- Commit only when asked; publishing or uploading needs the owner's explicit OK.
- Phones: `adb -s <serial>` always; the Pixel 6 is the test phone; restore its font scale 1.8 and density 460.
- Never stop or slow the owner's own jobs (other Python processes on this PC belong to other projects).

## 13. Lessons and pitfalls

Lessons I drew from my own mistakes. Each comes from one case or a few, so read them as warnings, not rules.

- A check finds only what it measures. "No issues" has been wrong several times; the faults found later were at
  joins, in thin strokes and in marks that cover the same area as the right mark (two diamonds for a ring).
- Aligning a photo on one of the two compared drawings biased it toward that drawing (printed 556); aligning on the
  ink both share seemed better.
- Rendered comparisons can hide small faults: inkdiff's minimum patch skips changes under about 1 px²; zoom 5 hides a
  2 px slit. Look at 8-12x.
- A glyph's whole outline is not what the page shows: judge on the visible part (drawing order matters).
- The pack forbids drawing over black: to recolour part of a black glyph the glyph must give the place up (traced
  again), and tracing again moves its edge up to a quarter px. My workaround, a patch under the black, is, I believe,
  what produced the 45 photo-check notes of the sixth build (section 10).
- Every tool that writes an "exact" piece should take exact cells; `twoink`'s pieces are grown 1 px by design.
- A pass that rasterizes the page per word is slow; align photos on a small window round the place.
- `TaskStop` can leave a pipeline's child processes running: check and end them by PID.
- Copying vowelled Arabic from tool output into a document is retyping: fill it from the page JSON (as
  `book_build/scripts/fill_units.js` does).

## 14. File index, and which drive holds what

| What | Where |
|---|---|
| This handoff | `HANDOFF_MUSHAF_FONTS.md` (repo root) |
| `book_2017`'s edits, one row each, and validation tools | `HANDOFF_MUSHAF_2017_VALIDATION.md` |
| The build, every step | `work/mushaf-typeset/book_build/README.md` (steps 11b-13) |
| Books | `book_build/book_small`, `book_2017`, `book_rt10d` (sixth build), `book_rt10d_v5`, `book_rt10d_prev`, `book_rt8c` (new trace) |
| Packs | `book_build/pack_2017`, `book_build/pack_rt10` |
| Edits of `book_2017` | `book_build/edits_2017/` |
| Fix lists of the re-trace | `book_build/fixes/` |
| Rust tool | `book_build/rust/bookrs` |
| Scripts | `book_build/scripts/` |
| Latest outputs | `book_build/run/ba/`, `book_build/run/report/` (the files this handoff names); all of them in `mushaf-scratch\2026-11-05_to_11-08\ba\` |
| Earlier scratch (renders, sheets, backups) | `mushaf-scratch\` in the repo root, a junction to `D:\Workspace\TunisianPrayerTimes\mushaf-scratch` (see "Drives" below) |
| Photos | `Downloads/quran-originals-2026-10-30` (spreads), `Downloads/quran-originals-2026-10-31` (the owner's 9 retakes), `Downloads/quran-originals-2026-10-31b` (close-ups), `work/mushaf-photos-2017/retakes_1105`, `retakes_fold`, `appendix2017` |
| Photo kits (Python) | `work/mushaf-photos-2017/` (`originals`, `retakes`, `pages2017`, `retakes1105_kit`, `retakes_fold_kit`, `edit2017`, `fix2017`, `synth2017`, `textcheck`, `validate`) |
| Scans | `Downloads/Quran_Qaloun.pdf`, `Downloads/Quran_Qaloun_pages/` |
| App code | `android-app/app/src/main/java/com/tunisianprayertimes/quran/QuranPrintFont.kt`, `quran/QuranReflow.kt`, `ui/QuranFontPageView.kt`, `ui/QuranScreen.kt`; packs list `app/src/main/assets/quran/packs.json` |
| Plan documents | `docs/mushaf-typeset-plan.md` |
| Size study | `docs/mushaf-size-study.html`: the report of 2026-10-29 to 11-04, exported as one file with its figures (open it in a browser). Since then the lossless trim was applied (2026-11-06); the 0.5 px refit of the 2017 edits' outlines was not |
| Re-trace report | `docs/mushaf-retrace-report.html`: the report page of the re-trace with its 44 proofs, exported on 2026-11-08 from its last version (7: the fifth build); the sixth build is not in it |

### Drives (2026-11-08)

- **C:** nearly full (37 GB free that morning, 58 GB after the moves below). It holds the repo and the app's build
  outputs, the owner's photos and scans in `Downloads` (about 11.5 GB: the spreads 6.1 GB, the close-ups 5.0 GB),
  Gradle's cache (7.0 GB) and the emulators in `.android` (28.5 GB). Keep new work data off it. The photo kits read
  the photos at their Downloads paths, so if the photos move, leave a junction at the old path.
- **E:** `work/` in the repo is a junction to `E:\Workspace\TunisianPrayerTimes\work` (109 GB free). It holds the books,
  packs, fixes, the Rust tool, the photo kits and `book_build/run`. Leave the junction as it is (the owner,
  2026-11-08: "dont touch the work folder because it is a junction").
- **D:** 931 GB, empty before this. The session's scratch folders moved to
  `D:\Workspace\TunisianPrayerTimes\mushaf-scratch` on 2026-11-08 (copied with robocopy, checked file by file by name,
  size and time and by SHA-256 on a sample, then deleted from C:). The repo root's `mushaf-scratch` is a junction to
  that folder (git ignores it through `.git/info/exclude`), so the same files are at:
  - `mushaf-scratch\2026-11-05_to_11-08\` (7,439 files, 8.3 GB): the latest scratch. `ba\` holds the runs' outputs
    (1,470 files). Also `report\`, `phone*\` (phone screenshots), `edges\` (the 404/447 retake sheets), and 32 copies
    of `edits_2017/glyphs.json`, each saved before an edit round (`glyphs.json.bak_before_*`, 5.1 GB).
  - `mushaf-scratch\2026-10-29_to_11-06\` (18,193 files, 4.5 GB): the earlier scratch, with `fix2017\` (3.4 GB),
    `mauve3\`, `appendix-2026-11-03\` and the review sheets.
  - `mushaf-scratch\robocopy.log`: the copy's log.
  - `mushaf-scratch\claude-subagent-logs-2a07ac4f\` (2,384 files, 8.8 GB): the logs of the review and fix agents this
    session ran, moved off C: the same way later that day (owner's request). Not needed for the work.
  - Put new outputs under `mushaf-scratch\` too (section 6).
- Sizes here are as Windows shows them (1 GB = 1024³ bytes).
