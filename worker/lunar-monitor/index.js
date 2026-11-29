// The network client accepts only the fixed repository, its raw files, and its Pages site.
const REPO = "kitkat3rd/TunisianPrayerTimes";
const API = `https://api.github.com/repos/${REPO}`;
const RAW = `https://raw.githubusercontent.com/${REPO}`;
const SITE = "https://kitkat3rd.github.io/TunisianPrayerTimes";
const DATA = "data/official-islamic-dates";
const DETECTOR = "check-islamic-dates.yml";
const RELAY = "notify-islamic-date-health.yml";
const ISSUE_TITLE = "Ramadan and Eid date delivery needs attention";
const ISSUE_MARKER = "<!-- tpt-lunar-monitor:watch: -->";
const FEED_FAILURE = "The independent monitor could not verify the published date files.";
const HEARTBEAT_FAILURE = "The independent monitor detected a disabled, overdue, or failed scheduled detector run.";
const FIELDS = ["hijriYear", "revision", "ramadanStart", "eidFitrDate", "eidAdhaDate"];
const text = new TextDecoder("utf-8", {fatal: true});

function client(fetcher, token) {
  return async (url, {limit = 32_768, optional = false, post} = {}) => {
    const headers = {"User-Agent": "TunisianPrayerTimes-lunar-monitor", "Cache-Control": "no-cache"};
    if (url.startsWith(API + "/") || url.startsWith("https://api.github.com/search/issues?")) {
      headers.Authorization = `Bearer ${token}`;
      headers.Accept = "application/vnd.github+json";
      headers["X-GitHub-Api-Version"] = "2022-11-28";
    }
    if (post) headers["Content-Type"] = "application/json";
    const response = await fetcher(url, {
      method: post ? "POST" : "GET", headers, redirect: "manual",
      signal: AbortSignal.timeout(15000), ...(post ? {body: JSON.stringify(post)} : {}),
    });
    if (!response.ok) {
      await response.body?.cancel();
      if (optional && response.status === 404) return null;
      const error = new Error(`HTTP ${response.status} for ${new URL(url).pathname}`);
      error.status = response.status;
      throw error;
    }
    if (post) {
      await response.body?.cancel();
      return "";
    }
    if (Number(response.headers.get("content-length")) > limit) {
      await response.body?.cancel();
      throw new Error("Response exceeds the monitoring size limit");
    }
    if (!response.body) throw new Error("Missing response body");
    const reader = response.body.getReader();
    const chunks = [];
    let size = 0;
    try {
      for (;;) {
        const {done, value} = await reader.read();
        if (done) break;
        size += value.length;
        if (size > limit) {
          await reader.cancel();
          throw new Error("Response exceeds the monitoring size limit");
        }
        chunks.push(value);
      }
    } finally {
      reader.releaseLock();
    }
    if (chunks.length === 1) return text.decode(chunks[0]);
    const all = new Uint8Array(size);
    let offset = 0;
    for (const chunk of chunks) {
      all.set(chunk, offset);
      offset += chunk.length;
    }
    return text.decode(all);
  };
}

// Finish every response body before starting the next year, including when one URL fails early.
async function batch(requests) {
  const results = await Promise.allSettled(requests);
  const failure = results.find(result => result.status === "rejected");
  if (failure) throw failure.reason;
  return results.map(result => result.value);
}

function flatJson(raw) {
  const value = JSON.parse(raw);
  if (!value || typeof value !== "object" || Array.isArray(value)) throw new Error("Expected a year record");
  // All wire-format records are flat. Detect duplicate keys, including Unicode-escaped spellings,
  // before JSON.parse's last-value behavior can conceal a field Android would reject.
  const names = new Set();
  for (const match of raw.matchAll(/"(?:\\.|[^"\\])*"/g)) {
    let next = match.index + match[0].length;
    while (next < raw.length && " \n\r\t".includes(raw[next])) next++;
    if (raw[next] !== ":") continue;
    const name = JSON.parse(match[0]);
    if (names.has(name)) throw new Error("Duplicate field in year record");
    names.add(name);
  }
  if (Object.values(value).some(v => v !== null && typeof v === "object")) throw new Error("Unexpected nested year data");
  return value;
}

function decode64(value) {
  if (typeof value !== "string" || !value.length) throw new Error("Invalid base64 value");
  const bytes = atob(value);
  if (btoa(bytes) !== value) throw new Error("Non-canonical base64 value");
  return Uint8Array.from(bytes, ch => ch.charCodeAt(0));
}

function pinText(pem) {
  const match = /^-----BEGIN PUBLIC KEY-----\s+([A-Za-z0-9+/=\s]+?)\s+-----END PUBLIC KEY-----$/.exec(pem.trim());
  if (!match) throw new Error("Invalid public verification key");
  return match[1].replace(/\s/g, "");
}

// The Android publisher signs ASN.1 DER. Web Crypto accepts two fixed-width 32-byte integers.
function webCryptoSignature(der) {
  if (der[0] !== 0x30 || der[1] !== der.length - 2) throw new Error("Invalid ECDSA sequence");
  const signature = new Uint8Array(64);
  let pos = 2;
  for (const offset of [0, 32]) {
    if (der[pos++] !== 2) throw new Error("Invalid ECDSA integer");
    const length = der[pos++];
    const end = pos + length;
    if (!length || length > 33 || end > der.length || der[pos] >= 128) throw new Error("Invalid ECDSA length or sign");
    if (der[pos] === 0 && length > 1) {
      if (der[pos + 1] < 128) throw new Error("Invalid ECDSA padding");
      pos++;
    }
    if (end - pos > 32) throw new Error("Oversize ECDSA integer");
    signature.set(der.subarray(pos, end), offset + 32 - (end - pos));
    pos = end;
  }
  if (pos !== der.length) throw new Error("Trailing ECDSA bytes");
  return signature;
}

function sameRecord(first, second) {
  if (first === second) return true;
  if (first === null || second === null || typeof first !== "object" || typeof second !== "object"
      || Array.isArray(first) !== Array.isArray(second)) return false;
  const keys = Object.keys(first);
  return keys.length === Object.keys(second).length && keys.every(k => Object.hasOwn(second, k) && sameRecord(first[k], second[k]));
}

async function verifyYear(year, source, get, key, cryptoApi) {
  const name = `${year}.json`;
  const [approvedText, primary, legacy, signed] = await batch([
    get(`${source}/${DATA}/${name}`), get(`${SITE}/${DATA}/${name}`),
    get(`${SITE}/ramadan-override-${name}`), get(`${SITE}/${DATA}/v2/${name}`, {limit: 8192}),
  ]);
  const approved = flatJson(approvedText);
  if (!sameRecord(approved, flatJson(primary)) || !sameRecord(approved, flatJson(legacy))) {
    throw new Error("Compatibility record differs from approved dates");
  }
  if (approved.hijriYear !== year || !Number.isSafeInteger(approved.revision) || approved.revision < 1
      || !FIELDS.every(k => Object.hasOwn(approved, k))) throw new Error("Incomplete approved date record");
  for (const field of FIELDS.slice(2)) {
    const value = approved[field];
    if (value === null) continue;
    if (typeof value !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(value) ||
        new Date(`${value}T00:00:00Z`).toISOString().slice(0, 10) !== value) throw new Error("Invalid approved date");
  }
  const envelope = flatJson(signed);
  if (Object.keys(envelope).length !== 2 || !Object.hasOwn(envelope, "payload") || !Object.hasOwn(envelope, "signature")) {
    throw new Error("Invalid signed envelope");
  }
  const bytes = decode64(envelope.payload);
  if (!await cryptoApi.subtle.verify({name: "ECDSA", hash: "SHA-256"}, key, webCryptoSignature(decode64(envelope.signature)), bytes)) {
    throw new Error("Invalid date signature");
  }
  const expected = Object.fromEntries(FIELDS.map(k => [k, approved[k]]));
  if (!sameRecord(expected, flatJson(text.decode(bytes)))) throw new Error("Signed revision or dates differ from approval");
}

function yearsToCheck(listing, now) {
  const years = listing.filter(item => item.type === "file" && /^\d{4}\.json$/.test(item.name))
    .map(item => Number(item.name.slice(0, 4))).sort((a, b) => a - b);
  if (!years.includes(1447)) throw new Error("Missing the known published year 1447");
  if (years.length <= 4) return years;
  const currentPart = new Intl.DateTimeFormat("en-u-ca-islamic-umalqura", {year: "numeric", timeZone: "Africa/Tunis"})
    .formatToParts(now).find(p => p.type === "year");
  const current = Number(currentPart?.value);
  const priority = new Set([1447, years.at(-1)]);
  if (years.includes(current)) priority.add(current);
  const remaining = years.filter(y => !priority.has(y));
  const start = Math.floor(now.getTime() / 3_600_000) % remaining.length;
  for (let n = 0; priority.size < 4 && n < remaining.length; n++) priority.add(remaining[(start + n) % remaining.length]);
  return [...priority];
}

async function heartbeat(get, now) {
  const url = `${API}/actions/workflows/${DETECTOR}`;
  if (JSON.parse(await get(url)).state !== "active") throw new Error("Detector workflow is disabled");
  const runs = JSON.parse(await get(`${url}/runs?branch=main&event=schedule&status=completed&per_page=1`, {limit: 100_000}));
  const run = runs.workflow_runs?.[0];
  const started = Date.parse(run?.run_started_at);
  if (!Number.isFinite(started) || now.getTime() - started > 30 * 3_600_000) throw new Error("No recent completed scheduled detector run");
  if (run.conclusion !== "success") throw new Error("Latest scheduled detector run failed");
}

async function deliver(get, assignee, mode) {
  const issues = JSON.parse(await get(`${API}/issues?state=open&creator=github-actions%5Bbot%5D&assignee=${encodeURIComponent(assignee)}&per_page=100`,
    {limit: 512_000}));
  const matches = item => !item.pull_request && item.title === ISSUE_TITLE
    && item.user?.login === "github-actions[bot]" && item.assignees?.some(a => a.login === assignee)
    && item.body?.startsWith(ISSUE_MARKER);
  let issue = issues.find(matches);
  if (!issue && issues.length === 100) {
    // The project's old alert may sit beyond the first page. Search this one title within the request budget.
    const query = `repo:${REPO} is:issue is:open author:app/github-actions assignee:${assignee} in:title "${ISSUE_TITLE}"`;
    const search = JSON.parse(await get(`https://api.github.com/search/issues?q=${encodeURIComponent(query)}&per_page=5`));
    if (search.incomplete_results) throw new Error("Incomplete search for the existing monitor issue");
    issue = search.items.find(matches);
  }
  const body = issue?.body.replaceAll("\r\n", "\n") || "";
  const feed = mode === "watch-feed" || mode === "watch-both";
  const detector = mode === "watch-heartbeat" || mode === "watch-both";
  if ((!issue && mode === "watch-recovery") || (issue && mode !== "watch-recovery"
      && body.includes(FEED_FAILURE) === feed && body.includes(HEARTBEAT_FAILURE) === detector)) return false;
  const post = {ref: "main", inputs: {alert_mode: mode, expected_assignee: assignee}};
  try {
    await get(`${API}/actions/workflows/${RELAY}/dispatches`, {post});
  } catch (error) {
    if (![404, 422].includes(error.status)) throw error;
    // The registered detector can relay the same constrained intent if the dedicated relay was removed.
    await get(`${API}/actions/workflows/${DETECTOR}/dispatches`, {post});
  }
  return true;
}

export async function runMonitor(env, {fetcher = fetch, now = new Date(), cryptoApi = crypto, publicKeyPem} = {}) {
  if (!env.LUNAR_RELAY_TOKEN || !env.LUNAR_MONITOR_STATE || !publicKeyPem) throw new Error("Missing monitor secret, state binding or public key");
  const get = client(fetcher, env.LUNAR_RELAY_TOKEN);
  const assignee = env.LUNAR_ALERT_ASSIGNEE || "kitkat3rd";
  if (!/^[A-Za-z0-9][A-Za-z0-9-]{0,38}$/.test(assignee)) throw new Error("Invalid configured recipient");
  const marked = await env.LUNAR_MONITOR_STATE.get("activated");
  if (marked !== null && marked !== "1") throw new Error("Invalid monitor activation marker");
  const problems = [];
  let source, years = [];
  try {
    const ref = JSON.parse(await get(`${API}/git/ref/heads/main`)).object;
    const head = ref?.sha;
    if (ref?.type !== "commit" || !/^[a-f\d]{40}$/.test(head)) throw new Error("Invalid production commit");
    source = `${RAW}/${head}`;
    const [deployedPin, workflow] = await batch([
      get(`${source}/config/islamic-dates-public.pem`, {optional: true}),
      get(`${source}/.github/workflows/${RELAY}`, {optional: true}),
    ]);
    if (!deployedPin || !workflow) {
      if (marked === null) return {state: "waiting", mode: null, dispatched: false, years, problems};
      throw new Error("Production signing key or alert workflow disappeared after activation");
    }
    if (pinText(deployedPin) !== pinText(publicKeyPem) || !workflow.includes("workflow_dispatch:") || !workflow.includes("alert_mode:")) {
      throw new Error("Production signing key or alert workflow differs from the reviewed configuration");
    }
    if (marked === null) await env.LUNAR_MONITOR_STATE.put("activated", "1");
  } catch (error) {
    if (marked === null) throw error;
    problems.push(`Approved source: ${error.message}`);
  }
  if (source) {
    try {
      const listing = JSON.parse(await get(`${API}/contents/${DATA}?ref=${source.slice(-40)}`, {limit: 512_000}));
      years = yearsToCheck(listing, now);
      const key = await cryptoApi.subtle.importKey("spki", decode64(pinText(publicKeyPem)), {name: "ECDSA", namedCurve: "P-256"}, false, ["verify"]);
      for (const year of years) {
        try { await verifyYear(year, source, get, key, cryptoApi); }
        catch (error) { problems.push(`Year ${year}: ${error.message}`); }
      }
    } catch (error) { problems.push(`Date feed: ${error.message}`); }
  }
  const feedFailed = problems.length > 0;
  let heartbeatFailed = false;
  try { await heartbeat(get, now); }
  catch (error) { heartbeatFailed = true; problems.push(`Detector: ${error.message}`); }
  const mode = feedFailed ? (heartbeatFailed ? "watch-both" : "watch-feed") : (heartbeatFailed ? "watch-heartbeat" : "watch-recovery");
  const dispatched = await deliver(get, assignee, mode);
  return {state: problems.length ? "alert" : "healthy", mode, dispatched, years, problems};
}
