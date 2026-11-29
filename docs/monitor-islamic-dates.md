# Monitor Ramadan and Eid date delivery

The standalone Cloudflare Worker checks the public date feed and GitHub’s scheduled detector once an hour. It has no public web endpoint and runs independently of the existing Mawaqit Worker. Merging the code makes the GitHub alert workflow available. Cloudflare starts checking only after the operator deploys the Worker and supplies its credential.

## What it checks

The Worker reads the production `main` commit and compares the public signing key with the key bundled from the reviewed checkout. It waits quietly while production lacks the signing key or the alert workflow. Once both are available, the Worker records activation in one free Workers KV key. If the production files disappear later, the Worker reports a failure. Keep the namespace when updating the Worker.

For each year checked, the Worker compares the two compatibility files with the approved Git record. It verifies the signed file with Web Crypto and compares the signed dates and revision. It also checks that the date detector is enabled and its latest completed scheduled run succeeded within 30 hours. A new year is checked once its approved file exists.

The normal hourly check covers all published years while there are four or fewer. For a larger archive it checks the known year 1447, the current Hijri year if published, the most recent published year, and a rotating selection of older years. A tick checks at most four years. At most four year files are downloaded at once. Cloudflare's Free plan permits 50 subrequests and 10 ms of CPU time per scheduled invocation. Network waiting is excluded from CPU time. Check the Worker’s invocation metrics after deployment to confirm live CPU usage. The activation marker uses one KV read per tick and a write on first activation. [Workers limits](https://developers.cloudflare.com/workers/platform/limits/) · [KV limits](https://developers.cloudflare.com/kv/platform/limits/)

## Operator setup on Cloudflare Free

1. Use a Workers Free account with one available Cron Trigger. The dedicated project configuration is `worker/lunar-monitor/wrangler.toml`. Its schedule is minute 13 of every hour, UTC. The public Workers URL and preview URLs are disabled.
2. Create a dedicated fine-grained GitHub token scoped to **only** `kitkat3rd/TunisianPrayerTimes`. Grant **Actions: read and write** for the workflow dispatch. GitHub makes this project’s public records and issues readable without additional repository permissions. The Worker sends a fixed status value to the alert workflow. The GitHub Actions bot uses its own issue permission to mention and assign the maintainer. Store the dedicated token as a Cloudflare secret and rotate it before its expiry. [GitHub token permissions](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens) · [Workflow dispatch](https://docs.github.com/en/rest/actions/workflows#create-a-workflow-dispatch-event)
3. Set the GitHub Actions repository variable `LUNAR_ALERT_ASSIGNEE` and the Worker variable of the same name if another maintainer should receive alerts. Both default to `kitkat3rd`. The relay verifies that the selected recipient matches its configuration.
4. From the `worker` directory, install the pinned toolchain with `npm ci`. Build the local bundle with the dry run below. Read the Worker name and binding in the output.

```sh
npx --no-install wrangler deploy --config lunar-monitor/wrangler.toml --dry-run
```

When the owner is ready to activate the external service, sign in to the intended Cloudflare account and run the following commands from the same directory. Wrangler can provision the single KV namespace during the deployment. Retain its binding for later deployments. Enter the dedicated token at the secret prompt. [Wrangler configuration](https://developers.cloudflare.com/workers/wrangler/configuration/)

```sh
npx --no-install wrangler whoami
npx --no-install wrangler deploy --config lunar-monitor/wrangler.toml
npx --no-install wrangler secret put LUNAR_RELAY_TOKEN --config lunar-monitor/wrangler.toml
```

## Alerts and recovery

The Worker sends a fixed feed or detector failure status to `notify-islamic-date-health.yml`. It uses the detector workflow’s separate delivery option if the dedicated relay has disappeared or cannot accept a dispatch. Both routes call the same bot job. The bot keeps one open issue per incident type. Once both checks pass, the bot closes the delivery issue. Identical open alerts and healthy checks with no open issue do not dispatch another action.

Read the Worker’s invocation result for the specific year, URL or heartbeat failure. If GitHub cannot receive a dispatch, or both relay workflows are unavailable, the invocation fails visibly in Cloudflare. Restore the credential or workflow and the next hourly check retries. The detector also opens a separate issue for each conflicting, overdue or unavailable announcement. A quiet evening outside an event's watch leaves its outstanding issue open for the maintainer.

## Local verification and notification rehearsal

The Python checker supports a one-off read-only check from an operator machine. Install Python 3.12 or later and OpenSSL. The full check verifies all approved years. The legacy check can run before the signed feed rolls out.

```sh
python scripts/monitor_lunar_dates.py watch --legacy-only
python scripts/monitor_lunar_dates.py watch
node --test worker/lunar-monitor/index.test.js
```

An authorized maintainer can rehearse actual notification delivery with the GitHub CLI and the commands below. When the sender is the intended recipient, the CLI dispatches the bot so that GitHub sends a mention. The first command returns exit code 1 for the deliberately triggered test problem. Wait for the bot’s run and receipt of the notification before resolving it. A separate reporting account with issue write access can send alerts directly if necessary.

```sh
python scripts/monitor_lunar_dates.py test-alert --notify
python scripts/monitor_lunar_dates.py test-alert --notify --resolve
```

Before the merge, a specifically authorized rehearsal can use `--relay-workflow check-islamic-dates.yml --relay-ref BRANCH` with both updated workflow files on that branch. The relay does not publish dates. After the merge, the default branch and the dedicated delivery workflow are sufficient.
