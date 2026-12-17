"""Map preview samples and authorized scholarly editions to the app's Madani verse references."""

import json
import re
import unicodedata
from collections import Counter, defaultdict
from functools import lru_cache
from hashlib import sha256
from importlib.util import module_from_spec, spec_from_file_location
from itertools import groupby
from pathlib import Path


def _openiti_body(body):
    """Unwrap OpenITI lines without joining distinct paragraphs or editing the author's words."""
    body = re.sub(r"\n~~", " ", body)
    body = re.sub(r"\b(?:ms\d+|PageV\d+P\d+)\b", "", body)
    body = body.replace("@QB@", "«").replace("@QE@", "»")
    body = re.sub(r"\{\s*([^{}]+?)\s*\}", r"«\1»", body)
    paragraphs = []
    for line in body.splitlines():
        line = line.removeprefix("#").strip().strip("<> ").strip()
        if line:
            paragraphs.append(re.sub(r"[ \t]+", " ", line))
    return "\n\n".join(paragraphs)


def _checked_juzayy(research):
    """Use the passages whose quotations were aligned to the local mushaf in the study."""
    data = json.loads((research / "px/data3.json").read_text(encoding="utf-8"))
    checked = {}
    for key, unit in data["juzayy"].items():
        surah = 1 if key == "JF" else 67
        parts = unit["paras"] if "paras" in unit else [unit["pieces"]]
        paragraphs = []
        for paragraph in parts:
            paragraphs.append("".join(
                "﴿" + item["text"] + "﴾" if item["q"] else item["text"]
                for item in paragraph
            ).strip())
        checked[surah, tuple(unit["ayahs"])] = "\n\n".join(paragraphs)
    return checked


def _juzayy_citations(text, surah_names, kufi_to_madani, section):
    """Keep edition cross-references intelligible after switching to Madani numbering."""
    quoted = set()
    aliases = {
        "براءة": 9, "تبارك": 67, "الإنفطار": 82, "المؤمنين": 23, "عم": 78,
        "ياسين": 36, "سورة يوسف": 12, "إبراهيم": 14, "الإنسان": 76, "سبأ": 34, "الانفطار": 82,
    }
    names = {**surah_names, **aliases}
    # These two mid-paragraph references just say "the verse". Their antecedents
    # are explicitly named or quoted in the corresponding section of Tafsir02088.
    implicit = {(4, 20): 2, (37, 1): 37}

    def convert(surah, first, last):
        if last < first or any((surah, k) not in kufi_to_madani for k in range(first, last + 1)):
            # The digitisation has impossible references such as K17:178. Retain
            # the named surah, without displaying an invented verse number.
            return ""
        ayahs = sorted({
            madani for k in range(first, last + 1) for madani in kufi_to_madani[surah, k]
        })
        quoted.update(f"{surah}:{a}" for a in ayahs)
        if ayahs == [0]:
            return "البسملة"
        if len(ayahs) == 1:
            return str(ayahs[0])
        return f"{ayahs[0]}–{ayahs[-1]}"

    def reference(match):
        content = match[1]
        if ":" not in content:
            if not content.isdecimal():
                return match[0]
            # Four short links leave the named surah immediately before the bracket.
            previous = text[:match.start()].rstrip(" :")
            name = previous.split()[-1]
            surah = names.get(name)
            if not surah:
                raise ValueError(f"Unidentified edition reference in {section}: {content}")
            return convert(surah, int(content), int(content))
        if content.startswith(("التكوين:", "سفر التكوين:")):
            return match[0]
        citations = []
        previous_surah = None
        for item in re.split(r"[،,]", content):
            if item.strip().isdecimal() and previous_surah:
                number = int(item.strip())
                citations.append(convert(previous_surah, number, number))
                continue
            ref = re.fullmatch(r"\s*([^:\[\]]+?)\s*:\s*(\d+)(?:\s*[-–]\s*(\d+))?\s*", item)
            if not ref:
                # Square brackets also mark textual additions in this edition.
                return match[0]
            name, first, last = ref.groups()
            if name not in names and name.startswith("و") and name[1:] in names:
                name = name[1:]
            surah = implicit.get(section) if name == "الآية" else names.get(name)
            if surah is None:
                return match[0]
            previous_surah = surah
            references = convert(surah, int(first), int(last or first))
            citations.append(f"{name} {references}".rstrip())
        return "(" + "، ".join(citations) + ")"

    return re.sub(r"\[([^\[\]\n]+)\]", reference, text), sorted(quoted)


def _juzayy(research, kufi_to_madani):
    if __package__:
        from .juzayy_quotes import JuzayyQuoteResolver
    else:
        from juzayy_quotes import JuzayyQuoteResolver
    resolver = JuzayyQuoteResolver(research, Path(__file__).resolve().parents[2])
    path = research / "verify/oi/tafsir02088.txt"
    source = path.read_text(encoding="utf-8-sig")
    secondary = (research / "verify/oi/jk.txt").read_text(encoding="utf-8-sig")
    witness = re.sub(r"\n~~", " ", secondary)
    # In these passages the primary copy's quotation contradicts the
    # explanation directly following it. The second edition preserves the
    # different lemma, including the alternate reading in the first passage.
    corrections = {
        (10, 2): ("قال الكافرون إن هذا لساحر مبين", "قال الكافرون إن هذا لسحر مبين"),
        (28, 47): ("قالوا سحران تظاهرا", "قالوا ساحران تظاهرا"),
    }
    surah_names = {m[2]: int(m[1]) for m in re.finditer(
        r"^### \| \[(\d+) - سورة (.+?)\]", source, re.MULTILINE
    )}
    checked = _checked_juzayy(research)
    chapters = defaultdict(list)
    # Every heading, including surah boundaries, terminates the preceding passage.
    headings = list(re.finditer(r"^### .*?$", source, re.MULTILINE))
    for i, heading in enumerate(headings):
        if heading[0].startswith("### | ["):
            continue
        span = re.fullmatch(r"### \|\| \[(\d+)\.(\d+)(?:-(\d+))?\](?: ms\d+)?", heading[0])
        if not span:
            raise ValueError(f"Unrecognised Ibn Juzayy section: {heading[0]}")
        surah, start = int(span[1]), int(span[2])
        end = int(span[3] or start)
        ayahs = sorted({
            ayah for kufi in range(start, end + 1)
            for ayah in kufi_to_madani[surah, kufi]
            if (surah, ayah) != (1, 0)
        })
        if not ayahs or ayahs != list(range(ayahs[0], ayahs[-1] + 1)):
            raise ValueError(f"Invalid passage mapping for {heading[0]}")
        source_end = headings[i + 1].start() if i + 1 < len(headings) else len(source)
        raw = source[heading.end():source_end]
        fix = corrections.get((surah, start))
        if fix:
            old, new = fix
            alternate = re.findall(r"\^\s*(" + re.escape(new) + r")\s*\^", witness)
            preferred = r"(?:\s|~~)+".join(map(re.escape, old.split()))
            if len(alternate) != 1:
                raise ValueError(f"Missing comparison-edition evidence for {heading[0]}")
            raw, count = re.subn(r"\{(?:\s|~~)*" + preferred + r"(?:\s|~~)*\}",
                                 lambda _: "{ " + alternate[0] + " }", raw)
            if count != 1:
                raise ValueError(f"Source quotation changed at {heading[0]}")
        marked, exposed = resolver.mark(raw, surah, ayahs)
        text, quoted = _juzayy_citations(
            _openiti_body(marked), surah_names, kufi_to_madani,
            (surah, start),
        )
        text = checked.get((surah, tuple(ayahs)), text)
        if not text:
            raise ValueError(f"Empty Ibn Juzayy section: {heading[0]}")
        unit = {
            "id": f"j-{surah}-{start}-{end}", "from": ayahs[0], "to": ayahs[-1], "text": text,
        }
        if fix:
            unit["citation"] = "التسهيل لعلوم التنزيل · ابن جزي · قوبل لفظ الشاهد بنسخة OpenITI JK001480"
        exposed.update(quoted)
        if exposed:
            unit["quotedVerses"] = sorted(exposed)
        chapters[surah].append(unit)
    # The other textual witness has a standalone treatment in its preface.
    # Give this separately sourced passage its own citation instead of
    # attributing it to the verse-keyed edition, which omitted the preface.
    first = secondary.index("# > الكلام على البسملة <")
    end = secondary.index("# > بسم الله الرحمن الرحيم وصلى", first)
    chapters[1].insert(0, {
        "id": "j-1-basmala", "from": 0, "to": 0,
        "text": _openiti_body(secondary[first:end]),
        "citation": "التسهيل لعلوم التنزيل · الكلام على البسملة · نسخة OpenITI JK001480",
    })
    return chapters


_LAYOUT = str.maketrans("", "", "\u200a\u2060\u200b\u200c\u200d\ufeff\u200e\u200f")
_PRINT = str.maketrans({
    "ٱ": "ا", "ـ": "", "ۥ": "", "ۦ": "", "۩": "", "۞": "", "ۡ": "ْ",
    "ࣱ": "ٌ", "ٞ": "ٌ", "ࣲ": "ٍ", "ٖ": "ٍ", "ࣰ": "ً", "ٗ": "ً",
})


@lru_cache(maxsize=60000)
def _gloss_forms(word):
    # Keep genuine differences in letters and retain small alif and vowels for the
    # first match. Only the later spelling comparison discards harakat.
    word = word.translate(_LAYOUT)
    word = word.replace("ـَٔا", "آ").replace("ءَا", "آ").replace("أٓ", "آ")
    word = word.replace("ٰٔ", "ٰء").replace("ٓ", "")
    word = unicodedata.normalize("NFC", word.translate(_PRINT))
    exact = "".join(c for c in word if unicodedata.category(c).startswith("L")
                    or c in "ًٌٍَُِّْٰٕٔ")
    letters = "".join(c for c in exact if unicodedata.category(c).startswith("L"))
    return exact, letters


def _gloss_candidates(title, words):
    forms = [_gloss_forms(token) for token in title.translate(_LAYOUT).split() if token != "۞"]
    if not forms or not all(form[1] for form in forms):
        return [], "unmatched"
    # Full-token matches only. A space in a headword may divide a single printed
    # word, e.g. «أوَ لَمۡ», or join two. All matched actual words stay in the span.
    for level, mode in ((0, "vocalized"), (1, "letters"), (2, "conjunction")):
        field = min(level, 1)
        seek = "".join(form[field] for form in forms)
        hits = []
        for start in range(len(words)):
            value = ""
            for i in range(start, len(words)):
                value += words[i][field]
                if level == 2:
                    candidates = (value[1:],) if value.startswith(("و", "ف")) else ()
                else:
                    candidates = (value,)
                if seek in candidates:
                    hits.append((start, i + 1))
                if len(value) >= len(seek) + int(level == 2):
                    break
        if hits:
            return hits, mode
    return [], "unmatched"


def _gloss_source(source):
    if source.is_file():
        records = json.loads(source.read_text(encoding="utf-8-sig"))
        if not isinstance(records, list) or not records:
            raise ValueError(f"Expected the publisher's ordered glossary entries in {source}")
        for row in records:
            yield int(row["surah"]), int(row["fromAyah"]), int(row["toAyah"]), row["headword"], row["gloss"]
    elif source.is_dir():
        files = sorted(source.glob("*_*.json"), key=lambda p: tuple(map(int, p.stem.split("_"))))
        for path in files:
            surah, ayah = map(int, path.stem.split("_"))
            raw = json.loads(path.read_text(encoding="utf-8"))["data"] or ""
            for line in raw.splitlines():
                if not line.strip():
                    continue
                match = re.fullmatch(r"\s*﴿([^﴾]+)﴾\s*:\s*(\S.*?)\s*", line)
                if not match:
                    raise ValueError(f"Unrecognized glossary entry in {path.name}")
                yield surah, ayah, ayah, match[1], match[2]
    else:
        raise FileNotFoundError(source)


def iter_glossary(research: Path, kufi_to_madani: dict, repository: Path | None = None,
                  source: Path | None = None, report: dict | None = None):
    """Yield per-surah glosses, with every unplaced source row recorded when report is supplied."""
    if __package__:
        from .glossary_decisions import verified_gloss_decisions
    else:
        from glossary_decisions import verified_gloss_decisions
    repository = repository or Path(__file__).resolve().parents[2]
    source = source or research / "authorized/kfgqpc/gharib.json"
    alignment_file = research / "round2/gharib/out/hafs_qaloun_words.json"
    decision_for = verified_gloss_decisions(source, alignment_file)
    word_map = json.loads(alignment_file.read_text(encoding="utf-8"))
    index = repository / "android-app/app/src/main/assets/quran/index.json"
    entries = json.loads(index.read_text(encoding="utf-8"))["entries"]
    raw_qaloun = defaultdict(list)
    for entry in entries:
        raw_qaloun[entry["surah"], entry["ayah"]].extend(
            w for w in entry["text"].split() if _gloss_forms(w)[1])
    spec = spec_from_file_location("mushaf_text", repository / "scripts/mushaf_text/mushaf_text.py")
    renderer = module_from_spec(spec)
    spec.loader.exec_module(renderer)
    display_words = {}

    def display(surah_ayah):
        if surah_ayah not in display_words:
            words = renderer.words(raw_qaloun[surah_ayah])
            display_words[surah_ayah] = [
                re.sub(r"\u0671[\u064e\u064f\u0650][\u06ec\u06df\u06ea]", "\u0671", w)
                .replace("\u06df", "\u06ec") for w in words
            ]
        return display_words[surah_ayah]

    groups = defaultdict(list)
    for surah, first, last, title, gloss in _gloss_source(source):
        if first < 1 or last < first or not title.strip() or not gloss.strip():
            raise ValueError(f"Invalid publisher entry at {surah}:{first}–{last}")
        groups[surah, first, last].append((title.strip(), gloss.strip()))

    counts, reviewed_reasons = Counter(), Counter()
    omitted, verse_anchors = [], []
    by_surah = defaultdict(list)
    existing_ids = Counter()
    for (surah, first, last), rows in groups.items():
        words, origin = [], []
        for kufi in range(first, last + 1):
            column = word_map[f"{surah}:{kufi}"]
            for i in range(len(column)):
                words.append(column[str(i)])
                origin.append((kufi, i))
        forms = [_gloss_forms(w[3]) for w in words]
        for number, (title, gloss) in enumerate(rows, 1):
            hits, mode = _gloss_candidates(title, forms)
            reason = None if hits else "unmatched_source_word"
            appearances = []
            decisions = set()
            for lo, hi in hits:
                targets = []
                for i in range(lo, hi):
                    ref, offs, status, hafs_word, qaloun_word = words[i]
                    kufi, source_offset = origin[i]
                    if (surah, kufi) == (1, 1):
                        # The study's alignment omits unnumbered headings, including the basmala.
                        ayah, offs = 0, source_offset
                        basmala = raw_qaloun[surah, ayah][offs]
                        if _gloss_forms(hafs_word)[1] != _gloss_forms(basmala)[1]:
                            raise ValueError("Opening basmala no longer matches the source word map")
                    else:
                        if status not in {"same", "usul"}:
                            decision = decision_for(surah, first, last, number, kufi, source_offset)
                            if decision is None:
                                reason = "unaligned_transmissions" if status == "gap" else "reading_requires_review"
                                break
                            decisions.add(decision)
                        qsurah, ayah = map(int, ref.split(":"))
                        if qsurah != surah or offs is None:
                            raise ValueError(f"Word alignment no longer matches the app at {ref}")
                        current = raw_qaloun[surah, ayah][offs]
                        # The word at 69:29 lost a junction shadda in the app's corrected
                        # text. Accept such index drift only when today's app word reads
                        # exactly as the mapped Hafs source in our vocalized comparison.
                        if current != qaloun_word and _gloss_forms(current)[0] != _gloss_forms(hafs_word)[0]:
                            reason = "current_word_requires_review"
                            break
                    if ayah not in kufi_to_madani[surah, kufi]:
                        raise ValueError(f"Verse and word maps disagree at {surah}:{kufi} word {offs}")
                    if targets:
                        prev_ayah, prev_offs = targets[-1]
                        following = ((ayah == prev_ayah and offs == prev_offs + 1)
                                     or (ayah == prev_ayah + 1 and offs == 0 and
                                         prev_offs + 1 == len(raw_qaloun[surah, prev_ayah])))
                        if not following:
                            reason = "nonconsecutive_qaloun_words"
                            break
                    targets.append((ayah, offs))
                if reason:
                    break
                head = " ".join(display((surah, ayah))[offs] for ayah, offs in targets)
                appearances.append((head, targets))
            if len(appearances) > 1:
                # All possible occurrences must show exactly the same Qaloun words
                # in one local verse. Keep an honest verse anchor in that case.
                locations = {(ayah, head) for head, positions in appearances for ayah, _ in positions}
                if len(locations) != 1:
                    reason = "ambiguous_source_word"
            if reason:
                counts[reason] += 1
                if report is not None:
                    omitted.append({"surah": surah, "fromAyah": first, "toAyah": last,
                                    "entry": number, "headword": title, "reason": reason})
                continue
            head, targets = appearances[0]
            first_ayah, first_offset = targets[0]
            last_ayah, last_offset = targets[-1]
            item = {"from": first_ayah, "to": last_ayah, "headword": head, "text": gloss}
            if len(appearances) > 1:
                unit_id = f"g-{surah}-{first}-verse-{number}"
                item["anchor"] = "verse"
                mode = "verse_anchor"
                if report is not None:
                    verse_anchors.append({"id": unit_id, "surah": surah, "ayah": first_ayah,
                                          "possibleSpans": [[pos[0][1] + 1, pos[-1][1] + 1]
                                                            for _, pos in appearances]})
            else:
                lo, hi = hits[0]
                k, start = origin[lo]
                unit_id = f"g-{surah}-{k}-{start + 1}-{hi-lo}"
                item.update(fromWord=first_offset + 1, toWord=last_offset + 1)
            existing_ids[unit_id] += 1
            if existing_ids[unit_id] > 1:
                unit_id += f"-{existing_ids[unit_id]}"
            item["id"] = unit_id
            by_surah[surah].append(item)
            counts[mode] += 1
            reviewed_reasons.update(decisions)
    if report is not None:
        report.update(inputRows=sum(counts.values()), placedRows=sum(map(len, by_surah.values())),
                      counts=dict(counts), unplaced=omitted, verseAnchors=verse_anchors,
                      approvedReadingDecisions=dict(reviewed_reasons))
    for surah, rows in sorted(by_surah.items()):
        yield surah, sorted(rows, key=lambda row: row["from"])


def _ashur_unmark(text):
    # Preserve letters carrying a hamza or a madda. The research copy adds vowel signs.
    return "".join(c for c in unicodedata.normalize("NFC", text)
                   if unicodedata.category(c) != "Mn" and c != "ـ")


def _ashur_fold(text):
    table = str.maketrans({"ٱ": "ا", "ى": "ي", "أ": "ا", "إ": "ا", "آ": "ا", "ے": "ي",
                           "ؤ": "و", "ئ": "ي"})
    return "".join(c for c in _ashur_unmark(text).translate(table) if "ء" <= c <= "ي")


_ASHUR_PAGE = re.compile(r"\((?:p|ص)-[0-9٠-٩]+\)|صفحة [0-9٠-٩]+")
_ASHUR_REF = re.compile(r"\[[^\[\]\n]{1,32}:\s*[٠-٩0-9]+(?:\s*[-،,]\s*[٠-٩0-9]+)*\]")
_ASHUR_DIGITS = str.maketrans("٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹", "01234567890123456789")
_ASHUR_BASMALA = "بسم الله الرحمن الرحيم"


def _ashur_parts(raw, next_name):
    """A following introduction belongs to the next surah, even inside the last Kufi row."""
    body = _ASHUR_PAGE.sub("", raw)
    lines = body.splitlines()
    expected = _ashur_fold("سورة " + next_name) if next_name else None
    for i, line in enumerate(lines):
        title = _ashur_unmark(line).strip()
        folded = _ashur_fold(title)
        if title.startswith(_ASHUR_BASMALA):
            folded = _ashur_fold(title[len(_ASHUR_BASMALA):])
            if not folded and i + 1 < len(lines):
                folded = _ashur_fold(lines[i + 1])
        if expected and folded.startswith(expected):
            return "\n".join(lines[:i]), "\n".join(lines[i:])
    return body, ""


def _ashur_clean(raw):
    text = re.sub(r"\[\[.*?\]\]", "", raw, flags=re.S)
    text = _ashur_unmark(_ASHUR_REF.sub("", _ASHUR_PAGE.sub("", text))).translate(_ASHUR_DIGITS)
    return "\n\n".join(" ".join(line.split()) for line in text.splitlines() if line.strip())


def _ashur_anchor(body, allowed, words):
    # Only a leading, contiguous quotation may establish the beginning of this passage.
    match = re.match(r"\s*﴿([^﴾]+)﴾", body)
    if not match:
        return None
    # Implied alif and superscript alif vary between this transcription and the mushaf.
    # Require the whole heading and a unique position inside its known verse range.
    quote = [_ashur_word(w) for w in match[1].split()]
    if not quote or any(not token for token in quote):
        return None
    matches = []
    for at, (ayah, pos, value) in enumerate(words):
        segment = words[at:at + len(quote)]
        if ayah in allowed and value & quote[0] and len(segment) == len(quote) and all(
            variants & heading for (_, _, variants), heading in zip(segment, quote)
        ):
            matches.append(at)
    return matches[0] if len(matches) == 1 else None


def _ashur_word(word):
    # In صلوٰة the seated alif is a vowel, but in سموٰت the waw remains a consonant.
    variants = (_ashur_fold(word), _ashur_fold(re.sub(r"و[\u064b-\u0652]*ٰ", "ا", word)))
    return frozenset(base.replace("ا", "") or base for base in variants if base)


def iter_ashur(research: Path, kufi_to_madani: dict, *, index_path=None):
    """Yield only cache passages whose attribution can be established from their own headings."""
    if index_path is None:
        index_path = Path(__file__).resolve().parents[2] / "android-app/app/src/main/assets/quran/index.json"
    index = json.loads(index_path.read_text(encoding="utf8"))
    names = {r["number"]: r["name"] for r in index["surahs"]}
    madani_words = {}
    for item in index["entries"]:
        verses = madani_words.setdefault(item["surah"], {})
        verses.setdefault(item["ayah"], []).extend(item["text"].split())
    # The last Kufi verse frequently includes the next surah's independently titled introduction.
    intros = {}
    for n in range(2, 115):
        file = research / f"chk_rum/intro/{n}.json"
        if file.is_file():
            record = json.loads(file.read_text(encoding="utf8"))
            _, intro = _ashur_parts(record.get("data", ""), names[n])
            if intro:
                intros[n] = _ashur_clean(intro)
    edition = "ar-tafseer-tahrir-al-tanwir"
    for n in range(1, 115):
        records = []
        if n in intros:
            records.append({"id": f"ashur-{n}-intro", "from": 0, "to": 0,
                            "kind": "intro", "text": intros[n]})
        files = [research / "full" / edition / f"{n}.json",
                 research / "tafsir_samples" / f"{edition}.{n}.json"]
        if n == 1:
            files.append(research / "dl_q1/ashur1.json")
        file = next((f for f in files if f.is_file()), None)
        if file:
            rows = json.loads(file.read_text(encoding="utf8"))
            if [r["ayah"] for r in rows] != list(range(1, len(rows) + 1)):
                raise ValueError(f"Unordered or incomplete Ibn Ashur research source: {file}")
            if any(int(row["surah"]) != n for row in rows):
                raise ValueError(f"Unexpected surah in Ibn Ashur source: {file}")
            words = [(ayah, pos, _ashur_word(word)) for ayah, sequence in madani_words[n].items()
                     for pos, word in enumerate(sequence, 1) if ayah or n == 1]
            groups = []
            for raw, members in groupby(rows, key=lambda r: r["text"]):
                keys = [int(r["ayah"]) for r in members]
                allowed = {a for k in keys for a in kufi_to_madani[n, k]}
                body = _ASHUR_PAGE.sub("", raw)
                if keys[-1] == len(rows):
                    body, _ = _ashur_parts(body, names.get(n + 1))
                anchor = _ashur_anchor(body, allowed, words)
                # The author's opening basmala chapter has an explicit prose title in this copy.
                if n == 1 and keys == [1] and _ashur_unmark(body).strip().startswith("البسملة اسم"):
                    anchor = 0
                groups.append((keys[0], allowed, anchor, body))
            for i, (first, allowed, start, body) in enumerate(groups):
                if start is None:
                    continue
                end = groups[i + 1][2] if i + 1 < len(groups) else len(words)
                if end is None or end <= start:
                    continue
                ayahs = {a for a, _, _ in words[start:end]}
                # The next verified heading may fall partway into the next verse. Reject any
                # unexplained jump over an entire verse outside the source's own grouped keys.
                outside = ayahs - allowed
                if outside and (outside != {max(allowed) + 1} or end == len(words) or
                                words[end][0] != max(allowed) + 1):
                    continue
                start_ayah, start_word, _ = words[start]
                end_ayah, end_word, _ = words[end - 1]
                records.append({"id": f"ashur-{n}-{first}", "from": start_ayah, "to": end_ayah,
                                "fromWord": start_word, "toWord": end_word,
                                "text": _ashur_clean(body), "kind": "passage"})
        if records:
            yield n, records


GHARIB_SOURCE = "الميسّر في غريب القرآن الكريم · مجمع الملك فهد لطباعة المصحف الشريف"
ASHUR_SOURCE = "التحرير والتنوير · محمد الطاهر ابن عاشور"


def _input_hashes(research, names):
    return {name: sha256((research / name).read_bytes()).hexdigest() for name in names}


def _juzayy_book(research, kufi_to_madani):
    return {
        "source": "التسهيل لعلوم التنزيل · ابن جزي الكلبي",
        "edition": (
            "نسخة OpenITI Tafsir02088، ومبحث البسملة من نسخة JK001480. "
            "رُبطت مقاطع الكتاب وإحالاته بالعدّ المدني الأخير، وكتبت الشواهد المتحقّق من موضعها ولفظها برسم المصحف. "
            "سائر الشواهد من النسخة الرقمية. ترخيص OpenITI: CC BY-NC-SA 4.0."
        ),
        "provenance": _input_hashes(research, [
            "verify/oi/tafsir02088.txt", "verify/oi/jk.txt", "px/data3.json",
        ]),
        "chapters": _juzayy(research, kufi_to_madani),
    }


def collect(research: Path, kufi_to_madani: dict):
    return {
        "gharib": {
            "source": GHARIB_SOURCE,
            "edition": "عيّنة من نسخة «الباحث القرآني» الرقمية. رُبط كل مدخل ظاهر بكلمته في مصحف قالون.",
            "chapters": dict(iter_glossary(
                research, kufi_to_madani, source=research / "round2/gharib/dl_ta/almuyassar-ghareeb"
            )),
        },
        "juzayy": _juzayy_book(research, kufi_to_madani),
        "ashur": {
            "source": ASHUR_SOURCE,
            "edition": "عيّنة من النسخة الرقمية تشمل مقاطع عُرفت حدودها من ألفاظ الآيات، ومقدمات عُرفت من عناوين السور.",
            "chapters": dict(iter_ashur(research, kufi_to_madani)),
        },
    }


def collect_authorized(research: Path, kufi_to_madani: dict):
    """Compile only the full source editions approved for the free app."""
    if __package__:
        from .ashur_edition import read_edition
    else:
        from ashur_edition import read_edition

    report = {}
    glossary = dict(iter_glossary(research, kufi_to_madani, report=report))
    all_surahs = set(range(1, 115))
    if set(glossary) != all_surahs or report["inputRows"] != 11385:
        raise ValueError("The publisher's complete 114-surah word glossary is required")
    ashur = read_edition(research, kufi_to_madani)
    if set(ashur) != all_surahs:
        raise ValueError("The available Ibn Ashur sources do not contain every surah")
    return {
        "gharib": {
            "source": GHARIB_SOURCE,
            "edition": (
                "النصّ من ملف المجمع للطبعة الصادرة سنة 1433 هـ. قوبلت كلمات الكتاب بألفاظ مصحف قالون. "
                "تظهر المداخل التي أمكن ضبط موضعها وموافقة شرحها للفظ الآية."
            ),
            "coverage": {key: value for key, value in report.items() if key != "unplaced"},
            "provenance": _input_hashes(research, [
                "authorized/kfgqpc/MuyassarGhareeb.docx", "authorized/kfgqpc/gharib.json",
                "round2/gharib/out/hafs_qaloun_words.json",
            ]),
            "chapters": glossary,
        },
        "juzayy": _juzayy_book(research, kufi_to_madani),
        "ashur": {
            "source": ASHUR_SOURCE,
            "edition": "الدار التونسية للنشر، تونس، 1984. رُبطت مقاطع الكتاب بالآيات بحسب العدّ المدني الأخير.",
            "provenance": _input_hashes(research, [
                "authorized/ashur-shamela/openiti-master.txt",
                "authorized/ashur-shamela/shamela-9776-turath.json",
                "authorized/ashur-shamela/passages.json", "authorized/ashur-shamela/indexes.json",
                "authorized/ashur-indexed/sources.json",
            ]),
            "chapters": ashur,
        },
    }

