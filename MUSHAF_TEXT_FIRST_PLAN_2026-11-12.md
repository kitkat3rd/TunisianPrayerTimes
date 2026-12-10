# Mushaf vector edition: the text-first process, to the whole book

12 November 2026, late evening. The owner, after the marks POC (`MUSHAF_VECTOR_POC_CONTINUATION_2026-11-12.md`, last section): "i believe this is the right direction so continue with this new process until you finish the book". Also: "there is no constrains on what we should do, we can rewrite the whole pipeline if needed, you are the owner", and on precision: "a kasra that is one millimiter shorter is no problem at all".

## The principle

Each page is written from what the text says is on it, and the photo is the witness.

- **What a page holds.** The book's text says, word by word, which letters in which joined forms, which marks, in which ink. Inks come from rules learned from the print itself: the tanwin rule from 86 tanwins; the others to be learned the same way.
- **How it is drawn.** Every glyph comes from a master in the alphabet. A master is one sharp, clean printed copy, never an average, with its anchors: baseline, join points, and where its marks sit.
- **Where it goes.** A glyph is placed by its anchors on its line's baseline. It moves with its word, whatever line's band its ink falls in, and it is never clipped.
- **The photo's role.** It measures what the print varies: a mark's length, the place within a few px, the version of a letter. It also witnesses every glyph. Where photo and text disagree, the disagreement is reported, never drawn over.
- **The test.** What should be there against what was written, glyph by glyph: present, identity, ink, line, whole, holes, smooth against its master, in place, and agreeing with the photo. The test is itself tested, with defects planted on purpose.

## Margins (assumed now, to be studied with the owner's pictures)

- **Exact:** identity, ink, stroke count, holes and openings, which letter a mark belongs to, smoothness.
- **Place against its letter or the photo:** 2 px.
- **A mark's length:** within 1 mm (22 px), the owner's example. The other dimensions get a margin of the same order, measured from the print's own spread.

## Milestones

| | What | Needs the owner | Finished when |
|---|---|---|---|
| 1 | Marks from the text on the five pages. Masters fitted locally to the photo; ink rules learned for every kind of mark | no | every expected mark passes the test on the five pages, or is listed with its cause |
| 2 | Letter bodies from the text. Named contextual masters with join and mark anchors, starting with «مَن» (a grey final nun joined to a black mim), then the commonest forms; text-to-shape alignment for each line | questions with the book, when needed | the five pages' bodies come from masters, and no body is written from its own trace unless listed with its cause |
| 3 | Letters typed on the baseline from their anchors, with offsets the print sets on purpose kept | the owner's look at line 2 both ways | every line end and stacked word checked |
| 4 | The alphabet for the whole book: every form, mark and ink the book needs (431 contextual classes and more), from the 80 pages read and new photos | sharp, well-lit photos of the pages the census lists (47 pages hold every form) | every form the book needs has a reviewed master; a specimen sheet |
| 5 | The port to Rust, then the whole book: strips, alignment, composition, test | the decision to run it | every page written, tested, and the owner's look |

## Status, 13 November, early morning

Details and numbers are in `MUSHAF_VECTOR_POC_CONTINUATION_2026-11-12.md` (its last two sections), the summary in `MUSHAF_TEXT_FIRST_REPORT_2026-11-13.md`.

- **1. Marks: done on the five pages.** 3,755 strokes from the text, one left as a question for the owner. The ink rules came from the print: the tanwin rule plus a stop sign in the word; other marks take the print's colour. The test catches four kinds of planted defect.
- **2. Bodies: begun.** Every line of the five pages is typed from its text. Forms come from masters named by alignment, inks from rules learned from the print. About 81 % of bodies agree with the photo, and 5 % have no master. What is missing is mostly units the print fuses (ha first and middle, final ya, the kaf of «كلا») and the kaf forms.
- **3. Typed on the baseline:** the bodies already stand on the ruled baseline by their join ports, within 4 px. The line ends and the stacked words are not checked yet.
- **4. The alphabet:** the alignment names forms and fused units from the five pages. More copies of the rare units need more ruled pages, or the owner's photos.
- **5. Rust and the whole book:** not started.

## What runs where

All work stays in the C: copy (`mushaf-vector-poc-backup-2026-11-12/`), with the manifest and fail-safe chains. The E: tree stays the 03:55 reference, and D: is not written. The machine is shared, so runs use bounded threads.
