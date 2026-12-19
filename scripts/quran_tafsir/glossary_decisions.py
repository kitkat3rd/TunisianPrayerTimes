"""Edition-bound word placements with independent support for the publisher's gloss.

The three integers are the publisher's source ID, the Kufi verse, and the
zero-based word offset in that verse. Each row authorizes only the listed
word of that particular published gloss. Both backing files are fingerprinted
so a changed spelling, reordered glossary, or remapped verse needs a new review.
Verse references in the rationales use the Kufi numbering of the checked sources.
"""

from collections import Counter
import hashlib
import json


GLOSSARY_SHA256 = 'dc607185d9ea600a6958af70a04765495a52264835a85908ae2eb5f4e9f60b43'
ALIGNMENT_SHA256 = '1cb8d83f12f3c4b78f79f88f6915818b10dd685ae49835357ca3f42332699b09'

# Ibn Ashur passages are from the saved extended commentary. Ibn Juzayy
# references are to the named passage in the saved al-Tashil edition.
_DECISIONS = {
    "Consonant assimilation before first/second-person ta in the same suffixed verb": (
        (125, 51, 6), (220, 92, 5), (5857, 44, 7), (5867, 48, 8),
        (6532, 22, 4), (8010, 5, 17),
    ),
    "Ibn Juzayy at K2:168 and Ibn Ashur at K2:168: steps/paths": (
        (402, 168, 10), (535, 208, 9), (6129, 21, 5), (6129, 21, 9),
    ),
    "Printed placement of terminal iqlab fatha/mim on the final alif (mushaf_text.py)": (
        (558, 213, 30), (883, 19, 16), (912, 30, 18), (929, 39, 11),
        (1160, 153, 11), (1401, 46, 14), (1629, 157, 33), (2172, 108, 9),
        (2220, 129, 4), (2244, 140, 5), (4951, 111, 20), (5008, 22, 8),
        (5236, 14, 0), (5271, 32, 0), (5367, 98, 13), (6265, 10, 16),
        (6310, 38, 4), (6369, 77, 11), (7793, 33, 3), (8333, 14, 8),
        (8664, 17, 12), (8770, 4, 12), (9098, 19, 2), (9745, 6, 17),
        (9778, 5, 10), (10139, 24, 2), (10328, 28, 12), (10658, 43, 2),
        (10715, 40, 14), (11013, 17, 3), (11232, 15, 4),
    ),
    "Ibn Ashur at K2:246 and K47:22: forms of the same verb": (
        (688, 246, 23), (8800, 22, 1),
    ),
    "Ibn Ashur at K2:265: elevated ground": (
        (768, 265, 12), (6014, 50, 7),
    ),
    "Ibn Juzayy and Ibn Ashur at K18:33, also Ibn Ashur at K2:265: fruit or food": (
        (770, 265, 16), (4150, 35, 9), (4235, 25, 1), (5040, 33, 3),
    ),
    "Ibn Ashur at K2:273: the verb for supposing": (
        (1216, 178, 1), (5198, 104, 7), (6025, 55, 0), (10474, 3, 0),
        (11122, 5, 0), (11125, 7, 0),
    ),
    "Ibn Ashur at K4:145: the lower level": (
        (1610, 145, 3),
    ),
    "Ease the hamza in the same interrogative verb; each gloss retains its referent": (
        (2025, 40, 1), (3482, 50, 1), (3497, 59, 1), (3644, 28, 2),
        (3709, 63, 2), (4836, 62, 1), (5114, 63, 1), (6734, 71, 1),
        (7512, 40, 1), (8281, 52, 1), (8700, 10, 1), (10011, 28, 1),
        (10017, 30, 1), (11227, 9, 0), (11229, 11, 0),
    ),
    "Joining vowel of the same particle before hamzat al-wasl": (
        (2261, 145, 29), (4656, 115, 12), (10333, 3, 1),
    ),
    "Open and tied ta written for the singular noun in construct": (
        (2628, 137, 12),
    ),
    "Ibn Juzayy at K7:202: increasing": (
        (2780, 202, 1),
    ),
    "Ibn Juzayy at K8:18: weakening": (
        (2828, 18, 3),
    ),
    "Carrier for the same vowelless medial hamza": (
        (3117, 45, 1), (3480, 49, 18), (4299, 5, 6), (4328, 24, 6),
        (6003, 43, 6), (7256, 53, 24), (7373, 30, 5),
    ),
    "Ibn Ashur at K17:35: the balance": (
        (4771, 35, 5), (6479, 182, 1),
    ),
    "Ibn Ashur at K17:76: after you": (
        (4876, 76, 10),
    ),
    "Ibn Ashur at K18:74: purity": (
        (5132, 74, 9),
    ),
    "Same opening letter names; the publisher refers the reader to al-Baqarah": (
        (5210, 1, 0), (5368, 1, 0), (6370, 1, 0), (6508, 1, 0),
        (6613, 1, 0), (7523, 1, 0), (7725, 1, 0), (8001, 1, 0),
        (8151, 1, 0), (8291, 1, 0), (8291, 2, 0), (8435, 1, 0),
        (8573, 1, 0), (8639, 1, 0), (8691, 1, 0), (8915, 1, 0),
        (10021, 1, 0),
    ),
    "Ibn Ashur at K20:58: level or equidistant ground": (
        (5426, 58, 13),
    ),
    "Different seat of the same final hamza with kasra": (
        (6887, 8, 19), (6900, 16, 5),
    ),
    "Ibn Juzayy at K30:54: weakness": (
        (6983, 54, 4), (6984, 54, 9),
    ),
    "Ibn Ashur at K36:33: the dead earth": (
        (7550, 33, 3),
    ),
    "Ibn Ashur at K36:55: occupation": (
        (7581, 55, 5),
    ),
    "Ibn Juzayy at K46:15: hardship": (
        (8707, 15, 6), (8707, 15, 8),
    ),
    "Silent final alif in the written noun for pearls": (
        (9338, 22, 2),
    ),
    "Two written shapes of the same final long alif": (
        (9367, 54, 6),
    ),
    "Ibn Juzayy at K58:2: zihar": (
        (9573, 2, 1),
    ),
    "Ibn Juzayy at K68:51: striking with the evil eye": (
        (10097, 51, 4),
    ),
    "Ibn Ashur at K83:31: amusement": (
        (10933, 31, 5),
    ),
    "Equivalent superscript and full-length written ya": (
        (11336, 2, 0),
    ),
    "Ibn Juzayy at K2:236: financial means in each case": (
        (661, 236, 16), (663, 236, 16), (663, 236, 19),
    ),
    "Ibn Ashur at K2:280: a return to ease": (
        (807, 280, 6),
    ),
    "Ibn Ashur at K16:80: travel": (
        (4573, 80, 14),
    ),
    "Ibn Juzayy at K18:16: something beneficial": (
        (4983, 16, 18),
    ),
    "Ibn Ashur at K19:23: a forgotten thing": (
        (5254, 23, 11),
    ),
    "Ibn Ashur at K28:29: a glowing piece of wood": (
        (6673, 29, 22),
    ),
    "Ibn Juzayy at K30:54: weakness in the last stage": (
        (6986, 54, 16),
    ),
    "Ibn Ashur at K2:273: inflections of the verb for supposing": (
        (6119, 15, 10), (6609, 88, 2),
    ),
    "Ibn Ashur at K2:189 and K16:80: the plural of house": (
        (476, 189, 12), (3548, 87, 10), (4571, 80, 11), (6180, 36, 1),
        (6843, 41, 13),
    ),
    "Ibn Ashur and Ibn Juzayy at K71:23: two pronunciations of the same idol name": (
        (10251, 23, 6),
    ),
    "Ibn Ashur at K44:47: dragging forcefully": (
        (8620, 47, 1),
    ),
}


def _fingerprint(path):
    digest = hashlib.sha256()
    with path.open('rb') as file:
        for chunk in iter(lambda: file.read(65536), b''):
            digest.update(chunk)
    return digest.hexdigest()


def verified_gloss_decisions(source, alignment):
    """Return a lookup bound to this exact glossary and companion word map."""
    if (not source.is_file() or _fingerprint(source) != GLOSSARY_SHA256
            or _fingerprint(alignment) != ALIGNMENT_SHA256):
        return lambda *args: None

    per_range = Counter()
    coordinates = {}
    for row in json.loads(source.read_bytes()):
        location = (row['surah'], row['fromAyah'], row['toAyah'])
        per_range[location] += 1
        coordinates[row['sourceId']] = (*location, per_range[location])
    approved = {}
    for rationale, positions in _DECISIONS.items():
        for source_id, verse, index in positions:
            key = (*coordinates[source_id], verse, index)
            if key in approved:
                raise ValueError(f'Duplicate glossary decision for {key}')
            approved[key] = rationale

    def lookup(surah, first, last, entry, kufi, word_index):
        return approved.get((surah, first, last, entry, kufi, word_index))

    return lookup
