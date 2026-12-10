import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { environment, worker } from './local-runtime.mjs';

const reviewKey = 'r'.repeat(72);
const receiptKey = 's'.repeat(72);
const proof = createHash('sha256').update(receiptKey).digest('hex');
const dayMs = 86400000;
const day = (time) => new Date(time).toISOString().slice(0, 10);
const baseline = { question: 'field_v2', sampling: 'random', channel: 'beta', build: 157, detector: 4 };
function seed(ledger, kind, payload, created, status = 'received') {
  const id = crypto.randomUUID();
  ledger.sql.exec('INSERT INTO tickets VALUES(?,?,?,?,?,?,?,?,?)', id, proof, kind,
    JSON.stringify(payload), status, '', '', created, created);
  if (kind === 'walk') ledger.indexWalks('id=?', id);
  return id;
}
const call = (env, path, key = reviewKey, method = 'GET') => worker.fetch(
  new Request('https://localhost' + path, { method, headers: { Authorization: 'Bearer ' + key } }), env,
);

test('evidence counts and drilldowns have the same cohort, with independent missing-pin counts', async () => {
  const env = environment(reviewKey), ledger = env.LEDGER.get('live-tickets'), now = Date.now();
  try {
    const sample = { ...baseline, answer: 'passed', technical: { field_pass: 1, field_detector_pass_unknown: 1, field_rule_pass_matched: 1 } };
    const one = seed(ledger, 'feedback', sample, now);
    seed(ledger, 'feedback', sample, now);
    seed(ledger, 'feedback', { ...sample, sampling: 'ordinary' }, now);
    seed(ledger, 'feedback', { ...sample, channel: 'dev' }, now);
    seed(ledger, 'feedback', { ...sample, question: 'field_v1' }, now);
    seed(ledger, 'feedback', sample, now - 12 * dayMs);
    const pin = seed(ledger, 'missing', { reason: 'missing' }, now);
    seed(ledger, 'missing', {}, now, 'duplicate');
    seed(ledger, 'missing', {}, now - 12 * dayMs);
    seed(ledger, 'boundary', {}, now);
    const range = 'start=' + day(now - 6 * dayMs) + '&through=' + day(now);
    const filters = range + '&sampling=random&channel=beta&detector=4&build=157';
    const evidence = () => call(env, '/admin/evidence?' + filters).then((r) => r.json());
    const result = await evidence();
    assert.deepEqual(result.trials, [{sampling:'random', channel:'beta', build:157, detector:4, reports:2,
      counts:{field_pass:2, field_detector_pass_unknown:2, field_rule_pass_matched:2}}]);
    assert.deepEqual(result.missing, [{status:'duplicate',reports:1},{status:'received',reports:1}]);
    const routes = await (await call(env, '/admin/inbox?kind=feedback&question=field_v2&' + filters)).json();
    assert.equal(routes.total, 2);
    const pins = await (await call(env, '/admin/inbox?kind=missing&status=received&' + range)).json();
    assert.deepEqual(pins.items.map((row) => row.id), [pin]);
    assert.equal((await call(env, '/v1/tickets/' + one, receiptKey, 'DELETE')).status, 200);
    assert.equal((await call(env, '/v1/tickets/' + pin, receiptKey, 'DELETE')).status, 200);
    const after = await evidence();
    assert.equal(after.trials[0].reports, 1);
    assert.deepEqual(after.missing, [{status:'duplicate',reports:1}]);
    assert.equal((await call(env, '/admin/evidence', 'invalid')).status, 403);
    assert.deepEqual((await (await call(env, '/admin/evidence?synthetic=1')).json()).trials, []);
  } finally { env.close(); }
});

test('review ranges use validated UTC receipt days and finite filters', async () => {
  const env = environment(reviewKey);
  try {
    for (const q of ['days=0','days=91','days=bad','start=2026-03-01','start=2000-02-31&through=2000-03-01',
      'channel=strange','build=157x','sampling=chosen','detector=0']) {
      assert.equal((await call(env, '/admin/evidence?' + q)).status, 400, q);
    }
    assert.equal((await call(env, '/admin/inbox?question=bogus')).status, 400);
  } finally { env.close(); }
});

test('polygon-only field evidence survives missing transitions while duplicate and declined trials leave denominators', async () => {
  const env = environment(reviewKey), ledger = env.LEDGER.get('live-tickets'), now = Date.now();
  const pair = {catalogue_id:'osm/way/123', boundary_revision:'aced1234aced1234'};
  const common = { ...baseline, answer:'inside', technical:{field_entry:1,field_detector_entry_mismatch:1,field_rule_entry_unknown:1} };
  try {
    const ids = [seed(ledger,'feedback',{...common,...pair},now), seed(ledger,'feedback',{...common,...pair},now)];
    seed(ledger,'feedback',common,now);
    const evidence = () => call(env,'/admin/evidence').then((r) => r.json());
    const drill = (suffix = '') => call(env,'/admin/inbox?kind=feedback&question=field_v2&catalogue_id=osm%2Fway%2F123&boundary_revision=aced1234aced1234' + suffix).then((r) => r.json());
    const initial = await evidence();
    assert.equal(initial.trials[0].reports,3);
    assert.equal(initial.trials[0].counts.field_detector_entry_mismatch,3);
    assert.equal(initial.boundaryTrials[0].reports,2);
    assert.equal(initial.boundaryTrials[0].counts.field_rule_entry_unknown,2);
    assert.equal(initial.boundaryTrials[0].catalogue_id,pair.catalogue_id);
    assert.equal(initial.boundaryTrials[0].boundary_revision,pair.boundary_revision);
    assert.equal((await drill()).total,2);
    for (const [index,status] of ['duplicate','declined'].entries()) {
      const req = new Request('https://localhost/admin/tickets/' + ids[index], {
        method:'POST', headers:{Authorization:'Bearer ' + reviewKey}, body:JSON.stringify({status,reason:'Reviewed'}),
      });
      assert.equal((await worker.fetch(req,env)).status,200);
      assert.equal((await drill('&status=' + status)).total,1);
    }
    const final = await evidence();
    assert.equal(final.trials[0].reports,1);
    assert.equal(final.trials[0].counts.field_detector_entry_mismatch,1);
    assert.deepEqual(final.boundaryTrials,[]);
    assert.equal((await drill()).total,0);
  } finally { env.close(); }
});

test('a nearby field trial and an observed-owner trial keep separate attribution and matching drilldowns', async () => {
  const env = environment(reviewKey), now = Date.now(), ledger = env.LEDGER.get('live-tickets');
  const publicId = 'osm/way/123', revision = 'aced1234aced1234';
  const basis = ['nearby_candidate','observed_owner'];
  try {
    const trial = { ...baseline, answer:'inside',
      technical:{field_entry:1,field_detector_entry_matched:1,field_rule_entry_matched:1} };
    const ids = basis.map(boundary_basis => seed(ledger,'feedback',
      {...trial, catalogue_id:publicId, boundary_revision:revision, boundary_basis},now));
    const evidence = await (await call(env,'/admin/evidence')).json();
    assert.equal(evidence.trials[0].reports,2);
    assert.deepEqual(evidence.boundaryTrials.map(g=>[g.boundary_basis,g.reports]).sort(),
      basis.map(b=>[b,1]).sort());
    for (const [i, reason] of basis.entries()) {
      const filter = new URLSearchParams({kind:'feedback',question:'field_v2',catalogue_id:publicId,
        boundary_revision:revision,boundary_basis:reason});
      const inbox = await (await call(env,'/admin/inbox?'+filter)).json();
      assert.deepEqual(inbox.items.map(row=>row.id),[ids[i]]);
    }
    assert.equal((await call(env,'/admin/inbox?boundary_basis=unreviewed')).status,400);
  } finally { env.close(); }
});

test('walk cards expose only review metadata, filter new evidence, and retain legacy entries', async () => {
  const env = environment(reviewKey), now = Date.now(), ledger = env.LEDGER.get('live-tickets');
  try {
    const legacy = { started:now, prayer:'DHUHR', day:day(now), device_model:'QA', channel:'beta', build:157,
      points:[[0,2,48,5,'used']], boundaries:[], events:[[5000,'release']] };
    seed(ledger,'walk',legacy,now);
    const selected = { ...legacy, catalogue_id:'osm/way/123', boundary_revision:'aced1234aced1234',
      detector:4, selection:'comparison', entry_sector:'n', exit_sector:'nw' };
    const id = seed(ledger,'walk',selected,now);
    const query = '/admin/walks?catalogue_id=osm%2Fway%2F123&boundary_revision=aced1234aced1234&detector=4' +
      '&selection=comparison&entry_sector=n&exit_sector=nw';
    const list = await (await call(env, query)).json();
    assert.equal(list.total,1);
    assert.equal(list.items[0].id,id);
    assert.equal(list.items[0].selection,'comparison');
    assert.equal(list.items[0].points,1);
    assert.equal(list.items[0].boundary_revision,selected.boundary_revision);
    const all = await (await call(env, '/admin/walks')).json();
    assert.equal(all.total,2);
    assert.equal(all.items.find((row) => row.id !== id).catalogue_id,null);
    assert.equal((await call(env,'/v1/tickets/'+id,receiptKey,'DELETE')).status,200);
    assert.equal((await (await call(env,query)).json()).total,0);
  } finally { env.close(); }
});
