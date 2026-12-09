import assert from 'node:assert/strict';
import { registerHooks, stripTypeScriptTypes } from 'node:module';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';

const arkDataSource = [
  "import { DatabaseSync } from 'node:sqlite';",
  "export const sqlite = new DatabaseSync(':memory:');",
  "const database = {",
  "  beginTransaction: () => sqlite.exec('BEGIN IMMEDIATE'),",
  "  commit: () => sqlite.exec('COMMIT'),",
  "  rollBack: () => sqlite.exec('ROLLBACK'),",
  "  async executeSql(sql, args = []) { sqlite.prepare(sql).run(...args); },",
  "  async querySql(sql) {",
  "    const rows = sqlite.prepare(sql).all().map(row => [row.kind, row.id, row.payload]);",
  "    let index = -1;",
  "    return { goToNextRow: () => ++index < rows.length, getString: c => rows[index][c], close: () => {} };",
  "  },",
  "};",
  "export const relationalStore = { SecurityLevel: { S1: 1 }, getRdbStore: async () => database };",
  "const values = new Map();",
  "export const preferences = {",
  "  getPreferences: async () => ({",
  "    get: async (key, fallback) => values.get(key) ?? fallback,",
  "    put: async (key, value) => { values.set(key, value); },",
  "    flush: async () => {},",
  "  }),",
  "};",
].join('\n');
const arkData = 'data:text/javascript,' + encodeURIComponent(arkDataSource);
const platformModules = new Map([
  ['@kit.ArkData', arkData],
  ['@kit.ArkTS', 'data:text/javascript,' +
    encodeURIComponent("import { randomUUID } from 'node:crypto'; export const util = { generateRandomUUID: randomUUID };")],
  ['@kit.PerformanceAnalysisKit', 'data:text/javascript,export const hilog = { warn() {} };'],
]);
const isArkTs = (url) => url !== undefined && /\.ets(?:\?|$)/.test(url);

// Execute the ArkTS sources directly without DevEco or a separate JS copy.
registerHooks({
  resolve(specifier, context, nextResolve) {
    const platform = platformModules.get(specifier);
    if (platform !== undefined) {
      return { url: platform, shortCircuit: true };
    }
    if (isArkTs(context.parentURL) && specifier.startsWith('.') && !isArkTs(specifier)) {
      return nextResolve(specifier + '.ets', context);
    }
    return nextResolve(specifier, context);
  },
  load(url, context, nextLoad) {
    if (isArkTs(url)) {
      return { format: 'module', shortCircuit: true, source: stripTypeScriptTypes(readFileSync(new URL(url), 'utf8')) };
    }
    return nextLoad(url, context);
  },
});

const core = '../entry/src/main/ets/core/';

test('the library contains all 45 unique built-in exercise IDs and Android rest defaults', async () => {
  const { BUILT_IN_EXERCISES } = await import(core + 'BuiltInWorkoutSeeds.ets');
  const groups = new Map();
  for (const exercise of BUILT_IN_EXERCISES) {
    assert.equal(exercise.isCustom, false);
    assert.ok([60, 90, 120].includes(exercise.defaultRestSec));
    groups.set(exercise.muscleGroup, (groups.get(exercise.muscleGroup) ?? 0) + 1);
  }
  assert.equal(BUILT_IN_EXERCISES.length, 45);
  assert.equal(new Set(BUILT_IN_EXERCISES.map(e => e.id)).size, 45);
  assert.deepEqual([...groups.values()], [7, 7, 9, 5, 6, 6, 5]);
  assert.equal(BUILT_IN_EXERCISES.find(e => e.id === 'barbell-bench-press').defaultRestSec, 120);
  assert.equal(BUILT_IN_EXERCISES.find(e => e.id === 'dumbbell-bench-press').defaultRestSec, 90);
});

test('PPL preserves Android rotation, exercise order and set targets', async () => {
  const { BUILT_IN_EXERCISES, DEFAULT_PPL_TEMPLATES, defaultTemplateSetCount } =
    await import(core + 'BuiltInWorkoutSeeds.ets');
  const ids = new Set(BUILT_IN_EXERCISES.map(e => e.id));
  assert.deepEqual(DEFAULT_PPL_TEMPLATES.map(t => [t.id, t.splitShort]), [['push', '推'], ['pull', '拉'], ['legs', '腿']]);
  assert.deepEqual(DEFAULT_PPL_TEMPLATES.map(t => t.exerciseIds), [
    ['barbell-bench-press', 'incline-dumbbell-press', 'dumbbell-shoulder-press', 'dumbbell-lateral-raise', 'cable-triceps-pushdown'],
    ['lat-pulldown', 'barbell-row', 'seated-cable-row', 'reverse-pec-deck', 'dumbbell-curl'],
    ['barbell-back-squat', 'romanian-deadlift', 'seated-leg-curl', 'standing-calf-raise', 'plank'],
  ]);
  for (const template of DEFAULT_PPL_TEMPLATES) {
    assert.ok(template.exerciseIds.every(id => ids.has(id)));
    assert.deepEqual(template.exerciseIds.map(id => defaultTemplateSetCount(template.id, id)), [3, 3, 3, 2, 3]);
  }
  assert.equal(defaultTemplateSetCount('custom', 'plank'), 3);
});

const session = (id, templateId, finishedAtMs, sets = []) => ({
  id, templateId, finishedAtMs, title: id, splitShort: templateId ? '推' : '自由',
  startedAtMs: (finishedAtMs ?? 0) - 1000,
  exercises: [{ exerciseId: 'barbell-bench-press', exerciseName: '杠铃卧推', restSec: 120, sets }],
});
const set = (id, weightKg, reps, completed = true) => ({ id, weightKg, reps, completed, prevText: '' });

test('1RM uses Epley for multiple reps, keeps a single lift exact, and rejects invalid input', async () => {
  const { WorkoutLogic } = await import(core + 'WorkoutLogic.ets');
  assert.equal(WorkoutLogic.estimateOneRepMaxKg(100, 1), 100);
  assert.equal(WorkoutLogic.estimateOneRepMaxKg(100, 6), 120);
  assert.equal(WorkoutLogic.estimateOneRepMaxKg(100, 0), 0);
  assert.equal(WorkoutLogic.estimateOneRepMaxKg(Infinity, 6), 0);
});

test('session volume includes only completed weighted sets and uses the Android rest label', async () => {
  const { WorkoutLogic } = await import(core + 'WorkoutLogic.ets');
  const workout = session('training', 'push', 5000, [
    set('1', 50, 8), set('2', 65, 4), set('3', 75, 8, false),
    set('4', 0, 10), set('5', Infinity, 10), set('6', 50, 0),
  ]);
  assert.equal(WorkoutLogic.calculateSessionVolumeKg(workout), 660);
  assert.equal(WorkoutLogic.formatRestDuration(120), '休 120s');
});

test('latest completed work drives historical prefill and recovery', async () => {
  const { WorkoutLogic } = await import(core + 'WorkoutLogic.ets');
  const earlier = session('earlier', 'push', 1000, [set('a', 50, 8), set('b', 55, 3, false)]);
  const emptyLater = session('later', 'push', 3000, [set('c', 50, 8, false)]);
  const future = session('future', 'push', 4000, [set('d', 100, 8)]);
  assert.deepEqual(WorkoutLogic.prefillFromLastSession('barbell-bench-press', [emptyLater, earlier]), [
    { setIndex: 0, weightKg: 50, reps: 8 },
  ]);
  assert.equal(WorkoutLogic.estimateMuscleRecovery([earlier, emptyLater, future], 3000).get('CHEST'), 'RECENT');
  assert.equal(WorkoutLogic.estimateMuscleRecovery([earlier], 1000 + 24 * 3600000).get('CHEST'), 'RECOVERING');
  assert.equal(WorkoutLogic.estimateMuscleRecovery([earlier], 1000 + 48 * 3600000).get('CHEST'), 'READY');
});

test('recommendation rotates unique template IDs after the latest matching finished session', async () => {
  const { WorkoutLogic } = await import(core + 'WorkoutLogic.ets');
  const workout = [session('in progress', 'legs'), session('latest', 'pull', 5000), session('other', 'custom', 6000)];
  assert.equal(WorkoutLogic.recommendNextTemplate(['push', 'push', 'pull', 'legs'], workout), 'legs');
  assert.equal(WorkoutLogic.recommendNextTemplate(['push', 'pull'], workout), 'push');
  assert.equal(WorkoutLogic.recommendNextTemplate(['push'], []), 'push');
  assert.equal(WorkoutLogic.recommendNextTemplate([], workout), undefined);
  assert.equal(WorkoutLogic.matchesHabitTemplate('ANY_WORKOUT'), true);
  assert.equal(WorkoutLogic.matchesHabitTemplate('SPECIFIC_TEMPLATE', 'pull'), false);
  assert.equal(WorkoutLogic.matchesHabitTemplate('SPECIFIC_TEMPLATE', 'push'), true);
});

test('BMI, lean mass and water recommendation mirror Android validation and rounding', async () => {
  const { BodyMetricCalculator } = await import(core + 'BodyMetricCalculator.ets');
  assert.ok(Math.abs(BodyMetricCalculator.calculateBmi(70, 175) - 22.857142857) < 1e-8);
  assert.equal(BodyMetricCalculator.calculateBmi(70, 0), undefined);
  assert.equal(BodyMetricCalculator.calculateBmi(Infinity, 175), undefined);
  assert.equal(BodyMetricCalculator.calculateLeanMassKg(70, 20), 56);
  assert.equal(BodyMetricCalculator.calculateLeanMassKg(70, 100), 0);
  assert.equal(BodyMetricCalculator.calculateLeanMassKg(70, 102), undefined);
  assert.equal(BodyMetricCalculator.recommendedDailyWaterMl(70), 2300);
  assert.equal(BodyMetricCalculator.recommendedDailyWaterMl(undefined), 2000);
  assert.equal(BodyMetricCalculator.recommendedDailyWaterMl(1e12), 2000);
});

test('CSV parses multilingual exports, quoted multiline fields, units, dates and percentages', async () => {
  const { BodyMetricCalculator } = await import(core + 'BodyMetricCalculator.ets');
  const csv = '\uFEFFvendor export\r\n记录ID,时间,体重（lb）,体脂率,备注\r\n' +
    '"a,1",2026-12-09T07:30:12+08:00,157.4,16.2%,"含逗号, 换行\n备注"\r\n' +
    'b,2026-12-10,142.8斤,101,weight only\r\n' +
    'bad,2026-02-30,77,10,invalid\r\n';
  const rows = BodyMetricCalculator.parseCsv(csv);
  assert.equal(rows.length, 2);
  assert.ok(Math.abs(rows[0].weightKg - 71.395439038) < 1e-8);
  assert.equal(rows[0].bodyFatPct, 16.2);
  assert.equal(rows[0].timestampMs, Date.parse('2026-12-08T23:30:12Z'));
  assert.equal(rows[0].source, 'CSV_IMPORT');
  assert.equal(rows[1].dateIso, '2026-12-10');
  assert.equal(rows[1].weightKg, 71.4);
  assert.equal(rows[1].bodyFatPct, undefined);
  assert.deepEqual(BodyMetricCalculator.parseCsv('date,steps\n2026-12-01,2000'), []);
  const plain = BodyMetricCalculator.parseCsv('dateIso,weightKg,bodyFatPct\n2026-12-09,70,20');
  assert.equal(plain[0].weightKg, 70);
  const semi = BodyMetricCalculator.parseCsv('Weight (kg);Time;Body Fat %\n71,4;2026-12-09 07:30:12.125 +0800;16,2%');
  assert.equal(semi[0].timestampMs, Date.parse('2026-12-08T23:30:12.125Z'));
  assert.equal(semi[0].bodyFatPct, 16.2);
});

test('CSV import deduplicates explicit record IDs and falls back to same-source minutes', async () => {
  const { BodyMetricCalculator } = await import(core + 'BodyMetricCalculator.ets');
  const parse = (rows) => BodyMetricCalculator.parseCsv('id,timestamp,weight,weightUnit\n' + rows);
  const existing = parse('A,1796799600,140,jin\n,1796799660,142,jin');
  const incoming = parse('A,1796799698,148,jin\nB,1796799601,142,jin\nC,1796799662,144,jin\n,1796799605,146,jin\n,1796799720,148,jin');
  const fresh = BodyMetricCalculator.deduplicateRecords(existing, incoming);
  assert.deepEqual(fresh.map(row => row.weightKg), [71, 74]);
  assert.deepEqual(BodyMetricCalculator.deduplicateRecords([...existing, ...fresh], incoming), []);
});

test('calendar merges by local date, keeps the latest entries and skips unfinished workouts', async () => {
  const { TrackAggregator } = await import(core + 'TrackAggregator.ets');
  const first = new Date(2028, 1, 1, 0, 30).getTime();
  const snapshot = {
    todayIso: '2028-02-01',
    settings: { bodyEnabled: true, trainEnabled: true },
    habits: [
      { presetType: 'STANDARD_BOOL', completedDates: [] },
      { presetType: 'WORKOUT_LINK', completedDates: ['2028-02-01'] },
    ],
    sessions: [session('earlier', 'push', first), session('latest', undefined, first + 1), session('unfinished', 'push')],
    bodyMetrics: [
      { timestampMs: first, dateIso: '2028-02-01', weightKg: 71 },
      { timestampMs: first + 1, dateIso: '2028-02-01', weightKg: 72, bodyFatPct: 18 },
    ],
  };
  const days = TrackAggregator.aggregate(snapshot, 2028, 2);
  assert.equal(days.length, 29);
  assert.deepEqual(days[0], {
    dateIso: '2028-02-01', habitDoneCount: 1, habitTotalCount: 2, workoutSplitShort: '全',
    workoutTitle: 'latest', weightKg: 72, bodyFatPct: 18,
  });
  assert.equal(days[28].habitTotalCount, 0);
  assert.equal(TrackAggregator.aggregate(snapshot, 2028, 2, 'HABIT')[0].workoutTitle, undefined);
  assert.equal(TrackAggregator.aggregate(snapshot, 2028, 2, 'BODY')[0].habitTotalCount, 0);
  assert.equal(TrackAggregator.aggregate(snapshot, 2028, 2, 'TRAIN')[0].weightKg, undefined);
  snapshot.settings.trainEnabled = false;
  snapshot.settings.bodyEnabled = false;
  const hidden = TrackAggregator.aggregate(snapshot, 2028, 2)[0];
  assert.equal(hidden.habitTotalCount, 1);
  assert.equal(hidden.habitDoneCount, 0);
  assert.equal(hidden.workoutTitle, undefined);
  assert.equal(hidden.weightKg, undefined);
});

test('store persists daily logs, rolls back a failed workout check-in, and reloads SQLite rows', async () => {
  const storeUrl = '../entry/src/main/ets/data/LoopLogStore.ets';
  const { sqlite } = await import(arkData);
  const { LoopLogStore } = await import(storeUrl);
  const store = LoopLogStore.getInstance();
  await Promise.all([store.init({}), store.init({})]);
  const initial = store.getSnapshot();
  assert.equal(initial.exercises.length, 45);
  assert.deepEqual(initial.habits, []);
  assert.deepEqual(initial.templates, []);
  assert.equal(initial.waterCard, undefined);
  assert.equal(initial.medCard, undefined);

  const notifications = [];
  const unsubscribe = store.subscribe(snap => notifications.push(snap));
  await Promise.all([store.updateSettings({ themeMode: 'DARK' }), store.updateSettings({ guideSeen: true })]);
  assert.equal(store.getSnapshot().settings.themeMode, 'DARK');
  assert.equal(store.getSnapshot().settings.guideSeen, true);

  const habit = {
    id: 'numeric', name: 'Reading', presetType: 'STANDARD_NUM', freqNum: 1, freqDen: 1, reminderCopy: '',
    unit: 'pages', targetValue: 2, targetDirection: 'AT_LEAST', quickStep: 1, pinHomeCard: true,
    workoutWeeklyTarget: 3, workoutTriggerScope: 'ANY_WORKOUT', workoutRotateTemplates: true,
    completedDates: [], todayValue: 0,
  };
  await store.saveHabit(habit);
  await Promise.all([store.bumpNumericalHabit(habit.id, 1), store.toggleHabitDate(habit.id, initial.todayIso)]);
  assert.equal(store.getSnapshot().habits[0].todayValue, 2);
  assert.deepEqual(store.getSnapshot().habits[0].completedDates, [initial.todayIso]);

  await store.saveWaterConfig(400, [200]);
  await Promise.all([store.addWater(200), store.addWater(200)]);
  const water = store.getSnapshot().waterCard;
  assert.equal(water.todayMl, 400);
  assert.deepEqual(store.getSnapshot().habits.find(h => h.id === water.habitId).completedDates, [initial.todayIso]);
  await store.undoLastWater();
  assert.equal(store.getSnapshot().waterCard.todayMl, 200);
  assert.deepEqual(store.getSnapshot().habits.find(h => h.id === water.habitId).completedDates, []);
  await store.deleteWaterLog(store.getSnapshot().waterCard.logs[0].id);
  assert.equal(store.getSnapshot().waterCard.todayMl, 0);

  await store.saveMedSlot({
    id: 'slot', hour: 0, minute: 0, sceneTag: 'BEFORE_MEAL',
    items: [{ name: 'Dose', amount: '1' }], done: false, isDue: false,
  });
  assert.equal(store.getSnapshot().medCard.slots[0].isDue, true);
  await store.toggleMedSlot('slot');
  const med = store.getSnapshot().medCard;
  assert.equal(med.slots[0].done, true);
  assert.equal(med.slots[0].isDue, false);
  assert.deepEqual(store.getSnapshot().habits.find(h => h.id === med.habitId).completedDates, [initial.todayIso]);
  await store.deleteMedSlot('slot');
  assert.equal(store.getSnapshot().medCard.slots.length, 0);

  await store.importDefaultPplTemplates();
  await store.saveTemplate({ ...store.getSnapshot().templates[0], name: 'My push' });
  await store.importDefaultPplTemplates();
  assert.equal(store.getSnapshot().templates.length, 3);
  assert.equal(store.getSnapshot().templates.find(t => t.id === 'push').name, 'My push');
  await store.saveHabit({ ...habit, id: 'linked', presetType: 'WORKOUT_LINK', workoutTriggerScope: 'SPECIFIC_TEMPLATE' });
  await store.finishWorkoutSession(session('pull-day', 'pull', Date.now()));
  assert.deepEqual(store.getSnapshot().habits.find(h => h.id === 'linked').completedDates, []);

  sqlite.exec("CREATE TEMP TRIGGER fail_link BEFORE UPDATE ON looplog_records WHEN NEW.id = 'linked' " +
    "BEGIN SELECT RAISE(ABORT, 'check-in write failed'); END");
  await assert.rejects(store.finishWorkoutSession(session('push-day', 'push', Date.now())), /check-in write failed/);
  assert.equal(store.getSnapshot().sessions.some(s => s.id === 'push-day'), false);
  sqlite.exec('DROP TRIGGER fail_link');
  await store.finishWorkoutSession(session('push-day', 'push', Date.now()));
  assert.deepEqual(store.getSnapshot().habits.find(h => h.id === 'linked').completedDates, [initial.todayIso]);

  const csv = 'date,weightKg,bodyFatPct\n2026-12-01,70,20';
  assert.equal(await store.importBodyCsv(csv), 1);
  assert.equal(await store.importBodyCsv(csv), 0);
  await store.saveCircumference({ waistCm: 75, updatedAtMs: Date.now() });
  const lastNotificationCount = notifications.length;
  unsubscribe();
  await store.deleteWaterWidget();
  await store.deleteMedWidget();
  assert.equal(notifications.length, lastNotificationCount);

  const reloadedModule = await import(storeUrl + '?reload');
  const reloaded = reloadedModule.LoopLogStore.getInstance();
  await reloaded.init({});
  assert.deepEqual(reloaded.getSnapshot(), store.getSnapshot());
  assert.equal(reloaded.getSnapshot().waterCard, undefined);
  assert.equal(reloaded.getSnapshot().medCard, undefined);
  assert.equal(reloaded.getSnapshot().bodyMetrics.length, 1);
});

test('saveMedSlot keeps separate medication slots at the same hour:minute independent and sorted by time then id', async () => {
  const storeUrl = '../entry/src/main/ets/data/LoopLogStore.ets';
  const { LoopLogStore } = await import(storeUrl + '?med_multi');
  const store = LoopLogStore.getInstance();
  await store.init({});

  await store.saveMedSlot({
    id: 'slot_b', hour: 8, minute: 30, sceneTag: 'AFTER_MEAL',
    items: [{ name: '鱼油', amount: '2粒' }], done: false, isDue: false,
  });
  await store.saveMedSlot({
    id: 'slot_a', hour: 8, minute: 30, sceneTag: 'AFTER_MEAL',
    items: [{ name: '维生素D3', amount: '1粒' }], done: false, isDue: false,
  });
  await store.saveMedSlot({
    id: '', hour: 8, minute: 30, sceneTag: 'BEFORE_MEAL',
    items: [{ name: '钙片', amount: '1片' }], done: false, isDue: false,
  });
  await store.saveMedSlot({
    id: 'slot_early', hour: 7, minute: 0, sceneTag: 'BEFORE_MEAL',
    items: [{ name: '益生菌', amount: '1袋' }], done: false, isDue: false,
  });

  const med = store.getSnapshot().medCard;
  assert.equal(med.slots.length, 4);
  assert.equal(med.slots[0].id, 'slot_early');

  const sameTimeSlots = med.slots.slice(1);
  assert.ok(sameTimeSlots.every(slot => slot.hour === 8 && slot.minute === 30));
  assert.deepEqual(
    sameTimeSlots.map(slot => slot.id),
    sameTimeSlots.map(slot => slot.id).slice().sort((a, b) => (a < b ? -1 : (a > b ? 1 : 0))),
  );
  const slotA = sameTimeSlots.find(slot => slot.id === 'slot_a');
  const slotB = sameTimeSlots.find(slot => slot.id === 'slot_b');
  assert.deepEqual(slotA.items, [{ name: '维生素D3', amount: '1粒' }]);
  assert.deepEqual(slotB.items, [{ name: '鱼油', amount: '2粒' }]);

  await store.toggleMedSlot('slot_a');
  const afterToggle = store.getSnapshot().medCard;
  assert.equal(afterToggle.slots.find(slot => slot.id === 'slot_a').done, true);
  assert.equal(afterToggle.slots.find(slot => slot.id === 'slot_b').done, false);
  assert.equal(afterToggle.slots.find(slot => slot.id === 'slot_early').done, false);
  assert.deepEqual(store.getSnapshot().habits.find(h => h.id === afterToggle.habitId).completedDates, []);

  // Editing an existing slot updates only that slot without affecting same-time siblings.
  await store.saveMedSlot({
    id: 'slot_a', hour: 8, minute: 30, sceneTag: 'WITH_MEAL',
    items: [{ name: '维生素D3', amount: '2粒' }], done: true, isDue: false,
  });
  const afterEdit = store.getSnapshot().medCard;
  assert.equal(afterEdit.slots.length, 4);
  assert.deepEqual(afterEdit.slots.find(slot => slot.id === 'slot_a').items, [{ name: '维生素D3', amount: '2粒' }]);
  assert.deepEqual(afterEdit.slots.find(slot => slot.id === 'slot_b').items, [{ name: '鱼油', amount: '2粒' }]);

  await store.deleteMedWidget();
  assert.equal(store.getSnapshot().medCard, undefined);
});
