# The vector book in the app's Quran tab: map and plan (3 Dec 2026, 20:50)

Nothing was changed in the app, the book's folders or any process. This file is the only thing written.
Where I am unsure I say so. Every number marked "estimate" is my reckoning, not a measurement.

## 0. What I verified (and one correction)

- Tag to page: the page step reads `page_{i-1}.json` for tag `p{i}` (`page_furniture_rs/src/book.rs:171-176`, tags 1..604).
  So tag `p003` is the app's page 2, and `p004` is page 3. The app prints page labels as page + 1
  (`QuranScreen.kt:5429-5432`, "«3» on scan 2"). So the printed page number is the tag number. The 5 test pages are
  app pages 3, 106, 310, 500 and 596. Tags p002..p604 are app pages 1..603.
- Spot check of the word ids: `p003L01w0` is the word «إِنَّ» in the pilot's `groups_pages.json` (batchM4) and the first
  word of line 0 of `book_2017/pages/page_002.json` (surah 2, ayah 5, token 0, Qaloun numbering as in `index.json`).
  Ids are `pNNN` + `L` + line (1-based) + `w` + the word's index in that line, right to left. The groups file
  carries `line`, `word_index`, `text`; the book page json carries `surah`, `ayah`, `token`, `line` (0-based), `kind`
  (`w` word, `r` verse number, `h` heading, plus stamps for heading and basmala lines).
  A marker's id is the verse number only, so its surah comes from the words before it.
  I did not read the 603 groups files. The join must be checked by the tool (section 2).
- Correction to the brief: `assets/quran/pages/pages.json` in the checkout lists 621 pages (`count: 621`). The app
  shows 603 by `QuranScanCount = 603` (`QuranScreen.kt:232`). Memory says it lists 603; the file does not.
  Not a blocker. The vector pack must carry 603 pages and the tool must check that.
- A page body is small to draw: 18,000 to 44,000 curve pieces after the refit (p597 the largest at 44,146), 190 to 310
  drawings, 38 to 42 clipped drawings with 707 to 921 clip rectangles, 656 to 1,329 clear rectangles, 0 to 2 drawings
  with moves (the `*_check.json` files of `vexport_1203/out_lm0.1`). M1b drew about 440,000 curves a page. So this is
  about 1/10 to 1/25 of what M1b drew.
- Sizes: brotli 105 to 174 KB a page, zlib 120 to 214 KB (zlib is 15 to 23 % larger). Book: 87 MB brotli, 101 MB zlib.
  The scans pack is 180.8 MB. So the vector pack is smaller than the scans.

## 1. What the format needs from a reader (FORMAT_MVP2.md, `mvp2.rs`, `raster.rs`)

This is not a list of paths. It is the chain's drawing steps, and the reader must follow them:

1. Header 10 bytes, body zlib or brotli by byte 5. Body = size, paints, drawings block (4 streams), ops.
2. Drawings: contours of cubic pieces with the smooth-joint handle prediction (`mvp2.rs:357-383`). Points in 1/16 page px.
   Shared drawings come from `shared.mvps` (odd drawing index). A place can carry a 2 x 2 matrix and a translation
   in 1/64 px.
3. Ops: draw (kind, id, paint, offset, box, matrix, moves, clip rectangles), clear (rectangles), text line (layer, shift).
4. Fill rule is even-odd. A region colours the covered samples (last region wins, else the paint's black).
5. Phase: sample k of a drawing sits at page px (k - 1.5)/4 of its box (`raster.rs:43`, `FORMAT_MVP2.md` "Drawing a
   drawing"). So raster pixel c of a drawing is the cell [(c-1)/2, c/2) of its box in page px. A drawing at raster
   offset (ox, oy) lands on the page at (ox + 1)/2 page px. I derived this by reading; it must be proved against the Rust
   picture in the render test (section 7), not trusted.

How each step maps onto android.graphics (my reading; the render check decides):

- Page-level clear: the page shows on white, and white painted opaque then drawn over equals cleared then drawn over
  (both give 255(1-a)+c). So a page clear is `drawRect` white on the rectangles. Exact.
- Clip rectangles of a drawing: `clipPath` of the rectangle union, AA off. A drawing with one clip is 38 to 42 per page.
- Colour regions: `clipPath(coverage)` once, then `drawPath(region)` per region, in order. Coverage first in black.
- Text line op: `saveLayer(bounds)`, draw the line's ops into it with a `BlendMode.CLEAR` rect for its clears, translate by
  `shift` rows, clip to the layer's rectangle, `restore`. Fifteen layers a page at most. Each is a pixel-aligned strip
  (about one line high, the page wide).
- Moves (0 to 2 a page): draw the rest, then each moved piece shifted, with `SRC_OVER` first. The chain adds them
  (PLUS). The difference is the AA edge where pieces overlap. M1b used PLUS inside `saveLayer` (API 29 and up;
  `PorterDuff.ADD` before). Start with SRC_OVER, measure the difference in the render test, and use PLUS only if it shows.
  minSdk is 26, so a PLUS path needs both forms.

## 2. Where positions come from (answer to question 2)

I agree with the owner's suggestion: new files for the vector book, in the vector page's own 0..1 frame. Reasons:

- The scan's rectangles (`assets/quran/highlights.json`, `headings.json`, read at `QuranHighlights.kt:112-163`) are in the scan's
  0..1 frame. The vector page is 3304 x 5107 page px (aspect 0.647), the scan about 1830 x 2650 (0.69), and no two scans
  are the same size. A rectangle of one lands in the wrong place on the other. (The font book avoided this: its
  pages are in scan pixels, `QuranFontPageView.kt:88-100`. The vector book is not.)
- The data needed is in the pages: a word's drawing box (kind `word`, its id) and its line layer (op 3: `ln, x0, y0, w, h,
  shift`), a marker's box (kind `marker`, id = verse number), a heading's drawings (kind `heading`).

New Rust crate `D:\MushafVectorBook\tools\vector_places_rs` (not Python). It takes the exporter's `rec.rs`, `fit.rs`,
`mvp2.rs` by `#[path = "..."] mod` (no copies, no edit of the other agent's tool; `mvp2.rs` uses only `crate::fit` and `crate::rec`).
Steps:

1. Read `TAG.mvp2` + `shared.mvps`; list every drawing with its place on the page (add the line's `x0, y0 + shift`).
   Ink box = the bounds of its decoded coverage points (not the stored `w, h` box, which can be wider than the ink).
2. Join each word id to a book unit. By `(line, order in the line)`, and check `text` of the groups file against the
   unit's glyph text. Fail loudly on any miss. A verse piece on a line = the run of its words, plus its marker if it
   ends there (as the scan rectangles include the number).
3. Line box: top and bottom from the line layer rows, cut at the midpoint with the next line where the bands overlap
   (the bands are 1.24 pitch tall, `book.rs band_rows`). The scan's rectangles bound a line; `covers()` expects boxes
   that do not overlap (`QuranHighlights.kt:79-103`).
4. Headings: the union of one banner's `heading` drawings (cluster by vertical gap) = its frame, not the basmala line under it.
   The count must equal the page's `h` units (page 1 has two: surah 1 and 2).
5. Verse number boxes (markers) go in the file too. The review's number holes use scan constants today
   (`QuranScreen.kt:2693-2701`, `QuranNumberHalfHeight 0.0233`, width 0.059): they cannot be reused in another frame.
6. Output, per page, in the format `QuranHighlightRepository` already parses, plus `"number": [l,t,r,b]` on each verse:
   `quran/vector/highlights.json` and `quran/vector/headings.json`. Coordinates 0..1 of the page's raster.
   Write 4 decimals at most.
7. Cross-check against the scan file. For every page the set of `(surah, ayah)` keys must equal the scan's
   `highlights.json` set, and the number of rectangles of each verse should equal the scan's (a verse on 3 lines has
   3 pieces). Rows in the line order must agree. Any difference goes in a report for the owner, not fixed silently. This is the
   strongest check I can think of without looking at 603 pages, but a difference can also be a fault in the scan file.
   Doubt: basmala lines (ayah 0) are stamps, not words; I did not check how the scan file keys them. The cross-check will show it.

Confidence: high that the data exists; medium that the join and heading clustering work first time on all 603
(the 5 test pages first; p597 has 13 heading drawings and moves).

## 3. Drawing in the app (answer to question 1)

Recommendation: do not draw the paths every frame. Do what `QuranPageArt.Font` already does, with a third kind of art:

- A page is read and decoded once (about 160 to 330 KB of body, 1 MB of points), the `Path`s are built once, with their bounds computed.
- A bitmap of the page at the size it has on screen is drawn off the main thread (like `rasterize`,
  `QuranFontPageView.kt:123-133`). Page turns and the pager use it. 1080 px wide: 1080 x 1669 x 4 = 7.2 MB (estimate).
- When a zoom settles (up to 4x, `QuranScreen.kt:4851-4854`), the part in view is drawn again at screen size from the paths
  (like `render`, `:136-143`, after the 160 ms rest in `QuranFontCanvas :249-271`). One region bitmap, 1080 x 2000 x 4 = 8.6 MB.
- Swipe and pinch only move bitmaps (graphicsLayer: `QuranScreen.kt:5064-5069`), so they cost nothing per frame.
  For 150 to 400 ms after a big pinch the sharp part is not there yet; the page is then the fit bitmap stretched. This
  is how the font pages behave today and the owner has used it.

Why not per-frame drawing: 25,000 curves, 40 complex clips and 15 `saveLayer` passes a frame is a risk on the Pixel 6's GPU
(estimate; I did not measure; M1b never ran on a phone either). Bitmaps are certain. The drawing cost moves to a
background thread, once per page and once per zoom rest.

How to fit it in the code without new branches: add `QuranPageArt.Vector` next to `Font`. Give `Font` and `Vector`
one small interface (`rasterAt`, `anyRaster`, `rasterize(size)`, `render(region, size)`, `draw`). Change
`QuranFontCanvas` (`:222`) and `drawQuranArt` (`:196`) to take the interface. Then `QuranScreen.kt:5072-5083` keeps
two branches (`Scan`, drawn art) and no composable exists in one branch only. `artShown()` (`:4502`) and the `fontShown`
state (`:4500`) take the interface too. Rows (`showsRows :4571`, `QuranReflowView :4869`) stay for `Font` only.

Memory estimate (portrait, Pixel 6): 4 cached pages x (7.2 MB bitmap + 3 MB paths) = about 41 MB, plus one region 8.6
MB, plus shared drawings 1 MB. The scans use up to 32 MB (`QuranPageArtCache.kt:16`), the font pages up to 6
pages (`QuranFontPageView.kt:329`). So the same order. Cache 4 vector pages (the pager shows 3).
Draw each page under its own lock (the base raster and a zoom region can overlap in time; `Path` is not safe to change
while drawn; reading is, once the bounds are made).

Two risks I want measured before the integration, in a first spike (step 1):
- Time of the CPU raster: whole page at 1080 px, and a 4x region. My estimate is 40 to 150 ms; I have no phone
  number. If the 4x region takes over 300 ms, split it into 512 px tiles and draw the tiles that arrive.
- Landscape and tablets (`quranPageFillsWidth`, `QuranScreen.kt:4313`; page box 2400 x 3700 on a phone on its side):
  the base bitmap would be 35 MB a page (estimate). The font pages have the same cost today. Fix if the spike shows a problem:
  in fill-width mode draw only the visible rows (treat it as zoomed) and cap the base bitmap at 1440 px wide.

Confidence in the bitmap plan: high. In the numbers: low until the spike.

## 4. Reader in Kotlin and compression (answer to question 5)

- Pure Kotlin reader, no android imports, `quran/vector/Mvp2Reader.kt`: header, `varint`, `sv`, `div_round` as in
  FORMAT_MVP2.md, streams, ops. It returns int arrays. The Path builder is a second file (`Mvp2Page.kt`).
  M1b's `MvpFile.kt` is a good model for the structure (the check of every byte, throw on anything unknown), but the format differs:
  nothing of it is reusable line by line. `MvpPage.kt` shows the clip and the PLUS lessons.
- Header byte 5: 0 none, 1 `java.util.zip.Inflater`, 2 brotli. Unknown byte: throw (never guess).
- Recommendation: ship zlib first (+14 MB of 87 MB), no library. Then ask the owner for brotli: the pure-Java
  `org.brotli:dec` (Apache 2.0, about 100 KB; decoding 200 KB in a few ms, my estimate). Gain 14 MB a download. The reader follows
  the header byte, so a later change of coder is a pack rebuild plus a decoder for the new byte.
- The pack tool picks the compression when it writes the folder (the exporter's `file()` already takes it). A custom coder from the
  size work needs its own header byte and about 200 lines of Kotlin: not now.
- Tests need no brotli: the exporter writes zlib copies of the 5 test pages for the fixtures.

## 5. Scans or vectors (answer to question 3: the owner decides)

| Option | What the reader gets | Cost |
|---|---|---|
| A. Vector replaces the scans (my recommendation) | One pages pack of about 100 MB (zlib) or 87 MB (brotli) in place of 181 MB. The font book's way: `QuranMedia.pages = layout.vector ?: layout.book ?: layout.pages` (`QuranDownloads.kt:66`). | The scan path stays in code as the fallback for old layouts and for a page the pack lacks. No UI text, no choice screen. Nothing to translate. |
| B. Both, the reader chooses | Two packs, 281 MB if both. A choice in the settings and its text. | A setting, a second source of highlights per page in one screen, double the tests. More Arabic text to write and review. |
| C. Both, vector for the printed page and the font book only for large text rows | Keeps rows. | Three packs; the font book is uncommitted and not published (not in `packs.json`). |

Why A: the vector book is smaller, it is the owner's goal, and it is the printed edition redrawn. One pack is the least to break.
What A costs: large text («حجم الخط» rows, `QuranScreen.kt:589-596`, `4571`, `4859-4869`) works only on `Font` art. With vector art
the page stays as printed at any text size, as it does with scans today. `fontsHere` is false, so the size control hides.
If the owner wants rows kept, option C, or a later step: reflow the vector words (each word is a drawing with a box and an id) into rows. That is a
separate project. I did not estimate it.

## 6. Pack, delivery and tests on a phone (answer to question 4)

Name and files (mirroring the book, `QuranPackLayout.kt:17-31`, `quran_assets.py:88`):

- Pack `quran_vector`, kind `vector`, delivery `play`. Folder `quran/vector/`:
  `pages/page_NNN.mvp2` (603 files, named by the APP page number, so Kotlin never adds 1), `shared.mvps`,
  `highlights.json`, `headings.json`, `manifest.json` (sha256 of `shared.mvps` and of each page, the book build's id).
- The pages reference `shared.mvps` by index. A pack from one build must never mix with the shared file of another. The
  manifest and one pack make it atomic. The reader throws on an index out of range.
- `quran_assets.py`: add `--vector DIR` beside `--book` (`:565-583`, `:655-662`). It is a small edit of an existing script (about 60 lines
  and tests in `test_quran_assets.py`), not a new Python tool. `.mvp2` and `.mvps` are not in `COMPRESSED` (`:92`), so they are stored in the zip
  (already compressed). Pack check: 603 files with no gap, as `book_files` does. The new Kind `Vector` goes in `QuranPack.Kind`
  and in `parse` (`QuranPackLayout.kt:121-125`, the guard at `:152`); `QuranMedia.pages` as above. The Worker needs no change: its key pattern
  (`quran-cdn/index.js:12`) fits any pack name. A new Play module `quran-packs/quran_vector` is written by `layout`.
  Play: one pack of about 100 MB is under the 200 MB limit (`MAX_PACK_BYTES`) that makes Play ask on mobile data.
  Publishing (`publish`, `stage`, `bundleRelease`) needs the owner's OK. None of it is run in this plan.
- Where the highlights live: in the pack, not in the base assets. They match the pages and can change with them. They are
  read with `QuranAssets.resolve` like the book's layout. So `QuranHighlightRepository.load` (cached once, `:112-122`) must
  be asked again when the pages pack arrives: key it on `media.pagesReady` in `QuranScreen.kt:294,330-336`. For a page the vector places lack
  (the 5-page test pack), keep the scan's rectangles and the scan art. The rule: a page is vector exactly when
  the vector places have it. That makes art and rectangles agree page by page.
- Test on the Pixel 6 without publishing: a debug property like `-PquranFonts` (`app/build.gradle.kts:140-144`):
  `-PquranVector=<folder holding quran/vector>` adds the folder to the debug assets, `noCompress += "mvp2", "mvps"`
  (as `otf`, `:136`), and `QuranAssets` treats the pack as bundled (as `bookBundled`, `QuranAssets.kt:79`). No pack, no CDN, no
  upload. The 5 test pages and their `shared.mvps` first (about 0.7 MB); the full 87 MB later. Pixel 6 over wireless adb, `adb -s`,
  no emulator, JBR 21, `gradlew --stop` after.

## 7. Every place that reads a scan, a scan coordinate or the scan's shape

| Place | Where | What it needs from a vector page |
|---|---|---|
| Page art type | `QuranFontPageView.kt:88-157` (`QuranPageArt`, `width`, `height`) | A `Vector` kind with width 3304, height 5107 (page px). |
| Drawing the art | `QuranFontPageView.kt:196-207` (`drawQuranArt`), `222-294` (`QuranFontCanvas`) | Same API as `Font`: raster of a size, region render. Used also for the review's erased pieces (`QuranScreen.kt:5127-5146`). |
| Load and cache | `QuranPageArtCache.kt:20-41`; `QuranFontPageView.kt:300-344`; `QuranScreen.kt:4495,4521-4540,2182-2190` | Vector first, then font, then scan (as `loadQuranPageArt` does today); a cache of 4; the next review page read ahead. Key by the app asset path as now. |
| Page layout, fit, zoom, scroll | `QuranScreen.kt:4552-4666` (`fit`, `restRaise`, `boundedOffset`, `zoomTo`), `5052-5069` | None: all from `art.width`, `art.height`. The zoom is graphicsLayer, clamp 1x to 4x (`:4854`). |
| Landscape | `QuranScreen.kt:4313`, `5059-5060` | Fill width with box height = width x 5107/3304. Memory risk in section 3. |
| Touch to verse | `QuranScreen.kt:4751-4757` (`toScan`), `4806-4825` (`numberAt`, `targetAt`) | Rects in the art's 0..1 frame. `QuranHighlights.verseAt`, `lineAt`, `headingAt` (`QuranHighlights.kt:20-70`) work on any frame. Their constants are 0..1 of a scan (`TOUCH_SLOP 0.012`, `EDGE`, `SIDE_GAP`, `:104-110`): same in y (line = 0.059 of the height in both), x in page px is 1.8x larger. Keep as they are, then check by hand at 4 pages. |
| Verse highlight, recitation, search, hifz marks, press | `QuranScreen.kt:2640-2800`, overlay Canvas `5085-5178` | Only `QuranHighlights.rectangles`. Nothing else. |
| Headings | `QuranHighlights.kt:46-52` (`heading`, `headingsOn`, `headingAt`), `QuranScreen.kt:2644,2727,2799-2802,3031` | `headings.json` of the vector frame. |
| Review («المراجعة»): cover, number holes, eraser, due points | `QuranScreen.kt:2694-2703` (holes: scan constants `:239-242`), `4766-4785` (`erasedAt`), `5100-5162` (cover, uncover) | Number boxes from the data (`number`), not the constants. The eraser uses `lineAt` and `covers`: no change. The review waits for `fontShown` (`:4500`): the interface covers it. |
| Review pages (Hifz screens) | `HifzReview.kt:827,948`, `HifzSheets.kt:720,794,808,1003,1708-1734` | They only call `QuranVerseExcerpt`. See the next row. |
| Verse excerpts (crops) | `QuranExcerpt.kt:118-170` (`quranExcerpts`), `494-521` (`readBand`), `443` (`QuranScanAspect 1.448`), `LocalQuranHighlights :70`, `QuranScreen.kt:367` | `readBand` already calls `art.render(region, size)` for font pages (`:498-502`): the same call for vector. Rectangles from the vector places. The aspect for the room before the band is read: take it from the page (1.546), not the constant. A band is the full page width, with the frame ornaments, as a scan band has paper. |
| Passage lines | `QuranPassagePick.kt:37-52` | Only `rectangles(...).top`. Works. |
| Font page rows (large text) | `QuranFontPageView.kt:385+`, `QuranReflow.kt:197`, `QuranScreen.kt:4571,4859` | Not available on vector art. See section 5. |
| Downloads and status | `QuranDownloads.kt:66,80,83,330-368`, `QuranReciterSheet.kt:125,262`, `QuranScreen.kt:584,2891` | `pages` slot takes the vector pack. The texts and buttons exist (`quran_pages_*` tags). No new Arabic text. |
| Packs | `QuranPackLayout.kt:17-31,58-60,121-125,152`, `quran_assets.py`, `quran-cdn/` | New kind, new pack, `--vector`. Section 6. |
| Not scan users | `quran/audio/*` (`assetPath` there is an audio file), `QuranSearch.kt:197` (text positions), `AdhkarMushaf.kt` | None. |

Qur'an text rule: the vector pages are drawings; no Qur'an text is typeset, so `QuranMushafText` is untouched.
The page's accessibility label (`QuranScreen.kt:5071`) stays.

## 8. Tests (answer to question 7: a few)

1. JVM, pure: `Mvp2ReaderTest` reads the 5 test pages (zlib copies) and the shared file. It compares with a golden file the
   Rust tool writes (`vector_places_rs dump`): per page the number of drawings, ops, contours, pieces, per kind counts, and a 64-bit FNV hash of
   every decoded integer (points, places, matrices, ids, clip rectangles, moves). Equal means the Kotlin reader read what the Rust reader reads.
   It also checks that a flipped byte throws. Run: `gradlew :app:testDebugUnitTest --tests "...Mvp2ReaderTest"`.
2. One render check, Robolectric NATIVE graphics (the project has it; M1b did it, `M1B_VIEW.md` section 5.2): draw p311 and p597 at 1/4 size
   (826 x 1277) with the real renderer. Compare with the Rust record picture boxed 4 x 4 (a 150 KB PNG from the Rust tool).
   Pass rule as M1b: mean difference of 3 levels or less, no area of 65+ levels thicker than 2 px (edges only). p311 has clips, clears, markers, signs; p597
   has headings and moves. The same test fixes the phase rule (section 1, point 5) and tells if PLUS is needed.
3. One places test: parse the generated `highlights.json` / `headings.json` for the 5 pages: every verse of `catalog.versesOnPage(n)`
   has rectangles inside 0..1, and `headingsOn(n)` equals the book's `h` units. (The Rust tool already cross-checks all 603 against the scans at build time.)
4. On the phone, by eye and by log (owner tests himself for most things, so I only do the timing and 6 screenshots): p311 at fit and 4x, p597 headings,
   landscape, review erase, one verse tap, recitation highlight. Timing lines: read, inflate, parse, build paths, base raster, region render.
No wording pins, no pixel-exact test, no test of the zoom gesture.

## 9. Steps in order, files, risks, time

Time is one agent's working days, estimate. "First picture on the Pixel 6" is after step 3.

| # | Step | Files | Days |
|---|---|---|---|
| 0 | Owner decisions (section 10). | none | 0 |
| 1 | Spike: Kotlin reader + Path builder + renderer, the 5 pages in the debug build behind `-PquranVector`, timing log, a throw-away screen or the Vector art directly in the Quran tab. Gate: base raster, 4x region times, memory; render check p311. | new `quran/vector/Mvp2Reader.kt`, `Mvp2Page.kt`, `Mvp2Render.kt`; `app/build.gradle.kts`; tests | 3 |
| 2 | Rust places tool + dump + zlib copies + reference PNG. Run on the 5 pages. Report of the cross-check. | new crate `vector_places_rs` | 2 |
| 3 | App integration: `Vector` art and interface, cache, loader order, highlights per page from the pack and reload on pack arrival, number holes from data, excerpt aspect, `QuranMedia.pages`, `Kind.Vector`. | `QuranFontPageView.kt`, `QuranPageArtCache.kt`, `QuranScreen.kt`, `QuranHighlights.kt`, `QuranExcerpt.kt`, `QuranDownloads.kt`, `QuranPackLayout.kt`, `QuranAssets.kt` | 4 |
| 4 | Pixel 6: all the walks of section 8.4, tuning (tiles, caps, landscape). | the same | 2 |
| 5 | Pack: `quran_assets.py layout --vector`, its tests, the 603-page folder from `vbook_1203/out_c0.05` once the other agent has finished and the owner has seen the report, full cross-check of the places. | `scripts/quran_assets.py`, `test_quran_assets.py` | 1.5 |
| 6 | Full book on the Pixel 6 (debug property, 100 MB APK), 20 pages across the book. | none | 1 |
| 7 | Release: layout, `stage`, `publish`, Play bundle. Owner's OK first. Brotli only if the owner says yes. | scripts, `quran-packs/quran_vector` | 1 |

Total: about 13 working days, 2 steps (1 and 2) in parallel gives about 11. A first page on the phone in 3 to 4 days.
Doubt in the estimate: the renderer's fidelity (the clip and clear edges, the half-pixel phase) can cost 2 more days;
a slow region render can cost 2 more (tiles).

Risks, most likely first:
1. Fidelity of the Canvas drawing against the chain's 2 x 2 sampling. Edges differ by anti-aliasing (M1b saw
   the same: only edges). The clip rectangles and clears sit on raster pixels, and at 0.16 pixel per raster pixel (fit) they fall inside one pixel: a faint line
   at some line ends, as M1b saw under the cartouches. The 4x view is where they would show.
2. Region render time on the Pixel 6 (unknown).
3. The word-to-verse join, headings, and basmala keys on some of 603 pages (cross-check catches it, but fixes may need the book's data).
4. Landscape memory.
5. The other agent redraws pages while I build: the pack is content-addressed and tied to one build by the manifest; a later page fix means a new pack.
6. The review screens depend on `fontShown`; a vector page that is slow to draw delays covers (the interface keeps the wait).
7. Uncommitted work in `QuranScreen.kt` and others (rows, review, large text): my changes touch the same files. Work on the codex checkout, small commits of my own parts only if the owner asks.

## 10. Decisions the owner must make

1. Scans or vectors: A (replace, my recommendation, about 70 % sure it is right for the owner), B (both with a choice), C (vector + font book for rows).
2. Large text rows: accept losing them with the vector pack (A), or keep the font book (C), or plan a word reflow later.
3. Brotli: ship zlib now (+14 MB); ask later for the 100 KB pure-Java brotli decoder. My recommendation: zlib now.
4. The first test on the Pixel 6 with the 5 pages only, in a debug build: needs nothing published. OK to start step 1?
5. Publishing the pack to Play and the CDN (step 7): later, after he has seen the full book on a phone.
