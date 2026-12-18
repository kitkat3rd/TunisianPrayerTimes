# 🕌 Tunisian Prayer Times

[![Android Tests](https://github.com/kitkat3rd/TunisianPrayerTimes/actions/workflows/android-tests.yml/badge.svg?branch=main)](https://github.com/kitkat3rd/TunisianPrayerTimes/actions/workflows/android-tests.yml)
[![Shared JVM Tests](https://github.com/kitkat3rd/TunisianPrayerTimes/actions/workflows/shared-jvm-tests.yml/badge.svg?branch=main)](https://github.com/kitkat3rd/TunisianPrayerTimes/actions/workflows/shared-jvm-tests.yml)
[![TV Tests](https://github.com/kitkat3rd/TunisianPrayerTimes/actions/workflows/tv-tests.yml/badge.svg?branch=main)](https://github.com/kitkat3rd/TunisianPrayerTimes/actions/workflows/tv-tests.yml)

Fetches daily prayer times for **every delegation in Tunisia** from the [Institut National de la Météorologie](https://www.meteo.tn), stores them as CSV files compatible with [mawaqit.net](https://mawaqit.net), and serves them through a static web app and an Android app. Also includes a Qaloon Quran recitation recognition pipeline.

🔗 **Live site:** hosted on GitHub Pages (`docs/`)
📱 **Android app:** [Download APK from Releases](https://github.com/bsafwen/TunisianPrayerTimes/releases)

---

## Features

| Feature | Description |
|---------|-------------|
| **Data ingestion** | Scrapes Fajr, Sunrise, Dhuhr, Asr, Maghrib & Isha for all 24 gouvernorats and their delegations |
| **CSV export** | Generates per-month CSV files in Mawaqit format, downloadable as a ZIP |
| **Prayer calendar** | Interactive monthly calendar view in the browser |
| **Mawaqit push** | Push prayer times directly to mawaqit.net from the browser via a Cloudflare Worker proxy |
| **Android app** | Auto-silence phone during prayer times with per-delegation schedules, GPS auto-detect, boot reschedule; prayer times computed on-device with [INM's formula](scripts/prayer_formula/README.md) |
| **Qaloon model** | Fine-tuned Whisper ASR model for Qaloon (Nafi' riwaya) Quran recitation |
| **Qaloon app** | Android app for on-device Qaloon recitation recognition with word-level error detection |
| **Voice contributions** | Cloudflare Worker API for recording and storing Qaloon ayah readings (R2 bucket) |
| **CI/CD** | GitHub Actions for automated data ingestion, builds, tests, and Android releases |
| **Incremental updates** | Only fetches missing days; supports partial-year and repair modes |

---

## Project Structure

```
├── scraper/              # Data ingestion (TypeScript / Bun)
│   └── src/              # index.ts, api.ts, csv.ts, config.ts, types.ts
├── docs/                 # GitHub Pages static site
│   ├── index.html        # Arabic RTL web app
│   ├── app.js            # Delegation search, download, calendar logic
│   ├── mawaqit-push.js   # Push-to-mawaqit UI logic
│   ├── style.css         # Styles
│   ├── gouvernorats.json # Delegation list (Arabic + French + English)
│   ├── csv/              # Generated prayer-time CSVs (per delegation/year/month)
│   ├── privacy-policy.html
│   ├── qaloon-data-collection.md
│   └── qaloon-model-plan.md
├── android-app/          # Android prayer times app (Kotlin / Compose)
│   └── app/src/main/     # Auto-silence, GPS locate, boot reschedule
├── multiplatform/        # Shared Kotlin code for phone and TV
│   └── shared/           # Models, parsers, theme, strings, and tests
├── qaloon-model/         # Whisper fine-tuning pipeline (Python)
│   ├── scripts/          # 30+ scripts: download, segment, train, evaluate
│   └── data/             # Audio segments, metadata, text references
├── qaloon-app/           # Qaloon recitation Android app (Kotlin + C++ Whisper)
├── worker/               # Cloudflare Worker — mawaqit proxy + contributions API
├── quran-cdn/            # Cloudflare Worker — serves the Quran media packs from R2
├── .github/workflows/    # CI/CD: tests, the phone and TV releases, Pages, data jobs (see below)
└── RELEASING.md          # How a release is built, checked and published
```

---

## Getting Started

### Scraper

#### Prerequisites

- [Bun](https://bun.sh/) (recommended) or Node.js ≥ 18

#### Install & Run

```bash
cd scraper
bun install

# Fetch the current year for all delegations
bun src/index.ts
```

#### Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `YEAR` | current year | Year to fetch |
| `CONCURRENCY` | `1` | Number of parallel requests |
| `DELAY_MS` | `1000` | Delay between requests (ms) |
| `DOCS_DIR` | `./docs` | Output directory for CSVs |
| `PARTIAL_YEAR` | `0` | Set to `1` to only fetch completed months |
| `REPAIR` | `0` | Set to `1` to re-fetch rows with empty prayer fields |
| `CHECK` | `0` | Set to `1` to scan CSVs and report problems without writing |

Example:

```bash
YEAR=2026 CONCURRENCY=3 DELAY_MS=500 bun src/index.ts
```

---

### Android App

Requires the Android SDK and JDK 21 (CI uses Temurin 21).

```bash
cd android-app
./gradlew assembleDebug                              # Debug APK
./gradlew assembleRelease -PunsignedRelease=true     # Release APK (R8), unsigned
```

Signed releases are built by the Release workflow, not on a developer's computer: see [RELEASING.md](RELEASING.md).

#### Quran pages and recitations

The mushaf page scans and the recitations are in neither git nor the base app. Recitations are
64 kbps mono MP3 at a constant bitrate (Al-Husary's Qaloun recitation is about 1.1 GB), made from
the published recordings by `scripts/quran_assets.py convert`. The script groups the media into
packs, described by `android-app/quran-assets/manifest.tsv` and the app asset `quran/packs.json`:

- The page scans and the first ten reciters (9 packs each) are Play Asset Delivery packs, one
  Gradle module each under `android-app/quran-packs/`. Google Play installs receive them through
  Play when the reader needs them.
- The [`quran-cdn`](quran-cdn/README.md) Worker serves every pack. Installs from elsewhere (the
  GitHub APK, Android Studio runs) download all of them from it; Play installs download only the
  reciters after the tenth from it.

```bash
python3 scripts/quran_assets.py stage   # fetch every Play pack into android-app/quran-packs (cached in ~/.cache/quran-assets)
cd android-app
./gradlew bundleRelease                 # the AAB carries every Play pack; refuses to run until they are staged
./test-asset-packs.sh                   # install with locally served packs (bundletool --local-testing)
```

`assembleRelease` builds the APK without any pack. The Release workflow stages the packs from the
CDN and builds both: the APK for GitHub Releases and the AAB for Google Play.

To add a reciter, follow [docs/adding-a-quran-reciter.md](docs/adding-a-quran-reciter.md).

**Key capabilities:**
- Prayer times computed on the device with INM's formula ([scripts/prayer_formula](scripts/prayer_formula/README.md)), matching meteo.tn to the minute for any year
- Auto-silence / Do Not Disturb during prayer times
- GPS-based delegation auto-detection
- Reschedules alarms on device boot
- Battery optimization exemption for reliable scheduling
- Onboarding wizard for first-time setup

---

### Qaloon Model

Fine-tunes OpenAI Whisper on Qaloon recitation audio (~110+ hours target). See [qaloon-model/README.md](qaloon-model/README.md) for the full pipeline.

```bash
cd qaloon-model
pip install -r requirements.txt
```

Data sources: EveryAyah.com, MP3Quran.net, Archive.org, user contributions via the worker API.

---

## Web App (GitHub Pages)

The `docs/` folder is a self-contained static site:

- **Autocomplete search** — find any delegation by Arabic or French name
- **Year selector** — pick from available years
- **ZIP download** — downloads all 12 monthly CSVs for the selected delegation/year
- **Prayer calendar** — browse prayer times month by month in a table
- **Mawaqit push** — authenticated push to mawaqit.net via Cloudflare Worker

To serve locally:

```bash
cd docs && python3 -m http.server 8000
```

---

## Cloudflare Worker

The `worker/` directory contains a Cloudflare Worker with two roles:

1. **Mawaqit proxy** — avoids CORS issues for browser-based prayer time uploads to mawaqit.net
2. **Qaloon contributions API** — accepts and stores user-recorded ayah audio in Cloudflare R2
   - `POST /api/contribute` — upload a WAV recording
   - `GET /api/contribute/list` — paginated index of contributions
   - `GET /api/contribute/download?key=…` — stream a single recording
   - `GET /api/contribute/stats` — contribution metrics

See [worker/README.md](worker/README.md) for deployment instructions.

---

## CI/CD

| Workflow | Trigger | Purpose |
|----------|---------|---------|
| `android-tests.yml` | Push to `main`, pull request | Unit tests (Robolectric), the release build (R8, lint), instrumented tests on emulators (API 26, 34) |
| `shared-jvm-tests.yml` | Push to `main`, pull request | Shared Kotlin tests and prayer formula reference checks |
| `tv-tests.yml` | Push to `main`, pull request | TV app build, unit tests and Play policy checks |
| `islamic-date-tests.yml` | Push, pull request | Ramadan and Eid date publisher and monitor tests |
| `release.yml` | Android Tests passed on a push to `main` that changed the app since the last release (beta), manual (production) | Phone release: version, tests, signed APK + AAB, tag, Google Play, GitHub release ([RELEASING.md](RELEASING.md)) |
| `tv-release.yml` | Manual, from `main` | TV release: tests, signed AAB + self-updating APK |
| `pages.yml` | Push to `main` | GitHub Pages with the signed Islamic date records |
| `check-islamic-dates.yml`, `publish-islamic-date.yml`, `notify-islamic-date-health.yml` | Schedule, manual | Ramadan and Eid date checks, publication and alerts |
| `ingest.yml` | 1 January, manual | Fetch the new year's prayer data and commit the CSVs |
| `workflow-lint.yml` | Push to `main`, pull request | actionlint on every workflow |

Every action is pinned to a full commit SHA; Dependabot (`.github/dependabot.yml`) proposes updates.

---

## Ramadan and Eid dates in Tunisia

The Mufti of Tunisia announces the first day of Ramadan and the dates that determine Eid al-Fitr and Eid al-Adha. A maintainer reviews the announcement before publication. The phone and mosque TV show estimated dates while they wait. An Eid silence window or a definite mosque prayer notice requires an announcement or an explicit local choice.

The apps download signed yearly records and keep the last verified version for offline use. A newer record can correct or withdraw a date. [How to publish and correct dates](docs/aid-and-ramadan-date-corrections.md)

---

## Data Source

All prayer times are sourced from the **Institut National de la Météorologie** (meteo.tn) via their public API:

- Prayer times endpoint: `https://www.meteo.tn/horaire_gouvernorat/{date}/{gouvernoratId}/{delegationId}/`
- Sunrise/sunset endpoint: `https://www.meteo.tn/lever_coucher_gouvernorat/{date}/{gouvernoratId}/{delegationId}/`

---

## Privacy

The calendar checks GitHub Pages around an announcement and refreshes stale dates when connectivity returns. Prayer times are computed on the device from bundled delegation data (see [`scripts/prayer_formula`](scripts/prayer_formula/README.md)). See [`docs/privacy-policy.html`](docs/privacy-policy.html) for the full privacy policy.

---

## License

ISC