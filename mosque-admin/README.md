# تلفاز المسجد · Mosque TV

A standalone Android app for setting up and administering the Tunisian Prayer Times TV display. It uses the TV app's existing settings editor and works over the mosque's local network. Setup can use a phone hotspot.

## Build

- Windows — run `gradlew.bat :app:assembleDebug :app:testDebugUnitTest` from this directory.
- macOS or Linux — run `bash gradlew :app:assembleDebug :app:testDebugUnitTest`.

The two APKs for a rehearsal are the companion at `app/build/outputs/apk/debug/app-debug.apk` and the TV's GitHub debug build at `../tv-app/app/build/outputs/apk/github/debug/app-github-debug.apk`. To test transferring a debug TV APK from the phone, pass `-PtvTestCertificate=<TV debug certificate SHA-256 without colons>` when building the companion. This option is restricted to the companion's debug variant.

The **TV Tests** workflow uploads both APKs together as **mosque-rehearsal-apks**, with the companion configured to accept that run's TV debug certificate. Use the two APKs from the same run. **TV Release** builds the signed Mosque Admin bundle for Google Play. [Release setup](../RELEASING.md#the-tv-app)

The app bundles an index of active mosques derived from the [OpenStreetMap inventory](../data/mosques/README.md). Run `python mosque-admin/update_mosque_catalogue.py` from the repository root to refresh it after updating that inventory. Data © OpenStreetMap contributors, [ODbL 1.0](https://www.openstreetmap.org/copyright).

Before publication, use the signed TV APK from a local file on the phone. The companion verifies the TV release certificate from `tv-app/release-certificate.sha256`. With no file selected, a fresh install opens Google Play on a compatible TV when the listing is available. The companion uses the signed GitHub release when the store route is unavailable, or asks for a file if the release is unpublished.

## Install and pair

1. Open **إعداد تلفاز جديد** on the phone and select the TV's connection method. Follow the device prompts and approve the connection on the TV. Some older Android TV models need a wired or network method from the [installer guide](../tv-app/docs/KIOSK.md). If the TV app is already set up, choose **ربط تلفاز جاهز** to pair it.
2. Once connected, choose the install, update, or setup action shown on the phone. To install a local signed APK, choose **اختيار ملف التطبيق**. After a fresh install, the phone checks the startup and sleep settings. If Google Play opens, complete the install on the TV and verify the version from the phone.
3. Switch off debugging on the TV. To enroll the phone, choose **الإعداد من الهاتف** on a new TV or **لوحة الإدارة من الهاتف → ربط هاتف بتطبيق تلفاز المسجد** in TV settings. Scan the code in the companion and approve the matching code on the TV.
4. On a new screen, the phone starts looking up the location after pairing. Allow location access, review the suggested delegation and mosque name, and edit the name before saving if needed. Use **اختيار الموقع يدويًا** to choose a different location. The lookup runs on the phone and sends only the saved name and delegation to the TV.
5. Review the mosque's iqamah settings. Use **اختبار التشغيل التلقائي** on the phone and restart the TV device. Wait for the timetable without opening the app manually. The TV can confirm an automatic launch on a new boot. A quick test of the TV panel's eco or auto-off timer may also be needed on site.

The foreground location lookup follows the Android app's fused and device-provider rules. In Tunisia, the fix selects the closest [Android prayer-location reference point](app/src/main/assets/prayer-location-centres.json) among the delegations offered by the paired TV. The companion bundles the [same country outline and widened border](app/src/main/assets/tunisia-coverage.json) and uses named active mosques from the [OpenStreetMap inventory](../data/mosques/README.md).

## Administer screens

Linked screens stay in the app. Open one to edit iqamah, announcements, dates, theme, adhkar or other TV settings, or to back up and restore settings files. The TV validates settings changes. Its browser dashboard remains available under **فتح جلسة في المتصفح**.

When the phone gets a recent precise location during setup, the installer can choose to send the saved mosque name and the phone's exact coordinates to the private review inbox. This also works for unlisted mosques. Sharing starts off. Manual setup is local, and pending reports retry when the phone can reach the service.

Deploy the reporting service with support for `mosque_location` before distributing the companion. For a rehearsal against the local service, build the debug companion with `-PmosqueAdminLocalReports=true` and use `adb reverse tcp:8788 tcp:8788` on the test phone. [Mosque reporting inbox](../mosque-reports/README.md)

Open **تحديث التطبيق** on a linked screen. The installed GitHub edition can check its release channel or receive a signed APK from the phone over the paired connection. An APK must be for the installed edition and have a higher version code. The TV may ask for installation approval. A compatible Play build opens the TV's Google Play listing for the update. Older TV builds can use the authorized setup connection to update.

The companion verifies the TV certificate against the pairing QR and keeps the approved credential in Android Keystore-encrypted storage. Each phone is approved on the TV and can be removed from **الهواتف المرتبطة**. ADB is used only during explicitly started installation, recovery, or device configuration. The TV's companion management listener serves approved phones over TLS.
