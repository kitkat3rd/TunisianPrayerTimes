"""Writes MushafPassages.kt (shared module): the Qur'an passages the apps show outside the Quran tab, typed exactly as
the app's Qaloun mushaf prints them, for the mushaf font (res/font/mushaf_qaloun.ttf, scripts/mushaf_font).

    python scripts/mushaf_text/build_passages.py

- The adhkar's Qur'an passages and the closing card's verses (by their catalog ids), whole verses with their numbers.
- The verses of «انصحني» in «عباداتي» (DeathRemembranceTexts ids), whole verses with their numbers; their signs are
  waqf.json's, itself read on the scans.
- The verses of the mosque screen's header and of the phone's prayer card (by their DisplayTexts ids): fragments,
  without a number at their end.
- The basmala, as 27:30 words it (the surahs' opening basmala, the setup screen).

The words are the bundled King Fahd Qaloon text (assets/quran/index.json), converted word by word by the same rules
as the Quran tab (mushaf_text.py), never retyped. The waqf signs are the mushaf's Madinah signs where the page scans
print them, read line by line (pages 1-604, 2026-10-14 and 2026-10-15); a fragment keeps the sign that follows its
last word. PASSAGES keeps the mushaf's line breaks as the record of that reading; the apps show running text. Each
text's SHA-256 is written with it, and the shared and phone tests check the strings against them and against the
Quran tab's conversion of the same words.
"""
import hashlib
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import mushaf_text  # noqa: E402

ROOT = os.path.abspath(os.path.join(HERE, '..', '..'))
OUT = os.path.join(ROOT, 'multiplatform', 'shared', 'src', 'commonMain', 'kotlin', 'com', 'tunisianprayertimes',
                   'adhkar', 'MushafPassages.kt')

_ = chr
J, QLA, SLA = _(0x6DA), _(0x6D7), _(0x6D6)   # ج, قلى, صلى as the mushaf prints them
WAQF = {J, QLA, SLA}
END_OF_AYAH, NBSP = _(0x6DD), _(0xA0)
BACKSLASH = _(92)

_entries = json.load(open(mushaf_text.INDEX, encoding='utf-8'))['entries']
_verses = {}
for e in _entries:
    _verses.setdefault((e['surah'], e['ayah']), []).append(e['text'])
SOURCE = {k: ' '.join(v).split(' ') for k, v in _verses.items()}


class N:
    """A verse's end: the ornament with its number."""
    def __init__(self, ayah):
        self.ayah = ayah


def r(a, i, j):   # words i..j of verse a
    return [(a, k) for k in range(i, j + 1)]


BASMALA = (27, [r(30, 4, 7)])

# id -> (surah, lines); a waqf sign is set on the word before it.
PASSAGES = {
    'ayat_kursi': (2, [
        r(253, 0, 5),
        r(253, 6, 6) + [N(253)] + r(254, 0, 4) + [J] + r(254, 5, 9),
        r(254, 10, 11) + [QLA] + r(254, 12, 18) + [J] + r(254, 19, 21),
        r(254, 22, 24) + [SLA] + r(254, 25, 31),
        r(254, 32, 32) + [J] + r(254, 33, 36) + [SLA] + r(254, 37, 39) + [J],
        r(254, 40, 42) + [N(254)],
    ]),
    'sleep_last_two_baqarah': (2, [
        r(284, 0, 3),
        r(284, 4, 7) + [J] + r(284, 8, 11),
        r(284, 12, 19) + [J] + r(284, 20, 20),
        r(284, 21, 22) + [SLA] + r(284, 23, 26) + [N(284)] + r(285, 0, 1),
        r(285, 2, 5) + [J] + r(285, 6, 11) + [QLA],
        r(285, 12, 18) + [J] + r(285, 19, 21),
        r(285, 22, 29) + [J] + r(285, 30, 30),
        r(285, 31, 37) + [SLA] + r(285, 38, 41),
        r(285, 42, 42) + [J] + r(285, 43, 48) + [N(285)],
    ]),
    'surah_ikhlas': (112, [
        r(1, 0, 3) + [N(1)] + r(2, 0, 1) + [N(2)] + r(3, 0, 1),
        r(3, 2, 3) + [N(3)] + r(4, 0, 4) + [N(4)],
    ]),
    'surah_falaq': (113, [
        r(1, 0, 3) + [N(1)] + r(2, 0, 3) + [N(2)] + r(3, 0, 1),
        r(3, 2, 4) + [N(3)] + r(4, 0, 4) + [N(4)],
        r(5, 0, 4) + [N(5)],
    ]),
    'surah_nas': (114, [
        r(1, 0, 3) + [N(1)] + r(2, 0, 1) + [N(2)] + r(3, 0, 0),
        r(3, 1, 1) + [N(3)] + r(4, 0, 3) + [N(4)] + r(5, 0, 0),
        r(5, 1, 4) + [N(5)],
        r(6, 0, 2) + [N(6)],
    ]),
    'al_baqara_151': (2, [
        r(151, 0, 0),
        r(151, 1, 5) + [N(151)],
    ]),
    'ar_rad_29': (13, [
        r(29, 0, 1),
        r(29, 2, 5) + [QLA] + r(29, 6, 10) + [N(29)],
    ]),
    'al_ahzab_35': (33, [
        r(35, 0, 3),
        r(35, 4, 8),
        r(35, 9, 12),
        r(35, 13, 16),
        r(35, 17, 21),
        r(35, 22, 29) + [N(35)],
    ]),
    'al_ahzab_41_43': (33, [
        r(41, 0, 6) + [N(41)] + r(42, 0, 0),
        r(42, 1, 2) + [N(42)] + r(43, 0, 4),
        r(43, 5, 9) + [J] + r(43, 10, 12) + [N(43)],
    ]),
    # The Salawat completion card: the bundled verse and its scan-derived waqf after word 5.
    'al_ahzab_56': (33, [r(56, 0, 5) + [J] + r(56, 6, 12) + [N(56)]]),
    'taha_128': (20, [
        r(128, 0, 0),
        r(128, 1, 10),
        r(128, 11, 11) + [SLA] + r(128, 12, 19) + [N(128)],
    ]),
    # The «انصحني» texts of «عباداتي»: whole verses, one record line each; the signs are waqf.json's.
    'al_mulk_2': (67, [r(2, 0, 7) + [J] + r(2, 8, 10) + [N(2)]]),
    'al_hashr_18': (59, [r(18, 0, 9) + [SLA] + r(18, 10, 11) + [J] + r(18, 12, 16) + [N(18)]]),
    'al_munafiqun_10_11': (63, [r(10, 0, 20) + [N(10)] + r(11, 0, 6) + [J] + r(11, 7, 10) + [N(11)]]),
    'al_isra_53': (17, [r(53, 0, 5) + [J] + r(53, 6, 9) + [J] + r(53, 10, 15) + [N(53)]]),
    'al_baqara_280': (2, [r(280, 0, 5) + [SLA] + r(280, 6, 14) + [N(280)]]),
    'yasin_11': (36, [r(11, 0, 7) + [J] + r(11, 8, 13) + [N(11)]]),
    'al_anbiya_35': (21, [r(35, 0, 3) + [QLA] + r(35, 4, 7) + [SLA] + r(35, 8, 9) + [N(35)]]),
    'al_imran_185': (3, [r(185, 0, 3) + [QLA] + r(185, 4, 8) + [SLA] + r(185, 9, 16) + [QLA] + r(185, 17, 22) + [N(185)]]),
    'an_nahl_32': (16, [r(32, 0, 11) + [N(32)]]),
    'ar_rahman_24_25': (55, [r(24, 0, 3) + [N(24)] + r(25, 0, 5) + [N(25)]]),
    'az_zumar_50_51': (39, [r(50, 0, 10) + [J] + r(50, 11, 15) + [J] + r(50, 16, 19) + [N(50)] + r(51, 0, 12) + [N(51)]]),
    'at_tahrim_8': (66, [r(8, 0, 27) + [SLA] + r(8, 28, 39) + [SLA] + r(8, 40, 44) + [N(8)]]),
    'al_hashr_10': (59, [r(10, 0, 22) + [N(10)]]),
    'an_najm_38': (53, [r(38, 0, 5) + [N(38)]]),
    'al_hadid_7': (57, [r(7, 0, 7) + [SLA] + r(7, 8, 14) + [N(7)]]),
    'al_isra_24': (17, [r(24, 0, 11) + [N(24)]]),
    'al_baqara_262': (2, [r(262, 0, 7) + [QLA] + r(262, 8, 10) + [N(262)]]),
    # The header verses (DisplayTexts): no sign inside any of them; seven end on a word the mushaf follows with one.
    'an_nisa_102': (4, [r(102, 13, 19)]),
    'al_baqara_236': (2, [r(236, 0, 4)]),
    'al_muminun_1_2': (23, [r(1, 0, 2) + [N(1)] + r(2, 0, 4)]),
    'al_ankabut_45': (29, [r(45, 8, 13) + [QLA]]),
    'taha_131': (20, [r(131, 0, 4) + [SLA]]),
    'al_isra_78': (17, [r(78, 0, 8) + [SLA]]),
    'al_baqara_42': (2, [r(42, 0, 6)]),
    'taha_13': (20, [r(13, 8, 10)]),
    'al_baqara_44': (2, [r(44, 0, 2) + [J]]),
    'luqman_16': (31, [r(16, 0, 2)]),
    'hud_114': (11, [r(114, 0, 6) + [J]]),
    'ibrahim_42': (14, [r(42, 0, 5) + [J]]),
    'al_jumua_9': (62, [r(9, 9, 14) + [J]]),
    'al_baqara_184': (2, [r(184, 0, 5)]),
    'basmala': BASMALA,
}
def advice_passages():
    """Resolve report excerpts against the same indexed words and pause signs as the Quran reader."""
    with open(os.path.join(os.path.dirname(mushaf_text.INDEX), 'waqf.json'), encoding='utf-8') as fp:
        waqf = json.load(fp)
    with open(os.path.join(HERE, 'advice_passages.tsv'), encoding='utf-8') as fp:
        for record in fp:
            if record.startswith('#') or not record.strip():
                continue
            card, spans = record.strip().split('\t')
            lines = []
            for span in spans.split():
                surah, ayah, bounds = span.split(':')
                first, last = map(int, bounds.split('-'))
                signs = dict(waqf['verses'].get(f'{surah}:{ayah}', []))
                surah, ayah = int(surah), int(ayah)
                length = len(SOURCE[surah, ayah])
                assert 0 <= first <= last < length, (card, span)
                line = []
                for i in range(first, last + 1):
                    line.append((ayah, i))
                    if i in signs:
                        line.append(waqf['signs'][signs[i]])
                if last + 1 == length:
                    line.append(N(ayah))
                lines.append(line)
            yield card, (surah, lines)


PASSAGES.update(advice_passages())
SURAHS = {'surah_ikhlas', 'surah_falaq', 'surah_nas'}


def converted(surah, ayah):
    """The verse's words in the mushaf's spelling, each converted with the word after it in the verse."""
    return mushaf_text.words(SOURCE[(surah, ayah)])


def words(surah, lines):
    out = []
    for line in lines:
        for item in line:
            if isinstance(item, N):
                out[-1] += NBSP + END_OF_AYAH + str(item.ayah)   # kept on the line of the verse it ends
            elif isinstance(item, str):
                assert item in WAQF
                out[-1] += item
            else:
                w = converted(surah, item[0])[item[1]]
                assert w, (surah, item)
                out.append(w)
    return out


def sources(surah, lines):
    """The source words a passage is made of, as 'surah:ayah:from-to' runs."""
    runs = []
    for line in lines:
        for item in line:
            if isinstance(item, tuple):
                a, i = item
                if runs and runs[-1][0] == a and runs[-1][2] == i - 1:
                    runs[-1][2] = i
                else:
                    runs.append([a, i, i])
    return ' '.join('%d:%d:%d-%d' % (surah, a, i, j) for a, i, j in runs)


def passage(pid):
    surah, lines = PASSAGES[pid]
    text = ' '.join(words(surah, lines))
    if pid in SURAHS:
        text = ' '.join(words(*BASMALA)) + '\n' + text
    return text


def kotlin_string(s):
    s = s.replace(BACKSLASH, BACKSLASH * 2).replace('"', BACKSLASH + '"').replace('\n', BACKSLASH + 'n')
    return '"' + s.replace(NBSP, BACKSLASH + 'u00A0') + '"'


def main():
    texts = {pid: passage(pid) for pid in PASSAGES}
    sha = {pid: hashlib.sha256(t.encode('utf-8')).hexdigest() for pid, t in texts.items()}
    src = {pid: (sources(*BASMALA) + ' ' if pid in SURAHS else '') + sources(*PASSAGES[pid]) for pid in PASSAGES}
    rows = lambda d: '\n'.join('        %s to %s,' % (kotlin_string(k), kotlin_string(v)) for k, v in d.items())
    kotlin = f'''package com.tunisianprayertimes.adhkar

// Generated by scripts/mushaf_text/build_passages.py from assets/quran/index.json. Do not edit by hand.

/**
 * The Qur'an passages the apps show outside the Quran tab, as the app's Qaloon mushaf prints them: its spelling, dabt,
 * Madinah waqf signs and verse numbers (later Madani count), for the mushaf font (res/font/mushaf_qaloun.ttf), which
 * draws them as the mushaf does. By id: the adhkar's Qur'an passages and the closing card's verses (a surah starts
 * with its basmala on a line of its own), the verses of «انصحني» (DeathRemembranceTexts ids), the verses of the
 * mosque screen's header and of the phone's prayer card
 * (DisplayTexts ids, fragments without a number at their end), and the basmala. The catalog keeps its readable
 * wording for search and TalkBack.
 */
object MushafPassages {{
    private val texts = mapOf(
{rows(texts)}
    )

    /** SHA-256 of each text's UTF-8, as the generator wrote it: the tests check the strings against them. */
    val SHA256: Map<String, String> = mapOf(
{rows(sha)}
    )

    /** The source words of each text, as runs «surah:ayah:from-to» of word indices (from 0) in the bundled text. */
    val SOURCES: Map<String, String> = mapOf(
{rows(src)}
    )

    fun text(id: String): String? = texts[id]

    /** The passage without the surah's basmala: what a list shows. */
    fun verses(id: String): String? = texts[id]?.substringAfter('{BACKSLASH}n')

    val ids: Set<String> get() = texts.keys
}}
'''
    with open(OUT, 'w', encoding='utf-8', newline='\n') as f:
        f.write(kotlin)
    for pid in texts:
        print(pid, sha[pid][:16], len(texts[pid]))


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
