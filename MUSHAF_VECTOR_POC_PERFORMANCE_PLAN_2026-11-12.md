# Mushaf vector POC performance improvement plan

12 November 2026

**Recommended order: remove repeated work, measure the remaining costs, port selected CPU kernels, and benchmark a GPU implementation of image recovery.** The eventual production port should reuse the proven numerical operations and approved vector masters. Translating Python calls without changing the work performed is not sufficient evidence of a speed improvement.

This plan complements the [fidelity review and implementation plan](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/REVIEW_MUSHAF_VECTOR_POC_2026-11-12.md). It is based on source inspection, saved timing records and a read-only hardware snapshot. No new performance benchmark has been run and no processing script has been changed for this document. Proposed gains below are hypotheses unless explicitly identified as recorded measurements.

## Scope and operating constraints

The E: tree is the preserved reference. The active C: tree contains the unfinished baseline experiment and mixed artifacts. Benchmark a coherent source/configuration/input set in a separate output directory on C: or E:, identifying every dependency. Do not benchmark an accidental mixture of old written pages and new cuts or rulings.

Do not access the failing D: drive for benchmark work. Keep the original reference and the repository's `work` junction unchanged. Use bounded processes and explicit native-library thread limits on the shared machine. The existing GPU search remains disabled by default. GPU experiments must fit the available resource budget without displacing the owner's server workload; inadequate headroom means using the CPU path.

The handoff records an eventual native port before whole-book processing. That requirement is separate from proving which changes improve runtime. This document does not initiate a whole-book run or a port.

## What the existing evidence establishes

| Evidence | Recorded result | What it supports |
|---|---|---|
| Earlier alphabet profile | ECC fitting accounted for about 60% of learning time. | Reducing fitting work was a justified target in that version. It is not a current profile. |
| Coarser ECC fit | Reported grouping time fell from 747 s to 330 s. On 626 pairs, median fit difference was 0.011 px and 624 decisions agreed. | Work reduction can be substantial. Workloads were slightly different, and the two changed decisions prevent claiming exact equivalence. |
| CUDA likeness search on RTX 4070 | About 2.33 ms per copy, versus 2.25 ms for CPU batching. | The implemented GPU search did not outperform the measured CPU batch path. |
| End-to-end grouping comparison | 101 s for CPU batching versus 95 s for ordinary CPU threads, with the same 1,260 groups from 8,000 copies. | This is a CPU-versus-CPU comparison, not a GPU end-to-end benchmark. |
| Saved photo-strip processing | Page 301 log: about 64.9–103.8 s per strip; page 578 log: about 129.8–317.3 s. | Source processing deserves measurement. These timings combine ink separation, blur estimation and recovery under historical conditions. |
| Read-only hardware snapshot on 12 November | Intel Core i5-13600KF, 14 cores/20 logical processors; RTX 4070, 12,282 MiB total and 10,241 MiB used at inspection. | Concurrency and GPU memory need explicit budgets. The snapshot is not a reservation or a prediction of later availability. |

Sources: [historical CPU optimization](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/MUSHAF_VECTOR_POC_2026-11-10.md:377), [GPU experiment and CPU comparison](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/card.py:11), [batch-run log](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/out/log_ab_batch.txt), [page 301 strip log](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/out/log_p301_a.txt), [page 578 strip log](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/out/log_p578_a.txt).

The strip timer finishes before the preview remap in `run_line.py`. Therefore those historical strip times do not prove that remapping is the bottleneck. They also exclude some page-loading work. The earlier report's rough photo-stage estimates must not be used as isolated measurements of one operation.

## First priority improvements to the existing code

### 1 Evaluate page deformation once per unique column

The experimental `Sheet.__call__` builds B-spline bases for flattened X coordinates. In a line's photo view, every image row repeats the same X values and uses the same canonical line Y. Rebuilding that basis for every pixel repeats identical work and creates large temporary arrays.

Evaluate the deformation for the unique row of X coordinates after the relevant squeeze mapping, then broadcast the result over the strip. For a whole-page preview, perform the calculation once per distinct line band. Preserve the exact coordinate convention and interpolation behavior.

This is an algebraic reuse opportunity, not a proposal to reduce image resolution. Verify array agreement and final preview geometry before measuring its share of the complete render time. A large reduction in this operation alone must not be reported as an equally large page-level speedup.

Sources: [spline basis](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/rule.py:76), [sheet evaluation](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/rule.py:102), [photo-view grid](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/compose.py:1492).

### 2 Reuse unchanged glyph matches during correction passes

`write_line` resolves every owned part against the alphabet. A line can be written initially and rewritten during refusal and paper-correction passes, repeating matching for parts whose inputs did not change.

Separate immutable base matching from subsequent decisions. Cache the base result by part geometry, alphabet identity and matching configuration. Each pass receives its own mutable result records and applies refusal or clipping decisions independently. Do not cache a result record that later composition mutates and then reuse it as though it were pristine.

Invalidate the cache when cuts, candidate masters, relevant ink information or matching settings change. Measure how many calls are avoided and whether memory growth offsets the time saved. Photo decisions that depend on the changed render still need to run.

Sources: [repeated resolution loop](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/compose.py:835), [correction passes](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/compose.py:1718).

### 3 Prepare alphabet-derived data once per revision

Page composition recalculates rough-drawing exclusions and photo templates. Separate page processes also load and prepare their own library copies. Use a bounded persistent worker initialized for one alphabet revision to reuse immutable templates, softened fields and indexes.

Key these caches by content/configuration identity, not only modification time. Keep page-specific decisions outside them. Start with process-local reuse; a complex shared-memory format is unnecessary until duplicated memory is measured as a constraint.

Sources: [library preparation](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/write.py:28), [per-page template preparation](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/compose.py:1605).

### 4 Reuse fixed fitting setup

The new ruler repeatedly builds spline bases, line-polynomial rows and regularizers for withheld-rosette and endpoint fits. Cache the parts that depend only on the observations and frozen model configuration, then select the applicable rows for each fit.

Robust weights and excluded observations still change the weighted system. Do not reuse a solved factorization or weighted normal matrix when its inputs differ. Preserve the corrected validation behavior: caching must not reintroduce a held-out observation through a derived quantity.

The blur-kernel estimator likewise rebuilds a regularization stencil whose structure depends on the kernel radius. Cache its unscaled structure and apply the current sample-count/regularization factor. Reuse it within the robust fitting loop. The weighted data contribution must still be recomputed when weights change.

Sources: [sheet fit setup](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/src/rule.py:155), [blur estimator](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/psf.py:17).

### 5 Reduce candidate setup and unnecessary allocations

Cache a query shape's prepared canvas for each required candidate size. Reuse vectorized width, height, area and joining-signature filters before expensive fitting. The implementation already caches some comparison data, so identify the remaining repetitions rather than adding duplicate caches.

Semantic filtering can narrow the search later, once identities are reliable. It must retain every legitimate candidate; a faster search that systematically excludes a rare correct form is a correctness regression.

Profile temporary allocations in ink separation and iterative recovery. Reuse buffers where ownership is clear. Check array contiguity and conversions at boundaries rather than repeatedly copying fields inside inner loops.

Sources: [candidate matching](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/write.py:47), [existing candidate filtering](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/alphabet.py:427).

### 6 Coordinate workers and native threads

`run_page.sh` starts three line workers. Each worker can hold a full photo and its derived fields. `run_line.main` already reuses its `Photo` across the lines assigned to that process; the opportunity is reducing duplication across workers, not claiming the image is reloaded for every line.

Compare one persistent page worker with a small number of workers using explicit BLAS and OpenCV thread limits. Record total runnable threads and peak memory, not just Python process count. More workers may increase throughput or may lose time to duplicated preparation, memory pressure and contention; measure both cases on the same input.

Start benchmarks conservatively with one task worker and one native thread, then test a small bounded configuration. The 20 logical processors are not evidence that 20 simultaneous page jobs are appropriate on this shared host. Do not add page workers around an already heavily threaded inner operation.

Sources: [page worker launch](C:/Users/barou/Desktop/Workspace/TunisianPrayerTimes/mushaf-vector-poc-backup-2026-11-12/out/run_page.sh:4), [photo reuse within a worker](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/run_line.py:194).

## Native code candidates and language choice

Many expensive operations already execute inside OpenCV, NumPy or SciPy native implementations. A Rust or C++ wrapper around the same convolution or matrix product does not remove its underlying cost. Native work is most useful where it fuses operations, reduces allocations and crossings between layers, or replaces repeated whole-array scans with a better algorithm.

| Candidate | Proposed change | Required proof |
|---|---|---|
| `clean._geodesic` | Replace repeated full-mask dilation/scanning with a native multi-source queue traversal over the same 8-neighbour graph. | Exact distance maps, including multiple seeds, disconnected regions and unreachable pixels; unchanged downstream tail geometry. |
| Ink separation | Fuse the repeated colour transforms and bisection updates in a native CPU kernel. | Same bracketing, iteration count, clipping, dtype behavior and resulting ink classifications. |
| Blur-estimator sample preparation | Construct sample data directly into reusable buffers, or test blockwise accumulation to reduce peak memory. | Preserve the weighted fit and solver behavior; inspect conditioning and final contours. |
| Contour and candidate bookkeeping | Move measured high-frequency custom loops into a compiled implementation. | Demonstrated profile share and equivalent ordered results; avoid porting code merely because it is Python. |

The geodesic implementation is a particularly clear algorithmic candidate: each current iteration dilates and scans the component mask, while a queue can visit each reachable pixel once. The actual benefit depends on how much total time this function consumes. See [clean.py](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/clean.py:49).

For production, Rust is a reasonable main engine consistent with the project's recorded direction: explicit ownership, bounded concurrency, artifact management and custom processing kernels. C++ is a direct integration option for OpenCV-heavy components and CUDA-facing code. There is no need to select two full parallel implementations. Use a narrow native boundary and benchmark the operation, not the language label.

Retain the corrected small Python pipeline as a comparison implementation during migration. Preserve source and numerical settings. Port one measured component at a time, then compare complete line output. A port is complete only when the required behavior and fidelity survive it.

## GPU experiments worth considering

### First candidate is resident iterative blur recovery

`recover_kernel` repeatedly applies two convolutions, an optional Laplacian and elementwise updates. Transfer one existing recovery patch and its kernel to the GPU, keep intermediate arrays there for every iteration, and transfer the final result back once. Measure the complete operation including setup and transfers.

Begin with the exact patch boundaries already supplied by `Strip`. Preserve reflection padding, kernel orientation, luminance/chroma settings, iteration counts and blending. If a patch must be subdivided further, repeated iterations propagate information across tile boundaries. An ordinary single-filter halo is not automatically sufficient: exchange the necessary boundary state during iteration or use a justified dependency region. Artificial reflection at every new tile edge can introduce seams.

Use the current CPU result as the numerical reference, with explicit precision settings. Mixed precision or changed stopping criteria are separate accuracy experiments, not incidental performance switches.

Sources: [recovery loop](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/psf.py:80), [existing patches and blending](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/strip.py:125).

### Second candidate is fused ink separation

Ink separation performs two 13-step bisections with repeated nonlinear colour calculations. A fused GPU implementation could avoid intermediate allocations and retain the fields on the device if recovery follows immediately. Compare it with a fused CPU implementation as well as the current array code.

Source: [ink separation](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/strip.py:21).

### Blur fitting and remapping need separate measurement

At radius 10 and 30,000 sampled rows, the blur estimator's float64 matrix with offset column occupies about 106 MB before weighted copies and solver buffers. Matrix preparation, weighted products, Cholesky and nonnegative least squares may dominate differently across photographs. Measure them separately. A GPU matrix product followed by frequent CPU solver synchronization may provide little total benefit.

Likewise, remapping and colour operations are candidates only to the extent that they occupy measured runtime. The historical strip timer is not evidence that remapping dominates.

### Keep the existing GPU glyph search off initially

The current implementation uploads batches, groups work by canvas size, performs many small transforms and copies results back. It leaves fitting and greedy grouping on the CPU. Possible experiments include caching master Fourier transforms, changing batch sizes and reducing synchronization, but these consume memory and may affect ordering.

The recorded result provides no reason to prioritize this implementation over the recovery experiment. The 101 s versus 95 s comparison must remain labelled CPU batching versus CPU threads.

Source: [batched search implementation](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/card.py:175).

### Respect memory and the shared service

A 6144 by 8192 float32 RGB array occupies 576 MiB. The current photo object retains three such fields, approximately 1.69 GiB in host memory before other arrays. Copying that entire design to the GPU would consume much of the spare memory observed during inspection.

Prefer the existing strip/recovery patches and a bounded queue. Record peak GPU memory and account for temporary buffers, not just input size. Recheck availability at execution time; the earlier hardware snapshot is not an allocation entitlement. Benchmark with the owner's normal service constraints and do not claim a speedup that depends on evicting its workload.

Source: [photo fields](E:/Workspace/TunisianPrayerTimes/mushaf-vector-poc/src/photo.py:109).

## Longer-term reduction in work

Once masters, joins and page placements are accepted, page generation should reuse those vector paths and transforms. Reconstructing, matching, rasterizing, cleaning and tracing an already approved occurrence on every rebuild performs work that a semantic vector representation can avoid.

Separate expensive acquisition and validation from ordinary rendering. Retain the ability to rerun source comparisons when a master or placement changes, with explicit invalidation. Preserve final geometry verification: direct reuse is beneficial only if joining, colour boundaries and export remain faithful.

This is an architectural performance opportunity aligned with the fidelity plan. It is not yet a measured improvement, and it must not bypass the unresolved alphabet and baseline work.

## Benchmark protocol

Use small representative fixtures before timing whole pages:

- The corrected page 578 lines 1, 2 and 6 for layout and composition.
- One sharp source strip and one softer source strip for acquisition cost.
- Representative grey, pale, narrow-join and topology-sensitive shapes from the existing issue list.
- A fixed set of matching pairs, including candidates close to acceptance thresholds.

Record the exact fixture identities when creating the benchmark. An unchanged archived artifact can serve as a performance reference while still having known fidelity defects; label those separately. Do not silently repair correctness while also attributing the whole runtime change to an optimization.

Instrument these stages separately:

| Stage | Measurements |
|---|---|
| Decode and photo preparation | Loading, colour conversion, paper/noise fields, retained memory. |
| Ink separation | Luminance/chroma time and temporary allocations. |
| Blur estimation | Sample construction, regularization setup, weighted products and solver time. |
| Recovery | Patch count, dimensions, iterations, convolutions and memory. |
| Matching and learning | Candidates examined, fits performed, cache hits and chosen identities. |
| Ruling and withheld tests | Design preparation, solves, observation counts and coordinate convention. |
| Composition and final geometry | Correction-pass count, matching reuse, raster/contour work and clipping. |
| Output | Photo previews, serialization, export and independent geometry verification. |

Measure first-run source processing separately from warm-cache composition. Do not flush system-wide caches on the shared machine. Record the cache state actually used, the worker/native-thread configuration, elapsed and CPU time, peak memory, I/O and GPU transfer time where applicable.

For GPU measurements, synchronize the measured work at timing boundaries so that elapsed time includes completion, not only asynchronous submission. Report device execution separately from total wall time including transfers. Distinguish warmed execution from GPU initialization, allocator or transform-plan setup, and any compilation costs; retain those costs in the relevant first-run result.

Use the same inputs and settings for each before/after comparison. Begin with a small number of repeat runs, reporting the median and observed range; alternate variants if host load is drifting. Increase repetitions only when variability prevents a useful conclusion. Report kernel-level and full-line or full-stage gains separately.

Every result should include:

```text
experiment ID and source/configuration hashes
fixture and dependency hashes
change being measured
cache state and worker/native-thread settings
before/after elapsed time and observed range
peak host/GPU memory and transfer/IO cost where relevant
semantic, topology, contour and placement comparison results
changed decisions or unresolved differences
decision: keep, reject, or investigate
```

## Correctness gates for performance changes

For reuse and caching changes, seek identical discrete results and unchanged final geometry. Where floating evaluation order changes, set comparison tolerances before the run from the required operation and repeatability. Do not choose a tolerance after seeing the discrepancy merely to pass the optimization.

Require exact agreement in text coverage, glyph/variant choices, required marks and ink ownership unless a separately reviewed correctness change explains a difference. Compare holes, connected components, terminals, joins and baseline positions. A small mean array error can conceal a lost dot or closed opening.

Test cache invalidation by changing a master, cut, ink setting and ruling independently. Test that mutable correction records do not contaminate cached base matches. For GPU recovery, include patch edges and overlapping blends. For native geodesic replacement, compare the entire integer distance map.

Run the independent final-path checks from the fidelity review, including damage introduced after correct glyph IDs are assigned. Keep the SNAP/photo-guard defect and the inherited rosette-coordinate defect resolved or explicitly excluded from the affected benchmark; faster execution does not validate a broken check.

No performance proposal should remove required checks, narrow the evaluated region, reduce fidelity or hide uncertain cases to obtain a better time. Fidelity changes require their own evidence and the same owner acceptance standard.

## Implementation sequence and decisions

| Order | Deliverable | Advance when |
|---|---|---|
| 1 | Compact benchmark fixtures, stage timers and a coherent baseline | Repeated runs are interpretable and every output identifies its inputs. |
| 2 | Column-wise deformation evaluation and cached base matching | Correctness comparisons pass and complete-line time or memory improves. |
| 3 | Shared preparation, fitting-setup reuse and bounded worker comparison | Benefits survive realistic cache and host-load conditions. |
| 4 | Profile of the remaining expensive operations | The next target accounts for a meaningful measured share. |
| 5 | One native custom kernel and one resident GPU recovery experiment | Each has an evidence-backed keep/reject decision; retained changes improve the complete relevant operation within resource limits and pass fidelity checks. |
| 6 | Production port and direct vector composition | Proven behavior is preserved; remaining photo/validation dependencies are explicit. |
| 7 | Controlled larger-batch measurement | The accepted representation and resource budget justify whole-book scaling. |

If a proposed optimization does not improve the complete relevant stage, retain the simpler implementation. If the GPU path only wins with unavailable memory or unacceptable service interference, keep it disabled. If a native rewrite merely reproduces the cost of an existing library call, redirect effort to the measured bottleneck.

The first practical targets are therefore column-wise sheet evaluation and reuse of unchanged part matches. The first GPU target is resident blur recovery, subject to a fresh stage profile. The eventual language choice should support the accepted architecture; it is not a substitute for measuring and reducing the actual work.
