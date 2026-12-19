import assert from 'node:assert/strict';
import { test } from 'node:test';
import { environment, worker } from './local-runtime.mjs';

const utcDay = (at = Date.now()) => new Date(at).toISOString().slice(0, 10);
const dayMs = 86_400_000;
const publicMosque = 'TN00006';
const revision = '4d4b0d7dc53e39f0';
const receipt = 't'.repeat(72);

function service(t) {
  const env = environment('synthetic-review-key');
  t.after(() => env.close());
  return async (path, body, bearer, method = body === undefined ? 'GET' : 'POST') => {
    const request = new Request('https://localhost' + path, {
      method,
      headers: bearer ? { Authorization: 'Bearer ' + bearer } : {},
      body: body === undefined ? undefined : JSON.stringify(body),
    });
    return worker.fetch(request, env);
  };
}
const reviewerKey = 'synthetic-review-key';

function boundary(overrides = {}) {
  return {
    schema: 3, id: crypto.randomUUID(), channel: 'beta', build: 157, day: utcDay(), age: 'lt30',
    catalogue_id: publicMosque, boundary_revision: revision, detector: 4, transition: 'entry',
    sector: 'nw', accuracy: 'le10', position: 'edge', counts: { observations: 3 }, ...overrides,
  };
}

function walk() {
  return {
    id: crypto.randomUUID(), kind: 'walk',
    fields: {
      prayer: 'DHUHR', started: Date.now() - 3_000, day: utcDay(), channel: 'beta',
      device_model: 'Fixture', build: 157, android_api_level: 35,
      points: [[1_000, 10, 36, 8, 'used'], [2_000, 10.001, 36.001, 12, 'used']],
      events: [[1_000, 'arrival'], [2_000, 'release']], boundaries: [],
    },
  };
}

function field(answer = 'inside') {
  const technical = answer === 'inside'
    ? {
      field_entry: 1, field_detector_entry_matched: 1, field_rule_entry_matched: 1,
      field_entry_lt10: 1, field_exit: 1, field_detector_exit_unknown: 1,
      field_rule_exit_unknown: 1, field_exit_unknown: 1,
    }
    : {
      field_pass: 1, field_detector_pass_mismatch: 1, field_rule_pass_mismatch: 1,
      field_pass_activated: 1,
    };
  return {
    id: crypto.randomUUID(), kind: 'feedback',
    fields: {
      question: 'field_v2', answer, channel: 'beta', build: 157, detector: 4,
      sampling: 'random', technical,
    },
  };
}

test('coarse boundary batches retain polygon and transition groups across retries', async t => {
  const call = service(t);
  const first = boundary();
  const separate = [
    { catalogue_id: 'TN00043' }, { boundary_revision: '1234567890abcdef' },
    { transition: 'exit' }, { sector: 's' }, { position: 'outside' }, { accuracy: 'gt30' },
    { detector: 5 }, { channel: 'production' }, { build: 158 },
  ];
  for (const payload of [first, first, boundary(), ...separate.map(boundary)]) {
    assert.equal((await call('/v1/metrics', payload)).status, 202);
  }
  assert.equal((await call('/admin/metrics?since=0')).status, 403);
  const page = await (await call('/admin/metrics?since=0', undefined, reviewerKey)).json();
  assert.equal(page.totals.length, separate.length + 1);
  assert.ok(page.totals.every(row => row.kind === 'boundary' && row.schema === 3));
  const repeated = page.totals.find(row => row.reports === 2);
  assert.deepEqual(repeated.counts, { observations: 6 });
  assert.equal(repeated.catalogue_id, publicMosque);
  assert.equal(repeated.boundary_revision, revision);
  assert.equal(repeated.sector, 'nw');
  assert.equal(repeated.position, 'edge');
  assert.equal(repeated.transition, 'entry');
  assert.deepEqual(page.intake, { accepted: separate.length + 2, duplicate: 1, rejected: 0 });
  assert.ok(!JSON.stringify(page).includes(first.id));
});

test('coarse boundary intake rejects private IDs, raw location and unreviewed dimensions', async t => {
  const call = service(t);
  for (const overrides of [
    { catalogue_id: crypto.randomUUID() }, { catalogue_id: 'my-saved-area' },
    { catalogue_id: 'TN999999999' }, { boundary_revision: 17 }, { detector: 0 },
    { transition: 'visit' }, { sector: '42.3deg' }, { position: '-2m' },
    { accuracy: 3 }, { point: [10, 36] }, { device_model: 'fixture' },
    { counts: { observations: 0 } }, { counts: { observations: 1_000_001 } },
    { counts: { observations: 1, release_ok: 1 } },
  ]) {
    assert.equal((await call('/v1/metrics', boundary(overrides))).status, 400, JSON.stringify(overrides));
  }
  const unclassified = boundary({ sector: 'unknown', accuracy: 'unknown', position: 'unknown' });
  assert.equal((await call('/v1/metrics', unclassified)).status, 202);
});

test('coarse boundary intake respects the retained 90-day UTC cohort window', async t => {
  const call = service(t);
  const now = Date.UTC(2030, 3, 5, 23, 55);
  t.mock.method(Date, 'now', () => now);
  const retained = boundary({ day: utcDay(now - 89 * dayMs) });
  assert.equal((await call('/v1/metrics', retained)).status, 202);
  assert.equal((await call('/v1/metrics', boundary({ day: utcDay(now - 90 * dayMs) }))).status, 400);
  assert.equal((await call('/v1/metrics', boundary({ day: utcDay(now + 2 * dayMs) }))).status, 400);
  const page = await (await call('/admin/metrics?days=90&since=0', undefined, reviewerKey)).json();
  assert.equal(page.totals.length, 1);
  assert.equal(page.totals[0].day, retained.day);
});

test('a phone is told when the service has enough healthy examples of one side of a mosque', async t => {
  const call = service(t);
  const side = {
    catalogue_id: publicMosque, boundary_revision: revision, detector: 4, entry_sector: 'nw', exit_sector: 'unknown',
  };
  const wanted = async (question = side) => {
    const answer = await call('/v1/walks/wanted', question);
    assert.equal(answer.status, 200);
    return (await answer.json()).wanted;
  };
  for (const selection of ['reference', 'incident', 'reference', 'reference']) {
    assert.equal(await wanted(), true, 'still wanted before another ' + selection);
    const example = walk();
    Object.assign(example.fields, { ...side, selection, exit_sector: 's' });
    assert.equal((await call('/v1/walks', example, receipt)).status, 201);
  }
  assert.equal(await wanted(), false);
  // Another side, another detector or another outline of the same mosque is a different question.
  assert.equal(await wanted({ ...side, entry_sector: 'e' }), true);
  assert.equal(await wanted({ ...side, detector: 5 }), true);
  assert.equal(await wanted({ ...side, boundary_revision: 'f'.repeat(16) }), true);
  for (const invalid of [{ ...side, catalogue_id: 'my-saved-area' }, { ...side, entry_sector: '42deg' }, { ...side, point: [10, 36] }])
    assert.equal((await call('/v1/walks/wanted', invalid)).status, 400);
});

test('selected walks retain their reviewed reason and public context; old walks remain readable', async t => {
  const call = service(t);
  const legacy = walk();
  assert.equal((await call('/v1/walks', legacy, receipt)).status, 201);
  for (const selection of ['reference', 'incident', 'comparison', 'field_sample']) {
    const selected = walk();
    Object.assign(selected.fields, {
      selection, detector: 4, catalogue_id: publicMosque, boundary_revision: revision,
      entry_sector: 'nw', exit_sector: 's',
    });
    selected.fields.events.push([2_500, 'manual_pass'], [2_700, 'release_overdue']);
    assert.equal((await call('/v1/walks', selected, receipt)).status, 201, selection);
    assert.equal((await call('/admin/walks/' + selected.id)).status, 403);
    assert.deepEqual(await (await call('/admin/walks/' + selected.id, undefined, reviewerKey)).json(), selected.fields);
  }
  const detail = await call('/admin/walks/' + legacy.id, undefined, reviewerKey);
  assert.deepEqual(await detail.json(), legacy.fields);
  const unattributed = walk();
  Object.assign(unattributed.fields, { selection: 'field_sample', detector: 4 });
  assert.equal((await call('/v1/walks', unattributed, receipt)).status, 201);
  const comparison = walk();
  Object.assign(comparison.fields, { selection: 'comparison', detector: 4 });
  assert.equal((await call('/v1/walks', comparison, receipt)).status, 201);
  for (const extras of [
    { selection: 'reference', detector: 4 },
    { selection: 'all', detector: 4 }, { selection: 'incident', detector: -1 },
    { selection: 'reference', detector: 4, catalogue_id: publicMosque },
    { selection: 'reference', detector: 4, catalogue_id: 'private-area', boundary_revision: revision,
      entry_sector: 'e', exit_sector: 's' },
  ]) {
    const selected = walk();
    Object.assign(selected.fields, extras);
    assert.equal((await call('/v1/walks', selected, receipt)).status, 400, JSON.stringify(extras));
  }
});

test('a map correction links a published slash-delimited listing and a missing pin stands alone', async t => {
  const call = service(t);
  const correction = {
    id: crypto.randomUUID(), kind: 'boundary',
    fields: {
      geometry: { type: 'Point', coordinates: [10, 36] },
      reason: 'wrong_building', shape: 'pin', base: revision,
      catalogue_id: 'maps/native-listing-8f8g2fc76gc-0beb6497ea',
    },
  };
  const missing = {
    id: crypto.randomUUID(), kind: 'missing',
    fields: { geometry: { type: 'Point', coordinates: [10.001, 36] }, reason: 'missing', shape: 'pin' },
  };
  for (const ticket of [correction, missing]) {
    assert.equal((await call('/v1/tickets', ticket, receipt)).status, 201);
    const body = await (await call('/admin/inbox/' + ticket.id, undefined, reviewerKey)).json();
    assert.deepEqual(body.payload, ticket.fields);
  }
});

test('a Mosque Screen proposal keeps the exact setup GPS point private and deduplicates retries', async t => {
  const call = service(t);
  const proposal = {
    id: crypto.randomUUID(), kind: 'mosque_location',
    fields: {
      public_name: 'مسجد النموذج',
      geometry: { type: 'Point', coordinates: [9.095123456, 36.480987654] },
    },
  };
  for (const fields of [
    { public_name: ' ' }, { public_ref: 'osm/node/1' }, { geometry: null },
    { geometry: { type: 'Point', coordinates: [9.1, 91] } },
    { geometry: { type: 'Point', coordinates: [9.1, 36.5, 5] } },
    { geometry: { type: 'MultiPoint', coordinates: [[9.1, 36.5], [9.2, 36.6]] } },
    { route: [[10, 36], [10.1, 36]] }, { phone_id: 'fixture' },
  ]) {
    assert.equal((await call('/v1/tickets', { ...proposal, fields: { ...proposal.fields, ...fields } }, receipt)).status, 400);
  }
  assert.equal((await call('/v1/tickets', proposal, receipt)).status, 201);
  assert.equal((await call('/v1/tickets', proposal, receipt)).status, 201);
  const inbox = await call('/admin/inbox?kind=mosque_location', undefined, reviewerKey);
  assert.equal((await inbox.json()).total, 1);
  const detail = '/admin/inbox/' + proposal.id;
  assert.equal((await call(detail)).status, 403);
  assert.deepEqual((await (await call(detail, undefined, reviewerKey)).json()).payload, proposal.fields);
  assert.equal((await call('/v1/tickets/' + proposal.id, undefined, receipt, 'DELETE')).status, 200);
  const after = await call('/admin/inbox?kind=mosque_location', undefined, reviewerKey);
  assert.equal((await after.json()).total, 0);
});

test('field receipts accept independent labeled stages, reject contradictory and missing outcomes', async t => {
  const call = service(t);
  for (const answer of ['inside', 'passed']) {
    const trial = field(answer);
    assert.equal((await call('/v1/tickets', trial, receipt)).status, 201);
    assert.equal((await call('/v1/tickets', trial, receipt)).status, 201);
    const review = await call('/admin/inbox/' + trial.id, undefined, reviewerKey);
    assert.equal(review.status, 200);
  }
  const legacy = { id: crypto.randomUUID(), kind: 'feedback', fields: {
    question: 'field_v1', answer: 'passed', technical: { field_pass: 1 },
  } };
  assert.equal((await call('/v1/tickets', legacy, receipt)).status, 201);
  for (const basis of ['nearby_candidate', 'observed_owner']) {
    const trial = field('inside');
    Object.assign(trial.fields, { catalogue_id: publicMosque, boundary_revision: revision, boundary_basis: basis });
    assert.equal((await call('/v1/tickets', trial, receipt)).status, 201);
    const stored = await (await call('/admin/inbox/' + trial.id, undefined, reviewerKey)).json();
    assert.equal(stored.payload.boundary_basis, basis);
  }
  const invalidTrials = [
    trial => { delete trial.fields.technical.field_detector_pass_mismatch; },
    trial => { delete trial.fields.technical.field_rule_pass_mismatch; },
    trial => { trial.fields.technical.field_detector_pass_matched = 1; },
    trial => { trial.fields.technical.field_pass = 4; },
    trial => { trial.fields.sampling = 'self-reported-random'; },
    trial => { trial.fields.technical.field_detector_exit_unknown = 1; },
    trial => { trial.fields.notes = 'unbounded note'; },
    trial => { trial.fields.boundary_basis = 'nearby_candidate'; },
    trial => { Object.assign(trial.fields, {catalogue_id: publicMosque, boundary_revision: revision}); },
    trial => { Object.assign(trial.fields, {catalogue_id: publicMosque, boundary_revision: revision, boundary_basis: 'guessed'}); },
    trial => { trial.fields.catalogue_id = 'private-area'; trial.fields.boundary_revision = revision; },
  ];
  for (const makeInvalid of invalidTrials) {
    const trial = field('passed');
    makeInvalid(trial);
    assert.equal((await call('/v1/tickets', trial, receipt)).status, 400, JSON.stringify(trial.fields));
  }
});
