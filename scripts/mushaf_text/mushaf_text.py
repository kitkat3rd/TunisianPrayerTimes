"""The bundled King Fahd Qaloon text (assets/quran/index.json, from quranpedia) as the app's Qaloon mushaf prints it,
for the mushaf font (res/font/mushaf_qaloun.ttf, scripts/mushaf_font/build_font.py), word by word.

The encoding's own dabt is the mushaf's (the wasl alif as alif + joining vowel + dot, open tanween, the eased
hamza), and the font draws it as the mushaf does; these rules change only what the mushaf prints otherwise. Each
was read on the page scans, at samples spread over the whole Quran (2026-10-15):

- the encoding's waqf signs (set at Maghribi positions), its sajdah sign and stray right-to-left marks go: the
  mushaf's Madinah signs are not in the source (MushafPassages places them by hand where the scans show them);
- a word-final ya is dotless whatever it carries («إِنِّىَ», «إِلَىَّ», «يُحْىِ»), and so is a ya carrying a small
  alif («فَسَوَّىٰهُنَّ»);
- a tanween before a final alif or alif maqsura sits on the letter before it («هُدًى»), on a hamza over a tatweel
  on the tatweel («شَيْـًٔا»);
- the single lam of الذي, الذين, التي and الليل, prefixed or not, carries a shadda and a fatha («وَالَّذِينَ»,
  «لِلَّذِينَ»), and so does the second lam of the name Allah after li («لِلَّهِ»);
- the article of a surah's opening basmala, bare in the encoding, takes the basmala's wasl marks;
- the encoding's other dots (eased, dropped or inclined hamza or vowel) are the mushaf's filled dots, above or
  below; a hamza dropped after a final madd alif («هَٰؤُلَآ۟») keeps its own code point, which the font draws on
  the line after the alif;
- the open tanween takes Unicode's code points (U+08F0-U+08F2), the dotless ya U+0649, a ya with hamza U+0626.

Every word is converted on its own (the pronoun «أَنَا» looks at the next word), so a verse keeps its words one for
one and no letter is added or dropped.

    python scripts/mushaf_text/mushaf_text.py     prints the SHA-256 the app's QuranMushafText test pins
"""
import hashlib
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
INDEX = os.path.join(ROOT, 'android-app', 'app', 'src', 'main', 'assets', 'quran', 'index.json')

_ = chr
LETTER = re.compile('[' + _(0x621) + '-' + _(0x64A) + _(0x671) + _(0x6D2) + _(0x6D3) + ']')
DROP = re.compile('[' + _(0x200F) + _(0x6D6) + '-' + _(0x6DB) + _(0x6E9) + ']')
VOWEL = '[' + _(0x64E) + _(0x64F) + _(0x650) + ']'
DOT = '[' + _(0x6EC) + _(0x6DF) + _(0x6EA) + ']'
WASL = re.compile('^' + _(0x627) + VOWEL + DOT)
# A tanween fath: closed, open, or the iqlab form (a fatha and a small meem) before a ba.
TANWEEN_FATH = '(?:[' + _(0x64B) + _(0x8F0) + ']|' + _(0x64E) + _(0x6E2) + ')'
TANWEEN_ON_ALIF = re.compile('([' + _(0x621) + '-' + _(0x64A) + ']' + _(0x651) + '?)([' + _(0x627) + _(0x649) + '])('
                             + TANWEEN_FATH + ')')
HAMZA_ON_TATWEEL = re.compile(_(0x640) + _(0x654) + _(0x627) + '(' + TANWEEN_FATH + ')')
PREFIX = '[' + _(0x648) + _(0x641) + _(0x628) + _(0x643) + _(0x644) + ']'
RELATIVE_TAIL = '(?:' + '|'.join([_(0x630) + _(0x649), _(0x630) + _(0x64A) + _(0x646), _(0x62A) + _(0x649),
                                 _(0x64A) + _(0x644), _(0x630) + _(0x646)]) + ')'   # ... and the dual الذان (4:16)
# الذى الذين التى اليل, after up to two prefixes; or after li, which drops the article's alif (للذين).
DOUBLED_LAM = re.compile('^(' + PREFIX + '{0,2}' + _(0x627) + '|[' + _(0x648) + _(0x641) + ']?' + _(0x644) + ')'
                         + _(0x644) + RELATIVE_TAIL + '$')
ALLAH_AFTER_LI = re.compile('^([' + _(0x648) + _(0x641) + ']?' + _(0x644) + ')' + _(0x644) + _(0x647) + '$')
BASMALA_ARTICLE = re.compile('^' + _(0x627) + '(?=' + _(0x644) + ')')

# The opening letters of 29 surahs: the encoding spells them as read («أَلَٓمِّٓ»); the mushaf prints the bare letters
# with only the madd and the shadda («الٓمّٓ»).
OPENING_LETTERS = {}
for _spoken in ['\u0623\u064e\u0644\u064e\u0653\u0645\u0651\u0650\u0653', '\u0623\u064e\u0644\u064e\u0653\u0645\u0651\u0650\u0653\u0635\u064e\u0653',
                '\u0623\u064e\u0644\u064e\u0653\u0631\u064e', '\u0623\u064e\u0644\u064e\u0653\u0645\u0651\u0650\u0653\u0631\u064e',
                '\u0643\u064e\u0653\u0647\u064e\u064a\u064e\u0639\u064e\u0653\u0635\u064e\u0653', '\u0637\u064e\u0647\u064e',
                '\u0637\u064e\u0633\u0650\u0653\u0645\u0651\u0650\u0653', '\u0637\u064e\u0633\u0650\u0653', '\u064a\u064e\u0633\u0650\u0653',
                '\u0635\u064e\u0653', '\u062d\u064e\u0645\u0650\u0653', '\u0639\u064e\u0653\u0633\u0650\u0653\u0642\u064e\u0653',
                '\u0642\u064e\u0653', '\u0646\u064f\u0653']:
    OPENING_LETTERS[_spoken] = re.sub('[\u064e\u064f\u0650]', '', _spoken).replace('\u0623', '\u0627')

# «أَنَا» and its prefixed forms, and «لَّٰكِنَّا» (lakin ana, 18:37), whose alif is read the same way.
ANA = {'\u0623\u064e\u0646\u064e\u0627', '\u0648\u064e\u0623\u064e\u0646\u064e\u0627', '\u0641\u064e\u0623\u064e\u0646\u064e\u0627',
       '\u0644\u0651\u064e\u0670\u0643\u0650\u0646\u0651\u064e\u0627'}
HAMZA_OR_ALIF = re.compile('^[\u0621\u0622\u0623\u0624\u0625\u0626\u0627\u0671]')
NEXT_SHADDA = re.compile('^[\u0621-\u064a][\u064b-\u0650\u0652-\u065f\u0670]*\u0651')


def _mark_lam(t, lam):
    """A shadda and a fatha on the lam at index [lam], unless it has a shadda already."""
    if t[lam + 1:lam + 2] == _(0x651):
        return t
    return t[:lam + 1] + _(0x651) + _(0x64E) + t[lam + 1:]


def word(token, next_token=None):
    """One word in the mushaf's spelling; [next_token] is the source token after it (None at the end of the run)."""
    t = DROP.sub('', token)
    if t in OPENING_LETTERS:
        return OPENING_LETTERS[t]
    nxt = DROP.sub('', next_token) if next_token else ''
    t = t.replace(_(0x6D2) + _(0x654), _(0x626)).replace(_(0x6D3), _(0x626)).replace(_(0x6D2), _(0x649))
    t = t.replace(_(0x64A) + _(0x654), _(0x626))
    t = t.replace(_(0x657), _(0x8F0)).replace(_(0x65E), _(0x8F1)).replace(_(0x656), _(0x8F2))
    letters = [i for i, c in enumerate(t) if LETTER.match(c)]
    if letters and t[letters[-1]] == _(0x64A):
        t = t[:letters[-1]] + _(0x649) + t[letters[-1] + 1:]
    t = t.replace(_(0x64A) + _(0x670), _(0x649) + _(0x670))
    t = TANWEEN_ON_ALIF.sub(lambda m: m.group(1) + m.group(3) + m.group(2), t)
    t = HAMZA_ON_TATWEEL.sub(lambda m: _(0x640) + m.group(1) + _(0x654) + _(0x627), t)
    # A hamza on an alif marked with a madd and no vowel («ٱلْأٓخِرَةِ») carries a fatha in the mushaf.
    t = t.replace(_(0x623) + _(0x653), _(0x623) + _(0x64E))
    letters = [i for i, c in enumerate(t) if LETTER.match(c)]
    skeleton = ''.join(t[i] for i in letters)
    m = DOUBLED_LAM.match(skeleton) or ALLAH_AFTER_LI.match(skeleton)
    if m:
        t = _mark_lam(t, letters[len(m.group(1))])
    # The article of a surah's opening basmala is bare in the encoding; the mushaf marks it as in 27:30.
    t = BASMALA_ARTICLE.sub(_(0x671) + _(0x650) + _(0x6EC), t)
    # The wasl alif: alif + the vowel it joins + the dot of the vowel it starts with. Written on «ٱ», which the font
    # alone draws as the mushaf's wasl: an eased hamza (the dot first) keeps its alif, and the shaper, which puts
    # the vowel before the dot, could not tell them apart otherwise.
    t = WASL.sub(lambda m: _(0x671) + m.group(0)[1:], t)
    # «أَنَا» before a word that starts with neither a hamza nor an alif: its alif is silent.
    if t in ANA and nxt and not HAMZA_OR_ALIF.match(nxt):
        t += _(0x652)
    # A final letter merged whole into the next word's first (marked with a shadda there) loses its sukun
    # («وَقُل رَّبِّ»); a nun merged with its ghunna keeps it, drawn grey in the mushaf («مَن يَّقُولُ»), and so does
    # a silent alif, which takes no sukun of its own here.
    if t.endswith(_(0x652)) and len(t) > 1 and LETTER.match(t[-2]) and t[-2] not in (_(0x646), _(0x627)) \
            and NEXT_SHADDA.match(nxt):
        t = t[:-1]
    head = re.match('^' + _(0x671) + VOWEL + DOT, t)
    keep = head.end() if head else 0
    body = t[keep:]
    # The encoding's other dots: above (U+06EC) stays; below (U+06EA) is the mushaf's dot below; on the line (U+06DF)
    # stays, the font draws it on the line (after a madd alif, a small alif, or before an alif), except on a waw,
    # where the mushaf puts it above and drops the sukun.
    body = body.replace(_(0x648) + _(0x652) + _(0x6DF), _(0x648) + _(0x6EC)).replace(_(0x6EA), _(0x65C))
    return t[:keep] + body


def words(tokens):
    """The words of a run of tokens, one for one (a token that was only a waqf sign comes out empty)."""
    out = []
    for k, token in enumerate(tokens):
        nxt = next((x for x in tokens[k + 1:] if DROP.sub('', x)), None)
        out.append(word(token, nxt))
    return out


def text(run):
    return ' '.join(w for w in words(run.split(' ')) if w)


def corpus_sha():
    entries = json.load(open(INDEX, encoding='utf-8'))['entries']
    converted = '\n'.join(text(e['text']) for e in entries)
    return hashlib.sha256(converted.encode('utf-8')).hexdigest()


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    print(corpus_sha())
