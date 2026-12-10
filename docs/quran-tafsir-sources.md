# Sources for the Android tafsir reader

The owner confirmed publisher permission on 27 November 2026 for distribution of these five works while the app remains free. Private inputs, permission records, generated Arabic corpora and edition comparison reports live under `work/`. The release manifest records checksums for the packaged files. The app credits the selected author or publisher at the point of reading. The glossary has its own credit under either concise commentary.

| Work | Edition used for the free app | How to check it |
|---|---|---|
| التفسير الميسّر | King Fahd Complex developer distribution, v3, `hafs_tafseerMouaser_v3.zip` | The recovered original matches both checksums published by the Complex. Its local SHA-256 is `443a6927dbbf9df0fb63792dc83b83511f7d308f3ec322c9230fbebfe3c69c86`. The XML supplies 6,236 Kufi verse records. The importer preserves the publisher's passage headings and distinct paragraphs. |
| المختصر في تفسير القرآن الكريم | Tafsir Center’s Arabic text as distributed by QuranEnc, edition key `arabic_mokhtasar` | All 6,236 records were compared with the QUL witness. The canonical input SHA-256 is `a9229c1a652cc757a75b31b8bd580783f5bf485d7d8a68d6a854040b1cecfab2`. The private comparison identifies heading differences and the differing wording at K2:87. The reader follows QuranEnc at that location. |
| الميسّر في غريب القرآن الكريم | King Fahd Complex, `MuyassarGhareeb.docx` | The recovered publisher file matches its two published checksums. Its local SHA-256 is `8a7af5decb94ee465b77c0eded05e018c6bf813fc544455bd0faebfcc84a8cb2`. Its 11,385 headwords are checked against the local mushaf. Placement and transmission exceptions are recorded separately. |
| التسهيل لعلوم التنزيل | Ibn Juzayy, OpenITI Tafsir02088, Dar al-Arqam edition. The prefatory basmala section is attributed separately to the JK001480 witness. | The native passage headings give the coverage. The build retains the source attribution and identifies the comparison-edition passage separately. |
| التحرير والتنوير | Ibn Ashur, Tunis 1984, Shamela 9776 transcription distributed by Turath | The native edition contains 11,044 print pages in 30 volumes. The importer uses its headings, print pagination and introduction boundaries. The independent verse-keyed witness is a cross-check on placement. |

The app numbers verses according to its Qaloun mushaf. The build validates the mapping of 6,214 numbered Madani verses to the 6,236 Kufi source keys, including a separate unnumbered basmala in al-Fatiha. Each concise book has its own passage boundaries and reading notes. A reviewer can trace the Hafs words in those notes to the Tanzil witness and the Qaloun words to the app's index. The project records unresolved editorial judgments separately from machine-verified alignments.

The two concise editions supply 6,234 and 6,211 distinct passages respectively. The release includes 2,632 Ibn Juzayy passages, 3,915 Ibn Ashur passages and 114 surah introductions. Each of the 57 al-Muyassar and 56 al-Mukhtasar reading notes links to an identified commentary passage. Both notes at a shared verse use the selected book’s wording. Across the 60 distinct verse locations, 27 link to Ibn Juzayy and 33 to Ibn Ashur.

The glossary displays 11,178 entries at 5,038 Madani verse references. Of the publisher’s 11,385 entries, 198 await a decision about a difference in reading and nine have unresolved placement. Four borderline reading-note decisions for al-Mukhtasar and two for al-Muyassar are recorded in the private editorial evidence.

## Building from the private inputs

The source register for the KFGQPC packages, with retrieval URLs and publisher checksums, is in `work/tafsir-research/authorized/kfgqpc/provenance.json`. The other edition records and comparison reports are under `work/tafsir-research/authorized/`. The owner's permission statement is recorded in `work/tafsir-release/clearance.json`.

From the repository root, compile the private editions and inspect the resulting catalog. The stage manifest in `scripts/quran-data/tafsir-stage.json` pins the approved output by path and SHA-256. After a deliberate edition update, review the new pins and the edition comparison before replacing the tracked manifest.

```powershell
python -B scripts/quran_tafsir/local_release.py --clearance work/tafsir-release/clearance.json --output work/tafsir-release/compiled
```

Each title has its own SQLite database. The same verified bytes are staged in an on-demand Play asset module and in the existing immutable Cloudflare archive. The ZIP hash and length are recorded in `android-app/app/src/main/assets/quran/packs.json`. From the repository root, stage the five approved databases with the following command.

```powershell
python -B scripts/quran_assets.py tafsir-pack --databases work/tafsir-release/compiled/media/tafsir
```

To publish an approved update, use `python scripts/quran_assets.py publish --tafsir-only` with the project's R2 credentials. For an S3 credential scoped to the `tunisian-quran-assets` bucket, the publisher reads `CLOUDFLARE_ACCOUNT_ID`, `R2_ACCESS_KEY_ID` and `R2_SECRET_ACCESS_KEY` from its environment. It can also use a Cloudflare API bearer token with the necessary R2 write access. The uploader uses conditional writes and checks the full public archive against its pinned SHA-256 before marking that pack live. Build the app after publication so its catalog advertises the verified objects.

Google Play installs request the selected book through Play Asset Delivery. If Play reports a book is unavailable, the app requests that book from Cloudflare and keeps using Play for the others. Sideloaded APKs and installs that Play cannot serve use the Cloudflare Worker for all five. The reader shows download progress and supports independent removal in «إدارة التنزيلات». An installed book stays readable offline. Each concise book, the glossary and the commentary behind a reading note can be downloaded separately.

Normal Android builds use the public discovery catalog in `scripts/quran-data/tafsir-catalog.json` and pinned hashes. The raw publisher files and book databases are needed when regenerating the archives. The APK and the base module of the Play bundle carry the discovery metadata. The Play bundle also carries one on-demand module per book. A release bundle build requires staged pack files, which can be reproduced from the verified archives. Users on a Play track gain Play delivery when its signed bundle is uploaded and rolled out.

## Verification on 27 November 2026

All five archives were published to the same Cloudflare Worker that serves newer recitations. An independent download of each public URL matched the length and SHA-256 recorded in the app. Each URL also served a verified HTTP byte range for resumable downloads.

The Play delivery build passed 175 Android tests covering tafsir, pack routing, download controls and recitation playback. Smoke tests opened the real databases from both delivery paths, including offline reopening and independent removal. Google’s `bundletool` validated the release AAB. A simulated Arabic ARM64 install on Android 15 selected the base app and its configuration splits. Each of five independent book requests added exactly one split, whose database matched the corresponding Cloudflare copy. This was verified locally before a Play track rollout.

The on-demand reader passed 97 Android checks, including a fresh-install smoke test with the five real archives. The app began with an empty local library, opened each installed book offline and kept the other works readable after the glossary was removed. A complete comparison of all 570 downloaded chapters preserved the previously approved passages, notes, links and introductions. The five compressed archives total 10,283,913 bytes. The packaged discovery catalog is 5,170 bytes.

The original bundled-edition Android run passed 77 checks on JDK 21, including native RTL rendering at 360 × 800 dp and an offline read of all five titles from the packaged debug APK. The Android tests exercised cross-page memorization protection, TalkBack verse selection, both concise books at the opening basmala, offline reading-note links and download recovery. The data and packaging suites passed 34 Python checks. The debug bytecode register check passed for both large Quran reader methods.

The broader media-script suite has a pre-existing failure in `test_the_book_takes_the_scans_place_with_the_scans_it_does_not_set`. Its fixture supplies a two-page typeset mushaf for a three-page scan list. The same fixture fails in the original checkout. Staging the real packs also exposed 18 missing page records in the existing media manifest. The entries for pages 604–621 were restored from the verified page archive, whose first 603 pages already matched the manifest byte-for-byte.
