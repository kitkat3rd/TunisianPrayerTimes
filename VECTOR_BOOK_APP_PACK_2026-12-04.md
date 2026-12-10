# The vector book, the only mushaf: its pack, the CDN and the app (4 Dec 2026)

Plan: `VECTOR_BOOK_APP_PLAN_2026-12-03.md`, step 5 (the pack, its tests, the app's support, and, with your OK of 4 Dec,
"you can use it to publish", the upload of its archive). Then your words of the evening: "there should be one way from
now on, and we should remove the scanned version from cloudflare as well". Book: MVP3 version 5, the folder
`D:\MushafVectorBook\app_vector\whole_book_assets`. Nothing is committed.

## Answer first

- **One way.** The app draws the mushaf only from the vector book. The page scans, the book set in the print's own type
  (its fonts and layouts), that book's rows, and the two build flags that put a book into a debug build
  (`-PquranFonts`, `-PquranVector`) are gone from the code. The checkout's layout names one pages pack, `quran_vector`.
  So every build, `install-oneplus.bat` included, gets the vector book from the CDN (or from Google Play) the first
  time the Quran tab needs it, and deletes the old scans folder.
- **The scans are off the CDN.** I deleted `v1/packs/quran_pages-30d05c055b21.zip` (184,739,154 bytes) at 19:07:59.
  The Worker now answers 404 for it, and still serves the vector pack (200, 33,737,260 bytes). No release used it:
  v2.143 (7 Sep) has no packs at all; the packs came on 3 Oct, in 2.144, which is not released. A copy of the
  deleted archive stays on the PC (see "Not done").
- **The pack tool** makes only the vector book: `layout --vector` and `vector-pack --vector`. A layout that still holds
  a scans pack or a font-book pack gives it up to the vector book.
- **On the Redmi, this build (clean debug build, 19:21 to 19:25):** installed over the earlier one, it deleted an old
  scans folder I had put back in its place, as it will on your phones. With its data cleared, like a new install, it
  started the download itself when the Quran tab opened: 33.7 MB from the CDN in 6.0 s. Then the page, a verse tap,
  the mistake sheet's band and the sizes 114% and 140% all came from the vector book.
- **Earlier today (step 5, on the Redmi):** with the scans pack installed, the app downloaded the vector pack in under
  6 s (33.7 MB), removed the scans pack (146,812 KiB, about 150 MB, freed) and drew the first pages in 0.2 to 0.3 s.
  A long press marked the right verse.
- **Not done:** the Play bundle and its upload (yours), and the scan files still on the PC (550 MB; I delete them only
  with your OK).

## On the phone (Redmi 12)

### Step 5: the download, the scans pack installed (18:24 to 18:32)

A release-like build (R8, profileable) whose layout named the vector pack, installed over a build that had the scans.

| What | Result |
|---|---|
| Download | Worker `QuranPackDownloadWorker` in the foreground at 18:31:31.392, done at 18:31:37.097: 5.7 s for 33.7 MB |
| Space | used on the phone's storage (`df`, 1 KiB blocks): 66,337,904 after the install, 66,191,092 after the download: 146,812 KiB freed (the scans pack went, the vector pack came) |
| First pages | shared file read in 751 ms (1,879 drawings); page 1 read in 32 ms, drawn 1080 x 1669 in 292 ms; page 2 in 19 ms and 208 ms |
| Verse press | the right verse marked |

Evidence: `D:\MushafVectorBook\app_vector\pack_1204\device\` (`df_*.txt`, `logcat_download.txt`, `dl_01_quran_tab.png`,
`dl_02_after.png`, `dl_03_verse_press.png`).

### One way: this build, an update and a new install (19:21 to 19:25)

The clean debug build of the checkout (not release-like, so its times are slower than step 5's), installed with
`adb install -r`.

| What | Result |
|---|---|
| Update | Before the first start I put an old scans folder back where the earlier builds kept it (`quran_pages-30d05c055b21/`, and its `.part` download). When the Quran tab opened, both were gone; `quran_vector-5260659c30f6` stayed. Your phones' scans folders go the same way |
| New install | App data cleared (`pm clear`), first-run screens passed (location allowed as before, no automatic silencing, statistics left off). The Quran tab started the download by itself ("downloading the pages, 0%, 34 MB", with a cancel button); the download worker started at 19:23:32.284 and ended at 19:23:38.266: 6.0 s for 33.7 MB from the CDN |
| On the phone | one folder, `quran_vector-5260659c30f6`: 34,711 KiB, 603 page files |
| First pages | shared file read in 2,974 ms (debug build; 751 ms in step 5's release-like build); page 1 read in 182 ms and drawn 1080 x 1669 in 333 ms; page 2 in 118 ms and 254 ms |
| Verse tap | al-Fatiha verse 5 marked exactly, its card opened |
| Mistake sheet | its band ("top of page 2") is drawn from the vector page, sharp, the verse marked. Closed without saving |
| Sizes | 114%: the page without its frame, text edge to edge (drawn in 303 ms); 140%: rows, words moved to the next line, none cut (rows of a page made in 25 to 85 ms); back to 100% |

Evidence: the same folder, `oneway_df_*.txt`, `oneway_logcat.txt`, `ow_04_page.png` (after the update),
`ow_09_quran_tab.png` (the download starting), `ow_10_after_download.png`, `ow_11_verse_tap.png`, `ow_12_mistake.png`,
`ow_14_size_114.png`, `ow_15_size_140.png`, `ow_16_back_100.png`. The screen timeout I raised for the test is back at
30 s.

## What changed (in the codex checkout, not committed)

| Where | What it does |
|---|---|
| `scripts/quran_assets.py` | `layout` needs `--vector` (the folder holding `quran/vector`); `--book` is gone. `vector-pack --vector DIR` builds the vector book's pack alone, keeps every other pack, and takes the place of a scans or font-book pack (`RETIRED_PAGE_KINDS`). An unchanged book keeps its archive, so its CDN key. The checks on the book are those of step 5 (pages from `page_001.mvp3` with no gap, each page placed once, the 114 headings once, as many pages as `pages.json`) |
| `scripts/test_quran_assets.py` | 44 tests; the font-book tests went with `--book` |
| `assets/quran/pages/pages.json` | 603 pages, the Quran alone (your rule of 6 Nov). The page keys stay `quran/pages/page_NNN.webp` (see "Decisions") |
| `assets/quran/packs.json`, `quran-assets/manifest.tsv` | one pages pack, `quran_vector` (606 files, archive `quran_vector-5260659c30f6.zip`), written by `vector-pack` at 18:43:47; `quran_pages` is gone |
| `quran-packs/quran_vector/` (new), `quran-packs/quran_pages/build.gradle.kts` (deleted) | the Play module of the vector pack; the scans module is gone (its staged files are still on disk, ignored by git) |
| `quran/assets/QuranPackLayout.kt` | pack kinds: vector, audio, tafsir (pages and book are gone); `layout.vector` |
| `ui/QuranDownloads.kt` | the reader's pages pack is the vector pack, nothing else; no "book in the build" case |
| `quran/assets/QuranAssets.kt` | `bookBundled` and `vectorBundled` removed |
| `app/build.gradle.kts` | `-PquranFonts`, `-PquranVector` and the `otf` storage rule removed |
| `quran/QuranPrintFont.kt` | deleted (425 lines): the font book's reader |
| `ui/QuranFontPageView.kt` | one kind of page art, the vector page (`QuranPageArt.Vector`); the scan and font-book art and their loaders are gone |
| `ui/QuranPageArtCache.kt` | loads vector pages only; `QuranTestPages`, a seam where tests put pages held in memory |
| `ui/QuranScreen.kt` | text sizes and rows come from the vector book only; the font-book cases and two checks that are now always true are gone |
| `ui/QuranExcerpt.kt` | the hifz card's band is drawn from the vector page, not cut from a scan |
| `quran/QuranReflow.kt`, `ui/QuranVectorPages.kt` | `QuranUnitKind` moved into `QuranReflow.kt`; the font-book reading removed |
| `build-logic/.../VerifyQuranPacks.java` | the vector book's files count as media: a release build fails if they are in the base app |
| Docs | `scripts/README.md`, `quran-cdn/README.md`, `docs/adding-a-quran-reciter.md`: one pages pack, the vector book |
| Tests (app) | Ported to vector pages held in memory: `QuranReflowReviewTest`, `QuranReflowViewTest`, `QuranPageOverlayScrollTest`, `QuranExcerptPreviewTest`. The vector kind: `QuranPackLayoutTest`, `QuranDownloadsTest`, `QuranPackInstallerTest`. New: `QuranRowsFixture` with `test/resources/quran-rows/page_603.tsv` (3,185 bytes: page 603's rows as the vector book makes them, surahs 112 to 114 with 4, 5 and 6 verse marks), and `VectorRowsFixtureTest`, which checks that file against the book on this PC. Deleted: `QuranFontPageTest`, `QuranLayoutDecoderTest`, `QuranQbp1` and the font fixture (13 files, 248,095 bytes) |

Outside the checkout: `D:\MushafVectorBook\tools\pack_serve_rs` (a small Rust server that answers as the Worker does,
used before the token worked) and `D:\MushafVectorBook\app_vector\pack_1204\` (the scratch layout, the archive, the
phone's logs and pictures).

## Checks

- Pack tool: 44 tests pass (`python -m unittest scripts/test_quran_assets.py`).
- App: the Quran and hifz unit tests (`com.tunisianprayertimes.quran.*`, `ui.Quran*`, `ui.HifzNotebookSearchTest`),
  492 tests. 491 passed at once, `VectorRowsFixtureTest` among them (the fixture is the page the book makes). The one
  failure, in `QuranExcerptPreviewTest`, read the band's own 1 px frame (#E8DFD0, the card border): its probe of an
  earlier verse sat at 97% of the line's height, and the band ends with its last line. Not an app fault; the probe now
  reads the paper above and below the ink (a mark tints the whole line, and draws its underline only with the tint).
  The class passes 3 of 3.
- Debug build after a clean (`:app:clean :app:assembleDebug`, 19:19 to 19:20): `check-dex-lost-params.py` finds 0 lost
  reads. Two methods are past 256 registers: the reader (301) and its lambda (438).
- The CDN, step 5: the key gave 404 before the upload, then the whole archive (200, same sha256) and a byte range (206).
- The CDN, one way: before the delete, the bucket held one scans archive, `quran_pages-30d05c055b21.zip`, 184,739,154
  bytes, the same size and sha256 prefix as the copy in `android-app/quran-assets/build`. After it: no key under
  `v1/packs/quran_pages`, the Worker 404 for it, and 200 for `quran_vector-5260659c30f6.zip`.

## Decisions I made

1. **603 pages, no appendix.** Your rule of 6 Nov is "remove the appendix, keep only the quran". `pages.json` had 621
   pages (the 603 and 18 appendix pages) since 9 Nov, when the 603-page scans archive could not be published. The
   vector book has the 603 pages, and `pages.json` now lists them.
2. **The page keys keep their names** (`quran/pages/page_NNN.webp`). The reader, the hifz points, the reading places and
   the caches use them as names; the vector reader maps each one to its `quran/vector/pages/page_NNN.mvp3`. Renaming
   them would change stored names for nothing the reader shows.
3. **The verse map in the base app stays** (`assets/quran/highlights.json`, 711 KB, and `headings.json`, 7 KB, in the
   scans' frame). Before the vector pack arrives, the app still knows from them which page holds each verse and heading;
   once the pack is there, its own places are used.
4. **No manifest file in the pack.** One pack holds the shared file and every page, and the app installs a pack whole
   (it checks the archive's sha256, unpacks to a new folder and renames it at the end), so pages of two builds cannot
   mix.
5. **Tests use pages held in memory.** The ported tests drew PNG scans or the font book. They now put small vector pages
   into `QuranTestPages`; the rows tests read page 603's rows from a small file instead of the font fixture.
6. **Left as they are:** the release checks that keep media out of the base app still name scans, fonts and `.db`
   files (`VerifyQuranPacks.java`, `release.sh`, `.gitignore`). They guard; they do not make scans.

## Not done, and why

1. **Google Play:** the Play module `quran-packs/quran_vector` is ready. The bundle and its upload are yours.
2. **Scan files on the PC** (550 MB; deleting needs your OK):
   - `android-app/quran-assets/build/quran_pages-30d05c055b21.zip`, 184,739,154 bytes: the archive that was on the CDN.
   - `android-app/quran-assets/build/quran_pages-d5487aab36c9.zip`, 180,887,188 bytes: the 603-page scans archive of
     6 Nov; it is not on the CDN.
   - `android-app/quran-packs/quran_pages/src`, 184,660,952 bytes: the 621 staged scans.
