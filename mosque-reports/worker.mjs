import { check, fields, Invalid, metric, ticket, uuid, walkOffer } from './validation.mjs';
import dashboard from './dashboard.html';
import dashboardStyle from './dashboard.css';
import googleSatellite from './google-satellite.html';
import privacy from './privacy.html';
import publicMosqueList from './public-mosques.txt';
import { subscriptionEndpoint, sendPush, serviceWorker } from './alerts.mjs';
// One listed mosque on a line: its identifier, then a tab and its public name when it has one.
const publicMosqueNames = new Map(
  publicMosqueList.split(/\r?\n/).map((line) => {
    const [id, ...name] = line.split('\t');
    return [id, name.join(' ')];
  }),
);
const publicMosqueIds = new Set(publicMosqueNames.keys());
const dayMs = 86400000;
// Healthy examples kept of one side of one mosque. A phone asks before it sends another.
const referenceWalksWanted = 3;
const utcDay = (timestamp) => new Date(timestamp).toISOString().slice(0, 10);
const firstRetainedDay = (now) => utcDay(now - 89 * dayMs);
const walkEvidenceColumns = {
  selection: 'TEXT', catalogue_id: 'TEXT', boundary_revision: 'TEXT', detector: 'INTEGER',
  entry_sector: 'TEXT', exit_sector: 'TEXT', incident: 'TEXT',
};
function receiptRange(query, now) {
  const days = Number(query.get('days') ?? 7);
  check(Number.isInteger(days) && days >= 1 && days <= 90);
  check(query.has('start') === query.has('through'));
  const start = query.get('start') ?? utcDay(now - (days - 1) * dayMs);
  const through = query.get('through') ?? utcDay(now);
  for (const day of [start, through]) {
    const time = Date.parse(day);
    check(/^\d{4}-\d{2}-\d{2}$/.test(day) && Number.isFinite(time) && utcDay(time) === day);
  }
  check(start >= firstRetainedDay(now) && start <= through && through <= utcDay(now));
  return { start, through, after: Date.parse(start), until: Date.parse(through) + dayMs };
}
function trialFilters(query) {
  const where = [], params = [];
  for (const name of ['sampling', 'channel', 'build', 'detector']) {
    const value = query.get(name);
    if (!value) continue;
    const numeric = name === 'build' || name === 'detector';
    if (numeric) check(/^\d+$/.test(value) && Number.isSafeInteger(Number(value)) && Number(value) > 0);
    else check((name === 'sampling' ? ['ordinary', 'random'] : ['dev', 'beta', 'production']).includes(value));
    where.push(`json_extract(payload,'$.${name}')=?`);
    params.push(numeric ? Number(value) : value);
  }
  return { where, params };
}
const json = (data, status = 200) =>
  Response.json(data, {
    status,
    headers: {
      'Cache-Control': 'no-store',
      'X-Content-Type-Options': 'nosniff',
    },
  });
const forbidden = () => json({ error: 'Access denied' }, 403);
async function digest(s) {
  const bytes = await crypto.subtle.digest(
    'SHA-256',
    new TextEncoder().encode(s),
  );
  return Array.from(new Uint8Array(bytes), (x) =>
    x.toString(16).padStart(2, '0'),
  ).join('');
}
function token(req) {
  return (req.headers.get('Authorization') || '').replace(/^Bearer /, '');
}
// A dashboard session lasts 8 hours. The cookie holds the time the session ends and a seal that only the reviewer
// key can make, so a copied cookie stops working at that time.
const sessionMs = 8 * 3600 * 1000;
async function sessionSeal(key, until) {
  const bytes = (s) => new TextEncoder().encode(s);
  const secret = await crypto.subtle.importKey(
    'raw',
    bytes(key),
    { name: 'HMAC', hash: 'SHA-256' },
    false,
    ['sign'],
  );
  const seal = await crypto.subtle.sign('HMAC', secret, bytes('review-session:' + until));
  return Array.from(new Uint8Array(seal), (x) => x.toString(16).padStart(2, '0')).join('');
}
async function validSession(cookie, key, now) {
  const [until, seal, more] = (cookie || '').split('.');
  return (
    more === undefined &&
    /^[0-9]{13}$/.test(until) &&
    Number(until) > now &&
    Number(until) <= now + sessionMs &&
    seal === (await sessionSeal(key, until))
  );
}
async function authorized(req, env) {
  if (!env.REVIEW_KEY) return false;
  const cookie = (req.headers.get('Cookie') || '')
    .split(';')
    .map((x) => x.trim())
    .find((x) => x.startsWith('review='))
    ?.slice(7);
  return (
    (await digest(token(req))) === (await digest(env.REVIEW_KEY)) ||
    (await validSession(cookie, env.REVIEW_KEY, Date.now()))
  );
}
async function body(req, limit = 100000) {
  const reader = req.body?.getReader();
  check(reader);
  const parts = [];
  let len = 0;
  try {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      len += value.length;
      check(len <= limit, 'Request too large');
      parts.push(value);
    }
  } finally {
    await reader.cancel().catch(() => {});
  }
  try {
    return JSON.parse(await new Blob(parts).text());
  } catch {
    throw new Invalid('Invalid JSON');
  }
}
const page = () =>
  new Response(dashboard, {
    headers: {
      'Content-Type': 'text/html; charset=utf-8',
      'Cache-Control': 'no-store',
      'Referrer-Policy': 'no-referrer',
      'X-Frame-Options': 'DENY',
      'Content-Security-Policy':
        "default-src 'none'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; connect-src 'self' https://tile.googleapis.com; img-src 'self' blob: https://tile.openstreetmap.org https://tile.googleapis.com https://server.arcgisonline.com; frame-src 'self'; frame-ancestors 'none'; form-action 'self'; base-uri 'none'",
    },
  });
export default {
  async fetch(req, env) {
    const url = new URL(req.url),
      path = url.pathname;
    try {
      if (path === '/google-satellite' && req.method === 'GET')
        return new Response(googleSatellite, {
          headers: {
            'Content-Type': 'text/html; charset=utf-8',
            'Cache-Control': 'no-store',
            'Referrer-Policy': 'origin',
            'Content-Security-Policy':
              "sandbox allow-scripts; default-src 'none'; script-src 'unsafe-inline' 'unsafe-eval' https://maps.googleapis.com https://maps.gstatic.com; style-src 'unsafe-inline' https://fonts.googleapis.com; img-src data: blob: https://*.google.com https://*.googleapis.com https://*.gstatic.com https://*.googleusercontent.com https://*.ggpht.com; connect-src https://*.googleapis.com https://*.google.com https://*.gstatic.com; font-src https://fonts.gstatic.com; worker-src blob:; frame-src https://*.google.com; frame-ancestors 'self'; base-uri 'none'",
          },
        });
      if (path === '/dashboard.css' && req.method === 'GET')
        return new Response(dashboardStyle, {
          headers: {
            'Content-Type': 'text/css; charset=utf-8',
            'Cache-Control': 'no-cache',
            'X-Content-Type-Options': 'nosniff',
          },
        });
      if (path === '/privacy' && req.method === 'GET')
        return new Response(privacy, {
          headers: {
            'Content-Type': 'text/html; charset=utf-8',
            'X-Content-Type-Options': 'nosniff',
          },
        });
      if (path === '/alerts-sw.js' && req.method === 'GET')
        return new Response(serviceWorker, {
          headers: {
            'Content-Type': 'application/javascript',
            'Cache-Control': 'no-store',
          },
        });
      if (path === '/health' && req.method === 'GET')
        return json({ service: 'mosque-reports', schema: 1, metric_schemas: [1, 2, 3] });
      if ((path === '/' || path === '/dashboard') && req.method === 'GET')
        return page();
      if (
        path.startsWith('/admin/') &&
        req.method !== 'GET' &&
        req.headers.has('Origin') &&
        req.headers.get('Origin') !== url.origin
      )
        return forbidden();
      if (path === '/admin/login' && req.method === 'POST') {
        if (
          !env.REVIEW_KEY ||
          (await digest((await body(req)).key || '')) !==
            (await digest(env.REVIEW_KEY))
        )
          return forbidden();
        const until = Date.now() + sessionMs;
        return new Response(null, {
          status: 204,
          headers: {
            'Set-Cookie':
              'review=' +
              until +
              '.' +
              (await sessionSeal(env.REVIEW_KEY, until)) +
              '; HttpOnly; Secure; SameSite=Strict; Path=/; Max-Age=28800',
            'Cache-Control': 'no-store',
          },
        });
      }
      // Sign-out removes the session from this browser. The page cannot do it: the cookie is HttpOnly.
      if (path === '/admin/logout' && req.method === 'POST')
        return new Response(null, {
          status: 204,
          headers: {
            'Set-Cookie': 'review=; HttpOnly; Secure; SameSite=Strict; Path=/; Max-Age=0',
            'Cache-Control': 'no-store',
          },
        });
      const admin = path.startsWith('/admin/');
      if (admin && !(await authorized(req, env))) return forbidden();
      // The dashboard shows a listed mosque by its public name. The names are the published catalogue's.
      if (path === '/admin/mosques' && req.method === 'GET')
        return json({
          names: Object.fromEntries([...publicMosqueNames].filter(([, name]) => name)),
        });
      const ticketRoute =
        path === '/v1/tickets' || /^\/v1\/tickets\/[0-9a-f-]{36}$/.test(path);
      if (
        !(
          admin ||
          ticketRoute ||
          (path === '/v1/walks' && req.method === 'POST') ||
          (path === '/v1/walks/wanted' && req.method === 'POST') ||
          path === '/v1/metrics' ||
          (path === '/v1/question' && req.method === 'GET')
        )
      )
        return json({ error: 'Not found' }, 404);
      const smokeKey = req.headers.get('X-Report-Smoke');
      const fixture = Boolean(
        smokeKey &&
          env.REVIEW_KEY &&
          (await digest(smokeKey)) === (await digest(env.REVIEW_KEY)),
      );
      if (req.headers.has('X-Report-Smoke') && !fixture) return forbidden();
      const synthetic =
        fixture ||
        (admin &&
          (path === '/admin/smoke' ||
            url.searchParams.get('synthetic') === '1'));
      const ledger =
        path.includes('tickets') ||
        path.includes('question') ||
        path.includes('walks') ||
        path.includes('inbox') ||
        path === '/admin/evidence'
          ? 'tickets'
          : 'metrics';
      const name = (synthetic ? 'synthetic-' : 'live-') + ledger;
      const store = env.LEDGER.get(env.LEDGER.idFromName(name));
      return await store.fetch(req);
    } catch (e) {
      return e instanceof Invalid
        ? json({ error: e.message }, 400)
        : json({ error: 'Service unavailable' }, 503);
    }
  },
};

export class ReportLedger {
  constructor(ctx, env) {
    this.ctx = ctx;
    this.sql = ctx.storage.sql;
    this.env = env;
    this.sql
      .exec(`CREATE TABLE IF NOT EXISTS seen(id TEXT PRIMARY KEY, created INTEGER);
      CREATE INDEX IF NOT EXISTS seen_age ON seen(created);
      CREATE TABLE IF NOT EXISTS totals(group_key TEXT PRIMARY KEY, day TEXT, info TEXT, reports INTEGER, counters TEXT, last_seen INTEGER);
      CREATE INDEX IF NOT EXISTS totals_day ON totals(day);
      CREATE TABLE IF NOT EXISTS metric_intake(day TEXT PRIMARY KEY, accepted INTEGER, duplicates INTEGER, rejected INTEGER);
      CREATE TABLE IF NOT EXISTS faults(id TEXT PRIMARY KEY, received INTEGER, info TEXT);
      CREATE TABLE IF NOT EXISTS outages(cursor INTEGER PRIMARY KEY, received INTEGER, info TEXT);
      CREATE INDEX IF NOT EXISTS outages_age ON outages(received);
      CREATE INDEX IF NOT EXISTS faults_age ON faults(received);
      CREATE TABLE IF NOT EXISTS tickets(id TEXT PRIMARY KEY, proof TEXT NOT NULL, kind TEXT, payload TEXT, status TEXT, reason TEXT, version TEXT, created INTEGER, updated INTEGER);
      CREATE INDEX IF NOT EXISTS ticket_kind_created ON tickets(kind, created);
      CREATE TABLE IF NOT EXISTS questions(id TEXT PRIMARY KEY, config TEXT, expires INTEGER, target INTEGER, answered INTEGER, active INTEGER);
      CREATE TABLE IF NOT EXISTS replies(id TEXT PRIMARY KEY, reply TEXT);
      CREATE TABLE IF NOT EXISTS subscribers(endpoint TEXT PRIMARY KEY);
      CREATE TABLE IF NOT EXISTS pending_push(endpoint TEXT PRIMARY KEY, first_seen INTEGER);
      CREATE TABLE IF NOT EXISTS walk_throttle(bucket INTEGER PRIMARY KEY,n INTEGER);
      CREATE TABLE IF NOT EXISTS throttle(bucket INTEGER PRIMARY KEY,n INTEGER);`);
    if (
      !this.sql
        .exec("SELECT 1 FROM sqlite_master WHERE name='metric_updates'")
        .toArray().length
    ) {
      ctx.storage.transactionSync(() => {
        this.sql.exec(
          'CREATE TABLE metric_updates(seq INTEGER PRIMARY KEY AUTOINCREMENT,group_key TEXT UNIQUE NOT NULL)',
        );
        this.sql.exec(
          'INSERT INTO metric_updates(group_key) SELECT group_key FROM totals ORDER BY group_key',
        );
      });
    }
    this.sql.exec('CREATE TABLE IF NOT EXISTS walk_cards(cursor INTEGER PRIMARY KEY,id TEXT UNIQUE,day TEXT,prayer TEXT,model TEXT,channel TEXT,build INTEGER,points INTEGER,boundaries INTEGER,outcome TEXT,created INTEGER)');
    const columns = new Set(this.sql.exec('PRAGMA table_info(walk_cards)').toArray().map((row) => row.name));
    const missing = Object.entries(walkEvidenceColumns).filter(([name]) => !columns.has(name));
    if (missing.length) {
      ctx.storage.transactionSync(() => {
        for (const [name, type] of missing) this.sql.exec('ALTER TABLE walk_cards ADD COLUMN ' + name + ' ' + type);
        this.sql.exec('CREATE INDEX IF NOT EXISTS walk_cards_created ON walk_cards(created)');
        this.indexWalks('created>?', Date.now() - 7 * dayMs);
      });
    }
  }
  indexWalks(condition, value) {
    this.sql.exec(
      `INSERT OR REPLACE INTO walk_cards(cursor,id,day,prayer,model,channel,build,points,boundaries,outcome,created,selection,catalogue_id,boundary_revision,detector,entry_sector,exit_sector,incident)
      SELECT rowid,id,json_extract(payload,'$.day'),json_extract(payload,'$.prayer'),json_extract(payload,'$.device_model'),
        json_extract(payload,'$.channel'),json_extract(payload,'$.build'),json_array_length(payload,'$.points'),
        json_array_length(payload,'$.boundaries'),CASE
        WHEN EXISTS(SELECT 1 FROM json_each(payload,'$.events') WHERE json_extract(value,'$[1]') IN ('activation_failed','release_failed','release_overdue')) THEN 'error'
        WHEN EXISTS(SELECT 1 FROM json_each(payload,'$.events') WHERE json_extract(value,'$[1]')='release') THEN 'released'
        WHEN EXISTS(SELECT 1 FROM json_each(payload,'$.events') WHERE json_extract(value,'$[1]')='activation') THEN 'activated'
        ELSE 'observed' END,created,json_extract(payload,'$.selection'),json_extract(payload,'$.catalogue_id'),
        json_extract(payload,'$.boundary_revision'),json_extract(payload,'$.detector'),json_extract(payload,'$.entry_sector'),
        json_extract(payload,'$.exit_sector'),json_extract(payload,'$.incident') FROM tickets WHERE kind='walk' AND payload IS NOT NULL AND ` +
        condition,
      value,
    );
  }
  evidence(url, now) {
    const query = url.searchParams;
    const { start, through, after, until } = receiptRange(query, now);
    const { where, params } = trialFilters(query);
    const receiptWhere = "status!='withdrawn' AND payload IS NOT NULL AND created>=? AND created<?";
    const trials = new Map(), boundaryTrials = new Map();
    const rows = this.sql.exec(
      `SELECT json_extract(payload,'$.sampling') AS sampling, json_extract(payload,'$.channel') AS channel,
       json_extract(payload,'$.build') AS build, json_extract(payload,'$.detector') AS detector,
       json_extract(payload,'$.catalogue_id') AS catalogue_id, json_extract(payload,'$.boundary_revision') AS boundary_revision,
       COALESCE(json_extract(payload,'$.boundary_basis'),'unspecified') AS boundary_basis,
       counter.key AS counter, SUM(counter.value) AS n
       FROM tickets, json_each(json_set(json_extract(payload,'$.technical'),'$.reports',1)) AS counter
       WHERE kind='feedback' AND json_extract(payload,'$.question')='field_v2' AND status NOT IN ('duplicate','declined') AND ` +
       [receiptWhere, ...where].join(' AND ') +
       ' GROUP BY sampling,channel,build,detector,catalogue_id,boundary_revision,boundary_basis,counter.key' +
       ' ORDER BY sampling,channel,build,detector,catalogue_id,boundary_revision,boundary_basis',
      after, until, ...params,
    ).toArray();
    function add(groups, dimensions, counter, n) {
      const key = JSON.stringify(dimensions);
      if (!groups.has(key)) groups.set(key, { ...dimensions, reports: 0, counts: {} });
      const group = groups.get(key);
      if (counter === 'reports') group.reports += n;
      else group.counts[counter] = (group.counts[counter] || 0) + n;
    }
    for (const { sampling, channel, build, detector, catalogue_id, boundary_revision, boundary_basis, counter, n } of rows) {
      const cohort = { sampling, channel, build, detector };
      add(trials, cohort, counter, n);
      if (catalogue_id && boundary_revision) {
        add(boundaryTrials, { ...cohort, catalogue_id, boundary_revision, boundary_basis }, counter, n);
      }
    }
    const missing = this.sql.exec(
      "SELECT status, COUNT(*) AS reports FROM tickets WHERE kind='missing' AND " +
      receiptWhere + ' GROUP BY status ORDER BY status', after, until,
    ).toArray();
    return json({ start, through, trials: [...trials.values()], boundaryTrials: [...boundaryTrials.values()], missing });
  }
  reviewPage(url, walks, now) {
    const query = url.searchParams;
    const size = Number(query.get('limit') || (walks ? 50 : 20));
    const before = Number(query.get('before') || Number.MAX_SAFE_INTEGER);
    check(
      Number.isSafeInteger(before) &&
        before > 0 &&
        Number.isInteger(size) &&
        size >= 1 &&
        size <= 80,
    );
    const term = (query.get('q') || '').trim().toLowerCase();
    check(term.length <= 100);
    const where = walks
      ? ['created>?']
      : ["kind!='walk' AND status!='withdrawn'"];
    const params = walks ? [now - 7 * dayMs] : [];
    if (query.has('start') || query.has('through') || query.has('days')) {
      const { after, until } = receiptRange(query, now);
      where.push('created>=? AND created<?');
      params.push(after, until);
    }
    if (!walks) {
      const trial = trialFilters(query);
      where.push(...trial.where);
      params.push(...trial.params);
      if (query.has('question')) {
        const question = query.get('question');
        check(['field_v2','field_v1','outcome_v1','window_v1','custom_v1'].includes(question));
        where.push("json_extract(payload,'$.question')=?");
        params.push(question);
        if (question === 'field_v2' && !query.get('status')) where.push("status NOT IN ('duplicate','declined')");
      }
      for (const name of ['catalogue_id', 'boundary_revision']) {
        const value = query.get(name);
        if (!value) continue;
        check(name === 'catalogue_id' ? value.length <= 100 : /^[a-f0-9]{16}$/.test(value));
        where.push(`json_extract(payload,'$.${name}')=?`);
        params.push(value);
      }
      if (query.has('boundary_basis')) {
        const basis = query.get('boundary_basis');
        check(['observed_owner', 'nearby_candidate', 'unspecified'].includes(basis));
        where.push("COALESCE(json_extract(payload,'$.boundary_basis'),'unspecified')=?");
        params.push(basis);
      }
    }
    for (const key of walks
      ? ['prayer', 'outcome', 'channel', 'day', 'model', 'build', ...Object.keys(walkEvidenceColumns)]
      : ['kind', 'status']) {
      const value = query.get(key);
      if (value) {
        check(value.length <= (key === 'model' || key === 'catalogue_id' ? 100 : 32));
        where.push(key + '=?');
        params.push(value);
      }
    }
    if (term) {
      const haystack = walks
        ? "id||' '||model||' '||build||' '||day||' '||prayer||' '||coalesce(catalogue_id,'')||' '||coalesce(selection,'')"
        : "id||' '||kind||' '||coalesce(json_extract(payload,'$.public_name'),'')||' '||coalesce(json_extract(payload,'$.answer'),'')||' '||coalesce(json_extract(payload,'$.message'),'')||' '||coalesce(json_extract(payload,'$.catalogue_id'),'')";
      where.push('instr(lower(' + haystack + '),?)>0');
      params.push(term);
    }
    const source = walks ? 'walk_cards' : 'tickets',
      cursor = walks ? 'cursor' : 'rowid';
    const from = ' FROM ' + source + ' WHERE ' + where.join(' AND ');
    const total = this.sql
      .exec('SELECT count(*) AS n' + from, ...params)
      .one().n;
    const columns = walks
      ? '*'
      : `rowid AS cursor,id,kind,status,created,updated,
      substr(coalesce(nullif(json_extract(payload,'$.public_name'),''),json_extract(payload,'$.answer'),json_extract(payload,'$.message'),json_extract(payload,'$.reason'),''),1,130) AS subject`;
    const rows = this.sql
      .exec(
        'SELECT ' +
          columns +
          from +
          ' AND ' +
          cursor +
          '<? ORDER BY ' +
          cursor +
          ' DESC LIMIT ?',
        ...params,
        before,
        size + 1,
      )
      .toArray();
    return json({
      items: rows.slice(0, size),
      total,
      next: rows.length > size ? rows[size - 1].cursor : null,
    });
  }
  async alarm() {
    this.prune(Date.now());
    for (const row of this.sql
      .exec('SELECT endpoint,first_seen FROM pending_push LIMIT 60')
      .toArray()) {
      if (Date.now() - row.first_seen > 3600000) {
        this.sql.exec(
          'DELETE FROM pending_push WHERE endpoint=?',
          row.endpoint,
        );
        continue;
      }
      try {
        const result = await sendPush(row.endpoint, this.env.PUSH_PRIVATE);
        if (result.ok || result.status === 404 || result.status === 410)
          this.sql.exec(
            'DELETE FROM pending_push WHERE endpoint=?',
            row.endpoint,
          );
        if (result.status === 404 || result.status === 410)
          this.sql.exec(
            'DELETE FROM subscribers WHERE endpoint=?',
            row.endpoint,
          );
      } catch {}
    }
    const pending = this.sql
      .exec('SELECT COUNT(*) AS n FROM pending_push')
      .one().n;
    await this.ctx.storage.setAlarm(Date.now() + (pending ? 60000 : dayMs));
  }
  prune(now) {
    const earliestDay = firstRetainedDay(now);
    this.ctx.storage.transactionSync(() => {
      this.sql.exec(
        'DELETE FROM metric_updates WHERE group_key IN (SELECT group_key FROM totals WHERE day<?)',
        earliestDay,
      );
      this.sql.exec('DELETE FROM totals WHERE day<?', earliestDay);
      this.sql.exec('DELETE FROM metric_intake WHERE day<?', earliestDay);
    });
    this.sql.exec('DELETE FROM walk_cards WHERE created<=?', now - 7 * dayMs);
    this.sql.exec(
      "UPDATE tickets SET payload=NULL,status='expired',updated=? WHERE kind='walk' AND payload IS NOT NULL AND created<=?",
      now,
      now - 7 * dayMs,
    );
    this.sql.exec(
      "DELETE FROM tickets WHERE kind='walk' AND status='expired' AND updated<?",
      now - 16 * dayMs,
    );
    this.sql.exec('DELETE FROM seen WHERE created<?', now - 16 * dayMs);
    this.sql.exec('DELETE FROM faults WHERE received<?', now - 7 * dayMs);
    this.sql.exec('DELETE FROM outages WHERE received<=?', now - 7 * dayMs);
    this.sql.exec(
      "DELETE FROM tickets WHERE status IN ('withdrawn','published','duplicate','declined','closed') AND updated<?",
      now - 90 * dayMs,
    );
    this.sql.exec(
      'DELETE FROM replies WHERE id NOT IN (SELECT id FROM tickets)',
    );
    this.sql.exec(
      'DELETE FROM throttle WHERE bucket<?',
      Math.floor(now / 60000) - 1,
    );
  }
  recordIntake(now, outcome) {
    this.sql.exec(
      `INSERT INTO metric_intake VALUES(?,?,?,?) ON CONFLICT(day) DO UPDATE SET
       accepted=accepted+excluded.accepted,duplicates=duplicates+excluded.duplicates,rejected=rejected+excluded.rejected`,
      utcDay(now), Number(outcome === 'accepted'), Number(outcome === 'duplicate'), Number(outcome === 'rejected'),
    );
  }
  async fetch(req) {
    const url = new URL(req.url),
      p = url.pathname,
      now = Date.now();
    try {
      if (!(await this.ctx.storage.getAlarm()))
        await this.ctx.storage.setAlarm(now + dayMs);
      if (p === '/v1/question' && req.method === 'GET') {
        const row = this.sql
          .exec(
            'SELECT id,config FROM questions WHERE active=1 AND expires>? AND answered<target ORDER BY rowid DESC LIMIT 1',
            now,
          )
          .toArray()[0];
        if (!row) return json({ question: null });
        const cfg = JSON.parse(row.config);
        return json({
          question: { id: row.id, title: cfg.title, options: cfg.options },
        });
      }
      if (p === '/admin/questions' && req.method === 'GET')
        return json({
          items: this.sql
            .exec('SELECT * FROM questions ORDER BY rowid DESC LIMIT 50')
            .toArray()
            .map((r) => ({
              ...r,
              config: JSON.parse(r.config),
              answers: this.sql
                .exec(
                  "SELECT json_extract(payload,'$.choice') AS choice,COUNT(*) AS n FROM tickets WHERE json_extract(payload,'$.campaign')=? GROUP BY choice",
                  r.id,
                )
                .toArray(),
            })),
        });
      if (p === '/admin/questions' && req.method === 'POST') {
        const d = await body(req);
        fields(d, [
          'title',
          'options',
          'decision',
          'owner',
          'days',
          'target',
          'stop',
        ]);
        if (d.stop) {
          check(uuid(d.stop));
          this.sql.exec('UPDATE questions SET active=0 WHERE id=?', d.stop);
          return json({ stopped: true });
        }
        for (const k of ['title', 'decision', 'owner'])
          check(
            typeof d[k] === 'string' &&
              d[k].trim().length > 0 &&
              d[k].length <= 240,
          );
        check(
          Array.isArray(d.options) &&
            d.options.length >= 2 &&
            d.options.length <= 6 &&
            d.options.every(
              (x) => typeof x === 'string' && x.trim() && x.length <= 120,
            ),
        );
        check(
          Number.isInteger(d.days) &&
            d.days >= 1 &&
            d.days <= 90 &&
            Number.isInteger(d.target) &&
            d.target >= 1 &&
            d.target <= 10000,
        );
        const id = crypto.randomUUID();
        this.ctx.storage.transactionSync(() => {
          this.sql.exec('UPDATE questions SET active=0 WHERE active=1');
          this.sql.exec(
            'INSERT INTO questions VALUES(?,?,?,?,0,1)',
            id,
            JSON.stringify(d),
            now + d.days * dayMs,
            d.target,
          );
        });
        return json({ id }, 201);
      }
      if (p === '/admin/alerts' && req.method === 'GET')
        return json({ publicKey: this.env.PUSH_PUBLIC || null });
      if (p === '/admin/alerts' && req.method === 'POST') {
        const input = await body(req);
        fields(input, ['endpoint']);
        const endpoint = subscriptionEndpoint(input.endpoint);
        this.sql.exec('INSERT OR IGNORE INTO subscribers VALUES(?)', endpoint);
        return json({ subscribed: true });
      }
      if (p === '/v1/walks' && req.method === 'POST') {
        const bucket = Math.floor(now / 60000);
        // Walks have much larger bodies. Reserve a separate budget so normal reports and
        // contributor withdrawals remain available during a burst of uploads.
        this.sql.exec('DELETE FROM walk_throttle WHERE bucket<?', bucket);
        const n = this.sql
          .exec(
            'INSERT INTO walk_throttle VALUES(?,1) ON CONFLICT(bucket) DO UPDATE SET n=n+1 RETURNING n',
            bucket,
          )
          .one().n;
        if (n > 120) return json({ error: 'Retry later' }, 429);
      } else if (p.startsWith('/v1/') && req.method !== 'GET') {
        const bucket = Math.floor(now / 60000);
        const row = this.sql
          .exec(
            'INSERT INTO throttle VALUES (?,1) ON CONFLICT(bucket) DO UPDATE SET n=n+1 RETURNING n',
            bucket,
          )
          .one();
        if (row.n > 20000) return json({ error: 'Retry later' }, 429);
      }
      if (p === '/v1/walks/wanted' && req.method === 'POST') {
        // Many phones walk to the same side of the same mosque. The question names the mosque and the side only.
        const d = walkOffer(await body(req), publicMosqueIds);
        const examples = (column, sector) =>
          sector === 'unknown'
            ? referenceWalksWanted
            : this.sql
                .exec(
                  "SELECT count(*) AS n FROM walk_cards WHERE selection='reference' AND catalogue_id=? AND boundary_revision=? AND detector=? AND " +
                    column +
                    '=?',
                  d.catalogue_id,
                  d.boundary_revision,
                  d.detector,
                  sector,
                )
                .one().n;
        return json({
          wanted:
            examples('entry_sector', d.entry_sector) < referenceWalksWanted ||
            examples('exit_sector', d.exit_sector) < referenceWalksWanted,
        });
      }
      if (
        (p === '/v1/metrics' || p === '/admin/smoke') &&
        req.method === 'POST'
      ) {
        const d = metric(await body(req), publicMosqueIds);
        if (d.schema !== 1) {
          // A reconciled outcome belongs to its original cohort even if it is sealed and retried weeks later.
          check(d.day >= firstRetainedDay(now) && d.day <= utcDay(now + dayMs));
        } else {
          // A week-two follow-up retains its selection cohort and may then spend 14 days offline.
          const maxAge = d.kind === 'setup' && d.counts.setup_followup ? 30 : 16;
          const age = now - Date.parse(d.day);
          check(age < maxAge * dayMs && age > -16 * dayMs);
        }
        this.ctx.storage.transactionSync(() => {
          if (
            this.sql.exec('SELECT id FROM seen WHERE id=?', d.id).toArray()
              .length
          ) {
            this.recordIntake(now, 'duplicate');
            return;
          }
          this.sql.exec('INSERT INTO seen VALUES(?,?)', d.id, now);
          this.recordIntake(now, 'accepted');
          const info = d.schema === 3 ? {
            kind: 'boundary',
            schema: 3,
            day: d.day,
            channel: d.channel,
            build: d.build,
            detector: d.detector,
            catalogue_id: d.catalogue_id,
            boundary_revision: d.boundary_revision,
            transition: d.transition,
            sector: d.sector,
            accuracy: d.accuracy,
            position: d.position,
          } : d.schema === 2 ? {
            kind: 'app',
            schema: 2,
            feature: d.feature,
            day: d.day,
            channel: d.channel,
            build: d.build,
          } : {
            kind: d.kind,
            day: d.day,
            prayer: d.prayer,
            channel: d.channel,
            build: d.build,
            detector: d.detector,
            catalogue: d.catalogue,
            manufacturer: d.manufacturer.trim(),
            device_model: d.device_model.trim(),
            android_api_level: d.android_api_level,
          };
          const key = JSON.stringify(d.schema !== 1 ? info : {
            ...info,
            manufacturer: info.manufacturer.toLowerCase(),
            device_model: info.device_model.toLowerCase(),
          });
          const old = this.sql
            .exec('SELECT counters FROM totals WHERE group_key=?', key)
            .toArray()[0];
          const counts = old ? JSON.parse(old.counters) : {};
          for (const [k, v] of Object.entries(d.counts))
            counts[k] = (counts[k] || 0) + v;
          if (d.schema === 1)
            counts['delivery_' + d.age] = (counts['delivery_' + d.age] || 0) + 1;
          this.sql.exec(
            'INSERT INTO totals VALUES(?,?,?,1,?,?) ON CONFLICT(group_key) DO UPDATE SET reports=reports+1,counters=excluded.counters,last_seen=excluded.last_seen',
            key,
            d.day,
            JSON.stringify(info),
            JSON.stringify(counts),
            now,
          );
          this.sql.exec(
            'INSERT OR REPLACE INTO metric_updates(group_key) VALUES(?)',
            key,
          );
          if (d.kind === 'fault' && d.counts.release_overdue)
            this.sql.exec(
              'INSERT OR IGNORE INTO pending_push SELECT endpoint,? FROM subscribers',
              now,
            );
          if (d.kind === 'fault' || d.kind === 'recovery')
            this.sql.exec(
              'INSERT INTO faults VALUES(?,?,?)',
              d.id,
              now,
              JSON.stringify({
                ...info,
                reason: Object.keys(d.counts)[0],
                age: d.age,
              }),
            );
          if (d.outages)
            this.sql.exec('INSERT INTO outages(received,info) VALUES(?,?)', now,
              JSON.stringify({ ...info, id: d.id, outages: d.outages }));
        });
        if (
          d.kind === 'fault' &&
          d.counts.release_overdue &&
          this.sql.exec('SELECT COUNT(*) AS n FROM pending_push').one().n
        )
          await this.ctx.storage.setAlarm(Date.now() + 1000);
        return json({ accepted: true }, 202);
      }
      if (p === '/admin/outages' && req.method === 'GET') {
        const query = url.searchParams;
        const {after, until} = receiptRange(query, now);
        const before = Number(query.get('before') || Number.MAX_SAFE_INTEGER);
        check(Number.isSafeInteger(before) && before > 0);
        const where = ['cursor<?', 'received>?', "json_extract(info,'$.day')>=?", "json_extract(info,'$.day')<?"];
        const params = [before, now - 7 * dayMs, utcDay(after), utcDay(until)];
        for (const key of ['prayer', 'channel', 'build', 'manufacturer', 'device_model', 'android_api_level', 'detector', 'catalogue']) {
          const value = query.get(key);
          if (!value) continue;
          check(value.length <= 100);
          where.push(`lower(CAST(json_extract(info,'$.${key}') AS TEXT))=?`);
          params.push(value.toLowerCase());
        }
        const rows = this.sql.exec(
          'SELECT cursor,received,info FROM outages WHERE ' + where.join(' AND ') + ' ORDER BY cursor DESC LIMIT 21',
          ...params,
        ).toArray();
        return json({
          items: rows.slice(0, 20).map((r) => ({ ...JSON.parse(r.info), received: r.received })),
          next: rows.length > 20 ? rows[19].cursor : null,
        });
      }
      if (p === '/admin/metrics' && req.method === 'GET') {
        const days = Number(url.searchParams.get('days') || 7);
        check(Number.isInteger(days) && days >= 1 && days <= 90);
        const intakeDays = Number(url.searchParams.get('intakeDays') ?? days);
        check(Number.isInteger(intakeDays) && intakeDays >= 1 && intakeDays <= days);
        const through = utcDay(now);
        const intake = this.sql.exec(
          `SELECT COALESCE(SUM(accepted),0) AS accepted,COALESCE(SUM(duplicates),0) AS duplicate,
           COALESCE(SUM(rejected),0) AS rejected FROM metric_intake WHERE day BETWEEN ? AND ?`,
          utcDay(now - (intakeDays - 1) * dayMs), through,
        ).one();
        const changes = url.searchParams.has('since');
        const start = utcDay(now - (days - 1) * dayMs);
        if (changes) {
          const since = Number(url.searchParams.get('since'));
          const latest = this.sql
            .exec("SELECT COALESCE((SELECT seq FROM sqlite_sequence WHERE name='metric_updates'),0) AS n")
            .one().n;
          const until = Number(url.searchParams.get('until') ?? latest);
          check(
            Number.isSafeInteger(since) &&
              since >= 0 &&
              Number.isSafeInteger(until) &&
              until >= since &&
              until <= latest,
          );
          const page = this.sql
            .exec(
              `SELECT u.seq,t.* FROM metric_updates u JOIN totals t ON t.group_key=u.group_key
            WHERE u.seq>? AND u.seq<=? AND t.day>=? ORDER BY u.seq LIMIT 251`,
              since,
              until,
              start,
            )
            .toArray();
          const totals = page
            .slice(0, 250)
            .map((t) => ({
              ...JSON.parse(t.info),
              key: t.group_key,
              reports: t.reports,
              counts: JSON.parse(t.counters),
              received: t.last_seen,
            }));
          const feed = url.searchParams.has('until')
            ? []
            : this.sql
                .exec(
                  'SELECT id,received,info FROM faults WHERE received>=? ORDER BY received DESC,rowid DESC LIMIT 100',
                  Date.parse(start),
                )
                .toArray()
                .map((f) => ({
                  ...JSON.parse(f.info),
                  id: f.id,
                  received: f.received,
                }));
          return json({
            totals,
            faults: feed,
            intake,
            until,
            start,
            through,
            next: page.length > 250 ? page[249].seq : null,
          });
        }
        const size = 500,
          after = url.searchParams.get('after') || '';
        const rows = this.sql
          .exec(
            'SELECT * FROM totals WHERE day>=? AND group_key>? ORDER BY group_key LIMIT ?',
            start,
            after,
            size + 1,
          )
          .toArray();
        const totals = rows.slice(0, size).map((x) => ({
          ...JSON.parse(x.info),
          key: x.group_key,
          reports: x.reports,
          counts: JSON.parse(x.counters),
          received: x.last_seen,
        }));
        const faults = this.sql
          .exec('SELECT * FROM faults ORDER BY received DESC LIMIT 100')
          .toArray()
          .map((x) => ({
            ...JSON.parse(x.info),
            id: x.id,
            received: x.received,
          }));
        return json({
          totals,
          faults,
          intake,
          start,
          through,
          next: rows.length > size ? rows[size - 1].group_key : null,
        });
      }
      if (p === '/admin/evidence' && req.method === 'GET') return this.evidence(url, now);
      if (p === '/admin/walks' && req.method === 'GET') {
        return this.reviewPage(url, true, now);
      }
      if (p === '/admin/inbox' && req.method === 'GET')
        return this.reviewPage(url, false, now);
      if (p.startsWith('/admin/inbox/') && req.method === 'GET') {
        const id = p.slice('/admin/inbox/'.length);
        check(uuid(id));
        const row = this.sql
          .exec(
            `SELECT t.id,t.kind,t.payload,t.status,t.reason,t.version,t.created,t.updated,r.reply AS clarification
          FROM tickets t LEFT JOIN replies r ON r.id=t.id WHERE t.id=? AND t.kind!='walk' AND t.status!='withdrawn'`,
            id,
          )
          .toArray()[0];
        return row
          ? json({ ...row, payload: JSON.parse(row.payload || 'null') })
          : json({ error: 'Submission unavailable' }, 404);
      }
      if (p.startsWith('/admin/walks/') && req.method === 'GET') {
        const id = p.slice('/admin/walks/'.length);
        check(uuid(id));
        const row = this.sql
          .exec(
            "SELECT payload FROM tickets WHERE id=? AND kind='walk' AND payload IS NOT NULL AND created>?",
            id,
            now - 7 * dayMs,
          )
          .toArray()[0];
        return row
          ? json(JSON.parse(row.payload))
          : json({ error: 'Walk unavailable' }, 404);
      }
      if (p === '/admin/tickets' && req.method === 'GET') {
        const after = Number(
          url.searchParams.get('before') || Number.MAX_SAFE_INTEGER,
        );
        return json({
          items: this.sql
            .exec(
              "SELECT rowid AS cursor,id,kind,payload,status,reason,version,created,updated,(SELECT reply FROM replies WHERE replies.id=tickets.id) AS clarification FROM tickets WHERE rowid<? AND status!='withdrawn' AND kind!='walk' ORDER BY rowid DESC LIMIT 80",
              after,
            )
            .toArray()
            .map((x) => ({ ...x, payload: JSON.parse(x.payload || 'null') })),
        });
      }
      if (p.startsWith('/admin/tickets/') && req.method === 'POST') {
        const id = p.split('/').pop(),
          d = await body(req);
        fields(d, ['status', 'reason', 'version']);
        check(
          uuid(id) &&
            [
              'accepted',
              'held',
              'duplicate',
              'declined',
              'published',
              'closed',
            ].includes(d.status),
        );
        check(
          typeof d.reason === 'string' &&
            d.reason.trim().length > 0 &&
            d.reason.length <= 400,
        );
        const old = this.sql
          .exec("SELECT status FROM tickets WHERE id=? AND kind!='walk'", id)
          .toArray()[0];
        if (!old || old.status === 'withdrawn')
          return json({ error: 'Unavailable' }, 409);
        if (d.status === 'published')
          check(
            old.status === 'accepted' &&
              typeof d.version === 'string' &&
              /^[\w.-]{1,40}$/.test(d.version),
          );
        this.sql.exec(
          'UPDATE tickets SET status=?,reason=?,version=?,updated=? WHERE id=?',
          d.status,
          d.reason,
          d.version || '',
          now,
          id,
        );
        return json({ status: d.status });
      }
      const secret = token(req);
      if (!/^[a-zA-Z0-9-]{64,96}$/.test(secret)) return forbidden();
      const proof = await digest(secret);
      if ((p === '/v1/tickets' || p === '/v1/walks') && req.method === 'POST') {
        const walk = p === '/v1/walks';
        // A full walk: 4,800 points, 4,800 readings without a position, 512 events and an outline of 4,800 vertices.
        const d = ticket(await body(req, walk ? 1000000 : 100000), publicMosqueIds),
          prior = this.sql
            .exec('SELECT proof,status FROM tickets WHERE id=?', d.id)
            .toArray()[0];
        check((d.kind === 'walk') === walk);
        if (walk)
          check(
            d.fields.started >= now - 14 * dayMs &&
              d.fields.started <= now + dayMs,
          );
        if (prior && prior.proof !== proof) return forbidden();
        if (!prior)
          this.ctx.storage.transactionSync(() => {
            if (d.fields.question === 'custom_v1') {
              const campaign = this.sql
                .exec(
                  'SELECT config FROM questions WHERE id=?',
                  d.fields.campaign,
                )
                .toArray()[0];
              check(campaign);
              const cfg = JSON.parse(campaign.config);
              check(d.fields.choice < cfg.options.length);
              this.sql.exec(
                'UPDATE questions SET answered=answered+1 WHERE id=?',
                d.fields.campaign,
              );
            }
            this.sql.exec(
              'INSERT INTO tickets VALUES(?,?,?,?,?,?,?,?,?)',
              d.id,
              proof,
              d.kind,
              JSON.stringify(d.fields),
              'received',
              '',
              '',
              now,
              now,
            );
            if (walk) this.indexWalks('id=?', d.id);
          });
        return json({ status: prior?.status || 'received' }, 201);
      }
      const id = p.split('/').pop();
      if (!uuid(id)) return json({ error: 'Not found' }, 404);
      const row = this.sql
        .exec('SELECT proof,status,reason,version FROM tickets WHERE id=?', id)
        .toArray()[0];
      if (row && row.proof !== proof) return forbidden();
      if (req.method === 'PATCH') {
        if (!row || row.status !== 'held')
          return json({ error: 'No clarification pending' }, 409);
        const d = await body(req);
        fields(d, ['reply']);
        check(
          typeof d.reply === 'string' &&
            d.reply.trim().length > 0 &&
            d.reply.length <= 240,
        );
        this.sql.exec(
          'INSERT OR REPLACE INTO replies VALUES(?,?)',
          id,
          d.reply.trim(),
        );
        this.sql.exec(
          "UPDATE tickets SET status='received',updated=? WHERE id=?",
          now,
          id,
        );
        return json({ status: 'received' });
      }
      if (req.method === 'DELETE') {
        if (
          row &&
          ['accepted', 'published', 'closed', 'declined', 'duplicate'].includes(
            row.status,
          )
        )
          return json({ error: 'Review already completed' }, 409);
        this.sql.exec(
          "INSERT INTO tickets VALUES(?,?,'',NULL,'withdrawn','','',?,?) ON CONFLICT(id) DO UPDATE SET status='withdrawn',payload=NULL,reason='',updated=excluded.updated",
          id,
          proof,
          now,
          now,
        );
        this.sql.exec('DELETE FROM replies WHERE id=?', id);
        this.sql.exec('DELETE FROM walk_cards WHERE id=?', id);
        return json({ status: 'withdrawn' });
      }
      if (req.method === 'GET' && row)
        return json({
          status: row.status,
          reason: row.reason,
          version: row.version,
        });
      return json({ error: 'Not found' }, 404);
    } catch (e) {
      if (e instanceof Invalid && req.method === 'POST' && (p === '/v1/metrics' || p === '/admin/smoke'))
        this.recordIntake(now, 'rejected');
      return e instanceof Invalid
        ? json({ error: e.message }, 400)
        : json({ error: 'Service unavailable' }, 503);
    }
  }
}
