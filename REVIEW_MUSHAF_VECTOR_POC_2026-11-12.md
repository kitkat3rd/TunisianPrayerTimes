# Mushaf vector POC review and feasibility assessment

12 November 2026

**Assessment: the intended vector mushaf is technically feasible, but the current POC is unfinished and its validation does not establish the required fidelity.** The existing work provides useful reusable components. Completion requires a more explicit representation of letters and layout, stronger checks of the actual output, and better source evidence wherever the photographs are ambiguous.

The requirement recorded in the [handoff](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md) is a complete alphabet and a larger POC with no remaining issues. The intended result preserves the owner's 2017 Qaloun printing, stays smooth when enlarged, uses clean consistent ink for each symbol, and respects the baseline. The owner judges fidelity at 4x on the phone.

Requested completion requires both an edition-wide complete alphabet and an accepted larger POC. An accepted five-page demonstration alone does not satisfy the alphabet requirement. Rendering and deploying every page of the book is a later, separate deliverable.

This assessment covers the handoff, relevant implementation, saved reports and manifests, and selected comparison images. The saved statistics were inspected rather than regenerated. No complete pipeline run or phone acceptance review was performed. This review does not certify every glyph on the five pages.

## Verified state

| Item | Verified result | Interpretation |
|---|---|---|
| Written text | 73 text lines, 5,276 shapes, 6,772 parts and 661 words across pages 7, 104, 301, 394 and 578 | A substantial five-page text prototype exists. Two slots on page 578 contain the heading and basmala as photographs. |
| Ink provenance | About 51% classified as whole-master reuse, 28% as bent-master reuse, 15% individual trace, 5% joins | Roughly 79% is assigned to learned-master paths at this stage. These rounded categories do not measure unchanged final contours, alphabet completeness or semantic correctness. |
| Stored checks | 13 rows with zero open findings | This is the unresolved issue count after filtering reviewed findings. |
| Filed findings | 63: 52 omitted shapes, 9 photo differences, 1 ownership finding and 1 joined-piece count | These are not 63 proven rendering errors, and they are not necessarily 63 repaired defects. Some are interpretations or accepted exclusions. |
| Text census | 275 of 431 theoretical body-context classes occur on the five pages; those classes account for 96.9017% of occurrences in the book | Frequency-weighted text coverage is high. Coverage of distinct classes is about 63.8%, and neither number establishes usable visual glyph coverage. |
| Photography shortlist | 47 pages in total, including the current five, cover the census's theoretical classes | A useful acquisition plan, not proof that every visual variant, mark, ink treatment or ornament is covered. |
| E: reference | The preserved 03:55 result | Checked C: backups of the two source files, ruling and five page manifests match their E: counterparts by hash. This was a targeted comparison, not a full 21 GB integrity audit. |
| Active C: tree | New baseline source and cuts coexist with old written output | Page 301's active page manifest contains one line, versus 15 in the reference. The other manifests have the expected text-line counts. |

The stored counts come from [checks.pkl](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/out_written_w/checks.pkl). The census logic is in [census.py](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/census.py). The E: [viewer](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/MUSHAF_VECTOR_POC.html) is the preserved five-page artifact; the active C: tree should not be treated as a coherent newer release.

The `whole` category means the nonrigid bending path was not used. It still permits affine placement, and later stages can reweight contours, blend joins with an occurrence's trace and clip the final outlines. The earlier wording “learned unchanged” was too strong. See [classification and placement](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/write.py:88) and [downstream contour processing](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/compose.py:215).

## Work worth preserving

The project has demonstrated several useful parts of the intended solution:

- Vector text outlines can be produced for five pages, with a substantial share of repeated ink coming from shared drawings.
- Selecting a sharp individual exemplar avoids the averaging approach the owner rejected. Comparing other copies against that exemplar is useful evidence for distinguishing a real feature from damage.
- Naming marks from the text is a significant improvement over comparing counts alone. It has exposed missing, merged and misclassified marks.
- Explicit geometry for dots and repeated ornaments avoids reproducing photographic irregularities where the intended construction is supported by measurements.
- Comparing written outlines with photographs adds an important check beyond comparing them with the intermediate trace.
- Letter heights provide additional baseline evidence where joins are scarce. This is a promising input even though the new baseline model is not yet validated on written pages.
- The handoff clearly records uncertainty, failed approaches, mixed artifacts and the absence of final acceptance.

These achievements justify continuing from the existing work. They do not justify scaling the present pipeline to the whole book unchanged.

## Detailed findings

Priority 1 below means a blocker to trusting the next candidate or its acceptance evidence. Priority 2 means a defect or reporting problem to address before enabling the affected feature or relying on its workflow. A defect in an unused experiment is distinguished from a defect established in the saved pages.

### 1 The active working tree does not represent one reproducible result

**Priority 1. Already documented in the handoff and confirmed by the artifacts.**

The active C: ruling and wide cuts belong to the new baseline experiment. Most written lines belong to the earlier result. The page 301 manifest was replaced by a one-line test. Height and ruling constants also changed after the saved ruling was produced.

Consequently, running checks or rebuilding the viewer there can combine mutually inconsistent inputs. A successful command would not establish that the displayed pages, baseline statistics and checks describe the same candidate.

The existing HTML remains an older self-contained artifact. A newer source modification time does not make that HTML a demonstration of the new algorithm.

**Required correction:** preserve E: as the reference and create a coherent experimental state. Record the source revision or hashes, configuration, alphabet, cuts, ruling, line outputs, page manifests and checks together. A page manifest should establish that every expected line belongs to that build. Check results must identify the output they evaluate.

Source: [handoff copy inventory](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md:219).

### 2 Rosette validation uses inconsistent coordinates in both ruler paths

**Priority 1. Newly identified implementation defect, inherited by the experimental ruler from the older validation path.**

The sheet fitter represents observations at their line index. Rendering evaluates the sheet at the corresponding canonical line coordinate. The held-out rosette calculation instead evaluates the sheet using the rosette's photographed vertical coordinate.

The preserved older ruler makes the same mistake in its held-out rosette calculations, including the version with the ink vote. Its numerical validation is therefore not a clean control for the new sheet. The preserved rendered pages remain useful visual references.

These coordinates are not interchangeable. Because the sheet changes down the page, this asks it for a different prediction. Evaluation of the saved sheet showed differences of up to 4.70 px on page 578, 3.18 px on page 301 and 2.99 px on page 7 between these coordinate choices. These amounts are comparable to the accuracy being claimed.

This does not prove that correcting the test will make the rendered pages better or worse. It means the reported rosette residuals cannot yet be relied upon to select the better baseline model.

**Required correction:** use the same canonical line convention in fitting, rendering and validation. Check the conversion with a small known example, then regenerate both old and new validation statistics for their exact artifacts. Correcting only the new path would leave an invalid comparison.

Sources: [rule.py held-out prediction](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/rule.py:501), [fit design](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/rule.py:155), [composition coordinate](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/compose.py:1895).

The inherited paths are visible in the [preserved held-out calculation](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/rule.py:296) and [calculation with the ink vote](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/rule.py:344).

### 3 Endpoint checks omit the most important unsupported cases

**Priority 1. Known failure class with additional validation gaps identified.**

The new hidden-end test skips an end with fewer than three eligible letter readings. This excludes the evidence-free stretch at the right of page 578 line 1. Its aggregate accuracy therefore cannot establish that this stretch is correct.

The test also hides joins and letter readings while retaining rosettes inside the supposedly hidden region. Of 97 eligible ends examined with the latest heights, two retained such a rosette: the left ends of page 301 lines 8 and 9. These are not completely withheld regions.

Those 97 ends belong to the review-time inspection with the newer height table. The saved third-round log tested 51 ends. These counts describe different configurations and must not be combined into one reported experiment.

The earlier acceptance check has a related limitation: it measures an aggregate join shift, skips lines with fewer than eight ports and excludes hidden rosettes within 260 px of a page side. A line can pass while a short unsupported end is visibly displaced. The handoff's account of page 578 line 2 is consistent with this limitation.

**Required correction:** report every endpoint, including unsupported ones. A withheld-region experiment should remove every kind of observation in that region. An unsupported end needs additional evidence or an explicitly justified placement rule; it must not silently disappear from the denominator. Inspect whole lines and enlarged ends, including the first word and intentionally stacked words.

Sources: [hidden_ends](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/rule.py:225), [existing baseline check](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/checks.py:133), [baseline comparison image](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/review/2026-11-12b/p578_L02_baseline_before_now.png).

### 4 The quoted baseline figures do not describe the saved final iteration

**Priority 2. Newly identified reporting discrepancy.**

The handoff quotes hidden-rosette errors of 2.4 px typically, 5.4 px at 95%, and 8.9 px at worst. The third rerule log reports 2.9 px typically, 8.5 px at 95%, and 22.7 px at worst. The saved ruling also contains the approximately 22.72 px residual for page 7.

The handoff's figures appear to describe a different trial. They should not be attached to the saved third-round artifact. The coordinate defect above also means neither set should be treated as a reliable measurement of final visible displacement without correction.

The last iteration still moved five lines by more than 1 px. Page 578 line 1 moved by 5.9 px. Reaching the three-iteration cap did not establish convergence.

**Required correction:** label every metric with its artifact and configuration. Report failed convergence explicitly. After correcting validation, compare the exact old and new artifacts rather than mixing favorable figures from separate experiments.

Sources: [handoff metrics](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md:171), [third iteration log](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/out/log_rerule_3.txt:1).

### 5 Reviewed findings can conceal later regressions

**Priority 1. Newly identified defect in acceptance bookkeeping.**

A finding is automatically moved to the reviewed category when its page, line, kind and coordinates rounded to 10 px match a key in `reviewed.json`. The decision is not tied to an output hash, the inspected geometry, the difference size or the finding description.

A later change can therefore make a discrepancy worse near an already reviewed location while leaving the open count at zero. This is particularly relevant to the planned baseline rewrite and to changes in shared glyphs.

The present report already illustrates why the wording matters. Its nine filed photo differences include 360 px² of extra black at page 104's eighth marker. Two page 394 madda findings are filed using a glare explanation whose note says a retake would settle the interpretation. These are not automatically rendering mistakes: a photograph can contain distortion or glare. They remain measured differences or unresolved source interpretations, however, and should not produce an unqualified statement that nowhere does the drawing differ from the photo.

The 52 reviewed omitted shapes also need their own interpretation: many may correctly be show-through or dirt. Their presence in the reviewed total does not prove 52 missing printed symbols.

**Required correction:** distinguish repaired defects, accepted intentional differences and unresolved evidence. Bind review decisions to the artifact and relevant geometry. Invalidate affected decisions after a shared drawing, placement or source changes. Use wording that describes the actual remaining differences.

Sources: [finding keys](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/checks.py:25), [review filtering and success wording](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/checks.py:217), [saved report](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/out_written_w/checks.pkl).

### 6 Semantic validation does not consistently inspect the emitted drawing

**Priority 1. Newly identified validation gap.**

`inventory.written_page` reloads the original cuts and traces. Its drawing lookup prefers the original alphabet assignment and only consults the actual written drawing ID when that assignment is unknown. The mark checker then uses that identity to assess the expected mark.

This can validate the classification of the source shape while a different drawing was emitted. The count of 3,756 answered marks is useful evidence of pairing, but it is not independent proof that every emitted mark is correct. This review did not establish that the current 3,756 marks contain a wrong replacement; the defect is in what the check can guarantee.

Letter-body validation is weaker still. It checks whether the number of joined shapes lies within a permitted range for the line. Different sequences or incorrectly merged bodies can satisfy the same count. That does not meet the requirement that the process know every letter it is drawing.

**Required correction:** record the actual output glyph identity, its text span, contextual form, ink and attachment. Validate these output records against the text. Keep an additional visual check of the rendered shapes, because correct metadata alone does not prove correct geometry.

Sources: [written-page identity lookup](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/inventory.py:655), [mark identity validation](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/inventory.py:735), [body-count check](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/checks.py:105).

### 7 Baseline snapping can move intentionally displaced bodies

**Priority 2. Newly identified bug in a dormant experiment.**

With `VPOC_SNAP=1`, the first pass accepts a body's measured correction only when its magnitude is at most 12 px. Larger offsets are excluded because the body may be deliberately stacked or displaced in the printing.

The second pass revisits every body absent from the accepted set. That includes the deliberately excluded bodies. It can apply a nearby accepted body's correction to them, bypassing the first pass's protection.

This affects the untested snapping option. It does not establish a defect introduced into the preserved 03:55 pages, where that option was not active.

**Required correction:** distinguish a body with no usable reading from one with a reading that explicitly protects its placement. Protected bodies must not inherit a neighbour's correction. Mark movement should ultimately follow known attachment to the appropriate body rather than horizontal proximity alone.

Source: [snap selection and follower pass](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/compose.py:1178).

### 8 Workflow completion does not establish successful execution

**Priority 2. Newly identified orchestration defect.**

The rerule script has no explicit failure handling for its dependent commands and always writes a completion marker after its loop. The marker does not distinguish convergence from exhaustion of the iteration limit.

The write scripts also lack reliable failure propagation. In the parallel script, launching several commands and then using a bare `wait` does not establish that every page job succeeded. Later checks can encounter old output still present from a previous run, and a final completion message can be written after a failed stage.

**Required correction:** check every command and every parallel job's exit status, stop on failure, verify expected fresh outputs, and distinguish successful execution from convergence and acceptance. A deliberately failing small job is an appropriate test of this behavior.

Sources: [run_rerule.sh](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/out/run_rerule.sh:10), [parallel writing script](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/out/run_write.sh:8), [sequential writing script](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/out/run_write_one_by_one.sh:8).

### 9 The final photo guard can clip legitimate snapped ink

**Priority 1 for enabling the planned SNAP comparison. Identified during adversarial review; dormant in the preserved result.**

SNAP moves the rendered coverage, but the comparison photo generated by `photo_views` includes only the ruling and horizontal squeeze corrections. The final extra-ink guard rasterizes the moved outlines, compares them with that unsnapped photo, and cuts qualifying regions out of the output.

Consequently, a valid placement correction can be treated as unwanted ink on paper and partly removed. A sufficiently wide interior stroke translated by 6 px illustrates the mechanism: its newly occupied edge can exceed the guard's width and area thresholds. This is a code-supported failure case, not a claim that an inspected saved page suffered that damage. The effect depends on the shape, neighbouring ink and guard thresholds; it does not imply every snap erases a symbol.

The handoff already warned that unmoved photo comparisons would flag moved shapes. The additional issue is that this comparison also changes the drawing destructively. Repairing the protected-body bug in finding 7 is therefore insufficient to make the SNAP demonstration meaningful.

**Required correction:** assess local contours in the source pose, or give the local shape guard the explicit occurrence transform so it compares corresponding shapes. Preserve a separate comparison with the untouched source to judge placement. For an isolated diagnostic, bypassing destructive clipping is acceptable only with an explicit diagnostic label; the result cannot count as validated. Before enabling SNAP in a candidate, test final position, contour and topology against a known translated shape while keeping its semantic ID unchanged. Area preservation alone is not sufficient.

Sources: [snapped drawing and source-pose coverage](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/compose.py:1226), [photo view without occurrence snapping](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/compose.py:1481), [destructive final guard](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/compose.py:1861).

## Remaining visual and coverage issues

The handoff already records several acceptance blockers. They should remain open even after the implementation defects above are repaired:

- The alphabet is incomplete. About 15% of ink still comes from each occurrence's own trace, and letter bodies are not all semantically identified.
- The remaining ra, mim and waw drawings have not all been individually accepted for smoothness.
- Grey letters can be too heavy. The handoff's example is approximately 8 px in the photograph versus 14 px in the written nun. Grey receives a wider photo-check tolerance, and some extra-ink correction logic exempts it.
- Pale tips can be darker and blunter than the source. The ring and fill model needs to preserve the intended pointed shape.
- The madda under glare on page 394 remains uncertain. A more confident explanation does not replace a clearer observation.
- Rules for distinguishing faint grey print from show-through need evidence from the reverse sides of the leaves where ambiguity remains.
- The page 578 heading and basmala remain photographs. Frames and margin signs are outside the current drawn output.
- The owner has not accepted the latest five-page result at the required phone scale.

The figure of 96.9% must not be used to imply that only 3.1% of the alphabet work remains. It weights common text classes heavily and does not measure mastered outlines, mark attachments, ink treatments or placement correctness. The remaining rare forms can require disproportionate effort.

Sources: [handoff open items](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/HANDOFF_MUSHAF_VECTOR_POC_2026-11-12.md:123), [viewer limitations](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/viewer_limits.html), [census](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/census.py).

## Feasibility assessment

**Yes, I think the intended result is achievable.** A faithful vector edition of one fixed printed book is a bounded task. The existing five-page output demonstrates useful shape reuse, vector drawing, mark identification and ornament construction. The remaining difficulties concern recovering and representing the edition faithfully, rather than an inability to render the result as vectors.

That judgment does not establish a schedule or guarantee success from the photographs already available. Blur, glare, overlapping ink and show-through can leave more than one plausible original shape. Additional algorithm tuning cannot uniquely recover information that the source does not distinguish. Targeted retakes, examination of the physical book and comparisons with other clean copies are necessary in those cases.

### What a complete alphabet needs to mean

A usable alphabet for this task needs named contextual forms, valid joined groups or ligatures, marks and their variants, joining rules, ink behavior and attachment points. It also needs baseline anchors and spacing information. A single rigid drawing for each Arabic character is not a sufficient model of the variations described in the handoff.

The alphabet should be complete relative to the book's actual visual requirements. Each occurrence should resolve to a reviewed master or a justified explicit variant. A rare form can have its own master; it must not remain an unexplained trace selected merely because matching failed. Taking a master from one sharp exemplar is consistent with the owner's rule against averages.

The census and 47-page shortlist can guide acquisition. They cannot certify that every visual requirement has been captured. Completion needs an inventory connecting the book's occurrences to the actual usable drawings.

### How baseline placement should work

The owner's instruction to type from the alphabet while respecting a baseline is a sound direction. Each glyph or joined group should know its baseline relationship. The compositor should place that anchor deliberately, with marks attached to their letters or groups.

Respecting a baseline still needs to preserve intentional stacked words and documented offsets in the printing. Those are part of the layout model. They should not be confused with photographic bend or removed by an unconditional snap.

The current snapping option is a local correction experiment. It is not yet a demonstration of this complete layout model. The proposed model should separate photographic distortion, glyph shape and intentional placement, so that changing one does not silently redefine the others.

A general-purpose font is not a prerequisite for the requested product. A semantic vector renderer with reusable masters and explicit page layouts is a plausible implementation. That is an architectural recommendation, not a claim that the current code already supplies it.

### What fidelity should measure

The requested clean, uniform symbols intentionally discard photographic texture and ink damage. Fidelity should therefore preserve the clean printed design, including its real variation, while excluding those artifacts. Literal pixel equality to a photograph would conflict with the requested cleanup.

This interpretation does not replace the owner's 4x photo criterion or permit discretionary beautification. A genuine visible contour or placement difference remains a defect unless source evidence establishes that it is one of the artifacts the owner asked to remove. Where the image is ambiguous, the physical book or a clearer capture must settle the question; “cleaner” is not itself evidence of fidelity.

The 4x phone review remains the relevant visual acceptance condition. Internal pixel thresholds need to be related to that displayed scale; a low median residual alone does not establish that no visible error remains.

Moving a photo comparison together with a corrected word can be useful for checking its local outline. It cannot independently prove that the new placement is right, because both images then share the same movement. Keep separate evidence for local shape fidelity and for the line's overall geometry. A straight guide drawn over a photograph is also not a substitute for inspecting the newly rendered line.

### How much of the current approach should continue

Retain the photo processing, sharp-exemplar selection, useful learned masters, semantic mark work, justified geometric symbols and visual inspection tools. Strengthen the representation around named glyphs, text spans, attachment and layout, and repair the validation before further tuning.

More photographs alone will not repair incorrect validation or ambiguous ownership. More baseline fitting alone will not complete the alphabet. These are separate workstreams with separate completion evidence.

Full-book runtime, package size and phone performance remain unproven. Measure them once the representation is stable. The handoff's constraint on porting before whole-book processing should remain part of that planning; there is no measured basis here for a firm duration estimate or a claim that GPU work is necessary.

## Recommended continuation

1. **Preserve a coherent reference.** Keep the E: result intact and establish one separate working candidate with explicit source, configuration and artifact identity. Do not write to D:.
2. **Repair the evidence needed for the first experiment.** Correct both ruler-coordinate checks, expose unsupported endpoints, preserve protected bodies and prevent the photo guard from clipping lawful SNAP movements. Use a compact candidate manifest and the relevant small failure tests. Expand identity and review-dependency infrastructure after the small comparison supports proceeding.
3. **Produce a small baseline demonstration.** Use page 578 lines 1, 2 and 6. Show old and new whole lines, enlarged endpoints, and snapping enabled and disabled where applicable. Account explicitly for the unsupported stretch and the suspected intentionally lowered body. Inspect actual rendered output.
4. **Demonstrate one complete semantically composed line.** Every body and mark should have an identity, chosen drawing, ink and placement relationship. Preserve joins and intentional offsets. Eliminate unexplained fallback within that demonstration and verify the final drawing against the text and source evidence.
5. **Complete the edition-wide alphabet as its own deliverable.** Resolve the glyph inventory, grey weight, pale tips and alphabet smoothness across the edition's required forms, marks, variants and ink treatments. Produce an inspectable alphabet and joins specimen. Acquire sharper evidence for unresolved forms. Use the census to prioritize, not to declare completion or silently limit the alphabet to five pages.
6. **Rebuild the five-page candidate.** Produce all expected lines from one coherent state. Reopen affected prior decisions. Check complete lines, every endpoint and stacked word, and all four ink treatments, then obtain the owner's 4x phone review.
7. **Test generalization and full-page scope.** Use pages not employed to tune the rules, including rare forms and difficult layouts. Complete headings, basmala, frames and margin signs for the claimed full-page product. Confirm phone behavior and resource use before scaling to the whole book.

This order supplies evidence early enough to change the design without repeatedly rebuilding five pages around an unproven correction. The detailed plan below specifies how to carry it out.

## Detailed implementation plan

This is a proposed implementation plan, added on 12 November 2026. The changes and experiments below have not been performed. The plan develops the existing pipeline in small steps, preserving the useful source processing and drawings. It does not authorize or report a whole-book run.

### 1 Establish an isolated candidate and repair the known defects

Use the E: reference as immutable input and keep new work in a separate directory on a healthy drive. Existing cached observations can be reused through explicit input paths. New cuts, rulings, alphabets and outputs must go to the candidate directory. Avoid links or defaults that let an apparently local operation overwrite the reference. Leave the unrelated repository changes and the `work` junction alone. Do not write to D: or use the GPU for this work by default.

Introduce a build manifest before further geometry changes. It should record a build ID, source-file hashes, configuration, dependency versions, photo hashes, book-text version, alphabet and anchor revisions, and expected page slots. Hash large unchanged inputs once and retain those identities; modification times alone are insufficient. Every line output records its dependencies. The page manifest enumerates the lines expected from the source layout, rather than merely collecting whichever files happen to exist.

Write stages to temporary outputs on the same healthy volume, validate them, and replace only the candidate's destination. A partial candidate must not replace the last complete result. Keep four independent states: execution succeeded, iteration converged, validation passed, and owner accepted. None implies the next.

The first code changes should be narrow and independently verifiable:

| Existing location | Specific change | Small verification |
|---|---|---|
| Old and new `rule.py` paths, held-out rosettes | Use the renderer's canonical line coordinate; make the conversion explicit | Both controls give the expected prediction on a known example; their exact artifacts are compared through the corrected convention. |
| `rule.py`, hidden ends | Hide every observation type in the region and retain unsupported endpoints in the report | A rosette inside a hidden end no longer influences its fit; an empty end appears as unsupported. |
| `compose.py`, SNAP | Separate accepted, unsupported and explicitly protected bodies | A protected stacked group stays fixed while an eligible neighbouring group moves. |
| `compose.py`, SNAP and final photo guard | Compare corresponding local shapes before clipping; keep placement checking separate | A known legal translation preserves its final position, contour and topology rather than being clipped against the old photo pose. |
| `inventory.py`, output lookup | Prefer the master actually emitted; preserve source classification only as evidence | A substituted mark fails even when the original cut assignment remains correct. |
| `checks.py`, reviewed decisions | Bind decisions to the affected output and evidence | A larger discrepancy at the same coordinates reopens the finding. |
| Run scripts | Check every job's status and every expected fresh artifact | A deliberately failed page job cannot leave a success marker or a publishable candidate. |

The initial deliverable is a trustworthy small candidate and report, not another complete five-page rebuild. Preserve the existing 03:55 outputs for visual comparisons while these changes are verified.

For that first comparison, the minimum package is an isolated input/output directory, a compact file listing the relevant hashes and settings, corrected coordinate/endpoint handling, verified anchors and group relationships for the three passages, safe SNAP behavior including its photo guard, and actual rendered comparisons. Manually verified records for these passages are sufficient to test the hypothesis. Complete drawing-ID migration, automatic text/image alignment, classification of every fallback, and a global decision-dependency system are later work, not prerequisites to seeing whether the baseline correction works.

### 2 Represent the book independently of the photographs

Use three explicit coordinate spaces: source-photo pixels, canonical page coordinates, and glyph-local coordinates. Retain the current 2844 by 4527 page grid initially to avoid unnecessary migration. Record every transformation between spaces. A measured point must identify its space; a glyph's anchor must not accidentally become a photographed page coordinate.

Add inspectable records around the existing data rather than immediately replacing every pickle or rewriting the renderer. The minimum model is:

| Record | Required information |
|---|---|
| Source observation | Photo hash, printed page, orientation, line/word identity, crop bounds, coordinate transform, quality and uncertainty, observed contours and landmarks. |
| Glyph master | Stable ID, semantic letter or ordered token span, joining context, variant, source exemplar, supporting observations, vector contours and holes, baseline anchor, advance, entry/exit join anchors, mark anchors, ink treatment and review state. |
| Output occurrence | Stable page/line/word/token identity, chosen master and geometry hash, transform, ink, baseline relationship, intentional offset if established, mark parent, join neighbours, and final geometry reference. |
| Layout group | Connected run, ligature or explicitly stacked subgroup, member occurrences, internal attachments, group baseline and any supported layout offset. |
| Finding and decision | Detector/version, build, affected occurrence IDs, measurements, source/output hashes, evidence image, status, reason and review date. |

Master IDs must survive regrouping; the alphabet's current numeric cluster positions are not suitable permanent identities. Keep an explicit migration map from old drawing IDs to the new records.

Preserve the exact source text and a mapping from any parsed tokens back to its original codepoints. Dots and marks belong to identified letters or declared groups. A ligature can cover several ordered text tokens, and one letter can have several visible components. Consequently, correctness is not a one-to-one count between Unicode characters and shapes.

Use the app's book data as the starting transcript, with page-number mapping recorded explicitly. Where the photograph and transcript appear to disagree, create a discrepancy record and resolve it against the edition. Do not silently normalize away a Qaloun mark or change the app's read-only book data to fit a proposed drawing.

### 3 Convert the remaining trace ink into a finite work queue

Export every current own-trace occurrence with its text span, crop, ink, segmentation, candidate masters and rejection reasons. Classify it as a poor observation of a known form, incorrect segmentation, valid joined form, missing contextual variant, or uncertain identity/ink/attachment. Group recurring cases without merging away their individual evidence.

Use two priorities in parallel: frequent cases that affect much of the output, and rare cases whose semantic correctness is unresolved. Report counts by cause, distinct form and ink area. This prevents the common forms from making a percentage look nearly complete while rare signs remain unexplained.

For text-to-image alignment, verify page identity, orientation and verse boundaries first. Within a verified line, consider legal right-to-left sequences of candidate shapes and text spans. A candidate may represent one letter, a supported multi-letter form, or an unresolved region. Compare contours, joining state, marks and placement; require exact ordered text coverage. Dynamic programming over these alternatives is a practical proposed implementation, provided overlapping candidates and stacked groups are represented explicitly.

Do not make a cut solely to force equal counts. An overhanging kaf can require a better separation; a genuine joined form can remain one master spanning several letters. When two interpretations remain plausible, retain the alternatives and their evidence. Text constrains the answer but must not cause a missing stroke to be invented.

Initially exercise this on one example from each cause, including an overhanging form, a joined compound, a rare variant and a blurred mark. Then apply it to all unexplained occurrences in the three-line baseline experiment and the five pages.

**Exit condition:** every fallback has an identified cause and next action. The final alphabet milestone requires each case to resolve to an evidenced form; merely assigning a name to an arbitrary traced chunk does not resolve it.

### 4 Curate masters and joins from sharp evidence

For each semantic form and context, choose the sharpest clean exemplar. Other copies check whether a hook, notch, opening or long terminal is real; they do not contribute averaged contours. Statistical estimates of repeatability or anchor uncertainty may combine observations, but the actual master outline remains derived from the selected source.

Before promoting a master, inspect its holes, connected components, terminals, stroke envelope, join positions and baseline relationship. Keep the source crop and a close comparison alongside it. Distinguish multiple photographs of one printed occurrence from independent printed examples. Retakes can resolve blur but do not prove that a shape recurs elsewhere.

A form occurring only once can receive a dedicated master after a sharp observation and direct verification. Its limited evidence remains explicit. If the outline is still unclear, leave it unresolved instead of smoothing a guess into apparent certainty.

Start composition with rigid masters at the canonical scale. Select an observed variant when a form is systematically longer, narrower or differently shaped. Permit only measured, bounded adjustments within a variant. Record adjustment magnitude and reject transformations that erase openings, blunt terminals or change stroke weight without evidence. The measured spine squeeze belongs to photo correction; it is not permission to stretch arbitrary glyphs by the same amount.

For joins, record the entry and exit point, tangent and stroke width from clean examples. Reuse a supported connector or compound when possible. Where connector length must vary, vary it within measured bounds while preserving tangent and width continuity. Compare enlarged seams for wedges, double thickness and gaps. If this fails repeatedly for one construction, introduce a justified compound rather than increasing deformation freedom indefinitely.

Ink ownership follows the semantic construction. A joined compound containing black and red letters needs component or boundary metadata. Same-ink unioning must preserve the map back to its occurrences. Differently colored parts need a compatible common boundary. Genuine printed overlaps, such as the documented waw/nun contact, should be represented specifically rather than triggering a global rule that all bodies must be separate.

**Exit condition:** each promoted master has usable semantic, geometric and provenance records, and a change to it can identify every affected occurrence.

### 5 Separate baseline geometry from intentional placement

After converting observations into common page coordinates, use an explicit observation model:

```text
observed landmark height = intended line baseline
                         + photographic deformation
                         + intentional group offset
                         + glyph-local landmark height
                         + measurement error
```

These terms must not be allowed to explain the same displacement arbitrarily. Keep the photo deformation smooth across the page, and avoid adding a free curve to every line. Fix the scale and redundant affine terms, retaining one explicit page origin. In the initial experiment, fix intended line baselines to the current uniform-pitch grid. Otherwise, a component of the sheet that varies only down the page can trade freely with individual line heights, even after affine terms are fixed. This is an initial coordinate and layout model, not proof that the printing has perfectly uniform line spacing. Admit line-spacing variations only with separate evidence and explicit constraints on overlapping sheet modes.

Similarly, do not introduce a free offset for every word merely to reduce the residual. Intentional group offsets require their own supporting evidence. These constraints give the parameters a consistent numerical meaning; they do not prove whether a displacement in one photograph belongs to the print or to page curl.

Build a small set of independently supported baseline anchors first. Prefer clearly understood feet or joins on sharp contextual forms. The current `heights.py` measurements can propose anchors, but selecting whichever top, centre or bottom agrees best with the existing ruler cannot independently prove that ruler correct.

For page 578, calibrate supporting anchors on other pages and freeze them before testing the page. Keep calibration, fit and validation observations separate. A form without independent evidence must not validate itself. Where anatomical interpretation is uncertain, inspect the book or a clearer source instead of converting statistical agreement into a baseline fact.

Fit the simplest shared deformation supported by those observations. Choose any additional flexibility using withheld observations, not by improvement on the same fitted points. Mark deliberate offsets on connected runs or subgroups only when supported by evidence. A displacement greater than 12 px is a reason to investigate, not proof of intentional stacking.

Fit the whole page, but initially render only these passages:

| Passage | Question to resolve | Required comparison |
|---|---|---|
| Page 578 line 1 | How should the unsupported right end continue, and is the lowered body in the stacked word intentional? | Whole line, right-end context and stacked group; preserve competing interpretations until evidence distinguishes them. |
| Page 578 line 2 | Does the composed relationship of «إلى», «ربها» and «ناظرة» match the printing? | Old result, corrected shared-sheet result and composition using explicit anchors. |
| Page 578 line 6 | Does the larger endpoint error and local wobble disappear without disturbing the rest of the line? | Complete line plus detailed endpoint and interior comparisons at identical scale. |

For the line 1 gap, search for usable landmarks in visible bodies even if those bodies are not yet admitted to the alphabet. A manually verified landmark belongs in the general observation system with provenance and uncertainty, not as a hard-coded word correction. Compare level continuation and a softly constrained continuation as hypotheses. If the photograph cannot distinguish them, obtain a second sharp view with different camera/page geometry and sufficient neighbouring context. Persistent layout across views supplies evidence unavailable from a single ambiguous image.

Cross-view agreement is corroboration, not automatic recovery of absolute printed geometry. A non-affine change in the assumed layout can sometimes be absorbed by corresponding changes in the photo warps while leaving all views consistent. Fixing the frame and line grid does not, by itself, settle every unsupported relationship. For this endpoint, identify the additional fact that anchors the decision: a verified alignment in the physical book, or a suitably controlled reference capture with independently checked page/landmark geometry. Record its uncertainty. If the available evidence cannot distinguish plausible interpretations at the required viewing scale, keep the endpoint unresolved. Do not call the imposed uniform grid a recovered measurement of the printing.

Compose each supported group on the line baseline plus any established intentional offset. Move its attached marks with it; preserve internal distances and joins. Detached letters and stacked subgroups retain their own relationships. Estimate horizontal spacing separately so that a vertical correction does not silently change widths or justification.

Make the local contour guard aware of these movements before interpreting a SNAP result. The existing final guard can remove moved ink, as described in finding 9. A diagnostic with that destructive stage disabled can isolate the placement experiment, but it must be labelled unvalidated. The accepted pipeline needs a source-pose or transform-aware shape check and a separate unchanged-source placement comparison.

During any alternating recut/refit process, freeze the master geometry and independent anchor table. Otherwise changing the anchors to follow the new ruler can create apparent convergence without independent improvement. Record maximum movement across the full line, including its endpoints, and changes in form assignments.

A proposed initial engineering gate is two consecutive iterations with stable assignments and at most 0.5 canonical-page px movement anywhere, with a five-pass limit. These are starting diagnostic parameters, to be checked against measurement repeatability; they are not accepted visual tolerances. Reaching the cap means convergence was not demonstrated. Reject a candidate that worsens independently supported layout even if its average residual improves.

If the shared sheet still fails, first inspect incorrect identities, anchors and excessive flexibility. Next improve the source evidence. Only if reliable observations show deformation that the model cannot represent should a constrained local mesh be tested, with the same withheld-region checks. Keep unresolved geometry visible throughout. A more flexible warp must not be the automatic response to every disagreement.

**Exit condition:** the three passages establish both endpoint behavior and treatment of intentional placement in actual rendered output. No five-page rewrite should be justified solely by a better fitted statistic.

### 6 Solve grey weight and pale tips as geometry problems

For grey symbols, separate the printed stroke envelope from its screened photographic texture. Start with the known nun and representative grey marks. Compare sharp grey copies with the corresponding black forms. Reuse topology where supported, but determine the grey contour from grey evidence. Filling a heavier black outline with grey does not fix its weight.

A controlled weight variant should move the appropriate contour locally while preserving height, joins, holes and terminals. Uniformly shrinking a whole glyph to match one measured stroke width is unsuitable. If a common adjustment cannot explain the clean grey examples, create a separate supported grey master. Check the full family of affected grey occurrences before applying it broadly.

For pale forms, retain the owner's chosen fill and ring as the starting style. Represent the outer silhouette and inner fill boundary explicitly near tips and black/pale junctions. A constant-width outline can consume a narrow tip; the terminal may require supported taper geometry or a controlled local ring width. Test one pointed terminal and one black/pale junction first. Preserve a smooth tip without inventing fill where the source gives none.

Both treatments need final rendered comparisons, including small openings and joins. Colour correctness cannot compensate for an incorrect contour, and a wider tolerance for grey must not automatically waive a visible weight error.

**Exit condition:** the known grey-weight and pale-tip defects are resolved, and the same construction passes on independent occurrences of those forms.

### 7 Acquire photographs to answer specific unresolved questions

Make each capture request identify the question it must settle: a missing contextual form, an opening hidden by blur, the grey envelope, a suspected show-through mark, or an endpoint relationship. Rank pages by how many unresolved needs they cover, extending the census objective to marks, ink and ornaments. The 47-page shortlist is a starting pool, not an automatic request to photograph every page immediately.

Begin with a small batch to validate the capture method. Preserve whole-page identity and frame context, plus sharp detail with neighbouring baseline references. Use sufficiently strong diffuse light and check the target for glare, clipping and motion blur before expensive processing. An alternative lighting or viewing direction is useful when glare hides a contour. Retain original files and capture metadata.

For suspected show-through, obtain the appropriate reverse-side image, mirror and register it, and inspect whether the suspicious feature agrees. Treat this as evidence; do not blindly subtract the reverse image, which could remove genuine front-side ink where features coincide.

Use the physical book for ambiguities the available images cannot settle. Batch a few labelled crops with specific factual questions. Routine matching and numerical decisions should not require the owner to inspect every occurrence. When a proposed visual step needs the owner's judgment, show that inexpensive comparison before a long run, following the handoff's workflow.

**Exit condition:** each capture resolves an identified uncertainty or establishes why it remains unresolved. A better-looking image alone does not close the underlying issue.

### 8 Make validation independent and sensitive to real defects

Use three separate checks: semantic correctness of what was emitted, integrity of the final geometry, and fidelity of placement and shape to source evidence. None should infer success solely from the input classifications used to construct the output.

Semantic validation accounts for the exact ordered text spans, required marks, contextual forms, inks and attachment. It permits declared ligatures and multiple components without allowing duplicate or missing textual coverage. Geometry validation follows each occurrence through cleaning, clipping, joining and final vector emission; otherwise correct metadata could describe a damaged outline.

Concretely, decode and render the final exported paths through a verification route independent of the compositor's postprocessing. Compare them with the reviewed master geometry under the declared transform. Outside explicitly declared join or clipping regions, inspect contour displacement, components and holes. Inside those regions, compare the supported connector or compound and the intended topology and terminals. Retain occurrence/group ownership through the export. The join regions must be bounded by the declared construction, not expanded after a failure to exclude the discrepancy.

This supplies a reference for whether export and postprocessing preserved the chosen drawing. It does not prove that the chosen master itself matches the book; that still requires source evidence and visual acceptance. Keep these two questions distinct.

Check components, holes, dots, terminals, seams and ink boundaries against the reviewed masters and source. Compare local shape and overall placement separately. Preserve an unmodified-source view with the documented photo transform. A photo moved together with a word is useful for its local contour but cannot validate the same movement.

For difficult comparisons, render a frozen vector candidate back into photo coordinates using an independently established transform and the measured image softness. This is a proposed diagnostic for distinguishing contour mismatch from blur. Do not refit the master, local warp and blur simultaneously on the questioned region until the discrepancy disappears; that would make the comparison self-confirming. Ambiguous pixels remain uncertain evidence.

Replace coordinate-only review keys with stable affected-occurrence identities and dependency hashes. Use explicit states such as open defect, unresolved source, accepted intentional difference and fixed with verification. Keep raw measurements visible after a difference is accepted. A shared-master change reopens affected occurrences; a placement or detector change invalidates its dependent decisions. Where dependency tracking is incomplete, reopen the relevant page.

Verify the validators using small intentional corruptions:

| Introduced defect | Expected detection |
|---|---|
| Missing line or line copied from an old build | Completeness or dependency failure. |
| Failed parallel job with old output still present | Failed candidate; no success publication. |
| Wrong emitted mark with the original cut assignment retained | Output identity or final geometry failure. |
| Edited or missing exported path while all semantic IDs remain correct | Independent final-path comparison fails. |
| Equal-count body swap, missing dot, duplicated vowel | Ordered text coverage or ownership failure. |
| Wrong ink or a closed sukun/damma opening | Ink or topology failure. |
| Larger difference near an old reviewed coordinate | Reopened finding. |
| Displacement confined to the last word | Endpoint failure despite a good line-wide average. |
| A protected stacked group moved by SNAP | Placement failure. |
| A correctly translated known stroke passed through the final photo guard | Its final position, contour and topology match the translated reference; clipping against the unsnapped photo fails the test. |

Include valid controls: a supported ligature, a documented overlap and a correctly preserved intentional offset must pass. These tests verify meaningful failure detection rather than simply repeating the implementation.

### 9 Reserve unseen evidence and define phone acceptance

Register all pages already used for learning or tuning. The five repeatedly reviewed pages and the 75 harvested pages are development evidence. They remain useful regression cases but cannot establish unseen-page performance. Group all retakes of a printed page together when assigning data roles.

Choose additional pages whose visual evidence has not influenced master selection, thresholds or manual corrections. Freeze code, masters and settings before examining their results. Distinguish two experiments: unseen layouts rendered with already reviewed forms, and acquisition of genuinely new forms followed by testing on separate occurrences where they exist. Report singleton forms as having limited independent evidence.

Once a failure on an unseen page guides a change, that page becomes development evidence. Retain other untouched pages for the next evaluation. The census can use text from the whole book without making its photographs independent training and validation data simultaneously.

For device acceptance, freeze the candidate and record the viewer, phone/display settings, whole-page scale and exact meaning of 4x. Inspect all lines and endpoints on all five pages, not only selected crops. Include grey and pale forms, joins, dots, openings, the remaining alphabet contours, stacked groups and all page elements within scope. Provide whole-line context alongside enlarged detail.

The phone remains read-only over adb under the handoff's constraints. Use the existing permitted review route; the plan does not assume an installation or device modification. Any later change invalidates acceptance of the affected output.

**Exit condition:** the exact candidate passes structural and visual checks, has no unresolved acceptance issues in its stated scope, and receives the owner's 4x acceptance. Numerical metrics support that decision; they do not replace it.

### 10 Complete full-page elements and scale only after the representation holds

Treat headings, basmala, frame segments, margin signs, digits and flourishes as a finite separate inventory with the same provenance and review rules. Reuse geometric construction where the print supports it. Separate each marker's reusable frame from its page-specific number and coloured cells, and verify both against the page. A valid one-off ornament can have its own reviewed vector element.

A full-page vector claim fails if a heading silently remains a photograph. Keep raster comparison images in the inspection view separate from the actual vector output and its completeness report.

After the difficult passages and five pages are accepted, measure processing cost, master reuse, output size and phone rendering on a small additional batch. Preserve a clear record of which forms remain uncovered over the whole book. Do not extrapolate from the 96.9% text frequency figure to an effort estimate.

Before whole-book processing, follow the handoff's requirement to port beyond the exploratory Python pipeline. Use the accepted small outputs as equivalence fixtures so the port preserves semantic records and rendered geometry. Select the implementation and concurrency from measurements and the machine's shared workload, with bounded workers and thread counts. This plan makes no unmeasured speed or storage promise.

### Delivery milestones and stop conditions

| Milestone | Concrete deliverable | Condition for advancing |
|---|---|---|
| A Trustworthy small build | Compact manifest, corrected relevant interfaces and focused failure tests for the three passages | Missing/stale/failed outputs cannot pass within the experiment; its data and settings are identifiable without a global infrastructure rewrite. |
| B Explained inventory | Every current fallback classified, with semantic spans and a source-evidence queue | No anonymous residual bucket; the next action for each unresolved class is known. |
| C Baseline demonstration | Page 578 lines 1, 2 and 6, with whole-line and endpoint comparisons | Unsupported geometry and intentional offsets are resolved; anchors and checks are independent enough to support the conclusion. |
| D Complete difficult line | One line emitted from named masters/compounds, including marks, joins and inks | Exact text coverage and faithful final geometry, with no unexplained trace fallback. |
| E Complete edition-wide alphabet | Book-wide inventory of required letter forms, contextual variants, marks, joins and ink treatments; reviewed masters; an inspectable alphabet/joins specimen | Every required inventory item is evidenced and usable, with no unexplained fallback or unresolved form. The 431 theoretical classes are a starting inventory, not proof of visual completeness. |
| F Complete five-page candidate | Coherent pages, completed in-scope elements and current review ledger | All classes pass and the owner accepts the frozen output at 4x. |
| G Generalization evidence | Untuned pages, new-form acquisition results and resource measurements | The same acceptance standard holds beyond the five development pages. |
| H Whole-book edition | Complete occurrence-to-form mapping, vector pages and final device results | Every required page element and unresolved issue is accounted for over the full book. |

Some work can proceed in parallel: fallback classification and capture planning can follow milestone A while the baseline experiment proceeds; grey/pale master work can proceed once identities are reliable. Large renders depend on stable masters and layout. Any failed visual milestone returns to its specific cause; it must not be resolved by widening a tolerance until the row becomes green.

Milestones E and F may progress in parallel, but both are required to satisfy the user's complete-alphabet-plus-larger-POC request. Alphabet closure must be checked against the edition's actual visual inventory and any uncovered occurrences; a specimen that only covers the five pages is insufficient. Conversely, producing every final book page is not a prerequisite to reviewing and completing that alphabet inventory. Milestone H remains the later whole-book product.

The first implementation deliverable should therefore combine milestone A with the smallest semantic and anchor records needed for the three page 578 passages. It should show a corrected measurement and an actual rendered comparison before committing to a broader rewrite. This is the earliest test of whether the proposed architecture resolves the failure that stopped the previous work.

## How the owner can help

The page-frame dimensions already provided establish scale and proportions. Preserve those measurements and their original definition when using them; the owner should not need to repeat information already recorded. The most valuable additional contribution is direct evidence that distinguishes the intended printing from photographic distortion, blur, glare or show-through.

### Priority contributions

| Priority | Contribution from the owner | Preparation and follow-through by the agent |
|---|---|---|
| 1 | Answer precise questions with the physical book in hand: whether two words share a writing baseline, whether a mark touches its letter, or whether a faint feature is actually printed. | Supply labelled crops, mark the exact points to compare and state the unresolved question. Record the answer against the relevant occurrence and apply it to the appropriate fault class. |
| 2 | Provide a targeted original photograph when existing images cannot settle a specific detail. Preserve page context and use even lighting with the page as flat as safely possible. An alternative lighting direction can expose a contour hidden by glare. | Inspect the existing photos and retakes first. Explain what additional evidence is missing, check the new capture before expensive processing and retain its original file. |
| 3 | Supply a controlled geometric reference for a difficult passage: a sharp photograph with a ruler beside it in the same plane, or a direct confirmation of a particular alignment in the book. | Specify the reference points and required context before requesting a measurement. Record measurement uncertainty. A ruler image supplies local scale; it does not by itself resolve page curvature or establish the correct baseline. |
| 4 | Photograph the reverse side of a leaf where show-through remains ambiguous. | Identify the suspicious region, register the mirrored reverse image and use the correspondence as evidence. Do not automatically subtract it from the front image. |
| 5 | Review a frozen candidate at the normal 4x phone scale and identify concrete visible differences, such as a heavier stroke, blunt tip or lowered word. | Supply the exact candidate and a reproducible view. Record the location and observation, then inspect all similar occurrences rather than fixing only the reported spot. |

For the five current pages, the corresponding reverse-side photographs are:

| Page being reconstructed | Reverse side |
|---|---|
| 7 | 8 |
| 104 | 103 |
| 301 | 302 |
| 394 | 393 |
| 578 | 577 |

Request these selectively when a real ambiguity remains. This is not a requirement to photograph all five backs immediately.

### The most useful immediate check

Prepare a labelled comparison of **page 578 line 1** before asking for more measurements. The two questions are whether «كلا» and «العاجلة» share the same writing baseline, and whether the apparent lowered placement within «تحبون» is present in the physical printing.

The agent should mark the exact letter landmarks being compared. Descending tails and bowls need not end at the writing baseline, so comparing the lowest visible points without those labels could answer a different question. The lowered placement is still a hypothesis, not an established intentional feature.

The owner's earlier confirmation about page 578 line 2 is the model for this contribution: it exposed an alignment error that the numerical checks missed. Preserve that answer as evidence and avoid reopening the same question without a specific reason. Ask for a new close-up only if the existing photographs and book-in-hand observation leave a remaining uncertainty.

### Keep the human workload focused

The agent remains responsible for identifying routine forms, preparing comparisons, diagnosing failures, tracking evidence and checking every affected occurrence. The owner should not have to label thousands of shapes or diagnose the algorithm. Batch a few clearly labelled factual questions, accept an uncertain answer as uncertainty, and concentrate human effort where access to the physical book can settle something the available images cannot.

## Completion criteria

| Area | Evidence needed before calling the relevant goal complete |
|---|---|
| Artifact consistency | All expected lines, manifests, source settings and checks identify the same reproducible build. |
| Alphabet | The edition-wide required inventory has named, reviewed forms and explicit justified variants, demonstrated in an inspectable specimen; no required form or unexplained trace fallback remains unresolved. Five-page coverage alone does not satisfy this requirement. |
| Text correctness | Actual emitted bodies and marks correspond to the text, including sequence, ink, dots, openings and attachment. |
| Baseline and layout | Every endpoint is accounted for; intentional offsets are preserved; no visible unintended displacement remains. |
| Shape fidelity | Smooth intended contours, correct stroke weight and pale tips, and no remaining visible defects at the specified phone scale. |
| Source ambiguity | Glare, blur and show-through uncertainties are resolved with evidence rather than silently accepted as successful matches. |
| Review decisions | Each accepted difference has a specific reason and belongs to the inspected artifact; later changes trigger appropriate review. |
| Page completeness | Every element claimed as vector output is actually vector, including headings and ornaments when the scope is the whole page. |
| Generalization | Untuned pages and rare forms pass the same checks and visual review. |
| User acceptance | The owner accepts the coherent candidate on the phone at 4x. |

The feasibility judgment is positive. The current evidence supports continuing the project with these corrections; it does not support declaring the POC finished or promising that the existing photographs alone will resolve every remaining detail.

## Adversarial review and judge decisions

On 12 November 2026, at the user's request, two separate agents reviewed this document: a defender and a critic, both configured as GPT-6 Astra with ultra reasoning. The primary agent acted as judge, checked the disputed source paths and revised the document. The reviewed pre-debate document had SHA-256 `37B6D69D9EFC7E58AD929CFBC374F8A65739640CF4DF46EFB609ED9686D27232`.

**Verdict: retain the core assessment and implementation findings, with the corrections below.** The defense established that the review's key defects are supported by source and saved artifacts. The criticism identified one missed prerequisite for the proposed experiment, one overstated statistic and several material gaps in the plan. The defender accepted those corrections after rebuttal. Agreement was not treated as proof; the judge separately checked the inherited coordinate bug, the reuse classification and downstream processing, and the SNAP/photo-guard interaction.

| Disputed point | Judge decision | Revision made |
|---|---|---|
| Whether SNAP only causes false photo flags | Criticism upheld. The final guard can also clip legitimate moved ink. This remains a dormant-path risk, not an observed defect in the preserved pages. | Added finding 9, a prerequisite for the SNAP experiment, and a translated-shape test. |
| Whether a five-page alphabet can satisfy the requested goal | Scope criticism upheld. The prior milestones left alphabet closure too ambiguous. | Added a distinct edition-wide alphabet milestone and specimen; requested completion requires it and the larger POC. |
| Whether more views establish the true baseline | Criticism upheld as a limit on inference. Additional views do not alone remove all layout/warp ambiguity. | Required the disputed relationship to be anchored by independent book or controlled-capture evidence and uncertainty. |
| Whether 51% means unchanged learned contours | Factual correction upheld. `whole` is a pipeline category, with transformations and later edits still possible. | Corrected the verified-state wording and separated provenance from final contour reuse. |
| Whether the older ruler provides clean numerical control | Criticism upheld. Both ruler paths contain the coordinate mismatch. | Expanded finding 2 and required correction of both numerical controls while preserving the old visual reference. |
| Whether the first experiment needs extensive infrastructure | Sequencing criticism upheld. Minimal intent was stated but the prerequisite boundary was unclear. | Explicitly limited the first package to the three passages; deferred global migration and automation. |

The final-geometry test was also made operational: alter an exported path while preserving its correct metadata, and require an independent contour/topology comparison to detect the damage. The user's 4x photo criterion remains binding; the phrase “clean printed design” does not authorize aesthetic normalization or weaker acceptance.

Neither agent found a substantive reason to reject the main conclusions that the current POC is unfinished, the existing code has validation gaps, and the goal is a plausible engineering undertaking. Successful semantic reconstruction, edition-wide alphabet closure and final fidelity remain to be demonstrated. This adversarial review changed documentation only; it did not implement fixes, run the production pipeline or establish phone acceptance.
