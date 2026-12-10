# The vector book in the app: text size steps, and the whole book on the Redmi (4 Dec 2026, 17:35; checks added to 17:58)

Plan: `VECTOR_BOOK_APP_PLAN_2026-12-03.md`, steps 2 and 3, with your request of 4 Dec: a zoom button whose first step
removes the frame so that the text fills the page, and whose next steps make the text larger and move words to the next
line. Book: MVP3 version 5, 33.47 MB. Phone: Redmi 12 (test phone). Nothing is committed and nothing is published.

## Answer first

- The zoom button is in the Quran tab's header: a magnifier with a plus («حجم الخط» for screen readers). It opens the
  size bar. With the whole vector book on the phone, the bar has 7 sizes:
  - 100%: the printed page, with its frame, its header band and its page number.
  - 114% (step 1): the page without its frame, header band and page number. The text fills the screen from edge to
    edge. The lines, and the words on each line, stay as printed.
  - 140%, 170%, 200%, 250%, 300% (steps 2 to 6): the text is larger and the words go into rows. A word that does not fit
    on a row goes to the next row. No word is cut. A verse number stays with the word before it, and a surah heading
    and the basmala keep their own rows.
- At every size, a tap on a verse opens it, the verse highlights and the recitation colour fall on the right words, and
  «المراجعة» works: the cover, the oval holes over the verse numbers, and the eraser.
- The whole book (603 pages, 34.32 MB of files) is installed on the Redmi in a release-like build. Every page is drawn
  from the vector book; no scan is shown.
- After this report was first written, I turned every page of the book on the Redmi twice: forward at 140% and back at
  100%. Every page was read, cut into rows and drawn whole, with no error. The memory does not grow as pages turn: after
  the 1,203 turns it is the same as after a few dozen.
- On the phone: the app starts in 0.88 to 0.96 s, the shared file is read in 0.74 to 0.78 s, the page in front is drawn
  first in 0.19 to 0.31 s, a step to 114% draws the page in 0.16 to 0.26 s, and the rows of a page are made in 1 to 13
  ms.

## What I built (in the codex checkout, not committed)

| Where | What it does |
|---|---|
| `D:\MushafVectorBook\tools\vector_mvp3_rs\src\places.rs` (`vector_mvp3 places`) | The verses' places from the vector book: 603 pages, 0 failed, 13,361 pieces, 114 headings. Output `D:\MushafVectorBook\app_vector\places_1204\` (highlights.json, headings.json) |
| `quran/QuranHighlights.kt` | Reads the vector book's places beside the scans' |
| `quran/vector/VectorRows.kt` | A vector page cut into units for the rows: words, verse numbers, sajda signs, headings, basmala |
| `ui/QuranFontPageView.kt` | The 7 sizes; the page without its frame (`QuranVectorCrop`); the rows drawn from the vector book; the page in front drawn first |
| `ui/QuranVectorPages.kt` | Reads the book; keeps 6 pages (a page and its 2 neighbours, each with and without its frame); the shared file read ahead when the Quran tab opens |
| `ui/QuranScreen.kt` | The zoom button in the header (`res/drawable/ic_quran_zoom.xml`); the places, taps, highlights and «المراجعة» at every size |
| `app/build.gradle.kts` | `-PquranVector=<folder>` puts the vector book in the debug build only |

The book in the build: `D:\MushafVectorBook\app_vector\whole_book_assets\quran\vector\` (shared.mv3s, the 603 page
files, the places).

## Checked on the Redmi 12

Build: a copy of the debug build that is not debuggable, with R8 (release-like), compiled ahead of time
(`cmd package compile -m speed`). Pictures: `D:\MushafVectorBook\app_vector\device\zoom_1204\` and its folder `whole\`.

| What | Result | Picture |
|---|---|---|
| 100%, the printed page | as printed, header band and number | `01_print_100_header.png`, `whole\w02_quran_2.png` |
| The size bar | 100% with its two buttons | `whole\w05_sizebar.png` |
| 114% without the frame | text from edge to edge | `02_frameless_114.png`, `whole\w12_p504_step114_2.png` |
| 114%, a verse tapped | the right words | `03_frameless_114_verse27_tap.png` |
| 140%, rows | words moved to the next row, none cut | `04_rows_140.png`, `whole\w13_p504_step140_1.png` |
| 140%, a verse tapped | the right words | `05_rows_140_verse24_tap.png` |
| «المراجعة» in rows, and the eraser | the cover, the holes, the eraser | `06_rows_140_review.png`, `07_rows_140_eraser.png` |
| «المراجعة» at 114% and at 100% | oval holes over each number | `12_frameless_114_review_holes.png`, `13_holes_2x.png`, `14_print_100_review.png` |
| A surah heading page (502) | heading and basmala tapped, and in rows | `09_p502_frameless_banner_tap.png`, `10_rows_banner_basmala.png` |
| 300% | rows of a few words | `11_rows_300.png` |
| 10 pages turned at 100% | each drawn in 0.22 to 0.26 s | `whole\w15_ten_on.png` |
| After the report: the whole book at 140%, 601 turns from printed page 3 to 604 (pages 1 to 4 of the files were read just before) | every page file read and cut into rows, 0 errors; a page file read in 20 ms on average (at most 54 ms); rows made in 2 ms on average (at most 8 ms, 72 to 188 units a page) | `whole\sweep_rows140\` (a picture every 50 pages, `logcat.txt`), `whole\sweep_rows140\s_end.png` |
| After the report: the whole book at 100%, 602 turns back from printed page 604 to 2 (files 602 and 603 were drawn just before) | every page drawn whole (1080 x 1669), 0 errors; 0.24 s a page on average, 0.21 to 0.35 s, and 0.62 s once (the first turn) | `whole\sweep_print100\` (a picture every 50 pages, `logcat.txt`), `whole\w27_back_p2_100.png` |

## Numbers on the Redmi 12

- App start (`am start -W`): 875, 913 and 964 ms. The shared file (2.30 MB, 1,879 drawings): 738 to 777 ms.
- A page file (49,315 to 54,623 bytes): read in 23 to 45 ms.
- The page in front, at the start: drawn first, in 308 ms at 100% and 192 ms at 114%. Its two neighbours follow.
- A step from 100% to 114%: the page is shown at once (see below), and drawn sharp in 163 to 260 ms.
- A step to 140%: the rows are on the screen at once. Their units were made while 114% was shown (1 to 13 ms a page,
  137 to 162 units).
- Memory (`dumpsys meminfo`, TOTAL PSS, MB of 10^6 bytes): 416 MB after the steps on pages 502 to 505. 570 MB just after
  10 quick page turns, 470 MB 5 s later (Android freed the old bitmaps), 380 MB at rest. For comparison: the spike's 5
  vector pages 356 MB, the scans 294 MB.
- Memory after the whole book was turned twice (1,203 turns): 557 MB just after, 525 MB at rest with the app in front
  (190 MB of it is graphics copies of the pages drawn last, 167 MB native memory, which holds the pages' bitmaps until
  Java's collector frees them, and 83 MB Java). A request to free memory while the app is in front changed nothing.
  Once the app leaves the screen, Android frees the graphics copies (42 MB left) and the app holds 381 MB: the same as
  after the first few dozen turns. So the memory does not grow as pages turn.

## Fixed during the work

1. A step from 100% to 114% showed a blank page until the new form was drawn. Now the other form's bitmap is shown at
   once, cut or placed as the new form needs (`15_step_blank_before_fix.png`).
2. That stand-in showed the frame's rules for a moment: at the sides first (`16_step_frame_lines_before_fix_3x.png`,
   fixed: `17_step_after_fix_3x.png`), and today at the top (`whole\w06_step114_1.png`). The clip used the lines' boxes,
   which reach over the rules. I measured the rules on pages 4, 100, 502 and 597 (`vector_mvp3 rowdark` and `coldark`,
   pictures in `D:\MushafVectorBook\app_vector\check\rule_1204\`): they are in the same place on each page. The stand-in
   is now cut inside them (`QuranVectorFrameInside`). Checked on page 504: `whole\w12_p504_step114_1.png`.
3. The page in front was drawn third when its neighbours' files were read first: at the first start of the whole book
   it was on the screen 730 ms after its file was read, against 236 ms for the first page drawn. Now the page in front
   holds its neighbours back from the moment it is laid out until it is drawn. Checked 4 times after the fix (2 starts,
   2 steps): drawn first each time.
4. A page was read twice when its two forms were asked for at once. Now one read a page.
5. A step back and forth read the files again. Now the cache keeps 6 pages: a page and its neighbours in both forms.
6. Debug builds: the page view had 266 registers, and D8 lost 15 reads of its parameters (the bug of 18 Oct in the
   reader). The "could not draw the page" notice is now its own small function; a clean debug build passes
   `check-dex-lost-params.py` (0 lost reads). Release builds (R8) were not affected.

## Tests

The 10 test files for this work (vector reader, page drawing, rows, places, highlights, rows view, excerpts, review in
rows, overlays): 54 tests pass, run without `-PquranVector`. With the book bundled, `QuranExcerptPreviewTest` fails,
because the excerpts then draw from the vector book; the test expects the font book.

## Checked after the report (the open items of 17:35)

1. Places on 2 pages differ from the scans' file: printed page 341 (22:76) and printed page 454 (38:24). Both are the
   same case: a sajda sign drawn after a verse's number at the end of a line (verse 75 at the end of line 9 on page
   341, verse 23 at the end of line 12 on page 454, in this book's count). The vector places give the sign to the verse
   it follows; the scans' file gives it to the next verse (`look_p341.png` and `look_p454.png` in
   `D:\MushafVectorBook\app_vector\places_1204\`). I keep the vector places: the sign marks the verse it follows as a
   verse of prostration, so a tap on the next verse should not light it.
2. Places notes (`D:\MushafVectorBook\app_vector\places_1204\places_report.txt`): on 2 lines the tool finds one drawing
   fewer than the book's word list (printed page 571, line 7: 10 of 11; printed page 594, line 6: 8 of 9). On the
   pictures (`look_p571.png`, `look_p594.png`) every word of both lines is drawn, and the verse places are right. So
   one drawing there holds two words; in rows those two words stay together on one row.
3. The book's first pages: in this printing, printed page 2 (surah 1 and the start of surah 2) has the normal frame and
   two surah headings. It and printed page 3 are right at 100%, 114% and 140% (`whole\w19_p2_100.png`,
   `w21_p2_114_full.png`, `w22_p2_140.png`, `w23_p3_140.png`, `w24_p3_114.png`).
4. Plan step 6 asks for 20 pages across the book on a phone. I turned all 603, twice (the last two rows of the table
   above): every page was read, cut into rows and drawn whole, with no error.

## Open items, and limits

1. Memory in front settles at about 525 MB after long reading (the spike 356 MB, the scans 294 MB). It does not grow
   as pages turn, and it drops to 381 MB when the app leaves the screen. Not tried on a phone with less memory. If it
   must come down: give a page's bitmap back as soon as it leaves the cache, taking care never to give back one that
   is still on the screen.
2. The first page after a start still waits for the shared file (0.74 to 0.78 s).
3. Only the debug and release-like builds carry the book (`-PquranVector`). How the book reaches users is plan step 5
   (the pack and its download) and step 7 (release, your OK first). Not done.

## The Redmi now

It keeps the release-like build with the whole book, at 100%, on printed page 2. To try the sizes: Quran tab, show the
header (the Back key does it while the header is hidden), tap the magnifier with a plus, then «تكبير» or «تصغير» on the
bar, and «تم» to close it.

## Next

- Plan step 5: the vector book as a pack that the app downloads, with its tests.
