# How the app's mushaf is made: from your photos to the phone

Written on 5 Dec 2026. I checked each folder, program and number in it on this PC that day. In this document, "you"
is the owner of the printed mushaf, and "I" is Claude, the AI assistant that runs the build.

## In short

The Qur'an pages in the app come from your photos of your printed mushaf, the 2017 printing in the Qaloun reading.
There is one photo for each of the 603 printed pages with Qur'an text (pages 2 to 604). An image model redraws the
words of each photo as clean, flat ink. Programs trace these drawings into smooth outlines and give each part its
colour by the book's rules. Then they put the words, the frame, the headings and the signs together into pages. Checks
and reviews compare every page with its photo. I fix each fault at the step where it starts.

The app does not get pictures of the pages. It gets each page as outlines, so the page stays sharp at every size. The
whole book is 34 MB. The app downloads it once and draws each page on the phone.

You decide at fixed points. You take the photos and set the rules. You answer the questions that come with pictures.
You set the size limit, and you allow each publication.

## The steps at a glance

1. You photograph each printed page.
2. A program cuts each photo into its 15 lines and each line into words. It checks the words against the book's text.
3. An image model redraws a few words at a time as clean ink.
4. A program traces each drawing into outlines and gives each part its colour.
5. A program puts the page together: the words on their lines, the frame, the headings, the signs and the margin.
6. Checks and reviews compare each page with its photo. I fix each fault, and the page is built again.
7. A program writes each finished page into a file of outlines.
8. A program puts each mark back into its own word, for the app's large text sizes.
9. A program makes the book small.
10. A program finds where each verse is on its page.
11. The pack tool packs the book and puts it on the project's server.
12. The app downloads the book and draws the pages.
13. Not done yet: the release on Google Play.

Steps 2 to 6 work on a group of pages at a time, and they run again for a page after each fix. The pages were built
and reviewed this way between 14 Nov and 3 Dec 2026. Steps 7 to 11 work on the whole book at once. Step 7 last ran on
3 Dec. Steps 8 to 11 last ran on 5 Dec, after your report about page 503.

## Words used here

- **The book's text**: the words of each printed line, in order, as data (77,425 words on 603 pages). The build uses
  it to check the words, to set the colours and to find the verses.
- **Clean drawing**: the image model's answer. It shows the same words at the same size, in flat ink on white.
- **Outline**: a shape stored as curves, not as pixels. An outline stays sharp at every size.
- **Master**: a shape that is drawn once and used again wherever it appears, for example the page frame or a
  verse-end ring.
- **Page picture**: a picture of a built page, for the checks and the book viewer. The app does not use it.
- **Build folder**: a folder that holds the files of a group of pages while they are built. There are 15 build
  folders.
- **Check**: a test that a program runs. **Review**: a look by a person or by an AI model.
- **Hand fix**: a fix for one word, one line or one page, and not a change to a rule for the whole book. See
  [Hand fixes](#hand-fixes).

## Where the files are

Since 6 Dec 2026, all that the book needs is in one folder on D:, `D:\MushafVectorBook\`. Its file `README.md` says
what each folder holds and how to redraw the book. The old paths are links to the new places, so the scripts and the
records that name them still work.

- `D:\MushafVectorBook\mushaf-vector-poc-backup-2026-11-12\review\2026-11-14-pilot\`: the build folders, the book
  viewer and the build records. Its file `book_source_map.json` says which build folder holds each page. The old path
  in this repository, `mushaf-vector-poc-backup-2026-11-12\`, leads to the folder on D:.
- The `book\` folder in it holds what all pages share: the masters, the lists for the colour rules, and the drawing
  settings. Below, a path that starts with `book\` is in this folder.
- `mushaf-vector-poc-backup-2026-11-12\src\dev\`: the Python programs of steps 2 to 6. Below, a path that starts with
  `src\dev\` is in this folder.
- `D:\MushafVectorBook\mushaf-typeset\`: the book's text. The path `work\mushaf-typeset\` in this repository leads
  there.
- `D:\MushafVectorBook\photos\`: copies of your photos.
- `D:\MushafVectorBook\tools\`: the Rust programs, one folder for each.
- `D:\MushafVectorBook\`: also the paid drawings, the files of steps 7 to 11, and their reports.
- `android-app\`: the app. `scripts\quran_assets.py`: the pack tool.

## Each step

### 1. The photos

You photographed all 603 pages on 31 Oct 2026, between 08:42 and 11:12. The photos came from your phone through adb
(Android's tool for a link from a computer to a phone), at full size. A photo map says which photo shows which page,
how far to turn it, and how sharp it is. When a photo is not sharp enough, or a doubt stays, I ask you for a new photo
of the page or of a few words. Only your photos count as
evidence. The old scans of the book come from an earlier printing and are heavily processed, so the build never uses
them.

- In: your printed mushaf.
- Out: 603 photos, one for each page, in `C:\Users\barou\Downloads\quran-originals-2026-10-31b\`. The build reads
  them there. A copy is in `D:\MushafVectorBook\photos\` (since 5 Dec). New photos of whole pages go to
  `book\photo_retakes\` (for example, page 173 on 2 Dec).
- Program: the scripts in `book\photo_map\scripts\` made the photo map `book\photo_map\pages_all.json` on 15 Nov. The
  method is in `book\photo_map\REPORT.md`.
- Checks: each page is in exactly one photo. The page number is read from the oval at the bottom of the page.
- Your part: the photos, and a new photo when I ask for one.

### 2. Lines and words

A program finds the page's frame in the photo and cuts out the 15 lines. It straightens each line, because the paper
bends. Then it splits each line into words and verse-end markers, with the book's text as its guide. It puts a few
neighbouring words of a line, usually two or three, into one request for the image model. Near the spine, the paper
curves into the binding, so the words there look narrower in the photo. A second program measures this squeeze, and
step 5 stretches the words back.

Before any paid request, a check compares the words and the verse-end markers of each line with the book's text. A
page that differs stops here.

- In: the photo and the book's text (`work\mushaf-typeset\book_build\book_2017\pages\`, one file for each page; the
  build reads its copy in `book\book_2017_pages_copy\`).
- Out: the straight lines, the place of each word, and the image model's inputs (`model\in\` in the page's build
  folder).
- Programs: `src\dev\page_prep.py` (commands `setup`, `cut`, `prepare`, `split`, `groups`, `inputs` and `sheet`) and
  `src\dev\page_spine.py`. `src\dev\book_batch.sh` runs them in order for a group of pages.
- Checks: `src\dev\book_tools.py precheck` (the words and the markers of each line).
- Your part: your rule of 29 Nov: the text must match the print.

### 3. The image model redraws the words

The image model gets the photo of a few words and a fixed instruction text. The text asks for the same strokes in the
same places, without the paper, the shadows and the blur. It names the book's four inks: black, red, light grey, and
pale pink inside a thin dark border. The model answers with a clean drawing of the same size. The surah headings, the
page headers and the reading notes in the margin are drawn the same way.

Until 16 Nov, the program used OpenAI's image API (the model gpt-image-2.6-sunburst). Then the API credit ran out.
Since then, the program uses the image tool of Codex, signed in with your ChatGPT account.

The drawings cost money. The build keeps each drawing and never asks for it again.

Your blind review of 14 Nov led to this method. In that review, the image model's drawing looked the same as the print
for 21 of 30 words. A tracing made straight from the photo did so for 8 of 30.

- In: the inputs of step 2 and the instruction text `book\img_prompt_few_v8.md`.
- Out: one clean drawing for each request (`model\out\` in the page's build folder).
- Program: `src\dev\img_call.py` (the `calls` stage of `book_batch.sh`).
- Folder: the drawings stay in `model\` of the page's build folder (on D: since 6 Dec). Since 5 Dec, each of the 15
  build folders has a second copy in `D:\MushafVectorBook\paid_drawings\` (one folder for each build folder), on the
  same disk. It holds `model\` whole (`in`, `out` with the usage records, and `out_before_repair`), `frame_out` (the
  drawings of the page headers and the surah headings) and `frame_out_before_repair`. A check found no file left to
  copy (`D:\MushafVectorBook\removed_1205\paid_sync_ok.txt`). The second copy does not follow new drawings by itself:
  after new drawings, run `D:\MushafVectorBook\removed_1205\scripts\paid_sync_1205.ps1 -Log LOGFILE` again. It
  copies only the new and changed files, and it never deletes a file on D:. There is no copy on another disk: this was
  your choice on 5 Dec.
- Checks: a likeness check of each drawing against its input. The checks of steps 5 and 6 come after.
- Your part: the method, and the spending.

### 4. Outlines and colours

A program traces each clean drawing into outlines. The curves stay within a quarter of a pixel of the drawing. Then
the colour rules give each letter and mark its colour: black, red, grey or pale pink. The rules come from your rules
document and from the book's text. A colour that the rules do not explain must have proof in your photo. The letter
dots and the small marks get their final shape and place in this step.

- In: the clean drawings, the book's text, and your rules (`MUSHAF_BOOK_RULES_2026-11-13.md`, at the top of this
  repository).
- Out: each word as coloured outlines, in the page's build folder.
- Programs: the `words` stage of `book_batch.sh` (the `src\dev\pilot_*.py` programs: the tracing, the grey parts, the
  dots) and the colour rules (`src\dev\page_witness.py`).
- Checks: the colour checks of steps 5 and 6.
- Your part: the rules. When the print and a colour rule do not agree, you decide.

### 5. The page put together

A program puts the words on their 15 lines, in straight rows, and stretches back the words that the spine squeezed.
Where the squeeze is too strong, the word takes its shape from the same word drawn on a flat part of a page. Then the
program adds what all pages share, from masters: the frame, the page header, the surah heading and the basmala, the
verse-end rings with their numbers, and the signs in the lines. It also draws the outer margin: the hizb signs, the
sajda signs and the reading notes. The result is the page, and a page picture for the checks.

Since 28 Nov, one Rust program, `redraw.exe`, runs the colour rules of step 4 and all of step 5 in order. It also fits
single words again after a fix. It calls the Rust versions of the Python programs. The Python versions stay as the
reference.

- In: the words of step 4; the masters (`book\heading\`, `book\signs\masters\`); the table of the 418 hizb signs
  (`book\hizb_signs_418.csv`); the reading notes of the outer margin (`margins\notes\` in the `2026-11-14-pilot`
  folder: one `note_pNNN.json` for each page with a note, and their drawings); and the drawing settings that you
  accepted (`book\options.env`).
- Out: the page and its page picture, in the page's build folder.
- Program: `redraw.exe` (`D:\MushafVectorBook\tools\redraw_rs`; commands `round`, `refit`, `again` and `viewer`). It
  calls the other Rust programs in `D:\MushafVectorBook\tools\`, for example `page_assemble_rs` (the lines) and
  `page_furniture_rs` (the whole page).
- Checks: each line against the book's text, and seven book checks (`D:\MushafVectorBook\tools\book_checks_rs`):
  - every sukun has the book's ring form;
  - no letter dot is round where the print has a diamond;
  - no ink in the photo is left without a word;
  - each sign drawn from a master is whole;
  - each madd mark is of the right kind (single or double);
  - no paper gap is left where grey ink meets black or red ink;
  - the dark border of each pale letter has the right width.
- Your part: the drawing settings. Each one came after your OK: straight lines, the margin on the spine side, flat
  copies for squeezed words, signs from masters, and the outer margin.

### 6. Checks, reviews and fixes

Every page goes through the checks of step 5. Then AI reviewers compare each page with its photo at 4 times the size,
line by line. The reviewers are OpenAI models that run through Codex (gpt-6.2-sol), eight at a time. Each review also
gets a few faults that were put in on purpose. The share of these faults that a reviewer finds shows how much it
misses. I look at each finding at 8 times the size. Then I decide: a real fault, not a fault, or a question for you.

I fix each fault at the step where it starts: a rule, a master, a word traced again, or a word asked from the image
model again. Then the page is built again from that step, and the checks run again. A fix for one word, one line or
one page is a hand fix. The section [Hand fixes](#hand-fixes) gives their kinds, records and before copies.

The book viewer shows all 603 pages, and it is made again after every rebuild. You see each open question with
pictures: your photo beside the drawing, with the choices. Your answer wins over every reviewer and every check.

- In: the page pictures and the photos.
- Out: the fixes and the rebuilt pages.
- Viewer: `BOOK_VIEWER.html` in the `2026-11-14-pilot` folder. While the local viewer runs, it opens at
  http://localhost:8767/review/2026-11-14-pilot/BOOK_VIEWER.html.
- Records: `BOOK_BUILD_PLAN.md` (the plan and the full log) and the status pages, for example
  `BOOK_STATUS_2026-12-01.md`, in the same folder.
- Your part: your answers, your reports, and your final look.

### 7. Each page written as outlines

The app needs the pages as outlines: pictures would be large, and they blur when you enlarge them. So a recording copy
of the program that puts the page together (step 5) builds every page again and writes down every shape that it
draws. A second program fits each outline again with fewer curve pieces, within 0.05 pixel. It writes one file for
each page, and one shared file for the
shapes that many pages use. Then it draws each file again and compares the result with the page picture.

The last full run was on 3 Dec. The pages took 41 minutes, and the files took 2 hours 33 minutes. The 603 files took
81.7 MB.

- In: the 15 build folders.
- Out: `p002.mvp2` to `p604.mvp2` and `shared.mvps`, in `D:\MushafVectorBook\size_work\vbook_1203\out_c0.05\`. The
  report is `BUILD_REPORT.md` in `vbook_1203`.
- Programs: the recording copy of `page_furniture.exe` (`D:\MushafVectorBook\tools\page_furniture_rs`, built in its
  `target_vexport` folder) and `vector_export.exe check` (`D:\MushafVectorBook\tools\vector_export_rs`; the file
  format is in `FORMAT_MVP2.md` there). The scripts are in `vbook_1203` (`run_all.sh`, `run_export.sh`).
- Checks: the recorded shapes, drawn again, give the same page picture (0 pixels differ, on all 603 pages). After the
  new fit, no pixel changes by more than half of the range from white to black.
- Your part: none.

### 8. Each mark back in its own word

From 140%, the app shows a page in rows: whole words move to the next row, as text does in a phone app. For this, each
word must hold all of its own ink. But the build sometimes put a mark, or a piece of a letter, inside the shape of
the word next to it. On the full page this does not show, because the ink is in the right place. In rows, the
mark moved with the wrong word. Your report of 5 Dec was this fault: the small ya at the end of a word on page 503,
line 6, was in the next word's shape, so the rows put it at the start of the next row.

A program moves each such piece into its own word. A list of decisions settles the doubtful pieces, with one row for
each piece. I wrote some of these rows by hand (see [Hand fixes](#hand-fixes), kind 5). On the full page, the ink
stays where it was; only the word that holds it changes.

- In: the files of step 7, and the list of decisions
  (`D:\MushafVectorBook\size_work\vbook_1203\settle_1204\settle_r5.tsv`, 875 rows in the fifth round).
- Out: the same 603 files, with each piece in its own word, in `D:\MushafVectorBook\size_work\vbook_1203\out_rehome5\`.
- Program: `vector_mvp3 rehome` (`D:\MushafVectorBook\tools\vector_mvp3_rs`).
- Checks: counts over the whole book, for example pieces that touch another word, and red, grey or pale pieces that
  are nearer to another word than to their own. Then pictures of the doubtful words.
- Report: `VECTOR_BOOK_MARK_FIX_2026-12-04.md`, at the top of this repository (five rounds, on 4 and 5 Dec).
- Your part: your reports from the phone.

### 9. A small book

The format of 16 Nov would have needed 4.4 GB for the whole book. On 3 Dec you said: "4 gb is not acceptable". Three
changes make the book small:

- Step 7 fits each outline with fewer curve pieces (81.7 MB).
- Many small marks, such as vowel marks, dots and signs, have nearly the same shape everywhere. Such a mark is stored
  as a copy of one master, moved to its place, if the copy stays within 3 pixels of the mark's own shape. This was
  your choice "B" on 3 Dec. In the last run, 345,106 marks became copies of 415 masters.
- A range coder, the compression method of 7-Zip's LZMA format, packs the numbers in the files.

A copy must not change the ink. So the program draws each page again at 8 times the size and compares it with the page
of step 8. Where a copy joins two pieces of ink, splits one or loses one, that copy is not used, and the page is made
again. In the last run, the first pass found such copies on 176 pages. After the second pass, no page had one.

- In: the files of step 8.
- Out: `p002.mvp3` to `p604.mvp3` and `shared.mv3s`, 33.5 MB in all, in
  `D:\MushafVectorBook\size_work\vexport_1203\mvp3_1203\book\out_book_R5_v5\`.
- Programs: `vector_streams_exp marks` (`D:\MushafVectorBook\tools\vector_streams_exp`) chooses the copies (30
  minutes). `vector_mvp3 run` (`D:\MushafVectorBook\tools\vector_mvp3_rs`) writes and checks the files (33 minutes).
  The file format is in `FORMAT_MVP3.md` in `vector_mvp3_rs`.
- Checks: the comparison at 8 times the size, above.
- Your part: the size limit, and the choice of B.

### 10. The verse places

A program finds where each verse is on each page, from the files of step 9 and the book's text. The app uses these
places to mark a verse when you press it, and to find a verse on its page. The program also writes the place of each
surah heading.

- In: the files of step 9 and the book's text.
- Out: `highlights.json` and `headings.json`, in `D:\MushafVectorBook\app_vector\places_r5\`.
- Program: `vector_mvp3 places` (in `vector_mvp3_rs`).
- Checks: the program reports each page where it cannot place a verse. `vector_mvp3 placespic` draws the places on a
  page, for a look.
- Your part: none.

### 11. The pack and the server

A short script copies the book into the app's layout. Each page file gets the name `page_` and the printed page
number minus 1: printed page 2 (al-Fatiha) becomes `page_001.mvp3`. The pack tool then makes one zip archive and two
lists for the app. The list of packs is `packs.json`. The list of files, with their sizes and SHA-256 hashes, is
`manifest.tsv`. The archive's name ends with the first 12 characters of its hash, so a new book always gets a new
name. Then the pack tool uploads the archive to the project's server, a Cloudflare Worker whose code is in
`quran-cdn\`. The upload needs your Cloudflare token. It is passed in the environment and is never written to disk.

- In: the files of steps 9 and 10.
- Out: the app's book folder `D:\MushafVectorBook\app_vector\whole_book_assets\` (606 files, 34.4 MB); the archive
  `quran_vector-8eae84ae19cf.zip` on the server (since 5 Dec, 14:32); and the two lists in the app's code,
  `android-app\app\src\main\assets\quran\packs.json` and `android-app\quran-assets\manifest.tsv` (committed on 5 Dec
  as fef55fa1).
- Programs: the copy script `assets_r3.ps1`; `scripts\quran_assets.py layout --vector` and
  `scripts\quran_assets.py publish`.
- Checks: the pack tool's tests (`scripts\test_quran_assets.py`). After the upload, the server must serve the archive
  with the right size.
- Your part: your OK to publish to the server (4 Dec). On that day you also asked for "one way": the app now has only
  this book, and the old page scans are gone from the code and from the server.

### 12. The app downloads and draws the book

The list of packs is part of the app, so a new book reaches a phone with the next build of the app. The first time you
open the Quran tab, the app downloads the book. A debug build, and any other install that does not come from Google
Play, gets it from the project's server. When the app is on Google Play, an install from Play will get the book from
Google Play, and the server stays as the fallback. The app checks the size and the SHA-256 hash of each file. It keeps
the book in its own private storage.

The app reads the shared file once, and each page when you open it. Then it draws the page's outlines on the screen.
On the Redmi 12 test phone, in a build like the release, a page took 0.2 to 0.3 seconds to read and draw, and the
download of about 34 MB took about 6 seconds (4 Dec).

The app has three kinds of size. At 100%, you see the printed page with its frame. At 114%, you see the page without
its frame, with the text from edge to edge. From 140% to 300%, you see the page in rows: whole words move to the next
row, and no word is cut.

- In: the archive.
- Out: the pages on the screen.
- Code: the download in `android-app\app\src\main\java\com\tunisianprayertimes\quran\assets\`
  (`QuranPackDownloadWorker.kt`, `QuranPackInstaller.kt`); the reader in `...\quran\vector\` (`VectorBook.kt`,
  `VectorCoder.kt`, `VectorGeometry.kt`, `VectorOps.kt`); the page screen in `...\ui\QuranVectorPages.kt`.
- Checks: on the Redmi 12: pages, verse presses, the sizes and the times. Reports:
  `VECTOR_BOOK_APP_SPIKE_2026-12-04.md`, `VECTOR_BOOK_APP_ZOOM_2026-12-04.md` and `VECTOR_BOOK_APP_PACK_2026-12-04.md`.
- Your part: the sizes (4 Dec). You use the app on your phones and report what looks wrong.

### 13. Google Play: not done yet

- `scripts\quran_assets.py stage` copies the pack's files into the Play module, `android-app\quran-packs\quran_vector\`.
  The module is there, but its files are not copied in yet.
- The Gradle task `bundleRelease` builds the release bundle, with the book inside.
- You upload the bundle to Google Play.

None of this has run for this book. It waits for your go.

## Hand fixes

A hand fix mends one word, one line or one page. It does not change a rule for the whole book. I made a hand fix when
the cause of a fault was in one place only: for example, the image model drew a stroke wrong, or a faint dot in the
photo belonged to no word. The hand fixes came from the checks and reviews of steps 6 and 8, and from your reports.

The build keeps the hand fixes in five kinds of place. A new run of a step keeps some kinds and can lose others, so
each kind below says which steps keep it. Below, a path that starts with `m5\` is in the `2026-11-14-pilot` folder.

### Kind 1: rows in the book's lists

Each row names one word. In most lists, the row also gives a place in the word and the reason. The row tells a rule
what to do at that place, for example "draw this sukun as the ring master" or "keep this piece red".

- The lists, with their rows on 5 Dec:
  - `book\rings_force.json` (337): the sukun takes the ring master.
  - `book\donor_bars.json` (185): the word keeps its own drawing, not a flat copy.
  - `book\signs_forced.json` (97) and `book\sign_marks_extra.json` (36): the pause sign, its word and its place.
  - `book\witness_keep_red.json` (31), `book\witness_keep_pale.json` (24) and `book\witness_keep_grey.json` (31): the
    colour rules keep the piece in that colour.
  - `book\grey_letters_keep_black.json` (12): the mark stays black.
  - `book\snap_line_words.json` (22): the word moves with its line.
  - `book\marks_stay.json` (10): the mark stays where it is.
  - `book\double_madds.json` (263 words): the word has the double madd.
  - `src\dev\grey_parts_skip.json` (24 words): the grey step does not draw this faint grey part.
- Before copies: the apply step (see "How the fix rounds worked" below) copies a list to `m5\redo_1125\backup\` before
  it changes the list. These copies stay (see [The before copies](#the-before-copies)).
- A new run: the programs of steps 4 and 5 read these lists at every run, so every run applies these fixes again.

### Kind 2: edits of the image model's drawings

A program changes the drawing of one request in `model\out\`. It recolours a piece, cuts away extra ink, fills a gap,
moves a mark or smooths a stroke. When the model drew a part of a word wrong, the image model draws the word again,
alone (a retake). Then a graft takes only the faulty part of the new drawing into the old one, because a whole new
drawing is less smooth (your remark of 25 Nov).

- Programs, in `m5\redo_1125\`: `recolour_model.py`, `cut_model.py`, `fill_model_1128.py`, `close_gaps.py`,
  `move_mark_model.py`, `pale_ring_model.py`, `smooth_model_piece.py` and `taper_tip_1128.py`; for the retakes,
  `retake_1127.py` and `graft_1127.py`. The Rust program `D:\MushafVectorBook\tools\model_fix_rs` mends joins, waves
  and dents.
- Records, in `m5\redo_1125\`: `recolour_log.json` (790 rows), `model_fix_log.json` (887 rows) and
  `close_gaps_log.json` (99 rows). The grafted drawings are also in `model\out_rimfix\` of the build folders (389 in
  all).
- Before copies: `model\out_before_repair\` in each build folder (5,793 files in all on 5 Dec).
- The drawings of the page headers and the surah headings are in `frame\` of each build folder. Their before copies
  are in `frame\out_before_repair\` (1,015 files in all).
- A new run: steps 4 to 6 read the drawings in `model\out\`, so they keep these fixes. Step 3 does not ask again for
  a drawing that it has.

### Kind 3: edits of the owner maps

For each line, step 2 makes two owner maps. They say which word owns each dark pixel: `sheets\TAG_LNN.ownmap_F.npy`
in the photo, and `sheets\TAG_LNN.ownmap.npy` in the straightened line (TAG is the page, for example p123, and NN is
the line). A word draws only the ink that it owns. A program gives a faint dot, a thin tip or a mark to the right
word, or takes it away from the wrong word.

- Programs: `own_dot.py`, `own_faint.py`, `unown_box.py` and `unown_mark.py` in `m5\redo_1125\`; `own_tip.py` and
  `own_move.py` in `m5\ten2_1124\`; `page_own_fix.py`, `page_repair.py` and `page_frame_letters.py` in `src\dev\`.
- Record: `ownership_fixes.json` in each build folder (2,825 rows in all). It is a record only: no step reads it to
  make the fixes again.
- Before copies: none since 5 Dec. The `sheets_before_*` folders of the build folders and the copies of the maps in
  `m5\redo_1125\backup\` were removed. So an edit of an owner map can no longer be undone from a copy.
- A new run: the programs of steps 4 and 5 only read the owner maps, so they keep these fixes. A new run of step 2
  makes the maps again from the photo, and these fixes are lost.

### Kind 4: text fixes

When a word of the book's text differs from your print, the word gets the printed text. This is your rule of 29 Nov.

- Record: `src\dev\text_fixes_2017.json`, with 96 fixes. Each fix has the word, the old and the new text, and the
  SHA-256 hash of each. Its note gives the groups: the necessary-stop sign after 29 words (20 Nov); a sala sign
  removed (26 Nov); the pause signs as printed (29 Nov); the upright oval zero in place of the sukun over the silent
  final alif of 47 words (30 Nov); and two words of 69:28-29 (2 Dec).
- Scripts: in `m5\lazim_mim\` and `m5\redo_1125\` (for example `text_fix_p567_1202.py` and `upright_zero\`).
- A new run: the programs of steps 4 and 5 read this list together with the text, so every run applies it again.
- The book's text in `work\mushaf-typeset\book_build\book_2017\pages\`, and the build's copy of it in `book\`, hold
  49 of the 96 fixes. The 47 fixes of 30 Nov are only in the list. See
  [The open fix: the typed text of 47 words](#the-open-fix-the-typed-text-of-47-words).
- To put a fix into the book's text: add an edit file to `work\mushaf-typeset\book_build\edits_2017\` (on 5 Dec there
  are four such files, `99zz_zz*_text.json`). Then build the text again with `bookrs build` (item 12 of
  `work\mushaf-typeset\book_build\README.md`), and copy it to the build with `book\copy_book_pages.py`.

### Kind 5: hand rows of step 8

In step 8, a row of the list of decisions says which word a doubtful piece of ink belongs to. Most rows come from
checks and counts over the whole book. I wrote the other rows by hand, after a look at the pictures.

- Records, with the reason for each row, in `D:\MushafVectorBook\size_work\vbook_1203\settle_1204\`: `hand_r5.txt`
  (110 rows, round 5) and `hand_r4.txt` (139 rows, round 4). The hand rows of rounds 2 and 3 are in `settle_r2.tsv`,
  `extra_r2.tsv` and `census_r3.tsv`, joined in `settle_r3.tsv` (67 rows).
- Programs: `build_settle_r5.ps1`, in `vbook_1203\scripts_1205\`, makes the list `settle_r5.tsv` from `hand_r5.txt`,
  the counted rows and the list of round 4. `build_settle_r4.ps1` made the list of round 4, with `hand_r4.txt`. Each
  row is checked against the files of step 7.
- A new run: step 8 reads `settle_r5.tsv`, so it applies these rows again. The rows name each piece by its place and
  size in the files of step 7. If step 7 runs again and changes a page, check the rows of that page again, as
  `build_settle_r5.ps1` does.

### Other hand fixes

- Crops: `widen_crop_1128.py`, in `m5\redo_1125\`, makes a word's crop wider when the crop cut off a mark. It changes
  `crop_x` in `groups_pages.json` and `groups_lines.json` of the build folder (old copies: `*.before_crop_1128`).
- Masters: a fix of a master (the frame, a header, a sign) changes the master itself, so every page that uses it gets
  the fix. The work for them is in `m5\redo_1125\`, for example in `banner_master\` and `headings\`.
- Photos: a new photo of a page goes to `book\photo_retakes\` (step 1).
- Your decisions: they become rules, in `MUSHAF_BOOK_RULES_2026-11-13.md` (step 4).

### The before copies

Each hand fix first copied what it changed, so that the fix could be undone. On 5 Dec I removed most of these copies,
as you asked (see [What was removed on 5 and 6 Dec](#what-was-removed-on-5-and-6-dec)). A new run of the build did
not read them.

- These stay: `model\out_before_repair\` and `frame\out_before_repair\` in each build folder, the drawings before a
  repair. Keep them: the repair programs `model_fix_rs` and `header_masters_rs` read them.
- These stay: in `m5\redo_1125\backup\`, the copies of the book's lists and the scripts (611 files, 21 MB).
- These went: `m5\redo_1125\keep_*` (678 folders), the files of the words before a refit. `redraw.exe refit` writes
  one such folder each time it runs, so new ones will come.
- These went: the other files of `m5\redo_1125\backup\` (3,444 files, 8.7 GB, with the copies of the owner maps),
  and the `sheets_before_*` folders of the build folders (owner maps).

### How the fix rounds worked

From 29 Nov, each fix round went like this. The records are in `m5\redo_1125\`.

1. The AI reviewers of step 6 wrote their findings (`rNN_findings.*`, one set for each round). Their review kits, with
   the pictures that they saw, were the `m5\rNN\` folders, for example `m5\r62\` and `m5\r86\`. The kits were removed
   on 6 Dec. Their text files are in `D:\MushafVectorBook\removed_1205\reports\D_pilot\m5\`.
2. Triage agents judged each finding again. For a real fault, they made a dry run of the fix, looked at its picture,
   and wrote the fix as a command (`r62_triage\*\verdicts.json`). The brief `r62_triage_brief.md` lists the kinds of
   fault, the program for each kind, and the form of each command.
3. `r62_apply.ps1` ran the commands of one build folder. It accepts only the known fix programs and lists. Then it
   fitted the changed words again with `redraw.exe refit`. It recorded each command in `r62_applied_*.json` (384
   files, 29 Nov to 3 Dec), with a log of each run in `r62_apply_*.out`.
4. On 2 Dec, agents looked again at each fault that had no command. They closed each one: fixed, decided by you, not
   real, or still wrong with its fix (`byhand_1202\` and `byhand_all_1202.json`).

The rounds before 29 Nov have their scripts and logs in the same folder (`fix_r*.sh`, `fixr*.log`) and in
`m5\redraw_1121\`, `m5\fix_1123\` and `m5\ten2_1124\`.

### What a new build keeps

- Steps 7 to 11 start from the files in the build folders and from the list of step 8. They keep every hand fix.
- Steps 4 to 6 read the files that hold the hand fixes of kinds 1 to 4, so a new run of these steps keeps them.
- Do not run step 2 again on a finished page. Its command `split` makes the owner maps again, so the fixes of kind 3
  are lost. Its command `groups` makes the word list again, so the widened crops are lost. When a word's place
  changes, the image model can be asked again (step 3), and a new drawing has none of the fixes of kind 2.

## The open fix: the typed text of 47 words

On 5 Dec 2026 this fix is not made. You have not decided yet when to make it.

### The fault

In 47 words, your print puts a closed upright oval over the last alif. This sign is the upright oval zero (U+06E0).
The alif under it is read only when you stop on the word. The words are ana (34 words), wa-ana (12 words) and lakinna
in 18:37 (1 word).

- The drawn pages are right. The build reads the list of text fixes (kind 4), so the pages have the oval, as your
  photos have.
- The typed text of these words is wrong. It has a sukun (U+0652) on that alif. The app's Qur'an font draws the sukun
  as a small open ring.

The pictures are in `TEXT_VS_PRINT_UPRIGHT_ZERO_2026-12-05.html`, at the top of this repository. It has one card for
each word: your photo, our drawing, the word as typed now, and the word as printed. The list of the 47 words, with
their old and new text, is `m5\redo_1125\upright_zero\fixes.json`.

### Where the typed text has the sukun

1. The book's text, in `work\mushaf-typeset\book_build\book_2017\pages\`, and the build's copy of it in
   `book\book_2017_pages_copy\`. I checked each of the 47 words there.
2. The app's own verse text. The app shows typed verses in search, in the hifz screens and in verse excerpts. This
   text comes from the Qur'an text inside the app. One rule adds the sukun:
   `android-app\app\src\main\java\com\tunisianprayertimes\quran\QuranMushafText.kt`, line 128. It adds a sukun to
   ana, wa-ana, fa-ana and lakinna when the next word does not start with a hamza or an alif. I did not check each of
   the 47 words in the app.
3. The Qur'an passages that the app shows outside the Quran tab, in
   `multiplatform\shared\src\commonMain\kotlin\com\tunisianprayertimes\adhkar\MushafPassages.kt`. The program
   `scripts\mushaf_text\build_passages.py` makes this file with the same rule. On 5 Dec, one word in it has the sukun
   (line 145).

### How to fix it in the app (places 2 and 3)

1. In `QuranMushafText.kt`, line 128, add U+06E0 in place of U+0652. Make the same change in the reference program
   `scripts\mushaf_text\mushaf_text.py` (lines 110 and 111).
2. In `android-app\app\src\test\java\com\tunisianprayertimes\quran\QuranMushafTextTest.kt`, change the expected text
   of the case for 109:4 ("ana before a letter").
3. Make `MushafPassages.kt` again with `scripts\mushaf_text\build_passages.py`.
4. Check that the rule now puts the upright oval zero on the 47 words of `fixes.json`, and on no other word.
5. Check each place that removes or compares the marks of the typed text. For example, `QuranLibrary.kt` line 147
   removes U+06E0 for search. The marks list of `hifz\HifzText.kt`, line 64, does not name U+06E0.

### How to fix it in the book's text (place 1)

1. The edit is ready: `m5\redo_1125\upright_zero\app_edit_upright_zero_text.json`. It has one `text` op for each
   word, with the new text, the old text, the page and the word.
2. Copy it into `work\mushaf-typeset\book_build\edits_2017\` as `99zz_zze_upright_zero_text.json`. The name puts it
   after the last text edit, `99zz_zzd_p567_text.json`.
3. Build the text again with `bookrs build` (item 12 of `work\mushaf-typeset\book_build\README.md`). The build stops
   if a word does not have the old text of its op.
4. Copy the new text to the build with `book\copy_book_pages.py`.
5. Check that the book's text now has all 96 fixes of `src\dev\text_fixes_2017.json`.

The pages do not change. The build already gives these words their new text from the list of fixes. When the book's
text has the new text, the build uses it as it is.

## When you report a fault

1. You name the page, the line and the word (counted from the right, from 1).
2. I find the word in the book's text. I look at your photo and at the page at 4 to 8 times the size.
3. I find the step where the fault starts, and I fix it there. A wrong shape or colour goes back to steps 3 to 5. A
   piece of ink that moves with the wrong word in rows goes back to step 8.
4. The steps after the fix run again, with their checks.
5. The pack tool makes a new archive with a new name. The next build of the app brings it to your phone.

## What was removed on 5 and 6 Dec

On 5 Dec 2026 you asked me to remove the folders and files that the book no longer needs. I removed only the rows of
one list, from 5 Dec to 6 Dec. You approved its groups before the removal. Before a study, trial or review folder went
(groups C4, C5, D3 to D7 and E1), its small text files were saved. The other groups were copies and before states of
the build. The book can be built again from what stays (see [What a new build keeps](#what-a-new-build-keeps)).

- The list: `D:\MushafVectorBook\removed_1205\remove_manifest_1205.tsv`. It has one row for each folder or file, with
  its group, path, files, bytes and a note.
- The logs: `delete_*.log` in the same folder, one for each run. Every run ended with 0 errors.
- The small files of each removed folder (text, code and reports, up to 1 MB each): `removed_1205\reports\`, in the
  same folder layout. `C_pilot\` and `D_pilot\` are the `2026-11-14-pilot` folder on C: and on D: (until 6 Dec, the
  build had parts on both disks); `D\` and `E\` are `D:\MushafVectorBook\` and `E:\Workspace\TunisianPrayerTimes\`.
- The scripts: `removed_1205\scripts\`.

| Group | What | Rows | GB |
|---|---|---|---|
| C1 | `m5\redo_1125\keep_*`: the words before each refit | 678 | 167.3 |
| C2 | the other files of `m5\redo_1125\backup\` | 1 | 8.7 |
| C3 | old copies of folders in the build folders, for example `sheets_before_*` and `before_repair` | 227 | 84.0 |
| C4 | old studies and model trials in `m5\` | 31 | 37.5 |
| C5 | trial folders in the `2026-11-14-pilot` folder on C: | 41 | 18.7 |
| C6 | five older pack archives in `android-app\quran-assets\build\` | 5 | 0.2 |
| D1 | the 29 Nov copies of 11 build folders on D: (their paid drawings went to `paid_drawings\` first) | 11 | 250.5 |
| D2 | older copies of the build folders on D: (`batchN_before_*`) | 148 | 236.8 |
| D3 | the review kits `m5\rNN\`: the pictures that the AI reviewers saw | 87 | 166.5 |
| D4 | trial folders of the `2026-11-14-pilot` folder on D: | 105 | 121.4 |
| D5 | `f_test_1128`, a test of 28 Nov | 1 | 36.9 |
| D6 | older tries of steps 7 to 9 in `size_work\` | 67 | 44.2 |
| D7 | small leftovers at the top of `D:\MushafVectorBook`: work folders of applied fixes, old app tests | 10 | 1.7 |
| E1 | old trials on E: (`mushaf-trial-safe`, `mushaf-vector-poc`) | 2 | 51.1 |
| E2 | older copies of the book's text and the font book in `work\mushaf-typeset\book_build\` | 138 | 11.3 |

In all, 1,237 GB: 316 GB on C:, 858 GB on D: and 62 GB on E:. The rows of the list add up to more (1,324 GB),
because the D1 rows also count their paid drawings (221,335 files, 87.1 GB). Those moved to `paid_drawings\` and stay.

Two folders came off the list before their removal, because the build still reads them:

- `D:\MushafVectorBook\size_work\vbook_1203\out_rehome4\`: `build_settle_r5.ps1` (step 8) reads its
  `rehome_report.json`.
- `margins\` of the `2026-11-14-pilot` folder on D:. It holds the reading notes of the outer margin (step 5). The
  build's `margins\notes` on C: was a link to it.

Then, on 6 Dec, the build moved from C: to `D:\MushafVectorBook\`, and the two book folders on E: (`mushaf-typeset`
and `mushaf-photos-2017`) moved there too. Each move copied the folder, checked that no file was left to copy, removed
the old folder and put a link in its place. The move freed 319 GB more on C: (its free space went from 377 GB to
697 GB). The records are in `D:\MushafVectorBook\moved_1205\`.

## A trial that is not in the app: the book set again

On 6 Dec, a program set the book again from the files of step 8: one drawing for each repeated word, and the words
of each line on one straight baseline. It ran on the whole book once, but its result is not in the app. To continue
it, read `D:\MushafVectorBook\reset_pilot\HANDOFF_BOOK_SET_AGAIN_2026-12-06.md`.

## Limits of this document

- The numbers come from the last full runs: 3 Dec for step 7, and 5 Dec for steps 8 to 11.
- Steps 8 to 11 ran from short scripts. Copies of them are in `D:\MushafVectorBook\size_work\vbook_1203\scripts_1205\`
  (the scripts of the fifth round are in its `r5\` folder). Some of their paths name my session's working folder, so
  a new run needs those paths changed.
- The folders also hold older files: earlier tries, backups, and the Python versions of programs that are now in Rust.
  This document names only the files that the current steps use. `D:\MushafVectorBook\README.md` names every folder
  on D:.
- [Hand fixes](#hand-fixes) describes the hand fixes by kind. Their records list each fix. I did not check that every
  script in `m5\redo_1125\` belongs to one of the kinds there.
