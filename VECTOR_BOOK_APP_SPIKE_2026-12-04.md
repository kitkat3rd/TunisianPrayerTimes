# The vector book in the app: first test on a phone (4 Dec 2026, 14:57)

Plan: `VECTOR_BOOK_APP_PLAN_2026-12-03.md`, step 1 (the spike). Book: MVP3 version 5, 33.47 MB
(`D:\MushafVectorBook\size_work\vexport_1203\mvp3_1203\book\out_book_T3_v5`). Phone: Redmi 12 (test phone). Nothing
is committed and nothing is published.

## Answer first

- The 5 test pages (printed 4, 107, 311, 501, 597) are drawn from the vector book in the Quran tab. The whole page and
  the 4x zoom are sharp and match the PC drawing. These pages use no scan.
- A page's file (47.7 to 53.5 KB) is read in 19 to 41 ms, and the page is drawn in 0.23 to 0.34 s.
- On a 4x zoom, the part in view is drawn again in 0.05 to 0.12 s, after the 160 ms rest the app waits for.
- The first page after the app starts waits about 0.8 s more: the app reads the shared file (2.3 MB, 1,879 drawings).
- Memory: 5 vector pages with a zoom each: 355.7 MB. 5 scan pages, same build and phone: 294.1 MB. About 62 MB more.
- Phone on its side: the page bitmap is 2252 x 3481 (31.4 MB), drawn in 0.6 s.

## What I built (in the codex checkout, not committed)

| File | What it does |
|---|---|
| `android-app/app/src/main/java/com/tunisianprayertimes/quran/vector/` (5 files, about 1,900 lines) | Reads MVP3 v5 (range coder, geometry, ops) and draws a page with android.graphics |
| `android-app/app/src/main/java/com/tunisianprayertimes/ui/QuranVectorPages.kt` | Finds `quran/vector/shared.mv3s` and `pages/page_NNN.mvp3`, reads them, keeps the last 6 pages |
| `QuranFontPageView.kt` | `QuranPageArt.Vector` beside `Font`, both under `Drawn`: a bitmap of the page's size on screen, the part in view drawn again on a zoom |
| `QuranPageArtCache.kt` | A page is drawn from its vector file first, else the book's type, else the scan |
| `QuranScreen.kt` | The page view takes `Drawn` (font or vector) where it took the font page |
| `app/build.gradle.kts` | `-PquranVector=<folder>` puts a folder of vector files in the debug build only |
| `app/src/test/.../quran/vector/` (3 tests) | Reader byte for byte against the PC; page drawing against the PC drawing |

Test assets: `D:\MushafVectorBook\app_vector\debug_assets\quran\vector\` (shared file + the 5 pages).

## Numbers on the Redmi 12

Build: a copy of the debug build that is not debuggable, with R8 (release-like). Compiled ahead of time
(`cmd package compile -m speed`). Memory: `dumpsys meminfo`, TOTAL PSS, in MB of 10^6 bytes.

| Printed page | File (bytes) | Read (ms) | Page drawn 1080 x 1669 (ms) | 4x part drawn 1080 x 2312 (ms) | Memory after (MB) |
|---|---|---|---|---|---|
| 597 (app start) | 47,711 | 41 | 335 | - | 186.8 |
| 311 | 51,318 | 37 | 233 | 50 | 275.4 |
| 4 | 53,455 | 19 | 320 | 118 | 335.0 |
| 107 | 52,937 | 19 | 247 | 56 | 342.8 |
| 501 | 51,225 | 25 | 269 | 111 | 355.7 |

- App start (`am start -W`, Quran tab): 920 ms. Shared file read: 809 ms.
- Just after install (no ahead-of-time code): app start 1,354 ms, shared file 1,052 ms, pages the same as above
  (drawn 245 to 335 ms, 4x 54 to 168 ms). The drawing is Skia's native work, so compiling the Kotlin does not change it.
- Scan pages for comparison (same build, app started on page 501): pages 10, 50, 200, 400, 550, each zoomed:
  247.8, 293.2, 296.1, 294.2, 294.1 MB. The scans stop growing at about 294 MB (their cache is 32 MB).
- Bitmaps: a page 7.2 MB, a 4x part 10.0 MB, a page on its side 31.4 MB.

## Pictures

All under `D:\MushafVectorBook\app_vector\device\`:

- `redmi_5pages_page.png`: the 5 pages whole. `redmi_5pages_zoom.png`: the 5 pages at 4x.
- Phone on its side: `redmi_r8_run2_speed\land_page.png`, `land_scrolled.png`.
- Header band at 4x on the phone: `redmi_r8_header\p501_header_zoom_crop2x.png`. The same band on the PC:
  `redmi_r8_header\p311_pc_ref_header_crop5x.png`. They match (the thin grey line under the band's bar is in both).
- Each page alone: `redmi_r8_run1\pNNN_page.png`, `pNNN_zoom.png`.

## Fixed during the test

1. A page was drawn twice when it first showed: two views of one page asked for its bitmap at the same time, and the
   second waited for the first and drew it again (470 to 665 ms). Now the second view takes the first's bitmap.
   Checked on the Redmi: one "page drawn" line a page.
2. The timing log wrote "1,31" (the phone's language). It writes "1.31" now.

After the fixes the 3 vector tests (4 checks) pass again on the PC.

## Not done yet, and known limits

1. Verse places are still the scan's. A verse highlight, a verse tap and the review's number holes use rectangles
   made for the scan, so on a vector page they are a little off. Seen: the surah heading highlight on page 597.
   Plan step 2 (the places tool) and step 3 fix this. Until then the vector pages are only in a debug build.
2. Large text rows (the text size control) work with the font book only, not with the vector pages (plan decision 2).
3. The first page after the app starts waits 0.8 s for the shared file. Fix: read it in the background when the Quran
   tab opens, before a page asks for it.
4. Memory is about 62 MB above the scans after 5 pages. The cache keeps 6 vector pages; the plan said 4. Fix in step 3,
   then measure 20 pages of the whole book (step 6).
5. Where two drawn pieces meet inside one screen pixel, Android can leave a faint light line. The PC render test at 1/4
   size showed it under the header and at the left border's dots. On the Redmi I did not see it, at 1x or at 4x.
6. On its side I measured the whole page only. The pinch tool turned the phone upright again, so there is no zoom
   time on its side.
7. The Pixel 6 was not used: it is locked with a PIN. The Redmi 12 was used (owner's OK).

## The Redmi now

It keeps the release-like build with the 5 vector pages. To look at them: Quran tab, search, type the page number
(4, 107, 311, 501 or 597), tap the page result. The other pages show the scans. Auto-rotate is on, as before.

## Next

- Plan step 2: the places tool (Rust): verse rectangles, headings and number holes from the vector book, run on the
  5 pages, with the cross-check against the scan's file.
- Or first: the whole book (603 pages, 33.5 MB) in the debug build on the Redmi, to look at every page on a phone. The
  verse rectangles would still be off.
