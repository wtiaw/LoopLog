import type { ExerciseModel, MuscleGroup, WorkoutSessionModel, WorkoutSetModel,
  WorkoutTriggerScope } from '../model/LoopLogModels';
import { BUILT_IN_EXERCISES } from './BuiltInWorkoutSeeds';

export type MuscleRecoveryStatus = 'READY' | 'RECOVERING' | 'RECENT';

export interface PreviousSet {
  setIndex: number;
  weightKg: number;
  reps: number;
}

const HOUR_MS: number = 3600000;
const GROUPS: MuscleGroup[] = ['CHEST', 'BACK', 'LEGS', 'SHOULDERS', 'ARMS', 'CORE', 'CARDIO'];

export class WorkoutLogic {
  static prefillFromLastSession(exerciseId: string, completedSessions: WorkoutSessionModel[]): PreviousSet[] {
    let lastFinishedAt: number = -Infinity;
    let lastSets: PreviousSet[] = [];
    for (const session of completedSessions) {
      const finishedAt: number | undefined = session.finishedAtMs;
      if (finishedAt === undefined || finishedAt <= lastFinishedAt) {
        continue;
      }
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
        if (set.completed && Number.isFinite(set.weightKg) && set.weightKg > 0 && set.reps > 0) {
          volume += set.weightKg * set.reps;
        }
      }
    }
    return volume;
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

export function calcSessionVolumeKg(session?: WorkoutSessionModel): number {
  return session === undefined ? 0 : WorkoutLogic.calculateSessionVolumeKg(session);
}

export function estimateOneRm(weightKg: number, reps: number): number {
  return WorkoutLogic.estimateOneRepMaxKg(weightKg, reps);
}

export function formatRestDuration(restSec: number): string {
  return WorkoutLogic.formatRestDuration(restSec);
}
