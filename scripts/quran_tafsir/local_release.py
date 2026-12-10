"""Stage the five owner-authorized works using the project's private source collection.

Example, from the repository root:

    python scripts/quran_tafsir/local_release.py --clearance work/tafsir-release/clearance.json --output work/tafsir-release/compiled

The private clearance record contains "scope":"Free app only", "books" (the
authorized IDs), an ISO "date" and the verbatim "ownerStatement". Use
"readerSharing":"attributed-selected-passage" only for the prescribed action
of sharing the selected verse and its credited commentary. Its contents
are never included in the APK. The source-specific adapters check the real
editions. The reproducible package pins and Android payloads are written by
release.py, also used by independently reviewed editorial submissions.
"""

import argparse
from datetime import date
from pathlib import Path
from tempfile import TemporaryDirectory

if __package__:
    from . import release
else:
    import release


WESTERN_DIGITS = str.maketrans("٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹", "01234567890123456789")

def private_input(root, name, data):
    path = root / name
    path.write_bytes(release.json_bytes(data))
    return {"file": name, "sha256": release.sha256(path)}


def edition_files(research, book):
    authorized = research / "authorized"
    if book == "muyassar":
        return [authorized / "kfgqpc/hafs_tafseerMouaser_v3.zip"]
    if book == "gharib":
        return [authorized / "kfgqpc/MuyassarGhareeb.docx"]
    if book == "mukhtasar":
        return [authorized / f"mukhtasar/quranenc/{s}.json" for s in range(1, 115)]
    if book == "juzayy":
        return [research / "verify/oi/tafsir02088.txt", research / "verify/oi/jk.txt", research / "px/data3.json"]
    master = authorized / "ashur-shamela/openiti-master.txt"
    print_witness = authorized / "ashur-shamela/shamela-9776-turath.json"
    return [master, print_witness] + [authorized / f"ashur-indexed/{s}.json" for s in range(1, 115)]


def render_unit(unit):
    record = dict(unit)
    for key in ("text", "citation"):
        if key in record:
            record[key] = record[key].translate(WESTERN_DIGITS)
    return record


def compile_corpus(clearance, output, research, index):
    if __package__:
        from .authorized_sources import collect_authorized_books
        from .edition_anchors import annotate_commentary_anchors
        from .edition_reading_links import annotate_ashur_targets
        from .reading_targets import add_reading_targets
        from .release_quotes import QuranQuoteIndex
    else:
        from authorized_sources import collect_authorized_books
        from edition_anchors import annotate_commentary_anchors
        from edition_reading_links import annotate_ashur_targets
        from reading_targets import add_reading_targets
        from release_quotes import QuranQuoteIndex

    permission = release.read_json(clearance)
    release.require(permission.get("scope") == "Free app only" and isinstance(permission.get("ownerStatement"), str)
                    and permission["ownerStatement"].strip(), "missing free-app clearance record")
    release.require(set(permission["books"]) == set(release.BOOKS), "clearance must name the five books being released")
    issued = date.fromisoformat(permission["date"])
    sharing = permission.get("readerSharing")
    release.require(sharing in (None, "attributed-selected-passage"), "unrecognized reader sharing scope")
    mushaf = release.read_json(index)
    quote_index = QuranQuoteIndex(mushaf)
    corpus, notes, limits = collect_authorized_books(research, mushaf)
    release.require(set(corpus) == set(release.BOOKS), "the approved editions are incomplete")
    add_reading_targets(corpus, notes)
    annotate_ashur_targets(corpus, notes)
    index_hash = release.sha256(index)
    output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix=".tafsir-editorial-", dir=output.parent) as temp:
        private = Path(temp)
        # Preserve the exact owner attestation in the private build input; the stage pins only the product.
        record = private / "free-app-clearance.json"
        record.write_bytes(clearance.read_bytes())
        grant = {"file": record.name, "sha256": release.sha256(record), "status": "approved",
                 "channels": ["free-app"], "shareable": sharing == "attributed-selected-passage"}
        manifest = {"format": "tafsir-editorial-v1", "books": []}
        for bid in release.BOOKS:
            book = corpus[bid]
            files = {f.relative_to(research).as_posix(): release.sha256(f) for f in edition_files(research, bid)}
            master = private_input(private, f"{bid}-edition.json", {"files": files})
            chapters = {}
            introductions = set()
            for surah, units in book["chapters"].items():
                rendered = [quote_index.annotate(render_unit(u), surah) for u in units]
                if bid in {"juzayy", "ashur"}:
                    rendered = [annotate_commentary_anchors(u, surah, quote_index) for u in rendered]
                if any(u.get("kind") == "intro" for u in rendered):
                    introductions.add(surah)
                chapters[str(surah)] = {"units": rendered}
                if (bid, surah) in notes:
                    chapters[str(surah)]["notes"] = notes[bid, surah]
            validation = {"numbering": "madani-later", "mushafSha256": index_hash, "validation": "source-alignment",
                          "checks": ["edition identity", "source-key coverage", "Qaloun verse mapping"],
                          "reviewedOn": issued.isoformat(), "chapters": chapters}
            if bid == "ashur":
                validation["unavailableIntroSurahs"] = sorted(set(limits) - introductions)
            editorial = private_input(private, f"{bid}-units.json", validation)
            manifest["books"].append({"id": bid, "source": book["source"], "edition": book["edition"],
                                      "provenance": book.get("provenance", {}), "master": master,
                                      "editorial": editorial, "grant": grant})
        manifest_file = private / "manifest.json"
        manifest_file.write_bytes(release.json_bytes(manifest))
        release.compile_release(manifest_file, output, index)


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--clearance", required=True, type=Path)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--research", type=Path, default=release.ROOT / "work/tafsir-research")
    parser.add_argument("--index", type=Path, default=release.INDEX)
    args = parser.parse_args()
    try:
        compile_corpus(args.clearance, args.output, args.research, args.index)
    except (OSError, ValueError, KeyError, TypeError) as error:
        parser.exit(1, f"tafsir corpus: {error}\n")
    print(f"Staged the five free-app editions at {args.output}.")


if __name__ == "__main__":
    main()
