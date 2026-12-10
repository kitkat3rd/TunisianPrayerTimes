# Marks shown with the wrong word in the rows: cause, fix, five rounds and a check of the whole book (4 and 5 Dec 2026)

Your report (al-Jathiya, the rows at 140%): "verse 5 has an issue, the dots of the ي letter of يؤمنون is
misplaced". Then "I found these also": «كان لم يسمعها» (verse 7) and «و الذين كفروا» (verse 10). Nothing is
committed.

## Round 5 (5 Dec morning): answer first

Your report (al-Ahqaf, page 503, the rows): "line 6 has an issue with the small letter ya". Then: "check the kinds you
did not check earlier".

- **Your small ya is fixed.** The small ya of «قَبْلِهِۦ» (verse 11 in the app) was in the drawing of the next
  word, «كِتَٰبُ». So the rows put it at the start of the next row, before «كِتَٰبُ». Now it is with its
  word.
- **The kinds that round 4 did not check are now checked over the whole book (603 pages):** the small ya, the small
  waw, the small alif, the madd, the small mim, the mu'anaqa and the count of letter dots. Also the fatha and the
  kasra, the hamza at the start and at the end of a word, and the same kinds one line up or down. A check new this
  morning counts all the ink on the letter line against the text, small letters too. Another new check looks for a
  word that holds a copy of a sign or of a verse number.
- **What they found:** 245 more pieces of ink in the drawing of the wrong word. The largest group: 160 small waws at
  the end of a word (as in «يَدَهُۥ»), each drawn with the next word. Then: 16 small yas like yours, 20 hamzas at
  the start of a word, 11 marks of the line above or below, 8 letters with their marks, and 3 that only the
  letter-line check saw (the waw of «أَوْ», the ra of «رَّحِيمُۢ», the eased hamza's dot of «اَ۟يَةࣰ»).
- **And 20 words held a copy of a sign.** On the page the sign is drawn over the copy, so the page looked right. But
  the rows move the word away from the sign, and the copy goes with the word: a second, black sign stood next to it.
  8 words held a whole sajda box (as «هَٰذَٰنِ»), 3 a whole hizb sign with its number (as «مِنْ»), 5 a
  piece of a hizb sign's edge, 1 the digits 50 of the verse number 250 («ٱَ۬لْمُرْسَلِينَ»), and 3 a sliver of a verse
  number's frame. Round 5 removes these copies from the words.
- **Two words with no drawing of their own now have one.** «لَّمْ» (page 571, round 4's open item) and the word
  between «وَأَنتَ» and «بِهَٰذَا» (page 594, al-Balad, verse 2) had no drawing: the ink of each was in the
  drawing of the next word, so the rows drew each pair as one word, with no space between them. Their letters and
  marks now have drawings of their own. The step that places the verses counts each line's drawings against the
  book's words: these were the only two lines with fewer drawings than words.
- **The pictures on the phone found one more fault, now fixed (page 355).** The red ya at the start of
  «يَغْشَىٰهُ» was in the drawing of the word before, «لُّجِّىࣲّ», with its two dots and its fatha. Round 5's count
  of marks moved the dots and the fatha to their word, but the ya's body stayed: so round 5's first archive split the
  letter in the rows (its body after «لُّجِّىࣲّ», its dots before «يَغْشَىٰهُ»). A red, grey or pale letter is ink
  of its own, apart from its word's black ink, so no check that counts a word's letters saw it go. A new check, the
  colour check, looks at every red, grey and pale piece in the book: a piece whose nearest letters are another
  word's. It found this ya and nothing else. Of its 934 rows, I looked on pictures at the 129 where another word's
  letters come nearest: the other 128 are coloured letters and marks of their own word that the print sets close to
  the next word (for example the red small mim of «جَزَآءَۢ», or a grey part of the double damma of
  «عَدُوࣱّ»). The other 5 places where round 5 moved dots or a vowel without their letter are right: each now
  sits with its letter. The second archive (14:32) moves the ya's body too; on the Redmi the letter is whole again,
  at the start of its word.
- **The page stays the same.** Round 5 moves each piece into its own word's drawing at the same place. The pages drawn
  whole before and after are the same as in round 4, except for one faint edge pixel here and there (on 9 more pages,
  1 or 2 px a page), and 12 pages where a copy of a sign went. On 9 of them the copy only reached past the sign's edge
  by less than a pixel. On 3 it showed a little: the verse number 250 on page 41 now has only its own digits 5 and 0
  (the copy's were about 1 px bolder), and on pages 337 and 588 a black chip on the edge of a verse number's frame is
  gone.
- **The marks are laid from their masters again.** From round 1, the step that moves a piece into its word gave the
  piece a box only 1.5 page px wider than its ink. Where a mark's master (your rule B: a mark within 3 px of its master
  is drawn as the master) came out of that box, the book kept the traced mark: 20 marks in round 4, 23 in round 5's
  first builds (0 before round 1). Round 5 gives the box a margin of 5 page px: now every mark within 3 px of its
  master is drawn as the master (345,106 marks; 0 kept as traced).
- **Round 5 is on the CDN** as `quran_vector-8eae84ae19cf` (5 Dec 14:32). It replaces round 5's first archive,
  `quran_vector-3ba34808698b` (12:18, with the split ya). The older archives stay. The Redmi has it now.
- **Not done:** the Play bundle (yours) and a commit (only when you ask).

## Round 5 on the phone (Redmi 12, the rows): before and after

The app's code is the same in all the pictures; only the pack changed (round 4's, then round 5's from the CDN). Each
picture: before on top, after below. Folder: `D:\MushafVectorBook\app_vector\device\rehome_r5_1205\` (the whole
screens too: `b_*` before, `a_*` after with round 5's first archive, `c_*` page 355 with the second). The other pages
are the same, byte for byte, in the two archives.

| Page | What was wrong | Picture |
|---|---|---|
| 503 (46:11) | Your small ya: it was in the drawing of the next word, «كِتَٰبُ», so the rows put it at the start of the next row. Now it ends «قَبْلِهِۦ». | `pair_p503.png` |
| 355 (24:39) | The red ya at the start of «يَغْشَىٰهُ», with its dots and fatha, was in the drawing of «لُّجِّىࣲّ». Three pictures: round 4 (the whole ya at the end of «لُّجِّىࣲّ»), round 5's first archive (the body still there, the dots and fatha moved: the split letter), the second archive (the whole ya with its word). | `pair_p355.png` |
| 355 (24:39) | The small waw of «يَدَهُۥ» was in the drawing of the next word, so it stood at the start of that word. 3 more small waws on this page were the same. | `pair_p355_waw.png` |
| 446 (37:13) | The dhal, the last alif, the fatha and the dhal's dot of «وَإِذَا» were in the drawing of the next word, «ذُكِّرُواْ»: the rows broke the word, and its end went to the next row. | `pair_p446.png` |
| 499 (45:3) | The first hamza of «ءَايَٰتࣱ», with its fatha, was in the drawing of the word before, «دَآبَّةٍ». | `pair_p499.png` |
| 237 (12:20) | The small mim of «بِثَمَنِۢ», with a vowel stroke, was in the drawing of a word of the next line, «وَقَالَ» (12:21): the rows showed it two rows down. | `pair_p237.png` |
| 575 (73:18) | The ra of «رَّحِيمُۢ», with its shadda and fatha, was in the drawing of the word before, «غَفُورࣱ». | `pair_p575.png` |
| 389 (28:29) | The waw of «أَوْ», with its sukun, was in the drawing of the next word, «جِذْوَةࣲ». | `pair_p389.png` |
| 367 (26:3) | The eased hamza's dot of «اَ۟يَةࣰ», with its fatha, was in the drawing of the word before, «ٱَ۬لسَّمَآءِ». | `pair_p367.png` |
| 251 (13:17) | The qaf and the lam of «قُلْ», with their marks, were in the drawing of the next word, «مَن»; «قُلْ» held only a copy of the sajda sign. | `pair_p251.png` |
| 589 (84:22) | «بَلِ» held a copy of the sajda sign: a second, black sajda box stood before it. | `pair_p589.png` |
| 334 (22:19) | «هَٰذَٰنِ» held a copy of the sajda sign of the verse before: a second, black sajda box stood before it. | `pair_p334.png` |
| 113 (5:34) | «مِنْ» held a copy of the hizb sign: two hizb signs stood side by side. | `pair_p113.png` |
| 94 (4:99) | «وَمَنْ» held a piece of the hizb sign's edge: a black sliver stood between the sign and the word. | `pair_p94.png` |
| 571 (71:21) | «لَّمْ» had no drawing of its own: its ink was in the drawing of «يَزِدْهُ», so the rows drew the two as one word. | `pair_p571.png` |
| 594 (90:2) | The word between «وَأَنتَ» and «بِهَٰذَا» had no drawing of its own: its ink was in the drawing of «بِهَٰذَا», so the rows drew the two as one word. | `pair_p594.png` |

No picture for page 41 (2:250): the copy of the digits 5 and 0 that «ٱَ۬لْمُرْسَلِينَ» held lay on the verse number's own
digits, so the two pictures look the same.

## Round 5: the checks

Each check reads the drawings of every word of the book (about 78,500 drawings) and cuts them into blobs. Each row it found
was looked at on a picture (the word in blue, the other word in orange, the place ringed; for the sign checks, the page
above and the word drawn alone below) before it went into the settle file. Pictures:
`D:\MushafVectorBook\size_work\vbook_1203\looks\` (folders `r5_*`).

| Check | What it looks for | Rows on round 4's book | Moved in round 5 | Rows on round 5's book |
|---|---|---|---|---|
| Marks by kind | For each word, the marks of each kind it draws, against its text: letter dots (a pair counts 2; the mu'anaqa counted), sukun, wasla, small ya, small waw, small alif, madd, small mim, fatha, kasra. A row: a word with a mark too many next to a word with one too few. | 215: small waw 160, small ya 16, fatha 20, dots 8, kasra 7, small alif 4 | 183: every small waw and small ya, and 7 dots and vowels. Of the other 32: 15 led to the letters cut from their word, 10 are the vowels over a hamza that the hamza check moved (both below), 7 are the word's own marks. | 5, all looked at before: the word's own marks |
| Letters cut from their word | Seen on the pictures of the rows above: a letter of one word, with its marks, in the drawing of the word next to it. | - | 8 letters (25 pieces) on pages 446, 90, 398, 416, 251, 579, 359, 391; also 5 marks that round 4's vote had moved now stay home | - |
| Hamza at the start of a word | A word whose text starts with a hamza on the line, or with an eased hamza (drawn as a round dot), that does not draw it at its start, while the word before draws an extra one at its end. | 20 rows on 10 pages (10 hamzas and dots, 10 marks over or under them) | 20 | 0 |
| Hamza at the end of a word | The same at the end of a word. | 9 hamzas (and 7 marks with them) | 2 (pages 6 and 375: an eased hamza's dot) | 2, both the next word's own hamza under its alif |
| Marks of the line above or below | A mark high or low in a word's band, over or under a word of the next line that lacks a mark of that kind. | 17 | 11 (pages 470, 552, 347, 421, 103, 354, 523 (2), 252, 237 (2)) | 3, the word's own marks |
| All the ink on the letter line (new) | The letters' bodies, the small letters, the hamzas and the eased dots that a word draws, against its text's letter groups and hamzas. A row: a word with too many next to a word with too few. | - (made on round 5's first book) | 2 of the 40 pairs (pages 389 and 575); the other 38 are a letter joined or broken in the print, or a mark that has a letter's size | 0 new pairs |
| Hamza, wider sizes | The same hamza checks with eased dots of 640 to 860 page px squared (before: 640 to 760), and the eased hamza under an alif (a dot below). | - | 1 (page 367) | 0 |
| A copy of a sign in a word (new, in the step that places the verses) | A word's outline at the place and size of a sign or a verse number of its line (the two boxes overlap by half or more). | 13 rows, 11 words: a sajda box 8 (pages 251, 272, 293, 334, 365, 379, 416, 589), a hizb sign 3 (pages 113, 238, 509) | all 11 words: 41 pieces removed | 0 |
| A piece of a sign in a word (new, the same step) | A word's outline lying for 80% or more inside the box of a sign or a verse number of its line. | 115 rows: 100 are the 11 words above; 15 are 9 more words: a piece of a hizb sign's edge 5 (pages 94, 130, 214, 393, 514), the 50 of the verse number 250 (page 41), a sliver of a verse number's frame 3 (pages 337, 562, 588) | all 9 words: 13 pieces removed | 0 |
| A word with no drawing (the same step) | A line with fewer drawings than the book has words. | 2 lines (pages 571 and 594) | both: 4 and 5 pieces into a drawing of their own | 0 |
| Coloured letters (new, after the phone pictures: `colourcensus`) | Each red, grey or pale piece of a word (300 page px squared or more) whose nearest letters are another word's. | - (made on round 5's first archive: 934 rows; 129 looked at on pictures: the 31 strongest, where another word's letters are 4 page px away or less, or at most half as far as its own word's; then 98 more, where another word's letters are 10 page px away or less, or nearer than its own word's) | 1 (page 355: the red ya's body) | 932: the 2 rows of the ya and its word are gone; the other 128 rows looked at are right (no fault) |
| Dots or a vowel moved alone (after the phone pictures) | Round 5's rows that moved a word's dots or vowel without a letter: does the letter sit with them now? | 6 rows (pages 78, 374, 355, 376, 567, 309) | page 355's ya (above) | the other 5 sit with their letters |

Two more looks with the sign checks, both with nothing to move:

- Outlines 40% to 80% inside a sign's box: 5 rows (pages 577 (3), 585, 593). Each is the word's own small waw, which
  the print puts under the wing of the next verse number.
- The page's frame: no word holds a piece of it. The word outlines that reach furthest past the text's edge (25,
  up to about 100 raster px past the usual edge) are letters: the 4 furthest, looked at, are a long kaf, an alif's
  stroke that meets the frame, and two final letters' tails with their marks.

Round 4's own checks, run again on round 5's book (the pages after the rehome step, as for round 4; the same rows on
the last build, after the sign copies went):

| Check | Round 4's book | Round 5's book |
|---|---|---|
| Stray marks (`straycensus`: a mark whose nearest letters are another word's) | 100 rows (55 strong), each judged the word's own mark | 142 rows (87 strong). The 45 new rows are pieces that round 5 moved into their word (44) or kept home (1): a small waw or small ya sits at the end of its word, next to the letters of the next word. 3 rows of round 4 are gone (pages 398 and 575): their marks now sit by their own letters, which round 5 moved home. |
| Marks of the next line (`crosscensus`) | 1,174 near rows, 0 second copies | 1,167 near rows, 0 second copies. 9 rows are gone: the marks that round 5 moved to their line. 2 rows are new (pages 347 and 470): the two fathas that round 5 moved down a line. Each sits right over its letter in the line below; the letters of the line above come within 13 and 5 px of them. Looked at again on their pictures: both are right. |
| Letter order (`ordercensus`) | 0 | 0 |

Round 4's split-letter check gives on round 5's book the same 38 words as on round 4's (judged before as no
split; run before the sign copies went, which touch no letter).

Where the 315 new rows of `settle_r5.tsv` come from (875 rows with round 4's 560):

| Source | Rows |
|---|---|
| marks by kind | 183 |
| hamza at the start of a word | 20 |
| hamza at the end of a word | 2 |
| hand rows (`hand_r5.txt`) | 110: letters cut from their word 25, marks kept home 5, marks of the line above or below 11, the letter-line and hamza checks 5, copies and pieces of a sign 54, the words with no drawing 9 (page 571 4, page 594 5), the colour check 1 (page 355) |

One row named a mark that round 4 had moved; it was converted through round 4's report (page 473).

The rehome step on round 5 (`D:\MushafVectorBook\size_work\vbook_1203\rehome_book_r5.log`; the first archive's:
`rehome_book_r5h.log`, one piece fewer): 1,425 pieces moved (round 4: 1,170), 114 removed (round 4: 60; the 54 new ones are the copies of signs), 449 pages (404), 1,051 lines
changed (853), 63 marks kept home (57). The rehome step can now also remove a whole drawing of a word: the copy on
page 251 was a drawing of its own in the word (round 4's step skipped such a row). The pages drawn whole before and
after (each page px drawn from 4 x 4 samples): of round 4's 76 pages, 63 differ by the same amounts, 8 by 1 or 2 px
more or less, and 5 not at all now; 9 more pages differ at 1 or 2 edge px by one or two samples of 16 (pages 28, 33,
90, 94, 108, 504, 563, 565, 591); 12 more where a copy of a sign went: by a quarter of a pixel's
ink on 8 to 66 px at the sign's edge (pages 113, 238, 251, 272, 293, 334, 379, 416, 589), and where the copy showed
(page 41: 1,539 px at the digits 5 and 0; pages 337 and 588: 80 and 59 px, a chip on a verse number's frame).

The box of a moved piece (`rehome.rs`, 5 Dec 11:31; the margin is `REHOME_BOX_PAD`, 10 raster px; it was 3): the
book's plan lays a mark's master only where the master stays inside the box of the mark's drawing (the page cuts a
drawing's ink to its box). With 3 raster px, a few masters came out of a moved piece's box, and the plan kept those
marks as traced. Marks kept as traced in each round's plan: before round 1, 0; round 1, 11; round 3, 11; round 4, 20;
round 5's first builds, 22 and 23; round 5, 0. A piece moved to another line keeps a margin of 3 where 10
would leave that line's layer. The page and the rows show the same ink with either box: each piece lies inside its
box, and the rows measure a word by its ink. The rehome step's page check gives the same pages as with 3, but for
single samples at 1 or 2 edge pixels.

The step that places the verses, on round 5's book (`D:\MushafVectorBook\app_vector\places_r5\places_report.txt`):
603 pages, 6,217 verses in 13,361 pieces and 114 headings, as in round 4. It has 8 notes (round 4: 21): the same 8
places where two verses' pieces overlap by 44 to 79 px. Gone: the 3 words drawn on a sajda sign, with their line
counts (pages 251, 293, 589), the 2 lines with fewer drawings than words (pages 571 and 594), and 5 overlaps of 334 to
339 px (pages 272, 334, 365, 379, 416). Each came from a copy of a sign in a word, or from a word with no drawing. The
verse highlights: 25 of the 6,217 changed, all on the 17 pages where a copy of a sign went. The largest change, 8.6%
of the page, is 22:19 on page 334: its first word held a copy of the sajda sign of 22:18, so its highlight reached
over that sign.

The book: MVP3 v5, 603 pages and the shared file, 33,509,756 bytes (round 4: 33,514,998). Its build checks (each page
drawn 8 x 8 before and after the colour step: ink pieces joined, split, lost) are the same as round 4's, page for
page, with none lost. The archive: `quran_vector-8eae84ae19cf.zip`, 33,781,949 bytes, 606 files (round 4: 33,787,195
bytes); 30 of its pages (each page in the pictures and each with a sign copy removed) and the shared file are the
same, byte for byte, as the book's. Against round 5's first archive (`quran_vector-3ba34808698b.zip`, the same size),
only the file of page 355 differs; the verse places, highlights and headings are the same.

The second archive's book was built twice: at 13:16 the memory watcher stopped its plan near the end, when the
Codex app on this PC grew from 10 to 29 GB in 3 minutes (later to 47 GB, with 0.7 GB of RAM left, at 13:24; then it
fell to 0.1 GB). The build waited until the memory had been calm for 3 minutes and ran again from 13:28 to 14:31.

## Rounds 1 to 4: answer first

- **Your three places are fixed** (round 1, on the CDN since 4 Dec 21:13). Verse 4 on the same page
  («لِّقَوْمࣲ» «يَعْقِلُونَ»: the same fault, not in your picture) is fixed in round 3.
- **The cause.** The book file keeps each word's ink in drawings named with the word's id. When the pilot cut the
  print into words, some ink went into the drawing of the wrong word: a mark (a vowel, dots, a shadda, a waqf sign),
  or even a whole letter. The page at 100% and 114% looks right, because each piece is drawn in its place. The rows
  (140% and more) lay out each word's drawings on their own, so the piece goes with the wrong word.
- **The fix, at the cause.** A new step on the book's pages, `vector_mvp3 rehome`, takes each such piece out of the
  wrong word's drawing and puts it in a drawing with the id of its own word, at the same place. The page draws the
  same (measured: at most 33 edge pixels a page); the rows show the piece with its word. Where the print's cut made
  a second copy of a mark a few pixels off (a "ghost"), round 4 removes the ghost: those 49 pages lose it.
- **Four rounds.** Rounds 1 to 3 fixed what the page step's own vote and a census of touching words found. Round 4
  (this night) did not wait for more reports: five checks over the whole book (603 pages) looked for the rest of the
  same fault. In all, 1,170 pieces moved to their word and 60 second copies of a mark were removed, on 404 pages.
- **Round 4 is on the CDN** as `quran_vector-f111d1208c20` (5 Dec 01:18); the older archives stay. On the Redmi, the
  five places below now look right: four pieces are with their own words, and a ghost copy is gone.
- **Not done:** the Play bundle (yours), a commit (only when you ask), and the 550 MB of scan copies on the PC (I
  delete them only with your OK).

## On the phone (Redmi 12, the rows at 140%): before and after round 4

The same build of the app before and after; only the pack changed (round 3's, then round 4's, downloaded from the
CDN). Each picture: before on top, after below. Verse numbers are the ones the app shows. Folder: `D:\MushafVectorBook\app_vector\device\rehome_r4_1205\`
(the whole screens are there too: `b_*` before, `a_*` after).

| Page | What was wrong | Picture |
|---|---|---|
| 379 (27:30) | the last letters of «ٱِ۬لرَّحِيمِ» were drawn with «ٱِ۬لرَّحْمَٰنِ»: one row ended with the first three letters of «ٱِ۬لرَّحِيمِ» only, and the next row began with «ٱِ۬لرَّحْمَٰنِ» and those last letters | `pair_p379.png` |
| 547 (59:12) | the start of «يَخْرُجُونَ» was drawn with «لَا», and the first letter of «ٱَ۬لْأَدْبَٰرَ» with «لَيُوَلُّنَّ» | `pair_p547.png` |
| 134 (6:58) | the sali sign of «ٱُ۬لْحَقَّۖ» hung under «عِندِى», one line up | `pair_p134.png` |
| 529 (54:20) | the lower stroke of the kasratan of «مُّنقَعِرࣲ» stood above «فَهَلْ», one line down | `pair_p529.png` |
| 374 (26:162) | a ghost copy of the tail of the mim of «قَوْمُ» stood above «رَسُولٌ» | `pair_p374.png` |

- The app took about 8 s to download round 4's pack from the CDN, and it removed round 3's folder.
- Page 529: the stray stroke had made «فَهَلْ» wider. Now the row of verse 22 also holds «ثَمُودُ».
- The verse highlights: 4 of the 6,217 changed, by at most 0.6% of the page.
- The book is 33.51 MB; the archive is 33,787,195 bytes. The book's build checks give the same results as in round 3.

## Why the page looked right and the rows did not

A page of the vector book is a list of lines; a line is a list of drawings; a word's drawings carry the word's id
(`p499L07w9`: page 499, line 7, word 9, all counted from 0, words from the right). The rows view takes the drawings of
each id and lays the words again, row after row, with its own spaces between them.

The page step (the "compose" step of 2 Dec) reads which word each small mark belongs to: from the mark, it looks down
(or up) in each of the mark's columns and counts which word's ink it meets first. When most columns meet the next
word, the mark "follows" that word, and the page step moves it with that word. Its report lists those marks.

The export did not use that list. It kept the mark in the drawing of the word whose ink it was in the pilot's cut.
On the page this is not seen: the mark is drawn where it should be. In the rows, the two words are laid apart, and
the mark stays with the word that holds it.

The same holds for any piece of ink the pilot cut into the wrong word, on the same line or on the line above or
below (each line's band of the print overlaps its neighbours, so a band can hold a mark of the next line). The vote
sees only small marks on its own line, and only those it can decide. So the fix came in rounds.

## The fix (`vector_mvp3 rehome`)

The step runs on the export, after the page step and before the book is built
(`D:\MushafVectorBook\tools\vector_mvp3_rs\src\rehome.rs`, new).

- For each mark row of the page step's report, it finds the mark's outlines in the drawing (by the place and the area
  the row gives; the largest error found is 0.3 page px) and takes them out of it.
- It writes them as a new drawing with the id of the word the mark follows, laid right after the old drawing, with
  the same colour and clip. So the page draws the same, and the rows show the mark with its word.
- Its box holds the piece's ink and a margin around it: 10 raster px since round 5 (it was 3, too little for some marks' masters: see round 5).
- A settle file (`REHOME_SETTLE`) adds rows found by hand or by the checks below:
  - move a piece to its word, on the same line or on the line above or below (round 4: the piece then goes into that
    line's layer, at the same place on the page);
  - drop a second copy of a mark that the other line's word already draws at the same place;
  - keep a piece home: a mark that the vote gave to the wrong word (round 4: such a row now overrides any vote row on
    the same mark, so the two never fight over the same ink).
- Each changed line is drawn alone before and after (4 x 4 samples a pixel) and compared.

## The rounds

| Round | What it added | Pieces moved | Copies removed | Pages | Lines changed | Pack on the CDN |
|---|---|---|---|---|---|---|
| 1 | the page step's own vote: every mark it gave to the next word | 728 | 0 | 306 | 521 | `quran_vector-6d6aa1f743b5`, 4 Dec 21:13 |
| 2 | 26 hand rows: the marks the vote could not decide ("ambiguous"), checked on pictures | 754 | 0 | 310 | 534 | not shipped (inside round 3) |
| 3 | 66 hand rows: + a census of touching words (letter parts, second copies, slivers) | 792 | 2 | 319 | 554 | `quran_vector-d7b01f3c233a`, 4 Dec 22:41 |
| 4 | 560 rows: + the five checks below over the whole book | 1,170 | 60 | 404 | 853 | `quran_vector-f111d1208c20`, 5 Dec 01:18 |
| 5 | 875 rows: + the kinds round 4 did not check, the ink on the letter line, the copies of signs in words, the words with no drawing on pages 571 and 594, and the colour check (round 5 above) | 1,425 | 114 | 449 | 1,051 | `quran_vector-8eae84ae19cf`, 5 Dec 14:32 |

Each round starts again from the same export (`out_c0.05`), so each round holds all the fixes before it.
Reports: `D:\MushafVectorBook\size_work\vbook_1203\out_rehome4\rehome_report.txt` (round 4; `out_rehome`,
`out_rehome2`, `out_rehome3` for rounds 1 to 3). Settle file of round 4:
`D:\MushafVectorBook\size_work\vbook_1203\settle_1204\settle_r4.tsv` (560 rows; it is made by
`build_settle_r4.ps1` from round 3's rows, the checks' rows and `hand_r4.txt`). Round 5: `out_rehome5\rehome_report.txt`,
settle file `settle_r5.tsv` (875 rows, made by `build_settle_r5.ps1` from round 4's rows, the census rows and `hand_r5.txt`).

## Round 4: five checks over the whole book

Each check reads the drawings of every word, cuts them into blobs, and calls a blob a body (letters) if its area is
1,100 page px squared or more, or it is 75 page px tall or more; any other blob is a mark. Each row a check finds was
looked at on a picture (the word in blue, the other word in orange, the place ringed) before it went into the settle
file. Pictures: `D:\MushafVectorBook\size_work\vbook_1203\looks\`.

| Check | What it looks for | Rows on round 3's book | Rows on round 4's book |
|---|---|---|---|
| Stray marks (`straycensus`) | a mark whose nearest letters (9 columns toward the line's middle) are another word's | 426 | 100, all looked at: each is the word's own mark (99 judged so before round 4; 1 new: the kasra of the ha of «ٱِ۬لرَّحِيمِ», now with its word, is nearer the letters of «ٱِ۬لرَّحْمَٰنِ») |
| Marks of the next line (`crosscensus`) | a mark held by a word of one line that belongs to the line above or below: the only copy (to move) or a second copy (to remove) | 57 second copies, and the near rows | 0 second copies; 13 new near rows, all looked at: each mark is with the word its text names (7 are the parts of 3 waqf signs moved down to their line in this round; they sit close to the line above) |
| Letter order (`ordercensus`) | a letter drawn by a word but lying beyond the letters of the next word | 3 | 0 |
| Waqf signs (by the text) | a word whose text has a sign (jim, qili, sali) without that sign's ink, or a word holding a whole sign its text does not have | jim 18, qili 4, sali 14 | jim 1 (p311: the sign is drawn smaller; known, left as is), qili 0, sali 0 (2 rows are letter pieces whose area is the sali's; the same in round 3) |
| Split letters (by the text) | two words next to each other: one with a letter too many, the other with one too few (bodies counted against the text's letter groups) | 76 words | 38 words, the ones judged on pictures before round 4 as no split (a letter's ink joined or broken in the print); 1 new pair (p163) comes from a round 3 hand fix and is no split either |

Where the 560 rows of `settle_r4.tsv` come from (a row naming a mark an earlier row names is left out: 28):

| Source | Rows |
|---|---|
| round 3's rows | 66 |
| stray marks judged "another word's" on the pictures | 317 (54 of them: marks the vote had given to the wrong word; they now stay home) |
| hand rows (`hand_r4.txt`) | 139: marks moved to the line above 19; second copies dropped 13 (10 marks, 3 qili dots); waqf signs moved to their word 62 (jim 36: 18 signs, body and dot; qili 12: 4 signs; sali 14); marks of letters the cut gave to the wrong word 33; marks kept home 2 (p379); more stray marks found next to others 8; p488 line 10: 2 |
| letters the cut gave to the wrong word (`split_moves.tsv`) | 21 |
| second copies of a mark across lines (the cross check), dropped | 45 |

The pixel check (`rehome_book_r4_check.log`, the same run with a check of whole pages added on 5 Dec; its 603 pages
are the same, byte for byte, as round 4's):

- Of the 853 changed lines, 708 draw the same alone, pixel for pixel. The other 145 (on 100 pages): 119 are lines that
  a piece left or joined (a move from one line to another), or that lost a removed copy, so each of them alone must
  differ; 26 differ in a few edge pixels.
- So those 100 pages were also drawn whole, before and after. 24 are the same, pixel for pixel. 27 differ in 1 to 33
  edge pixels, where two inks share a pixel. So a move never changes the page.
- 49 pages differ more: each is a page where a second copy was removed. Those copies were not at the same place as
  the kept one: each line's band of the print cut its own copy of the mark, and the page step moved each line's words
  by their own small shift, so the page showed the mark twice, a few pixels apart (a "ghost"). Removing the ghost is
  the change. The example on page 374 is in the pictures above: in the before picture, a short upright stroke stands
  above «رَسُولٌ». It is the ghost of the tail of the mim of «قَوْمُ». The after picture does not have it.

## What the checks cannot see

- A check finds a mark's word by the nearest letters. A mark far from every letter, or between two words of the same
  height, can be missed.
- The split-letter check sees only pairs: one word with a letter too many next to one with a letter too few.
- Round 5 checks the kinds round 4 did not (the mu'anaqa, the madd, the small mim, the dagger alif, the small waw and
  ya, the count of letter dots). That check counts a word's marks of each kind: a mark too many and one too few of the
  same kind in one word cancel out, and are not seen.
- The sign checks (round 5) compare a word with the signs and verse numbers of its own line: a copy of a sign of
  another line, or a copy away from its sign, is not seen.
- The colour check (round 5) sees a red, grey or pale piece only where another word's letters are nearer to it
  than its own word's; of its 934 rows, 129 were looked at on pictures (where another word's letters come
  nearest), not all.
- On the phone I looked only at the pages in the pictures; the other pages are covered by the checks above.
- `p571L07w9` had text but no drawing (round 4), and so had `p594L06w5` (no text either): round 5 gives each a drawing of its own.
- `p311L02w7`'s jim is drawn smaller than the others (left as is).
- 57 marks the vote had given to another word now stay home. Where the page step had moved such a mark with a small
  vertical shift (with the other word), it is drawn where the page step drew it, with the shift. I did not check those
  places against the print again.

## Not done

- The Play bundle and its upload (yours).
- A commit (only when you ask).
- The scan copies on the PC, about 550 MB (`android-app/quran-assets/build/quran_pages-30d05c055b21.zip`,
  `quran_pages-d5487aab36c9.zip`, `android-app/quran-packs/quran_pages/src`): I delete them only with your OK.
