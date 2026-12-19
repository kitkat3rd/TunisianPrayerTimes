# Ramadan and Eid announcements

The detector reads published statements about Tunisia’s Ramadan and Eid dates and prepares a change for human review. A maintainer can also enter a decision through the **Publish a date** workflow. Devices read the approved dates from GitHub Pages.

For the evidence requirements, correction procedure, signing setup and local tests, see the [announcement guide](../docs/aid-and-ramadan-date-corrections.md).

# Quran Media Packs

[`quran_assets.py`](quran_assets.py) builds, publishes and stages the mushaf pages, recitations
and tafsir books. The base app carries their catalog. The script uses the Python standard
library, and `convert` also needs ffmpeg.

| Command | Purpose |
|---------|---------|
| `convert --from-dir … --to …` | Re-encode one reciter's recordings as 64 kbps mono MP3 at a constant bitrate; keep the output, it is what the layout records |
| `layout --from-dir … --vector … --cdn …` | Hash the media, group it into packs, write the committed layout and the Play pack modules |
| `vector-pack --vector …` | Build the vector book's pack alone (the mushaf's pages), when only the book changes; every other pack stays as it is |
| `tafsir-pack --databases …` | Verify the five approved databases and prepare each book's Play module and Cloudflare archive |
| `publish` | Upload the pack archives the [`quran-cdn`](../quran-cdn/README.md) Worker does not serve yet |
| `stage [--from-dir …]` | Put every Play pack's files where `bundleRelease` packages them |
| `check --from-dir …` | Confirm local media matches the layout byte for byte |
| `fetch-origin --to …` | Download the recordings the recitations were converted from |

Play delivers one on-demand pack for each tafsir, one for the mushaf pages and nine for each
of the first ten reciters, grouping consecutive surahs. The Worker also serves these packs.
Later reciters get ~30 MB packs that only the Worker serves. A reciter keeps where an
earlier layout put it, since moving it would rename its packs. When several reciters are laid out
together, keep each one's files in a folder named after its folder under `quran/audio/`
(`hosary/001.mp3`, …).

Adding a reciter, step by step: [docs/adding-a-quran-reciter.md](../docs/adding-a-quran-reciter.md).

Tests: `python3 -m unittest scripts/test_quran_assets.py`.
