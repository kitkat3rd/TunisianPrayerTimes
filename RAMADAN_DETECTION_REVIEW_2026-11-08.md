# Ramadan and Eid dates in Tunisia

The phone and mosque TV use a reviewed announcement from Tunisia’s Mufti to confirm Ramadan and Eid. Until a decision arrives, they show an estimate. A phone user can choose silence for a specific Eid prayer while offline, and a mosque administrator can set a local date for that TV.

## How an announcement reaches a device

1. The detector checks original Tunisian source pages during the announcement window. A direct statement from the Mufti, or an explicit report of his decision from TAP or the national meteorological institute, can support a proposal. Other news coverage needs two independent Tunisian reports. The detector checks what the sources say about the country, event, year and date. Two copies of one wire story count once. A forecast can neither confirm a date nor block the actual decision.
2. A maintainer reviews the evidence. The **Publish a date** form can also prepare an announcement, correction or withdrawal directly. It shows the source, the current date and the proposed date, including the nine-day conversion when the statement gives the first day of Dhul Hijja. Approving a date on the production branch starts publication.
3. GitHub Pages signs the complete year record. Devices check the signature, revision and calendar consistency before replacing their saved dates. They retain the last verified record if a download fails and can receive a correction even when the earlier date was already confirmed. Old clients retain their original download format. [Publication, correction and delivery guide](docs/aid-and-ramadan-date-corrections.md)

## What happens while a date is unknown

**Calendar.** Keep the announced month fixed. For subsequent months, return toward the calculated Umm al-Qura date as soon as a 29- or 30-day month permits. Once the first fast is known, Eid al-Fitr can only fall 29 or 30 days later. For example, a first fast on 9 February 2027 allows Eid on 10 or 11 March. Arafah and Eid al-Adha follow the same start of Dhul Hijja.

**Phone.** An estimated Eid prayer remains visible for planning. Only a confirmed date or the user’s choice for that prayer and date enables its silence window. A changed date updates future alarms. A prayer already in progress retains its end. Optional fasting reminders keep a safety margin when the day might be Eid.

**Mosque TV.** Missing announcements prompt the administrator even on a connected TV. Dismissing a prompt leaves the date automatic. Setting the mosque’s date is a separate action. If it differs from the national date, the settings show both. The public wall announces a definite Eid prayer time only when the date is confirmed nationally or set by the mosque.

**Isha.** The evening prayer follows the next civil day at the prayer location. The default silence in Tunisia is 90 minutes on Ramadan nights, including a possible 30th night while Eid is pending. A user’s explicit end time or duration takes precedence. Adjusting only the start keeps the seasonal default. The Isha end editor can restore that default after a custom end was saved. The timetable shows the actual scheduled end.

## Evidence and release checks

- **Authority.** For Eid al-Adha 1447, the meteorological institute’s 15 May 2026 forecast produces no proposed date. The Mufti’s decision reported by TAP on 16 May establishes 27 May even with the forecast present. A conflict between actual announcements needs review. [Crescent forecast](https://www.meteo.tn/ar/dhou-el-hijja) · [TAP’s report of the decision](https://www.tap.info.tn/fr/Portail-%C3%A0-la-Une-FR-top/20188078-l-a%C3%AFd-al-adha)
- **Estimates.** With only earlier events supplied, the calendar matched 44 of 52 historical dates, up from 38 with the previous rule. The estimated ranges covered all 52 observations. Eight rely solely on foreign records. Future announcements can fall outside the observed range. [Historical dates and source notes](test-data/islamic-calendar/tunisia-observed-1430-1447.tsv)
- **Delivery and withdrawal.** On 29 November 2026 the OnePlus and Fire TV read a signed test feed for 1448. Confirming the estimated Eid date activated the chosen phone alarms and the TV notice. Moving it one day moved both. Withdrawal removed both. Each device retained the corrected date through an offline restart and rejected a stale record and an invalid signature. The dates in this rehearsal were hypothetical. [Reproduce the rehearsal](docs/aid-and-ramadan-date-corrections.md#rehearse-delivery)
- **Monitoring.** The independent monitor compares the published files with the records approved on the default branch and checks the detector’s last run. The maintainer confirmed receipt of an alert from the GitHub Actions bot. The Cloudflare monitor passed local runtime tests and is ready for deployment after merge. [Monitoring setup](docs/monitor-islamic-dates.md)

## Production rollout

Merge the reviewed code and public verification key from `codex` into `main`. The first production deployment must read back the **signed** 1447 record and the two compatibility files. Then distribute the phone and TV packages with the matching verification key. Phone release `v2.143` still uses the old download address.

Deploy the independent hourly check to Cloudflare Workers on the free plan. It can run while the maintainer’s PC is off. Repeat the phone and TV delivery rehearsal in January 2027 on the release candidate. The calculated first fast is 8 February 2027. Tunisia’s actual date will depend on the announcement.
