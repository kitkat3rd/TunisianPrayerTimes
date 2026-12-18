import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runMonitor } from "./index.js";

const repo = "kitkat3rd/TunisianPrayerTimes";
const commit = "9".repeat(40);
const data = "data/official-islamic-dates";
const keyFile = "config/islamic-dates-public.pem";
const relay = "notify-islamic-date-health.yml";
const clock = new Date("2027-01-12T12:00:00Z");
const fixtures = new URL("../../test-data/islamic-calendar/", import.meta.url);
const key = await readFile(new URL("test-verification-key.pem", fixtures), "utf8");
const relayWorkflow = await readFile(new URL(`../../.github/workflows/${relay}`, import.meta.url), "utf8");
const envelopes = await Promise.all(["signed-1447.json", "signed-1447-correction.json", "signed-1447-withdrawal.json"]
    .map(name => readFile(new URL(name, fixtures), "utf8")));

function datesIn(envelope) {
    return JSON.parse(atob(JSON.parse(envelope).payload));
}

// All GitHub, Pages, storage and alert traffic stays inside this fixture.
class MonitorServices {
    signed = envelopes[0];
    approved = datesIn(this.signed);
    workflowState = "active";
    lastRun = clock.toISOString();
    conclusion = "success";
    ready = true;
    history = [1447];
    slowArchive = false;
    relayStatus = 204;
    issues = [];
    requests = [];
    dispatches = [];
    saved = new Map();
    token = "fixture-token-with-no-credentials";
    connections = 0;
    peakConnections = 0;

    async fetch(input, options) {
        const request = new Request(input, options);
        const url = new URL(request.url);
        this.requests.push(request);
        this.peakConnections = Math.max(this.peakConnections, ++this.connections);
        try {
            await Promise.resolve();
            if (url.hostname === "api.github.com") {
                const path = url.pathname.replace(`/repos/${repo}`, "");
                if (path === "/git/ref/heads/main") return Response.json({object: {type: "commit", sha: commit}});
                if (path === `/contents/${data}`) return Response.json(this.history.map(year => ({
                    type: "file", name: `${year}.json`, sha: "1".repeat(40),
                })));
                if (path.endsWith("/dispatches") && request.method === "POST") {
                    if (path.endsWith(`/${relay}/dispatches`) && this.relayStatus !== 204) {
                        return new Response(null, {status: this.relayStatus});
                    }
                    this.dispatches.push(await request.json());
                    return new Response(null, {status: 204});
                }
                if (path.endsWith("/check-islamic-dates.yml")) return Response.json({state: this.workflowState});
                if (path.endsWith("/check-islamic-dates.yml/runs")) return Response.json({workflow_runs: [{
                    run_started_at: this.lastRun, conclusion: this.conclusion,
                }]});
                if (path === "/issues") return Response.json(this.issues);
            }
            if (url.hostname === "raw.githubusercontent.com") {
                const path = url.pathname.replace(`/${repo}/${commit}/`, "");
                if (path === keyFile) return this.ready ? new Response(key) : new Response(null, {status: 404});
                if (path === `.github/workflows/${relay}`) {
                    return this.ready ? new Response(relayWorkflow) : new Response(null, {status: 404});
                }
                if (path === `${data}/1447.json`) return Response.json(this.approved);
                if (path.startsWith(`${data}/`)) return new Response(null, {status: 404});
            }
            if (url.hostname === "kitkat3rd.github.io") {
                const path = url.pathname.replace("/TunisianPrayerTimes/", "");
                if (this.slowArchive && !path.endsWith("1447.json")) {
                    // A missing approved record returns immediately. Its other probes are still in flight.
                    await new Promise(resolve => setTimeout(resolve, 8));
                    return new Response(null, {status: 404});
                }
                if (path === `${data}/v2/1447.json`) {
                    return this.signed === null ? new Response(null, {status: 404}) : new Response(this.signed);
                }
                if (path === `${data}/1447.json` || path === "ramadan-override-1447.json") {
                    return Response.json(this.approved);
                }
            }
            throw new Error(`Unexpected monitor request: ${request.method} ${url}`);
        } finally {
            this.connections--;
        }
    }

    async run() {
        this.requests = [];
        this.dispatches = [];
        this.peakConnections = 0;
        const result = await runMonitor({
            LUNAR_RELAY_TOKEN: this.token,
            LUNAR_ALERT_ASSIGNEE: "kitkat3rd",
            LUNAR_MONITOR_STATE: {
                get: async key => this.saved.get(key) ?? null,
                put: async (key, value) => this.saved.set(key, value),
            },
        }, {fetcher: this.fetch.bind(this), now: clock, publicKeyPem: key});
        assert.ok(this.requests.length <= 50, `Used ${this.requests.length} external subrequests`);
        assert.ok(this.peakConnections <= 6, `Opened ${this.peakConnections} concurrent requests`);
        for (const request of this.requests) {
            if (new URL(request.url).hostname !== "api.github.com") {
                assert.equal(request.headers.has("authorization"), false, request.url);
            }
            if (request.method !== "GET") {
                assert.equal(request.method, "POST");
                const workflows = [relay, "check-islamic-dates.yml"];
                assert.ok(workflows.some(name => request.url ===
                    `https://api.github.com/repos/${repo}/actions/workflows/${name}/dispatches`), request.url);
                assert.ok(request.headers.get("authorization")?.includes(this.token));
            }
        }
        return result;
    }
}

test("WebCrypto verifies the app fixtures as an announcement changes, then is withdrawn", async () => {
    const service = new MonitorServices();
    for (const envelope of envelopes) {
        service.signed = envelope;
        service.approved = datesIn(envelope);
        const result = await service.run();
        assert.equal(result.state, "healthy", result.problems.join("\n"));
        assert.deepEqual(result.years, [1447]);
        assert.ok(service.requests.some(req => new URL(req.url).pathname.endsWith("/v2/1447.json")));
        assert.deepEqual(service.dispatches, [], `Rejected approved revision ${service.approved.revision}`);
    }
});

test("readiness waits for main, then a missing signed file raises an alert and a rollback cannot rearm waiting", async () => {
    const service = new MonitorServices();
    service.ready = false;
    assert.equal((await service.run()).state, "waiting");
    assert.deepEqual(service.dispatches, []);
    assert.equal(service.saved.has("activated"), false);
    service.ready = true;
    service.signed = null;
    assert.equal((await service.run()).mode, "watch-feed");
    assert.equal(service.saved.get("activated"), "1");
    service.ready = false;
    assert.equal((await service.run()).mode, "watch-feed");
});

test("a large archive keeps checking the known published year within the free subrequest budget", async () => {
    const service = new MonitorServices();
    // The missing test archives should raise an alert while keeping the known-year probe active.
    service.history = Array.from({length: 26}, (_, i) => 1424 + i);
    service.slowArchive = true;
    service.relayStatus = 404;
    const result = await service.run();
    assert.ok(result.years.includes(1447));
    assert.ok(result.years.includes(1449));
    assert.ok(result.years.length <= 4);
    assert.equal(result.mode, "watch-feed");
    assert.deepEqual(service.dispatches.map(body => body.inputs.alert_mode), ["watch-feed"]);
});

test("the published date must match the approved revision even when the old signature is valid", async () => {
    const service = new MonitorServices();
    service.approved = datesIn(envelopes[2]);
    service.signed = envelopes[1];
    await service.run();
    assert.deepEqual(service.dispatches.map(body => body.inputs.alert_mode), ["watch-feed"]);
});

test("the Worker alerts on a corrupt signature or an envelope larger than the app accepts", async () => {
    for (const body of [JSON.stringify({...JSON.parse(envelopes[0]), signature: "eA=="}), envelopes[0].padEnd(8200)]) {
        const service = new MonitorServices();
        service.signed = body;
        await service.run();
        assert.deepEqual(service.dispatches.map(body => body.inputs.alert_mode), ["watch-feed"]);
    }
});

test("duplicate envelope keys make the record unreadable to the app", async () => {
    const service = new MonitorServices();
    const {payload} = JSON.parse(service.signed);
    service.signed = service.signed.replace("{", `{"payload":${JSON.stringify(payload)},`);
    assert.equal((await service.run()).mode, "watch-feed");
});

test("one dispatch identifies a stale detector even when the feed also fails", async () => {
    const service = new MonitorServices();
    service.lastRun = "2027-01-10T12:00:00Z";
    await service.run();
    assert.deepEqual(service.dispatches.map(body => body.inputs.alert_mode), ["watch-heartbeat"]);
    service.signed = "unavailable";
    await service.run();
    assert.deepEqual(service.dispatches.map(body => body.inputs.alert_mode), ["watch-both"]);
});

test("an unchanged open alert causes no repeat dispatch and recovery closes the same alert", async () => {
    const service = new MonitorServices();
    service.issues = [{
        number: 42,
        state: "open",
        title: "Ramadan and Eid date delivery needs attention",
        user: {login: "github-actions[bot]"},
        assignees: [{login: "kitkat3rd"}],
        body: "<!-- tpt-lunar-monitor:watch: -->\n@kitkat3rd\n\n" +
            "- The independent monitor detected a disabled, overdue, or failed scheduled detector run.\n\n" +
            `[Detector runs](https://github.com/${repo}/actions/workflows/check-islamic-dates.yml)\n`,
    }];
    service.workflowState = "disabled_inactivity";
    await service.run();
    assert.deepEqual(service.dispatches, []);
    service.workflowState = "active";
    assert.equal((await service.run()).mode, "watch-recovery");
    assert.deepEqual(service.dispatches, [{ref: "main", inputs: {
        alert_mode: "watch-recovery", expected_assignee: "kitkat3rd",
    }}]);
});

test("when the dedicated relay is missing, dispatch only the fixed alert intent to the fallback", async () => {
    const service = new MonitorServices();
    service.conclusion = "failure";
    service.relayStatus = 404;
    const result = await service.run();
    const posts = service.requests.filter(request => request.method === "POST");
    assert.equal(posts.length, 2);
    assert.ok(posts[1].url.endsWith("/check-islamic-dates.yml/dispatches"));
    assert.deepEqual(service.dispatches, [{ref: "main", inputs: {
        alert_mode: "watch-heartbeat", expected_assignee: "kitkat3rd",
    }}]);
    assert.equal(result.dispatched, true);
});
