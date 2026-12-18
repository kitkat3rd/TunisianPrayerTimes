# Releasing

Releases are built, signed and published by GitHub Actions from `main`. Nothing is built or signed on a
developer's computer, and no commit is made for a version bump.

## The phone app

### Cut a release

1. Merge the changes into `main` and wait for its checks to pass.
2. Open **Actions → Release → Run workflow**, on `main`, and fill in:
   - **versionName**: for example `2.147`. The release's tag is `v2.147`.
   - **versionCode**: leave it empty. The workflow takes one above the highest published code.
   - **notes**: what changed, in English.
3. The workflow then:
   1. checks the branch, the version and the notes;
   2. runs the whole of Android Tests (unit, release build, both emulators) on the same commit;
   3. stages the Quran packs from the CDN and builds the signed APK and the signed AAB;
   4. checks that the AAB's book pack matches the catalog byte for byte, that the APK carries the version
      asked for, and that the APK, the AAB and the last release share one signing certificate;
   5. uploads the AAB to Google Play's internal testing track, if Play access is set up (below);
   6. publishes the GitHub release `v<versionName>`: the APK, its R8 mapping, `SHA256SUMS`, and a build
      provenance attestation.
4. In the Play Console, promote the internal release to production.

If Play access is not set up, the run keeps the AAB as its `play-bundle` artifact for 30 days. Download it
from the run's page and upload it in the Play Console.

### Version numbers

- `versionName` is the version people see. It names the tag: `v<versionName>`.
- `versionCode` must go up with every upload, or Google Play refuses the upload. The workflow keeps it above
  the default in `android-app/app/build.gradle.kts` and above every published release's code, which is part of
  the APK's file name (`TunisianPrayerTimes-<versionName>-<versionCode>.apk`).
- Uploads made outside this workflow are not counted. If Google Play already has a higher code, enter a
  higher code in **versionCode**.
- A local build uses the defaults in `build.gradle.kts` (`appVersionCode`, `appVersionName`). The workflow
  sets the release's version with `-PappVersionCode` and `-PappVersionName`.

### Dry run

A pull request that changes `.github/workflows/release.yml` runs the same build as a dry run. The dry run
signs with a throwaway key and publishes nothing, so a change to the release can be checked before release
day.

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

**Actions → TV Release → Run workflow**, on `main`, with a version name and a version code. The workflow runs
TV Tests, builds the Play AAB (kept as an artifact) and the self-updating GitHub APK, and publishes the APK as
the release `tv-v<versionName>`. It does not mark that release as "latest", so "latest" always points to the
phone app.

The GitHub APK must be signed with the certificate pinned in `tv-app/release-certificate.sha256`. That file
does not exist yet. The first TV release stops and prints the certificate's SHA-256, which must then be
committed to that file.

## One-time setup (repository owner)

These steps need the owner's accounts. The workflows work without them, with the limits noted.

1. **Google Play upload.** In Google Cloud, create a service account and download its JSON key. In the Play
   Console, under Users and permissions, invite the service account and give it permission to release to
   testing tracks for this app. Add the JSON as the secret `PLAY_SERVICE_ACCOUNT_JSON`. Without it, upload
   the `play-bundle` artifact by hand.
2. **The `release` environment.** The build jobs of Release and TV Release run in the environment `release`,
   which GitHub creates on the first release. Under Settings → Environments → release, limit deployments to `main`. You can also add
   yourself as a required reviewer. Then move the signing secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
   `KEY_ALIAS`, `KEY_PASSWORD`) and `PLAY_SERVICE_ACCOUNT_JSON` into the environment, so that only a release
   run can read them.
3. **Protect `main`.** Add a branch ruleset that requires a pull request and blocks force pushes and
   deletion. Do not make the test workflows required checks yet: they run only when their paths change, and
   a required check that never runs blocks the pull request.

## Decisions

- **Built in CI, not on a laptop.** Every release comes from a clean checkout of a tested commit, with the
  same tools each time, and anyone can check where an APK was built from its attestation.
- **Run by hand, from `main` only.** The phone and TV releases work the same way. A release is a decision,
  so a push alone never starts one.
- **Internal testing first.** The workflow never sends a build straight to production. A person promotes
  it in the Play Console.
- **Pinned actions.** Every action is pinned to a full commit SHA, so a moved tag cannot change what runs.
  Dependabot proposes updates (`.github/dependabot.yml`).
- **`gradle/actions` stays on v5.** v6 makes its caching a proprietary component with its own terms of use.
  Moving to v6 is the owner's decision, so Dependabot does not propose it.
- **Least privilege.** Workflows default to read-only access. Only the job that publishes the release can
  write to the repository, and that job builds nothing.
