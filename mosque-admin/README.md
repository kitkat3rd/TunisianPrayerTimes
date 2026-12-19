# تلفاز المسجد · Mosque TV

A standalone Android app for mosque admins and volunteers to install and run the Tunisian Prayer Times TV display on any Android TV. It uses the TV app's existing settings editor and works over the mosque's local network, or over a network the phone makes itself where there is no router.

## Build

- Windows — run `gradlew.bat :app:assembleDebug :app:testDebugUnitTest` from this directory.
- macOS or Linux — run `bash gradlew :app:assembleDebug :app:testDebugUnitTest`.

The two APKs for a rehearsal are the companion at `app/build/outputs/apk/debug/app-debug.apk` and the TV's GitHub debug build at `../tv-app/app/build/outputs/apk/github/debug/app-github-debug.apk`. To test transferring a debug TV APK from the phone, pass `-PtvTestCertificate=<TV debug certificate SHA-256 without colons>` when building the companion. This option is restricted to the companion's debug variant.

The **TV Tests** workflow uploads both APKs together as **mosque-rehearsal-apks**, with the companion configured to accept that run's TV debug certificate. Use the two APKs from the same run. **TV Release** publishes the signed `MosqueAdmin-github-*.apk` alongside the TV APK and attaches the signed Mosque Admin bundle for Google Play to the workflow run. [Release setup](../RELEASING.md#the-tv-app)

The app bundles an index of active mosques derived from the [OpenStreetMap inventory](../data/mosques/README.md). Run `python mosque-admin/update_mosque_catalogue.py` from the repository root to refresh it after updating that inventory. Data © OpenStreetMap contributors, [ODbL 1.0](https://www.openstreetmap.org/copyright).

Before publication, use the signed TV APK from a local file on the phone. The companion verifies the TV release certificate from `tv-app/release-certificate.sha256`. With no file selected, a fresh install opens Google Play on a compatible TV when the listing is available. The companion uses the signed GitHub release when the store route is unavailable, or asks for a file if the release is unpublished.

## Install a TV

The installer is a non-technical volunteer, so the app asks one thing per page, shows a drawing of the TV's own screen, and goes on by itself when it sees the step done. The design and its reasons: `docs/mosque-admin-setup-plan.html` (local, not in git).

1. **الشبكة** — one question: is there a router? With a router, the phone and the TV join it. Without one, the phone makes the TV's network by itself (`OwnNetwork` in `PhoneNetwork.kt`): a Wi‑Fi Direct group, which Android documents for devices without Wi‑Fi Direct as an ordinary WPA2 access point. The app chooses its name (`DIRECT-ms-Masjid-NNN`) and an 8-digit password once per phone, so they are the same at every visit: the TV types the password once and joins by itself afterwards. A hotspot already on in the phone's settings is used as it is. When the phone cannot make the group, it falls back to Android's local-only hotspot (automatic too, but Android gives it a new name and password at each start on Android 8–15), then to the phone's settings hotspot. Android asks "nearby devices" (location before Android 13) first; Wi‑Fi or location switched off get a one-tap button and are retried by themselves.

2. **التلفاز** — `TvFinder.kt` lists TVs from Cast, the Android TV remote service, the wireless debugging services and DIAL, and knocks on port 5555 of the phone's own small networks (a /24) while the wizard runs. Knocking finds boxes that allow debugging from the factory and announce nothing; those skip the next step.
3. **التجهيز لمرة واحدة** — drawn, animated pictures of the TV's menus (`TvPictures.kt`) for three menu families (Android TV, Google TV, Amazon's Fire OS) in Arabic, French or English. Amazon devices are detected from DIAL; the person can switch the family by picking the settings page that looks like theirs. The texts never name a brand. After 45 seconds without progress, a fifth picture shows wireless debugging with a pairing code.
4. **السماح** — a picture of the TV's "allow debugging" message; the 32-character key code is under "details". TVs that only offer a pairing code get a 6-digit field; the phone finds the address by itself.
5. **التثبيت** — automatic: download (started when the wizard opens), install, automatic start and no sleep, then the phone links itself through the TV app's `installer-pairing` provider over the same connection, with no second approval on the TV (the person already gave that connection full control).
6. **المسجد** — the phone's location picks the delegation, as before. Then the phone asks the TV app to close developer options (`/companion/close-debugging`, GitHub build with `WRITE_SECURE_SETTINGS`). If the TV cannot, a picture shows the switch to turn off. The setup does not restart the TV to test it (owner, 19 Dec); the autostart step still sets the start after a power cut, and «تجربة التلفاز بعد انقطاع الكهرباء» on a TV's page tests it by hand.

While the setup connection is open the app binds itself to the TV's Wi‑Fi (ADB's sockets cannot name a network), so a mosque Wi‑Fi without internet works while the phone also has mobile data. Downloads still use the phone's default network.

## Admins

All admins are equal. **إضافة مسؤول** asks the TV for a one-time invitation (`/companion/invite`, 10 minutes, one phone) and shows it as a QR code on the phone. The new admin scans it from **الانضمام إلى إدارة تلفاز**, and the TV accepts the phone at once. When the TV is on the network the inviting phone made, the code carries that network on a first line (`WIFI:…`), so the new admin's phone joins it and the TV with one scan, and keeps its name and password with the TV (`SavedScreen.network`). Later, an admin who opens a TV that is nowhere on the phone's networks gets that network made again by the phone, and the TV rejoins it by itself. The scanner also reads a plain Wi‑Fi code. **المسؤولون** lists who is linked and who added whom, and removes a phone.

The TV keeps its own way in: **لوحة الإدارة من الهاتف → ربط هاتف بتطبيق تلفاز المسجد** shows a code that the phone scans, approved on the TV.

To check on real devices: the menu labels in each language, which TVs open port 5555 once USB debugging is on, TVs listing and joining a `DIRECT-` network, phones that cannot make a Wi‑Fi Direct group, and finding the TV on the phone's own network.

The foreground location lookup follows the Android app's fused and device-provider rules. In Tunisia, the fix selects the closest [Android prayer-location reference point](app/src/main/assets/prayer-location-centres.json) among the delegations offered by the paired TV. The companion bundles the [same country outline and widened border](app/src/main/assets/tunisia-coverage.json) and uses named active mosques from the [OpenStreetMap inventory](../data/mosques/README.md).

## Administer screens

Linked screens stay in the app. Open one to edit iqamah, announcements, dates, theme, adhkar or other TV settings, or to back up and restore settings files. The TV validates settings changes. Its browser dashboard remains available under **فتح جلسة في المتصفح**.

When the phone gets a recent precise location during setup, the installer can choose to send the saved mosque name and the phone's exact coordinates to the private review inbox. This also works for unlisted mosques. Sharing starts off. Manual setup is local, and pending reports retry when the phone can reach the service.

Deploy the reporting service with support for `mosque_location` before distributing the companion. For a rehearsal against the local service, build the debug companion with `-PmosqueAdminLocalReports=true` and use `adb reverse tcp:8788 tcp:8788` on the test phone. [Mosque reporting inbox](../mosque-reports/README.md)

Open **تحديث التطبيق** on a linked screen. The installed GitHub edition can check its release channel or receive a signed APK from the phone over the paired connection. An APK must be for the installed edition and have a higher version code. The TV may ask for installation approval. A compatible Play build opens the TV's Google Play listing for the update. Older TV builds can use the authorized setup connection to update.

The companion verifies the TV certificate against the pairing QR and keeps the approved credential in Android Keystore-encrypted storage. The installer phone is linked over the setup connection; other phones join with an admin's one-time code, or with the TV's code approved on the TV. Remove phones from **المسؤولون** on any admin phone or **الهواتف المرتبطة** on the TV. ADB is used only during explicitly started installation, recovery, or device configuration. The TV's companion management listener serves approved phones over TLS.
