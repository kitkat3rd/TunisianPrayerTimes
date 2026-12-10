# Mushaf as outlines drawn from the photos: proof of concept (10 November 2026)

This is my own attempt, started from the three handoffs (page 104 ink reconstruction, letter font, page 578 restoration). It does not continue their code. Everything below is my reading of what I built and measured in one session; where I say a number, it is what my tools reported, and I say where I think they can be wrong.

**In one paragraph.** 13 text lines from 5 pages of the 2017 copy are now vector outlines in the edition's flat inks, drawn only from the close-up photos (no scans, no retyped text, no image model). They zoom like text. In the sharp parts of a photo I judge the result close to the print; in the soft parts it is clean, solid and correctly coloured but rounder than the print, and small details can be lost. The verse-marker frame is drawn once from the average of 18 copies and reused, which is the part I would extend to everything that repeats.

**Handoff, 12 November 05:20.** The owner stopped the work here. Start from `HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md` beside this file: the goal, what was done, what worked, what did not, where every copy is, and the next step. One thing below is too favourable: the owner's first review point, the baseline of page 578 line 2, is a real fault of the ruling at a line's ends (the first word «إلى» is written about 9 px low). I had measured the line by quarters, which hides its last 100 px. The fault is diagnosed, not fixed; a new ruling that reads the letters is half built and no page is written with it.

**Update, 12 November (twelfth round).** The written pages are now also compared with their photos directly. The first run of that check found faults that every earlier check had passed: two eighth markers with a wrong number, learned drawings larger than their photo, a smear of show-through drawn as a grey stroke, and one rough drawing written for 25 fathas of a page. They are fixed and all 13 checks read zero open on the five pages, with 63 places looked at and filed. I no longer take that zero as proof that a page is right. During the round the D: drive reported hardware errors; see "Twelfth round" below.

**Update, 11 November (fourth round).** First test of the owner's idea "learn how to write from the pictures, then write from scratch": 733 of the 919 free-standing shapes on the 13 lines are now written from 18 learned drawings, each taken from its sharpest clean copy (nothing is averaged) and within about 0.3 px of its copies. Joined letters are still traced; baseline and tilt are not fixed by this. See "Fourth round" below.

**Update, 11 November (third round).** The process now reads each line's words from the app's text, matches every shape to its word and decides one ink per symbol; the page is flattened on its frame traced into the corners. See "Third round" below. The sections before it describe the first version.

**Correction, 11 November.** The owner's second review found six faults in the viewer. "Clean, solid and correctly coloured" in the paragraph above is too strong: a pale letter was drawn hollow, a red letter got two inks, a grey stroke was drawn as a straight bar, and the 12 MP line is lumpy. Causes and counts are in "Second review" below.

## What to open

| What | Where |
|---|---|
| Viewer (photo against drawing, zoom on both) | `mushaf-scratch/vector-poc/MUSHAF_VECTOR_POC.html` (self-contained, 5.3 MB; opens in any browser, also on the phone) |
| Code | `mushaf-scratch/vector-poc/src` (Python: numpy, OpenCV, scipy, scikit-image) |
| How to run it | `mushaf-scratch/vector-poc/README.md` |
| Results per line | `mushaf-scratch/vector-poc/out/*.pkl`; quick pictures in `mushaf-scratch/vector-poc/view` |

`mushaf-scratch` is the junction to `D:\Workspace\TunisianPrayerTimes\mushaf-scratch`. Nothing in the app, the repo's tracked files, `work/` or the earlier trial folders was changed. Nothing is committed.

## The lines

| Page | Lines | Photo | Why chosen |
|---|---|---|---|
| 578 | 1, 2, 3 | 26 MP close-up | the soft top of the page: the places of your screenshots 1, 2, 4, 5 |
| 578 | 5, 7, 8, 12 | same | middle (sharpest) and lower part; line 8 has the pale ra, grey nun, red ya, heavy marker 39 |
| 104 | 5, 7 | 26 MP, taken at an angle | line 5 is the letter-font attempt's "difficult line" |
| 7 | 7 | 26 MP | another page, long swash nun |
| 394 | 3, 7 | 12 MP | the smaller photo size (289 of the 603 photos are 12 MP) |
| 301 | 7 | 12 MP, soft everywhere | the weakest case I could find |

## What I found in the photos

These five facts shaped the method. I think they also explain much of the trouble in the earlier attempts, though I only inspected five photos.

1. **Sharpness changes a lot inside one photo.** By my measure the middle lines are the sharpest on every page tried and the top and bottom are soft. Edge blur per line (Gaussian width in photo pixels, from the edges of thick strokes): page 578 goes from 1.3 (lines 7-8) to 2.1-2.2 (lines 2-3 and 12-15); page 104 from 1.7 to 2.7; page 394 from 0.9 to 1.4; page 301 is 1.8-2.1 everywhere. The measure is rough (thin strokes bias it upwards).
2. **In the soft zones the blur is not a round smear.** Measured from the page itself it is a sharp core with a tail to one side (in one soft block of page 578: spread about 1.9 by 3.6 px). I believe this is lens coma on top of defocus. It is what paints a grey band along one side of every stroke there, which a threshold then reads as worn or grey ink.
3. **Colour is stored at half the resolution of brightness** (4:2:0 JPEG, then smoothed by the phone). On a sharp red dot the red-ness edge is about 2.2 px wide where the brightness edge is under 1. Reading "red" per pixel therefore smears red shapes and draws false dark fringes round them.
4. **The 12 MP photos render mid-tones differently.** On page 394 a verse-marker bracket reads about a third darker than on the 26 MP photos. I corrected the 12 MP pages with one exponent (1.6) taken from that single marker; this is the least supported number in the work.
5. **Some photos are taken at an angle** (page 104, page 301). Spacing the 15 lines evenly between the frame's top and bottom then cuts through the text.

## How it works

Per text line, on the photo's own pixels:

1. **Paper and inks.** Divide by the blank-paper colour; read the page's own black and red.
2. **Darkness from brightness, red-ness from colour.** The shape of every stroke, red ones included, comes from the brightness (full resolution). Colour only says which ink a stroke is.
3. **Measure the blur where the line is.** A printed plate is two-level (ink or paper). So the blur that turns a trial two-level shape into the photo is a small least-squares problem. Shape and blur are solved in turn, every 320 px along the line. No lens model is assumed.
4. **Undo that blur** with the two-level limits as the only constraint (values stay between paper and ink). This is what reopens small counters and thin strokes that a threshold loses.
5. **One ink decision per stroke, at its centre line.** For each of the four inks a one-dimensional model of a stroke predicts the darkness and red-ness at the centre for the stroke's width. Scores are smoothed along the centre line (a letter has one ink), then every pixel takes the ink of its nearest centre-line point. Three safety rules follow: a piece that is largely solid cannot be a screen; a small piece mostly wrapped by another ink, or a thin tapering end, takes that ink; small free-standing marks are settled by re-blurring both readings (black, grey) and keeping the one that reproduces the photo.
6. **Flat shapes.** Black and red: the recovered field. Grey: one smooth envelope of the dot screen. Pale: one solid pink fill plus a ring of constant width along the sharp outer edge; holes are closed unless the print has an opening there (paper inside, outline round it). Faint blobs (show-through) are dropped.
7. **Outlines.** Sub-pixel contour, corners found at two scales and squared up, then a least-squares spline whose knots are added only where the misfit exceeds the edge noise measured for that line. Long edges are averaged; real small features keep their knots.
8. **Flat page.** Frame found on the photo; map = perspective through the four frame corners plus the bend of each frame edge. Outlines are computed in photo pixels and then moved to the flat page, so the geometry can be improved later without redrawing.
9. **Things that repeat are drawn once.** The verse-marker frame is found by matching, the copies are aligned and averaged with weights that favour sharp copies, the average is tested for mirror symmetry and drawn once; that drawing is placed at each copy. The number inside is traced per copy.
10. **Check.** The drawing is turned back into darkness, blurred with the measured blur and compared with the photo. Places that differ are listed (the viewer's check marks).

## Numbers

Per line (26 MP lines took 26-56 s, 12 MP lines 16-22 s, single process, mostly the blur measurement):

| Line | Blur along the line (px) | Black / grey / red / pale shapes | Curves | Unexplained / extra | Residual on ink |
|---|---|---|---|---|---|
| 578 l.1 | 1.05-1.62 | 131 / 4 / 4 / 0 | 5107 | 3 / 2 | 0.061 |
| 578 l.2 | 1.18-1.93 | 144 / 5 / 7 / 0 | 5521 | 0 / 2 | 0.056 |
| 578 l.3 | 1.30-1.85 | 126 / 3 / 11 / 0 | 5401 | 0 / 0 | 0.054 |
| 578 l.5 | 1.08-1.73 | 103 / 2 / 4 / 1 | 4472 | 1 / 5 | 0.060 |
| 578 l.7 | 0.89-1.89 | 118 / 4 / 13 / 2 | 4805 | 7 / 12 | 0.088 |
| 578 l.8 | 0.91-1.66 | 123 / 2 / 5 / 2 | 5139 | 6 / 5 | 0.075 |
| 578 l.12 | 1.38-1.73 | 87 / 3 / 20 / 0 | 3146 | 0 / 0 | 0.040 |
| 104 l.5 | 1.12-2.03 | 76 / 2 / 9 / 3 | 3381 | 6 / 1 | 0.052 |
| 104 l.7 | 0.99-1.94 | 89 / 0 / 1 / 0 | 4063 | 0 / 0 | 0.062 |
| 7 l.7 | 0.92-1.53 | 97 / 1 / 4 / 3 | 4714 | 0 / 4 | 0.085 |
| 394 l.3 | 1.10-1.28 | 82 / 0 / 4 / 0 | 4652 | 0 / 0 | 0.064 |
| 394 l.7 | 0.93-1.12 | 100 / 0 / 0 / 0 | 4464 | 0 / 2 | 0.091 |
| 301 l.7 | 1.34-1.67 | 84 / 2 / 9 / 2 | 6355 | 21 / 0 | 0.085 |

"Blur" here is the core width of the measured kernel, a different and smaller number than the per-line edge blur quoted above. Shape counts include what shows of the neighbouring lines. "Unexplained / extra" are the check's flags, not confirmed faults; I looked at those of 578 line 8 only (they sat on the verse marker and the pale ra).

**Accuracy test with a known answer** (`src/synth2.py`): a sharp zone of page 578 made two-level, blurred with the kernel measured in a soft zone of the same photo, real blank-paper texture added, then recovered without telling the pipeline the kernel.

| Method | Mean edge error | 95th / 99th percentile | Small openings kept | Shapes kept |
|---|---|---|---|---|
| 50 % threshold of the blurred image | 0.32 px | 1.00 / 1.75 px | 5 of 6 | 38 of 39 |
| Pipeline (blind) | 0.16 px | 0.50 / 0.75 px | 5 of 6 | 39 of 39 |

So by this test the recovery halves the edge error, but one of six small openings was still lost. Your own test said a 1-scan-pixel change (about 1.9 photo px) is always seen at 4x and half of that never; the pipeline's 99th percentile sits under that half, the threshold's does not. The test uses the photo's own kernel and texture, but the "truth" is itself taken from a photo, and real soft zones may hold errors the test does not model.

**Outline fitter** (`src/trace_test.py`): circle within 0.05 px, diamond edges within 0.04 px with its tips kept.

**Verse marker:** 18 copies found in the 13 lines, weights worth about 9 equal copies; mirror test 0.98 left-right and 0.97 top-bottom, so the drawing is made symmetric; 593 curves for the whole frame.

**Size:** 61,220 curves for 13 lines; packed as 1/8-pixel integers, delta coded and deflated: 261 KB, about 20 KB a line. Scaled naively that is roughly 0.3 MB a page and 180 MB for 603 pages, the size of today's page pack. I expect shared drawings for repeated shapes to cut this several-fold (your earlier book pack was about 30 MB that way), but I have only shown it for the marker.

## What you asked for during the review, and what I did

| Your remark | Cause, as I read it | Change |
|---|---|---|
| Grey nun not smooth | I followed the dot screen | one smooth envelope, fitted loosely with far-apart knots |
| Pale ra: black blob at the top, white at the bottom | holes in the pale shape; the ring was drawn round each hole | holes closed unless a real opening; one fill, one ring |
| Verse marker mixes red and pink, not smooth | each blurred copy traced on its own | one master from the averaged copies, placed everywhere |
| Stray grey mark above a word | show-through read as grey ink | faint blobs dropped; small marks settled against the photo |
| (found by me) grey patches inside black letters | a stroke's centre line running through a small counter read the dip as a screen | solid areas can never be a screen |
| (found by me) a grey nun vanished on 578 line 3 | my first show-through rule was too strict | rule now reads the stroke's core, not its blurred edge |

## What is not right yet

- **Soft zones.** Touching dots can merge (the two dots of the red qaf on 578 line 3), diamond corners round off, stroke ends are rounder than the print. On the soft 12 MP page some marks merge. One photo cannot settle these.
- **Red meeting black.** The boundary between the two inks at a join can sit a couple of pixels off (578 line 8, the ya).
- **Grey letter dots** stay round unless the blob clearly shows a diamond.
- **Only text lines and the usual verse marker are built.** The heavy marker (verse 39) is traced per copy; surah headings, the frame, margin ornaments, page numbers are not done.
- **Flattening** has no model of the page curving towards the spine. Line positions are right on the five pages; widths near the spine may be a few percent off. Each line was only checked by eye against its own photo.
- **12 MP tone correction** rests on one measurement.
- **Line assignment** is by slot, so parts of the neighbouring lines appear at the strip edges. A full-page run would not have this.
- **I checked by eye** the places shown in this session (the four you flagged, plus samples of 578 lines 1-3 and 8, 104 line 5, 7 line 7). I did not inspect every word of the 13 lines.

## Second review, 11 November: six faults and where they come from

The owner sent six screenshots of the viewer. I traced each one in the saved results (read-only, nothing rebuilt). Numbers are what my script read; I looked at each of the six spots, not at every item behind the counts.

| Where | What is wrong | Cause, as far as I traced it |
|---|---|---|
| «عليك», page 104 line 5 | pale ya has a white streak and no outline | The ink was read correctly (pale). The test "does this pale shape have a dark outline?" has a fixed limit of 0.55; this ya scored 0.54, so it was drawn by the method for pink without outline. Behind it: on this photo pale pink reads 0.23-0.26 red, against the 0.54 fixed from page 578. The white ring inside the sukun above it is a separate fault, not traced. |
| red mim beside marker 40, page 7 line 7 | broken into pieces | Red reads about 0.55 dark on this photo, against the fixed 0.76. The red shape is cut at half of 0.76, so thin parts fall under the cut. A 45 px piece was also read as pale. |
| red waw, page 7 line 7 | pale head with a hole, red tail | Both parts read alike in the photo (darkness 0.55 and 0.58, redness 0.81 and 0.84). The ink is decided per stroke with page 578's numbers, and this page's red sits close to the "pink without outline" class I added for the marker tips. Nothing forces one ink on a whole letter: the fragment rule stops at 240 px and the head is 699. |
| grey fatha, page 7 line 7 | drawn as a straight bar | The rule for grey diamond dots (draw the four-point shape) fired on a slanted stroke. In the 13 lines it fired 3 times, each time on a stroke of about 6 by 60 px, never on a dot. |
| grey fatha above «لا» | blobby | Grey is a dot screen. From one soft copy I trace the envelope of the dots, which is not the printed shape. |
| page 301 line 7 (12 MP) | lumpy outlines on the whole line | The edge-noise allowance was 0.06 px, its minimum (0.15-0.18 on the 26 MP lines of pages 578 and 104). It is measured from the paper texture, and the 12 MP tone correction (exponent 1.6) is applied first and flattens that texture (0.014 against 0.04-0.06). So every bump was kept: 67 curves per black shape against 30-42 on the 26 MP lines. The photo is also the softest, so I expect round shapes there even with the right allowance. |

Counts by class over the 13 lines: 8 of 972 free-standing letter-size shapes carry two inks (some may be right, where a red letter joins a black one); 5 pink shapes inside text were drawn without an outline, and the print has none; 3 of 61 grey shapes were drawn as four-point bars.

What this changes in the method:

1. **Ink levels are measured on each photo**, not fixed from page 578. The print's inks are the same on every page; the camera's reading of them is not.
2. **One ink decision per symbol.** A free-standing shape is tested whole in each ink against the photo. Inside a joined word the ink may change only at a join.
3. **No rule may invent a shape.** Shapes come from the photo or from averaged copies. The grey-dot rule goes.
4. **The noise allowance is measured before any tone correction.**
5. **Faults are counted by class over all lines.** A fix is done when its count is zero on every line, not when the spot the owner showed looks right. My first round fixed four spots and left the same faults elsewhere.

The forward check did not protect against these: it compares darkness only, with a wide tolerance, so a wrong ink of similar darkness or a too-straight edge passes.

## Third round, 11 November: the process knows what it draws

The owner asked, about a red waw drawn with a pale head: "you know it is a wa so why did you mix the colors? is your process aware of what it is drawing?" The answer was no. The first version saw ink only: strokes, their darkness and their redness. It chose an ink for each stretch of stroke, so one letter could come out in two inks, and nothing in it could say "this is one letter". The earlier handoff had already named this mistake ("assigning colour from noisy ink fragments without semantic ownership"); I repeated it.

The owner also pointed at page 578 line 2, whose first two words sat lower than the rest: "the original photo also has the page bending because the book is old but we should not reproduce this in our book. we should not reproduce imperfections and damage".

What was built (same 13 lines; the first version is kept in `mushaf-scratch/vector-poc/out_v1`):

1. **The line's text** (`text.py`). The app already holds the whole book word by word (`work/mushaf-typeset/book_build/book_2017/pages`, 603 files). I read only what a reader knows: the words of each line, in order, with their text. No box, outline or colour. From a word's text follow facts the drawing can be held to: its joined pieces (a letter that does not join forward ends a piece), how many letters each holds, and how many free marks it carries.
2. **Matching words to ink** (`own.py`). The shapes of a line are sorted into base pieces (on the baseline) and free marks, and the base pieces are matched right to left with the pieces the text asks for; verse rosettes anchor the match. Every mark goes to the word it stands on.
3. **One ink per symbol** (`symbol.py`). A free mark, and a base piece that the text says is one letter, is one symbol: one ink. Inside a joined piece of several letters, a patch of another ink too small to be a letter of that piece is not an ink of its own. The rule acts only where the match is solid (the piece's width fits its letters and its word found all its pieces).
4. **Only the four text inks in text.** The ornament screens (pink without outline, grey inside an outline) belong to rosettes, which are drawn from their master. They are no longer tried on text. This alone removed the waw's pale head: that class had been added for the rosette's tips.
5. **Red measured on each photo.** Red reads 0.58 dark on page 7 and 0.74 on page 578 (fixed before: 0.76). Pink is measured when there is enough of it. Grey letters are too rare on a page to measure safely and keep their fixed level.
6. **Pale text is always one fill inside one outline.** No test decides it. On page 104 the pink fill is so light that only the outline was labelled; the inside of a pale outline is now filled unless it is a true opening (its own outline, paper inside).
7. **A grey vowel stroke takes the outline of a black one** of the same line (`marks.py`): its twin when it has one, as in a tanween. Only its place comes from the grey blob. This assumes the grey stroke and the black stroke are the same glyph, which I believe but have not proven.
8. **The frame is traced into its corners** (`page.py`). The first version sampled the frame's middle and guessed the corners. On all five photos the corners near the spine were off by 8 to 56 px, where the old page curls; the first words of lines near the top and bottom dipped with it. The frame is now followed along its whole length and fitted with a curve that can bend.
9. **The outline's noise allowance is read before the 12 MP tone correction**, and the grey-dot rule is gone.

Numbers over the 13 lines (`python src/dev/class_counts.py`):

| What | First version | Now |
|---|---|---|
| Words whose joined pieces were all found on the photo | not known | 109 of 124 |
| Single letters and free marks held to one ink | none | 785, of which 4 had been read in two inks |
| Pink shapes inside text drawn without an outline | 5 | 0 |
| Grey strokes drawn as four-point bars | 3 | 0 |
| Grey strokes drawn with a black stroke's outline | 0 | 6 |
| Curves per black shape, the three 12 MP lines | 67, 53, 41 | 29, 24, 21 |
| Curves, all lines | 61,220 | 52,643 |
| Packed size per line | 20 KB | 18.6 KB |

The six spots of the second review, by eye on the new drawing: the red waw is one red letter; the red meem is whole; the pale ya of «عَلَيْكَ» is one fill with one outline; the grey strokes over «قَلِيلࣰا» and «وَرُسُلࣰا» have a clean stroke outline; page 301 is smoother but still the weakest line. The first words of page 578 lines 1 and 2 sit on the line.

What went wrong on the way, and what it taught:

- **A wrong match can do harm.** On page 578 line 3 the match took «مَن» (black meem, grey nun) for a single letter, and the one-ink rule turned the black meem grey. I caught it by comparing with the first version. The rule now needs a solid match. A rule that leans on the match is only as good as the match.
- **The match caught my own mistake.** I first read page 578 line 12 with the wrong words (the data numbers text lines only; a surah heading takes two line slots). Six of its seven words were flagged. With the right words, one of nine.
- **Text alone cannot straighten a line.** I tried to measure each line's leftover tilt from its ink. The letters of this script do not share one crisp baseline, and the measure was uncertain by several pixels. I do not move a line on that. The frame fix is what removed the bend the owner saw.

What is not right yet, added to the list above:

- Letters inside a joined word are not told apart one by one. A wrong ink the size of a letter can still pass.
- 15 of 124 words did not find all their pieces (touching words, broken pieces, a few wrong assignments). 31 words are flagged; the mark counts behind most flags are rough, and I have not checked the flags one by one.
- Only vowel strokes are shared so far. Other grey and pale marks are still traced from one soft copy.
- Lines are not yet set on one exact baseline; a tilt of a few pixels across the page can remain.
- The vector stage now takes 15 to 35 s a line (three readings of the ink).
- I looked at the six spots, the bend, the «مَن» step back, the pale letters of pages 104 and 578 and one 12 MP line. I did not inspect every word again.

## Fourth round, 11 November: learning to write, then writing

The owner asked: "what if you use the pictures to learn how to write and then write from scratch?" As I read it: the photos teach the print's own alphabet (every mark, dot, digit and letter form as one clean drawing), and each page is then written from that alphabet alone. None of a photo's ink reaches the page, so its damage, blur and bends cannot either. It is the end point of "draw each repeated shape once", said better.

First test, on the part that needs no cutting: every shape that stands free on a line (`learn.py`).

My first version averaged the copies of a shape. The owner refused that, on a small meem learned from four worn copies: "the mim you learned here has ink damage, every symbol you learn should not have traces like that", and "use the sharpest pictures, dont average because averaging means taking in damaged ink and blurry pictures". They are right: an average takes in every soft and worn copy, even at a low weight. So learning is now choosing, not blending:

1. Collect every free-standing one-ink shape of the 13 lines, each as a window of recovered darkness on the flat page.
2. Group the copies of the same shape (a copy joins a group when it is 95.5 % alike after a small shift). An averaged window is used here only to tell which copies belong together.
3. The drawing of a group is taken from ONE copy: the sharpest one that the other sharp copies vouch for. The witnesses are the sharpest quarter of the group (3 to 12 copies); where a copy differs from what they agree on over more than 2 px2, it is worn or dirty and is passed over. No ink of the witnesses reaches the drawing.
4. A shape is refused when none of its copies is both sharp (camera blur under 1.3 px) and clean. Its copies stay traced until a better copy is seen.
5. Write every copy with its group's drawing. Only its place and its ink come from its photo. Grey copies, and free shapes that had been traced in two inks, take a drawing but do not teach it.

| What | Result |
|---|---|
| Free-standing shapes on the 13 lines | 919 (17 grey, 8 that had been traced in two inks) |
| Shapes learned, each from its sharpest clean copy | 18 |
| Shapes refused for want of a sharp clean copy | 20 (81 copies), the small meem among them |
| Shapes seen fewer than 3 times | 72 |
| Shapes written from a learned drawing | 733 of 919 (80 %); 65 % of all shapes, 32 % of the ink |
| A copy's own edge against its learned drawing | 0.31 px mean; 0.71 px at the 95th percentile of a typical copy |
| Packed size of the 13 lines | 246 KB traced; 170 KB written, plus 4 KB for the drawings, stored once |

The 18 learned shapes (picture: `mushaf-scratch/vector-poc/view/alphabet.png`; also in the viewer): the vowel stroke in its cuts, the diamond dot, the joined pair of dots, damma, sukun, shadda, alif, small alif, hamza, the round dot, the digits 1, 2, 3. The big groups draw copies from all five pages. I saw no group that mixes two different shapes.

**Is it better, and what does it fix?** (the owner's question)

| Fault | With written shapes |
|---|---|
| Two inks in one symbol | Cannot happen: a written shape is one drawing in one ink. The 8 free shapes that had been traced in two inks are covered when they match a learned shape. |
| Ink damage, lumps, blur, soft pages | Gone for written shapes: every copy is the same drawing, taken from a sharp clean copy. |
| Blobby grey marks | Grey copies take the black drawing: 13 of the 19 grey shapes. |
| Wrong ink for a whole shape | Still possible: the ink is read from each photo. |
| Baseline, words at uneven heights | Not fixed. A shape's place is still copied from its photo. |
| A tilted line | Not fixed, for the same reason. |
| Stray marks | Not removed, though a free shape that matches nothing learned could later be flagged. |
| Joined letters (68 % of the ink) | Not covered: still traced. |

**The baseline test that failed.** Writing from scratch should decide the place too: a letter that stands on the line sits at the same height in every copy, so a line written by that rule is straight by construction. I tried to solve each line's height and tilt together with each shape's height on the line (`place.py`). With free shapes only it does not work: a line holds 2 to 13 shapes of steady height, they disagree by about 4 px, and several tilts came out absurd (over 100 px across the page). It is not applied. It needs the joined pieces: about twenty shapes of known height on every line.

What I take from the round, with the doubt it deserves (13 lines, five photos):

- **The idea holds for free shapes.** One drawing fits every copy within about 0.3 px, under what the owner's own test called never visible (half a scan pixel, about 0.95 photo px).
- **A joined piece is a free shape too.** In the averaged version «لله» grouped as one shape from 4 copies, with no cutting. Much of the book may be learnable piece by piece. I have not measured how much: 13 lines hold too few repeats, and none of those four copies was sharp and clean enough to be kept.
- **Thirteen lines are too few to learn from.** 20 shapes were refused and 72 seen too rarely. The book has thousands of copies of each; the sharpest clean one will be far better than the best of four.
- **A learned drawing is one real copy**, so it carries that copy's small unevenness. That is the price of not blending, and it shrinks as more pages offer sharper copies.

Not done: pale free shapes (fill plus outline), and everything joined.

## Fifth round, 11 November: whole pages, the owner's ruler, and ruling the lines

The owner asked why written shapes do not fix the tilt: "if you learn the letters and words from flat pages, or even from the same page but from its flat part, why would the word or letter at the edge suffer from tilt?" The answer: the letter itself does not suffer, it is the same upright drawing everywhere. What suffers is where it is put, because each shape's place was still copied from its photo. Place has to be learned or ruled as well.

**All 15 lines of the five pages** were run (75 lines; `src/run_pages.sh`). The viewer still shows the 13 lines; the others teach.

| What | 13 lines | 75 lines |
|---|---|---|
| Free-standing shapes | 919 | 4,827 |
| Shapes learned, each from its sharpest clean copy | 18 | 44 |
| Shapes refused for want of a sharp clean copy | 20 | 74 (545 copies) |
| Free shapes written | 80 % | 82 % (3,973) |
| A copy's edge against its drawing, mean | 0.31 px | 0.39 px |

**The owner's ruler measurements** (page 578), against the photos:

| Measure | Ruler | From the photos |
|---|---|---|
| Outer frame line to outer frame line, height by width | 218 by 142 mm | the outer line sits about 150 px outside the thick inner line, so 4,828 by 3,137 px: 22.15 and 22.09 px per mm, the same within 0.25 % |
| Baseline of line 1 to baseline of line 15 | 189 mm, so 13.5 mm a line | 299.7 px a line, 13.55 mm |
| Outer top line to the foot of an alif on line 1 | 17.5 mm and 17.0 mm (two alifs) | about 17.4 mm (17.8 from the first 13 lines alone) |
| Outer top line to the foot of an alif on line 15 | 206 mm | about 207 mm |

So the frame's proportions, the line pitch and the place of the first and last lines are confirmed within what a ruler reads. One page px is about 0.045 mm. The two alifs of line 1 differ by half a millimetre on the ruler; the pixels say the same (alif feet differ by up to about 10 px from word to word). In this print the letters do not all stand at exactly one height, so no single letter can serve as the ruler for a baseline.

**Ruling the lines** (`grid.py`). In the print the 15 baselines sit on one even grid. Measured against that grid with the verse rosettes, the flattened pages are still off by 17 to 32 px from one part of a page to another (page 578: 19 px). The warp is smooth over the page, so I tried to read it from the rosettes and undo it:

| Page | Rosettes found | A hidden rosette is predicted within (median) |
|---|---|---|
| 578 | 25 | 3 px |
| 7 | 11 | 5.5 px |
| 301 | 10 | 5 px |
| 104 | 8 | 7 px |
| 394 | 5 | 16 px |

That is not good enough. The rosettes are too few, and no learned letter qualified as an anchor of steady height. The ruling is applied on page 578 only, where it brings the rosettes from up to 19 px off the grid to about 3 px; the other four pages are not ruled. The first attempt (`place.py`: each line's tilt from free letters) was worse and is not used.

What I take from it: the tilt is real (it is not "a few pixels", as I wrote before), the owner's remedy is right, and the rosettes alone cannot carry it. A page has about 300 joined pieces; each gives a rough baseline point. All of them together, with the rosettes, should fix a page's warp far better than 25 rosettes can. That is the next test.

## Sixth round, 11 November: an alphabet for joined letters, and five whole pages

The owner set a goal for the session: "build a complete alphabet and build a larger POC. there has to be No remaining issues for the POC to be considered done." And, with the book in hand: the lines are the same distance apart on every page, words stretch in or out to fill a line, and the baseline "varies sometimes by one millimeter".

This round is not finished by that standard. What follows is what was built, what it measures, and what is still open. Everything is my own measurement on five pages; I may be wrong in places.

### What was built

| File in `mushaf-scratch/vector-poc/src` | Role |
|---|---|
| `parts.py` | cuts every traced shape into parts at its joins |
| `harvest.py` | reads the sharp middle lines of more photos to teach the alphabet |
| `alphabet.py` | groups the copies of each part and keeps one drawing for it |
| `write.py`, `byphoto.py` | choose what writes a part |
| `compose.py` | writes a page: drawings, own ink, inks, ruling, rosettes; asks the photo where written and traced differ |
| `rule.py` | measures a photo's bend from the joins and takes it out |
| `checks.py` | counts the fault classes |
| `build_viewer2.py` | the viewer `MUSHAF_VECTOR_POC.html` |

### What I found about the print

1. **Between two letter bodies a joined word is a plain flat stroke**, about 13.8 px (0.6 mm) thick. Cutting there gives letter parts and joins. A join has no shape to learn.
2. **The print does not reuse one rigid drawing per letter.** The same letter group comes in many slightly different versions: about 3 % wider or narrower, a tail a few pixels longer. The difference is per shape, not per line or per page (a per-line factor explains little of it). Earlier work on this book reached the same reading from the scans. So exact reuse leaves a long tail: in 399 lines, 6 % of the parts, holding 19 % of the ink, were seen once.
3. **Words do sit at slightly different heights.** Joins of neighbouring words differ by about 4 px (0.2 mm) on the same line, which fits the owner's remark. The photo's bend is the smooth part the readings share: 34 to 66 px across a page.

### How a page is written now

- A part takes a learned drawing when one is the same shape. "The same" is tested after taking out a small tilt and stretch (the page's bend at that place), the weight of the ink (a soft photo fattens strokes by a hair), and, if they still differ, a smooth bend of at most 4 px. What is left may not exceed a hairline.
- A drawing is always one copy: the sharpest one that another copy agrees with. Evidence A: a sharp copy (blur under 1.3 px) that another sharp copy matches to a hairline without bending. Evidence B: the sharpest copy of its group, matched by softer or bent copies only.
- A part seen once keeps its own traced ink. Joins stay as traced.
- Rule that held: the written page is never worse than the trace. Two things I tried broke it and were dropped: rebuilding joins as flat quads (wedges at the joins) and fitting small learned pieces inside a shape (blocky seams).
- Each line moves onto the ruled grid as one, marks with their letters. Each shape is turned back by the page's tilt at its place.
- The rosette is drawn from one sharp copy (page 337, line 9). Its grey and pink parts are printing screens and are read as tones; its outline is one even stroke of 3.2 px.

### Numbers (73 text lines of pages 7, 104, 301, 394, 578)

| | |
|---|---|
| Lines read to teach the alphabet | 399 (87 pages) |
| Parts in those lines | 35,416 |
| Drawings learned | 1,727 (753 evidence A, 974 evidence B) |
| Ink of the five pages from a learned drawing as it is | 57 % |
| From a learned drawing, bent | 20 % |
| Joins | 5 % |
| From the shape's own trace | 18 % (6 % of the ink on a soft part of its photo) |
| Bend taken out, tested on hidden rosettes | 2.5 px typical, 6.5 px for 95 of 100, worst 15 px (page 394, top corner) |

### Faults my own checks found and that are fixed

- A copy longer than its reference's canvas was compared without its ends, so some alifs were drawn 15 px short. A copy that does not fit is now refused.
- The canvas was centred on the ink's middle but sized from the box, so long tails were cut. It is now sized from the ink's middle to every side.
- A drawing's stub could end short of the copy's and leave a gap in a word. The hand-over to the copy's own stroke is now gradual over 6 px.
- My first ornament test took about 50 large words for medallions and left them out. It now asks for a ring round a clear field.
- Comparing written and traced lines after ruling mixed up turning and shearing and listed 179 false places. They are now compared where the photo has them: 47 places, 17 of which the photo speaks against.

### What is still open

Counts from `python src/checks.py --list` when this was written. They move with every run.

| Check | Open |
|---|---|
| Each shape written exactly once | 0 |
| Written against traced, judged by the photo | 17 (12 on page 301) |
| One ink for one symbol: two inks not parted by straight cuts | 7 |
| Small free shapes that no learned drawing writes | 10 (all on page 301) |
| Words whose mark count differs from a rough expectation | 98 of 661 |
| Lines off the ruled grid | 1 (the top corner of page 394) |
| Pale letters without fill or ring | 0 |
| Rosettes missing | 0 |

- **Page 301 holds most of it.** Its photo is 12 MP and soft all over (blur about 2 px). Thin strokes come out of the tracer in pieces and small rare marks come out lumpy; no learned drawing explains them, so they are drawn as traced. A sharper photo of that page is the plain remedy; the owner offered retakes.
- **The mark counter is rough.** It does not name each mark, so most of its 98 flags are probably false. Twelve reviewers looked at every line and at every flagged word against the photo; their findings are in the session, not yet all worked through.
- **18 % of the ink is still each shape's own trace.** Such a shape has no second copy to vouch for it. Reading more of the book shrinks that share: it was 32 % before the canvas fix and 41 % with 195 lines and no bending.
- Surah headings, the basmala under them, the page frame and the hizb medallions are not drawn.

## Seventh to ninth rounds, 11 November: new photos, the owner's review, a faster relearn

These rounds changed more than the earlier ones. The numbers are from the runs of the evening of 11 November; they move with every run, and several of the rules below rest on five pages only.

### New photos

All five pages are now drawn from photos the owner took that day (`mushaf-scratch/vector-poc/retakes/`): page 301 from the 12:24 photo (50 MP, blur 0.7 to 1.1 px, the sharpest so far), page 394 from 13:14, pages 7, 104 and 578 from 15:31, 15:39 and 15:40. Strong light did more for sharpness than megapixels did. With them the share of own ink that sits on a soft part of a photo fell from 2.0 % to 0.0 %.

### What was built in rounds seven and eight

- **The verse rosette and the eighth marker are drawn, not traced** (`rosette.py`, `wheel.py`). Their few lengths are fitted to one sharp copy; two rosette drawings (grey with pale pink, and all dark after a surah's last verse) and one wheel whose pink cells are counted on each copy. This was the owner's idea.
- **Letters stay whole.** A join is cut only where it lies on the ruled baseline, so the flat bottom of a bowl (qaf, nun, sin, ya) is no longer taken for a join (`parts.py`). This was the cause of the "stray ink" at letter tails in the owner's review.
- **One smooth drawing per letter.** Outlines are cleaned of what the photo adds (`clean.py`); two drawings of one letter are merged and the better kept; the merged ones stay as a last resort.
- **Straight lines, true widths.** Each line is straightened on its own after the page's bend is taken out (`rule.py`), and the photo's squeeze across the page is measured from the letters and taken out (`squeeze.py`).

### The ninth round

**The relearn was slow for a reason I had not measured.** The owner asked whether the graphics card could speed it up. A profile (`scratchpad` runs, recorded in the session) showed 60 % of the time in one step: fitting a copy on a reference (ECC) on a grid three times finer than the softened shapes need. On the coarse grid the fit costs an eighth; on 626 real pairs the two fits differed by 0.011 px at the median and gave the same verdict for 624. Grouping the alphabet from scratch fell from 747 s to 330 s (33,996 copies, 4,003 groups; before, 34,035 and 3,995), and the chain after it (rosette poses, squeeze, five pages, checks) from about 40 minutes to about 5. A relearn now also keeps the groups of lines that did not change.

**The graphics card does not help this job today.** The CUDA build of PyTorch is installed apart from the Python install's CPU build, in `C:\Users\barou\pylibs\torch_cu126` (the owner asked for the C drive). I wrote the next largest step, the likeness search, for the card (`src/card.py`). On 24,602 real pairs it gives the same answers (likeness within 0.00001), and grouping 8,000 copies with it gives the same 1,260 groups to the last copy. But it takes 2.3 ms a copy on the card and 2.25 ms on the processor in the same batched form, and end to end 101 s against 95 s for the plain threads. The job is many small transforms, held up by their number, not their size. Windows also showed the card nearly full (10.6 of 12 GB, 5.9 GB of it the owner's own server). So it stays off (`VPOC_BATCH=1` or `VPOC_CARD=1` turn it on). The step that would suit the card is the photo stage (50 MP remaps, 60 to 90 s a line); I have not measured or ported it.

**The drawing of a letter is the copy its fellows agree with.** Each sharp copy is laid on up to six others; a knob or hook that only one copy has shows against all of them and rules that copy out.

**Grey marks and the other side's ink.** The sharper photos brought out soft grey shapes all over pages 104 and 578. I looked at every one on the photo. What I found, and I hold it with some doubt because it rests on five pages:

- Real grey marks exist and are drawn forms: the second stroke of a tanwin, a small waw, the diamond dot of a grey letter, a shadda. The smallest is the dot, 208 px2 and up.
- The soft shapes are the ink of the leaf's other side showing through, or dirt. One on page 301 is plainly a fatha slanting the wrong way: a mirror image.
- Darkness does not tell the two apart. Real grey ink read 0.25 to 0.75 of black over its paper, depending on the light on that part of the page; the shadows read 0.28 to 0.48. Nor does the alphabet: it has a small round dot (96 black copies) that any blob matches.
- So the rule is by size and form: a free grey shape under 165 px2 is left out, whatever drawing its silhouette found; a larger faint grey mark is put to the photo itself with the alphabet's well-known forms, because its trace is often a part of the mark or a fat blob. Two grey shaddas on page 104 that had been drawn as a leaf and as a bar are now shaddas.
- 50 shapes are left out on the five pages. Each was looked at on the photo and is filed in `src/reviewed.json` with what it is; the picture sheets are in `mushaf-scratch/vector-poc/review/2026-11-11/`.
- The sure test is physical: the other side of the same leaf, mirrored. It needs photos of pages 8, 103, 302, 393 and 577.

**Pale marks.** The tracer can keep a pale mark's dark ring and lose its pink fill, so the mark was drawn as a hollow black ring (the owner's point about the ra of amri; pale shaddas, a pale sukun and a pale stroke had the same fault). Where a ring's inside reads pink on the photo, ring and inside are now pale ink, whatever the ring's thickness. A learned drawing that takes a pale mark's place is fattened to the pale copy's weight (a pale shadda covers 772 px2, the black one 620). Where a black letter joins a pale one, the black ends where the pale fill begins. The owner then saw a gap in a restored shadda's ring: the outline cleaner had cut 14 px2 out of it. Ring and fill are now drawn from the cleaned pale shape and not cleaned again, and the cleaner can no longer open any closed ring or part a shape (`clean.whole`).

**A second look by the photo.** After a line is written it is laid on the photo; a part whose learned drawing the photo speaks against goes back to its own trace, and the line is written again. This closed the merged red dots, a short red tip and a bump on a black letter.

### Numbers after the ninth round (73 text lines)

5,276 shapes, 6,545 parts, 661 words. Ink: learned as is 50 %, learned and bent 28 %, own trace 20 %, joins 3 %. Evidence A 61 %, B 16 %. 24 shapes written by asking the photo, 50 left out, 23 learned drawings refused by the photo. The alphabet: 874 drawings kept (346 with a sharp copy that a sharp witness vouches for), 767 lesser versions.

| Check (`python src/checks.py --list`) | Open |
|---|---|
| Each shape written exactly once | 0 (1 looked at and filed) |
| Written against traced, judged by the photo | 0 |
| One ink for one symbol: two inks not parted by a straight cut | 5 |
| Small free shapes that no learned drawing writes | 1 (a red dot on page 301 line 8) |
| Words whose mark count differs from a rough expectation | 92 of 661 |
| Lines on the ruled grid | 5 (hidden rosettes predicted 13 to 21 px off, three on page 578) |
| Pale letters whole, rosettes found, ornaments drawn | 0 |
| Nothing left out unseen | 0 (50 looked at and filed) |

### What is not right yet, as far as I know

- The proof of concept is not done by the owner's bar ("no remaining issues"): 103 check items are open, 92 of them from the mark counter, which is still rough.
- I did not look again at the owner's points on page 578 after its new photo, nor at the tail of «بغير» on page 301, nor at the alphabet page. The owner reviews next.
- A pale mark's ring is drawn 1.6 px wide and dark; the print's looks thinner and lighter.
- 20 % of the ink is still each shape's own trace, and red own traces are rougher than black ones.
- The five ruled-grid items came with the new photo of page 578, which is more bent (62 px across the page).
- Headings, the frame and margin signs are not drawn.

## Tenth round, 11 November night: the process begins to know what it draws

The owner asked where the bottleneck is, and then put the answer better than I had: the process should know what it is drawing, or every flaw of a photo becomes a new shape and the whole book is out of reach. The measurements of this round agree.

**What the unlearned ink is.** I looked at the parts that still keep their own trace (`mushaf-scratch/vector-poc/review/2026-11-11/own_parts_largest.png`). They are not rare letters. They are chunks of two to four letters that the cutter left whole, nearly all with a kaf or with letters that join under an overhang. A chunk is one "part" to the alphabet, seen once, never learned.

**The cutter.** It cut a word only where a column of it holds a single stroke, so a join under another stroke (a kaf's arm, a leaning lam, the head of an ain) was never cut. It now cuts there too, when the stroke under the overhang is plain, lies on the ruled baseline, and the cut parts two letter bodies (`parts.py`). After a relearn the own-trace ink fell from 20 % to about 16 %. That helps; it does not decide the matter.

**Names.** `src/names.py` gives a drawing a name where ink and text can be tied without doubt. So far: the last body of a joined word, named by the word's last letter. Each such copy votes; 36 drawings were named from 971 copies (final alif, mim, nun, ha, lam, ya and others). The five drawings named "final nun" are the ones the photo scored best at the grey nuns, without my telling either.

**Written by name.** A grey letter at the end of a word, whose own trace found no drawing, is written from the drawings named for its letter; the photo chooses the version, the width (0.95 to 1.10) and the place. A nun's dot is found on the photo and drawn with the dot. Grey ink turned out to be a fine screen of black (cross-hatch, visible at 4x on the 50 MP photo), which is why grey traces are fat and lumpy.

**The dot is drawn, and there are two dots.** The owner: "all dots in the book are diamonds", and later: letters carry diamonds, Quranic signs carry round dots. Measured:

- The letters' dot: read on the photos of its 16 sharpest copies, it is a square standing on its corner, 20 x 20 px, turned 10 degrees, edges slightly bowed (the reading was tested on known shapes and found them again exactly). Over all its copies the traced dot is one size, about 21 x 21 px, whatever the page, the ink or the blur.
- The round dot: 457 copies, a circle of radius 11.75 px.
- The alphabet had merged the two (twin merging bends one form onto the other, and 4 px of bending turns a circle into a diamond) and kept a 25 x 21 px blob between them. `src/dots.py install` now puts a drawn diamond and a drawn circle in the alphabet. On the five pages 522 dots are diamonds and 78 are circles, and the photo check objects to one of the 600.
- The photo check is what found the round dots: it refused the diamond 74 times, and the refused places were all round.
- The two-dot mark did not fit two diamonds well (0.887) and is still a traced drawing.

**Smaller fixes.** A straight cut between two inks no longer clips a far tip of the first letter (the red tip of a ya in the owner's screenshot). Word mark counts are taken again after shapes are left out.

**The two-dot mark** is two of the same diamond, a little larger (half-diagonal 12.5 px), 21 px apart, the right one 2 px higher. The first reading gave 0.887 because a neighbour's ink stood in the window; with every other shape taken off it lies on the photos at 0.973. The module was rewritten for this (`src/dots.py`: the dot, the pair and the round dot are read and drawn the same way). The three-dot mark is not drawn yet: I have not found its drawing for sure (my first two guesses were the shadda and the hamza, and the reading rightly scored them 0.66 and 0.62).

**The census: what the whole book asks of the alphabet** (`src/census.py`, from the text alone). 603 pages, 77,425 words, 322,534 letter bodies. By letter skeleton and place in the joined piece there are 58 forms; if a form also depends on the next letter, 431. The five pages of this proof of concept hold 275 of the 431, and those are 96.9 % of all letter bodies of the book. 16 forms occur once or twice in the whole book. 47 pages (the five included) show every form at least once; the first to photograph would be 239, 567, 446, 108, 521, 107, 112, 95, 164, 36. So the type is small and finite; my alphabet's 4,000 forms are chunks and photo variants.

**Naming every body** (`names.name_all`). Where a word's bodies on the photo and its letters in the text count the same, they pair off in order, and each copy votes for its drawing's name. That is so in 1,025 of 3,508 words (29 %; the others hold uncut chunks or over-cut letters). 79 drawings took a name (70 % of at least 3 votes agree), for 35 of the 58 forms, and the votes are clean: lone alif 221 of 244, final alif 204 of 215, first mim 141 of 160, first fa 132 of 138. These names are not used for writing yet, except the word-final ones.

### Numbers after the tenth round

5,272 shapes, 6,771 parts. Ink: learned as is 50 %, bent 29 %, own trace 15 %, joins 5 %. Open check items: 91 (83 from the rough mark counter, 3 two-ink cuts, 5 ruled-grid items).

## Eleventh round, 11 November late evening: every mark by name, and the owner at the book

This round carried the owner's thought ("the process should know what it is drawing") from the dots to every mark. Along the way it found four faults in my own earlier work that no check had caught. The numbers are from the runs of that night; I hold the rules with some doubt, as they rest on five pages and 75 part-pages.

**Tried and dropped: cutting the unlearned chunks where the alphabet knows a side.** One cut in 55 chunks on page 301 (`src/dev/dropped/split.py`). The picture of what stays unlearned (`mushaf-scratch/vector-poc/review/2026-11-11/unlearned_p301_1.png`, `_2.png`) corrects what I wrote in the tenth round: it is mostly not chunks of common letters. It is letter groups the type sets as one form (lam with ya, ha with ra, ain with lam), and single letters in a rare version (an initial kaf whose arm is 20 px longer). More pages are what teaches those.

**The text names every mark** (`src/inventory.py`). The text says what each word carries: a ba has a dot under it, a fatha is a stroke over its letter, a tanwin is two shapes. On every page the free marks found are paired off, one to one, with the marks the words near them ask for (a mark over the line never answers one asked for under it; a mark between two lines may answer either line, so a page is paired as a whole). A drawing's name is what its copies are paired with; pairing and names are improved in turn until they hold still. No name is given by hand. On 64 pages with 2,756 words and 16,953 marks the main kinds come out with 1 % of marks unanswered (fatha, dot, two dots, sukun, damma, shadda), and the names agree with what I see on the drawings: the stroke (fatha, kasra and both strokes of a tanwin), the dot, the two-dot mark, sukun in four versions, damma, shadda, hamza, dagger alif, madda, the round dot, the small mim, the pause signs with their dots.

What the pairing taught about this print (each seen in the counts, then on the photos):

- The three dots of tha and shin are a two-dot mark and a dot over it: two shapes.
- A wasl alif carries its own small tick (top, middle or bottom, for the vowel before it) as part of the alif, and a round dot whose place follows the code point in the text (U+06EC high, U+06EA low), not the vowel.
- A hamza or a small mim on a letter with a kasra stands under the line with it. A shadda with a kasra may stand under its letter.
- Under a final ha or ain a kasra or kasratan stands inside the bowl, at the height of the baseline: "under the line" begins higher there than elsewhere.
- The digits in the rosettes are Western digits.

**The mark check is exact** (`inventory.check_page`, row "Every mark the text asks for" in `checks.py`). It replaces the count per word. Each item is one named thing at one place: a mark the text asks for that no shape answers, a shape no word asks for, a mark answered by a shape that is another mark. The first run on the five pages turned 83 rough flags into 40 items, and after the fixes below into 5. Looking at the 40 on the photo showed real faults that the count had hidden: grey dots drawn as blobs, the grey second stroke of a tanwin drawn lumpy, a damma that had copied a pen hair lying across it, a pale sukun drawn as a filled oval (its inner ring and hole lost), a 25 px2 speck written as a black dot from a "drawing" that 53 specks had taught.

**Marks are written by name** (`compose.py`). A free shape that the pairing takes for a certain mark, and whose own trace found no drawing, is put to the photo with the drawings of that mark only. Knowing the mark lowers the bar: the drawing need not beat the shape's own trace (a trace follows whatever lies on the paper), it has to lie well on the photo (0.85; 0.72 for grey ink). A pale mark, whose trace is the filled silhouette, takes the drawing whose filled silhouette covers it best, and is drawn in pale ink with that drawing's own openings. A free shape under 120 px2 that no word asks for is left out, on record. Shapes written by asking the photo rose from 19 to 80.

**A mark does not touch its letter.** I asked the owner two questions with pictures at 8x: does the round dot under the wasl alif of page 7 line 1 touch the alif, and does the hamza on the alif of «أمري» (page 301 line 14) touch it. Both answers, with the book in hand: no, "there is a hairline". The photo's blur closes that hairline, my trace then joins mark and letter by a neck, and the mark becomes nobody's: the check lists it as a missing hamza. `inventory.py unmerge` finds, for every mark asked for and not answered, a shape of that word (or of the words beside it, because the tracer lays words on shapes roughly) that is a letter with that mark run into it, by a narrow neck (`parts.neck_split`) or by the mark's own drawing lying inside the shape and standing out of it (`parts.template_split`). The hairline is cleared before the line's shapes are found, and letter and mark are then learned and written each on its own. 11 marks were parted on the first run, 6 of them on the five pages.

**Pale letters.** Measured across ten pale strokes of page 104: the dark ring is 2 to 3 px wide, not thinner than my 1.6 px as my eye had told me (on a blurred photo a thin dark line looks thinner than it is). I drew a pale fatha and shadda three ways beside the photo and asked the owner which is the book's (`review/2026-11-11/pale_three_ways.png`). The answer was B: 0.6 px slimmer than the trace, with a 2 px ring. So pale shapes are now drawn that way (`W_O`, `PALE_SLIM` in `compose.py`). My own pick had been the third.

**Faults of my own earlier work, found this round:**

- *Six harvested photos were read upside down.* The book lay the other way up and the files' orientation tag says "normal". Their dammas, shaddas and hamzas had become drawings of the alphabet. `inventory.py collect` now reports any page whose marks stand mostly under the line. I had set the six aside; the owner asked "why not rotate them?", and was right: they are read again turned half a turn. (My first re-read did not turn them: the rotation is counted in quarter turns and I had passed 180. The option takes degrees now.)
- *Thirteen harvested photos were named for the wrong page.* The harvest told a photo's page from one line's joined pieces against five candidate pages. `src/dev/whose_page.py` (the named marks of each line against each candidate page's text) found ten, and `src/dev/which_page.py` (every candidate on all four lines, a word counting only when its pieces and its marks both fit) found three more among the turned ones, on which the old test had failed even the right way up. On the right page about 30 of 35 words fit, on any other 4 to 8. The harvest now uses that test. Six more photos are poor reads and are set aside (`out/unsure/`). The shapes learned from a misnamed page were real print; what suffered was everything that reads the words.
- *A madda was cut in two.* Its flat middle looked like a join to the cutter: 27 marks in 351 lines were written as two halves. A shape that ends 25 px clear of the baseline is a mark and is never cut (`parts.py`, `OFF_LINE`).
- *A line far off the page's smooth bend was never straightened.* The top line of page 104 stood 12.7 px off, and its left end 25 px (seen on the photo, `review/2026-11-11/ruled_p104_L01_before.png`). My first repair made other lines worse (it started from the middle of all of a line's readings, and the first cutting's readings hold bowl bottoms 45 px under the line): page 578 line 10 went 23 px off. The direct measure caught that within the hour.

**The ruling as it stands** (`rule.py`). The page's smooth bend from the joins and the rosettes; each line's own leftover from the joins near that surface (a line with too few of them is found where its readings lie densest); then two readings of the line's own ink vote on that curve: the line's ink profile and the densest row of its ink followed along the line. Neither is as fine as the joins, so they do not rule; where both lie more than 10 px off the joins' curve on the same side, and the line has ink there, their middle is taken. Last, each line is moved onto the level where the joins of the second cutting lie densest (`rule.py --refine`). After that all 370 lines with 8 joins or more lie within 1.7 px of their ruled baseline (95 %), the worst on the five pages 1.9 px. A rosette hidden from the ruling is predicted within 12 px everywhere except at the very end of a line, where nothing else holds the line's end; those are no longer counted as faults (the ruling the page is written with has the rosette).

**Two checks were replaced because they measured the wrong thing.** The count of joined pieces per word laid words on shapes by their widths and flagged 37 words; the eight I looked at on the photo were all drawn right (`review/2026-11-11/pieces_flags_looked_at.png`). The pieces are now counted line by line on the letter shapes themselves, with the parts that may stand free (a lam-alif's alif, a ta's stem, a kaf's arm or inner mark, a hamza on the line). The two-ink check asked for one straight cut; it now measures how long the two inks border each other inside a part (a cut across a stroke is a pen's width).

### Numbers after the eleventh round (run finished 23:57 on 11 November)

375 lines read (the five whole pages and lines 6 to 9 of 75 others). The alphabet: 757 drawings kept, 284 of them with a sharp copy that a sharp witness vouches for; 6 % of the parts (17 % of their ink) were seen once. On the five pages: 73 text lines, 5,278 shapes, 6,774 parts, 661 words. Ink: learned as is 52 %, learned and bent 28 %, own trace 14 %, joins 5 %. 83 shapes written by asking the photo, 51 left out (each looked at and filed), 30 learned drawings refused by the photo. Across all pages 27 marks were found run into a letter and parted.

| Check (`python src/checks.py --list`) | Open before the round | Open after |
|---|---|---|
| Each shape written exactly once | 0 | 0 |
| Written against traced, judged by the photo | 0 | 2 |
| One ink for one symbol | 3 (not one straight cut) | 3 (inks bordering over more than 48 px; other places than before) |
| Marks against the text | 83 words (rough count) | 4 named items |
| Joined pieces | (in the 83) | 1 line |
| Lines on the ruled grid | 5 | 0 |
| Nothing left out unseen | 0 (50 filed) | 0 (51 filed) |
| In all | 91 | 10 |

### What is still open after the eleventh round

The ten items, each looked at on the photo (`mushaf-scratch/vector-poc/review/2026-11-11/`):

- The red mim of «ثمّ» on page 578, lines 5 and 7: the black stroke of the tha runs along the top of the red mim's head (the two inks border each other over 91 px). This is the owner's sixth review point ("the mim is so much uglier than the real book"); the new two-ink check is the first to catch it. Cause: the one straight cut between two inks is taken across the direction that parts the two inks best, and for two letters stacked on a slant that is along the stroke.
- A grey final nun on page 104 line 1 is drawn with a black patch at the bottom of its bowl: the darker grey there was read as black.
- The grey nun of «مَن» on page 578 line 3: its dot is parted from the bowl now, but dot and bowl each keep half of the neck as a spur, and the dot is not drawn as the diamond, because the tracer had laid the word's box 150 px off and the pairing does not find the dot's word.
- The hamza of «أمري» on page 301 line 14 still sits joined on its alif (the meeting is broad, and the drawing test did not find it).
- A 19 px2 blob written under a stroke on page 104 line 2, and a tooth drawn 57 px2 fatter than the photo shows on page 7 line 15.
- Page 394 line 10 holds 19 letter shapes for 20 joined pieces: two pieces run together, or one is missing. Not looked at yet.

Not checks, but known:

- The owner's ten review points of the afternoon (baseline of page 578 line 2; stray ink at the red qaf's tail and at the red letter of the next word on line 3; the pale kasra of the alif of «المساق»; red on the first tooth of a sin on line 6; the mim of line 7; the grey nun and the fatha of «لدنّا» on page 301; «أمري»; the tail of «بغير»; the ra, mim and waw of the alphabet page) have not been gone through one by one on the new pages. The sixth and eighth are among the open items above.
- 14 % of the ink is still each shape's own trace.
- Where a pale letter ends in a point, the two sides of its ring run into a dark tip that is larger than the photo's.
- The check of joined pieces is by line and lets a line hold up to as many extra shapes as it has parts that may stand free; two letters of neighbouring words run together by the trace can pass it.

## Twelfth round, 12 November after midnight: the page laid on its photo

This round began with the ten open items of the eleventh and ended somewhere else. Closing the ten made me look at many places enlarged 8 to 22 times, and those pictures showed faults that none of my checks could see. So the main result of the night is a new check that compares each written line with its photo directly, and what it found. I think the pages are clearly better than at midnight. I am less sure than I was at midnight that a row of zeros means a page is right, because twice tonight the zeros were there and the page was not.

### The ten open items

- **A black stroke running along a red letter's head** (the mim of «ثمّ», page 578 lines 5 and 7, the owner's sixth point), and **a black patch in a grey nun's bowl** (page 104 line 1). Where two inks meet inside a part there are two readings: one straight cut, or the copy's own boundary smoothed. Each is now charged its border and twice the distance it moves the boundary off the copy's own reading, and the cheaper one is taken (`compose.write_piece`). Between grey and black a second ink counts only where a letter can begin, at one of the part's joins. All 42 two-ink parts of pages 578 and 104 were drawn beside their photos; their borders are 10 to 37 px (a pen's width is 14).
- **The dot of the grey nun of «مَن»** (page 578 line 3) and **the hamza of «أمري»** (page 301 line 14). A mark parted from its letter now takes the whole thin neck with it, so neither side keeps a spur (`parts.neck_split`). A stray shape may stand in for an unanswered mark only when its size is within 0.5 to 1.8 of that mark's; before that, a smear of 617 px2 answered for a dot of 290 px2 and hid that the dot had run into its letter. A shape surely named for a kind of mark may answer a mark of that kind in the next word too (the tracer's word boxes can lie 180 px off).
- **Two places where the written line was fatter than the traced one** (page 104 line 2, page 7 line 15). A drawing can overhang its join by more than a pen's width; a difference within 16 px of a join is now laid on the parts on both its sides (`compose.blamed`).
- **Page 394 line 10, 19 letter shapes for 20 joined pieces.** Looked at on the photo: the waw's tail of «يفترون» lies on the rim of the nun after it along about 60 px, in the book too. One shape in print; filed (`review/2026-11-12/p394_L10_waw_on_nun.png`). I tried parting letter shapes at a narrow neck: it found nothing there and would have cut four sound letters elsewhere, so it is out again.

### What the enlarged pictures showed

- **A pale sukun written as a filled dot** (page 104 line 8). Its filled silhouette had been taken for the round dot of an eased hamza. A pale mark is now written by its name when its shape found another mark's drawing. Laid on a pale silhouette, the larger of two sukun drawings always won by 0.02 to 0.03, only because a pale shape is 0.9 px fatter all round than its black twin; the drawings are now grown by 1 px first and the kind's commonest drawing is taken unless another lies clearly better. A new row, "Every opening kept, and none added", counts marks drawn closed where their kind is open, and the other way round.
- **Where a pale letter meets a black one.** The pale letter's ring is as dark as the black letter, and the copy read ring for black on one side and black for ring on the other: under the lam of page 104 line 5 a black lobe hung 4 px down the pale letter's edge and a pink finger rose 2 px beside it. The photo's pink is the sure sign (the fill reads 0.40 to 0.45 red and 0.2 dark, black 0.02 and 1.0, the ring 0.2 and 0.9). Round such a boundary, pale is now the pink and what lies on the short way from the pink to the paper; the rest is black and meets the pink edge to edge, as on the photo (`compose.pale_by_pink`).
- **A smear of the other side's ink drawn as a solid grey fatha** (page 578 line 3). Its ink reads 0.25 of black at its densest; the faintest grey print of the five pages, a grey shadda and the grey strokes of tanwins, reads 0.38 and more (`review/2026-11-12/faintest_grey_print.png`). The pairing had given the smear the fatha of the next word, and the true black fatha stood beside it as "a shape no word asks for". Two rules now: counted over all 80 pages, a kind of mark of which under 1 in 200 is paired with a grey shape is never printed grey (fatha, kasra, damma, sukun, hamza, dagger alif, the two dots) and no grey shape answers it; and a free grey shape of a mark's size that no word asks for, fainter than 0.32 at its densest, is left out as show-through.

### A check that asks the photo alone

Every check until now compared the written line with the traced line or with the text. A fault that the trace shares passes all of them. `src/photocheck.py` (row "The written page against its photo" in `checks.py`) rasterises the written line and lays it on the photo strip kept in its record: ink written where the photo, within 1 px, shows neither darkness nor pink (10 px2 or more, wider than a rim); and photo ink as dark as print that nothing writes. Grey ink is judged within 3 px only.

Its first run listed 41 places on the five pages. The ones that mattered:

- **The eighth markers' numbers were wrong.** Page 394 was drawn with an empty hub where the book has "40"; page 104 with "1" for "11". The number was written from the traced shapes that lie wholly inside the hub, judged by their boxes: a digit's box reaches further from the centre than its ink, and a digit that touches the hub's ring is one shape with the ring. The number is now the traced line's own ink inside the hub, whatever shapes the tracer made of it.
- **The marker's four small squares floated outside its ring.** Measured on the sharp source copy and on the three markers of the five pages, each is a square set on the outer ring, 13.2 px across with 4.1 px lines, its outer side 72.5 to 76.6 px from the centre. The fit had left them 77.9 px out, 10 px across, with 1.5 px lines: too small a thing to pull the fit. Set by measurement (`out/wheel_geo.pkl`, picture `review/2026-11-12/wheel_source_and_drawing.png`). The marker's lines look too heavy beside the photos of the five pages when both are shrunk on a screen. Measured along the radius between the spokes, each line is 4.0 to 5.0 px wide at half of black on the sharp source copy and 4.5 to 5.0 px on the three markers of the five pages, with its peak at full black; the drawing has 4.0 to 4.7 px. I left them. (My first measurement, the width of the whole band at half height, could not tell thick lines from thin ones with a gap between; and my eye read the lines thin, as it had the pale ring.)
- **Ink written where the photo shows paper.** A kaf mark drawn 4 px larger than its photo, a red tooth with a knob 6 px high where the photo has a faint red haze, a tooth's hollow closed. Two guards now, both reading the photo exactly as the check does: the written line is laid on its photo before it is ruled (a learned drawing that wrote such a place goes back to the shape's own trace, an own trace is cut back), and the line as it is finally drawn is laid on the photo once more, after every outline is cleaned and fitted (what is found is cut out and the outlines are made again).
- **Seven places within 120 px of a page's sides**, where the photo is squeezed more than can be measured. Each was looked at and filed with its picture: there the drawn form (a round marker, the dot's diamond) is the truer of the two.

The check has blind sides I know of: it sees a place only from 10 px2 that is 3 px wide, it judges grey ink loosely, and it cannot tell a letter drawn a little too heavy all round.

### The owner's ten review points, gone through on the new pages

Pictures of all of them, photo beside page: `review/2026-11-12/owner_points_1.png`, `owner_points_2.png` (3x) and `owner_points_close.png` (8x); the same places before tonight's last fixes are in `owner_points_after.png`. All paths under `mushaf-scratch/vector-poc/`.

| Point | What I see now | My reading |
|---|---|---|
| 1. Baseline of page 578 line 2 | The line's joins end within 1.9 px of its ruled baseline by measurement. Looked at as a whole line beside its photo (`review/2026-11-12/p578_L02_1.png` to `_3.png`): I see no step. | Looks even to me. The owner saw the fault before I did; theirs to judge. |
| 2. Stray ink at the red qaf's tail (578, line 3) | A clean round end. | Looks right. |
| 3. Stray ink at the red letter of the next word | The red nun and its dot are clean. | Looks right. |
| 4. The kasra of the alif of «المساق» drawn white with black borders | Pink with its ring. Its start at the alif's foot is a little blunt. | Colour right; the start not quite. |
| 5. Red on a sin's first tooth (578, line 6) | All black. | Looks right. |
| 6. The mim "much uglier than the real book" (578, line 7) | Red mim whole, the black stroke ends at its head. | Looks right. |
| 7. Stray ink at the grey nun and at the fatha of «لدنّا» (301, line 6) | The nun and its dot are clean. The fatha's tip had a loop with a hole: a drawing learned from a damaged copy. It is gone. | Fixed tonight; see below. |
| 8. «أمري» (301, line 14) | The hamza stands free of its alif; no stray ink round the mim. | Looks right. |
| 9. «بغير» (301, line 15): a black cap at its tail, a dent in its middle | The tail's pointed end was traced as black (143 px2). It is drawn as the pale letter's end now: ring and fill to a rounded tip, no black cap. The photo's tip is finer. The middle follows the photo's narrowing, as far as I can see. | Cap gone; the rest to be judged by the owner. |
| 10. The alphabet: rough versions of ra, mim, waw | See the next paragraph. | Partly answered. |

**Rough drawings.** Point 7 led to point 10. The fatha with the loop was one drawing seen twice; a second, a fatha with a spur, was being written for 25 fathas of page 301 alone, and only three of those spurs were large enough for the photo check. Measured on all 736 drawings, cleaned as a page draws them, the burr of an outline is 0.006 px2 per px at the middle and under 0.014 for nine in ten. 16 drawings lie over 0.05 and were seen 2 to 5 times: each is the best of a small group of poor copies. No part is written from them any more (`compose.rough_drawings`); such a part keeps its own trace or is written by its name, and the alphabet page of the viewer no longer shows them. I have not looked at every remaining drawing of ra, mim and waw one by one, so I do not claim the tenth point is closed.

### A mistake of mine tonight

To get rid of the loop I first wrote every mark that had found a rare drawing from its kind's common drawing. On page 301, the sharpest photo, most fathas have a rare drawing because they are sharper and of other lengths than the common one. The rule replaced 170 of them and left the ends of the longer strokes unwritten: the photo check went from 13 open places to 484. It was out again within the hour. What it taught: marks come in lengths (a fatha is set longer over a wide letter), so a kind's drawing may replace a copy only when it writes all of that copy's photographed ink.

### The D: drive

From 02:37 Windows logged hardware errors on the D: drive, the USB disk that holds this working tree (system log, event 154, provider `disk`; about 900 events until 03:13, in bursts while five page jobs wrote at once). The same events are in the log on 8, 9 and 10 November. Three writes failed with "Invalid argument"; four result files were left half written, and `src/compose.py` was emptied by a failed rewrite. I rebuilt it on C: from its copy of 00:04 and every change since (eleven patch scripts and nine edits, each re-applied with a test that the text it replaces is there exactly once). Since then: results are written beside their file and moved over it, pages are written one after another, and a copy of the source is in `mushaf-vector-poc-backup-2026-11-12/` at the repo's root. The errors did not stop when I stopped writing five pages at once: they went on at a lower rate through the one-by-one run (four more writes failed and were tried again with success) and even while files were only being read, the last I saw at 04:11; about 1,200 events on 12 November in all. I stopped all work on D: at 04:12. The last results, the viewer, the review file and the source are also on C: in the backup folder. The drive itself is the owner's to look at; `Get-Disk` still calls it healthy, which I would not trust. Until it has been looked at I would not write to it again.

### Numbers after the twelfth round (run finished 03:55 on 12 November)

On the five pages: 73 text lines, 5,276 shapes, 6,772 parts, 661 words. Ink: learned as is 51 %, learned and bent 28 %, own trace 15 %, joins 5 %. 115 shapes written by asking the photo, 52 left out (each looked at and filed), 79 (43 of them by the rough-drawing rule) learned drawings refused. Marks: 3,756 asked for by the text, all answered. Across all pages 34 marks were found run into a letter and parted.

| Check (`python src/checks.py --list`) | Open at midnight | Open now |
|---|---|---|
| Each shape written exactly once | 0 | 0 |
| Written against traced, judged by the photo | 2 | 0 |
| The written page against its photo (new) | not measured; 41 at its first run | 0 (9 filed) |
| One ink for one symbol | 3 | 0 |
| No stray mark | 0 | 0 |
| Every mark the text asks for | 4 | 0 |
| Every opening kept, and none added (new) | not measured | 0 |
| Joined pieces of each line | 1 | 0 (1 filed) |
| Lines on the ruled grid | 0 | 0 |
| Nothing left out unseen | 0 (51 filed) | 0 (52 filed) |
| In all | 10 | 0 |

63 places are filed as looked at, each with what it is and the picture it was judged on (`src/reviewed.json`).

### What is still open after the twelfth round

- The owner's review of the five pages. Zero open check items is what my checks can see; the round showed that this is less than "no difference from the photo at 4x".
- The owner's first point (the baseline of page 578 line 2) and tenth point (every drawing of the alphabet smooth) are not gone through to the end.
- The pointed end of a pale letter is drawn darker and blunter than the photo's fine tip, and the start of the pale kasra at the foot of the alif of «المساق» is a little blunt.
- A grey letter written by name takes the black letter's form and looks heavier than the photo's grey; the photo check judges grey within 3 px only.
- The basmala and the surah heading of page 578 are shown as the photo, not drawn.
- A madda on page 394 line 2 lies under a streak of glare on the photo. It is drawn from the common madda, which has its length and height; the photo's fatter copy leaves two places of 15 and 21 px2 that the check lists and that are filed as glare. A retake of that corner would settle it.
- The D: drive.

## What I would do next, and why

After the twelfth round: the owner's review first. Then the drive (nothing more should be written to D: until it has been looked at). Then, in the work itself: name the letter bodies as the marks are named, so that a rare or rough version can be written from the named form with the photo choosing its length; and compare grey ink with the photo properly, which needs the grey letters drawn at the weight the photo shows. A retake of the top of page 394 without glare would settle its madda.

After the eleventh round: letter bodies are the part still matched by shape alone. The same pairing that named the marks can name them (the text gives each word's letters in order; `names.name_all` does it where the counts agree, 29 % of words). With bodies named, a letter run into its neighbour can be parted as a mark now is, the pieces check becomes exact word by word, and the rare versions can be written from the named form with the photo choosing the width. More pages are still what teaches the forms the type sets as one piece.

After the tenth round: go on tying ink to text, from the sure cases inward. First the dots and marks of every letter (the text says how many and where; the two-dot and three-dot marks drawn from the diamond). Then the first letter of each word, as the last is done now. Then the letters between, where the text says how many to find. Each step turns a class of photo flaws into something the process can no longer be fooled by, and makes the mark counter exact. Photos of the back pages (8, 103, 302, 393, 577) are still wanted for the show-through test and for more copies.

After the ninth round: photos of the back of each page (8, 103, 302, 393, 577) would settle which grey shapes are the other side's ink, and add five pages to the alphabet. Then name every mark (the 92 word-count items), and measure the photo stage, which is where the hours of a whole book would go and where the graphics card might earn its place.

After the fifth round: rule each page from all its joined pieces together with its rosettes (hundreds of rough baseline points instead of a few exact ones), and check it on hidden rosettes as above. Then lift the size limit so joined pieces are learned whole, by the same sharpest-clean-copy rule, and measure how much of a page can be written.

After the third round the order changed. The list written after the first version follows below; this is the order I would take now:

1. **Tell the letters of a joined word apart.** The text gives the letters and their order; the changes of ink and the thin necks between letters give the cuts. Then one letter, one ink holds everywhere, and the edition's own colour legend becomes a check (red only on ghunna and qalqala letters).
2. **Name every mark.** Which shape is the fatha, the sukun, each dot. The mark count per word then becomes an exact check, and every kind of mark can be drawn once from many copies, as the vowel strokes now are within a line.
3. **Whole pages.** All 15 lines and the frame together: lines set on exact baselines, headings and ornaments from masters, a page-level list of flags.
4. **The capture test and the Rust port**, as below.

The earlier list:

1. **Decide the capture first.** By my reading the sharp parts already come out close to print, and the remaining faults sit where the photo is soft. On page 578 no line averages under 1 px of edge blur by my measure, and only a small zone in the middle does. Two ways to raise that: reshoot so the whole page is within about 1 px of blur (page held flat under glass, phone square to the page and a little further away, 26 MP mode, a test shot measured with `python src/dev/line_sigma.py PHOTO` before doing all 603), or a flatbed scan at 600-1200 dpi. I have not tested either; the measurement tool is ready.
2. **Extend "draw once" from the marker to everything that repeats**: the heavy marker, digits, dots, vowel marks, then letters. This is what removes the soft-zone defects without new photos (a sharp copy of the same glyph exists somewhere in the book) and what brings the size down. It is also the hard part: glyphs must be cut out of joined words. The marker was easy because it stands alone.
3. **Whole pages**: frame, headings and ornaments as masters; lines from the page map instead of slots; a page-level check list.
4. **Port the slow part.** The blur measurement is most of the time. At 30 s a line the book is about 75 hours on one process in Python. The standing rule says Rust; the steps are plain array code.
5. **App side** is untouched. The outlines are cubic curves in page coordinates with a paint order, which the existing book renderer or a Canvas path can draw.

## Files

| File in `mushaf-scratch/vector-poc/src` | Role |
|---|---|
| `photo.py` | paper colour, ink colours, rough blur map (cached per photo) |
| `page.py` | frame detection, flat-page map, line slots |
| `strip.py` | darkness and red-ness, blur kernels along a line, recovery |
| `psf.py` | blind kernel estimate and constrained recovery |
| `text.py` | the words of a line from the app's text; pieces, letters and marks each word asks for |
| `own.py` | matches every shape of a line to its word |
| `symbol.py` | one ink per symbol; a photo's own ink levels |
| `marks.py` | a grey vowel stroke takes a black stroke's outline |
| `learn.py` | learns every free-standing shape from its copies over all lines, then writes the lines with the learned drawings |
| `label.py` | ink decision per stroke centre line |
| `vectorize.py` | safety rules, flat shapes for each ink, layers |
| `trace.py` | contours, corners, noise-aware spline fit |
| `markers.py` | verse-marker master: find, align, average, draw, place |
| `run_line.py`, `run_all.sh`, `run_many.sh` | per-line run (photo stage cached), batch |
| `build_viewer.py` | the HTML viewer |
| `synth2.py`, `trace_test.py` | the two tests quoted above |
| `dev/` | inspection scripts used along the way |
