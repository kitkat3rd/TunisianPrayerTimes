"""Link a concise tafsir's reading note to a verified Ibn Ashur discussion.

The locator table is for the authorized Shamela 9776 text. Its key is a verse
in the app's later Madani count. Each value fingerprints the note's ordered
Qaloun and Hafs word pairs, then the specific print paragraph(s) that explain
them. Keeping only fingerprints here avoids copying licensed commentary into
the build tools. Changes to the reading or the discussion require a new check.
"""

from hashlib import sha256
import re
from unicodedata import normalize


# First digest is the ordered reading comparison. Remaining digests identify
# the inspected paragraphs, in reading order. All are 96-bit SHA-256 prefixes.
REVIEWED_DISCUSSIONS = {
    (1, 3): ("8f6c7e1b7551a23e2e96bbd4", "ac1c65fc40ddbdb255db90e9"),
    (2, 9): ("10853fe02ec80239781fd601", "a2fa0d45be720f69984acba2"),
    (2, 84): ("e1fa84be76d5665cbd499629", "da69d6d88dcdec3c1d785e37", "d9d6a9406989f22adb0e01e0"),
    (2, 118): ("76b3ba94ebf6c3729b6ef64d", "9918b1e8ac3d1a0d28fa24f1", "32e306ce6b1fd661ef713c4d"),
    (2, 124): ("56191e837382c7514106039b", "afdd8d706937d712fb9ea065", "1a2636c56254f1fb3c291245"),
    (2, 139): ("90a7cb5cecde2faeb4950311", "813bacc6bf193751a6f9328f"),
    (2, 164): ("3bad4ec6e56c605deb933d31", "b9c6524db355821509baa9f6"),
    (2, 258): ("0778f740d09fe629182b459b", "5a4b9f483198ac438281b0d5"),
    (3, 13): ("5e48325ee711ed3bdb484d9a", "60c33bbaac9ebbffe82de667", "16849480aab5fe73316dd7ff"),
    (3, 78): ("cd43a08f8245d4b3b2227486", "6273f1b18097f033c0826342"),
    (3, 82): ("39011c2688688e30b21869b5", "530396162aa3bb21f2151ab5", "be750bb410453c0878e61e8f"),
    (3, 115): ("ee5bc377412547f71bd8f9c8", "d48e0e81d04b7e0c14944884", "7c3b0787fbbbf30eccd05fed"),
    (3, 146): ("8b2b33ffae1da68107a362a9", "0f230ed4f8f450074fc1a419", "d22363793d35733918b3fa35"),
    (3, 157): ("fd3f284333db429871ba4cb2", "9d3270234708133d85251e21"),
    (3, 161): ("49d1ec4419c418c72f49b96d", "6afa764ab7024a9ab4f4569f", "7d561778031d73a168389af9"),
    (3, 188): ("4244453ffeb8f43963ff21cc", "67e7cf78a63af92dfd675ed9"),
    (6, 56): ("c02627deeba9f9b296945da0", "271a7226c94147e04fd63e70", "b9a15c4243b0e0aee6e4f4d6"),
    (6, 64): ("63742bfdf6504bf8343c6ca0", "cb111ef38ce47f8d05e4136f"),
    (7, 56): ("0dd83e778a4da33a788b296f", "2cc80d0168dc676aeb468d41", "a662733a27d51b7c30230dea"),
    (8, 60): ("b832e23f66715c48b1e775a6", "0f83b25bd191526a9cf5a50d"),
    (10, 2): ("9facd44c59a72c0ab5083794", "445bd33eecc43f9c4d802f58"),
    (12, 110): ("eafb623bfdda69513f2df40d", "e3071040ad7bbf0ea65a4310"),
    (13, 19): ("dad39128ea6e21f71c2c3e7e", "5d7e6a59420e5e69be6a2890"),
    (15, 8): ("1c39ac153c0c1d29ba98d2d2", "0f5c5410a91b358c34f9c290", "ff3d7ddb3a24cadb3073df8c"),
    (16, 20): ("5e5144634a43aafa9f717566", "c6986d1546f8243fe8816e64"),
    (16, 37): ("5c5d1d825d5f70e45ee186b3", "572abe517e7a46b507a76345", "19d908da81fe3c43a1819af8"),
    (16, 62): ("ddbfdde1d21547ccdb763c2d", "105cf3e0ce6f36d31481453f"),
    (17, 38): ("8d0eed978e57fb02c1158f21", "bfe5dd2161f871b3f4b1cc8d", "da8aa68de7926a91e518521a"),
    (17, 42): ("2cf165bc6389d0f9724e7f2f", "f183695853adaf9ca8739f39"),
    (18, 35): ("18178105901f7349b57baca4", "ce4774b30a9675586ff62f58", "a59d5ce3e9041ec6b53a6aec"),
    (19, 51): ("6235c402a2fe0a7341e32e72", "779d02b49cc45ed2b1cf0631", "66aa2f08ace2cd34ce57bb70"),
    (21, 4): ("57b6780e17c351999b9b9dee", "13295577323fc95ee362875d"),
    (21, 111): ("2b5ba27cbe6b2fe48f2847c3", "88235f6883d25be142a313e2"),
    (22, 60): ("5e5144634a43aafa9f717566", "f35d89fb82b17fc424167870"),
    (25, 19): ("a010e7e09346943c7c694a04", "a4413eaa227f748af33c17d2"),
    (25, 48): ("0dd83e778a4da33a788b296f", "8d24fb6f3210642ef3da2092"),
    (27, 25): ("b0a014972ef938d9b4473fdc", "b32ac2771155bf3ae9d50673"),
    (27, 61): ("729c600101517a5678681eae", "ad9c9b705dd1e626b6300d71", "04eb021a3de391d6ea7a7645"),
    (27, 65): ("0dd83e778a4da33a788b296f", "ec1ebd05ea07041892a7d48f"),
    (28, 48): ("a122d9f832e43586c3109e58", "d1ef7c17bbdae9e1e1da1b01"),
    (29, 42): ("5e5144634a43aafa9f717566", "5babfd616e7fd648bcb620ba"),
    (30, 21): ("db39f397efcc456f8dde9c17", "6e4b1f3ba41882b2a9092ef0"),
    (30, 38): ("458693001be0ff0a851ae7c2", "b5a1aaaaa54ef24ef4bfd7c5"),
    (31, 29): ("5e5144634a43aafa9f717566", "61f63820987adcc17995fa9e"),
    (36, 67): ("9f7305030b993baf85fe9a29", "aec3190cfcc29bf1789ce517"),
    (36, 69): ("9d2fe7a4d32cbf94cf7ca7f5", "4632b41e0c03fe536660b8af"),
    (37, 130): ("b31c9f61d7baaaf6fba2113d", "496ccc9d1faf37ccda91f67a"),
    (40, 20): ("5e5144634a43aafa9f717566", "1b96b063a2cff5e8b7d9d2ec"),
    (40, 26): ("ca13773f842e10d528c3cce5", "d9bb07625fb694099603c3e6"),
    (40, 58): ("3d9d28ade1586ae6bfe940ef", "0f3adf64dedd4a3d6bb3a051"),
    (42, 23): ("1447b358cdf0f1f14c17b57e", "34e4f602c4473e2597c0a528"),
    (43, 18): ("e2cea128992ef96e3f414f95", "47e81967938eec81e82a53df", "c89816b46eb27160dad922a1"),
    (43, 23): ("4b9c3d5245178c8fc35bd2bf", "baf3bf920e712923c8848da3", "49d39540a75d159a23afb865"),
    (43, 89): ("f3ecf95704eca341cf7a0ad5", "ea2b380dd77dea8a5eeb8e4e", "deaf3b22fa960561c5782a71"),
    (46, 11): ("9d2fe7a4d32cbf94cf7ca7f5", "5a86b82f49217b1ca87bfde2"),
    (46, 24): ("ae5a712aed7edc0289d7530f", "d6579d9271c82d57bcd21df5"),
    (47, 5): ("0651356028cf0e7b6a1aa56b", "2deabdad53fb27275eae2dad", "6f2134fc617f845cc090c162"),
    (72, 20): ("f5e7e4d2fb10b8dc5c3b8a92", "bb782cf40d9c698343a1e266", "7b59b1d89c9d20514802d15f"),
    (73, 18): ("66660ed2a8fd5b8da325e982", "52b868396d1c69dcd14c5e8b", "c5b11a5ef2209906154a5a3a"),
    (74, 55): ("a9542ae7b2fd3a26f2396a34", "d850c01ef280c88aba39c54d"),
}


def _fingerprint(text):
    normalized = normalize("NFC", " ".join(text.split()))
    return sha256(normalized.encode("utf-8")).hexdigest()[:24]


def _locate_discussion(units, ayah, paragraphs):
    matches = []
    for unit in units:
        if unit.get("kind", "passage") != "passage" or not unit["from"] <= ayah <= unit["to"]:
            continue
        text = unit["text"]
        found = {}
        for line in re.finditer(r"[^\r\n]+", text):
            digest = _fingerprint(line.group())
            if digest in paragraphs:
                found.setdefault(digest, []).append(line.span())
        if all(len(found.get(p, ())) == 1 for p in paragraphs):
            positions = [found[p][0] for p in paragraphs]
            if positions == sorted(positions):
                matches.append((unit, positions))
    return matches[0] if len(matches) == 1 else None


def annotate_ashur_targets(corpus, notes):
    """Fill still-unlinked notes and mark exact discussion paragraphs in UTF-16."""
    for (surah, ayah), (comparison, *paragraphs) in REVIEWED_DISCUSSIONS.items():
        eligible = []
        for book in ("muyassar", "mukhtasar"):
            for note in notes.get((book, surah), ()):
                if note["ayah"] != ayah or note.get("targetUnit"):
                    continue
                words = "\n".join(w["qaloun"] + "\t" + w["hafs"] for w in note["spans"])
                if _fingerprint(words) == comparison:
                    eligible.append(note)
        if not eligible:
            continue
        located = _locate_discussion(corpus["ashur"]["chapters"].get(surah, ()), ayah, paragraphs)
        if located is None:
            continue
        unit, positions = located
        for note in eligible:
            note.update(targetBook="ashur", targetUnit=unit["id"])
        highlights = unit.setdefault("highlights", [])
        for start, end in positions:
            mark = {"ayah": ayah, "start": len(unit["text"][:start].encode("utf-16-le")) // 2,
                    "end": len(unit["text"][:end].encode("utf-16-le")) // 2}
            if mark not in highlights:
                highlights.append(mark)
