# Mushaf vector edition, text-first: night report (12 to 13 November 2026)

The owner, 12 November evening: "i believe this is the right direction so continue with this new process until you finish the book". The plan is `MUSHAF_TEXT_FIRST_PLAN_2026-11-12.md`. The work log, with every decision, measurement and mistake, is `MUSHAF_VECTOR_POC_CONTINUATION_2026-11-12.md` (its last two sections). Everything ran in the C: copy `mushaf-vector-poc-backup-2026-11-12/`. E: was only read, D: was not touched, and nothing is committed. Paths below are inside that copy.

## In short

- **Marks (milestone 1) are done on the five pages.** All 3,755 mark strokes the text asks for are written from the alphabet, inked by rules learned from the print, and tested against the photo. One is left, as a question for you. Four kinds of planted defect are all caught.
- **Letter bodies (milestone 2) are typed from the text on the five pages.** Each line is set from its words: every letter form is a master from the alphabet, standing on the ruled baseline by its join ports, with flat joins between the letters of a piece. The only freedom is how far apart the letters stand. Inks come from rules learned from the print (tajweed colours). On the five pages:
  - 2,707 letters are typed as 2,565 bodies. 256 letters sit in 114 units, groups of letters the print fuses: «لله», «على», «لى», «بر»...
  - **84 % of the bodies agree with the photo** (median agreement 0.966).
  - 11 % fall under the bar.
  - 5 % have no master in the alphabet.
- **The book is not finished.** What stops it is the alphabet, not the typing. Three groups are missing:
  - the ha family (initial and medial ح ج خ, often fused with the next letter);
  - the kaf forms (medial and final, and the kaf of «كلا»);
  - some fused pairs seen too rarely on five pages to be named.

  Weighed by the whole book (census of all 603 pages' text, `review/2026-11-12f/alphabet_worklist.md`), letters whose form already types well on the five pages are at most 80 % of the book's 322,534 letters. Forms that type poorly are 15 %, forms with no master 5 %. The most useful missing pieces:
  - kaf before mim, «ـكم»: 2,197 in the book, 15 of 15 failing here;
  - ha first: 5,329 in the book;
  - kaf middle: 4,318 in the book;
  - the tooth stacked on a ha, «تحـ»: 1,408 in the book.

## Look at these first (JPEG copies for the phone)

1. `review/2026-11-12e/p578_L01_yawmaidhin_textfirst.png`: under the ذ of «يومئذٍ», the double kasra comes from the alphabet, one stroke black and one grey, each whole. This is what you asked for.
2. `review/2026-11-12f/page_p578_L01-04_x1400-2844_z2.jpg` and `..._x0-1450_z2.jpg`: page 578, lines 1 to 4, at 2x. On the left is the photo; on the right, the same lines written from the text alone. Things to look for:
   - The nun of «مَن» is a smooth grey nun from the alphabet, joined to a black mim.
   - The ya of «يومئذ» after «وجوهٌ» is red, and the qaf of «بالساق» is red.
   - Red frames mark bodies under the photo bar. Blue is photo ink traced where the alphabet has no master: not from the alphabet, shown so the gap is visible.
3. `review/2026-11-12f/page_p578_z1.jpg`, `page_p104_z1.jpg`, `page_p007_z1.jpg`, `page_p394_z1.jpg`, `page_p301_z1.jpg`: the five whole pages, photo beside text-first. Page 394 shows the kaf gap most («عليكم», «لكم», «لعلكم»).
4. `review/2026-11-12f/named_by_alignment.png` and `units_by_alignment.png`: the drawings the alignment named, single forms and fused units.
5. `review/2026-11-12f/alphabet_worklist.md`: every form of the book with its count, its masters, how it typed here, and the contexts that fail most.

## Questions for you

1. **Page 394 line 8, «أمةٍ شهيدا» (28:75).** The tanwin is ikhfa before ش, so the rule gives red; the print shows the nun stroke pale (pink with a dark edge). Five other kasratan before an ikhfa letter on these pages are red. Is the pale one deliberate, and by what rule? Close-up: `review/2026-11-12e/fails_p394_01.png`, the "kasratan" tile.
2. **Before a wasl the print is pale.** Page 578 line 4, «يومئذٍ ٱلمساق»: the nun is voiced to join, and the stroke is pale. I have seen one case only, so it is drawn as printed and not yet a rule. Is that the edition's rule?
3. **How should the alphabet be completed?** The missing forms (ha family, kaf, rare fused pairs) need more copies. I see two ways:
   - **(a)** Take more of the pages already photographed through the chain up to the ruling. The harvest on E: holds only their middle lines, 6 to 9, for 375 lines. Then the aligner names forms from them as it did tonight. This takes hours of machine time per batch, and no photos from you.
   - **(b)** Your sharp photos of the pages the census lists.

   (a) costs you nothing, so I would start with it unless you prefer (b).

## Numbers

**Marks** (`src/textfirst_marks.py`, `review/2026-11-12e/`):

| | Strokes | Failing |
|---|---|---|
| asked by the text, five pages | 3,755 | text-first: 1 (question 1); 14 small waw/ya of the silah belong to the letter body |
| the pipeline's (03:55 chain, 20:28 build), same test | | 41: 21 marks traced as one shape with their letter (mostly hamza with alif), 12 written by another line, 8 cut, 1 ink, 1 holes, 1 photo |
| planted defects | 4 | all caught |

**Bodies** (`src/textfirst_bodies.py`, `review/2026-11-12f/bodies_report.json`):

| | p578 | p104 | p007 | p394 | p301 | all |
|---|---|---|---|---|---|---|
| letters | 502 | 528 | 587 | 532 | 558 | 2,707 |
| bodies typed | 475 | 491 | 560 | 504 | 535 | 2,565 |
| agree with the photo (≥ 0.8) | 402 | 417 | 487 | 386 | 467 | 2,159 (84 %) |
| under the bar | 52 | 40 | 52 | 93 | 43 | 280 (11 %) |
| no master | 21 | 34 | 21 | 25 | 25 | 126 (5 %) |
| median agreement | 0.962 | 0.969 | 0.971 | 0.950 | 0.973 | 0.966 |
| letter-zone ink no body explains | 13 % | 19 % | 13 % | 29 % | 13 % | 18 % |

- **No master:** ha first 44, kaf middle 35, kaf last 20, then a few rare forms.
- **Under the bar, by form:** tooth first 44, mim last 26, tooth middle 24, kaf first 22, ha middle 21 (its only master is a wrong drawing), alif alone 20, final ya 13, units 8.
- **Why, from the close-ups** (`review/2026-11-12f/tiles_*.png`):
  - The tooth first fails where it stacks on a ha or a mim («تحب», «يحسب», «ثمّ»), a stacked form the alphabet lacks.
  - Final mim's only master (#28) is the tail alone: the drawing lost the head.
  - The alif is mostly misplaced next to a body that fails.

**Inks of bodies, rules learned from the print** (`src/textfirst_inks.py`). I checked the doubtful cases by eye in the photo.

| Rule | Print |
|---|---|
| nun or mim with shadda | red |
| nun sakin before an ikhfa letter | red, 37 of 38 |
| nun sakin before ل ر, before ي ن م و, before ب | grey |
| mim sakin before م | grey |
| mim sakin before ب | red |
| sakin qalqala letter, or one ending a word at a stop | red |
| ra with kasra | pale |
| a word starting with ي ن م و after a tanwin or nun sakin | red: the letter receiving the ghunna, e.g. the ya of «يومئذ» after «وجوهٌ» |
| anything else | black |

The photo's colour measure disagrees with the rules on 52 bodies (unchanged in the last run). Every case I looked at was my measure (a pale ra read by its dark edge, a body sitting on a rosette's ring), not the rule.

## What changed in the process tonight, and why

- **Marks are fitted to the photo, then chosen by agreement with the whole printed stroke.** Correlation alone chose a fatha master about 1 mm short everywhere.
- **The test witnesses the ink.** A mark's ink is the print's colour, measured, not the cut's label: the cut called four pale marks black. Rules (tanwin, letter colours) give the ink where the reading decides it. The photo checks every ink.
- **The test's photo measure was fixed:**
  - it takes the ink lying on the expected shape, not the ink nearest a point;
  - it closes a ring's paper-free inside;
  - it crosses into the next line's band;
  - it agrees within 1 px, and checks length within 1 mm.
- **Bodies are typed, not traced.** A line's whole squared error decides where each master stands; a body earns what it explains. Masters may vary in height by up to 12 % (the print's own variation, inside 1 mm). The rosettes are separate glyphs: their ink comes out of the photo before typing, and no letter may overlap one.
- **The alphabet is named by aligning the text to the photo, with a width rule from the text's advances.** This corrected names the counting had wrong: a tooth called "final ya", the lam-alif ligature called "lam first". Names no pass contradicts stay as candidates, and the photo check drops the wrong ones (a waw called "final heh", a few blobs). It also learned fused units. A master is dropped from a form only while the form keeps a better one.

## What is not done, and what I am not sure of

- **The alphabet:** the ha family, the kaf forms, and fused pairs seen once (question 3).
- **A unit is written in one ink.** The print inks each letter: in «صبرا» the ba is red and the ra black. Units must be split by letter.
- **Joins are black.** The ink of a join between a black and a grey letter is not measured.
- **Rosettes are not drawn.**
- **No viewer page.** The pictures are PNG and JPEG only.
- **The agreement bar (0.8) and the margins (2 px, 1 mm) are my assumptions.** They are set from the measured spread and from the planted defects, not from your look.
- **Not checked yet:** line ends and stacked words (milestone 3), heights against the print beyond the agreement, and anything beyond the five pages.
- **Zero failures would not mean "right", and 84 % agreement does not mean 84 % right.** Your look at 4x decides.
