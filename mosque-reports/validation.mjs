export class Invalid extends Error {}
export function check(ok, message = 'Invalid report') {
  if (!ok) throw new Invalid(message);
}
const object = (value) =>
  value !== null && typeof value === 'object' && !Array.isArray(value);
export function fields(value, allowed) {
  check(
    object(value) && Object.keys(value).every((key) => allowed.includes(key)),
  );
}
export const uuid = (value) =>
  typeof value === 'string' &&
  /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(
    value,
  );
const band = '(?:lt10|lt30|lt60|ge60|unknown)';
const counters = new RegExp(
  '^(?:confirmed_window|approach_unconfirmed|no_approach|no_usable_fix|observation_unknown|activation_unverified|release_unverified|expected|joined_in_progress|started|missed_start|skipped|skipped_expected|survey_(?:shown|skipped|answered)|wake|grace|approach|provisional|provisional_expired|usable_fix|fix_stale|fix_rejected|geofence_failed|pause_android_auto|pause_awake_check|precise_seconds|android_status_[1-5]|accuracy_(?:le10|le30|gt30|unknown)|arrival_(?:inside|edge|earlier_precise|walked_in)|exit_(?:clear_outside|sustained_outside|exterior_path)|fallback_(?:unavailable|no_fix)|activation_(?:ok|failed)|release_(?:ok|failed|overdue)|cleanup_ok|monitor_start_failed|deadline_failed|(?:entry_delay|exit_delay|first_fix|start)_' +
    band +
    '|block_(?:needs_(?:android|rules|precise|background|disclosure|location|dnd|exact|notifications|play_services)|background_restricted|store_unavailable|no_areas|too_many_areas|observation_notifications_blocked)|(?:end|overdue)_(?:user|departure|grace|nominal|interrupted|pause|expiry|unknown)|interrupted|setup_(?:participant|enabled|selected|ready|still_enabled|disabled|followup|completed7)|expired_accuracy_(?:le10|le30|gt30|unknown)|slow_(?:inside|edge|earlier_precise|walked_in|provisional)|field_(?:entry|exit|pass|unknown|already_active|pass_activated|early_release|(?:entry|exit)_(?:lt10|lt30|lt60|ge60|unknown)))$',
);
export const prayers = [
  'FAJR',
  'DHUHR',
  'ASR',
  'MAGHRIB',
  'ISHA',
  'JOMOAA',
  'AID_FITR',
  'AID_ADHA',
  'SHARED',
  'APP',
];
export function validCounts(counts) {
  check(
    object(counts) &&
      Object.keys(counts).length > 0 &&
      Object.keys(counts).length <= 120,
  );
  for (const [key, n] of Object.entries(counts))
    check(counters.test(key) && Number.isInteger(n) && n >= 0 && n <= 1000000);
}
const alarmCounters = new Set([
  'due', 'receiver_on_time', 'receiver_late', 'playback_started', 'vibration_started',
  'suppressed', 'failed', 'unresolved', 'schedule_failed', 'cancelled',
]);
const timetableCounters = new Set(['started', 'suggested', 'confirmed']);
for (const stage of ['suggested', 'confirmed']) {
  for (const delay of ['0_9s', '10_29s', '30_59s', '60_119s', '120_299s', '300s_plus']) {
    timetableCounters.add(stage + '_' + delay);
  }
}
const appCounters = new Map([
  ['onboarding', timetableCounters],
  ['wake', alarmCounters],
  ['adhan', alarmCounters],
  ['delivery', new Set(['expired', 'evicted', 'rejected'])],
]);
const metricFields = ['id', 'schema', 'channel', 'build', 'day', 'counts', 'age'];
const sectors = ['n', 'ne', 'e', 'se', 's', 'sw', 'w', 'nw', 'unknown'];
const revisionPattern = /^[a-f0-9]{16}$/;
const publicIdPattern = /^[\w./-]{1,100}$/;
const validDetector = (detector) => Number.isSafeInteger(detector) && detector > 0;
const validCohort = (f) => ['dev', 'beta', 'production'].includes(f.channel)
  && Number.isSafeInteger(f.build) && f.build > 0;

function publicBoundary(f, publicIds) {
  check(typeof f.catalogue_id === 'string' && publicIdPattern.test(f.catalogue_id)
    && publicIds?.has(f.catalogue_id), 'Unknown public mosque');
  check(typeof f.boundary_revision === 'string' && revisionPattern.test(f.boundary_revision));
}

export function metric(data, publicIds) {
  check(object(data));
  const app = data.schema === 2;
  const boundary = data.schema === 3;
  fields(data, boundary ? [...metricFields, 'catalogue_id', 'boundary_revision', 'detector',
    'transition', 'sector', 'accuracy', 'position'] : app ? [...metricFields, 'feature'] : [
    ...metricFields, 'detector', 'catalogue', 'android_api_level', 'manufacturer',
    'device_model', 'kind', 'prayer',
  ]);
  check(
    uuid(data.id) &&
      (data.schema === 1 || app || boundary) && validCohort(data),
  );
  check(
    typeof data.day === 'string' &&
      /^\d{4}-\d{2}-\d{2}$/.test(data.day) &&
      Number.isFinite(Date.parse(data.day)) &&
      new Date(data.day).toISOString().slice(0, 10) === data.day,
  );
  check(['lt10', 'lt30', 'lt60', 'lt300', 'ge300', 'ge60', 'unknown'].includes(data.age));
  if (boundary) {
    publicBoundary(data, publicIds);
    check(validDetector(data.detector) && ['entry', 'exit'].includes(data.transition)
      && sectors.includes(data.sector) && ['inside', 'edge', 'outside', 'unknown'].includes(data.position)
      && ['le10', 'le30', 'gt30', 'unknown'].includes(data.accuracy));
    fields(data.counts, ['observations']);
    check(Number.isInteger(data.counts.observations) && data.counts.observations > 0
      && data.counts.observations <= 1000000);
    return data;
  }
  if (app) {
    const allowed = appCounters.get(data.feature);
    check(allowed && object(data.counts));
    const entries = Object.entries(data.counts);
    check(entries.length > 0 && entries.length <= allowed.size);
    for (const [name, count] of entries)
      check(allowed.has(name) && Number.isInteger(count) && count > 0 && count <= 1000000);
    return data;
  }
  check(Number.isInteger(data.detector) && data.detector > 0);
  check(
    /^[a-f0-9]{16}$/.test(data.catalogue) &&
      Number.isInteger(data.android_api_level) &&
      data.android_api_level >= 26 &&
      data.android_api_level < 200,
  );
  for (const key of ['manufacturer', 'device_model'])
    check(
      typeof data[key] === 'string' &&
        data[key].length > 0 &&
        data[key].length <= 100 &&
        !/[\x00-\x1f\x7f]/.test(data[key]),
    );
  check(
    ['summary', 'fault', 'recovery', 'setup', 'partial'].includes(data.kind) &&
      prayers.includes(data.prayer),
  );
  validCounts(data.counts);
  if (data.kind === 'fault')
    check(
      Object.keys(data.counts).length === 1 &&
        [
          'monitor_start_failed',
          'deadline_failed',
          'activation_failed',
          'release_failed',
          'release_overdue',
        ].includes(Object.keys(data.counts)[0]),
    );
  return data;
}
export const outcomes = [
  'worked',
  'audible_inside',
  'late',
  'silent_outside',
  'early_release',
  'late_release',
  'unsure',
  'inside',
  'passed',
  'elsewhere',
];
export const details = [
  'hall',
  'courtyard',
  'entrance',
  'passing',
  'waiting',
  'neighbour',
  'inside',
  'outside',
  'lt10',
  'lt30',
  'lt60',
  'ge60',
  'unsure',
  'yes',
  'no',
];
export const mapReasons = [
  'missing',
  'roof',
  'pavement',
  'neighbour',
  'wrong_building',
  'other',
];
const coordinate = (longitude, latitude) =>
  Number.isFinite(longitude) && Math.abs(longitude) <= 180 &&
  Number.isFinite(latitude) && Math.abs(latitude) <= 90;
const point = (p) =>
  Array.isArray(p) && p.length === 2 && coordinate(p[0], p[1]);
const equal = (a, b) => a[0] === b[0] && a[1] === b[1];
const cross = (a, b, c) =>
  (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
const within = (a, b, v) => v >= Math.min(a, b) && v <= Math.max(a, b);
const on = (a, b, p) =>
  cross(a, b, p) === 0 && within(a[0], b[0], p[0]) && within(a[1], b[1], p[1]);
function cuts(a, b, c, d) {
  return (
    on(a, b, c) ||
    on(a, b, d) ||
    on(c, d, a) ||
    on(c, d, b) ||
    (Math.sign(cross(a, b, c)) * Math.sign(cross(a, b, d)) < 0 &&
      Math.sign(cross(c, d, a)) * Math.sign(cross(c, d, b)) < 0)
  );
}
function intersects(a, b, same = false) {
  for (let i = 1; i < a.length; i++)
    for (let j = same ? i + 2 : 1; j < b.length; j++) {
      if (same && i === 1 && j === b.length - 1) continue;
      if (cuts(a[i - 1], a[i], b[j - 1], b[j])) return true;
    }
  return false;
}
function inside(p, ring) {
  let yes = false;
  for (let i = 1; i < ring.length; i++) {
    const [a, b] = [ring[i - 1], ring[i]];
    if (
      a[1] > p[1] !== b[1] > p[1] &&
      p[0] < ((b[0] - a[0]) * (p[1] - a[1])) / (b[1] - a[1]) + a[0]
    )
      yes = !yes;
  }
  return yes;
}
export function geometry(g) {
  fields(g, ['type', 'coordinates']);
  if (g.type === 'Point') {
    check(point(g.coordinates), 'Invalid map coordinates');
    return;
  }
  check(['Polygon', 'MultiPolygon'].includes(g.type));
  const polys = g.type === 'Polygon' ? [g.coordinates] : g.coordinates;
  check(Array.isArray(polys) && polys.length > 0 && polys.length <= 16);
  let vertices = 0;
  const exteriors = [];
  for (const rings of polys) {
    check(Array.isArray(rings) && rings.length > 0 && rings.length <= 16);
    for (const [i, ring] of rings.entries()) {
      check(
        Array.isArray(ring) &&
          ring.length >= 4 &&
          ring.length <= 257 &&
          ring.every(point) &&
          equal(ring[0], ring.at(-1)),
      );
      vertices += ring.length;
      check(vertices <= 1500);
      let area = 0;
      for (let j = 1; j < ring.length; j++) {
        check(!equal(ring[j - 1], ring[j]));
        area += cross(ring[0], ring[j - 1], ring[j]);
      }
      check(
        Math.abs(area) > 1e-12 && !intersects(ring, ring, true),
        'Invalid boundary',
      );
      if (i > 0) {
        check(inside(ring[0], rings[0]) && !intersects(ring, rings[0]));
        for (const hole of rings.slice(1, i))
          check(
            !inside(ring[0], hole) &&
              !inside(hole[0], ring) &&
              !intersects(ring, hole),
          );
      }
    }
    for (const previous of exteriors)
      check(
        !intersects(rings[0], previous) &&
          !inside(rings[0][0], previous) &&
          !inside(previous[0], rings[0]),
      );
    exteriors.push(rings[0]);
  }
}
function labeledTrial(f, publicIds) {
  fields(f, ['question', 'answer', 'build', 'channel', 'detector', 'sampling', 'technical', 'catalogue_id', 'boundary_revision', 'boundary_basis']);
  check(validCohort(f) && validDetector(f.detector)
    && ['inside', 'passed'].includes(f.answer) && ['ordinary', 'random'].includes(f.sampling));
  if (f.catalogue_id !== undefined || f.boundary_revision !== undefined || f.boundary_basis !== undefined) {
    publicBoundary(f, publicIds);
    check(['observed_owner', 'nearby_candidate'].includes(f.boundary_basis), 'Expected a boundary attribution basis');
  }
  const c = f.technical;
  check(object(c) && Object.values(c).every((n) => n === 1));
  const pass = f.answer === 'passed';
  check(pass ? c.field_pass === 1 && !c.field_entry && !c.field_exit : c.field_entry === 1 && !c.field_pass);
  const allowed = ['field_already_active', 'field_activation_failed', 'field_release_failed',
    pass ? 'field_pass_activated' : 'field_early_release'];
  for (const stage of ['entry', 'exit', 'pass']) {
    if (!c['field_' + stage]) continue;
    allowed.push('field_' + stage);
    for (const source of ['detector', 'rule']) {
      const outcomes = ['matched', 'mismatch', 'unknown'].map(o => 'field_' + source + '_' + stage + '_' + o);
      check(outcomes.filter(name => c[name] === 1).length === 1, 'Expected one outcome per label');
      allowed.push(...outcomes);
    }
    if (stage !== 'pass') {
      const timing = ['lt10', 'lt30', 'lt60', 'ge60', 'unknown'].map(b => 'field_' + stage + '_' + b);
      check(timing.filter(name => c[name] === 1).length <= 1);
      allowed.push(...timing);
    }
  }
  fields(c, allowed);
}

export function ticket(data, publicIds) {
  fields(data, ['id', 'kind', 'fields']);
  check(uuid(data.id));
  const f = data.fields;
  if (data.kind === 'walk') {
    fields(f, ['prayer','started','day','channel','device_model','build','android_api_level','points','events','boundaries',
      'selection', 'detector', 'catalogue_id', 'boundary_revision', 'entry_sector', 'exit_sector']);
    const attributed = f.catalogue_id !== undefined || f.boundary_revision !== undefined;
    if (f.selection !== undefined || f.detector !== undefined || attributed
      || f.entry_sector !== undefined || f.exit_sector !== undefined) {
      check(['reference','incident','comparison','field_sample'].includes(f.selection) && validDetector(f.detector));
      if (attributed) {
        publicBoundary(f, publicIds);
        check(sectors.includes(f.entry_sector) && sectors.includes(f.exit_sector));
      } else {
        check(f.entry_sector === undefined && f.exit_sector === undefined);
        check(f.selection !== 'reference');
      }
    }
    check(prayers.includes(f.prayer) && f.prayer !== 'APP' && /^\d{4}-\d\d-\d\d$/.test(f.day));
    check(Number.isSafeInteger(f.started) && f.started > 0 && ['dev','beta','production'].includes(f.channel));
    check(typeof f.device_model === 'string' && f.device_model.trim().length > 0 && f.device_model.length <= 100 && !/[\x00-\x1f]/.test(f.device_model));
    check(Number.isSafeInteger(f.build) && f.build > 0 && Number.isInteger(f.android_api_level) && f.android_api_level >= 26 && f.android_api_level < 200);
    const offset = n => Number.isSafeInteger(n) && n >= 0 && n <= 86400000;
    check(Array.isArray(f.points) && f.points.length > 0 && f.points.length <= 5000);
    for (const p of f.points)
      check(Array.isArray(p) && p.length === 5 && offset(p[0]) && coordinate(p[1],p[2]) &&
        (p[3] === null || Number.isFinite(p[3]) && p[3] >= 0 && p[3] <= 100000) && ['route','used','rejected','monitor'].includes(p[4]));
    check(Array.isArray(f.events) && f.events.length <= 512);
    for (const e of f.events)
      check(Array.isArray(e) && e.length === 2 && offset(e[0]) &&
        ['activation','release','activation_failed','release_failed','release_overdue','arrival','departure','provisional','route_gap','manual_arrival','manual_departure','manual_pass'].includes(e[1]));
    check(Array.isArray(f.boundaries) && f.boundaries.length <= 16);
    let vertices = 0;
    for (const g of f.boundaries) {
      fields(g,['type','coordinates']);
      const polygons = g.type === 'Polygon' ? [g.coordinates] : g.coordinates;
      check(['Polygon','MultiPolygon'].includes(g.type) && Array.isArray(polygons) && polygons.length > 0);
      for (const rings of polygons) {
        check(Array.isArray(rings) && rings.length > 0);
        for (const ring of rings) {
          check(Array.isArray(ring) && ring.length >= 4 && (vertices += ring.length) <= 4800);
          check(ring.every(p => Array.isArray(p) && p.length === 2 && coordinate(...p)) && equal(ring[0], ring.at(-1)));
        }
      }
    }
    return data;
  }
  if (data.kind === 'privacy') {
    fields(f, ['message']);
    check(typeof f.message === 'string' && f.message.trim().length > 0 && f.message.length <= 400 &&
      !/[\w.+-]+@[\w.-]+\.[a-z]{2,}/i.test(f.message), 'Use a short question without contact details.');
    return data;
  }
  if (data.kind === 'feedback') {
    if (f?.question === 'field_v2') {
      labeledTrial(f, publicIds);
      return data;
    }
    if (f.question === 'custom_v1') {
      fields(f, ['question', 'campaign', 'choice']);
      check(
        uuid(f.campaign) &&
          Number.isInteger(f.choice) &&
          f.choice >= 0 &&
          f.choice < 6,
      );
      return data;
    }
    fields(f, ['answer', 'detail', 'technical', 'question', 'prayer']);
    check(
      outcomes.includes(f.answer) && (!f.detail || details.includes(f.detail)),
    );
    check(['outcome_v1', 'window_v1', 'field_v1'].includes(f.question));
    if (f.prayer !== undefined) check(prayers.includes(f.prayer));
    if (f.technical !== undefined) validCounts(f.technical);
  } else {
    check(['missing', 'boundary'].includes(data.kind));
    fields(f, [
      'geometry',
      'public_name',
      'reason',
      'catalogue_id',
      'base',
      'shape',
    ]);
    check(
      mapReasons.includes(f.reason) &&
        ['pin', 'part', 'full'].includes(f.shape),
    );
    if (f.public_name !== undefined)
      check(
        typeof f.public_name === 'string' &&
          f.public_name.length <= 100 &&
          !/[\x00-\x1f]/.test(f.public_name),
      );
    if (f.catalogue_id !== undefined)
      check(
        typeof f.catalogue_id === 'string' &&
          publicIdPattern.test(f.catalogue_id) &&
          /^[a-f0-9]{16}$/.test(f.base),
      );
    else check(f.base === undefined);
    geometry(f.geometry);
    check((f.shape === 'full') === (f.geometry.type !== 'Point'));
  }
  return data;
}
