import { test } from 'node:test';
import assert from 'node:assert/strict';
import {worker,environment as createEnvironment} from './local-runtime.mjs';
import {metric,ticket} from './validation.mjs';
const environment=()=>createEnvironment('private-review-key');
const sample = () => ({
  id: crypto.randomUUID(),
  schema: 1,
  channel: 'dev',
  build: 155,
  catalogue: '0000000000000000',
  detector: 1,
  manufacturer: 'OnePlus',
  device_model: 'CPH2747',
  android_api_level: 35,
  kind: 'summary',
  prayer: 'FAJR',
  day: new Date().toISOString().slice(0, 10),
  counts: { expected: 1, activation_ok: 1 },
  age: 'lt10',
});
const appSample = (feature, counts) => ({
  schema: 2,
  id: crypto.randomUUID(),
  day: new Date().toISOString().slice(0, 10),
  build: 156,
  channel: 'beta',
  feature,
  counts,
  age: 'lt10',
});
const call = (env, path, body, key, method = body ? 'POST' : 'GET') =>
  worker.fetch(
    new Request('https://localhost' + path, {
      method,
      headers: key ? { Authorization: 'Bearer ' + key } : {},
      body: body ? JSON.stringify(body) : null,
    }),
    env,
  );
test('shared walks protect route and outline, deduplicate, expire and allow withdrawal', async () => {
  const env = environment(), secret = 'w'.repeat(72);
  const now = Date.now();
  const walk = {id:crypto.randomUUID(),kind:'walk',fields:{
    prayer:'DHUHR',started:now,day:new Date(now).toISOString().slice(0,10),channel:'dev',
    device_model:'test',build:155,android_api_level:37,
    points:[[1000,2,48,5,'route'],[2000,2.001,48.001,null,'used']],events:[[2000,'activation']],
    boundaries:[{type:'Polygon',coordinates:[[[2,48],[2.001,48],[2,48.001],[2,48]]]}]
  }};
  assert.equal((await call(env,'/v1/tickets',walk,secret)).status,400);
  for (let i=0;i<2;i++) assert.equal((await call(env,'/v1/walks',walk,secret)).status,201);
  assert.equal((await call(env,'/admin/walks')).status,403);
  const detail='/admin/walks/'+walk.id;
  assert.equal((await call(env,detail,null,secret)).status,403);
  assert.deepEqual(await (await call(env,detail,null,env.REVIEW_KEY)).json(),walk.fields);
  const listing = async path => (await (await call(env,path,null,env.REVIEW_KEY)).json()).items;
  assert.equal((await listing('/admin/walks')).length,1);
  assert.equal((await listing('/admin/tickets')).length,0);
  assert.equal((await call(env,'/v1/tickets/'+walk.id,null,secret,'DELETE')).status,200);
  assert.equal((await call(env,'/v1/walks',walk,secret)).status,201);
  assert.equal((await call(env,detail,null,env.REVIEW_KEY)).status,404);
  walk.id=crypto.randomUUID();
  assert.equal((await call(env,'/v1/walks',walk,secret)).status,201);
  const realNow=Date.now;
  try {
    Date.now=()=>now+8*86400000;
    assert.equal((await listing('/admin/walks')).length,0);
    await env.LEDGER.get('live-tickets').alarm();
    assert.equal((await (await call(env,'/v1/tickets/'+walk.id,null,secret)).json()).status,'expired');
  } finally {Date.now=realNow;}
  walk.fields.boundaries[0].label='private area name';
  assert.throws(()=>ticket(walk));
});
test('device, build and prayer stay associated with their denominator across retries', async () => {
  const env = environment(),
    a = sample(),
    b = {
      ...sample(),
      device_model: 'Different model',
      counts: { expected: 1, missed_start: 1 },
    };
  for (const row of [a, a, b])
    assert.equal((await call(env, '/v1/metrics', row)).status, 202);
  assert.equal((await call(env, '/admin/metrics')).status, 403);
  const data = await (
    await call(env, '/admin/metrics', null, env.REVIEW_KEY)
  ).json();
  assert.equal(data.totals.length, 2);
  assert.equal(
    data.totals.find((r) => r.device_model === 'CPH2747').reports,
    1,
  );
  const fail = {
    ...a,
    id: crypto.randomUUID(),
    kind: 'fault',
    counts: { release_overdue: 1 },
  };
  await call(env, '/admin/smoke?synthetic=1', fail, env.REVIEW_KEY);
  assert.equal(
    (await (await call(env, '/admin/metrics', null, env.REVIEW_KEY)).json())
      .faults.length,
    0,
  );
  assert.equal(
    (
      await (
        await call(env, '/admin/metrics?synthetic=1', null, env.REVIEW_KEY)
      ).json()
    ).faults[0].reason,
    'release_overdue',
  );
  assert.throws(() => metric({ ...a, latitude: 36 }));
  assert.throws(() => metric({ ...a, counts: { unreviewed_key: 1 } }));
});
test('the app metrics endpoint accepts only reviewed counters for each feature', async t => {
  const env = environment();
  t.after(() => env.close());
  const onboarding = { started: 1, suggested: 1, confirmed: 1 };
  for (const stage of ['suggested', 'confirmed']) {
    for (const bucket of ['0_9s', '10_29s', '30_59s', '60_119s', '120_299s', '300s_plus']) {
      onboarding[stage + '_' + bucket] = 1;
    }
  }
  const alarms = {
    due: 8, receiver_on_time: 5, receiver_late: 1, playback_started: 3,
    vibration_started: 1, suppressed: 1, failed: 1, unresolved: 2,
    schedule_failed: 1, cancelled: 1,
  };
  for (const [feature, counts] of Object.entries({
    onboarding, wake: alarms, adhan: alarms, delivery: { expired: 1, evicted: 1, rejected: 1 },
  })) {
    assert.equal((await call(env, '/v1/metrics', appSample(feature, counts))).status, 202, feature);
  }
  const original = appSample('onboarding', { started: 1 });
  const invalid = [
    { installation_id: 'any' }, { prayer: 'FAJR' }, { device_model: 'Test' }, { timestamp: Date.now() },
    { schema: 3 }, { feature: 'unreviewed' }, { feature: undefined }, { counts: {} },
    { counts: { due: 1 } }, { counts: { confirmed_99s: 1 } }, { counts: { started: '1' } },
    { counts: { started: 0 } }, { counts: { started: -1 } },
    { counts: { started: 0.5 } }, { counts: { started: 1_000_001 } },
    { day: '2026-02-31' }, { age: undefined }, { age: '3600000ms' },
    { build: 0 }, { channel: 'preview' }, { id: 'installation' },
  ];
  for (const overrides of invalid) {
    const response = await call(env, '/v1/metrics', { ...original, ...overrides });
    assert.equal(response.status, 400, JSON.stringify(overrides));
  }
});

test('app batches are counted once per cohort and kept distinct from mosque windows', async t => {
  const env = environment();
  t.after(() => env.close());
  const a = appSample('onboarding', { started: 2, confirmed: 1, confirmed_30_59s: 1 });
  const b = { ...a, id: crypto.randomUUID(), counts: { started: 3, suggested: 2 } };
  const wake = appSample('wake', { due: 1, unresolved: 1 });
  const nextBuild = { ...a, id: crypto.randomUUID(), build: a.build + 1 };
  const nextChannel = { ...a, id: crypto.randomUUID(), channel: 'production' };
  const previousDay = {
    ...a, id: crypto.randomUUID(), day: new Date(Date.parse(a.day) - 86400000).toISOString().slice(0, 10),
  };
  for (const report of [sample(), a, b, { ...a, age: 'ge300' }, wake, nextBuild, nextChannel, previousDay]) {
    assert.equal((await call(env, '/v1/metrics', report)).status, 202);
  }
  assert.equal((await call(env, '/admin/metrics?since=0')).status, 403);
  const page = await (await call(env, '/admin/metrics?since=0', null, env.REVIEW_KEY)).json();
  assert.equal(page.totals.length, 6);
  assert.equal(page.totals.filter(row => row.kind === 'summary').length, 1);
  const row = page.totals.find(item =>
    item.kind === 'app' && item.feature === a.feature && item.day === a.day &&
    item.build === a.build && item.channel === a.channel
  );
  assert.ok(row);
  assert.ok(Number.isInteger(row.received) && row.received > 0);
  assert.ok(typeof row.key === 'string' && row.key.length);
  assert.deepEqual(row, {
    schema: 2, kind: 'app', feature: a.feature, day: a.day, build: a.build, channel: a.channel,
    counts: { started: 5, suggested: 2, confirmed: 1, confirmed_30_59s: 1 },
    reports: 2, key: row.key, received: row.received,
  });
  assert.deepEqual(page.faults, []);
  assert.equal(JSON.stringify(page).includes(a.id), false);
  const changed = await (await call(env, '/admin/metrics?since=' + page.until, null, env.REVIEW_KEY)).json();
  assert.deepEqual(changed.totals, []);
});

test('intake counts accepted, repeated and rejected reports without inflating feature outcomes', async t => {
  const env = environment();
  t.after(() => env.close());
  const batch = appSample('wake', { playback_started: 1 });
  assert.equal((await call(env, '/v1/metrics', batch)).status, 202);
  assert.equal((await call(env, '/v1/metrics', { ...batch, counts: { playback_started: 8 } })).status, 202);
  assert.equal((await call(env, '/v1/metrics', { ...batch, counts: { invalid: 1 } })).status, 400);
  assert.equal((await call(env, '/v1/metrics', sample())).status, 202);
  const page = await (await call(env, '/admin/metrics?since=0', null, env.REVIEW_KEY)).json();
  assert.deepEqual(page.intake, { accepted: 2, duplicate: 1, rejected: 1 });
  assert.deepEqual(page.totals.find(row => row.kind === 'app').counts, { playback_started: 1 });
});

test('week-two follow-up may arrive after an offline retry while ordinary dates remain bounded', async t => {
  const env = environment();
  t.after(() => env.close());
  const dayMs = 86400000;
  const dayBefore = days => new Date(Date.now() - days * dayMs).toISOString().slice(0, 10);
  const followup = {
    ...sample(), day: dayBefore(26), kind: 'setup', prayer: 'APP',
    counts: { setup_followup: 1, setup_still_enabled: 1 },
  };
  assert.equal((await call(env, '/v1/metrics', followup)).status, 202);
  assert.equal((await call(env, '/v1/metrics', { ...sample(), day: dayBefore(26) })).status, 400);
  assert.equal((await call(env, '/v1/metrics', { ...followup, day: dayBefore(32) })).status, 400);
  const visible = await (await call(env, '/admin/metrics?days=30&since=0', null, env.REVIEW_KEY)).json();
  assert.equal(visible.totals.length, 1);
  assert.equal(visible.totals[0].day, followup.day);
  assert.equal(visible.totals[0].counts.setup_followup, 1);
});

test('delayed app outcomes keep their original cohort through the last retained UTC day', async t => {
  const env = environment();
  t.after(() => env.close());
  const now = Date.UTC(2030, 3, 8, 23, 59, 59);
  t.mock.method(Date, 'now', () => now);
  const dayOffset = days => new Date(now + days * 86400000).toISOString().slice(0, 10);
  const delayed = { ...appSample('wake', { unresolved: 1 }), day: dayOffset(-28), age: 'ge300' };
  const mature = { ...appSample('onboarding', { confirmed: 1, confirmed_300s_plus: 1 }), day: dayOffset(-89) };
  const tomorrow = { ...appSample('adhan', { due: 1 }), day: dayOffset(1) };
  for (const report of [delayed, delayed, mature, tomorrow]) {
    assert.equal((await call(env, '/v1/metrics', report)).status, 202);
  }
  for (const offset of [-90, -91, 2]) {
    assert.equal((await call(env, '/v1/metrics', { ...mature, day: dayOffset(offset), id: crypto.randomUUID() })).status, 400);
  }
  const page = await (await call(env, '/admin/metrics?days=90&since=0', null, env.REVIEW_KEY)).json();
  assert.deepEqual(page.intake, { accepted: 3, duplicate: 1, rejected: 3 });
  for (const report of [delayed, mature]) {
    const row = page.totals.find(item => item.day === report.day && item.feature === report.feature);
    assert.equal(row.reports, 1);
    assert.deepEqual(row.counts, report.counts);
  }
});

test('synthetic app batches exercise the public route without entering live app totals', async t => {
  const env = environment();
  t.after(() => env.close());
  const report = appSample('wake', { due: 1, receiver_late: 1, suppressed: 1 });
  const invalidFixture = new Request('https://localhost/v1/metrics', {
    method: 'POST', headers: { 'X-Report-Smoke': 'unavailable' }, body: JSON.stringify(report),
  });
  assert.equal((await worker.fetch(invalidFixture, env)).status, 403);
  const headers = { 'X-Report-Smoke': env.REVIEW_KEY };
  for (let attempt = 0; attempt < 2; attempt++) {
    const request = new Request('https://localhost/v1/metrics', {
      method: 'POST', headers, body: JSON.stringify(report),
    });
    assert.equal((await worker.fetch(request, env)).status, 202);
  }
  const get = async query => (await call(env, '/admin/metrics?' + query, null, env.REVIEW_KEY)).json();
  const synthetic = await get('since=0&synthetic=1');
  assert.equal(synthetic.totals.length, 1);
  assert.deepEqual(synthetic.totals[0].counts, report.counts);
  assert.equal(synthetic.totals[0].reports, 1);
  assert.deepEqual((await get('since=0')).totals, []);
});

test('daily metric groups expire while a previously issued dashboard cursor stays valid', async t => {
  const env = environment();
  t.after(() => env.close());
  const dayMs = 86400000;
  const start = Date.UTC(2030, 0, 15, 12);
  let now = start;
  t.mock.method(Date, 'now', () => now);
  const day = () => new Date(now).toISOString().slice(0, 10);
  const post = async report =>
    assert.equal((await call(env, '/v1/metrics', { ...report, day: day() })).status, 202);
  const get = async cursor =>
    call(env, '/admin/metrics?days=90&since=' + cursor, null, env.REVIEW_KEY);
  await post(sample());
  await post(appSample('delivery', { expired: 1 }));
  now += 3 * dayMs;
  await post(appSample('delivery', { evicted: 2 }));
  const first = await (await get(0)).json();
  assert.equal(first.totals.length, 3);
  const ledger = env.LEDGER.get('live-metrics');
  const groupCount = () => ledger.sql.exec('SELECT COUNT(*) AS n FROM totals').one().n;
  now = start + 91 * dayMs;
  await ledger.alarm();
  assert.equal(groupCount(), 1);
  const recent = await (await get(0)).json();
  assert.deepEqual(recent.totals.map(row => row.counts), [{ evicted: 2 }]);
  now += 7 * dayMs;
  await ledger.alarm();
  assert.equal(groupCount(), 0);
  const response = await get(first.until);
  assert.equal(response.status, 200);
  assert.deepEqual((await response.json()).totals, []);
  await post(appSample('delivery', { rejected: 1 }));
  const subsequent = await (await get(first.until)).json();
  assert.deepEqual(subsequent.totals.map(row => row.counts), [{ rejected: 1 }]);
});

test('overview pages 500 reporting groups and refreshes only changed totals without losing concurrent reports', async () => {
  const env=environment(), input=sample();
  for(let i=0;i<500;i++){
    const report={...input,id:crypto.randomUUID(),device_model:'Test model '+i};
    assert.equal((await call(env,'/v1/metrics',report)).status,202);
  }
  const get=async path=>(await call(env,path,null,env.REVIEW_KEY)).json();
  const first=await get('/admin/metrics?days=7&since=0');
  assert.equal(first.totals.length,250);
  const model=first.totals[0].device_model;
  assert.equal((await call(env,'/v1/metrics',{...input,device_model:model})).status,202);
  const second=await get('/admin/metrics?days=7&since='+first.next+'&until='+first.until);
  assert.equal(second.totals.length,250);assert.equal(second.next,null);
  const change=await get('/admin/metrics?days=7&since='+first.until);
  assert.equal(change.totals.length,1);assert.equal(change.totals[0].reports,2);
  assert.equal(change.totals[0].key,first.totals[0].key);
  assert.deepEqual((await get('/admin/metrics?since='+change.until)).totals,[]);
});

test('reviewers search the full walk and submission collections and open just one private payload',async t=>{
  const env=environment(), proof='s'.repeat(72), base=Date.now();
  let now=base;t.mock.method(Date,'now',()=>now);
  const ids=[], submissions=[];
  const get=async url=>(await call(env,url,null,env.REVIEW_KEY)).json();
  for(let i=0;i<500;i++){
    now+=2100;
    const id=crypto.randomUUID(),ticketId=crypto.randomUUID();ids.push(id);submissions.push(ticketId);
    const f={prayer:i%2?'ASR':'DHUHR',channel:'beta',device_model:i===0?'Rare handset':'Other handset',
      started:now,day:new Date(now).toISOString().slice(0,10),build:155,android_api_level:35,
      points:[[0,10,36,5,'used']],events:[[0,i===0?'release_failed':'release']],boundaries:[]};
    assert.equal((await call(env,'/v1/walks',{id,kind:'walk',fields:f},proof)).status,201);
    const fields={shape:'pin',reason:'missing',geometry:{type:'Point',coordinates:[10,36]},public_name:i===0?'Rare building':'Test building'};
    assert.equal((await call(env,'/v1/tickets',{id:ticketId,kind:'missing',fields},proof)).status,201);
  }
  for(const path of ['/admin/inbox','/admin/walks','/admin/inbox/'+submissions[0]])
    assert.equal((await call(env,path)).status,403);
  const first=await get('/admin/walks?limit=20'),second=await get('/admin/walks?limit=20&before='+first.next);
  assert.equal(first.total,500);assert.equal(second.items.length,20);
  assert.equal(new Set([...first.items,...second.items].map(r=>r.id)).size,40);
  assert.equal(first.items[0].payload,undefined);
  const rare=await get('/admin/walks?q=rare&outcome=error&prayer=DHUHR&channel=beta');
  assert.equal(rare.total,1);assert.equal(rare.items[0].id,ids[0]);
  const inbox=await get('/admin/inbox?q=Rare&kind=missing&status=received');
  assert.equal(inbox.total,1);assert.equal(inbox.items[0].payload,undefined);
  assert.equal((await get('/admin/inbox/'+submissions[0])).payload.public_name,'Rare building');
  await call(env,'/admin/tickets/'+submissions[0],{status:'held',reason:'Check the entrance'},env.REVIEW_KEY);
  assert.equal((await get('/admin/inbox?q=Rare&status=received')).total,0);
  assert.equal((await get('/admin/inbox?q=Rare&status=held')).total,1);
  await call(env,'/v1/tickets/'+ids[0],null,proof,'DELETE');
  assert.equal((await get('/admin/walks?q=Rare')).total,0);
});

test('a pre-upgrade walk and metric appear on the redesigned dashboard after reopening storage',async()=>{
  const {mkdtempSync,rmSync}=await import('node:fs'),{tmpdir}=await import('node:os'),{join}=await import('node:path');
  const dir=mkdtempSync(join(tmpdir(),'mosque-review-migration-'));
  const key='review-upgrade', original=createEnvironment(key,dir), id=crypto.randomUUID(), now=Date.now();
  try {
    const fields={prayer:'ASR',day:new Date(now).toISOString().slice(0,10),started:now,channel:'dev',device_model:'Previous build',
      build:155,android_api_level:35,points:[[0,10,36,null,'used']],boundaries:[],events:[[0,'release']]};
    assert.equal((await call(original,'/v1/walks',{id,kind:'walk',fields},'q'.repeat(72))).status,201);
    assert.equal((await call(original,'/v1/metrics',sample())).status,202);
    original.LEDGER.get('live-tickets').sql.exec('DROP TABLE walk_cards');
    original.LEDGER.get('live-metrics').sql.exec('DROP TABLE metric_updates');
    original.close();
    const upgraded=createEnvironment(key,dir);
    try {
      const page=await (await call(upgraded,'/admin/walks?model=Previous+build&build=155',null,key)).json();
      assert.equal(page.items[0].id,id);assert.equal(page.items[0].outcome,'released');
      const scores=await (await call(upgraded,'/admin/metrics?since=0',null,key)).json();
      assert.equal(scores.totals[0].reports,1);assert.ok(scores.until>0);
    } finally {upgraded.close();}
  } finally {original.close();rmSync(dir,{recursive:true,force:true});}
});
test('contributors can withdraw queued corrections and inspect reviews with private receipts', async () => {
  const env = environment(),
    secret = 'a'.repeat(72),
    id = crypto.randomUUID();
  const item = {
    id,
    kind: 'missing',
    fields: {
      shape: 'pin',
      reason: 'missing',
      geometry: { type: 'Point', coordinates: [2.35, 48.85] },
    },
  };
  assert.equal((await call(env, '/v1/tickets', item, secret)).status, 201);
  assert.equal(
    (await call(env, '/v1/tickets/' + id, null, 'b'.repeat(72))).status,
    403,
  );
  assert.equal(
    (await call(env, '/v1/tickets/' + id, null, secret, 'DELETE')).status,
    200,
  );
  assert.equal(
    (await (await call(env, '/v1/tickets', item, secret)).json()).status,
    'withdrawn',
  );
  const next = {
    ...item,
    id: crypto.randomUUID(),
    fields: {
      ...item.fields,
      shape: 'full',
      geometry: {
        type: 'Polygon',
        coordinates: [[
          [-46.63, -23.55],
          [-46.6299, -23.55],
          [-46.6299, -23.5499],
          [-46.63, -23.5499],
          [-46.63, -23.55],
        ]],
      },
    },
  };
  assert.equal((await call(env, '/v1/tickets', next, secret)).status, 201);
  for (const [status, version] of [
    ['accepted', ''],
    ['published', '2.145'],
  ]) {
    assert.equal(
      (
        await call(
          env,
          '/admin/tickets/' + next.id,
          { status, reason: 'Reviewed in catalogue', version },
          env.REVIEW_KEY,
        )
      ).status,
      200,
    );
  }
  assert.equal(
    (await (await call(env, '/v1/tickets/' + next.id, null, secret)).json())
      .version,
    '2.145',
  );
  assert.throws(() =>
    ticket({
      ...item,
      fields: {
        ...item.fields,
        geometry: { type: 'Point', coordinates: [181, 2] },
      },
    }),
  );
  assert.throws(() =>
    ticket({
      ...item,
      kind: 'boundary',
      fields: {
        shape: 'full',
        reason: 'roof',
        geometry: {
          type: 'Polygon',
          coordinates: [
            [
              [10, 36],
              [10.1, 36.1],
              [10, 36.1],
              [10.1, 36],
              [10, 36],
            ],
          ],
        },
      },
    }),
  );
});
test('only reviewed campaigns are served, answered once, and closed at their target', async () => {
  const env = environment();
  const campaign = {
    title: 'هل تأخّر الكتم؟',
    options: ['نعم', 'لا'],
    owner: 'Rollout',
    decision: 'Compare late entry reports',
    days: 7,
    target: 1,
  };
  assert.equal((await call(env, '/admin/questions', campaign)).status, 403);
  const created = await (
    await call(env, '/admin/questions', campaign, env.REVIEW_KEY)
  ).json();
  const publicQ = await (await call(env, '/v1/question')).json();
  assert.equal(publicQ.question.id, created.id);
  assert.equal(publicQ.question.owner, undefined);
  const answer = {
    id: crypto.randomUUID(),
    kind: 'feedback',
    fields: { question: 'custom_v1', campaign: created.id, choice: 0 },
  };
  for (let i = 0; i < 2; i++)
    assert.equal(
      (await call(env, '/v1/tickets', answer, 'a'.repeat(72))).status,
      201,
    );
  assert.equal((await (await call(env, '/v1/question')).json()).question, null);
  const stats = await (
    await call(env, '/admin/questions', null, env.REVIEW_KEY)
  ).json();
  assert.equal(stats.items[0].answered, 1);
  assert.equal(stats.items[0].answers[0].n, 1);
});
test('held submissions accept one clarification and late retries respect withdrawal', async () => {
  const env = environment(),
    secret = 'c'.repeat(72);
  const item = {
    id: crypto.randomUUID(),
    kind: 'feedback',
    fields: { answer: 'late', detail: 'hall', question: 'outcome_v1' },
  };
  await call(env, '/v1/tickets', item, secret);
  await call(
    env,
    '/admin/tickets/' + item.id,
    { status: 'held', reason: 'Was the entrance inside the outline?' },
    env.REVIEW_KEY,
  );
  const url = '/v1/tickets/' + item.id;
  assert.equal(
    (await call(env, url, { reply: 'Yes' }, secret, 'PATCH')).status,
    200,
  );
  assert.equal(
    (await call(env, url, { reply: 'Again' }, secret, 'PATCH')).status,
    409,
  );
  assert.equal(
    (await (await call(env, '/admin/tickets', null, env.REVIEW_KEY)).json())
      .items[0].clarification,
    'Yes',
  );
  await call(env, url, null, secret, 'DELETE');
  assert.equal(
    (await (await call(env, '/v1/tickets', item, secret)).json()).status,
    'withdrawn',
  );
  const pending = crypto.randomUUID();
  await call(env, '/v1/tickets/' + pending, null, secret, 'DELETE');
  assert.equal(
    (
      await (
        await call(env, '/v1/tickets', { ...item, id: pending }, secret)
      ).json()
    ).status,
    'withdrawn',
  );
});
test('a rollout-owner push subscription cannot be turned into an arbitrary URL request', async () => {
  const env = environment();
  const p = '/admin/alerts';
  assert.equal(
    (
      await call(
        env,
        p,
        { endpoint: 'https://example.org/anything' },
        env.REVIEW_KEY,
      )
    ).status,
    400,
  );
  assert.equal(
    (
      await call(
        env,
        p,
        { endpoint: 'https://fcm.googleapis.com/fcm/send/user-chosen' },
        env.REVIEW_KEY,
      )
    ).status,
    200,
  );
});
test('privacy questions use a private receipt without collecting contact details', async()=>{
  const env=environment(),key='a'.repeat(72),d={id:crypto.randomUUID(),kind:'privacy',fields:{message:'How long are reports kept?'}};
  assert.equal((await call(env,'/v1/tickets',d,key)).status,201);
  assert.throws(()=>ticket({...d,fields:{message:'Write to person@example.org'}}));
  await call(env,'/admin/tickets/'+d.id,{status:'closed',reason:'Fault details expire after seven days.'},env.REVIEW_KEY);
  assert.match((await (await call(env,'/v1/tickets/'+d.id,null,key)).json()).reason,/seven days/);
});
