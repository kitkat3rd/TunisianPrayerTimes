# Releasing

GitHub Actions builds and signs releases from `main` and publishes APKs to GitHub Releases. For every app,
upload the signed AAB and manage testing and production rollouts manually in Play Console.

## The phone app

### Build once, then upload to Play Console

The Release workflow publishes the APK as the latest GitHub release and keeps the signed AAB as the
`play-bundle` artifact for 30 days. Download and extract that artifact from the workflow run. In Play Console,
open `com.tunisianprayertimes` and upload the AAB to the testing track your testers use.

Every release is built with the `production` report channel, the beta testers' copies included: a promoted
file cannot change its label. The reports dashboard's `beta` filter therefore shows only local builds made
with `android-app/build-aab.sh --beta`.

### Automatic releases

Every push or merge to `main` that changes what goes into the app starts a GitHub release once its tests pass.

1. Android Tests runs on the push (unit, release build, both emulators). If a test fails, nothing is
   released. When it passes, the Release workflow starts for the tested commit. The tests run once for each
   push: Release does not run them again.
2. Release compares the tested commit with the last phone release. If nothing that goes into the app changed,
   it stops and says so in the run's summary.
3. It picks the next version: the name goes up by one (`2.146` → `2.147`) and so does the code.
4. It stages the Quran packs from the CDN and builds the signed APK and the signed AAB.
5. It checks that the AAB's book pack matches the catalog byte for byte, that the APK carries the new
   version, and that the APK, the AAB and the last release share one signing certificate.
6. It attaches the signed AAB to the workflow run.
7. It tags the commit `v<versionName>` and publishes the GitHub release, marked latest: the APK, its R8
   mapping, `SHA256SUMS` and a build provenance attestation. The notes list the pull requests merged since the
   last release.

**What counts as a change to the app:** a file that changed between the last phone release's tag and the
tested commit, in `android-app/`, the shared module and its build files, `build-logic/`, `data/`, the
Islamic dates' public key, or the Quran pack tools and catalogs. Tests, Markdown files, workflows, docs and
the other folders do not count. Because Release compares with the last release, not with the previous push,
the next push that passes Android Tests also releases the changes of a release that failed. To try a failed
release again at once, re-run it, or run Release by hand.

**Skip a release:** put `[skip release]` in the commit message (for a merge, in the merge commit's message).
Android Tests still runs. The next release holds the skipped changes.

**Several pushes close together:** Android Tests stops its run for an older push when a newer push arrives,
so only the newest push is tested and released; its release holds the changes of all of them. One release
runs at a time. While it runs, only the newest tested push waits; it replaces an older waiting one, and its
release holds both changes.

### Releases by hand

**Actions → Release → Run workflow**, on `main`. Use it to choose the version (a jump to `3.0`, say), to add
notes, or to release again at once after a failure. It runs the same steps as an automatic release.

- **versionName**: must be above the last one. Empty: the next one.
- **versionCode**: empty: one above the highest published code.
- **notes**: English text shown above the list of changes.

### Promote to production on Google Play

In Play Console, open the tested release in its testing track and press **Promote release** →
**Production**, then start the rollout.

### Version numbers

- `versionName` is the version people see. It names the tag: `v<versionName>`. The next one is one above the
  highest of the published tags and the default in `android-app/app/build.gradle.kts`.
- `versionCode` must go up with every upload, or Google Play refuses the upload. The workflow keeps it above
  the default in `build.gradle.kts` and above every published release's code, which is part of the APK's file
  name (`TunisianPrayerTimes-<versionName>-<versionCode>.apk`).
- If Google Play already has a code at or above the built bundle's code, run Release by hand with a
  **versionCode** higher than the one in Google Play.
- A local build uses the defaults in `build.gradle.kts` (`appVersionCode`, `appVersionName`). The workflow
  sets the release's version with `-PappVersionCode` and `-PappVersionName`.

### Dry run

A pull request that changes `.github/workflows/release.yml` runs the same build as a dry run. The dry run
signs with a throwaway key and publishes nothing, so a change to the release can be checked before release
day. GitHub reads the trigger that starts Release after Android Tests (`workflow_run`) from the file on
`main`, so a change to that trigger takes effect only after it is merged.

### Verify a downloaded APK

```bash
sha256sum --check SHA256SUMS --ignore-missing
gh attestation verify TunisianPrayerTimes-<versionName>-<versionCode>.apk --repo kitkat3rd/TunisianPrayerTimes
```

### Local builds

`android-app/build-aab.sh` still builds an AAB locally, for example the mosque reports' beta build
(`--beta`) or an unsigned one (`--unsigned`). `android-app/test-asset-packs.sh` installs a build with
locally served packs. Neither publishes anything.

## The TV app

A TV or Mosque Admin push to `main` runs **TV Tests**. After it passes, **TV Release** signs the tested
commit, attaches the TV and Mosque Admin AABs to the run, and publishes both signed APKs in the same
`tv-v<versionName>` GitHub release. Install `MosqueAdmin-github-<versionName>-<versionCode>.apk` on the
admin's phone. The repository's latest release remains the phone app. Installed GitHub editions of
the TV app can install the published release automatically.

Download and extract the signed AABs from the **TV Release** run. Upload each AAB to its testing track in
Play Console, then promote the tested build to production there.

| Workflow artifact | Play Console app |
|---|---|
| `tv-aab-<versionName>` | `com.tunisianprayertimes.tv` (Android TV form factor) |
| `mosque-admin-aab-<versionName>` | `com.tunisianprayertimes.mosqueadmin` |

For an explicit TV version, use **Actions → TV Release → Run workflow** on `main`. Choose a code higher
than any TV or Mosque Admin bundle already uploaded to Play. The next automatic run continues from that code.

The TV GitHub APK must be signed with the certificate pinned in `tv-app/release-certificate.sha256`. The TV app
signs with the phone app's signing secrets, so the file holds the SHA-256 of that certificate
(`CN=Tunisian Prayer Times, OU=Mobile, O=TunisianPrayerTimes, L=Tunis, ST=Tunis, C=TN`), read from the
phone's `v2.143` APK on 18 Dec 2026. A TV build signed with another certificate stops the release: every
installed GitHub build would refuse it.

## One-time setup (repository owner)

These steps need the owner's accounts. The workflows work without them, with the limits noted.

1. **Google Play setup.** Set up each app's testing track in Play Console and give the people who will
   publish releases access to the relevant apps.
2. **The `release` environment.** The build jobs of Release and TV Release run in the environment `release`,
   which GitHub creates on the first release. Under Settings → Environments → release, limit deployments to
   `main`. Do not add a required reviewer: it would stop every automatic release until you approve it. Then
   move the signing secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) into the
   environment, so that only a release run can read them.
3. **Protect `main`.** Add a branch ruleset that requires a pull request and blocks force pushes and
   deletion. Do not make the test workflows required checks yet: they run only when their paths change, and
   a required check that never runs blocks the pull request.

## Decisions

- **Built in CI, not on a laptop.** Every release comes from a clean checkout of a tested commit, with the
  same tools each time, and anyone can check where an APK was built from its attestation.
- **GitHub releases on merge.** Passing tests trigger GitHub releases for app changes on `main`. The
  workflows attach the signed Play bundles to the run.
- **The tests start the release (18 Dec 2026).** Release used to start on the push and run Android Tests
  again, so each push to `main` was tested twice. Now Android Tests tests each push once, and Release starts
  when it passes. A run by hand still runs the tests itself.
- **Manual Play releases.** Upload each app's bundle to its testing track in Play Console and promote that
  bundle to production after testing.
- **Build once, promote the same file (owner, 18 Dec 2026).** Production users get the file the beta testers
  ran, byte for byte: the usual Play practice. The cost: the app writes its report channel at build time
  (`-PmosquePlayBeta`), so every release carries the `production` channel, and the reports dashboard no longer
  shows Play beta testers apart. An earlier design built production again with its own channel; it shipped a
  file nobody had tested.
- **No beta step on GitHub (owner, 18 Dec 2026).** A pre-release that waited for the Play promotion was extra
  work with no use: each release is GitHub's latest as soon as it is built. So the GitHub download can be a
  version that Play still gives only to its beta testers.
- **Pinned actions.** Every action is pinned to a full commit SHA, so a moved tag cannot change what runs.
  Dependabot proposes updates (`.github/dependabot.yml`).
- **`gradle/actions` on v6 (owner, 18 Dec 2026).** v6 makes its caching a proprietary component
  (`gradle-actions-caching`) with its own terms of use. The owner accepted Gradle's Terms of Use for it
  (https://gradle.com/legal/terms-of-use/). The workflows use v6, and Dependabot proposes its updates.
- **Least privilege.** Workflows default to read-only access. Only the job that publishes the release can
  write to the repository, and that job builds nothing.
