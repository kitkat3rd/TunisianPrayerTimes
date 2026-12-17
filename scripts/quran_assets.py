#!/usr/bin/env python3
"""Builds, publishes and stages the Quran media packs.

The recitations and the mushaf's pages never go into git or the base app. They are
grouped into packs, which the quran-cdn Worker serves from R2. Google Play also serves the
mushaf's pages, the five tafsir works and the first ten reciters' packs through Play Asset
Delivery to Play installs; later reciters come from the Worker on every install. The mushaf's pages are the vector
book, and only it: the print drawn in vectors, with the verses' places on its pages, the Quran's 603 pages alone, no
appendix (--vector, the folder holding quran/vector).

    convert  re-encode recordings as 64 kbps mono MP3 at a constant bitrate (needs ffmpeg).
    layout   (once, or whenever the media changes) hash the media, group surahs into
             packs, build one deterministic zip per pack and write the committed layout:
             android-app/quran-assets/manifest.tsv, the app asset quran/packs.json and one
             android-app/quran-packs/<pack>/build.gradle.kts per Play pack.
    vector-pack  (whenever the vector book changes) build the vector book's pack alone and keep
             every other pack as it is.
    publish  send missing archives to the configured Cloudflare account. General publication
             uses CLOUDFLARE_ACCOUNT_ID and CLOUDFLARE_API_TOKEN with R2 object write access.
             With --tafsir-only, the same account can use a bucket-scoped R2_ACCESS_KEY_ID and
             R2_SECRET_ACCESS_KEY. Each selected archive is verified through the public Worker.
    stage    put every Play pack's files in android-app/quran-packs/<pack>/src/main/assets so
             bundleRelease can package them; downloads from the CDN unless --from-dir.
    check    confirm local folders hold exactly the bytes the layout describes.
    fetch-origin  download the recordings the recitations were converted from.
    stops    (whenever timings or recordings change) write into each reciter's timings.json where
             every verse can stop without the next one being heard (needs ffmpeg).

Only the standard library is used, so this runs the same way on Windows, macOS and CI;
convert and stops also need ffmpeg.
"""
from __future__ import annotations

import argparse
import concurrent.futures
import datetime
import hashlib
import hmac
import http.client
import json
import math
import operator
import os
import re
import shutil
import socket
import subprocess
import time
import sys
import tempfile
import urllib.error
import urllib.request
import zipfile
from array import array
from dataclasses import dataclass
from pathlib import Path, PurePosixPath

REPO = Path(__file__).resolve().parent.parent
ANDROID = REPO / 'android-app'
BASE_ASSETS = ANDROID / 'app' / 'src' / 'main' / 'assets'
TIMINGS_DIR = BASE_ASSETS / 'quran' / 'audio'
PAGES_JSON = BASE_ASSETS / 'quran' / 'pages' / 'pages.json'
LAYOUT_JSON = BASE_ASSETS / 'quran' / 'packs.json'
MANIFEST = ANDROID / 'quran-assets' / 'manifest.tsv'
BUILD = ANDROID / 'quran-assets' / 'build'
PACKS_ROOT = ANDROID / 'quran-packs'
CLOUDFLARE_API = 'https://api.cloudflare.com/client/v4'
# The R2 API takes uploads of up to 300 MiB in one request.
MAX_UPLOAD_BYTES = 300 * 1024 * 1024
DEFAULT_CACHE = Path.home() / '.cache' / 'quran-assets'

MB = 1_000_000
# Packs of reciters only the Worker serves: small, so starting a surah downloads little.
TARGET_PACK_BYTES = 30 * MB
# Play asks for consent before downloading more than 200 MB over mobile data.
MAX_PACK_BYTES = 200 * MB
# A bundle holds at most 100 packs: the mushaf pages, one per tafsir work and 9 per Play reciter
# for the first 10 reciters. Later reciters come from the Worker on Play installs too.
MAX_PLAY_PACKS = 100
PLAY_RECITERS = 10
PLAY_PACKS_PER_RECITER = 9
PLAY, CDN = 'play', 'cdn'
# Half the size of mp3quran's 128 kbps stereo files with no audible loss on these old tape
# recordings, and constant: Android seeks to a verse exactly only in constant-bitrate MP3. One
# bitrate for every reciter: at lower ones the encoder's header frame can't keep the audio's
# bitrate, and Android's MediaPlayer then times and seeks the whole file at the wrong rate.
AUDIO_KBPS = 64
PACK_NAME = re.compile(r'[a-z][a-z0-9_]*')
VECTOR_PACK = 'quran_vector'
# The reader's pages before the vector book: the page scans, then the mushaf set in the print's own type. A layout
# that still holds one gives it up to the vector book (vector-pack).
RETIRED_PAGE_KINDS = ('pages', 'book')
TAFSIR_BOOKS = ('muyassar', 'mukhtasar', 'gharib', 'juzayy', 'ashur')
TAFSIR_PREFIX = 'quran_tafsir_'
# Deflated in the zips: the verses' places (highlights.bin), the book's margin (margins.bin), the headings and the tafsir
# databases. Recordings are compressed already and stay stored, and so do the vector book's drawings (.mv3s, .mvp3:
# range-coded). (12 Dec 2026, S33: .bin added; places 190,719 -> about 137 KB, margin 390,767 -> about 288 KB.)
COMPRESSED = ('.json', '.db', '.bin')
ARCHIVE_PREFIX = 'v1/packs/'
DOWNLOAD_TRIES = 5
# Where each reciter's recordings were originally published, for provenance and fetch-origin.
ORIGINS = {'hosary': 'https://cdn.mp3quran.net/audio/mahmoud-husary/r5/{name}'}
GENERATED_BUILD_FILE = (
    '// Generated by scripts/quran_assets.py layout: one Play Asset Delivery pack.\n'
    'plugins { id("tunisianprayertimes.quran-asset-pack") }\n'
)
# Every zip entry gets the same timestamp and mode so equal files give equal archives.
ZIP_EPOCH = (1980, 1, 1, 0, 0, 0)
# Cloudflare answers 403 to urllib's default "Python-urllib/3.x" user agent.
USER_AGENT = 'TunisianPrayerTimes-quran-assets/1 (+https://github.com/bsafwen/TunisianPrayerTimes)'

# A verse recited alone (repeated, followed by a silence to say it again, or ended by the sleep timer)
# must stop before the next verse is heard. Its endMs is where the next verse starts, often less than
# 0.1 s before that verse's first sound: the player checks its position only now and then, and the
# audio already queued in the phone, or in Bluetooth headphones, plays on after it stops. `stops`
# writes a stopMs inside the pause between the two verses, measured on the recording itself.
STOP_SAMPLE_RATE = 16000  # keeps the hiss of the fricatives some verses start with
STOP_FRAME_MS = 10
# Rumble under the voice's lowest notes, e.g. from the recording room, is not sound of the recitation.
STOP_HIGHPASS_HZ = 60
# Zero samples, e.g. at a file's trimmed edges, say nothing about the noise of the recording.
DIGITAL_SILENCE_DB = -90.0
# A frame is silent below the recording's noise floor plus half the way to its speech level,
# and never less than 6 or more than 12 dB above the floor.
QUIET_OVER_FLOOR_DB = (6.0, 12.0)
# A click or a lip noise this short, with this much silence on each side, does not end a pause. A
# verse's last sound fading in and out around the threshold has shorter silences between: still sound.
STOP_BLIP_MS = 50
STOP_BLIP_QUIET_MS = 50
# A silence this short between two sounds, e.g. a flicker as a sound starts or fades, is sound.
STOP_FLICKER_MS = 20
# Shorter silences are dips within joined words, not a pause between verses.
MIN_PAUSE_MS = 150
# How far a boundary may lie inside the next verse's first sound: aligners sometimes start a verse late.
# As far the other way, the verse's own last sound may run past it, before a pause at least this long:
# a shorter silence there may be the closure of a consonant in the next verse's first word.
LATE_BOUNDARY_MS = 300
EARLY_END_PAUSE_MS = 300
# Farther, after a pause this long, which only ends verses: a timing source that started the next verse late.
CLEAN_PAUSE_MS = 500
VERY_LATE_BOUNDARY_MS = 600
# A verse start this far inside a sound that follows such a pause and runs on into the verse cuts its first word.
LATE_START_MS = 100
# Least time from a stop to the next verse's first sound. On a phone's speaker, about 50 ms more of
# the recording is heard after the stop point (Pixel 6, 2026-10-26): its mixer runs 60 ms ahead of
# what is heard. The verse's own fading sound and its joining vowel give way to it.
STOP_MIN_LEAD_MS = 120
# Time wanted from a stop to the next verse's first sound, 200 ms of it at 1.5x speed, for Bluetooth
# headphones. A long pause is cut in its middle, which keeps some of the reciter's silence before the
# repetition starts.
STOP_LEAD_MS = 300
# The verse's own sound has died away this long before its stop, in a pause too short for the lead.
STOP_TAIL_MS = 60
# Pauses are looked for this far on either side of a boundary.
PAUSE_SEARCH_MS = 4000


class LayoutError(Exception):
    pass


@dataclass(frozen=True)
class Asset:
    pack: str
    path: str  # asset path inside the pack, e.g. quran/audio/hosary/001.mp3
    bytes: int
    sha256: str
    origin: str = '-'
    delivery: str = PLAY


def sha256_of(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda: stream.read(1 << 20), b''):
            digest.update(block)
    return digest.hexdigest()


def group_surahs(sizes: list[int], target: int = TARGET_PACK_BYTES, limit: int = MAX_PACK_BYTES) -> list[list[int]]:
    """Consecutive surah numbers per pack, starting a new pack once [target] would be exceeded."""
    packs: list[list[int]] = []
    current: list[int] = []
    total = 0
    for number, size in enumerate(sizes, start=1):
        if size >= limit:
            raise LayoutError(f'Surah {number} alone is {size / MB:.0f} MB, over the {limit / MB:.0f} MB pack limit')
        if current and total + size > target:
            packs.append(current)
            current, total = [], 0
        current.append(number)
        total += size
    if current:
        packs.append(current)
    return packs


def split_surahs(sizes: list[int], count: int, limit: int = MAX_PACK_BYTES) -> list[list[int]]:
    """At most [count] packs of consecutive surahs, as even as can be: the largest is as small as possible."""
    low, high = max(sizes), sum(sizes)
    while low < high:
        middle = (low + high) // 2
        if len(group_surahs(sizes, middle, limit)) <= count:
            high = middle
        else:
            low = middle + 1
    return group_surahs(sizes, low, limit)


def assign_deliveries(reciters: list[str], previous: dict[str, str]) -> dict[str, str]:
    """Google Play for the first PLAY_RECITERS reciters laid out, the Worker for the rest.

    Reciters new to this layout fill the free Play places in [reciters] order (their folder names).

    A reciter keeps what an earlier layout gave it: moving one would rename its packs and make
    everyone who downloaded it download it again.
    """
    kept = {reciter: previous[reciter] for reciter in reciters if reciter in previous}
    free = PLAY_RECITERS - list(kept.values()).count(PLAY)
    deliveries = {}
    for reciter in reciters:
        if reciter in kept:
            deliveries[reciter] = kept[reciter]
        elif free > 0:
            deliveries[reciter] = PLAY
            free -= 1
        else:
            deliveries[reciter] = CDN
    return deliveries


# Layer III bitrates by header index: MPEG-1, then MPEG-2 and 2.5 (the low sample rates of 8 to 24 kHz).
MPEG1_LAYER3_KBPS = (0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320)
MPEG2_LAYER3_KBPS = (0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160)


def mp3_format(path: Path) -> tuple[int, bool, bool] | None:
    """(kbps, mono, constant bitrate) from an MPEG Layer III file's first frame; None for anything else."""
    with path.open('rb') as stream:
        tag = stream.read(10)
        if len(tag) == 10 and tag[:3] == b'ID3':
            size = (tag[6] & 0x7f) << 21 | (tag[7] & 0x7f) << 14 | (tag[8] & 0x7f) << 7 | tag[9] & 0x7f
            stream.seek(10 + size + (10 if tag[5] & 0x10 else 0))
        else:
            stream.seek(0)
        data = stream.read(8192)
    for i in range(len(data) - 3):
        # Frame sync, then a known MPEG version, Layer III, a valid bitrate and sample rate.
        if data[i] != 0xFF or data[i + 1] & 0xE0 != 0xE0:
            continue
        version, layer = (data[i + 1] >> 3) & 3, (data[i + 1] >> 1) & 3
        bitrate, rate = data[i + 2] >> 4, (data[i + 2] >> 2) & 3
        if version == 1 or layer != 1 or not 0 < bitrate < 15 or rate == 3:
            continue
        # Encoders announce a variable bitrate in a Xing or VBRI header inside the first frame.
        first_frame = data[i:i + 200]
        table = MPEG1_LAYER3_KBPS if version == 3 else MPEG2_LAYER3_KBPS
        return table[bitrate], data[i + 3] >> 6 == 3, b'Xing' not in first_frame and b'VBRI' not in first_frame
    return None


def has_seek_header(path: Path) -> bool:
    """Whether the first frame is a Xing, Info or VBRI header rather than audio.

    Android's MediaPlayer seeks by the header's table, which places a position only to the
    nearest 1/256 of the file: tens of seconds off in a long surah. Without it, it seeks a
    constant-bitrate file exactly.
    """
    data = path.read_bytes()[:16384]
    start = 10 + ((data[6] & 0x7f) << 21 | (data[7] & 0x7f) << 14 | (data[8] & 0x7f) << 7 | data[9] & 0x7f)         if data[:3] == b'ID3' else 0
    return any(tag in data[start:start + 400] for tag in (b'Xing', b'Info', b'VBRI'))


def is_recitation_format(path: Path) -> bool:
    return mp3_format(path) == (AUDIO_KBPS, True, True) and not has_seek_header(path)


def check_recitation_format(path: Path) -> None:
    if is_recitation_format(path):
        return
    found = mp3_format(path)
    if found == (AUDIO_KBPS, True, True):
        described = f'{AUDIO_KBPS} kbps mono with a Xing/Info header, by which Android seeks to the nearest 1/256 of the file'
    elif found is None:
        described = 'not an MPEG Layer III file'
    else:
        described = f"{found[0]} kbps {'mono' if found[1] else 'stereo'}{'' if found[2] else ' at a variable bitrate'}"
    raise LayoutError(f'{path} is {described}; recitations are {AUDIO_KBPS} kbps mono at a constant bitrate, '
                      f'with no Xing/Info header. Convert them first: quran_assets.py convert --from-dir <originals> --to <folder>')


def safe_member(name: str) -> str:
    """Rejects archive member names that could escape the extraction folder."""
    path = PurePosixPath(name)
    if not name or name.startswith('/') or '\\' in name or path.is_absolute() or '..' in path.parts or ':' in name:
        raise LayoutError(f'Unsafe archive entry: {name!r}')
    return str(path)


try:
    # libdeflate's bindings (pip install deflate): its level 12 deflates the book's fonts about 4% smaller than zlib,
    # and any inflater reads it. Without them, entries are deflated by zlib as before.
    import deflate as libdeflate
except ImportError:
    libdeflate = None


class LibDeflateEntry:
    """A zip entry's compressor: the whole file deflated at once by libdeflate at level 12 (a raw deflate stream, as
    zip wants it)."""
    def __init__(self):
        self.parts = []

    def compress(self, data):
        self.parts.append(bytes(data))
        return b''

    def flush(self):
        return libdeflate.deflate_compress(b''.join(self.parts), 12)


def build_archive(files: list[tuple[str, Path]], out: Path) -> str:
    """Writes a zip with sorted entries and fixed metadata, stored (uncompressed) but for the COMPRESSED kinds (by
    libdeflate where its bindings are installed); returns its sha256."""
    out.parent.mkdir(parents=True, exist_ok=True)
    temporary = out.with_suffix(out.suffix + '.tmp')
    with zipfile.ZipFile(temporary, 'w', compression=zipfile.ZIP_STORED, allowZip64=True) as archive:
        for name, source in sorted(files):
            info = zipfile.ZipInfo(safe_member(name), date_time=ZIP_EPOCH)
            info.compress_type = zipfile.ZIP_DEFLATED if PurePosixPath(name).suffix in COMPRESSED else zipfile.ZIP_STORED
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            info.file_size = source.stat().st_size
            with source.open('rb') as src, archive.open(info, 'w') as dst:
                if libdeflate is not None and info.compress_type == zipfile.ZIP_DEFLATED:
                    dst._compressor = LibDeflateEntry()     # zipfile still computes the CRC and the sizes itself
                shutil.copyfileobj(src, dst, 1 << 20)
    temporary.replace(out)
    return sha256_of(out)


def extract_archive(archive: Path, destination: Path, expected: dict[str, int]) -> None:
    """Extracts exactly the [expected] files (path -> size) into [destination], replacing it."""
    staging = destination.with_name(destination.name + '.tmp')
    if staging.exists():
        shutil.rmtree(staging)
    staging.mkdir(parents=True)
    with zipfile.ZipFile(archive) as zipped:
        names = [safe_member(info.filename) for info in zipped.infolist()]
        if sorted(names) != sorted(expected):
            raise LayoutError(f'{archive.name} does not hold the files the layout lists')
        for info in zipped.infolist():
            if info.file_size != expected[info.filename]:
                raise LayoutError(f'{info.filename} in {archive.name} has the wrong size')
            target = staging / info.filename
            target.parent.mkdir(parents=True, exist_ok=True)
            with zipped.open(info) as src, target.open('wb') as dst:
                shutil.copyfileobj(src, dst, 1 << 20)
    if destination.exists():
        shutil.rmtree(destination)
    staging.replace(destination)


# ── Committed layout ──────────────────────────────────────────────────────────

def read_manifest(path: Path | None = None) -> list[Asset]:
    path = path or MANIFEST
    if not path.exists():
        raise LayoutError(f'{path.relative_to(REPO)} is missing; run layout first')
    rows = []
    for line in path.read_text(encoding='utf-8').splitlines():
        if not line or line.startswith('#') or line.startswith('pack\t'):
            continue
        pack, asset_path, size, digest, origin, *delivery = line.split('\t')
        rows.append(Asset(pack, asset_path, int(size), digest, origin, *delivery))
    return rows


def replace_text(path: Path, text: str) -> None:
    """Readers see either complete version of the generated metadata."""
    out = tempfile.NamedTemporaryFile(mode='w', encoding='utf-8', dir=path.parent, delete=False)
    temporary = Path(out.name)
    try:
        with out:
            out.write(text)
        if path.exists():
            shutil.copymode(path, temporary)
        temporary.replace(path)
    finally:
        temporary.unlink(missing_ok=True)


def write_layout(layout: dict) -> None:
    replace_text(LAYOUT_JSON, json.dumps(layout, ensure_ascii=False, indent=1) + '\n')


def write_manifest(assets: list[Asset], path: Path | None = None) -> None:
    path = path or MANIFEST
    path.parent.mkdir(parents=True, exist_ok=True)
    # origin: the recording a recitation was converted from. delivery: play packs are also
    # Play Asset Delivery modules; cdn packs come from the quran-cdn Worker alone.
    lines = ['# Quran media packs. Generated by scripts/quran_assets.py layout; do not edit by hand.',
             'pack\tpath\tbytes\tsha256\torigin\tdelivery']
    lines += [f'{a.pack}\t{a.path}\t{a.bytes}\t{a.sha256}\t{a.origin}\t{a.delivery}' for a in assets]
    replace_text(path, '\n'.join(lines) + '\n')


def read_layout(path: Path | None = None) -> dict:
    path = path or LAYOUT_JSON
    if not path.exists():
        raise LayoutError(f'{path.relative_to(REPO)} is missing; run layout first')
    return json.loads(path.read_text(encoding='utf-8'))


def archive_url(layout: dict, pack: dict) -> str:
    return layout['cdn'].rstrip('/') + '/' + pack['archive']['key']


def delivery_of(pack: dict) -> str:
    return pack.get('delivery', PLAY)


def previous_deliveries() -> dict[str, str]:
    """Each reciter's delivery in the layout being replaced; empty for the first layout."""
    if not LAYOUT_JSON.exists():
        return {}
    return {pack['reciterId']: delivery_of(pack) for pack in read_layout()['packs'] if pack['kind'] == 'audio'}


def recitations() -> list[dict]:
    """Each reciter's timings.json: reciterId and the asset path of every surah."""
    found = []
    for timings in sorted(TIMINGS_DIR.glob('*/timings.json')):
        data = json.loads(timings.read_text(encoding='utf-8'))
        paths = [surah['assetPath'] for surah in sorted(data['surahs'], key=lambda s: s['number'])]
        if len(paths) != 114:
            raise LayoutError(f'{timings} lists {len(paths)} surahs, not 114')
        found.append({'reciterId': data['reciterId'], 'folder': timings.parent.name, 'paths': paths})
    if not found:
        raise LayoutError(f'No timings.json under {TIMINGS_DIR.relative_to(REPO)}; commit it first')
    return found


def page_count() -> int:
    """How many pages the reader shows (pages.json): the vector book must draw each of them."""
    if not PAGES_JSON.exists():
        raise LayoutError(f'{PAGES_JSON.relative_to(REPO)} is missing; commit it first')
    numbers = sorted(page['n'] for page in json.loads(PAGES_JSON.read_text(encoding='utf-8'))['pages'])
    if numbers != list(range(1, len(numbers) + 1)):
        raise LayoutError(f'{PAGES_JSON.relative_to(REPO)} must number its pages from 1 with no gap')
    return len(numbers)


def tafsir_pins() -> dict[str, str]:
    """Exact database hashes approved for distribution by this release."""
    stage = REPO / 'scripts/quran-data/tafsir-stage.json'
    if not stage.exists():
        return {}
    data = json.loads(stage.read_text(encoding='utf-8'))
    books = data['books']
    if data['version'] != 1 or len(set(books)) != len(books) or not set(books).issubset(TAFSIR_BOOKS):
        raise LayoutError('Invalid tafsir release catalog')
    pins = {}
    for book in TAFSIR_BOOKS:
        if book in books:
            pin = data['files'].get(f'downloads/quran/tafsir/{book}.db')
            if not isinstance(pin, str) or not re.fullmatch('[0-9a-f]{64}', pin):
                raise LayoutError(f'Missing download approval for {book} in tafsir-stage.json')
            pins[book] = pin
    return pins


def tafsir_asset(pack: dict, pins: dict[str, str]) -> Asset:
    """Validate the public descriptor before using its archive key or member path."""
    name = pack['name']
    book = name.removeprefix(TAFSIR_PREFIX)
    path = f'quran/tafsir/{book}.db'
    pin = pins.get(book)
    archive = pack['archive']
    digest = archive['sha256']
    if (not pin or name != TAFSIR_PREFIX + book or pack['kind'] != 'tafsir'
            or pack['files'] != [{'path': path, 'bytes': pack['bytes'], 'sha256': pin}]
            or not isinstance(digest, str) or not re.fullmatch('[0-9a-f]{64}', digest)
            or archive['key'] != f'{ARCHIVE_PREFIX}{name}-{digest[:12]}.zip'
            or pack['bytes'] <= 0 or archive['bytes'] <= 0):
        raise LayoutError(f'{name} does not match the approved database and its archive key')
    return Asset(name, path, pack['bytes'], pin, '-', delivery_of(pack))


def validate_tafsir_archive(pack: dict, archive: Path, pins: dict[str, str]) -> None:
    asset = tafsir_asset(pack, pins)
    if (not archive.is_file() or archive.stat().st_size != pack['archive']['bytes']
            or sha256_of(archive) != pack['archive']['sha256']):
        raise LayoutError(f'Archive missing or changed for {asset.pack}')
    try:
        with zipfile.ZipFile(archive) as zipped:
            if zipped.namelist() != [asset.path] or zipped.getinfo(asset.path).file_size != asset.bytes:
                raise LayoutError(f'Unexpected contents in {archive.name}')
            with zipped.open(asset.path) as source:
                digest = hashlib.sha256()
                for chunk in iter(lambda: source.read(1 << 20), b''):
                    digest.update(chunk)
            if digest.hexdigest() != asset.sha256:
                raise LayoutError(f'The archived database for {asset.pack} differs from its approval')
    except zipfile.BadZipFile as e:
        raise LayoutError(f'Invalid archive {archive.name}: {e}') from e


def tafsir_archives(previous: dict | None, databases: Path | None, cdn: str) -> tuple[list[dict], list[Asset]]:
    """Reuse unchanged approved packs when rebuilding audio; build new book archives offline."""
    pins = tafsir_pins()
    if databases is not None and not pins:
        raise LayoutError('No tafsir books approved in tafsir-stage.json')
    if databases is not None and databases.is_file():
        if set(pins) != {databases.stem} or databases.suffix != '.db':
            raise LayoutError('Supply the directory containing all the approved tafsir databases')
        databases = databases.parent
    old_packs = {p['name']: p for p in (previous or {}).get('packs', []) if p['kind'] == 'tafsir'}
    same_cdn = previous is not None and previous['cdn'].rstrip('/') == cdn.rstrip('/')
    packs, assets = [], []
    for book, pin in pins.items():
        name = TAFSIR_PREFIX + book
        member = f'quran/tafsir/{book}.db'
        source = databases / (book + '.db') if databases is not None else None
        if source is not None and (not source.is_file() or sha256_of(source) != pin):
            raise LayoutError(f'{book}.db is missing or differs from its approved SHA-256')
        old = old_packs.get(name)
        if old and len(old['files']) == 1 and old['files'][0].get('sha256') == pin:
            tafsir_asset(old, pins)
            filename = PurePosixPath(old['archive']['key']).name
            archive = BUILD / filename
            cached = DEFAULT_CACHE / filename
            if source is not None and not archive.is_file() and cached.is_file():
                validate_tafsir_archive(old, cached, pins)
                BUILD.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(cached, archive)
            if source is None or archive.is_file():
                if archive.is_file():
                    validate_tafsir_archive(old, archive, pins)
                pack = dict(old, delivery=PLAY, cdnPublished=same_cdn and old.get('cdnPublished', False))
                packs.append(pack)
                assets.append(tafsir_asset(pack, pins))
                continue
        if source is None:
            raise LayoutError(f'The approved edition of {book} needs --tafsir-dir with its databases')
        size = source.stat().st_size
        BUILD.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=BUILD, prefix='tafsir-') as scratch:
            tmp = Path(scratch) / (name + '.zip')
            digest = build_archive([(member, source)], tmp)
            # Recompressing the same approved database with a different zlib can change the ZIP.
            # An already published key stays canonical across delivery changes.
            if (old and old.get('cdnPublished') and old['files'][0].get('sha256') == pin
                    and old['archive']['sha256'] != digest):
                raise LayoutError(f"Restore the previously published {old['archive']['key']} to {BUILD} or {DEFAULT_CACHE}")
            filename = f'{name}-{digest[:12]}.zip'
            descriptor = dict(key=ARCHIVE_PREFIX + filename, bytes=tmp.stat().st_size, sha256=digest)
            published = bool(same_cdn and old and old['archive'] == descriptor and old.get('cdnPublished', False))
            pack = dict(name=name, kind='tafsir', delivery=PLAY, cdnPublished=published, bytes=size,
                        files=[dict(path=member, bytes=size, sha256=pin)], archive=descriptor)
            validate_tafsir_archive(pack, tmp, pins)
            target = BUILD / filename
            if target.is_file():
                validate_tafsir_archive(pack, target, pins)
            else:
                tmp.replace(target)
        packs.append(pack)
        assets.append(tafsir_asset(pack, pins))
    return packs, assets


def vector_files(folder: Path) -> list[tuple[str, Path]]:
    """The vector book in folder/quran/vector, as the app reads it (VECTOR_BOOK_APP_PLAN_2026-12-03.md): shared.mv3s,
    the drawings every page shares; highlights.bin and headings.json, the verses' and surahs' places on its pages
    (vector_mvp3 places; highlights.bin is its highlights.json in MQP1, written by S33's places_bin); and
    pages/page_NNN.mvp3, one a page, from page 1 with no gap, one for each page of pages.json. Returns (asset path,
    file) for each."""
    root = folder / 'quran' / 'vector'
    files = []
    for name in ('shared.mv3s', 'highlights.bin', 'headings.json'):
        file = root / name
        if not file.is_file():
            raise LayoutError(f'{file} is missing: --vector takes the folder holding quran/vector')
        files.append((f'quran/vector/{name}', file))
    # The outer margin (each eighth's stack, the sajda signs, the reading notes; the app's QuranMargins), where the book
    # has it: a book without it is drawn without its margin.
    margins = root / 'margins.bin'
    if margins.is_file():
        files.append(('quran/vector/margins.bin', margins))
    pages = sorted((root / 'pages').glob('page_*.mvp3'))
    numbers = [int(page.stem.split('_')[1]) for page in pages]
    if not numbers or numbers != list(range(1, len(numbers) + 1)):
        raise LayoutError("The vector book's pages must run from pages/page_001.mvp3 with no gap")
    # The app reads the places whole, or not at all: every page once, and one heading a surah. highlights.bin's head
    # (MQP1, version 1, its page count) is checked here; places_bin checks the rest against the JSON when it writes it.
    places = (root / 'highlights.bin').read_bytes()[:7]
    if places[:5] != b'MQP1\x01' or int.from_bytes(places[5:7], 'little') != len(numbers):
        raise LayoutError("The vector book's highlights.bin must be MQP1 version 1 and place the verses of each of its pages")
    headings = json.loads((root / 'headings.json').read_text(encoding='utf-8'))['headings']
    if sorted(heading['surah'] for heading in headings) != list(range(1, 115)):
        raise LayoutError("The vector book's headings.json must place each surah's heading, once")
    count = page_count()
    if len(numbers) != count:
        raise LayoutError(f'The vector book draws {len(numbers)} pages; pages.json has {count}')
    files += [(f'quran/vector/pages/{page.name}', page) for page in pages]
    return files


class LocalFiles:
    """Finds media by file name in folders and zip files (zips are extracted to a temp folder).

    Reciters share file names (001.mp3 …): when several files have the name, the one in a folder
    named like the asset's (quran/audio/hosary/001.mp3 → …/hosary/001.mp3) is used.
    """

    def __init__(self, sources: list[Path]):
        self.by_name: dict[str, list[Path]] = {}
        self.temp = tempfile.TemporaryDirectory(prefix='quran-assets-')
        for source in sources:
            if source.is_file() and source.suffix.lower() == '.zip':
                folder = Path(self.temp.name) / source.stem
                with zipfile.ZipFile(source) as zipped:
                    for info in zipped.infolist():
                        if info.is_dir():
                            continue
                        target = folder / safe_member(info.filename)
                        target.parent.mkdir(parents=True, exist_ok=True)
                        with zipped.open(info) as src, target.open('wb') as dst:
                            shutil.copyfileobj(src, dst, 1 << 20)
                source = folder
            if not source.is_dir():
                raise LayoutError(f'{source} is neither a folder nor a zip file')
            for file in source.rglob('*'):
                if file.is_file():
                    found = self.by_name.setdefault(file.name, [])
                    if all(file.resolve() != known.resolve() for known in found):
                        found.append(file)

    def find(self, asset_path: str) -> Path:
        path = PurePosixPath(asset_path)
        candidates = self.by_name.get(path.name, [])
        if not candidates:
            raise LayoutError(f'No local file named {path.name} (for {asset_path})')
        if len(candidates) == 1:
            return candidates[0]
        in_folder = [c for c in candidates if c.parent.name == path.parent.name]
        if len(in_folder) != 1:
            raise LayoutError(f'{len(candidates)} local files are named {path.name}: put each reciter\'s files '
                              f'in a folder named after it ({path.parent.name}/ for {asset_path})')
        return in_folder[0]

    def close(self) -> None:
        self.temp.cleanup()


# ── Commands ──────────────────────────────────────────────────────────────────

def command_layout(args: argparse.Namespace) -> None:
    files = LocalFiles([Path(p) for p in args.from_dir])
    try:
        assets: list[Asset] = []
        packs: list[dict] = []
        sources: dict[str, Path] = {}

        def add_pack(name: str, kind: str, paths: list[str], extra: dict, origin_of, known: dict | None = None) -> None:
            entries = []
            for asset_path in paths:
                source = (known or {}).get(asset_path) or files.find(asset_path)
                sources[asset_path] = source
                size = source.stat().st_size
                assets.append(Asset(name, asset_path, size, sha256_of(source), origin_of(asset_path), extra['delivery']))
                entries.append({'path': asset_path, 'bytes': size})
            packs.append({'name': name, 'kind': kind, **extra, 'bytes': sum(e['bytes'] for e in entries), 'files': entries})

        previous = read_layout() if LAYOUT_JSON.exists() else None
        if not args.vector:
            raise LayoutError('Give --vector, the folder holding quran/vector: the vector book is the reader\'s pages')
        # The reader's pages: the vector book alone.
        vector = vector_files(Path(args.vector))
        add_pack(VECTOR_PACK, 'vector', [path for path, _ in vector], {'delivery': PLAY}, lambda _: '-', dict(vector))
        books, book_assets = tafsir_archives(previous, args.tafsir_dir, args.cdn)
        found = recitations()
        deliveries = assign_deliveries([r['reciterId'] for r in found], previous_deliveries())
        for recitation in found:
            folder = recitation['folder']
            if not PACK_NAME.fullmatch(folder):
                raise LayoutError(f'Reciter folder {folder!r} must be lowercase letters, digits and underscores')
            delivery = deliveries[recitation['reciterId']]
            pattern = ORIGINS.get(folder)
            recordings = [files.find(p) for p in recitation['paths']]
            for recording in recordings:
                check_recitation_format(recording)
            sizes = [recording.stat().st_size for recording in recordings]
            if delivery == PLAY:
                groups = split_surahs(sizes, PLAY_PACKS_PER_RECITER)
            else:
                groups = group_surahs(sizes, int(args.target_mb * MB))
            for index, surahs in enumerate(groups, start=1):
                add_pack(f'quran_{folder}_{index:02d}', 'audio',
                         [recitation['paths'][n - 1] for n in surahs],
                         {'delivery': delivery, 'reciterId': recitation['reciterId'], 'surahs': [surahs[0], surahs[-1]]},
                         lambda p: pattern.format(name=PurePosixPath(p).name) if pattern else '-')
            print(f"  {recitation['reciterId']}: {'Google Play and the Worker' if delivery == PLAY else 'the Worker only'}, "
                  f"{len(groups)} pack{'' if len(groups) == 1 else 's'}, {sum(sizes) / MB:.0f} MB")
        play_packs = play_pack_names(packs + books)

        BUILD.mkdir(parents=True, exist_ok=True)
        # A pack whose files have not changed keeps the archive the CDN already serves (a deflated zip need not come
        # out byte for byte the same from another zlib).
        old_packs = {pack['name']: pack for pack in previous['packs']} if previous else {}
        old_hashes = {(a.pack, a.path): a.sha256 for a in read_manifest()} if previous and MANIFEST.exists() else {}
        new_hashes = {(a.pack, a.path): a.sha256 for a in assets}
        for pack in packs:
            if pack['delivery'] == PLAY and pack['bytes'] >= MAX_PACK_BYTES:
                print(f"! {pack['name']} is {pack['bytes'] / MB:.0f} MB: Play asks before using mobile data", file=sys.stderr)
            old = old_packs.get(pack['name'])
            if old and old['files'] == pack['files'] and all(
                    old_hashes.get((pack['name'], f['path'])) == new_hashes[(pack['name'], f['path'])] for f in pack['files']):
                kept = BUILD / PurePosixPath(old['archive']['key']).name
                if not kept.is_file() and any(PurePosixPath(f['path']).suffix in COMPRESSED for f in pack['files']):
                    # Not built here: the copy stage keeps, or the one the CDN serves (a stored zip comes out the same
                    # anywhere; a deflated one only from the same zlib).
                    try:
                        shutil.copyfile(cached_archive(previous, old, DEFAULT_CACHE), kept)
                    except (LayoutError, OSError, urllib.error.URLError) as missing:
                        print(f"! {pack['name']}: the published archive could not be fetched ({missing}); building it again "
                              f"may give it a new key", file=sys.stderr)
                if kept.is_file() and kept.stat().st_size == old['archive']['bytes'] and sha256_of(kept) == old['archive']['sha256']:
                    pack['archive'] = old['archive']
                    print(f"  {pack['name']}: unchanged, {len(pack['files'])} files, {pack['bytes'] / MB:.1f} MB")
                    continue
            archive = BUILD / f"{pack['name']}.zip"
            digest = build_archive([(e['path'], sources[e['path']]) for e in pack['files']], archive)
            key = f"{ARCHIVE_PREFIX}{pack['name']}-{digest[:12]}.zip"
            final = BUILD / PurePosixPath(key).name
            archive.replace(final)
            pack['archive'] = {'key': key, 'bytes': final.stat().st_size, 'sha256': digest}
            print(f"  {pack['name']}: {len(pack['files'])} files, {pack['bytes'] / MB:.1f} MB")

        packs.extend(books)
        assets.extend(book_assets)
        layout = {'version': 1, 'cdn': args.cdn.rstrip('/') + '/', 'packs': packs}
        write_layout(layout)
        write_manifest(assets)
        write_pack_modules(play_packs)
        print(f'✓ {len(packs)} packs, {sum(a.bytes for a in assets) / MB:.0f} MB. Archives in {BUILD.relative_to(REPO)}')
    finally:
        files.close()


def command_tafsir_pack(args: argparse.Namespace) -> None:
    """Build only the approved tafsir archives and preserve every other media pack."""
    layout = read_layout()
    books, assets = tafsir_archives(layout, args.databases, layout['cdn'])
    old_names = {p['name'] for p in layout['packs'] if p['kind'] == 'tafsir'}
    other_packs = [p for p in layout['packs'] if p['kind'] != 'tafsir']
    if {p['name'] for p in other_packs} & {p['name'] for p in books}:
        raise LayoutError('A tafsir pack name is already registered to different media')
    layout['packs'] = other_packs + books
    play_pack_names(layout['packs'])
    pins = tafsir_pins()
    for pack in books:
        with zipfile.ZipFile(BUILD / PurePosixPath(pack['archive']['key']).name) as archive:
            asset = tafsir_asset(pack, pins)
            with archive.open(asset.path) as src:
                stage_tafsir_db(pack, asset, src)
        write_pack_module(pack['name'])
    other_assets = [a for a in read_manifest() if a.pack not in old_names]
    write_manifest(other_assets + assets)
    write_layout(layout)
    for name in old_names - {p['name'] for p in books}:
        remove_pack_registration(PACKS_ROOT / name)
    for pack in books:
        print(f"{pack['name']}: {pack['archive']['key']} ({pack['archive']['bytes']} bytes)")


def command_vector_pack(args: argparse.Namespace) -> None:
    """Build only the vector book's pack and keep every other pack as it is: no recordings or tafsir databases needed.
    The vector book takes the place of the reader's pages pack (the scans, or the book set in type, in an older
    layout); an unchanged book keeps its archive, and so its key on the CDN."""
    layout = read_layout()
    vector = vector_files(Path(args.vector))
    assets = [Asset(VECTOR_PACK, path, file.stat().st_size, sha256_of(file), '-', PLAY) for path, file in vector]
    entries = [{'path': asset.path, 'bytes': asset.bytes} for asset in assets]
    pack = {'name': VECTOR_PACK, 'kind': 'vector', 'delivery': PLAY, 'bytes': sum(e['bytes'] for e in entries),
            'files': entries}
    retired = {p['name'] for p in layout['packs'] if p['kind'] == 'vector' or p['kind'] in RETIRED_PAGE_KINDS}
    old = next((p for p in layout['packs'] if p['name'] == VECTOR_PACK and p['kind'] == 'vector'), None)
    old_hashes = {a.path: a.sha256 for a in read_manifest() if a.pack == VECTOR_PACK}
    if old and old['files'] == entries and all(old_hashes.get(a.path) == a.sha256 for a in assets):
        pack['archive'] = old['archive']
        print(f"  {VECTOR_PACK}: unchanged, {len(entries)} files, {pack['bytes'] / MB:.1f} MB")
    else:
        archive = BUILD / f'{VECTOR_PACK}.zip'
        digest = build_archive(vector, archive)
        key = f'{ARCHIVE_PREFIX}{VECTOR_PACK}-{digest[:12]}.zip'
        final = BUILD / PurePosixPath(key).name
        archive.replace(final)
        pack['archive'] = {'key': key, 'bytes': final.stat().st_size, 'sha256': digest}
        print(f"  {VECTOR_PACK}: {len(entries)} files, {pack['bytes'] / MB:.1f} MB, archive {key} "
              f"({pack['archive']['bytes'] / MB:.1f} MB): publish it before a build names it")
    # First, where layout puts the reader's pages.
    layout['packs'] = [pack] + [p for p in layout['packs'] if p['name'] not in retired]
    play_pack_names(layout['packs'])
    write_manifest(assets + [a for a in read_manifest() if a.pack not in retired])
    write_layout(layout)
    write_pack_module(VECTOR_PACK)
    for name in sorted(retired - {VECTOR_PACK}):
        remove_pack_registration(PACKS_ROOT / name)
        print(f'  {name}: gone from the layout; the vector book takes its place')


def remove_pack_registration(folder: Path) -> None:
    # Settings derives Play modules from the manifest. Leave staged data and
    # any custom files in place when retiring a generated module.
    script = folder / 'build.gradle.kts'
    if (folder.resolve().parent == PACKS_ROOT.resolve() and script.is_file()
            and script.read_text(encoding='utf-8') == GENERATED_BUILD_FILE):
        script.unlink()


def play_pack_names(packs: list[dict]) -> list[str]:
    names = [p['name'] for p in packs if delivery_of(p) == PLAY]
    if len(names) > MAX_PLAY_PACKS:
        raise LayoutError(f'{len(names)} Play packs exceed the {MAX_PLAY_PACKS}-pack limit of an app bundle')
    return names


def write_pack_module(name: str) -> None:
    module = PACKS_ROOT / name / 'build.gradle.kts'
    if not module.exists() or module.read_text(encoding='utf-8') != GENERATED_BUILD_FILE:
        module.parent.mkdir(parents=True, exist_ok=True)
        replace_text(module, GENERATED_BUILD_FILE)


def write_pack_modules(names: list[str]) -> None:
    PACKS_ROOT.mkdir(parents=True, exist_ok=True)
    for stale in PACKS_ROOT.iterdir():
        if stale.is_dir() and stale.name not in names:
            remove_pack_registration(stale)
    for name in names:
        write_pack_module(name)


def served_size(url: str) -> int | None:
    request = urllib.request.Request(url, method='HEAD', headers={'User-Agent': USER_AGENT})
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            return int(response.headers.get('Content-Length', '-1'))
    except urllib.error.HTTPError as error:
        if error.code == 404:
            return None
        raise


class NoPublishRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def tafsir_urlopen(request: urllib.request.Request, timeout: int):
    """Route both public verification and authenticated publication through the machine proxy."""
    if request.type != 'https':
        raise LayoutError('The tafsir distribution endpoint must use HTTPS')
    # Set the CONNECT tunnel explicitly: ProxyHandler alone honors the user's NO_PROXY exclusions.
    # urllib's preprocessing otherwise derives the HTTP Host header from the proxy after set_proxy.
    request.add_unredirected_header('Host', request.host)
    request.set_proxy('127.0.0.1:8888', 'http')
    request.add_header('User-Agent', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 '
                                     '(KHTML, like Gecko) Chrome/156.0.0.0 Safari/537.36')
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoPublishRedirect())
    return opener.open(request, timeout=timeout)


def tafsir_served(url: str, archive: dict) -> bool:
    """Return false only for a 404. A different object at an immutable key must never be overwritten."""
    request = urllib.request.Request(url, headers={'Cache-Control': 'no-cache', 'Accept-Encoding': 'identity'})
    try:
        with tafsir_urlopen(request, 120) as response:
            if response.status != 200:
                raise LayoutError(f'Unexpected HTTP {response.status} verifying {url}')
            size = 0
            digest = hashlib.sha256()
            for chunk in iter(lambda: response.read(1 << 20), b''):
                size += len(chunk)
                if size > archive['bytes']:
                    break
                digest.update(chunk)
    except urllib.error.HTTPError as error:
        if error.code == 404:
            error.close()
            return False
        raise
    except http.client.IncompleteRead as error:
        raise LayoutError(f'Incomplete archive from {url}') from error
    if size != archive['bytes'] or digest.hexdigest() != archive['sha256']:
        raise LayoutError(f'Immutable key {url} serves bytes that differ from the approved archive')
    return True


def upload(account: str, token: str, bucket: str, key: str, path: Path, *, approved_sha: str | None = None) -> None:
    """Uploads one archive through Cloudflare's R2 API, which needs nothing but Python."""
    size = path.stat().st_size
    if size > MAX_UPLOAD_BYTES:
        raise LayoutError(f'{path.name} is {size / MB:.0f} MB, over the R2 API upload limit; lower --target-mb')
    url = f'{CLOUDFLARE_API}/accounts/{account}/r2/buckets/{bucket}/objects/{key}'
    headers = {'Authorization': f'Bearer {token}', 'Content-Type': 'application/zip',
               'Content-Length': str(size), 'User-Agent': USER_AGENT}
    if approved_sha:
        headers['If-None-Match'] = '*'
    open_request = tafsir_urlopen if approved_sha else urllib.request.urlopen
    with path.open('rb') as body:
        if approved_sha:
            # The build may replace a local archive after preflight. Verify the same open file we upload.
            checksum = hashlib.sha256()
            for chunk in iter(lambda: body.read(1 << 20), b''):
                checksum.update(chunk)
            if checksum.hexdigest() != approved_sha:
                raise LayoutError(f'{path.name} changed since the tafsir release preflight')
            body.seek(0)
        request = urllib.request.Request(url, data=body, method='PUT', headers=headers)
        try:
            with open_request(request, timeout=300) as response:
                result = json.load(response)
        except urllib.error.HTTPError as error:
            if approved_sha and error.code == 412:
                # Another publisher won the race. The caller must verify its bytes through the Worker.
                error.close()
                return
            try:
                result = json.load(error)
            except ValueError:
                result = {'errors': [f'HTTP {error.code}']}
            finally:
                error.close()
    if not result.get('success'):
        raise LayoutError(f'Cloudflare refused {key}: {result.get("errors")}')


def tafsir_s3_headers(host: str, uri: str, access_key: str, secret_key: str,
                     approved_sha: str, now: datetime.datetime) -> dict[str, str]:
    """Sign the R2 path-style PUT, including its no-overwrite precondition and actual payload."""
    stamp = now.astimezone(datetime.timezone.utc).strftime('%Y%m%dT%H%M%SZ')
    day = stamp[:8]
    headers = {'content-type': 'application/zip', 'host': host, 'if-none-match': '*',
               'x-amz-content-sha256': approved_sha, 'x-amz-date': stamp}
    names = ';'.join(sorted(headers))
    canonical_headers = ''.join(f'{name}:{headers[name]}\n' for name in sorted(headers))
    canonical_request = '\n'.join(('PUT', uri, '', canonical_headers, names, approved_sha))
    scope = f'{day}/auto/s3/aws4_request'
    signing_text = '\n'.join(('AWS4-HMAC-SHA256', stamp, scope,
                              hashlib.sha256(canonical_request.encode('ascii')).hexdigest()))
    signing_key = ('AWS4' + secret_key).encode('utf-8')
    for part in (day, 'auto', 's3', 'aws4_request'):
        signing_key = hmac.digest(signing_key, part.encode('ascii'), 'sha256')
    signature = hmac.new(signing_key, signing_text.encode('ascii'), hashlib.sha256).hexdigest()
    headers['authorization'] = (f'AWS4-HMAC-SHA256 Credential={access_key}/{scope}, '
                                f'SignedHeaders={names}, Signature={signature}')
    return headers


def upload_tafsir_s3(account: str, access_key: str, secret_key: str, bucket: str, key: str,
                     path: Path, approved_sha: str) -> None:
    """Upload one approved SQLite archive to the production R2 bucket using S3 credentials."""
    if (not re.fullmatch(r'[a-fA-F0-9]{32}', account) or bucket != 'tunisian-quran-assets'
            or not re.fullmatch(r'[a-zA-Z0-9]{1,128}', access_key) or not secret_key
            or not re.fullmatch(r'[a-f0-9]{64}', approved_sha)):
        raise LayoutError('Invalid credentials, bucket or pack digest for the scoped R2 upload')
    keys = {f'{ARCHIVE_PREFIX}{TAFSIR_PREFIX}{book}-{approved_sha[:12]}.zip' for book in TAFSIR_BOOKS}
    if key not in keys:
        raise LayoutError('R2 upload destination is outside this tafsir release')
    host = f'{account.lower()}.r2.cloudflarestorage.com'
    uri = f'/{bucket}/{key}'
    # Preserve exactly the verified bytes for transmission if another local build replaces the source.
    with tempfile.TemporaryFile(dir=path.parent) as payload:
        digest = hashlib.sha256()
        with path.open('rb') as source:
            for chunk in iter(lambda: source.read(1 << 20), b''):
                if payload.tell() + len(chunk) > MAX_UPLOAD_BYTES:
                    raise LayoutError('Tafsir archive exceeds the single-upload limit')
                payload.write(chunk)
                digest.update(chunk)
        if digest.hexdigest() != approved_sha:
            raise LayoutError('Tafsir archive changed since the release preflight')
        size = payload.tell()
        payload.seek(0)
        headers = tafsir_s3_headers(host, uri, access_key, secret_key, approved_sha,
                                   datetime.datetime.now(datetime.timezone.utc))
        headers['content-length'] = str(size)
        request = urllib.request.Request(f'https://{host}{uri}', data=payload, method='PUT', headers=headers)
        try:
            with tafsir_urlopen(request, 300) as response:
                if response.status not in (200, 201, 204):
                    raise LayoutError(f'R2 did not accept the approved archive (HTTP {response.status})')
        except urllib.error.HTTPError as error:
            status = error.code
            error.close()
            if status != 412:
                # R2 XML error documents can echo authentication material. Only report the status.
                raise LayoutError(f'R2 refused the approved archive (HTTP {status})') from None
            # A competing upload already created it. command_publish checks the served bytes next.


def mark_published(cdn: str, verified: dict) -> None:
    latest = read_layout()
    pack = next((p for p in latest['packs'] if p['name'] == verified['name']), None)
    if (pack is None or latest['cdn'] != cdn or pack['archive'] != verified['archive']
            or pack['files'] != verified['files'] or pack['kind'] != verified['kind']):
        raise LayoutError(f"The layout changed while publishing {verified['name']}; rerun publish")
    if pack.get('cdnPublished') is True:
        return
    pack['cdnPublished'] = True
    write_layout(latest)


def command_publish(args: argparse.Namespace) -> None:
    layout = read_layout()
    account = os.environ.get('CLOUDFLARE_ACCOUNT_ID')
    token = os.environ.get('CLOUDFLARE_API_TOKEN')
    only_tafsir = args.tafsir_only
    if not only_tafsir and (not account or not token):
        raise LayoutError('Set CLOUDFLARE_ACCOUNT_ID and CLOUDFLARE_API_TOKEN to publish')
    tafsirs = [pack for pack in layout['packs'] if pack['kind'] == 'tafsir']
    if only_tafsir or tafsirs:
        pins = tafsir_pins()
        if not pins or sorted(p['name'] for p in tafsirs) != sorted(TAFSIR_PREFIX + book for book in pins):
            raise LayoutError('The downloadable tafsir packs do not match the approved release stage')
        # Check every selected private file before performing any external write.
        for pack in tafsirs:
            validate_tafsir_archive(pack, BUILD / PurePosixPath(pack['archive']['key']).name, pins)
    for pack in (tafsirs if only_tafsir else layout['packs']):
        archive = pack['archive']
        url = archive_url(layout, pack)
        local = BUILD / PurePosixPath(archive['key']).name
        if pack['kind'] == 'tafsir':
            if tafsir_served(url, archive):
                print(f"  {pack['name']}: already published and verified")
            else:
                access_key = os.environ.get('R2_ACCESS_KEY_ID') if only_tafsir else None
                secret_key = os.environ.get('R2_SECRET_ACCESS_KEY') if only_tafsir else None
                if bool(access_key) != bool(secret_key):
                    raise LayoutError('Set R2_ACCESS_KEY_ID and R2_SECRET_ACCESS_KEY together')
                if not account or not (access_key or token):
                    raise LayoutError('Set CLOUDFLARE_ACCOUNT_ID and R2 S3 credentials or CLOUDFLARE_API_TOKEN to publish')
                print(f"  {pack['name']}: uploading {archive['bytes'] / MB:.1f} MB")
                if access_key:
                    upload_tafsir_s3(account, access_key, secret_key, args.bucket, archive['key'], local, archive['sha256'])
                else:
                    upload(account, token, args.bucket, archive['key'], local, approved_sha=archive['sha256'])
                if not tafsir_served(url, archive):
                    raise LayoutError(f"The Worker does not yet serve the uploaded {pack['name']}; rerun to verify")
        elif not args.force and served_size(url) == archive['bytes']:
            print(f"  {pack['name']}: already published")
        else:
            if not local.exists() or sha256_of(local) != archive['sha256']:
                raise LayoutError(f'{local.relative_to(REPO)} is missing or stale; run layout with the same media')
            print(f"  {pack['name']}: uploading {archive['bytes'] / MB:.1f} MB")
            upload(account, token, args.bucket, archive['key'], local)
            if served_size(url) != archive['bytes']:
                raise LayoutError(f"{url} does not serve the uploaded {pack['name']}")
        if pack.get('cdnPublished') is False or pack['kind'] == 'tafsir':
            mark_published(layout['cdn'], pack)
    print('✓ Selected tafsir packs are published and verified' if only_tafsir else '✓ Every pack is published')


class Incomplete(OSError):
    """The connection ended before the whole file arrived; the partial file is kept to resume."""


def download(url: str, target: Path, expected: int | None = None, *, tafsir: bool = False) -> None:
    """Downloads to target, resuming a previous partial download when the server allows it."""
    partial = target.with_suffix(target.suffix + '.part')
    offset = partial.stat().st_size if partial.exists() else 0
    headers = {'User-Agent': USER_AGENT, **({'Range': f'bytes={offset}-'} if offset else {})}
    request = urllib.request.Request(url, headers=headers)
    try:
        open_request = tafsir_urlopen if tafsir else urllib.request.urlopen
        response = open_request(request, timeout=120)
    except urllib.error.HTTPError as error:
        if offset and error.code == 416:  # The partial file is already complete or too long.
            partial.unlink()
            return download(url, target, expected, tafsir=tafsir)
        raise
    with response:
        resumed = response.status == 206 and response.headers.get('Content-Range', '').startswith(f'bytes {offset}-')
        if offset and not resumed and response.status != 200:
            partial.unlink()
            return download(url, target, expected, tafsir=tafsir)
        # The size the server says the whole file has: a changed or wrong file is a layout problem,
        # not a connection to resume.
        length = response.headers.get('Content-Length')
        total = response.headers.get('Content-Range', '').rpartition('/')[2] if resumed else length
        declared = int(total) if total and total.isdigit() else None
        if expected is not None and declared is not None and declared != expected:
            raise LayoutError(f'{url} serves {declared} bytes; the layout says {expected}')
        expected = expected if expected is not None else declared
        try:
            with partial.open('ab' if offset and resumed else 'wb') as out:
                shutil.copyfileobj(response, out, 1 << 20)
        # socket.timeout is not a TimeoutError before Python 3.10.
        except (http.client.IncompleteRead, ConnectionError, TimeoutError, socket.timeout) as error:
            raise Incomplete(f'{url}: transfer interrupted ({error})') from error
    if expected is not None and partial.stat().st_size < expected:
        raise Incomplete(f'{url}: connection closed after {partial.stat().st_size} of {expected} bytes')
    partial.replace(target)


def cached_archive(layout: dict, pack: dict, cache: Path) -> Path:
    archive = pack['archive']
    path = cache / PurePosixPath(archive['key']).name
    for attempt in range(2):
        if path.exists() and path.stat().st_size == archive['bytes'] and sha256_of(path) == archive['sha256']:
            return path
        if path.exists():
            path.unlink()
        if attempt == 0:
            if pack['kind'] == 'tafsir' and not pack.get('cdnPublished', False):
                raise LayoutError(f"{pack['name']} is unpublished; supply its approved database or local archive")
            print(f"  {pack['name']}: downloading {archive['bytes'] / MB:.1f} MB")
            cache.mkdir(parents=True, exist_ok=True)
            for tries in range(DOWNLOAD_TRIES):
                try:
                    download(archive_url(layout, pack), path, archive['bytes'], tafsir=pack['kind'] == 'tafsir')
                    break
                except Incomplete:  # Resume from what arrived.
                    if tries == DOWNLOAD_TRIES - 1:
                        raise
                except urllib.error.HTTPError as error:  # The CDN is busy: wait, then resume.
                    if error.code not in (429, 500, 502, 503, 504) or tries == DOWNLOAD_TRIES - 1:
                        raise
                    retry_after = error.headers.get('Retry-After', '')
                    time.sleep(min(int(retry_after), 60) if retry_after.isdigit() else 5)
    raise LayoutError(f"{pack['name']}: the downloaded archive does not match packs.json")


def staged_dir(pack: str) -> Path:
    return PACKS_ROOT / pack / 'src' / 'main' / 'assets'


def stamp_of(pack: str) -> Path:
    return PACKS_ROOT / pack / 'src' / '.staged'


def is_staged(pack: dict) -> bool:
    stamp = stamp_of(pack['name'])
    if not stamp.exists() or stamp.read_text().strip() != pack['archive']['sha256']:
        return False
    root = staged_dir(pack['name'])
    for entry in pack['files']:
        path = root / entry['path']
        if not path.is_file() or path.stat().st_size != entry['bytes']:
            return False
        if pack['kind'] == 'tafsir' and sha256_of(path) != entry['sha256']:
            return False
    return True


def stage_tafsir_db(pack: dict, asset: Asset, source) -> None:
    """Atomically install only the verified database into its existing on-demand module."""
    if is_staged(pack):
        return
    target = staged_dir(pack['name']) / asset.path
    target.parent.mkdir(parents=True, exist_ok=True)
    out = tempfile.NamedTemporaryFile(dir=target.parent, delete=False)
    temp = Path(out.name)
    try:
        with out:
            shutil.copyfileobj(source, out, 1 << 20)
        if temp.stat().st_size != asset.bytes or sha256_of(temp) != asset.sha256:
            raise LayoutError(f'Staged database differs from the approved hash: {asset.path}')
        temp.replace(target)
        replace_text(stamp_of(pack['name']), pack['archive']['sha256'] + '\n')
    finally:
        temp.unlink(missing_ok=True)


def command_stage(args: argparse.Namespace) -> None:
    layout = read_layout()
    wanted = set(args.packs or [])
    manifest = {a.path: a for a in read_manifest()}
    files = LocalFiles([Path(p) for p in args.from_dir]) if args.from_dir else None
    try:
        # Only Play packs go into the bundle; the Worker alone serves the others.
        for pack in layout['packs']:
            if delivery_of(pack) != PLAY or wanted and pack['name'] not in wanted:
                continue
            if pack['kind'] == 'tafsir':
                pin = tafsir_asset(pack, tafsir_pins())
                if manifest.get(pin.path) != pin:
                    raise LayoutError(f"Play manifest disagrees with approved tafsir: {pin.path}")
                if is_staged(pack):
                    continue
                if files:
                    with files.find(pin.path).open('rb') as src:
                        stage_tafsir_db(pack, pin, src)
                else:
                    local = BUILD / PurePosixPath(pack['archive']['key']).name
                    archive = local if local.is_file() else cached_archive(layout, pack, Path(args.cache))
                    validate_tafsir_archive(pack, archive, tafsir_pins())
                    with zipfile.ZipFile(archive) as zipped, zipped.open(pin.path) as src:
                        stage_tafsir_db(pack, pin, src)
                    if args.no_cache and archive != local:
                        archive.unlink()
                print(f"  {pack['name']}: staged")
                continue
            if is_staged(pack):
                continue
            expected = {f['path']: f['bytes'] for f in pack['files']}
            root = staged_dir(pack['name'])
            if files:
                staging = root.with_name(root.name + '.tmp')
                if staging.exists():
                    shutil.rmtree(staging)
                for asset_path in expected:
                    source = files.find(asset_path)
                    if sha256_of(source) != manifest[asset_path].sha256:
                        raise LayoutError(f'{source} differs from the layout ({asset_path})')
                    target = staging / asset_path
                    target.parent.mkdir(parents=True, exist_ok=True)
                    shutil.copyfile(source, target)
                if root.exists():
                    shutil.rmtree(root)
                staging.replace(root)
            else:
                cache = Path(args.cache)
                archive = cached_archive(layout, pack, cache)
                extract_archive(archive, root, expected)
                if args.no_cache:
                    archive.unlink()
            stamp_of(pack['name']).write_text(pack['archive']['sha256'] + '\n')
            print(f"  {pack['name']}: staged")
    finally:
        if files:
            files.close()
    print('✓ Every Play pack is staged for bundleRelease')


def command_check(args: argparse.Namespace) -> None:
    files = LocalFiles([Path(p) for p in args.from_dir])
    try:
        problems = 0
        for asset in read_manifest():
            try:
                source = files.find(asset.path)
            except LayoutError as missing:
                if not args.only_present:
                    print(f'✗ {missing}')
                    problems += 1
                continue
            if source.stat().st_size != asset.bytes or sha256_of(source) != asset.sha256:
                print(f'✗ {source} differs from {asset.path}')
                problems += 1
        if problems:
            raise LayoutError(f'{problems} problems')
        print('✓ The local files match the layout byte for byte')
    finally:
        files.close()


def command_fetch_origin(args: argparse.Namespace) -> None:
    """Downloads the recordings the recitations were converted from. The layout records the
    converted files, so these cannot be checked against it: convert them, then use check."""
    target = Path(args.to)
    target.mkdir(parents=True, exist_ok=True)
    for asset in read_manifest():
        if asset.origin == '-':
            continue
        path = target / PurePosixPath(asset.path).name
        if path.exists():  # download() only names a file once all of it arrived.
            continue
        print(f'  {path.name}')
        download(asset.origin, path)
    print(f'✓ Originals in {target}. Next: quran_assets.py convert --from-dir {target} --to <folder>')


def sample_rate(ffmpeg: str, source: Path) -> int | None:
    """The first audio stream's sample rate, read with the ffprobe next to [ffmpeg]."""
    ffprobe = str(Path(ffmpeg).with_name(Path(ffmpeg).name.replace('ffmpeg', 'ffprobe')))
    result = subprocess.run([ffprobe, '-v', 'error', '-select_streams', 'a:0', '-show_entries', 'stream=sample_rate',
                             '-of', 'csv=p=0', str(source)], capture_output=True, text=True)
    return int(result.stdout.strip()) if result.returncode == 0 and result.stdout.strip().isdigit() else None


def convert_recording(ffmpeg: str, source: Path, target: Path) -> None:
    """Writes [source] to [target] as AUDIO_KBPS mono MP3 at a constant bitrate, with no tags, cover art or Xing/Info header.

    One ffmpeg gives the same bytes every time; another version may not, so keep the converted
    files: the layout records them, not the originals.
    """
    partial = target.with_name(target.name + '.part')
    if is_recitation_format(source):  # Already converted: a second encoding would only lose quality.
        shutil.copyfile(source, partial)
    elif mp3_format(source) == (AUDIO_KBPS, True, True):  # Right audio, but a Xing/Info header: drop only that.
        command = [ffmpeg, '-nostdin', '-hide_banner', '-loglevel', 'error', '-y', '-i', str(source), '-map', '0:a:0',
                   '-c', 'copy', '-map_metadata', '-1', '-id3v2_version', '0', '-write_xing', '0',
                   '-fflags', '+bitexact', '-f', 'mp3', str(partial)]
        result = subprocess.run(command, capture_output=True, text=True, errors='replace')
        if result.returncode != 0:
            partial.unlink(missing_ok=True)
            raise LayoutError(f'ffmpeg could not rewrite {source}: {result.stderr.strip()[-500:]}')
    else:
        # MPEG-1 Layer III only exists at 32, 44.1 and 48 kHz; a lower rate would give an MPEG-2 file.
        resample = [] if sample_rate(ffmpeg, source) in (32000, 44100, 48000) else ['-ar', '44100']
        command = [ffmpeg, '-nostdin', '-hide_banner', '-loglevel', 'error', '-y', '-i', str(source),
                   '-map', '0:a:0', '-map_metadata', '-1', '-ac', '1', *resample, '-c:a', 'libmp3lame', '-b:a', f'{AUDIO_KBPS}k',
                   '-id3v2_version', '0', '-write_xing', '0', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                   '-f', 'mp3', str(partial)]
        result = subprocess.run(command, capture_output=True, text=True, errors='replace')
        if result.returncode != 0:
            partial.unlink(missing_ok=True)
            raise LayoutError(f'ffmpeg could not convert {source}: {result.stderr.strip()[-500:]}')
    if not is_recitation_format(partial):
        partial.unlink()
        raise LayoutError(f'Converting {source} did not give {AUDIO_KBPS} kbps mono MP3')
    partial.replace(target)


def command_convert(args: argparse.Namespace) -> None:
    ffmpeg = shutil.which('ffmpeg')
    if not ffmpeg:
        raise LayoutError('convert needs ffmpeg on the PATH. On Windows: winget install Gyan.FFmpeg, then open a new terminal')
    target = Path(args.to)
    files = LocalFiles([Path(p) for p in args.from_dir])
    try:
        mp3s = {name: paths for name, paths in files.by_name.items() if name.lower().endswith('.mp3')}
        if not mp3s:
            raise LayoutError('No MP3 files in ' + ', '.join(args.from_dir))
        if any(len(paths) > 1 for paths in mp3s.values()):
            raise LayoutError('Several recordings share a file name: convert one reciter at a time')
        recordings = sorted((name, paths[0]) for name, paths in mp3s.items())
        target.mkdir(parents=True, exist_ok=True)
        if any((target / name).resolve() == path.resolve() for name, path in recordings):
            raise LayoutError('--to must be another folder: converting in place would overwrite the originals')
        # A file already in the target format was finished by an earlier run.
        todo = [(path, target / name) for name, path in recordings
                if not ((target / name).exists() and is_recitation_format(target / name))]
        with concurrent.futures.ThreadPoolExecutor(max_workers=args.jobs) as pool:
            done = {pool.submit(convert_recording, ffmpeg, source, out): (source, out) for source, out in todo}
            for future in concurrent.futures.as_completed(done):
                future.result()
                source, out = done[future]
                print(f'  {out.name}: {source.stat().st_size / MB:.1f} MB → {out.stat().st_size / MB:.1f} MB')
        before = sum(path.stat().st_size for _, path in recordings)
        after = sum((target / name).stat().st_size for name, _ in recordings)
        print(f'✓ {len(recordings)} recordings in {target}: {before / MB:.0f} MB → {after / MB:.0f} MB')
    finally:
        files.close()


def frame_levels(ffmpeg: str, path: Path) -> list[float]:
    """The loudness of every STOP_FRAME_MS of [path], in dB of full scale, decoded to mono by ffmpeg."""
    result = subprocess.run([ffmpeg, '-nostdin', '-hide_banner', '-loglevel', 'error', '-i', str(path), '-map', '0:a:0',
                             '-af', f'highpass=f={STOP_HIGHPASS_HZ}', '-ac', '1', '-ar', str(STOP_SAMPLE_RATE),
                             '-f', 's16le', '-acodec', 'pcm_s16le', '-'],
                            capture_output=True)
    if result.returncode != 0:
        raise LayoutError(f'ffmpeg could not decode {path}: {result.stderr.decode(errors="replace").strip()[-500:]}')
    samples = array('h')
    samples.frombytes(result.stdout[:len(result.stdout) // 2 * 2])
    if sys.byteorder == 'big':
        samples.byteswap()
    size = STOP_SAMPLE_RATE * STOP_FRAME_MS // 1000
    levels = []
    for start in range(0, len(samples) - size + 1, size):
        frame = samples[start:start + size]
        power = sum(map(operator.mul, frame, frame)) / (size * 32768.0 * 32768.0)
        levels.append(10 * math.log10(power) if power > 1e-12 else -120.0)
    return levels


def quiet_frames(levels: list[float]) -> list[bool]:
    """Which frames are silent, by a threshold set from the recording's own noise floor and speech level."""
    heard = sorted(level for level in levels if level > DIGITAL_SILENCE_DB)
    if not heard:
        return [True] * len(levels)
    floor, speech = heard[len(heard) * 5 // 100], heard[len(heard) // 2]
    low, high = QUIET_OVER_FLOOR_DB
    threshold = floor + min(high, max(low, (speech - floor) / 2))
    raw = [level < threshold for level in levels]
    quiet = list(raw)
    blip, around = STOP_BLIP_MS // STOP_FRAME_MS, STOP_BLIP_QUIET_MS // STOP_FRAME_MS
    index = 0
    while index < len(raw):
        if raw[index]:
            index += 1
            continue
        end = index
        while end < len(raw) and not raw[end]:
            end += 1
        if end - index <= blip and index >= around and all(raw[index - around:index]) and all(raw[end:end + around]) \
                and end + around <= len(raw):
            quiet[index:end] = [True] * (end - index)
        index = end
    flicker = STOP_FLICKER_MS // STOP_FRAME_MS
    index = 0
    while index < len(quiet):
        if not quiet[index]:
            index += 1
            continue
        end = index
        while end < len(quiet) and quiet[end]:
            end += 1
        if 0 < index and end < len(quiet) and end - index <= flicker:
            quiet[index:end] = [False] * (end - index)
        index = end
    return quiet


def pause_at(quiet: list[bool], boundary: int, low_ms: int, high_ms: int) -> tuple[int, int] | None:
    """The pause at [boundary] between two verses, as (where the sound before it ends, where the next one starts) in ms.

    Only a silence within [low_ms, high_ms) counts. A boundary inside a sound that falls silent at most
    LATE_BOUNDARY_MS after it, for a pause of EARLY_END_PAUSE_MS or more, lies in the verse's own last
    sound: that pause follows the verse. A sound that runs on into the next verse counts when it starts at
    most LATE_BOUNDARY_MS before the boundary, or at most VERY_LATE_BOUNDARY_MS after a CLEAN_PAUSE_MS
    pause: the pause before it.
    """
    low, high = max(0, low_ms // STOP_FRAME_MS), min(len(quiet), high_ms // STOP_FRAME_MS)
    index = boundary // STOP_FRAME_MS
    if not low <= index < high:
        return None
    late = 0
    if not quiet[index]:
        end = index
        while end < high and not quiet[end]:
            end += 1
        after = end
        while after < high and quiet[after]:
            after += 1
        if end < high and end * STOP_FRAME_MS - boundary <= LATE_BOUNDARY_MS and (after - end) * STOP_FRAME_MS >= EARLY_END_PAUSE_MS:
            return end * STOP_FRAME_MS, after * STOP_FRAME_MS
        start = index
        while start > low and not quiet[start - 1]:
            start -= 1
        late = boundary - start * STOP_FRAME_MS
        if start == low or late > VERY_LATE_BOUNDARY_MS:
            return None
        index = start - 1
    off = on = index
    while off > low and quiet[off - 1]:
        off -= 1
    while on < high and quiet[on]:
        on += 1
    # A silence reaching the edge of [low_ms, high_ms) is a pause longer than the search, measured up to it.
    pause = (on - off) * STOP_FRAME_MS
    if pause < MIN_PAUSE_MS or (late > LATE_BOUNDARY_MS and pause < CLEAN_PAUSE_MS):
        return None
    return off * STOP_FRAME_MS, on * STOP_FRAME_MS


def next_sound(quiet: list[bool], row: dict, following: dict) -> tuple[tuple[int, int] | None, int]:
    """The pause between [row]'s verse and the [following] one (see pause_at), and where the following one's sound starts.

    With no pause, the verses are joined: the next one's sound starts at the boundary, or where a dip around it ends.
    """
    boundary = row['endMs']
    pause = pause_at(quiet, boundary, max(row['startMs'], boundary - PAUSE_SEARCH_MS),
                     min(following['endMs'], boundary + PAUSE_SEARCH_MS))
    if pause:
        return pause, pause[1]
    index = boundary // STOP_FRAME_MS
    while index < len(quiet) and quiet[index] and index * STOP_FRAME_MS < following['endMs']:
        index += 1
    return None, max(boundary, index * STOP_FRAME_MS)


def late_starts(quiet: list[bool], rows: list[dict]) -> list[int]:
    """The verses whose start lies LATE_START_MS or more inside their first sound, after a CLEAN_PAUSE_MS pause.

    Starting or repeating such a verse cuts its first word. Only a sound running on LATE_BOUNDARY_MS past the
    start counts: a click in a pause, or a breath, is no verse. A start more than VERY_LATE_BOUNDARY_MS in
    is a verse joined to the one before, not a late one.
    """
    late = []
    for row in rows:
        index = row['startMs'] // STOP_FRAME_MS
        if index >= len(quiet) or quiet[index]:
            continue
        start = end = index
        while start > 0 and not quiet[start - 1]:
            start -= 1
        while end < len(quiet) and not quiet[end]:
            end += 1
        off = start
        while off > 0 and quiet[off - 1]:
            off -= 1
        if (LATE_START_MS <= row['startMs'] - start * STOP_FRAME_MS <= VERY_LATE_BOUNDARY_MS
                and (start - off) * STOP_FRAME_MS >= CLEAN_PAUSE_MS and end * STOP_FRAME_MS - row['startMs'] >= LATE_BOUNDARY_MS):
            late.append(row['ayah'])
    return late


def verse_stops(quiet: list[bool], rows: list[dict]) -> list[int]:
    """Where each of a surah's verses stops when recited alone; the last one, followed by no verse, at its end.

    Within the pause before the next verse: STOP_LEAD_MS or more before its first sound, or the pause's
    middle when that is earlier, but STOP_TAIL_MS or more after the verse's own sound. Always
    STOP_MIN_LEAD_MS or more before the next verse's sound, even when the pause is short or there is
    none (a verse joined to the next, whose joining vowel is then cut). Never later than the verse's end.
    """
    stops = []
    for row, following in zip(rows, rows[1:]):
        boundary = row['endMs']
        pause, sound = next_sound(quiet, row, following)
        stop = min(boundary, sound - STOP_MIN_LEAD_MS)
        if pause:
            off, on = pause
            stop = min(stop, max(off + STOP_TAIL_MS, on - max(STOP_LEAD_MS, (on - off) // 2)))
        stops.append(stop if stop > row['startMs'] else boundary)
    stops.append(rows[-1]['endMs'])
    return stops


def command_stops(args: argparse.Namespace) -> None:
    ffmpeg = shutil.which('ffmpeg')
    if not ffmpeg:
        raise LayoutError('stops needs ffmpeg on the PATH. On Windows: winget install Gyan.FFmpeg, then open a new terminal')
    folders = sorted(path.parent.name for path in TIMINGS_DIR.glob('*/timings.json'))
    chosen = args.reciter or folders
    unknown = [folder for folder in chosen if folder not in folders]
    if unknown:
        raise LayoutError(f'No timings.json for {", ".join(unknown)} under {TIMINGS_DIR.relative_to(REPO)}')
    files = LocalFiles([Path(p) for p in args.from_dir])
    try:
        for folder in chosen:
            path = TIMINGS_DIR / folder / 'timings.json'
            raw = path.read_bytes()
            body = raw.rstrip(b'\r\n')
            data = json.loads(body.decode('utf-8'))
            surahs = data['surahs']

            def stops_of(surah: dict) -> tuple[list[int], list[str], list[str], list[str]]:
                recording = files.find(surah['assetPath'])
                levels = frame_levels(ffmpeg, recording)
                # The app refuses a recording 2 s off its timings, too.
                if abs(len(levels) * STOP_FRAME_MS - surah['durationMs']) > 2000:
                    raise LayoutError(f'{recording} lasts {len(levels) * STOP_FRAME_MS} ms, but its timings say '
                                      f'{surah["durationMs"]} ms: give stops the recordings the timings were made on')
                quiet, rows = quiet_frames(levels), surah['timings']
                stops = verse_stops(quiet, rows)
                joined, short = [], []
                for row, following, stop in zip(rows, rows[1:], stops):
                    pause, sound = next_sound(quiet, row, following)
                    if pause is None:
                        joined.append(f'{surah["number"]}:{row["ayah"]}')
                    elif sound - stop < STOP_LEAD_MS:
                        short.append(f'{surah["number"]}:{row["ayah"]}')
                return stops, joined, short, [f'{surah["number"]}:{ayah}' for ayah in late_starts(quiet, rows)]

            with concurrent.futures.ThreadPoolExecutor(max_workers=args.jobs) as pool:
                found = list(pool.map(stops_of, surahs))
            moved = 0
            joined = [verse for _, verses, _, _ in found for verse in verses]
            short = [verse for _, _, verses, _ in found for verse in verses]
            late = [verse for _, _, _, verses in found for verse in verses]
            for surah, (stops, _, _, _) in zip(surahs, found):
                rows = []
                for row, stop in zip(surah['timings'], stops):
                    kept = {}
                    for key, value in row.items():
                        if key == 'stopMs':
                            continue
                        kept[key] = value
                        # Written only where it differs: the app reads a missing stopMs as endMs.
                        if key == 'endMs' and stop < value:
                            kept['stopMs'] = stop
                    moved += stop < row['endMs']
                    rows.append(kept)
                surah['timings'] = rows
            # One line, as the app ships it, keeping the file's own line ending.
            path.write_bytes(json.dumps(data, ensure_ascii=False, separators=(',', ':')).encode('utf-8') + raw[len(body):])
            verses = sum(len(surah['timings']) for surah in surahs)
            print(f'  {folder}: {moved} of {verses} verses stop before their end')
            # Worth a listen: the next verse's first sound is closest to these stops.
            for ids, what in ((joined, f'joined to the next verse, stopped {STOP_MIN_LEAD_MS} ms before it'),
                              (short, f'with a pause too short to stop {STOP_LEAD_MS} ms before the next verse'),
                              (late, 'starting inside their first word: correct their startMs if so')):
                if ids:
                    print(f'    {len(ids)} {what}: {" ".join(ids[:12])}{" …" if len(ids) > 12 else ""}')
        print('✓ Verse stops written. Commit the timings.json files.')
    finally:
        files.close()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest='command', required=True)

    convert = commands.add_parser('convert', help=f're-encode recordings as {AUDIO_KBPS} kbps mono MP3 (needs ffmpeg)')
    convert.add_argument('--from-dir', action='append', required=True, help='folder or zip of original MP3s (repeatable)')
    convert.add_argument('--to', required=True, help='folder for the converted MP3s; keep it, layout reads it')
    convert.add_argument('--jobs', type=int, default=os.cpu_count() or 1, help='recordings converted at once')
    convert.set_defaults(run=command_convert)

    layout = commands.add_parser('layout', help='hash media, group packs, build zips, write the layout')
    layout.add_argument('--from-dir', action='append', required=True,
                        help='folder or zip holding the MP3s (repeatable)')
    layout.add_argument('--cdn', required=True, help='base URL of the quran-cdn Worker')
    layout.add_argument('--target-mb', type=float, default=TARGET_PACK_BYTES / MB,
                        help='pack size for reciters only the Worker serves')
    vector_help = ('the folder holding quran/vector (shared.mv3s, highlights.bin, headings.json and '
                   'pages/page_NNN.mvp3): the vector book, the reader\'s pages')
    layout.add_argument('--vector', help=vector_help)
    layout.add_argument('--tafsir-dir', '--tafsir-db', type=Path,
                        help='folder of approved tafsir databases, for new or changed editions')
    layout.set_defaults(run=command_layout)

    vector = commands.add_parser('vector-pack', help="build the vector book's pack alone and keep every other pack")
    vector.add_argument('--vector', required=True, help=vector_help)
    vector.set_defaults(run=command_vector_pack)

    tafsir = commands.add_parser('tafsir-pack', help='build and stage the approved Play and Cloudflare book packs offline')
    tafsir.add_argument('--databases', '--database', type=Path, required=True,
                        help='the release compiler’s media/tafsir/ directory')
    tafsir.set_defaults(run=command_tafsir_pack)

    publish = commands.add_parser('publish', help='upload pack zips the CDN does not serve yet')
    publish.add_argument('--bucket', default='tunisian-quran-assets')
    publish.add_argument('--force', action='store_true', help='upload even if the CDN already serves the key')
    publish.add_argument('--tafsir-only', action='store_true', help='publish and verify only approved tafsir archive keys')
    publish.set_defaults(run=command_publish)

    stage = commands.add_parser('stage', help='put Play pack files where bundleRelease packages them')
    stage.add_argument('--cache', default=str(DEFAULT_CACHE))
    stage.add_argument('--no-cache', action='store_true', help='delete each archive after extracting it')
    stage.add_argument('--from-dir', action='append', help='use local folders or zips instead of the CDN')
    stage.add_argument('--packs', nargs='*', help='only these packs')
    stage.set_defaults(run=command_stage)

    check = commands.add_parser('check', help='compare local media with the layout')
    check.add_argument('--from-dir', action='append', required=True)
    check.add_argument('--only-present', action='store_true', help='ignore layout files the folders lack')
    check.set_defaults(run=command_check)

    fetch = commands.add_parser('fetch-origin', help='download the recordings the recitations were converted from')
    fetch.add_argument('--to', required=True)
    fetch.set_defaults(run=command_fetch_origin)

    stops = commands.add_parser('stops', help='write where each verse can stop without the next being heard (needs ffmpeg)')
    stops.add_argument('--from-dir', action='append', required=True,
                       help='folder or zip holding the converted MP3s, one subfolder per reciter (repeatable)')
    stops.add_argument('--reciter', action='append', help='only this reciter folder, e.g. hosary (repeatable)')
    stops.add_argument('--jobs', type=int, default=os.cpu_count() or 1, help='recordings measured at once')
    stops.set_defaults(run=command_stops)

    # Windows consoles may not encode ✓ and ✗; print a substitute rather than fail after the work is done.
    for stream in (sys.stdout, sys.stderr):
        if stream is not None and hasattr(stream, 'reconfigure'):
            stream.reconfigure(errors='backslashreplace')
    args = parser.parse_args(argv)
    try:
        args.run(args)
    except (LayoutError, OSError) as error:
        print(f'✗ {error}', file=sys.stderr)
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main())
