import type { common } from '@kit.AbilityKit';
import { preferences, relationalStore } from '@kit.ArkData';
import { util } from '@kit.ArkTS';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { BodyMetricCalculator } from '../core/BodyMetricCalculator';
import { BUILT_IN_EXERCISES, BUILT_IN_PLAN_BUNDLES, DEFAULT_PPL_TEMPLATES } from '../core/BuiltInWorkoutSeeds';
import { localDateIso } from '../core/TrackAggregator';
import { WorkoutLogic } from '../core/WorkoutLogic';
import { WorkoutPlanLogic } from '../core/WorkoutPlanLogic';
import type { ActivePlanScheduleSnapshotModel, AppSettingsModel, BodyMetricModel, BuiltInPlanBundleModel,
  CircumferenceModel, ExerciseModel, HabitItemModel, HabitPresetType, LoopLogSnapshot, MedCardModel, MedItemInput,
  MedSlotModel, MuscleGroup, TemplateExerciseModel, WaterCardModel, WaterLogModel, WorkoutPlanModel,
  WorkoutSessionModel, WorkoutTemplateModel } from '../model/LoopLogModels';

type Context = common.Context;
type SnapshotListener = (snapshot: LoopLogSnapshot) => void;
type RecordKind = 'habit' | 'exercise' | 'template' | 'session' | 'body' | 'water' | 'medication' | 'circumference';

interface HabitDayValue {
  dateIso: string;
  value: number;
}

interface HabitRecord {
  habit: HabitItemModel;
  values: HabitDayValue[];
}

interface HydrationRecord {
  habitId: string;
  steps: number[];
  logs: WaterLogModel[];
}

interface MedCheckIn {
  slotId: string;
  dateIso: string;
  timestampMs: number;
}

interface MedicationRecord {
  habitId: string;
  slots: MedSlotModel[];
  checkIns: MedCheckIn[];
  courseEndDateIso?: string;
}

interface RecordChange {
  kind: RecordKind;
  id: string;
  payload?: string;
}

class StoreRecords {
  habits: Map<string, HabitRecord> = new Map<string, HabitRecord>();
  exercises: Map<string, ExerciseModel> = new Map<string, ExerciseModel>();
  templates: Map<string, WorkoutTemplateModel> = new Map<string, WorkoutTemplateModel>();
  sessions: Map<string, WorkoutSessionModel> = new Map<string, WorkoutSessionModel>();
  bodyMetrics: Map<string, BodyMetricModel> = new Map<string, BodyMetricModel>();
  hydration?: HydrationRecord;
  medication?: MedicationRecord;
  circumference?: CircumferenceModel;
}

const SETTINGS_KEY: string = 'settings';
const SINGLETON_ID: string = 'config';
const CREATE_RECORDS: string = 'CREATE TABLE IF NOT EXISTS looplog_records (' +
  'kind TEXT NOT NULL, id TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY (kind, id))';
const INSERT_RECORD: string = 'INSERT INTO looplog_records (kind, id, payload) VALUES (?, ?, ?)';
const UPSERT_RECORD: string = INSERT_RECORD + ' ON CONFLICT(kind, id) DO UPDATE SET payload = excluded.payload';
const DEFAULT_SETTINGS: AppSettingsModel = {
  themeMode: 'SYSTEM',
  trainEnabled: true,
  bodyEnabled: true,
  heightCm: 176,
  targetWeightKg: 70,
  onboardingCompleted: false,
  guideSeen: false,
};

export class LoopLogStore {
  private static instance: LoopLogStore = new LoopLogStore();
  private db?: relationalStore.RdbStore;
  private prefs?: preferences.Preferences;
  private records: StoreRecords = new StoreRecords();
  private settings: AppSettingsModel = DEFAULT_SETTINGS;
  private listeners: Set<SnapshotListener> = new Set<SnapshotListener>();
  private pending: Promise<void> = Promise.resolve();

  private constructor() {
  }

  static getInstance(): LoopLogStore {
    return LoopLogStore.instance;
  }

  async init(context: Context): Promise<void> {
    await this.enqueue<void>(async (): Promise<void> => {
      if (this.db !== undefined && this.prefs !== undefined) {
        this.records = await this.readRecords(this.db);
        this.publish();
        return;
      }
      const config: relationalStore.StoreConfig = {
        name: 'looplog_next.db',
        securityLevel: relationalStore.SecurityLevel.S1,
      };
      const db: relationalStore.RdbStore = await relationalStore.getRdbStore(context, config);
      const prefs: preferences.Preferences = await preferences.getPreferences(context, 'looplog_prefs');
      const settings: AppSettingsModel = await this.readSettings(prefs);
      await db.executeSql(CREATE_RECORDS);
      db.beginTransaction();
      try {
        for (const exercise of BUILT_IN_EXERCISES) {
          await db.executeSql(INSERT_RECORD + ' ON CONFLICT(kind, id) DO NOTHING',
            ['exercise', exercise.id, JSON.stringify(exercise)]);
        }
        db.commit();
      } catch (error) {
        db.rollBack();
        throw error instanceof Error ? error : new Error(String(error));
      }
      this.records = await this.readRecords(db);
      this.settings = settings;
      this.db = db;
      this.prefs = prefs;
      this.publish();
    });
  }

  getSnapshot(): LoopLogSnapshot {
    const nowMs: number = Date.now();
    const today: string = localDateIso(nowMs);
    const habits: HabitItemModel[] = [];
    const water: WaterCardModel | undefined = this.waterCard(today);
    const medication: MedCardModel | undefined = this.medCard(today, nowMs);
    for (const record of this.records.habits.values()) {
      const habit: HabitItemModel = copyHabit(record.habit);
      if (habit.presetType === 'STANDARD_NUM') {
        habit.todayValue = readHabitValue(record, today) ?? 0;
      } else if (habit.id === water?.habitId) {
        habit.todayValue = water.todayMl;
      } else if (habit.id === medication?.habitId) {
        habit.todayValue = medCompletionValue(medication.slots.length,
          medication.slots.filter((slot: MedSlotModel): boolean => slot.done).length);
      } else {
        habit.todayValue = habit.completedDates.includes(today) ? 1 : 0;
      }
      habits.push(habit);
    }
    const sessions: WorkoutSessionModel[] = Array.from(this.records.sessions.values());
    sessions.sort((a: WorkoutSessionModel, b: WorkoutSessionModel): number =>
      (b.finishedAtMs ?? b.startedAtMs) - (a.finishedAtMs ?? a.startedAtMs));
    const activePlanSchedule: ActivePlanScheduleSnapshotModel | undefined = this.resolveActivePlan(today, sessions);
    const bodyMetrics: BodyMetricModel[] = Array.from(this.records.bodyMetrics.values());
    bodyMetrics.sort((a: BodyMetricModel, b: BodyMetricModel): number => b.timestampMs - a.timestampMs);
    const snapshot: LoopLogSnapshot = {
      todayIso: today,
      settings: this.settings,
      waterCard: water,
      medCard: medication,
      habits: habits,
      exercises: Array.from(this.records.exercises.values()),
      templates: Array.from(this.records.templates.values()),
      sessions: sessions,
      bodyMetrics: bodyMetrics,
      circumference: this.records.circumference,
      activePlanSchedule: activePlanSchedule,
    };
    // Detach the published snapshot from the persisted records and derived card state.
    return JSON.parse(JSON.stringify(snapshot)) as LoopLogSnapshot;
  }

  subscribe(listener: SnapshotListener): () => void {
    this.listeners.add(listener);
    return (): void => {
      this.listeners.delete(listener);
    };
  }

  async updateSettings(patch: Partial<AppSettingsModel>): Promise<void> {
    await this.enqueue<void>(async (): Promise<void> => {
      await this.persistSettings(mergeSettings(this.settings, patch));
      this.publish();
    });
  }

  async saveHabit(habit: HabitItemModel): Promise<void> {
    const candidate: HabitItemModel = copyHabit(habit);
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[], now: number): void => {
      if (candidate.id.length === 0 || candidate.name.trim().length === 0) {
        throw new Error('Habit ID and name are required');
      }
      const previous: HabitRecord | undefined = records.habits.get(candidate.id);
      if (previous !== undefined && previous.habit.presetType !== candidate.presetType) {
        throw new Error('Habit preset cannot be changed after creation');
      }
      const record: HabitRecord = { habit: candidate, values: previous?.values ?? [] };
      const today: string = localDateIso(now);
      if (previous !== undefined) {
        candidate.completedDates = previous.habit.completedDates;
      } else if (candidate.presetType === 'STANDARD_NUM' &&
        (candidate.todayValue > 0 || candidate.completedDates.includes(today))) {
        record.values.push({ dateIso: today, value: candidate.todayValue });
      }
      if (candidate.presetType === 'STANDARD_NUM') {
        for (const day of record.values) {
          setCompletion(candidate, day.dateIso, reachesTarget(candidate, day.value));
        }
      }
      candidate.todayValue = 0;
      this.putHabit(records, changes, record);
    });
  }

  async deleteHabit(habitId: string): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[]): void => {
      this.removeHabit(records, changes, habitId);
    });
  }

  async toggleHabitDate(habitId: string, dateIso: string): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[]): void => {
      requireDate(dateIso);
      const record: HabitRecord | undefined = records.habits.get(habitId);
      if (record === undefined || record.habit.presetType === 'HYDRATION' || record.habit.presetType === 'MEDICATION') {
        return;
      }
      if (record.habit.presetType === 'STANDARD_NUM') {
        bumpHabitValue(record, dateIso, record.habit.quickStep);
      } else {
        setCompletion(record.habit, dateIso, !record.habit.completedDates.includes(dateIso));
      }
      this.putHabit(records, changes, record);
    });
  }

  async bumpNumericalHabit(habitId: string, delta: number, dateIso?: string): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[], now: number): void => {
      const day: string = dateIso ?? localDateIso(now);
      requireDate(day);
      const record: HabitRecord | undefined = records.habits.get(habitId);
      if (record === undefined || record.habit.presetType !== 'STANDARD_NUM' || delta === 0) {
        return;
      }
      bumpHabitValue(record, day, delta);
      this.putHabit(records, changes, record);
    });
  }

  async saveWaterConfig(targetMl: number, steps: number[]): Promise<void> {
    const copiedSteps: number[] = steps.slice();
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[], now: number): void => {
      if (!isPositiveInteger(targetMl) || copiedSteps.length === 0 ||
        !copiedSteps.every((step: number): boolean => isPositiveInteger(step))) {
        throw new Error('Water target and quick steps must be positive whole milliliters');
      }
      const habit: HabitRecord = this.findOrCreateCardHabit(records, 'HYDRATION', '每日喝水', 'ml', targetMl);
      const water: HydrationRecord = records.hydration ?? { habitId: habit.habit.id, steps: [], logs: [] };
      water.steps = copiedSteps;
      habit.habit.targetValue = targetMl;
      habit.habit.quickStep = copiedSteps[0];
      syncHydrationDay(habit.habit, water, localDateIso(now));
      records.hydration = water;
      this.putHabit(records, changes, habit);
      putRecord(changes, 'water', SINGLETON_ID, water);
    });
  }

  async addWater(ml: number): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[], now: number): void => {
      const water: HydrationRecord | undefined = records.hydration;
      if (water === undefined) {
        return;
      }
      if (!isPositiveInteger(ml)) {
        throw new Error('Water amount must be a positive whole milliliter value');
      }
      water.logs.push({ id: util.generateRandomUUID(), timeText: formatTime(now), ml: ml, timestampMs: now });
      this.putWaterChange(records, changes, water, localDateIso(now));
    });
  }

  async undoLastWater(): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[], now: number): void => {
      const water: HydrationRecord | undefined = records.hydration;
      const today: string = localDateIso(now);
      if (water === undefined) {
        return;
      }
      for (let index: number = water.logs.length - 1; index >= 0; index--) {
        if (localDateIso(water.logs[index].timestampMs) === today) {
          water.logs.splice(index, 1);
          this.putWaterChange(records, changes, water, today);
          return;
        }
      }
    });
  }

  async deleteWaterLog(logId: string): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[]): void => {
      const water: HydrationRecord | undefined = records.hydration;
      const index: number = water?.logs.findIndex((log: WaterLogModel): boolean => log.id === logId) ?? -1;
      if (water === undefined || index < 0) {
        return;
      }
      const dateIso: string = localDateIso(water.logs[index].timestampMs);
      water.logs.splice(index, 1);
      this.putWaterChange(records, changes, water, dateIso);
    });
  }

  async deleteWaterWidget(): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[]): void => {
      if (records.hydration !== undefined) {
        this.removeHabit(records, changes, records.hydration.habitId);
      }
    });
  }

  async saveMedSlot(slot: MedSlotModel, courseEndDateIso?: string): Promise<void> {
    const items: MedItemInput[] = [];
    for (const item of slot.items) {
      const name: string = item.name.trim();
      if (name.length > 0) {
        items.push({ name: name, amount: item.amount.trim() });
      }
    }
    if (items.length === 0 || !Number.isInteger(slot.hour) || slot.hour < 0 || slot.hour > 23 ||
      !Number.isInteger(slot.minute) || slot.minute < 0 || slot.minute > 59) {
      throw new Error('Medication schedule requires a valid time and at least one item');
    }
    const courseEnd: string | undefined = courseEndDateIso?.trim() || undefined;
    if (courseEnd !== undefined) {
      requireDate(courseEnd);
    }
    const edited: MedSlotModel = {
      id: slot.id.trim() || util.generateRandomUUID(),
      hour: slot.hour,
      minute: slot.minute,
      sceneTag: slot.sceneTag,
      items: items,
      done: false,
      isDue: false,
    };
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[], now: number): void => {
      const habit: HabitRecord = this.findOrCreateCardHabit(records, 'MEDICATION', '每日用药', '%', 100);
      const medication: MedicationRecord = records.medication ??
        { habitId: habit.habit.id, slots: [], checkIns: [] };
      const index: number = medication.slots.findIndex((saved: MedSlotModel): boolean => saved.id === edited.id);
      if (index >= 0) {
        medication.slots[index] = edited;
      } else {
        medication.slots.push(edited);
      }
      medication.courseEndDateIso = courseEnd;
      records.medication = medication;
      records.habits.set(habit.habit.id, habit);
      this.putMedicationChange(records, changes, medication, localDateIso(now));
    });
  }

  async toggleMedSlot(slotId: string): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[], now: number): void => {
      const medication: MedicationRecord | undefined = records.medication;
      const today: string = localDateIso(now);
      if (medication === undefined || !medication.slots.some((slot: MedSlotModel): boolean => slot.id === slotId) ||
        (medication.courseEndDateIso !== undefined && medication.courseEndDateIso < today)) {
        return;
      }
      const index: number = medication.checkIns.findIndex((log: MedCheckIn): boolean =>
        log.slotId === slotId && log.dateIso === today);
      if (index >= 0) {
        medication.checkIns.splice(index, 1);
      } else {
        medication.checkIns.push({ slotId: slotId, dateIso: today, timestampMs: now });
      }
      this.putMedicationChange(records, changes, medication, today);
    });
  }

  async deleteMedSlot(slotId: string): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[], now: number): void => {
      const medication: MedicationRecord | undefined = records.medication;
      const index: number = medication?.slots.findIndex((slot: MedSlotModel): boolean => slot.id === slotId) ?? -1;
      if (medication === undefined || index < 0) {
        return;
      }
      medication.slots.splice(index, 1);
      medication.checkIns = medication.checkIns.filter((log: MedCheckIn): boolean => log.slotId !== slotId);
      this.putMedicationChange(records, changes, medication, localDateIso(now));
    });
  }

  async deleteMedWidget(): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[]): void => {
      if (records.medication !== undefined) {
        this.removeHabit(records, changes, records.medication.habitId);
      }
    });
  }

  async importDefaultPplTemplates(): Promise<void> {
    await this.importTemplates(DEFAULT_PPL_TEMPLATES.slice(0, 3));
  }

  async importBuiltInTemplates(): Promise<void> {
    await this.importTemplates(DEFAULT_PPL_TEMPLATES);
  }

  private async importTemplates(templates: WorkoutTemplateModel[]): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[]): void => {
      this.ensureBuiltInExercises(records, changes);
      for (const seed of templates) {
        const existing: WorkoutTemplateModel | undefined = records.templates.get(seed.id);
        if (existing === undefined) {
          this.putTemplate(records, changes, seed);
        } else if (existing.exercises === undefined && seed.exercises !== undefined) {
          // Upgrade legacy exercise IDs while retaining the user's name and exercise selection.
          const exercises: TemplateExerciseModel[] = prescriptionsForIds(existing.exerciseIds, seed.exercises, records);
          this.putTemplate(records, changes, existing, exercises);
        }
      }
    });
  }

  async saveTemplate(tpl: WorkoutTemplateModel): Promise<void> {
    const template: WorkoutTemplateModel = JSON.parse(JSON.stringify(tpl)) as WorkoutTemplateModel;
    template.name = template.name.trim();
    if (template.id.length === 0 || template.name.length === 0) {
      throw new Error('Workout template ID and name are required');
    }
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[]): void => {
      const previous: TemplateExerciseModel[] | undefined = records.templates.get(template.id)?.exercises;
      let exercises: TemplateExerciseModel[] | undefined = template.exercises;
      if (exercises === undefined && previous !== undefined) {
        // The existing template editor only sends IDs. Keep prescriptions for exercises it retains.
        exercises = prescriptionsForIds(template.exerciseIds, previous, records);
      }
      this.putTemplate(records, changes, template, exercises);
    });
  }

  async activateBuiltInPlan(planId: string): Promise<WorkoutPlanModel> {
    const bundle: BuiltInPlanBundleModel | undefined = BUILT_IN_PLAN_BUNDLES.find(
      (item: BuiltInPlanBundleModel): boolean => item.plan.id === planId);
    if (bundle === undefined) {
      throw new Error(`Unknown workout plan ${planId}`);
    }
    return this.mutate<WorkoutPlanModel>((records: StoreRecords, changes: RecordChange[], now: number): WorkoutPlanModel => {
      this.ensureBuiltInExercises(records, changes);
      for (const template of bundle.templates) {
        this.putTemplate(records, changes, template);
      }
      const plan: WorkoutPlanModel = JSON.parse(JSON.stringify(bundle.plan)) as WorkoutPlanModel;
      plan.startDateIso = localDateIso(now);
      return plan;
    }, async (plan: WorkoutPlanModel): Promise<void> => {
      await this.persistActivePlan(WorkoutPlanLogic.serializePlan(plan));
    });
  }

  async saveCustomPlan(plan: WorkoutPlanModel): Promise<void> {
    const raw: string = WorkoutPlanLogic.serializePlan(plan);
    if (WorkoutPlanLogic.parsePlan(raw) === undefined) {
      throw new Error('Workout plan has invalid dates or schedule slots');
    }
    await this.enqueue<void>(async (): Promise<void> => {
      await this.persistActivePlan(raw);
      this.publish();
    });
  }

  async postponeTodaySchedule(): Promise<WorkoutPlanModel | undefined> {
    return this.changeTodaySchedule(WorkoutPlanLogic.postponeDate);
  }

  async undoPostponeTodaySchedule(): Promise<WorkoutPlanModel | undefined> {
    return this.changeTodaySchedule(WorkoutPlanLogic.undoPostponeDate);
  }

  async clearActivePlan(): Promise<void> {
    await this.enqueue<void>(async (): Promise<void> => {
      await this.persistActivePlan(undefined);
      this.publish();
    });
  }

  async deleteTemplate(templateId: string): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[]): void => {
      if (records.templates.delete(templateId)) {
        changes.push({ kind: 'template', id: templateId });
      }
    });
  }

  async addCustomExercise(name: string, group: MuscleGroup, restSec: number): Promise<ExerciseModel> {
    const exercise: ExerciseModel = {
      id: util.generateRandomUUID(), name: name.trim(), muscleGroup: group, defaultRestSec: restSec, isCustom: true,
    };
    if (exercise.name.length === 0 || !Number.isInteger(restSec) || restSec < 0) {
      throw new Error('Exercise name and a nonnegative rest duration are required');
    }
    return this.mutate<ExerciseModel>((records: StoreRecords, changes: RecordChange[]): ExerciseModel => {
      records.exercises.set(exercise.id, exercise);
      putRecord(changes, 'exercise', exercise.id, exercise);
      return { id: exercise.id, name: exercise.name, muscleGroup: exercise.muscleGroup,
        defaultRestSec: exercise.defaultRestSec, isCustom: true };
    });
  }

  async finishWorkoutSession(session: WorkoutSessionModel): Promise<void> {
    const finished: WorkoutSessionModel = JSON.parse(JSON.stringify(session)) as WorkoutSessionModel;
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[], now: number): void => {
      const previous: WorkoutSessionModel | undefined = records.sessions.get(finished.id);
      const finishAt: number = finished.finishedAtMs ?? previous?.finishedAtMs ?? now;
      if (finished.id.length === 0 || !Number.isFinite(finishAt) || !Number.isFinite(finished.startedAtMs)) {
        throw new Error('Workout session requires an ID and valid timestamps');
      }
      finished.finishedAtMs = finishAt;
      records.sessions.set(finished.id, finished);
      putRecord(changes, 'session', finished.id, finished);
      const date: string = localDateIso(finishAt);
      for (const record of records.habits.values()) {
        const habit: HabitItemModel = record.habit;
        if (habit.presetType === 'WORKOUT_LINK' && !habit.completedDates.includes(date) &&
          WorkoutLogic.matchesHabitTemplate(habit.workoutTriggerScope, finished.templateId)) {
          setCompletion(habit, date, true);
          this.putHabit(records, changes, record);
        }
      }
    });
  }

  async saveBodyMetric(metric: BodyMetricModel): Promise<void> {
    requireDate(metric.dateIso);
    const saved: BodyMetricModel = {
      id: metric.id, dateIso: metric.dateIso, weightKg: metric.weightKg, bodyFatPct: metric.bodyFatPct,
      source: metric.source, timestampMs: metric.timestampMs,
    };
    if (saved.id.length === 0 || !Number.isFinite(saved.timestampMs) ||
      !Number.isFinite(saved.weightKg) || saved.weightKg <= 0 ||
      (saved.bodyFatPct !== undefined &&
        (!Number.isFinite(saved.bodyFatPct) || saved.bodyFatPct < 0 || saved.bodyFatPct > 100))) {
      throw new Error('Body metric has an invalid ID, timestamp, weight, or body-fat percentage');
    }
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[]): void => {
      records.bodyMetrics.set(saved.id, saved);
      putRecord(changes, 'body', saved.id, saved);
    });
  }

  async deleteBodyMetric(id: string): Promise<void> {
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[]): void => {
      if (records.bodyMetrics.delete(id)) {
        changes.push({ kind: 'body', id: id });
      }
    });
  }

  async importBodyCsv(csvText: string): Promise<number> {
    const parsed: BodyMetricModel[] = BodyMetricCalculator.parseCsv(csvText);
    return this.mutate<number>((records: StoreRecords, changes: RecordChange[]): number => {
      const existing: BodyMetricModel[] = Array.from(records.bodyMetrics.values());
      const incoming: BodyMetricModel[] = BodyMetricCalculator.deduplicateRecords(existing, parsed);
      for (const record of incoming) {
        records.bodyMetrics.set(record.id, record);
        putRecord(changes, 'body', record.id, record);
      }
      return incoming.length;
    });
  }

  async saveCircumference(c: CircumferenceModel): Promise<void> {
    const saved: CircumferenceModel = {
      waistCm: c.waistCm, chestCm: c.chestCm, armCm: c.armCm, thighCm: c.thighCm, updatedAtMs: c.updatedAtMs,
    };
    await this.mutate<void>((records: StoreRecords, changes: RecordChange[]): void => {
      records.circumference = saved;
      putRecord(changes, 'circumference', SINGLETON_ID, saved);
    });
  }

  private async readSettings(prefs: preferences.Preferences): Promise<AppSettingsModel> {
    const value: preferences.ValueType = await prefs.get(SETTINGS_KEY, '');
    if (typeof value === 'string' && value.length > 0) {
      return mergeSettings(DEFAULT_SETTINGS, JSON.parse(value) as Partial<AppSettingsModel>);
    }
    return DEFAULT_SETTINGS;
  }

  private async persistSettings(next: AppSettingsModel): Promise<void> {
    const prefs: preferences.Preferences | undefined = this.prefs;
    if (prefs === undefined) {
      throw new Error('LoopLogStore is not initialized');
    }
    await prefs.put(SETTINGS_KEY, JSON.stringify(next));
    try {
      await prefs.flush();
    } catch (error) {
      await prefs.put(SETTINGS_KEY, JSON.stringify(this.settings));
      throw error instanceof Error ? error : new Error(String(error));
    }
    this.settings = next;
  }

  private async persistActivePlan(raw: string | undefined): Promise<void> {
    const next: AppSettingsModel = mergeSettings(this.settings, {});
    next.activeWorkoutPlanRaw = raw;
    await this.persistSettings(next);
  }

  private activePlan(): WorkoutPlanModel | undefined {
    return WorkoutPlanLogic.parsePlan(this.settings.activeWorkoutPlanRaw ?? '');
  }

  private resolveActivePlan(today: string, sessions: WorkoutSessionModel[]): ActivePlanScheduleSnapshotModel | undefined {
    const plan: WorkoutPlanModel | undefined = this.activePlan();
    if (plan === undefined) {
      return undefined;
    }
    const completedDates: Set<string> = new Set<string>();
    for (const session of sessions) {
      if (session.finishedAtMs !== undefined) {
        completedDates.add(localDateIso(session.finishedAtMs));
      }
    }
    return WorkoutPlanLogic.resolveSchedule(plan, today, completedDates);
  }

  private changeTodaySchedule(change: (plan: WorkoutPlanModel, dateIso: string) => WorkoutPlanModel):
    Promise<WorkoutPlanModel | undefined> {
    return this.enqueue<WorkoutPlanModel | undefined>(async (): Promise<WorkoutPlanModel | undefined> => {
      const active: WorkoutPlanModel | undefined = this.activePlan();
      if (active === undefined) {
        return undefined;
      }
      const next: WorkoutPlanModel = change(active, localDateIso(Date.now()));
      if (next !== active) {
        await this.persistActivePlan(WorkoutPlanLogic.serializePlan(next));
        this.publish();
      }
      return next;
    });
  }

  private ensureBuiltInExercises(records: StoreRecords, changes: RecordChange[]): void {
    for (const exercise of BUILT_IN_EXERCISES) {
      if (!records.exercises.has(exercise.id)) {
        records.exercises.set(exercise.id, exercise);
        putRecord(changes, 'exercise', exercise.id, exercise);
      }
    }
  }

  private putTemplate(records: StoreRecords, changes: RecordChange[], template: WorkoutTemplateModel,
    exercises: TemplateExerciseModel[] | undefined = template.exercises): void {
    const stored: WorkoutTemplateModel = { id: template.id, name: template.name, splitShort: template.splitShort,
      exerciseIds: exercises?.map((item: TemplateExerciseModel): string => item.exerciseId) ?? template.exerciseIds,
      exercises: exercises };
    records.templates.set(stored.id, stored);
    putRecord(changes, 'template', stored.id, stored);
  }

  private enqueue<T>(action: () => Promise<T>): Promise<T> {
    const result: Promise<T> = this.pending.then(action);
    this.pending = result.then((): void => {}, (): void => {});
    return result;
  }

  private mutate<T>(action: (records: StoreRecords, changes: RecordChange[], now: number) => T,
    afterCommit?: (result: T) => Promise<void>): Promise<T> {
    return this.enqueue<T>(async (): Promise<T> => {
      const db: relationalStore.RdbStore | undefined = this.db;
      if (db === undefined) {
        throw new Error('LoopLogStore is not initialized');
      }
      // Read current durable records before applying the update so form actions and the app
      // both see the most recent data. Publish the draft only after the transaction commits.
      db.beginTransaction();
      let records: StoreRecords;
      let result: T;
      try {
        records = await this.readRecords(db);
        const changes: RecordChange[] = [];
        result = action(records, changes, Date.now());
        for (const change of changes) {
          if (change.payload === undefined) {
            await db.executeSql('DELETE FROM looplog_records WHERE kind = ? AND id = ?', [change.kind, change.id]);
          } else {
            await db.executeSql(UPSERT_RECORD, [change.kind, change.id, change.payload]);
          }
        }
        db.commit();
      } catch (error) {
        db.rollBack();
        throw error instanceof Error ? error : new Error(String(error));
      }
      try {
        if (afterCommit !== undefined) {
          await afterCommit(result);
        }
      } finally {
        this.records = records;
        this.publish();
      }
      return result;
    });
  }

  private async readRecords(db: relationalStore.RdbStore): Promise<StoreRecords> {
    const records: StoreRecords = new StoreRecords();
    const rows: relationalStore.ResultSet = await db.querySql('SELECT kind, id, payload FROM looplog_records ORDER BY rowid');
    try {
      while (rows.goToNextRow()) {
        const kind: string = rows.getString(0);
        const id: string = rows.getString(1);
        const payload: string = rows.getString(2);
        switch (kind) {
          case 'habit':
            records.habits.set(id, JSON.parse(payload) as HabitRecord);
            break;
          case 'exercise':
            records.exercises.set(id, JSON.parse(payload) as ExerciseModel);
            break;
          case 'template':
            records.templates.set(id, JSON.parse(payload) as WorkoutTemplateModel);
            break;
          case 'session':
            records.sessions.set(id, JSON.parse(payload) as WorkoutSessionModel);
            break;
          case 'body':
            records.bodyMetrics.set(id, JSON.parse(payload) as BodyMetricModel);
            break;
          case 'water':
            records.hydration = JSON.parse(payload) as HydrationRecord;
            break;
          case 'medication':
            records.medication = JSON.parse(payload) as MedicationRecord;
            break;
          case 'circumference':
            records.circumference = JSON.parse(payload) as CircumferenceModel;
            break;
        }
      }
    } finally {
      rows.close();
    }
    return records;
  }

  private publish(): void {
    for (const listener of Array.from(this.listeners)) {
      try {
        listener(this.getSnapshot());
      } catch (error) {
        hilog.warn(0x0000, 'LoopLogStore', 'Snapshot listener failed: %{public}s', String(error));
      }
    }
  }

  private putHabit(records: StoreRecords, changes: RecordChange[], record: HabitRecord): void {
    records.habits.set(record.habit.id, record);
    putRecord(changes, 'habit', record.habit.id, record);
  }

  private removeHabit(records: StoreRecords, changes: RecordChange[], habitId: string): void {
    if (records.habits.delete(habitId)) {
      changes.push({ kind: 'habit', id: habitId });
    }
    if (records.hydration?.habitId === habitId) {
      records.hydration = undefined;
      changes.push({ kind: 'water', id: SINGLETON_ID });
    }
    if (records.medication?.habitId === habitId) {
      records.medication = undefined;
      changes.push({ kind: 'medication', id: SINGLETON_ID });
    }
  }

  private findOrCreateCardHabit(records: StoreRecords, preset: HabitPresetType, name: string, unit: string,
    target: number): HabitRecord {
    for (const record of records.habits.values()) {
      if (record.habit.presetType === preset) {
        return record;
      }
    }
    const habit: HabitItemModel = {
      id: util.generateRandomUUID(), name: name, presetType: preset, freqNum: 1, freqDen: 1, reminderCopy: '',
      unit: unit, targetValue: target, targetDirection: 'AT_LEAST', quickStep: 1, pinHomeCard: true,
      workoutWeeklyTarget: 3, workoutTriggerScope: 'ANY_WORKOUT', workoutRotateTemplates: true, completedDates: [],
      todayValue: 0,
    };
    return { habit: habit, values: [] };
  }

  private putWaterChange(records: StoreRecords, changes: RecordChange[], water: HydrationRecord, dateIso: string): void {
    const habit: HabitRecord | undefined = records.habits.get(water.habitId);
    if (habit !== undefined) {
      syncHydrationDay(habit.habit, water, dateIso);
      this.putHabit(records, changes, habit);
    }
    putRecord(changes, 'water', SINGLETON_ID, water);
  }

  private putMedicationChange(records: StoreRecords, changes: RecordChange[], medication: MedicationRecord,
    dateIso: string): void {
    const habit: HabitRecord | undefined = records.habits.get(medication.habitId);
    if (habit !== undefined) {
      const checked: number = medication.checkIns.filter((log: MedCheckIn): boolean => log.dateIso === dateIso).length;
      setCompletion(habit.habit, dateIso, medication.slots.length > 0 && checked === medication.slots.length);
      this.putHabit(records, changes, habit);
    }
    putRecord(changes, 'medication', SINGLETON_ID, medication);
  }

  private waterCard(today: string): WaterCardModel | undefined {
    const water: HydrationRecord | undefined = this.records.hydration;
    if (water === undefined) {
      return undefined;
    }
    const habit: HabitRecord | undefined = this.records.habits.get(water.habitId);
    if (habit === undefined) {
      return undefined;
    }
    const logs: WaterLogModel[] = water.logs.filter((log: WaterLogModel): boolean => localDateIso(log.timestampMs) === today);
    logs.reverse();
    return {
      habitId: water.habitId, todayMl: sumWater(logs), targetMl: habit.habit.targetValue, steps: water.steps, logs: logs,
    };
  }

  private medCard(today: string, nowMs: number): MedCardModel | undefined {
    const medication: MedicationRecord | undefined = this.records.medication;
    if (medication === undefined || !this.records.habits.has(medication.habitId)) {
      return undefined;
    }
    const time: Date = new Date(nowMs);
    const currentMinute: number = time.getHours() * 60 + time.getMinutes();
    const active: boolean = medication.courseEndDateIso === undefined || medication.courseEndDateIso >= today;
    const checked: Map<string, MedCheckIn> = new Map<string, MedCheckIn>();
    for (const checkIn of medication.checkIns) {
      if (checkIn.dateIso === today) {
        checked.set(checkIn.slotId, checkIn);
      }
    }
    const slots: MedSlotModel[] = medication.slots.map((slot: MedSlotModel): MedSlotModel => {
      const log: MedCheckIn | undefined = checked.get(slot.id);
      return {
        id: slot.id, hour: slot.hour, minute: slot.minute, sceneTag: slot.sceneTag, items: slot.items,
        done: log !== undefined, actualTime: log === undefined ? undefined : formatTime(log.timestampMs),
        isDue: active && log === undefined && currentMinute >= slot.hour * 60 + slot.minute,
      };
    });
    slots.sort((a: MedSlotModel, b: MedSlotModel): number => {
      if (a.hour !== b.hour) {
        return a.hour - b.hour;
      }
      if (a.minute !== b.minute) {
        return a.minute - b.minute;
      }
      return a.id < b.id ? -1 : (a.id > b.id ? 1 : 0);
    });
    return { habitId: medication.habitId, slots: slots, courseEndDateIso: medication.courseEndDateIso };
  }
}

function putRecord(changes: RecordChange[], kind: RecordKind, id: string, value: Object): void {
  changes.push({ kind: kind, id: id, payload: JSON.stringify(value) });
}

function mergeSettings(old: AppSettingsModel, patch: Partial<AppSettingsModel>): AppSettingsModel {
  return {
    themeMode: patch.themeMode ?? old.themeMode,
    trainEnabled: patch.trainEnabled ?? old.trainEnabled,
    bodyEnabled: patch.bodyEnabled ?? old.bodyEnabled,
    heightCm: patch.heightCm ?? old.heightCm,
    targetWeightKg: patch.targetWeightKg ?? old.targetWeightKg,
    onboardingCompleted: patch.onboardingCompleted ?? old.onboardingCompleted,
    guideSeen: patch.guideSeen ?? old.guideSeen,
    activeWorkoutPlanRaw: patch.activeWorkoutPlanRaw ?? old.activeWorkoutPlanRaw,
  };
}

function prescriptionsForIds(ids: string[], source: TemplateExerciseModel[], records: StoreRecords): TemplateExerciseModel[] {
  const remaining: TemplateExerciseModel[] = source.slice();
  return ids.map((id: string): TemplateExerciseModel => {
    const index: number = remaining.findIndex((item: TemplateExerciseModel): boolean => item.exerciseId === id);
    if (index >= 0) {
      return remaining.splice(index, 1)[0];
    }
    return { exerciseId: id, targetSets: 3, targetReps: 8, targetWeightKg: 0,
      restSec: records.exercises.get(id)?.defaultRestSec ?? 90, progressionStrategy: 'CUSTOM', incrementStepKg: 2.5 };
  });
}

function copyHabit(habit: HabitItemModel): HabitItemModel {
  return {
    id: habit.id, name: habit.name, presetType: habit.presetType, freqNum: habit.freqNum, freqDen: habit.freqDen,
    reminderCopy: habit.reminderCopy, unit: habit.unit, targetValue: habit.targetValue,
    targetDirection: habit.targetDirection, quickStep: habit.quickStep, pinHomeCard: habit.pinHomeCard,
    workoutWeeklyTarget: habit.workoutWeeklyTarget, workoutTriggerScope: habit.workoutTriggerScope,
    workoutRotateTemplates: habit.workoutRotateTemplates, completedDates: habit.completedDates.slice(),
    todayValue: habit.todayValue,
  };
}

function requireDate(iso: string): void {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(iso)) {
    throw new Error('Expected a calendar date in YYYY-MM-DD format');
  }
  const date: Date = new Date(iso + 'T00:00:00.000Z');
  if (!Number.isFinite(date.getTime()) || date.toISOString().slice(0, 10) !== iso) {
    throw new Error('Expected a valid calendar date');
  }
}

function formatTime(timestampMs: number): string {
  const time: Date = new Date(timestampMs);
  return time.getHours().toString().padStart(2, '0') + ':' + time.getMinutes().toString().padStart(2, '0');
}

function isPositiveInteger(value: number): boolean {
  return Number.isSafeInteger(value) && value > 0;
}

function reachesTarget(habit: HabitItemModel, value: number): boolean {
  return habit.targetDirection === 'AT_MOST' ? value <= habit.targetValue : value >= habit.targetValue;
}

function setCompletion(habit: HabitItemModel, dateIso: string, done: boolean): void {
  const index: number = habit.completedDates.indexOf(dateIso);
  if (done && index < 0) {
    habit.completedDates.push(dateIso);
    habit.completedDates.sort();
  } else if (!done && index >= 0) {
    habit.completedDates.splice(index, 1);
  }
}

function readHabitValue(record: HabitRecord, dateIso: string): number | undefined {
  return record.values.find((day: HabitDayValue): boolean => day.dateIso === dateIso)?.value;
}

function bumpHabitValue(record: HabitRecord, dateIso: string, delta: number): void {
  const day: HabitDayValue | undefined = record.values.find((item: HabitDayValue): boolean => item.dateIso === dateIso);
  const value: number = Math.max(0, Math.round(((day?.value ?? 0) + delta) * 1000) / 1000);
  if (!Number.isFinite(delta) || !Number.isFinite(value)) {
    throw new Error('Habit amount must be finite');
  }
  if (day === undefined) {
    record.values.push({ dateIso: dateIso, value: value });
  } else {
    day.value = value;
  }
  setCompletion(record.habit, dateIso, reachesTarget(record.habit, value));
}

function sumWater(logs: WaterLogModel[]): number {
  return logs.reduce((total: number, log: WaterLogModel): number => total + log.ml, 0);
}

function syncHydrationDay(habit: HabitItemModel, water: HydrationRecord, dateIso: string): void {
  const logs: WaterLogModel[] = water.logs.filter((log: WaterLogModel): boolean => localDateIso(log.timestampMs) === dateIso);
  setCompletion(habit, dateIso, reachesTarget(habit, sumWater(logs)));
}

function medCompletionValue(total: number, checked: number): number {
  return total > 0 ? Math.round(100000 * checked / total) / 1000 : 0;
}
