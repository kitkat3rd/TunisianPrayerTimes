# Ramadan and Eid detection: review round 2 (2026-11-10)

Written by Claude. Round 1 is `RAMADAN_DETECTION_REVIEW_2026-11-08.md`. This document corrects it where it was wrong and adds what round 2 found. It also replaces round 1's section 6 (solutions) and section 7 (test plan).

- **How round 2 worked:** a workflow of independent agents.
  - Thirteen reviewers each took one slice of the code and ran probes against the real compiled shared module and the real Python script.
  - Two or three skeptics then tried to refute each finding.
  - Separate agents re-checked every round-1 finding, checked 12 rows of the history table against Tunisian sources, criticised each proposed fix and the test plan, and looked for parts nobody had covered.
  - The first run stopped when the weekly usage limit was reached; the resumed run finished the rest.
  - I then checked the most important claims myself and ran the existing test suites.
- **Evidence:** in `D:\Workspace\TunisianPrayerTimes\research-2026-11-10\ramadan-review-round2\`, outside the repository because C: is nearly full. See its `README.md`.
  - `probes\`: the agents' probe programs and outputs, without compiled files.
  - `workflow\`: the workflow's script, journal and raw result.
  - `my-checks\`: my own checks, digests and test logs.
  - Round 1's evidence stays in `test-data-local/research-2026-11-08/ramadan-detection/`.
- **Doubt:** these are findings and judgments, not proven facts. Numbers are what a tool reported, with the method named. Where a claim rests on one agent's work that I did not repeat, the text says so.

## 0. The short version

1. **What runs is not what round 1 reviewed.**
   - The latest phone release, v2.143, is the `main` branch (commit 73738e62e, 7 September 2026). It predates `TunisianHijriCalendar` and the bundled-dates plugin, and it also downloads from the dead `bsafwen.github.io` address.
   - The GitHub date check that runs every evening is `main`'s workflow with `main`'s detector.
   - Round 1 reviewed `codex`, which is 425 commits ahead of `main` and 185 behind (GitHub's compare), and unreleased. The TV app has never been released.
2. **The deployed date check is broken in three more ways.**
   - `main`'s workflow can no longer open a new PR. I confirmed this: `gh pr view automation/ramadan-aid-overrides` returns the long-merged PR 20 with exit code 0, so a detection would edit that merged PR.
   - GitHub now starts its evening runs hours late: a median of 131 minutes by my recount; on 9 November the first run started 7 h 15 min late.
   - GitHub's 60-day inactivity rule has already switched it off once (August–September).
3. **The account rename broke downloads and the TV's self-update on 4 November.** No announcement has been lost yet. The first event at risk is Ramadan 1448, whose polling window opens on 5 February 2027.
4. **The next Eid al-Fitr is likely the hard case.**
   - By an agent's astronomy computation (Meeus; I did not repeat it), the moon will be about 7.8 hours old at Tunis sunset on 8 March 2027. In the two similar years, Fitr 1440 (8.5 h) and Fitr 1446 (6.7 h), Tunisia completed Ramadan.
   - So Eid al-Fitr 1448 is probably Wednesday 10 March 2027, one day after Umm al-Qura's Tuesday 9 March. That is my expectation, not a fact; the Mufti decides.
   - Today's code would then show the wrong Eid. The TV would announce "Eid prayer tomorrow" from Maghrib on 8 March, and phones would silence the Eid prayer on 9 March.
5. **The reviewed code has more ways to be wrong with confidence than round 1 found.**
   - The phone silences an estimated Eid as if it were announced. The TV announces tomorrow's Eid prayer from Maghrib, on an estimate.
   - The TV's «تأكيد» button pins an estimate above the later announcement.
   - The carry rule also starts from the admin's own dates.
   - The detector cannot ground the usual "crescent not seen" announcement. It reads «اليوم» as the event day, and it files Kapitalis, Tuniscope and every Bing item as untrusted.
   - The detector can accept two forecast articles as the Mufti's announcement if the model labels them that way. I re-ran this probe myself.
   - Section 3 has all 27 items. None of the 54 findings was refuted.
6. **What I would do.**
   - **This week:** owner actions that need no app release (section 4.1).
   - **By about 24 January 2027:** one release from `codex` that changes the download format while that is still free, removes the carry rule, and makes the TV and phone act sensibly inside the "Umm al-Qura day or the next" band.
   - **Announcement nights:** a person publishes the date from a phone minutes after the televised announcement, and the detector acts as the backup.

## 1. Corrections to round 1

| Round 1 said | What round 2 found | Evidence |
|---|---|---|
| The review covers "the current" code. | It covers `codex`. Released v2.143 = `main` (73738e62e) has an older design: no `TunisianHijriCalendar.kt`, no bundled dates (`BundledDataPlugin` is absent), `BASE_URL` also `bsafwen.github.io`. The scheduled check runs `main`'s workflow and detector (47 KB against `codex`'s 67 KB). | `git show v2.143:...`, `gh api compare/main...codex`, `gh api contents?ref=main` (my checks) |
| F1: rename date unknown; Firebase would date it. | Renamed on 2026-11-04. Actions logs say `bsafwen/TunisianPrayerTimes` up to 03:07Z and `kitkat3rd/...` from 22:42Z, and the account was updated at 07:05Z. The whole account was renamed (the kymo repository too). No window has opened since, so nothing has been lost. Firebase cannot date it: 1448 and 1449 return 404 everywhere because they were never published, and the TV has no analytics. | recheck F1 |
| S1.1: the TV self-update "works today through the redirect". | It is broken. `GithubReleases.kt:69` keeps an asset only if its URL starts with `https://github.com/bsafwen/TunisianPrayerTimes/releases/download/`. The API now returns `kitkat3rd` URLs, so 0 of 120 assets pass. This is latent only because no `tv-v` release exists. | recheck F1, critique S1 |
| F1: other references to the old name. | Also `tv-app/docs/INSTALL_AR.md:427`: the TV privacy-policy URL, a 404 on both hosts (never deployed). README release links still work through the redirect. | recheck F1 |
| F2: "any well-formed JSON"; "until the app's data is cleared". | Looser: any HTTP 200 body whose text matches the regexes, HTML included. With the bundled 1447 anchor, a downloaded 1448 Ramadan can move −5 to +4 days. Ties go to the incoming record and `Instant.MAX` parses, so an update could repair a poisoned device, once the address no longer points at the attacker. The saved keys are excluded from backup, and a reinstall does not restore them. Admin dates protect only the events the admin set. Exposure is small: 32 downloads of v2.143, and nobody had claimed the name on 2026-11-08. | recheck F2 |
| S1.2: register a free second `bsafwen` account. | GitHub's terms, as two agents recall them, allow one free personal account per person. A free organization named `bsafwen` holds the name compliantly. Holding it keeps only the github.com repository redirects; `bsafwen.github.io` stays a 404. Unchecked here: please read GitHub's terms. | critique S1, recheck F2 |
| F3: the detector's INM rule gives 26 May; "the current script could publish only the wrong Adha date, or none". | True of `codex`'s detector. `main`'s detector, the one that runs, gives 27 May on the same saved page, by luck: it takes the latest date in the visibility windows, and a map caption says 17 May. `main`'s also gives 19 February for Ramadan 1447, from INM's forecast published 13 days early: the forecast-as-official problem remains. The regression is commit 97f670b54 (2026-09-08). | finder workflows-delivery #4, recheck F3 |
| F3: the rule ignores where the crescent is seen. | Confirmed and sharpened. The rule's quote stops at the Arabic comma, and the place is in the next clause. INM names three regions: north-west Canada, south-east Alaska and the central North Atlantic. The page also says that on 16 May the conjunction comes after sunset in every Tunisian city; the rule drops that sentence because it has no «هلال/رؤية» word. The wrong date is exactly the script's tabular centre, so its ±4-day guards cannot catch it. | recheck F3 |
| F3: INM's Dhul Hijja report came "about 2 days early". | About 31 hours before sunset on the 29th (page footer 15/05/2026 11:57). | recheck F3 |
| F3: one detection, PR 20, at 20:18. | PR 20 came from a manual `workflow_dispatch` you started two minutes after pushing a fix. Every scheduled run before it (#1–#65, 1–17 May) failed, including the four on 16 May, the night of the announcement. The schedule has never opened a PR. | recheck F3b |
| F3: runs start a median 65 min late (p90 137, max 269). | Wrong method: I timed each run from the nearest earlier cron time, which wraps around the 2-hour spacing. 99 of 102 evenings had exactly four runs, so each run belongs to one cron time. Recounted that way: median **131** min, p90 239, max 387. Monthly medians: June 26, July 63, September 143, October 187, November 253. The 18:30 Tunis run starts around 21:00 at the median. | my recount; recheck F3b; two finders agree |
| F3: the August–September gap: "I guess it was off and then re-enabled". | It matches GitHub's 60-day inactivity disable for public repositories almost to the hour: last push 4 June 19:59Z, last run 3 August 20:40Z, re-enabled 8 September. It runs today because pushes continued (last push 9 November). | recheck F3b, finder workflows-delivery #2 |
| F4: 44/52 against 38/52, from my own model of the rule. | Confirmed with the real class (an exact replica matched it on 4,000 random scenarios). The carry also fires from the **admin's manual dates**, so an offline TV whose admin types the Mufti's date gets both Eids a day late. It also moves the Adha estimate during Ramadan. In all, it changed an estimate in 10 knowledge states and was wrong in all 10. With the carry, only 46/52 true dates fall in [estimate, estimate+1]; without it, 52/52. | finder calendar-core #1, tv-admin-dates #2, tests-audit #2, recheck F4 |
| S3.1: one test changes; "the next Umm al-Qura month has 30 days". | Eight tests assert the carry (listed in 4.2 B1). The 30-day month is the one that begins on the announced day; the conclusion stands. "Plain Umm al-Qura" needs "as close as 29/30-day months allow": 1448 is a forced year (Umm al-Qura's Ramadan has 29 days). | critique S3, recheck F4 |
| F5: an online TV never asks. | Holds. The gate is in two places: `pending`'s online argument, and the dates page's own `remember { !isOnline }`, which decides whether «تأكيد» exists. S4.2's "fresh fetch" rule would still stay silent when the fetched file lacks the event. | recheck F5, critique S4 |
| F6: a corrected file reaches only phones that open the Hijri calendar screen. | Partly wrong: the same reload runs from the date row on the default Prayer tab, so an open phone gets a correction within seconds. The poller also re-fetches the whole year in a later event's window, which makes a Ramadan correction four weeks late and an Adha correction never. A new release's bundle also carries it. The script's refusal is silent (exit 0, no PR), and an unmerged pending PR blocks a correction too. | recheck F6, finder phone-ui-reminders #2 |
| F7: the Eid window **and the 90-minute Isha** depend on announcement night. | The Isha part is wrong: the 00:01 pass applies the 90 minutes from the estimate, and the real eve got it in 17 of 17 years. The Eid windows do depend on it. Worse than said: a process that survived turns every later background start into a no-op (`if (pollingExecutor != null) return`), and the executor's hour counts awake time only. | finder phone-silence-isha #4, recheck F7 |
| F8: 90-minute Isha on the evening of Eid. | On **two** evenings without tarawih: Eid night (the last Ramadan day) and the evening of Eid. The badge is untrue in more cases: Isha already 90 or more, a fixed clock end, Isha's switch off, an Isha edit during Ramadan. | recheck F8, finder time-semantics #3, phone-silence-isha #2 |
| F9: no user-visible effect found. | One small one: on a phone whose zone is not Tunis's, the 90-minute Isha can move by one evening. The badge changes at the device's midnight. The store and checker already use Tunis's date; only their year is Umm al-Qura's. | recheck F9F10, critique S6 |
| F10 and 7.6: a canary expecting HTTP 200 for this year and next. | It would fail every day: no 1448 or 1449 file exists on any host. Publish all-null files first (4.1 W4). | recheck F9F10, critiques S6, T1, T2 |
| Section 5: "a missing field never erases an announced date" is a strength. | It is also why a wrong published date cannot be withdrawn: reverting the file makes a 404, and devices keep the date. | finder store-merge #1 |
| Section 7: only three days a year are known; compare every feature with a truth run; generate the contract fixture by running the script. | The anchors fix whole months: 1,517 of the 6,378 days of 1430–1447 are non-estimated. A truth run shares the code's logic bugs, so hand-written behaviour rules are needed too. The contract fixture is already generated by the script. What no test reads is the committed data file. | critiques T1, T2, finder tests-audit #5 |
| Section 4: 40 Tunisian-sourced rows. | All 12 spot-checked rows were confirmed. The 8 rows where Tunisia was a day after Umm al-Qura now all rest on Tunisian articles that an agent opened; two of them (Ramadan 1439, Adha 1436) were foreign-only before. Six other rows also gained opened Tunisian sources. | history check |

## 2. What I ran

- **Detection script tests:** `python -B -m unittest discover -s scripts -p "test_lunar*.py"` gave 68 tests, all passed.
- **Shared-module tests:** `./gradlew :shared:javaTest` (JBR 21) ran 569 tests: 1 failed, 1 skipped.
  - The failure is outside this topic: `DhikrCitationsTest.everyCatalogCitationKeepsItsNumbers`, an adhkar citation (probably from other work in progress).
  - All 204 tests in the Ramadan, Eid, Hijri, fasting, official-date and banner suites passed.
- **Phone unit tests** (`:app:testDebugUnitTest` with `--tests`): the 10 Ramadan- and silence-related suites ran 219 tests, all passed. They were `BootReceiverTest`, `EidDefaultTimeTest`, `PlacePrefsTest`, `PrefsManagerTest`, `RamadanDetectorTest`, `SilenceArmingSnapshotTest`, `SilenceSchedulerIntegrationTest`, `SilenceVerifyWorkerTest`, `WakeAndPrefsBugsTest` and `HijriCalendarUiTest`. 10 November is not a polling-window day, so they made no live request (see 3.6).
- **TV unit tests** (`:app:testPlayDebugUnitTest` with `--tests`): 9 suites, 144 tests, all passed. They were `DashboardTest`, `AdminPagesTest`, `AnnouncementsAndNoticesTest`, `DisplayWindowsTest`, `IslamicDatesPageTest`, `MainScreenModelTest`, `MasjidWithoutJumuaTest`, `SettingsChangeLinesTest` and `UsbSettingsInboxTest`.
- Passing tests show little here: several of them pin the behaviour this review calls wrong (3.1 #1, 3.6).
- **My own checks of round-2 claims:**
  - `main`'s workflow PR lookup (`gh pr view` returns merged PR 20, exit 0).
  - What v2.143 contains.
  - The delay recount.
  - `release.sh`'s change test: only `android-app/` counts.
  - The TV confirm button and Eid notice code.
  - Google News editions: `TN:ar` redirects to `EG:ar`, and `TN:fr` to `FR:fr`.
  - The workflow is active, and its latest runs.
  - The code behind 3.1 #1 (the admin dates feed the carry), 3.3 #1 (the exact-day Eid silence) and 3.5 #2 (the Bing parsing).
  - Two of the agents' detector probes, re-run offline against the real script (3.5 #3 to #5). I read them first; they stub every fetch.

## 3. New findings (round 2, verified)

- **How they were checked.**
  - The 13 reviewers reported 54 findings. Two skeptics checked each one: one tried to reproduce it, one judged its impact. A third looked for an existing guard on the high ones.
  - None was refuted. The completeness pass found no area left uncovered.
- **How they are listed.**
  - I merged them by hand into the 27 items below.
  - Where a skeptic rated a finding lower than its reviewer, I use the skeptic's rating.
  - "calendar-core #1" names the reviewer's slice and number. The probes and their outputs are in the evidence folder.
- **What I checked myself:** see section 2. Everything else rests on the agents' probes, which I did not repeat.
- Findings that correct round 1 are in section 1; the items below say only what is new.

### 3.1 The estimate

1. **The carry rule, scored on the real class: high.** (calendar-core #1, tv-admin-dates #2, tests-audit #2, tv-display-flow #2, phone-silence-isha #3)
   - **Score.** The real `TunisianHijriCalendar` gets 38 of 52 events right, against 44 for plain Umm al-Qura. (An exact replica matched the class on 4,000 random scenarios.) All 6 predictions the carry changed were wrong, each one day after Tunisia's date: Eid al-Fitr 1434, 1435, 1439 and 1447, and Eid al-Adha 1440 and 1446.
   - **The admin's dates feed it too.** Line 150 puts them into the same anchor map that line 199 reads.
     - On an offline TV whose admin entered only Ramadan, it gets 22 of 34 Eid estimates right; plain Umm al-Qura gets 30. Both Eids were wrong in 1434, 1435, 1439 and 1447.
     - By an agent's reading of the code, the wall would then show the Ramadan banner and the iftar countdown on the real Eid al-Fitr, and «يوم عرفة» instead of the Eid screen on the real Eid al-Adha.
   - **In 1448** Umm al-Qura's Ramadan has 29 days, so a late Ramadan forces a late Eid al-Fitr under either rule. The carry then changes only Eid al-Adha: an admin Ramadan of 9 February gives 17 May instead of 16 May.
   - **A test pins it:** `TunisianHijriCalendarTest.kt:95-96` expects 21 March and 28 May 2026 after a Ramadan-only 1447. Tunisia's days were 20 March and 27 May.
   - **Fix: B1.** All three skeptics found it enough. In one agent's replay it also removes every case of «يوم عرفة» on the real Eid, with no banner rule.
2. **Of two conflicting announcements, the calendar keeps the earlier one: medium.** (calendar-core #3)
   - `acceptedAnchors` goes through announcements in month order and drops one that 29- or 30-day months cannot join to those already kept.
   - So if a stored Ramadan start is one day wrong, a correct Eid al-Fitr announcement that comes later is dropped, and Eid day shows as 30 Ramadan.
   - **Fix: A6** (whole records replaced by revision), not a calendar rule. A skeptic warns that "the newer one wins" inside the calendar would let a wrong later Fitr override a correct Ramadan, which `OfficialDateContractTest` protects against.
3. **The dates page and the calendar disagree: low.** (calendar-core #2 and #4, tv-admin-dates #4)
   - The page checks an admin date only when it is saved. An announcement that arrives later can give the mosque a 28- or 31-day Ramadan, which the page itself refuses when typed.
   - Two admin dates with an announcement between them can pass the page, and the calendar then drops one without a word.
   - The bounds differ: ±3 days around the announcement on the TV page, ±5 around plain Umm al-Qura on USB and the dashboard. A date set on the page can make the undo file unreadable. The finding's own example, an announcement at Umm al-Qura +7, cannot happen for 1448 on a real device.
   - **Fix: B4** (revised in 4.2).

### 3.2 The TV

1. **«تأكيد» saves the estimate as the admin's date: medium (one skeptic: high).** (days-fasting-banner #1, tv-admin-dates #1; extends F5)
   - The prompt opens 3 days ahead (`NOTICE_DAYS = 3`). For Ramadan and Eid al-Fitr the Mufti speaks only on the evening of the 29th, so a press before then records a guess as the admin's date. If the TV goes online later, that guess beats the announcement.
   - Offline, the press changes no date: for a TV that never goes online, a confirmed estimate and the estimate are the same.
   - **The likely real case is Eid al-Fitr 1448:** a TV confirmed offline for the estimated 9 March would keep 9 March after it goes online, against a 10 March announcement.
   - **Fix: C1**, with the evening rule added in 4.2.
2. **Tomorrow's Eid prayer time is shown from Maghrib, on an estimate: high (one skeptic: medium).** (tv-display-flow #1)
   - `EidPrayerNotice.at` checks only that Maghrib has passed. The main screen and the night screen both show it, at every mosque that holds the Eid prayer (the default is sunrise + 30).
   - **Fix: C3.** The skeptics suggest the gate `!islamicDays.getValue(today.plusDays(1)).hijri.isEstimated`, placed in shared code (`PrayerFlow`), so that the TV and the phone read one rule.
3. **An announcement during Isha re-times the prayer already running: low.** (tv-display-flow #3)
   - It was reproduced with the real TV files, compiled outside Gradle. Depending on the minute the announcement arrives, the iqamah jumps 10 minutes earlier, or 80 minutes of tarawih black screen run on Eid night.
   - **Fix: C5.** The reviewer's patch undoes itself on the next tick. Instead, keep the night the prayer started with.
4. **An old USB template sets the admin's later dates back to automatic: medium.** (tv-admin-dates #3)
   - The template writes each year with explicit nulls, and the preview says only "automatic".
   - **Fix: B4's template change.** Exports to another TV keep the nulls.
5. **The "ask again" triggers start no fetch while a poller exists: low.** (fetch-polling #3, tv-display-flow #4)
   - A new day, a return to the screen and a network return all reach `if (pollingExecutor != null) return`, so the TV waits for the hourly tick.
   - **Fix: C6.**

### 3.3 The phone

1. **An estimated Eid is silenced as if it were announced: high.** (phone-ui-reminders #1)
   - `EidSilenceWindows.eidPrayers` compares the day exactly with `isEidFitr` and `isEidAdha`. Every Tunisian place is affected on default settings, since auto-silence and each Eid prayer are on by default.
   - On a miss, 60 minutes of total silence fall on 30 Ramadan, a working day, and the real Eid prayer is not silenced.
   - A band {estimate, estimate+1} works only after B1. With the carry, it arms the real Eid in 74 of 84 replayed cases.
   - **Fix: D1** (decision D4). A skeptic's alternative for the unconfirmed day: a lighter silence that lets alarms through.
2. **More defects in the Ramadan Isha rewrite: medium and low.** (phone-silence-isha #1 and #2)
   - **Medium:** changing only the Isha start during Ramadan makes the 90-minute end permanent. The reviewer's patch breaks dragging. Both skeptics prefer D2, with the Ramadan end kept apart from your own Isha rule.
   - **Low:** with a clock-time end the bump does nothing, yet it records the year, and the badge says Isha is extended.
   - **Fix: D2.**
3. **The Prayer tab asks for missing years every minute: low.** (fetch-polling #1, phone-ui-reminders #2)
   - While the tab is open, a year without a file is retried at the 1-minute failure interval: 1449 always, and 1448 until its first announcement. Each retry makes two requests and one Firebase event.
   - Both skeptics warn against calling a 404 "not published": a dead host also answers 404 on every path (F1).
   - **Fix: A3** (revised in 4.2).
4. **An edited Eid prayer time has no year: low, and already known.** (phone-silence-isha #5, phone-ui-reminders #3)
   - `android-app/BUG_REPORT.md` lists it as L4, "may be intended".
   - **Fix: D3,** if you agree that it is a bug.
5. **The fasting card and reminders: low.** (days-fasting-banner #2 and #3, phone-ui-reminders #4)
   - The card names an unannounced Eid with the same certainty as an announced one.
   - With the dates unreachable, the Arafa 1448 reminder is held on every phone, and the card promises a reminder after an announcement that cannot arrive.
   - Months without an announcement are shown as certain. INM's own report dates Safar 1448 a day after Umm al-Qura.
   - **Fix: D5** (revised in 4.2: the impact skeptic showed that adding the 16th as a white day makes things worse).

### 3.4 The download and the store

1. **A wrong published date cannot be withdrawn: medium (one skeptic: high).** (store-merge #1)
   - Reverting the file makes a 404, and devices keep the date. A merge never erases a date, so publishing a null does not withdraw it either.
   - A wrong date left on devices can then make the calendar drop the real Eid al-Fitr (3.1 #2).
   - **Until A6 ships, correct forward only:**
     - Edit the date in place, with a newer `lastUpdated` and the event's own `…Updated` stamp if the file has one.
     - Never revert, and never set a date back to null.
     - `docs/aid-and-ramadan-date-corrections.md` describes the forward edit, but not this limit.
   - **Fix: A6,** plus a publishing check: refuse a change that deletes a year file or sets a published date to null, unless it is labelled as a correction.
2. **Ties and stale copies: low.** (store-merge #2)
   - When two stamps are equal, the record read last wins.
   - The bundle is read again at every start, and the frozen legacy preference at every scheduling call.
   - **Fix: A5 and A6.**
3. **The Fitr polling window can close before a late Eid: low.** (fetch-polling #2)
   - Without the Ramadan date, the window ends on Umm al-Qura's 1 Shawwal. In a +1 year that is the night before Tunisia's Eid.
   - **Fix: B3,** or, until then, the one-token change `day <= 2` at `RamadanOverrideChecker.kt:192`.
4. **The download has no size or time limit: low.** (fetch-polling #4) **Fix: A4.**

### 3.5 The detector

1. **Kapitalis and Tuniscope count as search results, and INM's shortcut wins: high (one skeptic: medium).** (script-sources #1)
   - Replayed on the real saved feeds, `codex`'s script publishes INM's wrong 26 May for Eid al-Adha 1447. Kapitalis's report of the Mufti's 27 May decision is among its candidates.
   - Adding the outlets alone turns 26 May into a "conflicting dates" rejection. So widen the list in the same change that demotes INM (P2).
2. **Every Bing item counts as "bing.com": medium.** (script-sources #2)
   - `child_text` compares element names case-sensitively, so `<News:Source>` is never read. The article address inside `apiclick.aspx?url=` is never decoded.
   - Five of the ten searches in each run can therefore never supply evidence. `main` has the same bug.
3. **"Not seen" announcements never ground: medium (one skeptic: high).** (script-validation #1)
   - The same sentence grounds with «ثبوت» and grounds nothing with «عدم ثبوت», whether from TAP or from mufti.tn. The real 1435 report that ICOP quotes does not ground either.
   - **These are the nights that matter:** whenever Tunisia's day came after Umm al-Qura's, it was because the crescent was not seen.
   - **Fix: P2.** The impact skeptic's narrower rule: remove only the sighting results («عدم ثبوت», «لم تثبت», «لا رؤية», «لم تر», «لم يتم») from the uncertainty words, and keep the forecast words.
4. **«اليوم» beats the named weekday: medium.** (script-validation #2, time-semantics #1 and #2)
   - **The probe** uses the agent's own sentence for Eid al-Fitr 1447: «أعلن مفتي الجمهورية مساء اليوم الخميس أن يوم الجمعة أول أيام عيد الفطر».
     - The sentence grounds the Thursday, 19 March.
     - With that quote, the validator accepts 19 March, and it rejects a correct report of 20 March as "conflicting".
     - According to the guard skeptic, the spacing checks at write time stop the early date in the agents' scenarios, but not the rejection.
   - **The usual phrasing with a full date grounds nothing:** «مساء اليوم الثلاثاء أن يوم الخميس 19 فيفري 2026 هو أول أيام شهر رمضان».
   - **The UTC feed date is low:** all 76 saved Google dates are date-only stamps (07:00 or 08:00 GMT).
5. **Forecasts and Saudi announcements ground as Tunisian ones: medium.** (script-validation #3)
   - **Forecasts.**
     - The agent wrote two forecast items: «Selon les calculs, l'Aïd el-Fitr tombera le dimanche 30 mars 2025. Le mufti annoncera la date.».
     - They ground, because the future «annoncera» passes the authority-and-verb test.
     - If the model labels them as announcements, the validator accepts 30 March for Eid al-Fitr 1446, a day early. It refuses the true 31 March, which came from a "not seen" report (#3).
   - **Saudi announcements.** A full stop after a year never ends a sentence, so a Saudi date followed by a Tunisian sentence reads as one clause.
   - **Fix: the P2 grounding rules.** Require a past-tense decision in the clause that carries the date, and strip the publisher name that Google appends.
6. **Real headlines almost never ground: medium.** (script-validation #4)
   - 1 of 27 real Tunisian headlines from the research table grounds.
   - The reviewer's regex adds 3. Reading the article page is the part that helps.
7. **Failures that look like success: medium.** (script-sources #3, workflows-delivery #5)
   - A search outage (Google answering 429, Bing answering HTML) gives the same PR body and the same green run as a quiet night, and INM alone can still publish.
   - On `codex`, a newly accepted date that differs from the published one gives a green run and no PR. On `main` the run goes red.
   - **Fix: P2's "fail loudly",** with each provider's status in the report.
8. **Smaller gaps: low.** (script-sources #4 and #5, script-validation #5)
   - Egypt's Dar al-Ifta passes the "Tunisian" filter, and some headlines from listed outlets are dropped.
   - Google has no Tunisian edition, and the French queries also go to the Arabic edition.
   - A quote that crosses a sentence break skips the clause checks.

### 3.6 Delivery and tests

1. **Delivery.** Four findings are in sections 1 and 4.1: `main`'s PR lookup (high), the 60-day rule (medium), the delays (medium) and `release.sh` (low). Two additions from the skeptics:
   - A weekly health check is too slow against a polling window of about 9 days. Check daily (P1).
   - Since 25 October, an announcement at 20:00 has waited a median of 165 minutes for the next run, and 345 at worst.
2. **Tests: all low.** (tests-audit #1, #3, #4 and #5)
   - `SilenceArmingSnapshotTest` uses the real clock to switch the Ramadan rule off (5.2).
   - Five Robolectric classes can reach the live address on window days: `SilenceVerifyWorkerTest`, `BootReceiverTest`, `AlarmCoverageTest`, `SilenceBugsTest` and `SilenceSchedulerIntegrationTest` (5.2).
   - `shouldStopPolling` has tests, but production never calls it (5.2).
   - No test checks the committed data file against the truth (5.5).

### 3.7 Leads that nobody verified

The agents noted these in passing. Each needs a check before anyone acts on it.

- **The bot's PRs get no checks.**
  - GitHub starts no workflow for events made with `GITHUB_TOKEN`, except dispatches. So `islamic-date-tests.yml` never runs on the bot's PR, and `pages.yml` deploys on merge with no gate.
  - This matches GitHub's documentation as I remember it; nobody observed it here.
- **Offset timestamps on older Android.** Below API 34, `Instant.parse` may reject a "+01:00" stamp. The script writes "Z", but a hand edit with an offset would lose its stamp. A6's envelope should write "Z".
- **Failure e-mails** go to the account that last edited or re-enabled the workflow. In May, 66 scheduled runs failed in a row and stayed unfixed for 16 days. Red runs alone are not an alarm.
- **`release.sh`** pushes the tag and then `main`, without fetching first. After a bot PR has been merged on GitHub, the push of `main` fails with the tag already out.
- **TV releases need `codex` on `main`:** `tv-release.yml` exists only on `codex`, and `workflow_dispatch` needs the file on the default branch.
- **`codex`'s workflow** uses `github.event.repository.default_branch`, which may be empty on schedule events. `github.ref_name` is safer.
- **The phone cannot tell a forecast from the Mufti.** Its label «بداية الشهر مؤكدة في تونس» appears for any accepted record, including one taken from INM's forecast.
- **The Ramadan badge** (`MainScreen.kt:1237`) calls `RamadanDetector.isRamadan()`, which reads no Compose state. It may not change at an announcement until something else recomposes.
- **`main`'s detector** catches only `URLError` around its fetches. A timeout during `read()` may abort the whole run.
- **The model sees only the first 6,000 characters of INM's page.** On the Ramadan 1447 page the visibility conclusion is at character 6,540.
- **An unknown charset** raises `LookupError` outside `main()`'s `try` and aborts the run. The script's User-Agent still names `github.com/bsafwen`.
- **Two TV display choices** that are yours to make:
  - After the last Maghrib of Ramadan, the wall shows the Ramadan banner on Eid night, while the Eid notice announces the prayer. `DayBannerTest.theLastEveningOfRamadanHasNoCountdown` pins this.
  - The Ramadan Isha iqamah follows the next day. So the evening before the first fast gets it, and the evening of the last fast does not.

## 4. Fix proposals (replaces round 1 section 6)

Principles P1 to P6 from round 1 still hold. One more comes from round 2:

- **P7. An irreversible action waits for an announcement or a person.** Silencing a phone, or telling a congregation tomorrow's Eid prayer time, must not rest on an estimate alone. A display may show the estimate, marked as one.

### 4.1 This week: owner actions, no app release needed

- **W1. The old name.** Choose one:
  - (a) If GitHub still allows it, rename `kitkat3rd` back to `bsafwen`. That one step repairs every installed build, the TV updater filter, the README links and the worker's CORS list.
  - (b) Hold the name as a free organization `bsafwen`, and never create a repository named `TunisianPrayerTimes` in it: that would break the repository redirects your local `origin` and the TV updater rely on.
  - An idea I have not checked: a user-site repository `bsafwen/bsafwen.github.io` with a `TunisianPrayerTimes/` folder may serve the old Pages paths again for the builds already out there. Test it with curl before relying on it.
  - This is outward-facing, so it is your decision (D1).
- **W2. Point every clone's `origin` at `kitkat3rd`.** Today it works only through the redirect. If someone creates `bsafwen/TunisianPrayerTimes`, `git pull` would fetch their commits and Gradle would run their build scripts.
- **W3. Fix `main`'s date-check workflow now, on its own.**
  - Replace `gh pr view "$BRANCH_NAME"` with `gh pr list --repo "$GITHUB_REPOSITORY" --state open --head "$BRANCH_NAME" --json number --jq '.[0].number // empty'`, as `codex` already does.
  - Without it, the first 1448 detection edits merged PR 20 and nothing reaches you.
- **W4. Publish placeholder files.**
  - Add `data/official-islamic-dates/1448.json` and `1449.json` with every date null: the structure `update_override_file` already writes for a new year. A probe showed the app parses such a file as an empty record, and the calendar does not change.
  - From then on, a 404 means "broken", not "nothing yet": for monitoring, for Firebase, and for the app's retry rate.
  - Keep it a standing rule: at each Hijri New Year, add the following year's placeholder. The detector's run can do this.
  - Make the TV's About page list only years that hold a date (`tv MainActivity.kt:1667`).
- **W5. Keep the schedule alive.**
  - It stops 60 days after the repository's last activity; any push seems to count, since it kept running after 6 November thanks to `codex` pushes.
  - Until an outside trigger exists (D3), make sure something is pushed before early January 2027, or watch the workflow's state on GitHub.
- **W6. `release.sh`: widen the change test** (lines 71 and 73) to every input of the phone build: `android-app/`, `multiplatform/shared/`, `multiplatform/*.gradle.kts`, `multiplatform/gradle/`, `data/` and `build-logic/`. Today a fix in the shared module, such as the download address, or a new data file, releases without a Play bundle and says only "skipping AAB build".

### 4.2 One release for Ramadan 1448 (from `codex`)

- **Goal:** on devices before the Ramadan window opens on 5 February 2027. Aim for about 24 January, so it can be checked on a phone you choose.
- **Why now:** this is also the last moment to change the download format freely (P6). Once a public release exists, its format is frozen in the field.

**A. The download path** (F1, F2; finders store-merge, fetch-polling)

- **A1. The address.**
  - Set `BASE_URL` to `https://kitkat3rd.github.io/TunisianPrayerTimes`, or keep the old one if W1(a) restores the name.
  - A second host helps only if it is independent. As an agent understands GitHub Pages, a custom domain makes the github.io address redirect to it, so the two would fail together. Check with `curl -sI` before counting a domain as a fallback.
- **A2. Drop the legacy `ramadan-override-{year}.json` request and its Pages copy.** Today every failed primary fetch also asks for it (up to six requests per hourly tick), and analytics reports only the legacy result.
- **A3. Ask only for years that can have a file, and retry failures more slowly.**
  - Today a missing year is asked for every minute while the Prayer tab is open: two requests and one Firebase event each time, all year (3.3 #3).
  - Until W4's placeholders exist, skip years after the current Umm al-Qura year. Retry a failure after 15 minutes, not 1.
  - Keep a 404 as an error. My first draft called it "not published", but both skeptics pointed out that a dead host answers 404 on every path (F1). After W4, every year the app asks for has a file, so a 404 means a broken path.
- **A4. Bounded download.**
  - Refuse a body over 16 KB and stop after 30 s in total.
  - Catch `Throwable` in `pollOnce`: an `OutOfMemoryError` from a huge body passes `catch (Exception)` and leaves the poller dead while `pollingExecutor` stays non-null (finder fetch-polling #4).
- **A5. A signature inside the file.**
  - Publish an envelope (the JSON bytes in base64 plus an ECDSA P-256 signature) rather than a separate `.sig` file. Pages may cache the two files apart (an agent remembers about 10 minutes), which would fail genuine updates.
  - Verify the raw bytes, never a re-decoded string: on Windows the desktop's JDK decodes with cp1252.
  - Every Android version the apps support can verify SHA256withECDSA. Ed25519 arrived only at API 33, as far as I know.
  - Keep the active key as a secret of the `github-pages` environment, not as a repository secret, which the detector job could also read. Keep a standby key offline. The app trusts both public keys.
  - The app stores the signed envelope and checks it again on every load.
  - Remove the unsigned paths: the legacy preference (`get/setRamadanOverrideJson`, `RamadanOverrideChecker.cachedOverride`, `useOfficialOverride`, `loadFromPreferences`) and the overlay in `officialSnapshot`.
- **A6. A revision number instead of timestamps.**
  - `pages.yml` puts a revision inside the signed envelope: for example, the number of commits on `main` that touched that year's file. `BundledDataPlugin` writes the same number into the bundle.
  - The app keeps the record with the highest revision and replaces it whole: no field-by-field merge, no clock.
  - The number lives in the envelope, not in the JSON the bot edits, so `prepare_islamic_date_pr.py`'s three-way merge cannot collide on it.
  - Count on `main` in both places (`fetch-depth: 0`), or build releases only from `main`. The same count taken on `codex` would differ (store-merge #1 skeptic).
  - A year without a file gets a placeholder with its revision (W4), so a withdrawal reaches online and offline devices alike.
  - This makes a correction or a retraction possible: a newer revision with a null date sends devices back to the estimate. It also removes the far-future trap, and the stale-field mixtures behind 3.1 #2 and 3.4 #1 and #2.
  - Until A6 ships, correct forward only (3.4 #1). Have `pages.yml` and the PR checks refuse any change that deletes a year file or sets a published date to null, unless it is labelled as a correction.
  - Report analytics from the calendar's accepted state after `record()`, so that a dropped anchor is visible.
  - Removing the legacy path means rewriting about 60 tests in `RamadanOverrideTest` and `PollingDecisionTest`, which inject dates through `cachedOverride` (an agent's count).
- **A7. A bound for downloaded dates: Umm al-Qura −3 to +3 days, under its own constant.** `MAX_MANUAL_SHIFT_DAYS` is measured from the announcement, so it is not the same thing. All 52 observed offsets are 0 or +1.
- **A8. Desktop.** Bundle `data/official-islamic-dates`, import it at start, and call the poller from the 10-minute scheduler. If the desktop is not meant to follow announcements, drop its Ramadan badge instead: it has always said Isha is extended, and the desktop never extends it.
- **A9. TV self-update.** Take the asset URL prefix from each release's own `html_url`, or list releases by repository id, so that a rename never hides assets again. Publish no `tv-v` release before this change.

**B. The estimate and its band** (F4; finder calendar-core)

- **B1. Remove the carry.**
  - `TunisianHijriCalendar.kt:205` becomes `0.coerceIn(precedingOffset + 29 - baselineLength, precedingOffset + 30 - baselineLength)`.
  - Remove `latestOffset` and its Muharram reset. Rewrite the class KDoc (lines 31-34) and the comment at 193-196.
  - Change the 8 tests to truth-table values:
    - `TunisianHijriCalendarTest`: lines 54, 72 and 95-96;
    - `RamadanOverrideTest`: lines 133, 146, 159 and 172;
    - android `HijriCalendarUiTest`: line 187.
  - The tests that protect the "estimated day 30" display need a new fixture, not new numbers.
  - This covers the admin's manual anchors too, since they go through the same code.
- **B2. Define the band once, from the calendar, never from `HijrahDate`.**
  - For example `IslamicDays.band(year, event)`: the estimate and the next day, while the event is not announced.
  - It must respect month lengths. 1448 is a forced year: if Ramadan is announced for 9 February, Eid al-Fitr is 10 or 11 March, never 9 March.
  - For Eid al-Adha the band applies to 1 Dhul Hijja, so Arafah, Eid and the days of Tashriq move together.
  - Evidence: with B1, every true date of 1430–1447 lies in [estimate, estimate+1] for every knowledge state the agents tried.
  - The band is a shortcut, not a limit: the admin keeps ±3 days on the TV page (P4).
- **B3. Polling windows from the same estimate.**
  - Ramadan and Eid al-Fitr: from the estimate −3 days to the estimate +1. Eid al-Adha: from the estimated 1 Dhul Hijja −3 to 10 Dhul Hijja +1.
  - Stop at the window's end, not at the announcement, so a correction still arrives.
  - This replaces the Umm al-Qura-day windows and `computeDriftDays`, with its six `drift_*` tests.
  - It also fixes finder fetch-polling #2: without the Ramadan date, the Fitr window closes the night before an Eid that falls a day after Umm al-Qura.
- **B4. Calendar edge fixes** (3.1 #3, 3.2 #4).
  - **Tell the admin; do not change the calendar's rule.**
    - When an announcement arrives next to an admin date and makes a 28- or 31-day month, the TV should run the page's own check (`MosqueSettingsFile.datesConflict`) on the saved state. It should then show the result on the dates page and in the kiosk rows.
    - My first draft let the calendar refuse such an announcement. The impact skeptic showed that this breaks the rule that an announcement keeps its day, and does more harm.
  - **Check the admin's own dates against each other** in `datesConflict`, as the calendar does with 29- or 30-day months (calendar-core #4).
  - **Use one admin bound** on the TV page, the USB file and the dashboard: plain Umm al-Qura ±3, defined once in the shared module (tv-admin-dates #4).
  - **Write the USB template without null date fields,** behind a template flag. Exports to another TV keep the nulls (tv-admin-dates #3).

**C. What the TV does inside the band**

- **C1. «تأكيد» records an acknowledgement, not a date.**
  - Store (year, event, date) in a TV preference, so the announcement still replaces the estimate.
  - Today the button saves the estimate as a manual date (`IslamicDatesSection.kt:218`, `onChange(event.date)`), which always wins. On 1 Ramadan 1447, a TV confirmed while offline would have kept 18 February against the Mufti's 19 (3.2 #1).
  - **The evening rule, for Ramadan and Eid al-Fitr only** (tv-admin-dates #1 skeptics):
    - An acknowledgement counts only if it was given at or after Maghrib on the day before the estimated date, on the TV's corrected clock.
    - An earlier press hides the prompt only until that Maghrib.
    - All 6 Ramadan and Fitr misses of 1430–1447 were announced on that evening.
    - Eid al-Adha stays as it is, since its announcement comes 9 to 12 days earlier.
  - Add a wall mark and kiosk row when a manual date differs from an announcement within 3 days; `conflictsWithAnnouncement` already exists.
- **C2. One rule for the prompt** (`EstimatedDates.pending` and the dates page's `confirmable`).
  - Ask when the event is in its window and no announcement for **that event** has arrived, online or not.
  - Add an "announcement overdue" trigger from 03:00 Tunis on the estimated 1 Ramadan and 1 Shawwal, and from the estimated 2 Dhul Hijja.
  - Extend `isAhead` to the band's last day. Today it stops on the estimated day, which is the day before the real one in a +1 year.
- **C3. Tomorrow's Eid prayer time only for an announced Eid.**
  - `EidPrayerNotice.at` (`DisplayWindows.kt:107-115`) shows it from Maghrib with no check. Show it once the Eid is announced or acknowledged.
  - Until then, the 29th's Isha keeps the Ramadan settings: by B2, tomorrow is still inside the Ramadan band (finder tv-display-flow #1).
- **C4. No separate rule for the Arafah banner.**
  - With the carry, «يوم عرفة» fell on Tunisia's real Eid al-Adha in four past years (3.1 #1).
  - In an agent's replay, B1 removes every such case (0 of 48 year-states).
  - Hiding the banner on estimated days, as my first draft proposed, would hide it in the many years where the estimate is right (both skeptics).
- **C5. An announcement during Isha must not re-time a prayer already running.** Keep the iqamah already counted down, and apply the new night's settings only to what has not started (finder tv-display-flow #3: the iqamah jumps 10 minutes earlier, or 80 minutes of tarawih black screen run on Eid night).
- **C6. Fetch at once on resume, network return and each new day inside a window** when the last success is over an hour old.
  - Today `startPollingIfNeeded` returns early while a poller exists (finders tv-display-flow #4, fetch-polling #3).
  - Set `todayProvider` in `TvApplication` before `SharedAndroid.init`, so the first cache load uses the corrected clock (critique S6).

**D. What the phone does inside the band**

- **D1. Eid prayer silence.**
  - Arm it automatically only for an announced Eid.
  - For an estimated Eid, post a notification after Isha the evening before: Eid is not announced yet, with one tap to silence tomorrow's Eid prayer. Once the announcement arrives, arm it as today.
  - Show the Eid row on both band days, marked as an estimate.
  - Why (P7): today, in a year like 1446, the phone goes into total silence for 60 minutes from sunrise on a working day that turns out to be 30 Ramadan, and the real Eid prayer is left unsilenced (finder phone-ui-reminders #1). This is decision D4.
- **D2. Ramadan Isha as a rule of the night** (this replaces the 90-minute rewrite and round 1's S5):
  - **Per-day input:** a per-day field in `SilenceDay`, like `eid`, filled for Tunisian places in `SilenceScheduler.planner`'s day function. Every reader of the planner then agrees with the armed alarms.
  - **Which nights:** extend when the coming night is Ramadan, or may be: the 30th night while Eid is not announced. Without that, the 30th tarawih night loses its silence in every year Tunisia completes Ramadan, probably including 1448 (critique S5).
  - **A minimum, never a cut:** end = the later of the user's own end and start + R, for clock, adhan-relative and duration ends. Today's rewrite never extends a fixed clock end and may shorten nothing; a replacement would shorten a 120-minute window.
  - **The setting:** one key in `prayer_silence_prefs` (default 90; 0 = off), with an off switch. It is needed because users can no longer shorten Isha in Ramadan by editing it.
  - **The display:** the Isha row and timeline show the armed end on Ramadan nights. The badge is computed from the armed window and the silencing state; it names the end and marks estimated nights. Its Arabic goes through the arabic-native review.
  - **What it removes:** `RamadanDetector`, both `applyRamadanIshaOverrideIfNeeded` overloads, the save and restore functions and their 8 call sites. This also fixes finder phone-silence-isha #1 (an Isha start edit during Ramadan makes the 90 minutes permanent) and #2 (a fixed clock end silently ignores the bump while the badge says otherwise).
  - **Desktop:** drop the badge.
  - **On your own phone after the update:** check the Isha window. A start-only Isha edit during Ramadan 1447 may have left `after_ISHA` at 90.
- **D3. An edited Eid prayer time belongs to one Eid.** Store it with its Hijri year, or as minutes after that day's sunrise, and fall back to sunrise otherwise. Today it is a bare clock time reused every year while sunrise drifts 7 to 15 minutes a year (finders phone-silence-isha #5, phone-ui-reminders #3).
- **D4. Fetching on Android.**
  - One unique WorkManager job inside windows (periodic, KEEP, no battery constraint), enqueued from app start and boot whether or not silencing is on.
  - It fetches synchronously and runs the re-arm pass itself before returning; today nothing waits for the Application observer.
  - On the 29th evenings, also let the existing `setAlarmClock` silence alarms start a fetch when the last success is over an hour old. Check this on the OnePlus, which delays exact alarms.
  - Install the analytics reporter in `Application.onCreate`, so fetches started by workers are counted.
- **D5. Fasting and remembrance.**
  - Keep the two-sided margins.
  - Add an `estimated` flag to `FastingVerdict`, so the card does not call an unannounced day "Eid" with certainty (finder days-fasting-banner #3).
  - Word the Arafa case honestly while Dhul Hijja is unannounced (finder phone-ui-reminders #4).
  - **Keep the white days at 13 to 15** in a month the app only estimates. The reminder may say that it is "by the estimate".
    - My first draft added the 16th, because INM's own report dates Safar 1448 a day after Umm al-Qura.
    - The impact skeptic showed that this raises wrong reminders from 2 to 7 in the 7 scored months, and that it breaks `FastingDaysTest.kt:62` (3.3 #5).

### 4.3 The publishing pipeline (deployed by merging into `main`)

- **P0. A person publishes on announcement night (decision D2).**
  - Add a "publish a date" workflow (`workflow_dispatch`: year, event, date, source URL, replace yes/no) that you can run from the GitHub app or a phone browser right after the Mufti's televised announcement, usually 19:45 to 21:30.
  - It validates (spacing, Umm al-Qura ±3, neighbouring years), commits to `main`, dispatches `pages.yml`, and closes any bot PR.
  - With three events a year, I think this is the most reliable path available. The detector becomes the backup, and the reminder if you have not published by about 22:00.
  - A second trusted person with write access would cover your absence.
  - **Until this workflow exists:** right after the Mufti speaks, start the date check by hand. That is how PR 20 came about. It works only once W3 is on `main`.

    ```bash
    gh workflow run check-islamic-dates.yml -R kitkat3rd/TunisianPrayerTimes -f event=auto
    ```
- **P1. Trigger the detector from outside GitHub's scheduler (decision D3).**
  - GitHub's evening runs now start 2 to 7 hours late, and its 60-day rule can switch them off.
  - A cron on the existing Cloudflare worker (`worker/` has none yet), or a task on your PC, can call the `workflow_dispatch` API every 30 minutes from 19:00 to 03:00 Tunis.
    - A skeptic suggests dispatching every evening, not only on window evenings, so that the script's own `target_events_for` stays the only window logic.
    - Use a token limited to this repository, with Actions read and write only.
  - The same job checks daily that the workflow is active, and re-enables it if not. A weekly check could miss most of a 9-day window.
  - Before adding automatic runs, bring `codex`'s step that keeps pending PR changes (97f670b54) to `main`, so that repeated runs do not force-push the PR branch.
- **P2. Detector rules** (in `codex`, before merging):
  - **INM is a forecast.**
    - Remove the deterministic shortcut, keep meteo.tn dates out of the conflict set, give meteo.tn a non-official tier, and rewrite the system prompt (lines 1003-1015), which still calls INM high-confidence evidence.
    - INM's text goes into the PR body only.
    - With exactly round 1's three edits, an LLM answer citing INM's page for 26 May was still accepted (critique S2).
  - **Sources.**
    - Add kapitalis.com, tuniscope.com, leconomistemaghrebin.com and africanmanager.com to `KNOWN_SOURCES`. Kapitalis published the real 1447 Adha announcement, filed today as a search result (finder script-sources #1).
    - Read Bing's `<News:Source>` case-insensitively, and take the article URL from `apiclick.aspx`'s `url=` parameter. Today every Bing item is "bing.com" (#2).
    - Google News has no Tunisian edition (`TN:ar` → `EG:ar`, `TN:fr` → `FR:fr`, my check), so name the edition in the code and consider `site:` queries for Tunisian outlets (#5).
    - Count `KNOWN_SOURCES` and `.tn` domains as Tunisian. Reject an item that names another country unless it names Tunisia; Egypt's «دار الإفتاء» passes today (#4).
  - **Grounding** (finders script-validation and time-semantics):
    - Accept "crescent not seen" when the same sentence carries the decision («عدم ثبوت … وعليه فإن …»); today such announcements never ground, even from mufti.tn.
    - Read the named weekday before «اليوم»; today «مساء اليوم الخميس … يوم الجمعة» grounds the Thursday.
    - Take the RSS date in Tunis time (UTC+1), not GMT.
    - Split at a full stop after a digit, so a Saudi sentence followed by a Tunisian one is not one clause.
    - Require the quote inside one clause.
    - Extend event detection to French headlines (1 of 27 real headlines grounds today). Fetch the article page when the headline lacks the authority verb.
  - **Decide without the LLM** when grounding alone gives one date from two trusted Tunisian outlets or one official or state source; use the model only to extract. Today a DeepSeek outage means no detection.
  - **One Umm al-Qura table for both sides:** generate it from java.time into the repo and use it for the windows and the ±3 bound. The script's tabular calendar is a day early for Ramadan 1448 (7 against 8 February).
  - **Fail loudly.**
    - Exit 1 and keep one issue open when every source fails inside a window, or when an accepted date differs from the published one. Today both are green runs.
    - Assign or request review of the PR from you, so GitHub Mobile notifies you.
  - **Deploy explicitly:** after merging a PR with the workflow token, dispatch `pages.yml`. A `GITHUB_TOKEN` push starts no other workflow.
  - **Merge `codex`'s detector and workflow into `main` only after the real-page fixtures pass** (4.4 Layer 3). `main`'s detector reads INM's 1447 pages right by luck; `codex`'s reads them wrong.
  - **Delete `scripts/check_islamic_dates.py`** and its README entries.
- **P3. Auto-merge** only if you choose it over P0, with the critics' conditions:
  - tests run inside the job;
  - an explicit merge (native auto-merge is off and `main` is unprotected);
  - the `pages.yml` dispatch;
  - the band taken from the Umm al-Qura table;
  - a Tunisia marker required. A TAP report of Libya's Dar al-Ifta passes the band gate today (critique S2).
  - No auto-merge for Eid al-Adha, which leaves 9 days.

### 4.4 Later

- A crescent-visibility estimate, but only if the history test (Layer 1) shows it beats 44/52. Fitr 1448 will be a good test case.
- A push to phones after each publication (FCM HTTP v1 needs a service-account credential; legacy server keys no longer work).
- The last verified fetch on the TV's About page, for whoever helps an admin by phone.
- One fetch a day outside windows, so the delivery path is never dark for months.

### 4.5 Decisions for you

- **D1.** Rename back to `bsafwen`, or hold it as an organization (and try the user-site mirror).
- **D2.** Who publishes on announcement night: you, with the manual workflow and the detector as backup (my recommendation), or auto-merge.
- **D3.** A trigger outside GitHub's scheduler: a Cloudflare worker cron or a task on your PC. This is new infrastructure.
- **D4.** Phone Eid silence on an unannounced Eid: one-tap confirmation (my recommendation), or silence the estimated day as today.
- **D5.** Optional: a custom domain, and a push service.

## 5. Test plan (replaces round 1 section 7)

### 5.1 What counts as correct

- **The truth table.**
  - File: `test-data/islamic-calendar/tunisia-observed.tsv`, read from `javaTest`; only that source set adds `../test-data` as resources (`multiplatform/shared/build.gradle.kts:52`).
  - **Columns:** year, event, Tunisia's date, Saudi Arabia's announced date (it explains 5 of the 8 misses), the announcement time as a bounded value ("at or before 20:11, article time", "evening, unknown" or "unknown"), source URL, and confidence.
  - Eid al-Adha is stored as the event, but its anchor is 1 Dhul Hijja (Eid − 9), as the calendar does.
  - Report every score on all 52 rows and on the Tunisian-sourced ones, and gate on the Tunisian set.
- **Correctness only where the truth is fixed.** The anchors fix whole months: 1,517 of 6,378 days in 1430–1447 have `isEstimated = false`. Judge correctness on those days; elsewhere test consistency only.
- **Hand-written behaviour rules as well as the truth run.** A comparison with a truth run cannot see a logic bug both runs share. `RamadanDetector`'s buffer calls Eid day "Ramadan" on the true calendar too. So pin a few rules derived from the truth rows and a stated product rule:
  - the Isha after day D follows day D+1's Ramadan status;
  - tomorrow's Eid prayer time is shown only for an announced Eid;
  - no Arafah banner on a day that may be Eid;
  - Eid silence is armed only for an announced or confirmed Eid.
- **Per-feature meaning of "flagged".** A phone's silence has no flag. Under D1 it is "asked the user"; under today's code it cannot be flagged at all.

### 5.2 Rules that keep the tests reliable

- **No real clock.**
  - The Ramadan paths ignore `SilenceScheduler.clock` today: `scheduleAllInternal` calls `applyRamadanIshaOverrideIfNeeded(context)`, which reads `HijrahDate.now()`. D2 removes this.
  - Until then, `SilenceArmingSnapshotTest:47-48` switches the rule off with the real year. Nine of its eleven scenarios fall in Ramadan 1447 or on Eid, so its golden files record 30-minute Isha windows the shipped app would not arm (finder tests-audit #1). Re-record them once the rule follows the scheduled day.
- **No network.**
  - Five classes start the real poller on the real clock: `BootReceiverTest`, `SilenceVerifyWorkerTest`, `AlarmCoverageTest`, `SilenceBugsTest` and `SilenceSchedulerIntegrationTest`. On the 21 window days of the coming year they make live HTTPS requests from the test JVM (3.6, critique T1).
  - Pinning `todayProvider` in two of these classes is not enough (tests-audit #3 skeptic). One rule must cover all five, or a test `Application` set in `robolectric.properties`.
  - Add an android-app JUnit rule that swaps the official-date store and sets `todayProvider`, `testDateOverride` and a fake `openConnection`. `OfficialDateTestEnvironment` is `internal` in shared `commonTest`, so the rule must use reflection, as `HijriCalendarUiTest` does, or a public test hook added to the shared module.
- **Real source text first**, as in round 1. Keep only RSS titles and short snippets in the repository, not whole articles, for copyright. Copy Arabic from the source, never retype it.
- **Expected values from the truth, never from the code.** A committed baseline stores hit or miss per row and knowledge state, not predicted dates.
- **Delete tests that only restate the code:**
  - `isRamadan_returnsBoolean`.
  - The eleven `shouldStopPolling` tests and two contract assertions. Production never calls `shouldStopPolling`, and the poller's real stop step decides differently (tests-audit #4).
  - Test instead the step `pollOnce` actually runs. A skeptic suggests extracting it as `afterFetch(fetched)` and converting the eleven tests to it rather than deleting them.
  - Tests that pin whole Arabic sentences: `IslamicDatesPageTest.kt:91` and `:93`, `DisplayWindowsTest.kt:126` and `:130`, `MainScreenModelTest.kt:240` and `:253` (an agent's list). Assert the name, the date and the level instead.
- **Make hedged assertions exact.** `PrefsManagerTest.kt:68-69` (`> 0`) and `:179-181` (`50 || 90`) would pass if Isha were wrongly 90 outside Ramadan. Assert 30 and 50 exactly (an agent's reading).

### 5.3 Layer 1: the estimate on history (JVM, every build)

- **The table loads,** and every row is an accepted anchor within Umm al-Qura +0 or +1.
- **Score by knowledge state:** none, Ramadan only, Fitr only, both, and all earlier events.
  - Today, on the real class: none 44/52; all earlier 38/52.
  - The worst realistic state is "Ramadan only" for Eid al-Adha: 10 of 16.
  - Gate: each state's hit set must not lose a row the baseline had.
- **The true date lies in the band from `IslamicDays.band`** for every state. Today that holds 46/52 with the carry; with B1, 52/52.
- **Forward-looking 1448 cases.** History never has an Umm al-Qura Ramadan of 29 days after a late start; 1448 has one. Pin it: Ramadan announced for 9 February 2027 gives a Fitr band of 10-11 March, and 9 March is 29 Ramadan, never Eid.

### 5.4 Layer 2: every feature, replayed (JVM, every build)

- **Through the real store.** Go through `OfficialIslamicDateStore.record`, and replay the bundled import at each simulated process start. Calendars built directly from a set of announcements cannot reproduce stale-field and timestamp traps (critique T2).
- **Scenarios:**
  - offline;
  - online, on time;
  - online, late by 3 and 12 hours;
  - **online, nothing ever arrives** (today's case);
  - **partial knowledge:** Ramadan received, nothing later;
  - **the admin confirms the estimate;**
  - **an announcement during Isha.**
- **Sample at the moments decisions are taken:** the 00:01 scheduling pass, Maghrib, the Isha adhan and the iqamah. Fixed clock hours can miss them.
- **Prayer times exist only for 2020 to 2100** (`InmPrayerTimes.SUPPORTED_YEARS`). Replays that need times use 1441–1447; earlier years test dates only.
- **Features:**
  - the TV wall's Hijri date;
  - `DayBanners`, `PrayerFlow` and `EidPrayerNotice`;
  - `FastingDays` and `mayBeEid`;
  - the phone's Eid rows and Eid windows;
  - the Ramadan night rule;
  - the TV prompt.

### 5.5 Layer 3: the detector on real sources (Python, offline, every build)

- **A corpus per past event** in `test-data/islamic-calendar/sources/<year>-<event>/`:
  - INM's month page and the list pages;
  - RSS items (title, short snippet, publication time);
  - the real announcement headlines, copied from the articles (for Adha 1447: Kapitalis «مفتي الجمهورية: رسميا عيد الأضحى بتونس يوم 27 ماي الجاري», as fetched by an agent).
- **Freeze the script's clock.** The recency hint changes the URLs with the machine's date. Any URL not in the corpus fails the test, so a gap cannot pass as "no announcement".
- **Expected:**
  - before the announcement, no date;
  - after it, the true date or nothing;
  - never a wrong date.
- **Regressions:**
  - INM's real Dhul Hijja 1447 page never gives 26 May;
  - a forecast never blocks a matching announcement;
  - "not seen" wording grounds;
  - «اليوم» with a named weekday;
  - the usual phrasing with «مساء اليوم» and a full date grounds that date;
  - two forecasts that name the Mufti in the future tense never give a date, even when the model calls them announcements;
  - an RSS date after midnight Tunis time;
  - a Saudi sentence followed by a Tunisian one;
  - Bing's `<News:Source>`;
  - Kapitalis's real Adha 1447 item counts as a trusted source.
  - The agents' probes for section 3.5 are a ready start for these cases.
- **Contract:** run the app's own acceptance (`parseOverride`, then an accepted month) on every committed `data/official-islamic-dates/*.json`, the placeholders included.
- **A band check on every committed date** (tests-audit #5): each date must be Umm al-Qura's day or the next one, as all 52 observed events were. Flag any other date at PR time, so that a person looks at it before it ships.

### 5.6 Layer 4: the delivery path

- **A canary that does not run on GitHub's own schedule** (the 60-day rule would switch it off with the detector): the P1 job, or a task on your PC. It checks:
  - the current and next year's files return 200 (once W4 is done) and pass the app's acceptance and signature check;
  - the address in `RamadanOverrideChecker.kt` at `HEAD` and at the newest `v*` and `tv-v*` tags equals this repository's Pages address (`gh api repos/.../pages`);
  - each published file equals `main`'s copy (merged but not deployed);
  - the old host stays a 404 (takeover watch);
  - the date-check and Pages workflows are active, with a scheduled run in the last 30 hours.
  - On failure: one issue, assigned to you, updated only when the failures change. A self-test fails once on purpose so you can see an alert arrive.
- **`pages.yml` checks its own deployment:** each published file equals the commit's copy.
- **A rehearsal before each 29th, through P0's manual workflow in a test mode.** That needs two things that do not exist yet: a test data folder and a debug-only base-URL setting in the apps. Then run it on a phone and a TV box you choose.

### 5.7 Layer 5: failures and devices

- **Fault matrix (JVM):**
  - 404, 500, timeout;
  - an HTML page;
  - wrong year; a partial file;
  - dates at Umm al-Qura ±2, ±3 and ±4;
  - missing and bad signatures; an older and a higher revision;
  - a body over 16 KB.
  - `pollOnce` needs an injected sleeper and executor first; today its retries sleep 60 s and it is private.
- **Devices:**
  - The phone has no debug clock: use the system date with automatic time off, on a phone you name.
  - The TV's clock page already drives the poller's date.
  - Silent tests only; check the media volume afterwards.

### 5.8 Layer 6: watching it live

- Firebase sees phones only: not TVs, and not phones in the EEA, UK or Switzerland. Today it misses fetches started by workers.
- So the canary (5.6) is the main signal, and Firebase is supporting evidence.

### 5.9 The minimum before Ramadan 1448

1. W3 and W4 on `main`, and the canary (5.6) running outside GitHub's schedule.
2. The truth table and the Layer 1 tests, landing with B1.
3. The android-app no-network, no-real-clock rule, and the snapshot re-record.
4. Layer 3's regressions on INM's real 1447 pages and a real announcement headline.
5. The night rule test (D2) and the Eid notice and confirm-button tests (C1, C3) on 1447 truth dates.
6. One rehearsal through the manual workflow in January 2027, on devices you choose.

I did not change any app or script code for this round.
