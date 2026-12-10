# Mushaf vector POC performance results

12 November 2026. One improvement at a time, from [the performance plan](MUSHAF_VECTOR_POC_PERFORMANCE_PLAN_2026-11-12.md). Each entry follows the plan's record format. Numbers are what my timers reported on a shared machine; other jobs ran beside them and the readings moved by up to about 60 % between repetitions, so I give medians and ranges, and I alternated old and new runs.

The tree changed is the C: copy, `mushaf-vector-poc-backup-2026-11-12/`. The E: tree and the D: drive were not touched. The benchmark scripts are in `mushaf-vector-poc-backup-2026-11-12/src/dev/perf/`, with this session's `results/`, `logs/` and the page runs' saved files (`page_out/`, 27 MB). The scripts write only into those folders; the page benchmark refuses any other write into the tree.

## Summary

| Entry | What | Where | Effect, by my timers | Outputs | Decision |
|---|---|---|---|---|---|
| perf-1 | Page bend once per column in the photo views | `compose.photo_views` | views 12.6 -> 3.2 s a page | identical | keep |
| perf-2 | Glyph matches reused over a line's correction passes | `compose.Matches` | matching step -17 % (p578) and -23 % (p394) | identical | keep |
| perf-3 | Signed distances through OpenCV's exact transform | `alphabet._sdf`, `_edt` | 35-47 -> 8.5-16 s a page | identical (fixed after review) | keep |
| (env) | Python 3.12.2 -> 3.14.10, same library versions | interpreter | not measured, as asked | identical (p578) | owner's choice |
| perf-4 | Each drawing's roughness measured once per alphabet | `compose.rough_drawings` | 11 -> 0.2-0.4 s a page (warm) | identical | keep |
| perf-5 | The bend's B-splines made once | `rule._basis` | single-place calls 5 -> 1 s a page | identical | keep |
| perf-6 | Pages side by side, BLAS 1 + OpenCV 2 a process | `out/run_write_parallel.sh` | five pages 680 / 406 -> 178 / 98 s | identical | keep (new chain) |
| perf-7 | Blur estimator's samples into one matrix | `psf.estimate_kernel` | kernel fits -14 % | identical | keep |
| perf-8 | No copies in the recovery loop | `psf.recover_kernel` | 1-2 s a strip | identical | keep (small) |
| perf-9 | Fewer OpenCV threads for strips side by side | strip chains | slower: 78 -> 106-124 s | identical | reject |
| perf-10 | Blur recovery on the card | `psf._recover_gpu` (CUDA torch for 3.14) | strips about -30 % | not identical: outlines move <= 0.003 px | ON (owner, 12 Nov.); `VPOC_GPU_RECOVER=0` turns it off |
| perf-11 | Iso-contours in Rust (scikit-image's `find_contours`, ported exactly) | `rust/vpoc_native`, `trace.find_contours_high` | contour step 6.2 -> 2.1 s a page (p578) | identical | keep; `VPOC_NATIVE=0` turns it off |
| perf-12 | Outline fit in Rust (SciPy's least-squares spline included) | `trace.outline_segments` | outline step 7.8 -> 2.2 s a page (p578, loaded) | gate 0.01 px; on five pages identical | keep; `VPOC_NATIVE_OUTLINE=0` |
| perf-13 | Hole filling in Rust (exact flood fill) | `clean.fill_holes`; `clean.whole`, compose, write | 5.6 -> 1.0 s a page (p578, loaded) | identical | keep; `VPOC_NATIVE_FILL=0` |
| perf-14 | Signed distances in Rust (exact Euclidean transform) | `alphabet._sdf` | wall about the same; CPU 43.7 -> 14.1 s (p578), 58.6 -> 21.9 s (p394) | identical | keep; `VPOC_NATIVE_SDF=0` |
| perf-15 | The bend loop's arithmetic in Rust, written in place | `alphabet.bend` | bends -12 to -18 % (about 1 s a page) | identical | keep (small); `VPOC_NATIVE_BEND=0` |
| (probe) | `likeness` and `settle` measured; one 3-channel blur for the bend's three | `alphabet` | the two are 94-95 % OpenCV, thread count changes nothing; the blur: -10 % | blur not identical | blur rejected |
| perf-16 | The page map asked by a row and a column, broadcast | `byphoto.flat_dark`, `flat_red`, `markers.flat_fields` | 4.7 -> 1.9 s (p578), 5.8 -> 2.4 s (p394) | identical | keep |
| perf-17 | The kernel fit's sample matrix taken from windows | `psf.estimate_kernel` | the step 6.8 -> 2.2 s a strip; strips 10 to 11 s faster (loaded) | identical | keep |
| perf-18 | The robust rounds' row weighting in Rust, into one buffer | `psf.estimate_kernel`, `vpoc_native.scale_rows` | weighting 3.6x faster; strips 45.1 -> 42.7 s (p578 L6, quiet) | identical | keep; `VPOC_NATIVE_SCALE=0` |

Taken together on page 578 (Python 3.14, one page at a time, a quiet host): a page writes in about 77 to 82 s, against 107 to 112 s at the start. Five pages side by side take 98 to 178 s against 406 to 680 s one after another. These are separate runs on a shared machine, so the totals are rough. After perf-11 to perf-15, page 578 wrote in 57.5 to 60.9 s in profiled runs, one page at a time. Most of that fall came from perf-11 to perf-13; with perf-14 and perf-15 off, the same page took 60.9 s. Five pages side by side took 80.3 s at a quieter hour, and 117.6 to 145.5 s later under heavier load.

Findings beyond the entries:
- The strip stage's kernel fits depend on the number of BLAS threads (perf-7). Strips are reproducible only with the thread count they were made with.
- `OPENCV_FOR_THREADS_NUM`, set in several chains, has no effect.
- The plan's native-code candidate `clean._geodesic` takes 0.28 s of an 84 s page profile, and the ruler's fits take 0.01 s. I left both alone.

## perf-1 Page bend evaluated once per column

**Decision, mine: keep.** The photo views come out byte for byte the same. By my timer they take a quarter of the time they took, and the call's peak memory falls by about 280 MiB. For a whole page this is a modest gain: writing page 578 took 98.8 s instead of 107 to 112 s, about 8 to 11 % less. Everything the page writer saved was the same apart from its own timing fields.

### Change

`compose.photo_views` builds the photo pictures the viewer shows: each line's strip and the whole page, flattened and ruled. For every pixel it asked the page bend (`rule.Sheet`) where the baseline lies, building eleven B-spline bases for each of about 19 million points on page 578. But every row of a line's grid holds the same places across the page: the squeeze (`squeeze.LineSqueeze.back`) depends on X alone, and the bend is asked at one ruled height a line. The new code works both out for one row and repeats that row down the strip. For the whole-page picture it does this once for each of the 15 line bands.

The change is confined to `photo_views` in `src/compose.py`. The version before it is kept as `src/compose.py.perf0`. Its only caller is `write_page`.

### Record

```text
experiment ID       perf-1 (photo_views: bend once per column / line band)
source              compose.py.perf0 7a10c6a93cb2f261 (before), compose.py a66129e05ac7fcee (after),
                    rule.py e9e3aadc3a5f9402, squeeze.py 53a33142f15d37a1, page.py d9fa1c8df7393d05,
                    common.py e48422305dfeea2b, run_line.py 1d0363107c7978b7   (first 16 hex digits of SHA-256)
fixture             page 578, all 15 line strips + the page picture, as write_page asks for them
dependencies        out/ruling.pkl d9568fcde18e9a4d (kind "sheet", 05:05), out/squeeze.pkl 8fc4d0a0ef0dc065,
                    photo retakes/2026-11-11c/IMG20261111154016.jpg f45e4da26fc0a4a4,
                    strips out/p578_L01..L15.strip.pkl (hashes in results/perf1_p578_t3.json)
cache state         photo decoded on every call (as write_page does); OS file cache warm; nothing flushed
threads             one process; OPENBLAS/OMP/MKL 3 and cv2.setNumThreads(3) (the chain's BLAS setting);
                    also run with 1 thread
time, 3 threads     before: median 12.60 s (12.32 to 13.67), after: 3.21 s (3.18 to 3.64), 5 alternating pairs
  of which bend     before 9.18 s (9.01 to 9.82) on 19,216,908 points; after 0.034 s on 63,990 points (30 calls)
time, 1 thread      before 12.74, 20.37, 17.53 s; after 4.06, 5.44, 3.35 s (3 pairs; load drifted in pair 2)
peak memory         traced peak of one call 1,256 -> 978 MiB; process peak working set 1,345 -> 1,067 MiB
                    (each variant in its own process, 1 thread)
agreement           all 16 JPEGs byte-identical; every coordinate handed to the page map bit-identical
                    (0 of 2 x 19,216,908 values differ)
other branches      5 pages x lines 1, 8, 15 x 7 cases (sheet / older polynomial bend / none, with and without
                    the squeeze): JPEGs identical in all 35 cases; coordinates bit-identical for the sheet and
                    for no bend; with the older polynomial bend (out/ruling.r12a.pkl, not used by the tree now)
                    up to 255 of about 4.7 million coordinates differ by at most 4.6e-13 px
changed decisions   none (the views carry no decisions; see the page runs below)

page runs           compose.write_page("p578"), whole page, each in its own process, order old, new, new, old;
                    settings of out/run_write_one_by_one.sh (OPENBLAS/OMP 3; OpenCV left at its default, 20),
                    PYTHONHASHSEED=0; every save sent to the scratch folder, no other write into the tree allowed
  write_page        old 111.58 s and 107.21 s; new 98.82 s and 98.77 s
  of which views    old 12.47 s and 12.21 s; new 3.15 s and 3.15 s
  CPU time          old 212.0 s and 213.6 s; new 197.7 s and 191.1 s
  peak working set  old 2,773 and 2,770 MiB; new 2,701 and 2,703 MiB (the page's peak lies elsewhere)
  outputs           the 16 saved files (15 lines + the page): old against new, old against old and new
                    against new differ only in the 'seconds' timing fields; every other value, array and
                    JPEG is identical
```

### What this does not show

- The tolerance was set before the run: identical JPEGs, and coordinates identical or within 1e-9 px. The polynomial bend's 4.6e-13 px is inside it. I read it as BLAS summing a 13-term product in a different order for a short row than for a whole grid, but I did not confirm that.
- The view timings include decoding the 50 MP photo (about 0.65 s) on every call, as the page writer does.
- The page runs used the C: tree as it stands: the unvalidated sheet ruling of 05:05 and the tree's current parts and alphabet. They are a timing reference, not a correct page. The handoff's baseline fault and the other open fidelity points are unaffected and still open.
- Two page runs a variant is few. The views saved about 9 s a page. The rest of the page-level difference, between −1 and +4 s, is within the 4.4 s spread between the two old runs, so I credit the change with about 9 s only.
- Only page 578 was timed. The other four pages were checked for agreement on three lines each, not timed.
- `write_line` and `write_page` also ask the bend for single places, one call per part or place. Each call builds eleven B-spline objects. I did not count these calls or measure their cost; it may be worth a later entry.

## perf-2 Reuse unchanged glyph matches during correction passes

**Decision, mine: keep.** Every page writer output is the same on all five pages. By the matching step's own timer the change saves 9.5 s on page 578 and 17.2 s on page 394, which is 17 % and 23 % of that step.

### Change

`write_page` writes a line, lays it on the photo, and writes it again where the photo refuses a drawing or where ink lies on bare paper: up to six `write_line` calls a line. Each call matched every part against the alphabet afresh (`write.resolve`), although no part, drawing or setting changes between those calls. By my profile of page 578, 397 of 1,735 matches were such repeats, and each came out the same as the first.

The new `compose.Matches` keeps each part's first match for the passes of one line and hands out a deep copy on every call. A copy is needed because `write_line` changes its records afterwards (`dy`, `ink`, `piece`, `split`, `dark`, `update(...)`), and one pass must not see another's changes. A part is matched afresh if its record differs in anything, arrays byte for byte (the key leaves out `_ink`, the window sum that matching memoizes). It is also matched afresh if the library, its index or the candidate drawings for the part's joining signature are other objects. One `Matches` lives for one line inside one `write_page` call. The matching settings are module constants of `alphabet` and `write`, so they cannot change during that time; a new run makes new caches.

`write_line` takes the cache as a new optional argument, `matches`. Without it, as in the two dev scripts that call it, every part is matched afresh as before. The version before the change is `src/compose.py.perf1`.

### Record

```text
experiment ID       perf-2 (match cache over one line's correction passes)
source              compose.py.perf1 a66129e05ac7fcee (before), compose.py 0b10433bcdae573a (after),
                    write.py a6d0ffb22a77ac33, alphabet.py 6e363ad2860a6a50, parts.py 4bf91547b326232a
fixture             pages 578, 301, 7, 104, 394, whole pages as write_page writes them
dependencies        as perf-1: the C: tree's ruling.pkl (sheet, 05:05), squeeze.pkl, strips, parts (out_parts_w),
                    alphabet; unchanged during the runs
cache state         each page run in its own process; OS file cache warm
threads             settings of out/run_write_one_by_one.sh (OPENBLAS/OMP 3; OpenCV at its default, 20);
                    PYTHONHASHSEED=0; every save redirected to the scratch folder
tolerance (before)  every saved value identical except the 'seconds' timing fields
matches reused      p578 397 of 1,735; p301 449 of 1,902; p007 283 of 1,711; p104 183 of 1,513; p394 579 of 1,871
matching step       stage timer round the whole step (old: write.resolve; new: Matches.resolve):
                    p578  57.54 s wall / 112.5 s CPU  ->  48.02 s / 93.9 s
                    p394  74.80 s wall / 141.2 s CPU  ->  57.63 s / 106.8 s
                    the repeats had cost 13.54 s (p578) and 22.26 s (p394); with the cache the keys and copies of
                    all lookups cost 0.6 s on each page
page time           same profiled runs: p578 121.9 -> 110.6 s, p394 139.8 -> 126.1 s; unprofiled runs (one or two a
                    version a page) moved by up to 45 s between runs and do not resolve a change of this size
peak working set    unchanged within 10 MiB (2,664 to 2,771 MiB across pages and versions)
agreement           perf-1 against perf-2 on all five pages, perf-1 against perf-1 and perf-2 against perf-2 on page
                    578: the 16 saved files differ only in 'seconds' fields
cache tests         test_matches.py on 345 real parts of p578 lines 1, 2, 6 (308 written from a drawing): the
                    second answer equals a fresh match; changing a handed-out record (fields, ids, warp, the drawing
                    array in place) does not reach the next answer; on 6 drawn parts a changed cut, a changed ink
                    reading, a replaced master and another library object are each matched afresh and equal a fresh
                    match; a new Matches after a setting change answers as a fresh match under the new setting
review              three independent read-only reviews (aliasing, completeness of the key, behaviour
                    equivalence): no findings
changed decisions   none
```

### What this does not show

- The gain depends on how many correction passes a page needs: 183 to 579 repeats on these five pages.
- A `Matches` kept alive while a drawing is changed in place, or a setting is changed, would not notice. Nothing in the pipeline does either during a page. This holds for the way the cache is used now, not for any reuse.
- The profiled runs carry the profiler's own cost (a deep copy of each first match), so their page times are higher than plain runs.
- The first match of each part is still most of the matching time: about 47 to 57 s a page. The cache does nothing for that.
- The page outputs of these runs (140 MB) were not copied into the tree; the comparison logs in `src/dev/perf/logs/` were.

## perf-3 Signed distances through OpenCV's exact distance transform

**Decision, mine: keep, as corrected after review.** Every page writer output is the same on all five pages. By the step's own timer, the signed distances matching uses take 8.5 to 16.1 s of wall time a page instead of 34.9 to 47.0 s. CPU time does not fall: OpenCV spreads the transform over its threads (see below).

**Correction.** The first version below was not bit-exact everywhere. With one OpenCV thread and IPP on, which is how the alphabet learner runs, OpenCV takes another code path whose float32 distances are a few units in the last place off. From about 886 samples the read-back then failed. The page writer runs at OpenCV's default threads and was not affected; no learn ran with it. The fix and its tests are under "Review of perf-3 to perf-5" below.

This step was not in the plan's numbered list. I chose it because the first-match profile asked for it: in the plan's sequence, step 4 is to profile what remains and take the largest measured share. After perf-2, profiling every first match of page 578 in a fresh process (`src/dev/perf/prof_resolve.py`, 1,651 parts) put 29 of 76 s under the profiler into `alphabet._sdf`. That function makes two SciPy Euclidean distance transforms for every drawing it first meets, and two more for every bent comparison. Next came the bend loop (14 s), the likeness template search (11 s) and the ECC fit (8 s).

### Change

`alphabet._sdf` now takes both distance maps from `alphabet._edt`, which calls OpenCV's exact transform (`cv2.distanceTransform`, `DIST_L2`, `DIST_MASK_PRECISE`). SciPy and OpenCV both give the exact Euclidean distance to the nearest background sample. Their results differ only in rounding: OpenCV returns float32, while SciPy takes the root of a whole squared distance in float64. So `_edt` reads the whole squared distance back from OpenCV's value and takes its root in float64, as SciPy does. A mask with no background sample has no such distance, and there the two return different filler values. For that case `_edt` keeps SciPy's answer. The version before the change is `src/alphabet.py.perf2`.

### Record

```text
experiment ID       perf-3 (alphabet._sdf through cv2.distanceTransform, SciPy's float64 root kept)
source              alphabet.py.perf2 6e363ad2860a6a50 (before), alphabet.py a227bd1d53f54e70 (after),
                    compose.py 0b10433bcdae573a (perf-2) for both
fixture             pages 578, 394, 301, 7, 104, whole pages; for the unit test, 592 masks captured while
                    matching p578 lines 1, 2, 6, plus synthetic masks
dependencies        as perf-2, unchanged during the runs
threads             as perf-2 (OPENBLAS/OMP 3, OpenCV at its default 20); PYTHONHASHSEED=0; Python 3.12.2
tolerance (before)  unit test: identical float32 signed distances; pages: every saved value identical except
                    the 'seconds' timing fields
unit test           test_edt.py: 592 real masks and about 1,200 synthetic ones (random, smoothed blobs, specks on
                    large canvases, 1 x 1 to 1,400 x 1,400, all ink, no ink, inverted) give identical signed
                    distances. A first version without the fallback differed on 72 synthetic masks, every one
                    with no background sample; real masks never had none.
                    On the 592 real masks: SciPy 3.32 to 3.41 s, OpenCV 1.08 to 1.15 s (3 alternating repeats)
page runs           each page twice (old, new, alternating order), profiled; stage timer round alphabet._sdf
                    (4,433 to 5,351 calls a page):
                      page   _sdf wall s       _sdf CPU s       matching step wall s   page wall s
                      578    34.92 -> 8.52     46.4 -> 46.8     70.33 -> 35.17         160.1 -> 100.3
                      394    46.97 -> 16.08    53.4 -> 62.3     79.67 -> 60.43         172.0 -> 145.1
                      301    35.53 -> 13.03    40.6 -> 61.1     66.63 -> 54.47         163.2 -> 130.4
                      007    44.67 -> 12.77    46.4 -> 60.9     87.68 -> 56.36         186.1 -> 127.4
                      104    44.31 -> 9.96     61.1 -> 62.6     89.19 -> 36.81         175.4 -> 90.5
                    The machine was busy during these runs: perf-2's own matching step had taken 48 to 58 s on
                    two of these pages an hour earlier. I credit the change with the _sdf column only, 22 to 35 s
                    of wall time a page; the larger falls in the other columns are mostly the host's load.
peak working set    unchanged within 7 MiB
agreement           old against new on all five pages: the 16 saved files differ only in 'seconds' fields
changed decisions   none
```

### What this does not show

- CPU time rose by 0 to 20 s a page, because OpenCV's transform runs on several threads. Whether the step is also cheaper single-threaded is not measured yet; it belongs with the plan's thread item (6).
- The fallback for masks with no background is SciPy's own path, so it costs what it cost before. Real matching masks did not reach it.
- `compose.reweigh` and `write_piece` also call `_sdf`; their cost is inside the page totals, not in a timer of their own.

## Change of interpreter: Python 3.14.10

On 12 November the owner asked for the latest stable Python, as the default and in use, without measuring it. The latest stable release is 3.15.2 (25 October 2026). But scikit-image, which `trace.py` uses for every outline, has no stable build for 3.15 yet (only 0.27.0rc1), and shapely 2.1.2 has none either. Asked, the owner chose 3.14.10, the latest of the 3.14 line.

- Installed per user in `C:\Users\barou\AppData\Local\Programs\Python\Python314` from the python.org installer (`python-3.14.10-amd64.exe`, 33,498,520 bytes, signature valid, Python Software Foundation). The install ran through a one-off scheduled task, outside the Claude app's package, so that files and the PATH change land in the real profile; the task was removed afterwards.
- The user PATH now starts with `Python314\Scripts` and `Python314`. The `py` launcher defaults to 3.14. Python 3.12 is still installed: the owner's running jobs (mosque dataset, tiles.com supervisor, server.py) call it by its full path and are unaffected.
- Libraries for the pipeline, from wheels and at the same versions as on 3.12 (`src/dev/perf/requirements_py314.txt`): numpy 2.5.3, scipy 1.18.1, opencv-python-headless 4.14.0.94, pillow 12.3.0, shapely 2.1.2, scikit-image 0.26.0, uharfbuzz 0.56.1, psutil 7.2.2, and scikit-image's dependencies at their 3.12 versions. PyTorch is not installed on 3.14, so `card.py`'s GPU search (off by default) needs 3.12.
- Check: page 578 written on 3.14.10 with the perf-3 code against the same code on 3.12.2 (run E578n): the 16 saved files differ only in 'seconds' fields. Its speed was not compared, as asked.
- From here on the experiments run on 3.14.10. A Claude app session started before the change still finds 3.12 as plain `python` until the app restarts; the benchmarks call 3.14 by its full path.

## perf-4 Measure each drawing's roughness once per alphabet revision

**Decision, mine: keep.** Every page writer output is the same, with the cache cold and warm. With a warm cache, `rough_drawings` takes 0.19 to 0.26 s instead of 11 s on every page run.

This is the plan's item 3 (prepare alphabet-derived data once per revision). A whole-page profile of page 578 on Python 3.14 (cProfile, `results/prof_page_p578_py314.prof`) showed what page setup spends on the alphabet: 6.1 s under the profiler in `rough_drawings`, and under 0.2 s in the photo templates (`byphoto.small_templates`, `part_templates`). The same profile put the plan's native-code candidate `clean._geodesic` at 0.28 s of 84 s; I left it alone.

### Change

`compose.rough_drawings(L)` finds the drawings no part is written from: drawings seen five times or fewer that are still rough after cleaning. It cleaned and measured 540 drawings on every page run, although the alphabet changes only at a learn. Now each drawing's roughness is kept in `cache/rough_drawings.pkl`. The key covers the drawing's field bytes (dtype and shape included), the source of `clean.py`, the grid resolution `RES`, and the numpy, OpenCV and SciPy versions (`clean.py` uses those three). The file keeps only the drawings of the last library it served. A missing, unreadable or non-dict file is measured anew, and a failed write is ignored. The file is written to a temporary name and then renamed. The environment variable `VPOC_ROUGH_CACHE` moves the file; the benchmarks used it to keep the tree's `cache/` untouched. The version before the change is `src/compose.py.perf3`.

### Record

```text
experiment ID       perf-4 (rough_drawings: roughness kept per drawing field + cleaning code)
source              compose.py.perf3 0b10433bcdae573a (before), compose.py.perf4 92ff365af6b9fa4f (after);
                    clean.py 5463104f1ee3f52d unchanged
python              3.14.10 from here on
unit test           test_rough.py on the real library (1,723 drawings, 540 measured, 16 rough):
                    cold and warm cache give the old set; warm measures none; a drawing made smooth and one given a
                    rough drawing's field give what the old function gives on that library, and only the drawing
                    whose bytes were new is measured; back on the real library, the 2 changed ones are measured
                    again; a changed clean.py key measures all 540 again; a corrupt file, a non-dict file and an
                    unwritable path give the old set without an error
time (unit test)    three alternating repeats: old 10.94 to 11.27 s, cache cold 11.32 to 11.49 s, warm 0.35 to 0.47 s
page runs           3.14, profiled, saves redirected: p578 cache cold (11.38 s in rough_drawings), then p104 and
                    p578 warm (0.19 s and 0.26 s)
agreement           p578 cold and warm against perf-3 on 3.14 (run G578py314), p104 warm against perf-3 on 3.12
                    (run E104n): the 16 saved files differ only in 'seconds' fields
changed decisions   none
```

### What this does not show

- The first page after a learn, or after `clean.py` or a library version changes, pays the full cost plus about 0.3 s for hashing and writing.
- Several page processes started at the same moment with a cold cache each measure everything, and the last one to finish writes the file. Their answers are the same, so that costs time only.
- A dev script that passes part of the library rewrites the file with that part only. The next page run then measures the rest again; results stay right.

## perf-5 Make the page bend's B-splines once

**Decision, mine: keep.** Every page writer output is the same. By the step's own timer, the bend's single-place calls take about 1 s a page instead of about 5 s.

`rule._basis` built eleven SciPy B-spline objects on every call and evaluated them one by one. The page writer asks the bend (`rule.Sheet`) for single places about 8,600 times a page, one call per part or place; that is the cost perf-1 left unmeasured. Now the eleven splines are one spline whose coefficients are the identity matrix, made once for each (number of splines, derivative order) and kept in `rule._SPLINES`. One call gives every basis function. SciPy evaluates such a spline column by column with the same arithmetic as a single-column one, so the values are the same. The version before the change is `src/rule.py.perf4`.

```text
experiment ID       perf-5 (rule._basis: one identity-coefficient spline, made once)
source              rule.py.perf4 e9e3aadc3a5f9402 (before), rule.py 3083fae0f8deb69d (after)
python              3.14.10
unit test           test_basis.py: _basis for 9, 11 and 13 splines, derivatives 0, 1 and 2, on 11 sets of places
                    (page edges, beyond the page, single places, 5,000 random, full rows): bit-identical, sign of
                    zero included; asked again after other calls, the same. Sheet / bend_of on the real rulings of
                    the five pages: 1,580 single places, line grids and page grids bit-identical.
                    A single-place call: 179 to 183 us before, 32 to 72 us after (3 alternating repeats).
ruler               test_fit_sheet.py on page 578's readings (584 joins, 25 rosettes, 386 letters): fit_sheet and
                    hidden_ends give identical coefficients, line tables, info and leftovers. A warm fit takes
                    0.01 s either way, so the plan's item 4 (reuse the ruler's fitting setup) has nothing to gain at
                    this size; I left it.
page runs           3.14, profiled, rough-drawings cache warm; stage timer round rule.Sheet.__call__:
                    p578  8,620 calls  4.98 s -> 0.96 s;   p394  8,686 calls  5.27 s -> 0.98 s
agreement           old against new on p578 and p394, and the new p578 against the perf-4 run: the 16 saved files
                    differ only in 'seconds' fields
changed decisions   none
```

## Review of perf-3 to perf-5

Three independent reviewers read the three changes, one each, without my conclusions, and could run small checks. perf-5: no finding. perf-3: one bug. perf-4: two defects and two smaller points. I reproduced the perf-3 bug and fixed all of them.

**perf-3, bug (fixed).** `cv2.distanceTransform(DIST_L2, DIST_MASK_PRECISE)` is exact on OpenCV's own code path. With one OpenCV thread and IPP on, it takes IPP's path instead, and those float32 distances are a few units in the last place off. Reproduced (`probe_ipp.py`): with one thread and IPP on, 761 of 1,000,000 samples of a 1,000 px square with one background corner differ from SciPy, and 5,876 to 8,496 on larger squares. With IPP off, or at the default 20 threads, none differ. The alphabet learner sets one OpenCV thread around its thread pools, so its comparisons of large drawings would have changed. My own check found a second limit: even exact float32 distances cannot give back the whole squared distance once a distance of 2,048 samples is possible (9 samples of a 2,048 × 300 mask). Fix: `_edt` uses OpenCV only for masks whose diagonal is under 2,048 samples, and only in an OpenCV state that a one-time probe shows to be exact. The probe is a 1,400 px square checked against SciPy, once for each pair of thread count and IPP setting. Everywhere else SciPy is used, as before. Toggling IPP around the call was rejected: the learner calls OpenCV from several Python threads, and a global switch would change their calls too. Test: the module's `_sdf` against SciPy on the review's masks and 150 real ones, under 20 threads, one thread with IPP on, one thread with IPP off, and `setNumThreads(0)`: none differ. With one thread and IPP on, the probe chooses SciPy, so the learner gains nothing from perf-3.

**perf-4, defects (fixed).** (1) The key read `clean.py` from disk on every call, so an edit during a run would have stored old-code values under the new code's key. The key is now read once, as `compose` loads (`ROUGH_CODE`); a test shows `rough_drawings` no longer reads the file. (2) The key left out the measuring call itself (`field > 127`, `clean`, `rough`). That call is now its own function, `_roughness`, and the key includes its source. Smaller points: (3) the key was made even when nothing needed measuring, and failed if a source could not be read; now an unreadable source means no cache, and every drawing is measured as before (tested). (4) On Windows the rename fails while another page process reads the file, leaving a `.tmp` behind; now it is retried a few times, and the `.tmp` is removed whatever happens (tested with the file held open: the right set, no `.tmp` left, the cache update dropped).

Sources after the fixes: alphabet.py 8e87c135dda1374d (before the fix: alphabet.py.perf3a a227bd1d53f54e70), compose.py 3b67cbcdabb98bd8 (before the fix: compose.py.perf4 92ff365af6b9fa4f). The page outputs of the fixed code are compared below.

Page check of the fixed code (3.14, profiled): p578 (the rough-drawings cache rebuilt under its new key: 11.47 s) and p394 (warm: 0.37 s) against the perf-5 runs: the 16 saved files differ only in 'seconds' fields.

## perf-6 Write the pages side by side with few threads each

**Decision, mine: keep, as a new chain.** Five pages written at once, each process held to one BLAS thread and two OpenCV threads, took 178.0 s and 97.7 s in two trials. One after another with the settings of `out/run_write_one_by_one.sh` they took 679.9 s and 405.8 s: 3.8 to 4.2 times the wall time, and about twice the CPU. Every page's outputs were the same in both configurations.

This is the plan's item 6. Each page process ran OpenCV at its default 20 threads; the one-by-one chain sets only BLAS to 3. The older `out/run_write.sh` writes the five pages side by side, but with OpenCV unlimited, about 100 OpenCV threads on 20 logical processors (the handoff noted five unlimited processes running about ten times slower). First I checked that fewer threads change no result: page 578 with one BLAS thread and one, and then two, OpenCV threads, against the default setting gave identical outputs. Then the throughput, in two pairs in opposite order because the host's load moves.

### Change

- `compose.py` reads `VPOC_CV_THREADS` as it loads and sets OpenCV's thread count from it; unset, nothing changes. OpenCV's own `OPENCV_FOR_THREADS_NUM` had no effect here (`getNumThreads()` stayed 20).
- New chain `out/run_write_parallel.sh [TAG...]`: the pages side by side (`OPENBLAS/OMP/MKL 1`, `VPOC_CV_THREADS=2`, about 10 runnable threads), then `checks.py`. Poses and squeeze are kept, as in the one-by-one chain. The other chains are unchanged. I did not run the new chain for real, since it would have replaced the tree's written pages; the benchmark ran the same configuration with its saves redirected.

### Record

```text
experiment ID       perf-6 (pages side by side, BLAS 1 + OpenCV 2 a process)
source              compose.py 3b67cbcdabb98bd8 for every timed run (the VPOC_CV_THREADS lines came after:
                    compose.py c0690f7fd5276e24; before them: compose.py.perf5); rule.py 3083fae0f8deb69d;
                    alphabet.py 8e87c135dda1374d; Python 3.14.10
harness             src/dev/perf/run_pages_bench.sh (bench_page.py a page, saves redirected; rough-drawings
                    cache warm); thread setting through bench_page.py --cv-threads and BENCH_BLAS
identity            p578 with BLAS 1 + OpenCV 1 and with BLAS 1 + OpenCV 2 against BLAS 3 + OpenCV 20: identical
                    outputs (single page 161.1 s and 137.2 s wall, 157 s and 147 s CPU, on a loaded host)
trial 1 (par first) parallel  BLAS 1, OpenCV 2: 178.0 s wall for the five pages, 949 s CPU, page peaks 2.64 to 2.74 GB
                    in a row  BLAS 3, OpenCV 20: 679.9 s wall, 1,491 s CPU
trial 2 (seq first) in a row: 405.8 s wall, 1,035 s CPU (pages 76.7 to 81.9 s each)
                    parallel: 97.7 s wall, 522 s CPU (pages 80.6 to 95.9 s each, side by side)
memory              five pages at once: the five peaks add up to 13.5 GB (64 GB machine, 35 to 41 GB free during
                    the trials)
agreement           every page of all four runs against its earlier reference (p578, p394: the fixed-code runs;
                    p104, p007, p301: the perf-3 runs): the 16 saved files differ only in 'seconds' fields
changed decisions   none
```

### What this does not show

- Two trials. Both show the same direction by a wide margin, but the host's other jobs changed between them (trial 1 ran during heavier load).
- Five pages at once need about 13.5 GB. Many more pages at once would need a cap on the number of processes; the script starts one process for every page it is given.
- Only BLAS 1 + OpenCV 2 was timed side by side. Other mixes (one OpenCV thread, three or four processes) were not compared.
- The new chain itself has not run end to end on the tree.

## perf-7 Build the blur estimator's samples straight into one matrix

**Decision, mine: keep.** Every strip value is the same to the bit. The kernel fits take about 14 % less time: 37.4 to 37.6 s instead of 43.5 to 44.2 s for the 28 fits of one strip.

The photo-strip stage (`run_line.py`, `strip.Strip`) runs once a photo, but it would dominate a whole-book run: the plan's saved logs show 65 to 317 s a strip. A profile of page 578 line 6 on Python 3.14 (`src/dev/perf/prof_strip.py`, 77 s under the profiler) found these costs:

- `psf.estimate_kernel`, 43 s for 28 calls (14 kernels, two rounds). At this photo's scale the kernel radius is 16, so each fit has 1,090 unknowns over up to 30,000 sampled rows: a 262 MB float64 matrix, whose Gram product is formed in each of three robust rounds.
- `psf.recover_kernel`, 28.8 s, of which 19.9 s is 3,934 convolutions with a 33 x 33 kernel.
- Ink separation, 4.3 s.

The Gram products and the convolutions are the method's own numerics, and I found no change to them that keeps the bits. This is the plan's item for blur-estimator sample preparation ("construct sample data directly into reusable buffers") and part of item 4 (reuse the smoothness stencil within the robust loop).

### Change

`estimate_kernel` built its sample matrix as 1,089 gathered columns, then stacked them (float32), cast the result to float64, and appended the offset column: three full copies of up to 262 MB. Now the gathered columns go straight into one float64 matrix of the same layout, through flat indices. The smoothness stencil is made once for each radius (`psf._stencil`), and its product `L.T @ L` once a call instead of once a round. In the first round the weights are all exactly 1, so the rows are used as they are rather than multiplied by them. The numbers and their order are the same as before. The version before the change is `src/psf.py.perf6`.

### Record

```text
experiment ID       perf-7 (estimate_kernel: samples into one float64 matrix, stencil made once)
source              psf.py.perf6 348e83aebb200557 (before), psf.py.perf7 6dcc5028615141de (after); Python 3.14.10
fixture             page 578 line 6 (radius 16, 14 kernels), page 301 line 8 (the 12:24 retake, radius 15,
                    13 kernels); the 28 estimate_kernel calls of p578 L6 captured with their results
                    (capture_kernels.py)
unit test           test_ek.py, 3 BLAS threads: all 28 calls give the same h, b, rms and row count as the old
                    function and as the stored result; 3 alternating repeats: old 43.48 to 44.18 s, new 37.36 to
                    37.64 s
whole strips        prof_strip.py (nothing saved into the tree), full float32 precision against the old code's
                    strip: p578 L6 and p301 L8: x0, xc, m0, rc, kernels, offsets, misfits and row counts identical;
                    both also equal the strips stored in out/ (float16, as stored).
                    Under the profiler: p578 L6 77.1 -> 70.9 s; p301 L8 56.6 -> 52.9 s
changed decisions   none
```

### What this does not show, and a finding on threads

- **The kernel fit depends on the number of BLAS threads.** At one and at six OpenBLAS threads, the old function's 28 fits differ from the stored ones, which match three threads. The old and new functions still agree with each other at each thread count. So the strip stage reproduces its stored strips only with the thread count they were made with. Running strips with fewer BLAS threads, for example side by side, would change them slightly. That would need its own fidelity review; it is not a free speed change, unlike the page writer, whose outputs were the same at 1, 2 and 20 OpenCV threads.
- The chains that make strips (`out/run_page.sh`, `src/run_all.sh`, `src/run_pages.sh`, `src/run_strips.sh`) set `OPENCV_FOR_THREADS_NUM`. That has no effect: OpenCV stays at 20 threads a process. `run_page.sh` sets OpenBLAS to 2, the others to 3. Which count made each stored strip I did not trace; p578 L6 and p301 L8 match three.
- Peak memory of a fit should fall by about two copies of the sample matrix. I did not measure it.

## perf-8 No copies in the recovery loop

**Decision, mine: keep; a small gain.** `psf.recover_kernel` copied two float32 arrays on every iteration (`.astype(np.float32)` on arrays that already were float32) and made one more temporary for the smoothing term. Now `astype(..., copy=False)` and an in-place `+=` give the same values without the copies. The version before the change is `src/psf.py.perf7`.

```text
experiment ID       perf-8 (recover_kernel without redundant float32 copies)
source              psf.py.perf7 6dcc5028615141de (before), psf.py 59a69545eee5719a (after); Python 3.14.10
whole strips        not profiled, 3 BLAS threads, full precision against the old strips: identical (x0, xc, m0, rc,
                    kernels, offsets, misfits, rows)
                    p578 L6: perf-7 74.73 and 70.89 s, perf-8 69.31 and 69.77 s (order old, new, new, old)
                    p301 L8: perf-7 52.85 s, perf-8 50.98 s
reading             about 1 to 2 s a strip (2 to 3 %); the two perf-7 runs of p578 differ by 3.8 s, so the gain is
                    partly within the spread
```

## perf-9 (rejected) Fewer OpenCV threads for strips side by side

**Decision, mine: reject.** The strip chains run three line workers side by side, each with OpenCV at its default 20 threads. The page writer gained from capping OpenCV (perf-6), so I tried the same for strips, keeping BLAS at 3 threads, which the strips need (perf-7).

- **Alone:** page 578 line 6 at 1, 2 and 20 OpenCV threads came out identical, in 68.9, 69.2 and 69.3 to 69.8 s.
- **Side by side:** three strips (p578 L6, p301 L8, p578 L2), each run alternately with OpenCV at its default and at one thread, took 78.9 and 77.9 s with the default and 124.0 and 106.5 s capped at one thread. Total CPU was higher with the cap too. All twelve strips were identical, and p578 L6 and p301 L8 equal the references.

So the cap costs time once strips share the machine, and the strip chains keep OpenCV's default. Reading of the numbers, mine: three strips side by side take about 10 s longer than one alone, so the stage already uses the machine well.

Review of perf-7 and perf-8: two independent read-only reviewers (one each, 15 tool calls together) found no defect.

## perf-10 (experiment, off by default) Blur recovery kept on the card

**Decision: investigate; whether to use it is the owner's call.** This is the plan's first GPU target. `psf.recover_kernel` kept resident on the card makes a strip about 30 % faster. It is not bit-identical with the CPU, but in the traced line no shape, segment, word or symbol changes, and outline points move by at most 0.003 page px. It is in `psf.py` behind `VPOC_GPU_RECOVER=1` and is off unless that is set.

### Change

`psf._recover_gpu` runs the same accelerated projected-gradient loop as the CPU code, in PyTorch on CUDA: float32 throughout, TF32 off, deterministic cuDNN, every intermediate kept on the card, one transfer in and one out per call. It reproduces OpenCV's semantics: `filter2D` is cross-correlation anchored at the kernel's centre with `BORDER_REFLECT` (the edge sample repeated, built from flips because PyTorch has no such mode), and `Laplacian(ksize=1)` uses `BORDER_REFLECT_101`. With the switch on, any failure (no card, no torch, no memory) falls back to the CPU code with one printed line. The CUDA PyTorch is the one in `C:\Users\barou\pylibs\torch_cu126`, built for Python 3.12, so the GPU path runs only under 3.12. Under 3.14 it falls back to the CPU. The version before the switch was added is `src/psf.py.perf8`.

### Record

```text
experiment ID       perf-10 (recover_kernel on the card, VPOC_GPU_RECOVER=1)
source              psf.py.perf8 59a69545eee5719a (before), psf.py 02b1ae87c90a8ee1 (after; CPU path unchanged)
card                RTX 4070, 6,778 MiB free before and after (owner's server about 5 GB); peak use 16 MiB;
                    Python 3.12.2 with torch 2.14.1+cu126
calls               the 42 recover_kernel calls of p578 L6 (captured with their CPU results; kernels 33 x 33 and
                    47 x 47, windows 693 x 380 to 540, 40 and 60 iterations): CPU 26.8 s, card 3.26 s with
                    transfers and synchronised (first call 0.13 s); largest difference 3.8e-6, mean 1.5e-8; none of
                    18.1 million samples off by more than 1e-3; none across 0.5; the card repeats itself exactly
whole strips        not profiled, BLAS 3: p578 L6 69.3 s (CPU, perf-8) -> 48.8 s; p301 L8 51.0 -> 36.7 s
                    p578 L6: x0 up to 7.8e-5 off (mean 3.0e-7), xc up to 5.3e-6; the second-round kernel fits see
                    the changed recovery, so 630 of 15,246 kernel values and 3 of 14 offsets differ; as stored
                    (float16) 31,436 of 3.19 million x0 values and 10,257 xc values differ, each by one float16
                    step (0.00049); none across 0.5
                    p301 L8: kernels identical; x0 up to 1.4e-6, xc up to 2.2e-6 off; as stored 751 and 393 values
                    differ by one float16 step; none across 0.5
traced line         vec_compare.py: run_line.vector_stage on the stored strip and on the same strip with the card's
                    fields and kernels, with the same ink levels, in a scratch folder:
                    p578 L6 and p301 L8: the same shapes in every layer, the same segment counts, the same words
                    and pieces found, the same symbols, the same unexplained and extra ink counts and the same
                    residual on ink (to 5 decimals); outline control points move by at most 0.0027 px (p578) and
                    0.00012 px (p301); the path text (0.1 px) differs in one layer of each line
not tested          parts, the alphabet and the written pages from such strips; other photos
```

### What this does not show

- Strips made with the card are not the strips in the tree. Mixing them with CPU strips in one alphabet is a fidelity question I have not tested.
- The page-level effect (cuts, groups, drawings chosen) of outlines that move by a few thousandths of a pixel is unmeasured. My guess is that it is nil almost everywhere, but a choice that sits on a threshold could flip.
- Only one card state was used. The owner's server was idle on the card during the runs; under its load the timing would differ.

### Switched on (owner, 12 November: "Switch it on"; then "if necessary, use python 3.12")

- `psf.py` (5d748cef25bd5802): GPU recovery is the default; `VPOC_GPU_RECOVER=0` turns it off. The CUDA PyTorch is loaded from the folder for the running Python (`psf.TORCH_DIRS`: 3.12 -> `C:\Users\barou\pylibs\torch_cu126`). That folder goes before site-packages, whose 3.12 torch is the CPU build. A torch that sees no CUDA card counts as unavailable.
- A CUDA PyTorch for 3.14 exists (`torch-2.14.1+cu126-cp314-cp314-win_amd64.whl`, 2.62 GB, download.pytorch.org). Per the owner's second message it was not installed. Instead, the nine chains that make strips run `run_line.py` and `harvest.py` as `$PYS`, which is `${VPOC_STRIP_PYTHON:-py -3.12}`: `out/run_page.sh`, `out/run_p007.sh`, `out/run_round11.sh`, `src/run_all.sh`, `src/run_many.sh`, `src/run_pages.sh`, `src/run_strips.sh`, `src/run_harvest.sh`, `src/run_harvest2.sh`. The earlier versions are kept as `*.sh.perf10`. Every other step stays on 3.14. Run by hand on 3.14, the strip stage prints that it uses the CPU.
- Checked on page 578 line 6 (nothing saved into the tree): on 3.12 as the chains run it, the card is used, 49.5 s, identical to the experiment's card strip; with `VPOC_GPU_RECOVER=0`, 68.6 s, identical to the CPU strip; on 3.14, the printed fallback, 69.2 s, identical to the CPU strip. Card memory in use during the 3.12 run went from 5,273 to 5,470 MiB, about 200 MiB for the process with its CUDA context. With `run_page.sh`'s three strip workers at once that would be about 0.6 GB.
- Strips made before 12 November are CPU strips. New strips will not be bit-identical with them, by the margins above.

### Moved to Python 3.14; the 3.12 CUDA build removed (owner, 12 November: "switch everything to 3.14 and cleanup the old cuda")

- Installed `torch-2.14.1+cu126-cp314-cp314-win_amd64.whl` (2,623,168,985 bytes from download.pytorch.org; SHA-256 7297cd4c...ce2d6a77, the same as the index publishes) with `pip install --target` into `C:\Users\barou\pylibs\torch_cu126_py314`, together with the dependencies that 3.14's site-packages lacked, at 3.12's versions: filelock 4.0.12, typing_extensions 4.14.0, setuptools 84.0.0, sympy 1.14.0, mpmath 1.3.0, Jinja2 3.1.6, MarkupSafe 3.0.4, fsspec 2026.7.0. None of them shadows a package of 3.14's site-packages; networkx 3.7 comes from there. cuDNN 9.10.2, as in the 3.12 build.
- Checked: on 3.14 the card strips of p578 L6 and p301 L8 are bit-identical to the 3.12 card strips. Times alternated, p301 L8: 3.14 44.2 and 58.7 s, 3.12 76.0 and 38.1 s. The host's load moved; I see no difference between the two.
- The nine strip chains are back to their original `python src/run_line.py` and `python src/harvest.py` lines, and the `*.sh.perf10` copies were removed. `psf.TORCH_DIRS` and `card.TORCH_DIRS` know only the 3.14 build: psf.py 44279bcf3eca9d18, card.py ddab7dd397503acc (card.py before: `card.py.perf10`). `card.py` now puts the CUDA build on the path for `VPOC_BATCH=1` as well as for `VPOC_CARD=1`. Its own check finds the card on 3.14.
- Removed `C:\Users\barou\pylibs\torch_cu126` (3.96 GB, the 3.12 CUDA build; no process had it loaded). Python 3.12 keeps its own CPU torch and the other CUDA packages in its site-packages. Run on 3.12, the strip stage prints that the card is unavailable and uses the CPU.
- A Claude app session started before the PATH change still finds 3.12 as plain `python` until the app restarts; a new terminal finds 3.14.

## perf-11 Iso-contours in Rust, the same to the bit

**Decision, mine: keep.** This is the first step of the Rust port (owner, 12 November: "go for rust"). The outline tracer's iso-contours now come from a Rust module, which gives the same contours as scikit-image to the bit. Every page writer output is the same as before. The contour step takes 2.1 to 2.4 s a page instead of about 6 to 9 s.

### Why this piece first

The page writer spends about 12 to 25 s a page in `compose.trace_canvas`, the outline tracer, and `trace.iso_contours` was its largest share. `iso_contours` calls scikit-image's `measure.find_contours` on each field upsampled four times, about 1,100 to 1,200 calls a page. Its marching squares are compiled (Cython), but they build a Python tuple for every crossing segment, and joining the segments into contours (`_assemble_contours`) runs in Python with dictionaries and deques. The method is deterministic and short, so an exact port was possible. It needs no fidelity tolerance, which every later piece of the port will need.

### Change

- **The module.** `rust/vpoc_native/` is a Rust crate (PyO3 0.23.5, stable Python ABI 3.11+, so one build loads on Python 3.14 and 3.12; rustc 1.81, no other crates). It builds `vpoc_native.pyd`, which sits in `src/`. Its `find_contours(image, level, fully_connected_high, positive_orientation_high)` is scikit-image 0.26.0's `find_contours` without a mask, ported line for line. The source came from the 0.26.0 source archive on PyPI, checked against PyPI's SHA-256, and its `_find_contours.py` equals the installed one. The marching squares follow `_find_contours_cy.pyx`: the same 16 cases and saddle rules, `(level - a) / (b - a)` added to the square's integer coordinate in f64, NaN squares skipped. The joining follows `_assemble_contours`: the same start and end maps, the same rule of keeping the contour created first, and the result in the order of the contours' numbers. Python compares points by value, so the module keys a point by the bits of its two f64 values, with +0.0 for any zero. The image is read in place through the buffer protocol, float32 or float64. Float32 values are widened exactly, as scikit-image's `astype(np.float64)` widens them. The contours come back as one block of float64 with their lengths. The maps use a simple multiplicative hash instead of SipHash; only their speed depends on it.
- **The tracer.** `trace.find_contours_high` calls the module when `vpoc_native` imports and `VPOC_NATIVE` is not `0`. Otherwise it calls `measure.find_contours(..., positive_orientation="high")` as before, and `iso_contours` uses it. The version before the change is `src/trace.py.perf11`.
- **Rebuilding.** In `rust/vpoc_native/`, run `PYO3_PYTHON=<python.exe> cargo build --release` (about 10 s), then copy `target/release/vpoc_native.dll` to `src/vpoc_native.pyd`.

### Record

```text
experiment ID       perf-11 (iso-contours: skimage 0.26.0 find_contours ported to Rust, exact)
source              trace.py.perf11 081a9e4be07018e3 (before), trace.py 82e3148e612b7066 (after);
                    rust/vpoc_native/src/lib.rs 9e3156e6884e669d; vpoc_native.pyd 5ddad58a9061c881
unit test           src/dev/perf/test_contours.py, on Python 3.14.10 and on 3.12.2 (same build): 1,627 cases,
                    463,224 contours, all identical to skimage in number, order and every coordinate (sign of zero
                    included): flat fields, values exactly at the level, NaN, saddles, both connectivities and both
                    orientations, random, quantised, smoothed and tracer-like upsampled fields, float32 and float64
                    speed on tracer-like fields (896 x 496): skimage 10.1 to 10.3 ms, Rust 1.61 to 1.65 ms a field
page check          every find_contours call of two whole page writes run both ways and compared: p578 1,200
                    calls, p394 1,059 calls, none differ
page runs           3.14, saves redirected, profiled, the Rust module off and on; stage timers:
                      page   find_contours       iso_contours       trace_canvas       page
                      578    6.15 -> 2.10 s      7.06 -> 2.96 s     16.19 -> 11.97 s   69.38 -> 65.09 s
                      394    8.93 -> 2.36 s      10.15 -> 3.29 s    24.82 -> 13.01 s   119.86 -> 77.04 s
                    The p394 run without the module met heavier load (its matching step took 54 s against 34 s),
                    so its fall is mostly not the module's. I credit the module with about 4 s a page, from p578.
agreement           all six page runs (two cross-checked, four timed) against the perf-6 runs of the same pages:
                    the 16 saved files differ only in 'seconds' fields
changed decisions   none
```

### What remains of the tracer, and what this does not show

- In `trace_canvas`, after this step (p578): `outline_segments`, the corner finding and adaptive spline fit, takes 4.3 s, and `clean.clean` 3.5 s. These are the next candidates for the port. Neither can be bit-identical without reproducing SciPy's least-squares spline (`make_lsq_spline`, a QR in its own order) and OpenCV's and SciPy's morphology, so each needs a tolerance agreed before comparing, as the plan says.
- About 1.75 ms a call is left in `find_contours_high`, partly Python's own handling around the call. That was not measured apart.
- The module is a binary built on this machine. A change to scikit-image's `find_contours` would not follow into it. `test_contours.py` checks the pair again after any library change.

## perf-12 The outline fit in Rust (owner's tolerance: 0.01 px)

**Decision, mine, within the owner's gate: keep.** The owner accepted on 12 November that this step need not be bit-identical: "Yes, 0.01 px". The gate, set before any comparison: the same number of segments for every fit, and every control point within 0.01 px. The step takes about 2 s a page instead of about 8 s under the same load. On 2,846 real fits, the largest difference from the Python was 1.4e-14 px, and every page writer output on all five pages is the same as before, to the bit.

### Change

`rust/vpoc_native/src/outline.rs` ports `trace.outline_segments` step for step:
- **Resampling and corners:** NumPy's `interp` exactly, NumPy's pairwise `sum` exactly (both checked against NumPy), Python's round-half-to-even, NumPy's `linspace` formula, the smoothed copy for corners, and the corner test.
- **Sharpening:** fitted sides from the 2 x 2 covariance's principal axis. That is the same line as the SVD's, up to the sign of the direction, which the result does not depend on.
- **The adaptive spline:** the knot refinement and the Hermite conversion, with SciPy 1.18.1's least-squares spline (`make_lsq_spline(method="qr")`) as its C++ does it: the same checks that make it refuse, the packed data matrix, the in-place Givens reduction with LAPACK 3.10's `dlartg`, `fprota` and `fpback`, and evaluation by `_find_interval` and `_deBoor_D`. These follow SciPy's source (`__fitpack.cc`, `__fitpack.h` at v1.18.1).

The QR stops rotating a data row once it is all zeros. Every further rotation is then the identity (`dlartg(f, 0)` gives c = 1, s = 0); SciPy keeps applying them, and only the sign of a zero could differ. What is not reproduced to the bit: NumPy's `convolve` (a BLAS dot product) and the SVD. `trace.outline_segments` calls the module unless `VPOC_NATIVE_OUTLINE=0` or `VPOC_NATIVE=0` is set. The version before the change is `src/trace.py.perf12`.

### Record

```text
experiment ID       perf-12 (outline_segments in Rust, 0.01 px gate)
source              trace.py.perf12 82e3148e612b7066 (before), trace.py a3cfc4f7a02e4081 (after);
                    rust/vpoc_native/src/outline.rs 4cac9fb1490d8fa0, lib.rs 41f619e80d4197d1
gate (before)       owner, 2026-11-12: the same number of segments for every fit, every control point within
                    0.01 px; page outputs: the same structure, every float within 0.01
helpers             test_outline.py: the port's np.sum equals NumPy's on 302 vectors (1 to 12,345 values) and
                    np.interp on 200 cases with repeated points, to the bit. My first np.sum started from the
                    first element and differed in 209 of 302; with it, one of 2,846 real fits got 7 segments for
                    Python's 8 (the gate caught it). NumPy sums pairwise from zero; fixed.
real fits           every outline_segments call of whole page writes of p578 (1,479) and p104 (1,367), captured
                    with their Python results: the segment counts are the same in all 2,846; 2,835 fits are
                    bit-identical, and the largest difference is 1.4e-14 px (99.9th percentile 4.1e-15)
pages               all five pages written with the Rust fit (side by side), against the perf-6 runs: 0 structural
                    differences and 0 float values different (compare_tol.py), so bit-identical; the 11 fits
                    that differ by 1e-14 reach no saved value
time                stage timer round trace.outline_segments, profiled, the host loaded (the matching step took
                    54 to 68 s in these runs against 27 s earlier): p578 7.79 -> 2.20 s, p394 8.42 -> 1.94 s;
                    Rust alone on p578's 1,479 fits: 1.25 s in all, median 0.64 ms (contours of 2,140 points at
                    the median, up to 24,106)
```

### What this does not show

- Only p578 and p104 were checked fit by fit; the other three pages were checked through their outputs.
- The traced line of the photo stage (`run_line.vector_stage`) also calls `trace_field`, and so gets the Rust fit. It was not run.
- The gate is the owner's. Because the fit is not exact, one boundary case could some day give one segment more or fewer than the Python. The Python stays as the reference behind `VPOC_NATIVE_OUTLINE=0`.

## perf-13 Hole filling in Rust, the same to the bit

**Decision, mine: keep.** The cleaning's largest share, and a part of the page writer's own work, was SciPy's `binary_fill_holes`. It now comes from a Rust flood fill that gives the same masks to the bit, about 5 to 6 times faster. Every page writer output on all five pages is the same as before.

### Why this piece of the cleaning

Timed on every `clean.clean` call of page 578 (1,194 masks, 3.67 s in all), the parts were these. `whole` took 1.52 s, of which `binary_fill_holes` was 1.18 s. `tails` took 0.95 s; its geodesic walk, the plan's native-code candidate, was only 0.16 s of that. The two `deburr` passes took 1.2 s, all of it OpenCV morphology and labelling. The rest of the cleaning works on masks, where a single pixel changes an outline by a quarter of a pixel or more, so a port of it must be exact too. That needs OpenCV's elliptical kernels, borders and label order, and NumPy's `argsort` order among equal distances, which I cannot guarantee. Hole filling has a definition that is easy to make exact. SciPy dilates from a border value of 1 into the paper, with its default 4-neighbour cross, until nothing changes; a paper sample stays unfilled exactly when 4-neighbour paper joins it to the outside of the array. One flood fill from the border gives that.

### Change

- `vpoc_native.fill_holes(mask)`: the flood fill above, on a uint8 view of the mask.
- `clean.fill_holes(m)`: calls it when the module is there and neither `VPOC_NATIVE` nor `VPOC_NATIVE_FILL` is `0`; otherwise `scipy.ndimage.binary_fill_holes`. It converts the mask as SciPy does: any non-zero value is ink.
- It replaces `binary_fill_holes` in `clean.whole` and at the page writer's eight calls: `compose.py` lines 430, 489, 536, 1166, 1260, 1672 and 1827, and `write.py` line 122. Other tools (`dots.py`, `markers.py`, `inventory.py`, `dev/`) keep SciPy's. The versions before the change are `src/clean.py.perf13`, `src/compose.py.perf13` and `src/write.py.perf13`.

### Record

```text
experiment ID       perf-13 (binary_fill_holes as a Rust flood fill, exact)
source              clean.py.perf13 5463104f1ee3f52d -> clean.py 6f69bc1ffac7aa6a; compose.py.perf13
                    c0690f7fd5276e24 -> compose.py 32dc9350d373925a; write.py.perf13 a6d0ffb22a77ac33 -> write.py
                    42b8a8460d4e1485; vpoc_native.pyd 7bc3555e17a29f58
unit test           test_fill.py: 2,795 masks identical to SciPy's: all ink, no ink, one row, one column, a ring
                    and a ring cut open by the border, random noise, blobs, rings, masks with values 0, 1 and 2,
                    and every mask of p578's 1,194 clean.clean calls and its cleaned result.
                    On 400 masks over 5,000 samples: SciPy 0.143 to 0.146 s, Rust 0.024 s
pages               all five pages written with contours, outline fit and hole filling from Rust, against the
                    perf-6 runs: 0 structural differences, 0 float values different
time                profiled, the host loaded, VPOC_NATIVE_FILL off and on in alternating order:
                      page   fill_holes (calls)       clean.whole      clean.clean      page
                      578    5.56 -> 0.96 s (2,986)   2.62 -> 0.82 s   5.88 -> 4.04 s   114.8 -> 108.4 s
                      394    7.16 -> 1.25 s (3,065)   3.16 -> 1.01 s   6.54 -> 4.34 s   138.1 -> 127.6 s
changed decisions   none
```

### Where the outline tracer stands after perf-11 to perf-13

On page 578, in runs loaded in the same way, `trace_canvas` took 20.1 s with everything in Python and 13.0 s now (perf-12's run without the fit, and this run with all three). On a quiet host the earlier profile had it at about 16 s. The largest cost left in a page is the matching step, 27 s on a quiet host and 54 to 68 s under today's load. It is mostly calls into OpenCV (template matching, the ECC fit, warps, blurs) with Python in between. A Rust port of it gains only by cutting that glue, unless OpenCV is built for Rust, which is a heavy toolchain on Windows. The cleaning's `deburr` and `tails` would need an exact OpenCV morphology and labelling in Rust.

## perf-14 Signed distances in Rust, the same to the bit

**Decision, mine: keep.** The owner asked on 12 November for the matching step in Rust ("Yes, matching"). Its signed distances now come from an exact Euclidean distance transform in Rust. They are the same float32 values as SciPy's definition on 1,217 masks, in each of the three OpenCV states the pipeline uses, and every page writer output on all five pages is the same as before. Wall time is about the same as perf-3's OpenCV path. CPU time for the step is about a third of what it was, because OpenCV spread its transform over 20 threads.

### Why this piece of matching

The matching step is mostly calls into OpenCV (template search, the ECC fit, warps, blurs), and those stay in OpenCV. Of the Python between them, the two largest parts in the profile were the signed distance and the bend loop (perf-15). The signed distance has a definition that is easy to make exact. The squared distances are whole numbers far below 2^53, so f64 holds them exactly, and SciPy takes the root of that whole number in f64.

### Change

- `vpoc_native.signed_distance(mask, res)` (`rust/vpoc_native/src/sdf.rs`):
  - **Columns:** two sweeps give each sample's distance to the nearest site in its column, as whole numbers.
  - **Rows:** Felzenszwalb and Huttenlocher's lower envelope of parabolas.
  - **Both maps:** the distance to paper for ink and the distance to ink for paper. Above 20,000 samples they run at the same time on two threads. Above 1,000,000 samples the rows are also split over threads (`VPOC_NATIVE_THREADS`, else up to 8). Every row is computed the same way on whichever thread it lands.
  - **Result:** `(where(m, -(d_paper - 0.5), d_ink - 0.5) / res)` in f64, rounded once to float32, as NumPy does.
  - **Exit:** it returns None for an all-ink or all-paper mask.
- `alphabet._sdf` calls it unless `VPOC_NATIVE_SDF=0` or `VPOC_NATIVE=0` is set. On None, it uses the perf-3 formula (`_edt`, with its OpenCV probe and SciPy fallback). `_sdf` is the only caller of `_edt`. The version before the change is `src/alphabet.py.perf14`.

### Record

```text
experiment ID       perf-14 (alphabet._sdf as an exact Euclidean transform in Rust)
source              alphabet.py.perf14 8e87c135dda1374d (before), alphabet.py 9d44f2ac4fdcaefd (after, with
                    perf-15); rust/vpoc_native/src/sdf.rs 3b0734e9a7fad334, lib.rs 71c9cb5b13402181,
                    vpoc_native.pyd 8a0af6ec81b359fa
tolerance (before)  identical float32 values; pages: every saved value identical except 'seconds'
unit test           test_sdf.py: 1,217 masks against SciPy's definition, identical in all three OpenCV states
                    (20 threads with IPP, 1 thread with IPP: the state that broke perf-3's first version, and
                    1 thread without IPP). The masks:
                      - 592 captured while matching p578 (7,056 to 484,416 samples, median 65,034)
                      - synthetic: specks far apart on canvases up to 2,600 x 2,600, one row, one column, noise,
                        smoothed blobs, rings, inverted copies
                      - one all-ink and one all-paper mask, which fall back by design
                    On 600 masks of 5,000 to 600,000 samples: SciPy 1.65 s, perf-3 (OpenCV, 20 threads)
                    0.44 to 0.46 s, Rust 0.53 to 0.54 s (2 repeats)
pages               all five pages, side by side (BLAS 1, OpenCV 2), with perf-14 and perf-15 against the
                    perf-6 runs (N4par): 0 differences outside the 'seconds' fields, the same 16 files a page
time                profiled, one page at a time, OpenCV at its default 20 threads, the host loaded; both Rust
                    parts off (VPOC_NATIVE_SDF=0 VPOC_NATIVE_BEND=0) and on, in alternating order:
                      run               _sdf wall   _sdf CPU    bend wall   matching step   page
                      p578 off, on      7.42, 7.14  43.7, 14.1  5.38, 4.41  27.33, 26.22    60.9, 59.7
                      p394 on, off      7.59, 11.02 21.9, 58.6  5.82, 7.00  29.82, 34.28    66.1, 71.0
                      p578 on, off      5.46, 12.51 12.7, 48.7  4.34, 13.87 23.98, 54.83    57.5, 109.0
                    The last "off" run fell into a load spike (its whole page took 109 s), so I do not count
                    it. The _sdf calls were 4,433 (p578) and 5,351 (p394), the same in every run
side by side        five pages at once (BLAS 1, OpenCV 2), off, on, on, off: 145.5, 117.6, 126.1, 125.2 s wall;
                    summed CPU 775, 643, 668, 685 s. The host was busier than an hour earlier (the same five
                    pages had taken 80.3 s). I cannot separate a gain from the load here, and credit none
peak working set    the same within 4 MiB
changed decisions   none
```

### What this does not show

- Under one page at a time, the gain is CPU time, not wall time. The CPU freed matters when other work shares the machine. Five pages side by side under today's load showed no clear wall-time gain.
- The learner runs OpenCV on one thread. There perf-3's probe could send `_edt` to SciPy for diagonals of 2,048 samples or more, which the Rust path does not need. No learn was run with this change.
- `compose.reweigh` and `write_piece` also call `_sdf`. Their share is inside the page totals, which are identical.

## perf-15 The bend loop's arithmetic in Rust, written in place

**Decision, mine: keep, a small gain.** Each of `alphabet.bend`'s 22 iterations runs remap, two Sobel filters and three Gaussian blurs in OpenCV, with NumPy arithmetic between them. That arithmetic now runs in two Rust loops, which write into arrays the bend allocates once. The maps are the same to the bit. Bends take 12 to 18 % less time, about 1 s a page.

### What did not work first

My first version returned new bytes objects and copied every input into a Rust vector. It was exact but slower than NumPy: 0.88 s against 0.83 s for 181 bends. Timing the loop's parts on 51 bends gave these shares of 0.218 s:

| Part | Time |
|---|---|
| Gaussian blurs | 0.109 s |
| NumPy arithmetic | 0.068 s |
| remap | 0.023 s |
| Sobel | 0.012 s |

At a median working size of 6,724 samples, the copies cost about as much as the arithmetic saved. The version kept reads the arrays where they are and writes into given arrays.

### Change

- `vpoc_native.bend_step1_into` and `bend_step2_into` (`rust/vpoc_native/src/bend.rs`):
  - **Arithmetic:** NumPy's float32 operations in NumPy's order. The constants are the Python doubles rounded to float32, as NumPy 2 casts them (NEP 50). `clip`, `maximum` and `minimum` keep a NaN as NumPy's do.
  - **Inputs:** read in place.
  - **Outputs:** written in place. The binding refuses outputs that share memory with each other or with an input, read-only outputs, and arrays of different sizes.
- `alphabet.bend` takes this path under four conditions: the module is there, `VPOC_NATIVE_BEND` and `VPOC_NATIVE` are not `0`, `band` and `lim` are Python numbers, and both fields are float32. Otherwise the NumPy loop runs as before. The OpenCV calls are unchanged.

### Record

```text
experiment ID       perf-15 (alphabet.bend's element-wise arithmetic in Rust, in place)
source              as perf-14 (alphabet.py 9d44f2ac4fdcaefd, lib.rs 71c9cb5b13402181); bend.rs
                    8ab085e82f0c4368
tolerance (before)  identical float32 maps; pages: every saved value identical except 'seconds'
unit test           test_bend.py: every bend made while matching lines 1, 2 and 6 of p578 (181) and p104 (329),
                    NumPy loop against Rust, at OpenCV threads 20, 2 and 1: identical maps and dtypes.
                    Time (3 alternating repeats): p578 0.82 -> 0.72 to 0.73 s, p104 1.40 to 1.41 -> 1.20 to
                    1.21 s
pages               with perf-14 (above): identical on all five pages
time                profiled (perf-14's runs), stage timer round alphabet.bend (1,086 calls on p578, 1,395 on
                    p394): p578 5.38 -> 4.41 s, p394 7.00 -> 5.82 s; CPU 4.61 -> 3.80 s, 7.91 -> 5.45 s
changed decisions   none
```

### Where the matching step stands

On page 578, in the "on" runs above, the matching step (`Matches.resolve`) took 24.0 to 26.2 s. The largest timed parts, over the whole page (most of their calls come from matching): `_sdf` 5.5 to 7.1 s, `likeness` 4.8 to 4.9 s (48,503 calls), `bend` 4.3 to 4.4 s, `settle` 4.2 to 4.4 s. The rest is OpenCV's template search, ECC fit, warps and blurs, called from Python. The bend's own time is now mostly its blurs. A further Rust gain there would need those OpenCV filters reproduced to the bit, or a looser gate from the owner.

## Probe: `likeness` and `settle` (owner, 12 November: "Yes, profile them")

**Finding: there is nothing exact left to take from them.** Both are almost all OpenCV, on one thread whatever OpenCV's setting. One further idea for the bend's blurs was not exact, and I rejected it.

`src/dev/perf/prof_like_settle.py` captured every call made while matching lines 1, 2 and 6 of page 578 and timed each step alone (3 repeats):

| Function | Calls | Canvases (median, 90th pct, max px) | Time | Of which in OpenCV |
|---|---|---|---|---|
| `likeness` | 12,536 | 82, 142, 262 | 2.96 to 3.05 s | `matchTemplate` 2.78 to 2.83 s; the sub-sample peak (two `np.clip` on numbers) 0.19 to 0.20 s; slicing and `minMaxLoc` 0.05 s |
| `settle` | 833 (1,023 ECC fits) | 80, 140, 232 | 1.60 to 1.65 s | `findTransformECC` 1.52 to 1.54 s |

`src/dev/perf/prof_like_threads.py`: at OpenCV threads 20, 2 and 1 (two passes each, alternating), the template match took 2.72 to 2.82 s and the ECC fits 2.33 to 2.42 s, with the same results to the bit. At these sizes OpenCV runs them on one thread, so the thread setting gives no gain. Rewriting them would change their arithmetic: a direct correlation instead of OpenCV's transform-based one. They would then not be exact, and their results decide which drawing a shape gets. I did not try it without the owner's gate.

`src/dev/perf/test_blur3.py`: each bend iteration blurs three fields with one sigma, so I tried one blur of the three interleaved (h x w x 3) on all 3,982 iterations of p578's lines 1, 2 and 6. It differs from three single blurs in 1,474 of them, in each of the four OpenCV states (threads 20, 2, 1 with IPP, 1 without), and saves only about 10 % (1.06 against 1.16 to 1.19 s). Rejected.

A cProfile of a whole page (`results/cprof_p578_after15.prof`, 109 s under the profiler) found the next exact target outside matching: perf-16.

## perf-16 The page map asked by a row and a column

**Decision, mine: keep.** The page writer flattens each line's photographed darkness twice and its redness once (`byphoto.flat_dark`, `flat_red`), and the page's markers once (`markers.flat_fields`). Each time it asks the page map (`page.PageMap.to_photo`) for every sample of a full grid: 2,844 x 374 samples for a line at 1 sample a px, and about 4 times as many for the markers (2 samples a px, with margins). The grid's X depends on the column alone and its Y on the row alone. `to_photo` works sample by sample: a homography, then corrections interpolated along the four edges. Asked with one row of X and one column of Y, NumPy broadcasts them and every sample gets the same arithmetic as before, so the same values. The four interpolations then run on a row or a column instead of the whole grid. The three functions now take 2.4 times less time, with identical outputs.

### Change

- `byphoto.flat_maps(F)`: the two float32 maps for `cv2.remap`, from `to_photo(row of X, column of Y)`. `flat_dark` and `flat_red` call it; the rest of each is unchanged.
- `markers.flat_fields`: the same, on its own grid.
- The versions before the change are `src/byphoto.py.perf16` and `src/markers.py.perf16`. Other full-grid calls of the page map stay as they were: `run_line.make_strip`, `learn.py`, `rosette.py`, `wheel.py`, and `compose.photo_views`, whose Y varies along the row with the page's bend.

### Record

```text
experiment ID       perf-16 (the page map asked by a row and a column, broadcast)
source              byphoto.py.perf16 418dbd649453d1e1 -> byphoto.py 20001af058d6f2ef;
                    markers.py.perf16 002bcbcff5bd003c -> markers.py a9403ddb1020ae97
tolerance (before)  identical outputs; pages: every saved value identical except 'seconds'
unit test           test_flat_maps.py: flat_dark, flat_red and flat_fields of every strip of pages 578, 104, 7,
                    394 and 301 (75 strips), old (the .perf16 copies) against new: all identical (values, dtype,
                    shape). Time, the host loaded, 3 alternating repeats: flat_dark + flat_red of the 75 strips
                    11.8 to 18.1 -> 5.3 to 7.2 s; flat_fields of 15 strips 5.1 to 8.3 -> 2.3 to 3.5 s
pages               all five pages, side by side (BLAS 1, OpenCV 2), against the perf-6 runs (N4par): 0
                    differences outside the 'seconds' fields, the same 16 files a page (136.2 s wall: the host
                    was heavily loaded)
time                profiled, one page at a time, old (BENCH_SWAP=byphoto:perf16,markers:perf16) and new in
                    alternating order; stage timers round the three functions:
                      page   flat_dark (calls)     flat_red (calls)     flat_fields   the three
                      578    2.62 -> 1.16 s (26)   1.49 -> 0.57 s (13)  0.55 -> 0.15  4.66 -> 1.88 s
                      394    3.75 -> 1.46 s (30)   1.70 -> 0.74 s (15)  0.33 -> 0.23  5.78 -> 2.43 s
                    The host was about twice as loaded as for perf-14 (matching took 40 to 60 s instead of 24
                    to 27 s), and the page totals moved with it (p578 98.3 -> 85.4 s, p394 109.4 -> 117.6 s),
                    so I credit the stage timers only
peak working set    the same within 2 MiB
changed decisions   none
```

### What this does not show

- Each line's strip is still loaded and flattened twice, once for the marker search and once for writing. Keeping the first darkness would save about 0.6 s more a page (13 calls at about 0.045 s), but it holds about 4 MB per line while the page is written. I left it.
- The tools outside the page writer that build the same kind of grid (`make_strip`, `learn.py`, `rosette.py`, `wheel.py`) were not changed or timed.

## Where a whole book's time goes (owner, 12 November: "Look for bigger ones")

Two probes of the page writer found little left in it:
- **Repeated inputs:** `bench_page.py --dupes` hashes the inputs of the costly steps over a whole write of page 578. Those that repeat an earlier input take about 1.2 s in all: tracing 0.34 s, signed distances 0.26 s, patches 0.30 s, cleaning 0.20 s. `likeness`, `settle`, `bend` and `layers_of` never meet the same input twice. Remembering results would gain little.
- **Use of the machine:** the machine has 20 hardware threads (an i5-13600KF: 6 performance cores with two threads, 8 efficiency cores) and 63.8 GB. Five pages side by side used about 5 cores' worth of CPU on average (775 CPU-s in 145 s).

The larger cost is elsewhere. A page has 15 strips, and one strip took 37 to 49 s with the blur recovery on the card (perf-10), on a quiet host. That is 9 to 12 minutes a page, against about a minute to write it. Only the five test pages have strips. So for a whole book the strip stage is the cost, and in it the kernel fits (`psf.estimate_kernel`).

`src/dev/perf/prof_ek.py` copies the fit step for step, gives the module's result to the bit, and times each step. On the 28 fits of p578 L6, BLAS 3, the host loaded (43.7 s in the first repeat):

| Step | Time | Can it change and keep the bits? |
|---|---|---|
| Gram product `Aw.T @ Aw` (OpenBLAS) | 20.4 s | no: its bits are BLAS's own and depend on its thread count |
| building the sample matrix | 7.1 s | yes: values copied, no arithmetic (perf-17) |
| `scipy.optimize.nnls` (compiled C, Lawson-Hanson) | 6.6 s | only by a port to the bit of SciPy's C code |
| Cholesky factor and `np.linalg.solve` | 3.5 s | no: another solver gives other bits |
| weighting the rows `A * w` | 3.1 s | yes: one product a value, in any order |
| the rest | 2.2 s | |

## perf-17 The kernel fit's sample matrix taken from windows

**Decision, mine: keep.** Each fit's sample matrix (up to 30,000 rows of the 1,089 samples of a 33 x 33 window, plus an offset column, float64) was built as 1,089 gathered columns, each written down a column of the row-major matrix. It is now taken from a sliding-window view of the strip: each row is the window round its sample, turned half a turn, copied whole. Same matrix to the bit, so the same strips. The step takes 2.2 s instead of 6.8 s for one strip's 28 fits, and whole strips were 10 to 11 s faster under today's load.

### Change

`psf.estimate_kernel`: `A[:, :K*K] = sliding_window_view(S, (K, K))[ys - r, xs - r][:, ::-1, ::-1].reshape(n, K*K)`. Row i is `S[y - dy, x - dx]` for dy, dx = -r .. r in order, as before. The rows' samples lie at least r + 1 from every edge (the band is cleared there), so every window is inside the strip. The matrix is the same C-ordered float64 array, so the Gram product sees the same input. A second variant, the windows of `S[::-1, ::-1]`, avoids one copy but was not faster. The version before the change is `src/psf.py.perf17`.

### Record

```text
experiment ID       perf-17 (estimate_kernel's sample matrix from a sliding-window view)
source              psf.py.perf17 44279bcf3eca9d18 -> psf.py dd30965a7b2d7fbd
tolerance (before)  the same matrix; the same kernels, offsets, misfits and row counts; the same strips to the bit
unit tests          test_build_a.py: the matrix of each of p578 L6's 28 captured fits (radius 16, S float32,
                    693 x 380), old against new, values, dtype and layout: all identical. Time, 3 alternating
                    repeats: old 6.77 to 6.95 s (one reading of 12.19 s under load), new 2.18 to 2.29 s.
                    test_ek.py (TEST_EK_OLD=perf17): the 28 fits give the same h, b, rms and rows as the old code
                    and as the stored results
whole strips        prof_strip.py, not profiled, BLAS 3, OpenCV default, blur recovery on the card; old and new in
                    alternating order, each compared at full precision with the other: x0, xc, m0, rc, kernels,
                    offsets, misfits and row counts 0 differ, on p578 L6 (twice) and p301 L8
                      strip     old              new
                      p578 L6   99.35, 98.88 s   87.15, 88.20 s
                      p301 L8   76.86 s          66.99 s
                    An earlier round whose saves the bench refused (run from inside the tree) gave the same gap:
                    55.69 -> 44.94 s, 98.66 -> 87.37 s, 75.57 -> 64.75 s. The host was loaded throughout: the same
                    strip took 48.8 s on a quiet host for perf-10
changed decisions   none
```

### What this does not show

- Only radius 16 (p578 L6) was checked fit by fit. Radius 15 (p301 L8) was checked through its whole strip.
- The gain under load (10 to 11 s a strip) is larger than the step's own saving on a quieter run (about 4.6 s). The column writes may suffer more from a busy memory bus; I have not measured why.
- The strips here were made with the card's blur recovery, as the chains now run. They are not the stored CPU strips, which differ in their float16 values (perf-10).

## perf-18 The robust rounds' row weighting in Rust

**Decision, mine: keep.** The fit's second and third rounds weight every row of the sample matrix (`A * wts[:, None]`, up to 30,000 x 1,090 float64, 262 MB) and make a new array each time. NumPy does that on one thread, so it is bound by memory bandwidth. Now `vpoc_native.scale_rows` writes the products into one buffer kept over the rounds, with the rows split over threads. Each value is one correctly rounded product, as NumPy's, so the matrix, the Gram product and the strips are the same to the bit. On a quiet host, whole strips take 2 to 2.5 s less (5 to 6 %).

### Change

- `vpoc_native.scale_rows(a, w, out)`: `out[i, j] = a[i, j] * w[i]` for C-contiguous float64 arrays.
  - **Threads:** the rows are split over threads from 1,000,000 values on (`VPOC_NATIVE_THREADS`, else up to 8), and the GIL is released meanwhile.
  - **Refusals:** an output that shares memory with an input, a read-only output, and mismatched shapes.
- `psf.estimate_kernel`: the weighted rows go into one buffer (`np.empty_like(A)`, made in the second round) through `scale_rows`. With `VPOC_NATIVE=0` or `VPOC_NATIVE_SCALE=0`, `np.multiply(A, wts[:, None], out=buffer)` fills it instead. The Gram product then reads the buffer: the same values in the same C-ordered layout as NumPy's new array.
- The version before the change is `src/psf.py.perf18` (the same bytes as perf-17's version), and the module before is `src/vpoc_native.pyd.perf18`.

### Record

```text
experiment ID       perf-18 (estimate_kernel's row weighting in Rust, into one buffer)
source              psf.py.perf18 dd30965a7b2d7fbd -> psf.py 8bcc2f9892cfc266; lib.rs 58a64110707f404b;
                    vpoc_native.pyd.perf18 8a0af6ec81b359fa -> vpoc_native.pyd a748f9a503fa05ee
tolerance (before)  the same weighted matrix and Gram product; the same strips to the bit
unit tests          test_weights.py: the matrices of 10 of p578 L6's fits, two weightings each: NumPy's new
                    array, np.multiply into a buffer and scale_rows give the same matrix, C-ordered, and the same
                    Gram product (BLAS 3). Edge cases: NaN, infinities, signed zeros, 5e-324, 1.7e308, weights of
                    0, -0, inf, NaN, 1e-300, 1e300, one row, one column: the same values and signs.
                    Time for 20 weightings (3 alternating repeats): new array 1.69 to 1.76 s, one buffer 1.42 to
                    1.50 s, Rust 0.47 to 0.50 s.
                    test_ek.py (TEST_EK_OLD=perf18): the 28 fits identical to the old code and the stored results,
                    with scale_rows and with VPOC_NATIVE_SCALE=0; 28 fits 33.35 to 33.49 -> 31.26 to 31.42 s
whole strips        prof_strip.py as for perf-17, the host quiet: 0 differences in x0, xc, m0, rc, kernels,
                    offsets, misfits and row counts in each of the four comparisons
                      strip     old              new
                      p578 L6   45.17, 45.09 s   42.74, 42.59 s
                      p301 L8   33.26 s          31.36 s
changed decisions   none
```

### What this does not show

- The other functions of the rebuilt module are unchanged in source. The five pages written with this build (side by side, 88.6 s) are the same as the perf-6 runs outside the 'seconds' fields.
- When strips run side by side, the threads compete with the other processes. The gain there was not measured.
