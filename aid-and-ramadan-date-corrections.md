# Official Islamic Date Corrections

The phone and mosque TV follow Tunisia’s announced Ramadan and Eid dates. Each device keeps a verified copy for use offline. A maintainer can publish or correct a date without releasing a new app.

## Submit an announcement from a phone

Open **Actions → Publish a date → Run workflow** once the workflow is on the default branch. Select `codex` for development or `main` for a production review. Enter the event, Hijri year, Gregorian date and a link to the original statement or report.

In **read-links** mode the workflow reads the original pages directly. It accepts a statement from Tunisia’s Mufti or a report by TAP or meteo.tn that explicitly gives his decision. For other reporting, supply two independent Tunisian reports of the same decision. A forecast, or two copies of one wire story, cannot establish an announced date.

If a page is temporarily unavailable, choose **reviewed-excerpts**. Copy the exact passage from each original, including its attribution and any wire credit. Confirm the date in Tunis when the original statement was made. Use **mufti-broadcast** if you personally checked a recording of the Mufti speaking on Tunisian national TV or national radio. Enter the recording’s link on the broadcaster’s own site and transcribe his words. The review shows which evidence the workflow could retrieve and which evidence the maintainer transcribed.

**Preview** shows the published and proposed dates. **Request-review** opens a pull request when the date changes. Before merging, open the cited sources and verify the decision, country, event, year and date. A human merge into `main` starts publication. GitHub Actions needs permission to create pull requests.

Use `dhul_hijja_start` when the statement gives the first day of the month. The form shows the resulting Eid date nine days later. Use `eid_adha` for an explicit Eid date. Choose `correct` to move a known date. For `withdraw`, enter the previously published date. Choose `entry-error` if our entry was mistaken. Explain the error and cite the merged project pull request that set the date, the lunar forecast used in error, or sufficient evidence of a different decision. Use a correction when the replacement date is known. Choose `mufti-retraction` only when a source explicitly reports that the Mufti withdrew the earlier decision. Copy the passage that establishes the withdrawal. A withdrawal removes our entry and leaves the event pending. Older devices can retain the previous date.

## What each device downloads

The three fields are `ramadanStart` (the first fast), `eidFitrDate` (the first day of Shawwal), and `eidAdhaDate` (the tenth day of Dhul Hijja). Each field holds a Gregorian date or an explicit `null` while the decision is pending. Maintainers review the source records under `data/official-islamic-dates/`. The publication workflow signs a complete record for each year at the following address.

```text
https://kitkat3rd.github.io/TunisianPrayerTimes/data/official-islamic-dates/v2/{year}.json
```

The app verifies the signature with a public key included in the build. It checks the year, the dates and their spacing before replacing the saved record. A correction or withdrawal needs a higher revision. A delayed response, damaged record or conflicting copy at the same revision leaves the last verified dates available offline. When upgrading from a version that downloaded unsigned dates, the app starts from trusted bundled data or a verified download.

Pages also serves the original yearly JSON and `ramadan-override-{year}.json` for older clients. Some of those clients keep a previous date after a withdrawal. Publish the correct replacement date when it is known. Phone release `v2.143` points to the former host and needs an app update.

## Announcement windows and estimates

The detector and the apps use Umm al-Qura as a starting point. A confirmed month starts on the declared date. A later month returns toward the baseline as soon as a 29- or 30-day month allows. A confirmed first fast limits Eid al-Fitr to 29 or 30 days later. For Eid al-Adha the watch starts around the first day of Dhul Hijja, nine days before Eid.

Devices watch from three days before the earliest expected month start through the day after the last possible event date. They can refresh a known date hourly during the watch and a stale record daily outside it. Failed requests back off. Background work on the phone saves the verified record and reconciles future alarms. The TV uses its corrected clock. A successful download can still contain a pending event.

The phone shows estimated Eid times for planning. Eid silence requires an announced date or a user’s choice for that prayer and date. The TV likewise needs an announced date or a deliberately set mosque date before it announces a definite prayer time. Dismissing a TV reminder allows a later national announcement to take effect. The evening Isha prayer follows the next civil day. A user's explicit Isha end takes precedence over the Ramadan default of 90 minutes. A correction can change upcoming prayers while an active prayer keeps its agreed end.

## Set up signing before the first production release

This project’s production public key is in `config/islamic-dates-public.pem`. Its SHA-256 fingerprint over the DER public key is `94ad75beed7aec32c93b7b5e815b07e64f0546112914f616a9e8b8de3774a821`. The matching secret is a repository secret since 21 December 2026, because a private repository on GitHub’s Free plan cannot read environment secrets. The Pages workflow signs only on `main`. For a new installation, generate an EC P-256 key pair in protected storage outside the checkout. Have another maintainer review the public key before distributing the apps.

```sh
openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out date-signing-private.pem
openssl pkey -in date-signing-private.pem -pubout -out islamic-dates-public.pem
```

1. Place the public PEM at `config/islamic-dates-public.pem` and include it in the release through normal review.
2. Set the repository secret `ISLAMIC_DATES_SIGNING_KEY_PEM` to the private PEM, and retain a secure backup outside the repository. The detector and review jobs only need public data.
3. After the approved merge to `main`, check the Pages run. It verifies that the signing key matches the app’s public key, validates revision history and reads the output back from the public site. Verify a known year such as 1447 on an updated device.
4. Use the same key for app releases. Replacing the verification key requires a coordinated app and feed update so installed devices can verify subsequent dates.

## Rehearse delivery

The rehearsal uses hypothetical **1448** announcements solely in a test feed. Generate a separate test key pair outside the served directory. Use the command below with that pair and an empty output directory. The helper runs the manual entry command to prepare each change, signs it with the publication code and checks the result. It also prepares a stale response and a damaged signature.

```sh
python -B scripts/rehearse_lunar_dates.py --output /path/to/test-feed --test-public-key /secure-test-dir/public.pem --test-private-key /secure-test-dir/private.pem
python -m http.server 60139 --bind 127.0.0.1 --directory /path/to/test-feed
```

A rehearsal build trusts the **test public key**. Use an isolated app ID and a clock in the test app. Through an ADB reverse tunnel, serve the phone and TV each phase at `/{phase}/data/official-islamic-dates/v2/1448.json`. On both devices, keep the app’s own settings separate from those of the installed release.

| Phase | Expected result |
|---|---|
| `empty` | Revision 1 leaves the events estimated. The phone displays an Eid prayer time and the TV can prompt its administrator. |
| `confirmed` | Revision 2 confirms the estimated 9 March 2027. With silence enabled, the phone schedules the Eid window. The TV can show its definite prayer notice. |
| `corrected` | Revision 3 moves Eid to 10 March. Future alarms and notices follow the new date. |
| `stale` and `invalid` | The earlier revision and the damaged signature leave the accepted date intact. |
| `withdrawn` | Revision 4 returns Eid to an estimate. Automatic future Eid alarms and definite notices are removed in the absence of a local choice. |

Stop and restart each test app with the feed unavailable. Check the retained revision, actual phone alarms and TV notice. Repeat with an explicit local date and a dismissed TV reminder. Record the time the form produces the change, the time the test feed serves it and the time each device accepts it. An offline device can only accept a new date after reconnecting.

The offline regressions run with `python -B -m unittest discover -s scripts -p "test_lunar*.py"`. The shared JVM tests replay the historical dates and test signed records and restarts. The Android and TV suites exercise alarms, the evening prayer, estimate labels and administrator choices. [Independent monitoring and alert rehearsal](monitor-islamic-dates.md)
