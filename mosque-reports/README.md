# Tunisian Prayer Times statistics and technical reports

[Open the private rollout dashboard](https://mosque-silencing-reports.pages.dev/dashboard). The public service also serves the [privacy policy](https://mosque-silencing-reports.pages.dev/privacy#mosque-reports) and a [health check](https://mosque-silencing-reports.pages.dev/health). The dashboard refreshes every 15 seconds. **Enable desktop alerts** on a reviewer's browser to subscribe to the first observed overdue mosque release, including when the dashboard is closed. Delivery depends on browser and OS notification settings.

On the deployment PC the reviewer key is in `%LOCALAPPDATA%\TunisianPrayerTimes\mosque-reports-review.key`. The adjacent VAPID file signs notifications. Keep both files private and back them up securely. The Worker deployer reads them locally. Android contains the public intake address only.

## Android sharing and release channels

From phone build 156 (2.145), **مشاركة الإحصاءات والتقارير الفنية** in onboarding, settings and mosque-silencing settings controls all automatic reports sent to the app team. It starts off on every channel, including on upgrade from versions that shared data through Firebase. Turning sharing off clears pending automatic counts and batches. Future walks have their own opt-in. Contributors can deliberately send answers or map corrections in either switch state.

Build 157 adds observations attributed to a public mosque boundary. The earlier first-party choice continues to cover build 156 counts. Sending the public mosque identifier and boundary revision requires agreement to the updated description. A contributor can report a missing building from the Prayer tab settings even if mosque silencing has never been enabled.

From `android-app`, use `gradlew.bat :app:assembleDebug` for the dev APK or `gradlew.bat :app:bundleRelease -PmosquePlayBeta=true` for the designated beta AAB. The signed release helper accepts `./build-aab.sh --beta`. Omit the beta flag for a production artifact. An optional `-PmosqueReportsOrigin=https://your-host` targets another deployment.

Automatic uploads use `POST /v1/metrics`. Schema 1 carries mosque setup, faults and prayer-window outcomes. Schema 2 carries general counts by feature, cohort day, build and channel. Schema 3 carries the observation count, public catalogue identifier, boundary revision, detector version, entry or exit, coarse compass sector, position relative to the boundary, and accuracy band. Each batch also carries its reporting day, build, channel, delivery age and random retry key. General batches omit prayer names, exact times, device model and persistent identifiers. Deploy a Worker accepting all three schemas before distributing build 157. Older installed clients continue to use their existing formats. Use build 156 as the start of the first-party series and build 157 for attributed public-boundary evidence.

## Mosque catalogue and detector review

| Reviewer question | Evidence to inspect | How to interpret it |
|---|---|---|
| Which public mosque boundaries need inspection? | Group entries and exits by public catalogue ID, geometry revision, detector version and compass sector. Check the position and accuracy bands. Compare an incident with a successful approach in the same sector when available. | A compass sector describes the side of the outline and may cover several doors. GPS uncertainty can explain an apparent crossing. Repeated observations can come from the same phone. The observed counts support prioritization and cannot establish the true building footprint. |
| Which buildings may be missing? | Review explicit missing-mosque proposals and compare an independent inventory with the catalogue. Inspect the proposed pin, source and nearby listings. | A silent detector or a gap in an external list is insufficient to identify a missing building. Confirm the building and check for alternate names, entrances and duplicates before publishing a catalogue correction. |
| How often does the detector miss an arrival, activate during a pass or release late? | Compare volunteer-entered, exited and passing labels with detector and silence outcomes from the same observation window. Check coverage and unknown results beside each measure. | Use a denominator relevant to the label. An unmarked departure supplies no exit ground truth. A successful DND write and what a volunteer heard are different observations. Keep targeted incidents and prospective field samples visible as separate cohorts. |

The phone can attribute a boundary transition when the observed geometry matches its approved public catalogue outline. An edited private boundary, an unlinked area or ambiguous attribution cannot establish a change to that public outline. Build and geometry revision matter when comparing old and new results. A change to a polygon or a detector can be replayed against a reviewed trace before requesting additional field examples.

Field-trial totals use the UTC day the service received the submission. They exclude withdrawn, duplicate and declined trials. Overall counts include trials without an attributable public polygon. Polygon-specific groups include a volunteer’s labeled mismatch even when the detector recorded no automatic boundary transition. An explicit inbox status filter can recover duplicate or declined receipts for review. The separate missing-building summary shows all review statuses except withdrawals.

To replay a selected walk locally, open it in **Walk maps** and choose **Save walk for replay**. Store the downloaded trace JSON privately. The tool accepts the walk fields directly or wrapped in `payload` or `fields`. Run the following from the repository root. On Windows, use `android-app\gradlew.bat`.

```sh
android-app/gradlew -p mosque-reports/replay run --args='walk.json --corrected corrected.geojson'
```

Omit `--corrected` to replay the captured geometry alone. A correction accepts a single GeoJSON Polygon, MultiPolygon, or a Feature containing one. Specify `--boundary N` to choose which captured outline to replace if there is more than one, using one-based numbering. The replay runs the checkout's Android detector over retained, usable fixes and prints its transitions alongside recorded events and volunteer markers. A clipped or sparse segment may lack earlier detector state. Recorded offsets approximate elapsed time. The replay cannot reconstruct the phone's unrecorded fixes or motion, changes to sampling, DND writes or what the person heard.

For a field trial, the volunteer marks entering and leaving, or passing beside the building, then reviews and sends the result. Inspect the detector decision and the DND operation separately for each marker. The dashboard can flag a late release when the observed release followed the marked exit by at least 60 seconds. A gap in usable fixes, an ambiguous observation window or an early end to the trial can leave a marker unverified. Report the unknown count alongside the fraction of verified mismatches. Volunteers choose which completed trials to send, including those chosen for sampling before their result was known.

## Rollout review

Choose the release channel and build under review. The first-run counts describe opted-in first tasks that start before the timetable is visible. A suggested timetable is an optional intermediate step. Wake and adhan counts distinguish due occurrences, receiver timing, playback or vibration start, intentional suppression, confirmed failures and unresolved outcomes. These measures describe behavior observed on the phone. Hearing an alarm is outside their scope. Comparisons across builds depend on how many eligible observations arrived. Report counts describe uploads and can include multiple observations per batch.

Use the mosque overview for expected observation windows, detector decisions and DND writes. One shared operation can cover several prayer windows. Select an issue group to narrow the overview by model, prayer, build and channel. **Walks** beside that group finds opt-in walks with those attributes. Reports have no participant ID, so this search finds a matching group of walks. The dashboard polls for changed reporting groups, and search in **Walk maps** and **Review inbox** covers the full collection. Lists return 20 results per page and fetch the selected route or submission on demand. **Questions** manages reviewer campaigns separately.

**Walk maps** lists individually shared walks for seven days after receipt. In mosque settings, **مشاركة مسارات المسجد القادمة** opts this installation into future observation windows. The switch starts off on every channel and works independently of coarse summary metrics. Disabling it removes unsent walks. Contributors can withdraw delivered walks from their receipts. Users who never enable it continue to receive ordinary mosque silencing.

The map shows timed location samples, reported accuracy, silencing decisions and nearby enabled mosque polygons as observed by the detector. Release and Play beta capture the detector's existing fixes. Development builds can also supply independent route samples from their local walk recorder. The private viewer draws its own map without sending coordinates to a tile service. The submitted trace can contain up to 4,800 samples. A public map correction follows its existing separate review process.

Build 157 selects a reference when a clean entry or exit comes from a new compass sector for the same public boundary and detector revisions. A qualifying incident can trigger a trace, followed by a clean comparison from the same sector. The phone suppresses a repeated incident of the same kind and context for seven days. It keeps up to 256 recent selection keys locally, expiring keys after 90 days. Each voluntary field trial has a one-in-twenty chance of selection before its outcome is known. The selected trace includes available fixes within two minutes on either side of the relevant markers or technical events. An entry and an exit can contribute separate segments. A field-sample trace can lack a submitted volunteer label, and an incident can lack a verified public mosque. Routine repetitions normally contribute to coarse counts when the app has the relevant reporting choice. Precise uploads wait for unmetered connectivity. Prior builds can contribute walks with no selection metadata.

Use the first-fault feed for early warnings, then compare completed windows for the same prayer, build, manufacturer, model and Android API level. The dashboard counts final outcomes independently of the early fault feed. It shows counts for small samples and begins showing percentages at ten attempts. Regression flags compare the newest two builds within a prayer and channel using non-overlapping 95% Wilson intervals at twenty or more attempts per build. These thresholds are operational defaults.

The phone stores the outbox and pending counts in no-backup storage. It batches routine counts for background delivery, queues urgent mosque faults promptly and retries transient failures after connectivity returns. A random ID belongs to one immutable batch or report. The Worker aggregates counts on receipt, retains daily groups for a rolling ninety-day period, removes individual fault details after seven days and deduplicates retries for sixteen days. Queued reports expire on the phone after fourteen days. Cloudflare Worker observability is disabled in the deployment configuration. The reporting database does not retain IP addresses or persistent device IDs. A mosque report's device model is shared by units of the same model.

Use **Feedback and map corrections** to review voluntary answers or suggestions. A contributor's private receipt can show a decision, a clarification or a published version. For map work:

1. Load the current Android mosque GeoJSON in the reviewer dashboard to overlay the proposal and see nearby listings. Review a candidate for an existing owner or duplicate.
2. Stage a case in a new private directory with `python mosque-reports/catalogue.py stage RECEIPT NEW_DIRECTORY`. Follow the [mosque investigation guide](../docs/mosque-investigation-guide.md) and the existing catalogue validation and publication workflow.
3. Mark the proposal accepted after review. Once the catalogue is actually released, use `python mosque-reports/catalogue.py published RECEIPT PUBLIC_CATALOGUE_ID RELEASED.apk --version VERSION` to verify that artifact and update the receipt. Published versions can already be present on other devices. A linked local area on an existing phone offers an explicit preview before applying a changed outline.

To compare an independent inventory locally, run the following from the repository root, choosing a new private output file outside the repository.

```sh
python mosque-reports/compare_inventory.py --inventory mosque-dataset/mosques.db --output ../inventory-review.json
```

The default comparison catalogue is the Android app's bundled GeoJSON. For another independent source, pass a GeoJSON FeatureCollection of Points and a description with `--source`. Load the generated comparison JSON in the reviewer dashboard. The report retains the source description, an inventory digest and a catalogue digest so reviewers can identify the inputs. Inspect rows marked **candidate** first, then **uncertain**. **Likely covered** and **duplicate** identify possible matches to check. **Unlocated** means the input lacked usable coordinates. The file stays local and a reviewer can investigate an entry with the existing catalogue process. Confirm a mosque and its location through independent evidence. Publication of source data requires the source’s own authorization.

The question form publishes one reviewed Arabic multiple-choice question at a time. Record its owner, the product decision, answer options, expiry and response target. It is offered when a sampled volunteer next opens the Prayer tab outside observation hours, at most once per fourteen days. Skipping sends no answer.

## Deployment and checks

Run `node --test mosque-reports/worker.test.mjs mosque-reports/evidence-intake.test.mjs mosque-reports/evidence-review.test.mjs` with Node 24 or newer. Use `python mosque-reports/deploy.py` with a Cloudflare Workers deployment token supplied in `CLOUDFLARE_API_TOKEN`. The script checks account and service ownership, applies the SQLite Durable Object binding, uploads code, dashboard and privacy page, keeps the account-level Worker hostname disabled, publishes the neutral Pages gateway and runs synthetic checks. A subsequent `python mosque-reports/deploy.py --smoke-only` needs only the reviewer key. Development and deployment on this workstation use the configured HTTP proxy with verified TLS.

Synthetic reports and map suggestions use separate Durable Objects. The inspector at `/dashboard?synthetic=1` displays fixtures after reviewer sign-in. Real reports use the ordinary dashboard. The public intake never returns a private metric or review queue.

For an isolated local run, use `node mosque-reports/local.mjs`, `adb reverse tcp:8788 tcp:8788` and a debug build made with `-PmosqueDevLocal=true`. The normal dev APK points at the public service. The local runner listens only on loopback and creates its own reviewer key.

## Play release handoff

Before distributing the Android release, reconcile the Play Console Data safety declaration with the shipped configuration. General first-party batches carry the feature, reporting day, build/channel and bounded counters or duration ranges. Mosque setup and prayer-window reports also identify device manufacturer/model and Android API level. Prayer-window reports identify prayer type, mosque catalogue and detector version. Public-boundary batches identify the catalogue building and geometry revision, with coarse transition and accuracy bands. Precise walks have a separate choice. Voluntary labels, public map submissions and their receipts follow their own submission flow. The Play listing needs a separate update when distributing the release. [Reporting service policy](https://mosque-silencing-reports.pages.dev/privacy#mosque-reports)
