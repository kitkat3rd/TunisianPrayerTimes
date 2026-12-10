"""Extract Ibn Ashur's native sections and print citations from Shamela 9776.

Inputs and generated prose stay in the ignored authorized-editions folder.
The alternate QUL index is used to identify the seven divisions within the
master's single Fatiha heading. Only the Turath master supplies the body.
"""

import argparse
import bisect
import hashlib
import json
import re
import unicodedata
from pathlib import Path

if __package__:
    from .ingest_editions import RESEARCH, through_proxy
else:
    from ingest_editions import RESEARCH, through_proxy


MASTER_SHA256 = '4367e77beab3759337c95960b8fa3acb2abcb2f476aef18a3f2677dcdca6d392'
DIGITS = str.maketrans('٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹', '01234567890123456789')
MARKS = re.compile(r'[\u064b-\u0652\u0670]')
TAGS = re.compile(r'</?span\b[^>]*>')
SECTION = re.compile(
    r'\[سورة [^\[\]]{1,45}?\s*\((\d+)\)\s*:\s*(?:آية|الآيات)\s+(\d+)(?:\s+(?:إلى|الى)\s+(\d+))?\]')
TOC = re.compile(r'<span data-type="title" id=toc-(\d+)>.*?</span>', re.DOTALL)
SOURCE_REFERENCE = re.compile(r'\[([^\[\]]{1,55}):\s*(\d+(?:\s*[-،,]\s*\d+)*)\s*\]')
INDEX_NUMBERS = re.compile(r'\[\s*\d+(?:\s*[-،,]\s*\d+)*\s*\]')
FOOTNOTE = re.compile(r'(?m)^_{5,}\s*$')
BASMALA = 'بسم الله الرحمن الرحيم'


def display_text(source):
    text = MARKS.sub('', unicodedata.normalize('NFC', source)).translate(DIGITS)
    text = TAGS.sub('', text).replace('ـ', '')
    text = re.sub(r'\[\[[^\[\]]+\]\]', '', text)
    text = INDEX_NUMBERS.sub('', text)
    return '\n'.join(line.strip() for line in text.splitlines() if line.strip()).strip()


def folded_words(text):
    return re.finditer(r'[ء-غف-ي]+', text)


def lines_in(pages, start, end):
    """Return clean text and citation per page. Boundaries are original character offsets."""
    start_page, start_pos = start
    end_page, end_pos = end
    parts = []
    for page_id in range(start_page, end_page + 1):
        page = pages[page_id - 1]
        raw = page['text']
        footnote = FOOTNOTE.search(raw)
        stop = footnote.start() if footnote else len(raw)
        left = start_pos if page_id == start_page else 0
        right = min(stop, end_pos) if page_id == end_page else stop
        cleaned = display_text(raw[left:right])
        if cleaned:
            parts.append((cleaned, page['vol'], int(page['page'])))
    return parts


def first_quote(body, final):
    # This copy places each verse number in parentheses at the end of the quotation.
    marker = re.search(rf'\(\s*{final}\s*\)', body[:6500])
    if not marker:
        return '', body
    head, prose = body[:marker.start()], body[marker.end():].strip()
    head = re.sub(r'\(\s*[0-9]+\s*\)', '', head).strip()
    if head.startswith(BASMALA + '\n'):
        head = head[len(BASMALA):].strip()
    return head, prose


def print_location(parts, pos):
    limits = []
    i = 0
    for text, volume, page in parts:
        i += len(text) + 1
        limits.append(i)
    index = min(bisect.bisect_right(limits, pos), len(parts) - 1)
    return parts[index][1:]


def page_offsets(parts, begin, end):
    offsets = []
    cursor = 0
    for content, volume, page in parts:
        stop = cursor + len(content)
        if stop > begin and cursor < end:
            offsets.append([max(0, cursor - begin), str(volume), page])
        cursor = stop + 1
    return offsets


def native_sections(master, indices):
    headings = indices['headings']
    positions = {}
    for page_id, page in enumerate(master, 1):
        for m in TOC.finditer(page['text']):
            i = int(m[1])
            if headings[i - 1]['page'] != page_id:
                raise ValueError(f'Print index mismatch for table-of-contents entry {i}')
            positions[i] = (page_id, m.start(), m.end())
    verses = []
    intros = {}
    for toc, info in enumerate(headings, 1):
        title = display_text(info['title'])
        if toc not in positions:
            continue
        if m := SECTION.search(MARKS.sub('', unicodedata.normalize('NFC', info['title'])).translate(DIGITS)):
            surah, first, last = int(m[1]), int(m[2]), int(m[3] or m[2])
            verses.append((surah, first, last, positions[toc]))
        elif info['level'] == 1 and (m := re.match(r'(\d+)\s*[-–]\s*سور[ةه]', title)):
            intros[int(m[1])] = positions[toc]
    if set(intros) != set(range(1, 115)):
        raise ValueError(f'Incomplete surah introduction index: {sorted(set(range(1, 115))-set(intros))}')
    return verses, intros


def fatiha_parts(indexed, parts):
    source = '\n'.join(p[0] for p in parts)
    words = list(folded_words(source))
    positions = [m.start() for m in words]
    keys = [m[0] for m in words]
    headings = re.split(r'\([0-9]+\)', source.split('الكلام على البسملة', 1)[0])
    starts = []
    verse_starts = []
    for row in indexed:
        target = re.sub(r'^صفحة [٠-٩0-9]+\s*', '', row['text']).strip()
        quotes = re.match(r'(?:\s*﴿[^﴾]+﴾\s*)+', target)
        prose = display_text(target[quotes.end():] if quotes else target)
        anchor = [m[0] for m in folded_words(prose)][:8]
        hits = [i for i in range(len(keys)-len(anchor)+1) if keys[i:i+len(anchor)] == anchor]
        if len(hits) != 1:
            raise ValueError(f'Fatiha {row["ayah"]}: ambiguous start of authored prose')
        i = hits[0]
        # Include the native lemma immediately before the independent prose anchor,
        # where it starts a paragraph. The app renders a separate Qaloun verse title.
        offset = positions[i]
        starts.append(offset)
        # Several incipits are printed on their own lines before the prose.
        # Trim them from the preceding entry, including a second short lemma.
        number = row['ayah']
        native_words = [m[0] for m in folded_words(headings[number-1])]
        alternate = display_text(quotes[0]) if quotes else ''
        alternate_words = [m[0] for m in folded_words(alternate)]
        candidates = [native_words, alternate_words]
        verse_start = offset
        while verse_start > 0:
            previous = source[:verse_start].rstrip()
            line_start = previous.rfind('\n')+1
            words_in_line = [m[0] for m in folded_words(previous[line_start:])]
            if not words_in_line or not any(
                ' ' + ' '.join(words_in_line)+' ' in ' ' + ' '.join(heading)+' '
                for heading in candidates if heading
            ):
                break
            verse_start = line_start
        verse_starts.append(verse_start)
    if starts != sorted(starts):
        raise ValueError('Fatiha source paragraphs out of order')
    units = []
    for i, row in enumerate(indexed):
        first = starts[i]
        last = verse_starts[i+1] if i+1 < len(starts) else len(source)
        volume, page = print_location(parts, first)
        units.append({'kufiFrom': i+1, 'kufiTo': i+1, 'heading': '', 'text': source[first:last].strip(),
                      'volume': str(volume), 'page': page, 'pageOffsets': page_offsets(parts, first, last)})
    return units


def surah_names(indices):
    names = {}
    for info in indices['headings']:
        title = MARKS.sub('', unicodedata.normalize('NFC', info['title'])).translate(DIGITS)
        match = re.search(r'\[سورة (.+?)\s*\((\d+)\)', title)
        if match:
            names[normalize_name(match[1])] = int(match[2])
    return names


def normalize_name(name):
    return ''.join(m[0] for m in folded_words(name)).removeprefix('سورة').translate(
        str.maketrans({'إ': 'ا', 'أ': 'ا', 'آ': 'ا', 'ة': 'ه', 'ى': 'ي'}))


def clean_references(row, names, limits):
    source = row['text']
    matches = list(SOURCE_REFERENCE.finditer(source))
    references = set()
    for match in matches:
        number = names.get(normalize_name(match[1]))
        if not number:
            continue
        sequence = match[2]
        for part in re.split(r'[,،]', sequence):
            pair = [int(v) for v in re.findall(r'\d+', part)]
            if pair and pair[0] >= 1 and pair[-1] <= limits[number]:
                references.update((number, k) for k in range(pair[0], pair[-1]+1))
    row['citationsKufi'] = sorted(references)
    row['text'] = SOURCE_REFERENCE.sub('', source)
    for offset in row['pageOffsets']:
        i = offset[0]
        offset[0] -= sum(max(0, min(i, m.end())-m.start()) for m in matches if m.start() < i)
    row['heading'] = SOURCE_REFERENCE.sub('', row['heading'])


def obtain(research):
    root = research/'authorized/ashur-shamela'
    raw = (root/'shamela-9776-turath.json').read_bytes()
    if hashlib.sha256(raw).hexdigest() != MASTER_SHA256:
        raise ValueError('Shamela 9776 source hash does not match the inspected edition')
    source = json.loads(raw)
    pages = source['pages']
    indices = json.loads((root/'indexes.json').read_bytes())['indexes']
    encoded_indices = source["\u0658"]
    for key in ("headings", "volumes", "print_pg_to_pg"):
        if indices[key] not in encoded_indices.values():
            raise ValueError("Native volume/heading indices do not match the book")
    verses, intros = native_sections(pages, indices)
    chapters = {str(n): [] for n in range(1, 115)}
    # The next surah introduction starts before its first verse heading.
    for i, (surah, low, high, (start_page, tag, after)) in enumerate(verses):
        if i+1 < len(verses):
            next_surah, _, _, next_position = verses[i+1]
            end = next_position[:2] if next_surah == surah else intros[next_surah][:2]
        else:
            end = (len(pages), len(pages[-1]['text']))
        parts = lines_in(pages, (start_page, after), end)
        if not parts:
            raise ValueError(f'Empty native passage at {surah}:{low}')
        if surah == 1:
            ref = json.loads((research/'authorized/ashur-indexed/1.json').read_bytes())
            chapters['1'] = fatiha_parts(ref, parts)
            continue
        body = '\n'.join(part[0] for part in parts)
        heading, text = first_quote(body, high)
        volume, page = print_location(parts, 0)
        # K58:16 is an independently printed internal passage without a TOC entry.
        # Its exact opening in this edition also starts a new paragraph.
        if (surah, low, high) == (58, 14, 15):
            ref = 'اتخذوا أيمانهم جنة فصدوا عن سبيل الله فلهم عذاب مهين'
            matches = list(re.finditer(r'(?m)^'+ref+r'\.?\n', text))
            if len(matches) != 1:
                raise ValueError('Unable to locate the K58:16 passage')
            boundary = matches[0]
            v, p = print_location(parts, body.index(ref))
            chapters['58'].append({'kufiFrom': low, 'kufiTo': high, 'heading': heading, 'text': text[:boundary.start()].strip(), 'volume': str(volume), 'page': page,
                                   'pageOffsets': page_offsets(parts, body.index(text), body.index(text)+boundary.start())})
            low = high = 16
            text = text[boundary.end():]
            heading = ref
            volume, page = v, p
        cleaned = text.strip()
        begin = body.rfind(cleaned) if cleaned else len(body)
        chapters[str(surah)].append({'kufiFrom': low, 'kufiTo': high, 'heading': heading, 'text': cleaned,
                                     'volume': str(volume), 'page': page,
                                     'pageOffsets': page_offsets(parts, begin, begin+len(cleaned))})
    # The edition sometimes prints successive complete verse quotations before
    # one commentary. The empty intermediate heading is part of the same passage.
    for records in chapters.values():
        for i in range(len(records)-2, -1, -1):
            row, following = records[i:i+2]
            if row['text'].strip(' ،,.'):
                continue
            if row['kufiTo']+1 != following['kufiFrom']:
                raise ValueError('Non-consecutive grouped quotations')
            records[i:i+2] = [{**following, 'kufiFrom': row['kufiFrom'],
                               'heading': row['heading']+' '+following['heading'],
                               'volume': row['volume'], 'page': row['page']}]
    for n, records in chapters.items():
        indexed = json.loads((research/f'authorized/ashur-indexed/{n}.json').read_bytes())
        observed = [k for row in records for k in range(row['kufiFrom'], row['kufiTo']+1)]
        if observed != list(range(1, len(indexed)+1)):
            raise ValueError(f'Coverage mismatch {n}: {observed}')
        if any(not row['text'].strip(' ،,.') for row in records):
            raise ValueError(f'Empty passage in {n}')
    names = surah_names(indices)
    limits = {int(n): sections[-1]['kufiTo'] for n, sections in chapters.items()}
    for n, sections in chapters.items():
        if int(n) < 114 and sections[-1]['text'].endswith('\n'+BASMALA):
            sections[-1]['text'] = sections[-1]['text'][:-len(BASMALA)].rstrip()
        for unit in sections:
            clean_references(unit, names, limits)
            unit['pageOffsets'] = [off for off in unit['pageOffsets'] if off[0] < len(unit['text'])]
    target = root/'passages.json'
    target.write_text(json.dumps({'masterSha256': MASTER_SHA256, 'chapters': chapters}, ensure_ascii=False,
                                 separators=(',', ':')), encoding='utf8')
    print(f'{sum(map(len, chapters.values()))} native passages in {len(chapters)} surahs at {target}')


def fetch_missing(research):
    root = research / "authorized/ashur-shamela"
    root.mkdir(parents=True, exist_ok=True)
    files = [
        ("shamela-9776-turath.json", "https://files.turath.io/books-v3/9776.json", MASTER_SHA256),
        ("indexes.json", "https://api.turath.io/book?id=9776&include=indexes",
         "db92b4080bfab56c6c1ada7f1553c91071f5c3bcbc74bd51e2de9010195b83aa"),
    ]
    for name, url, digest in files:
        path = root / name
        if path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest() == digest:
            continue
        data = through_proxy(url)
        if hashlib.sha256(data).hexdigest() != digest:
            raise ValueError(f"Changed source, review the new edition before use: {url}")
        path.write_bytes(data)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--research", type=Path, default=RESEARCH)
    parser.add_argument("--fetch-missing", action="store_true",
                        help="Fetch the pinned Shamela master and its index when missing.")
    args = parser.parse_args()
    if args.fetch_missing:
        fetch_missing(args.research)
    obtain(args.research)
