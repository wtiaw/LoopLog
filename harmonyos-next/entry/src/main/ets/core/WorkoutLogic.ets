import type { ExerciseModel, MuscleGroup, PrescribedSetModel, ProgressionRecommendationModel, TemplateExerciseModel,
  WorkoutSessionModel, WorkoutSetModel, WorkoutTemplateModel, WorkoutTriggerScope } from '../model/LoopLogModels';
import { BUILT_IN_EXERCISES } from './BuiltInWorkoutSeeds';

export type MuscleRecoveryStatus = 'READY' | 'RECOVERING' | 'RECENT';

export interface PreviousSet {
  setIndex: number;
  weightKg: number;
  reps: number;
}

const HOUR_MS: number = 3600000;
const GROUPS: MuscleGroup[] = ['CHEST', 'BACK', 'LEGS', 'SHOULDERS', 'ARMS', 'CORE', 'CARDIO'];
const DEFAULT_PLATE_STEP_KG: number = 2.5;
const ESTIMATE_HISTORY_LIMIT: number = 8;

export class WorkoutLogic {
  static prefillFromLastSession(exerciseId: string, completedSessions: WorkoutSessionModel[]): PreviousSet[] {
    let lastFinishedAt: number = -Infinity;
    let lastSets: PreviousSet[] = [];
    for (const session of completedSessions) {
      const finishedAt: number | undefined = session.finishedAtMs;
      if (finishedAt === undefined || finishedAt <= lastFinishedAt) {
        continue;
      }
      const sets: PreviousSet[] = completedSets(session, exerciseId);
      if (sets.length > 0) {
        lastFinishedAt = finishedAt;
        lastSets = sets;
      }
    }
    return lastSets;
  }

  static calculateSessionVolumeKg(session: WorkoutSessionModel): number {
    let volume: number = 0;
    for (const exercise of session.exercises) {
      for (const set of exercise.sets) {
        if (set.completed) {
          volume += setVolumeKg(set.weightKg, set.reps);
        }
      }
    }
    return volume;
  }

  static calculateExercisePrescribedVolumeKg(item: TemplateExerciseModel): number {
    const sets: PrescribedSetModel[] | undefined = item.prescribedSets;
    if (sets === undefined || sets.length === 0) {
      return Math.max(item.targetSets, 1) * setVolumeKg(item.targetWeightKg, Math.max(item.targetReps, 1));
    }
    return sets.reduce((volume: number, set: PrescribedSetModel): number =>
      volume + setVolumeKg(set.weightKg, set.reps), 0);
  }

  static calculateTemplatePrescribedVolumeKg(template: WorkoutTemplateModel): number {
    return template.exercises?.reduce((volume: number, item: TemplateExerciseModel): number =>
      volume + WorkoutLogic.calculateExercisePrescribedVolumeKg(item), 0) ?? 0;
  }

  static roundToPlateIncrement(weightKg: number, stepKg: number = DEFAULT_PLATE_STEP_KG): number {
    if (!Number.isFinite(weightKg) || weightKg <= 0) {
      return 0;
    }
    const step: number = plateStep(stepKg);
    const rounded: number = Math.floor(weightKg / step + 0.5) * step;
    return Number.isFinite(rounded) ? rounded : weightKg;
  }

  static computeNextPrescription(item: TemplateExerciseModel,
    completedSessions: WorkoutSessionModel[]): ProgressionRecommendationModel {
    if (item.progressionStrategy === 'CUSTOM' &&
      ((item.prescribedSets?.length ?? 0) > 0 || item.targetWeightKg > 0)) {
      return templateRecommendation(item, '按模板处方执行');
    }

    const targetReps: number = Math.max(item.targetReps, 1);
    const setCount: number = Math.max(item.targetSets, 1);
    const step: number = plateStep(item.incrementStepKg);
    const orderedSessions: WorkoutSessionModel[] = completedSessions.filter(
      (session: WorkoutSessionModel): boolean => session.finishedAtMs !== undefined);
    orderedSessions.sort((a: WorkoutSessionModel, b: WorkoutSessionModel): number =>
      (b.finishedAtMs ?? 0) - (a.finishedAtMs ?? 0));
    let historyLimit: number = 1;
    if (item.progressionStrategy === 'LINEAR') {
      historyLimit = 2;
    } else if (item.progressionStrategy === 'PERCENT_1RM') {
      historyLimit = ESTIMATE_HISTORY_LIMIT;
    }
    const history: PreviousSet[][] = [];
    for (const session of orderedSessions) {
      const sets: PreviousSet[] = completedSets(session, item.exerciseId);
      if (sets.length > 0) {
        history.push(sets);
      }
      if (history.length === historyLimit) {
        break;
      }
    }
    const latest: PreviousSet[] = history[0] ?? [];
    switch (item.progressionStrategy) {
      case 'CUSTOM':
        return latest.length === 0 ? templateRecommendation(item, '自由记录重量与次数') :
          recommendation(latest[0].weightKg, latest[0].reps, '沿用上次完成记录');
      case 'LINEAR':
        return linearRecommendation(item, latest, history[1], setCount, targetReps, step);
      case 'DOUBLE':
        return doubleRecommendation(item, latest, setCount, Math.max(item.repRangeMin ?? targetReps, 1), step);
      case 'PERCENT_1RM':
        return percentRecommendation(item, history, targetReps, step);
    }
  }

  static estimateOneRepMaxKg(weightKg: number, reps: number): number {
    if (!Number.isFinite(weightKg) || weightKg <= 0 || !Number.isInteger(reps) || reps < 1) {
      return 0;
    }
    return reps === 1 ? weightKg : weightKg * (1 + reps / 30);
  }

  static recommendNextTemplate(rotationTemplateIds: string[], completedSessions: WorkoutSessionModel[]): string | undefined {
    const rotation: string[] = Array.from(new Set<string>(rotationTemplateIds));
    if (rotation.length === 0) {
      return undefined;
    }
    let lastFinishedAt: number = -Infinity;
    let lastIndex: number = -1;
    for (const session of completedSessions) {
      if (session.finishedAtMs === undefined || session.finishedAtMs <= lastFinishedAt || session.templateId === undefined) {
        continue;
      }
      const index: number = rotation.indexOf(session.templateId);
      if (index >= 0) {
        lastFinishedAt = session.finishedAtMs;
        lastIndex = index;
      }
    }
    return rotation[(lastIndex + 1) % rotation.length];
  }

  static estimateMuscleRecovery(completedSessions: WorkoutSessionModel[], nowMs: number,
    exercises: ExerciseModel[] = BUILT_IN_EXERCISES): Map<MuscleGroup, MuscleRecoveryStatus> {
    const groupByExercise: Map<string, MuscleGroup> = new Map<string, MuscleGroup>();
    for (const exercise of exercises) {
      groupByExercise.set(exercise.id, exercise.muscleGroup);
    }
    const lastTrained: Map<MuscleGroup, number> = new Map<MuscleGroup, number>();
    for (const session of completedSessions) {
      const finishedAt: number | undefined = session.finishedAtMs;
      if (finishedAt === undefined || finishedAt > nowMs) {
        continue;
      }
      for (const exercise of session.exercises) {
        const group: MuscleGroup | undefined = groupByExercise.get(exercise.exerciseId);
        if (group !== undefined && exercise.sets.some((set: WorkoutSetModel): boolean => set.completed)) {
          lastTrained.set(group, Math.max(lastTrained.get(group) ?? finishedAt, finishedAt));
        }
      }
    }
    const result: Map<MuscleGroup, MuscleRecoveryStatus> = new Map<MuscleGroup, MuscleRecoveryStatus>();
    for (const group of GROUPS) {
      const elapsed: number = nowMs - (lastTrained.get(group) ?? -Infinity);
      let status: MuscleRecoveryStatus = 'READY';
      if (elapsed < 24 * HOUR_MS) {
        status = 'RECENT';
      } else if (elapsed < 48 * HOUR_MS) {
        status = 'RECOVERING';
      }
      result.set(group, status);
    }
    return result;
  }

  static formatRestDuration(restSec: number): string {
    return '休 ' + restSec + 's';
  }

  static matchesHabitTemplate(scope: WorkoutTriggerScope, templateId?: string): boolean {
    // The Android editor binds the specific-template option to the built-in push day.
    return scope === 'ANY_WORKOUT' || templateId === 'push';
  }
}

function completedSets(session: WorkoutSessionModel, exerciseId: string): PreviousSet[] {
  const sets: PreviousSet[] = [];
  for (const exercise of session.exercises) {
    if (exercise.exerciseId === exerciseId) {
      exercise.sets.forEach((set: WorkoutSetModel, index: number): void => {
        if (set.completed) {
          sets.push({ setIndex: index, weightKg: set.weightKg, reps: set.reps });
        }
      });
    }
  }
  return sets;
}

function setVolumeKg(weightKg: number, reps: number): number {
  const volume: number = weightKg * reps;
  return weightKg > 0 && reps > 0 && Number.isFinite(volume) ? volume : 0;
}

function plateStep(stepKg: number): number {
  return Number.isFinite(stepKg) && stepKg > 0 ? stepKg : DEFAULT_PLATE_STEP_KG;
}

function templateRecommendation(item: TemplateExerciseModel, reason: string): ProgressionRecommendationModel {
  const first: PrescribedSetModel | undefined = item.prescribedSets?.[0];
  return recommendation(first?.weightKg ?? Math.max(item.targetWeightKg, 0),
    first?.reps ?? Math.max(item.targetReps, 1), reason);
}

function recommendation(weightKg: number, reps: number, reason: string,
  isDeload: boolean = false): ProgressionRecommendationModel {
  return { suggestedWeightKg: weightKg, suggestedReps: reps, reason: reason, isDeload: isDeload };
}

function heaviestWeight(sets: PreviousSet[]): number {
  return sets.reduce((weight: number, set: PreviousSet): number =>
    Number.isFinite(set.weightKg) ? Math.max(weight, set.weightKg) : weight, 0);
}

function meetsTarget(sets: PreviousSet[], setCount: number, reps: number): boolean {
  return sets.length >= setCount && sets.every((set: PreviousSet): boolean => set.reps >= reps);
}

function increasedWeight(lastWeight: number, step: number): number {
  const nextWeight: number = WorkoutLogic.roundToPlateIncrement(lastWeight + step, step);
  if (nextWeight > lastWeight) {
    return nextWeight;
  }
  // A tiny step or a very large weight can round back to the same value. Advance one float as Android does.
  const bits: DataView = new DataView(new ArrayBuffer(8));
  bits.setFloat64(0, lastWeight);
  const low: number = bits.getUint32(4);
  bits.setUint32(4, low + 1);
  if (low === 0xffffffff) {
    bits.setUint32(0, bits.getUint32(0) + 1);
  }
  const nextFloat: number = bits.getFloat64(0);
  return Number.isFinite(nextFloat) ? nextFloat : lastWeight;
}

function formatKg(kg: number): string {
  return kg.toFixed(2).replace(/(\.\d*?)0+$/, '$1').replace(/\.$/, '');
}

function linearRecommendation(item: TemplateExerciseModel, latest: PreviousSet[], previous: PreviousSet[] | undefined,
  setCount: number, targetReps: number, step: number): ProgressionRecommendationModel {
  if (latest.length === 0) {
    return templateRecommendation(item, `首次线性计划 · 达标后下次 +${formatKg(step)}kg`);
  }
  const lastWeight: number = heaviestWeight(latest);
  if (meetsTarget(latest, setCount, targetReps)) {
    return recommendation(increasedWeight(lastWeight, step), targetReps, `线性递增 +${formatKg(step)}kg（上次全组达标）`);
  }
  if (previous !== undefined && !meetsTarget(previous, setCount, targetReps)) {
    return recommendation(WorkoutLogic.roundToPlateIncrement(lastWeight * 0.90, step), targetReps,
      '连续2次未达标 · 建议减载 -10% 恢复', true);
  }
  return recommendation(lastWeight, targetReps, `保持 ${formatKg(lastWeight)}kg · 冲击全组 ${targetReps} 次`);
}

function doubleRecommendation(item: TemplateExerciseModel, latest: PreviousSet[], setCount: number,
  repMin: number, step: number): ProgressionRecommendationModel {
  const defaultRepMax: number = repMin + Math.min(4, 2147483647 - repMin);
  const repMax: number = Math.max(repMin, item.repRangeMax ?? defaultRepMax);
  if (latest.length === 0) {
    return templateRecommendation(item, `双重渐进 ${repMin}–${repMax}次 · 满上限后加重`);
  }
  const lastWeight: number = heaviestWeight(latest);
  if (meetsTarget(latest, setCount, repMax)) {
    return recommendation(increasedWeight(lastWeight, step), repMin,
      `双重渐进 · 已达${repMax}次上限，加重 +${formatKg(step)}kg 回落${repMin}次`);
  }
  const reps: number = Math.max(repMin, Math.min(latest[0].reps, repMax - 1) + 1);
  return recommendation(lastWeight, reps, `双重渐进 · 保持 ${formatKg(lastWeight)}kg 冲击 ${repMin}–${repMax} 次`);
}

function percentRecommendation(item: TemplateExerciseModel, history: PreviousSet[][], targetReps: number,
  step: number): ProgressionRecommendationModel {
  const requested: number = item.targetPercent1Rm ?? 0.80;
  const pct: number = Number.isNaN(requested) ? 0.80 : Math.min(1, Math.max(0.40, requested));
  const percent: number = Math.trunc(pct * 100);
  let maxEstimate: number = 0;
  for (const sets of history) {
    for (const set of sets) {
      const estimate: number = WorkoutLogic.estimateOneRepMaxKg(set.weightKg, set.reps);
      if (Number.isFinite(estimate)) {
        maxEstimate = Math.max(maxEstimate, estimate);
      }
    }
  }
  if (maxEstimate <= 0) {
    return templateRecommendation(item, `按 ${percent}% 1RM 计划（首次将自动估算 e1RM）`);
  }
  return recommendation(WorkoutLogic.roundToPlateIncrement(maxEstimate * pct, step), targetReps,
    `按 ${percent}% e1RM(${formatKg(maxEstimate)}kg) 推荐`);
}

export function calculateExercisePrescribedVolumeKg(item: TemplateExerciseModel): number {
  return WorkoutLogic.calculateExercisePrescribedVolumeKg(item);
}

export function calculateTemplatePrescribedVolumeKg(template: WorkoutTemplateModel): number {
  return WorkoutLogic.calculateTemplatePrescribedVolumeKg(template);
}

export function computeNextPrescription(item: TemplateExerciseModel,
  completedSessions: WorkoutSessionModel[]): ProgressionRecommendationModel {
  return WorkoutLogic.computeNextPrescription(item, completedSessions);
}

export function calcSessionVolumeKg(session?: WorkoutSessionModel): number {
  return session === undefined ? 0 : WorkoutLogic.calculateSessionVolumeKg(session);
}

export function estimateOneRm(weightKg: number, reps: number): number {
  return WorkoutLogic.estimateOneRepMaxKg(weightKg, reps);
}

export function formatRestDuration(restSec: number): string {
  return WorkoutLogic.formatRestDuration(restSec);
}
