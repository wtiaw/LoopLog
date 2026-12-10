export type HabitPresetType = 'STANDARD_BOOL' | 'STANDARD_NUM' | 'HYDRATION' | 'MEDICATION' | 'WORKOUT_LINK';
export type HabitTargetDirection = 'AT_LEAST' | 'AT_MOST';
export type MedSceneTag = 'BEFORE_MEAL' | 'AFTER_MEAL' | 'WITH_MEAL' | 'BEDTIME';
export type WorkoutTriggerScope = 'ANY_WORKOUT' | 'SPECIFIC_TEMPLATE';
export type MuscleGroup = 'CHEST' | 'BACK' | 'LEGS' | 'SHOULDERS' | 'ARMS' | 'CORE' | 'CARDIO';
export type ThemeMode = 'LIGHT' | 'DARK' | 'SYSTEM';
export type TrackFilterMode = 'ALL' | 'HABIT' | 'TRAIN' | 'BODY';

export interface MedItemInput {
  name: string;
  amount: string;
}

export interface MedSlotModel {
  id: string;
  hour: number;
  minute: number;
  sceneTag: MedSceneTag;
  items: MedItemInput[];
  done: boolean;
  actualTime?: string;
  isDue: boolean;
}

export interface WaterLogModel {
  id: string;
  timeText: string;
  ml: number;
  timestampMs: number;
}

export interface WaterCardModel {
  habitId: string;
  todayMl: number;
  targetMl: number;
  steps: number[];
  logs: WaterLogModel[];
}

export interface MedCardModel {
  habitId: string;
  slots: MedSlotModel[];
  courseEndDateIso?: string;
}

export interface HabitItemModel {
  id: string;
  name: string;
  presetType: HabitPresetType;
  freqNum: number;
  freqDen: number;
  reminderCopy: string;
  unit: string;
  targetValue: number;
  targetDirection: HabitTargetDirection;
  quickStep: number;
  pinHomeCard: boolean;
  workoutWeeklyTarget: number;
  workoutTriggerScope: WorkoutTriggerScope;
  workoutRotateTemplates: boolean;
  completedDates: string[];
  todayValue: number;
}

export interface ExerciseModel {
  id: string;
  name: string;
  muscleGroup: MuscleGroup;
  defaultRestSec: number;
  isCustom: boolean;
}

export type ProgressionStrategy = 'CUSTOM' | 'LINEAR' | 'DOUBLE' | 'PERCENT_1RM';

export interface PrescribedSetModel {
  setIndex: number;
  weightKg: number;
  reps: number;
  restSec?: number;
}

export interface TemplateExerciseModel {
  exerciseId: string;
  targetSets: number;
  targetReps: number;
  repRangeMin?: number;
  repRangeMax?: number;
  targetWeightKg: number;
  restSec: number;
  progressionStrategy: ProgressionStrategy;
  incrementStepKg: number;
  targetPercent1Rm?: number;
  prescribedSets?: PrescribedSetModel[];
}

export interface ProgressionRecommendationModel {
  suggestedWeightKg: number;
  suggestedReps: number;
  reason: string;
  isDeload: boolean;
}

export interface WorkoutTemplateModel {
  id: string;
  name: string;
  splitShort: string;
  exerciseIds: string[];
  exercises?: TemplateExerciseModel[];
}

export type PlanScheduleMode = 'FIXED_WEEKLY' | 'ROLLING_CYCLE';

export interface WorkoutPlanSlotModel {
  dayKey: number;
  templateId?: string;
  shortLabel: string;
}

export interface WorkoutPlanModel {
  id: string;
  name: string;
  cadenceBadge: string;
  scienceSummary: string;
  scheduleMode: PlanScheduleMode;
  startDateIso: string;
  slots: WorkoutPlanSlotModel[];
  isCustom: boolean;
  postponedDatesIso: string[];
}

export type ScheduleDayStatus = 'COMPLETED' | 'TODAY_WORKOUT' | 'TODAY_REST' | 'UPCOMING_WORKOUT' | 'REST' | 'MISSED';

export interface ResolvedScheduleDayModel {
  dateIso: string;
  dayLabel: string;
  isToday: boolean;
  isRestDay: boolean;
  templateId?: string;
  shortLabel: string;
  status: ScheduleDayStatus;
}

export interface ActivePlanScheduleSnapshotModel {
  plan: WorkoutPlanModel;
  weekDays: ResolvedScheduleDayModel[];
  todayDay: ResolvedScheduleDayModel;
  nextWorkoutTemplateId?: string;
  nextWorkoutLabel?: string;
}

export interface BuiltInPlanBundleModel {
  plan: WorkoutPlanModel;
  templates: WorkoutTemplateModel[];
}

export interface WorkoutSetModel {
  id: string;
  weightKg: number;
  reps: number;
  completed: boolean;
  prevText: string;
}

export interface WorkoutExerciseLogModel {
  exerciseId: string;
  exerciseName: string;
  restSec: number;
  sets: WorkoutSetModel[];
}

export interface WorkoutSessionModel {
  id: string;
  title: string;
  splitShort: string;
  templateId?: string;
  startedAtMs: number;
  finishedAtMs?: number;
  exercises: WorkoutExerciseLogModel[];
}

export interface BodyMetricModel {
  id: string;
  dateIso: string;
  weightKg: number;
  bodyFatPct?: number;
  source: 'MANUAL' | 'HUAWEI_HEALTH' | 'BLE_SCALE' | 'CSV_IMPORT';
  timestampMs: number;
}

export interface CircumferenceModel {
  waistCm?: number;
  chestCm?: number;
  armCm?: number;
  thighCm?: number;
  updatedAtMs: number;
}

export interface AppSettingsModel {
  themeMode: ThemeMode;
  trainEnabled: boolean;
  bodyEnabled: boolean;
  heightCm: number;
  targetWeightKg: number;
  onboardingCompleted: boolean;
  guideSeen: boolean;
  activeWorkoutPlanRaw?: string;
}

export interface TrackDaySummaryModel {
  dateIso: string;
  habitDoneCount: number;
  habitTotalCount: number;
  workoutSplitShort?: string;
  workoutTitle?: string;
  weightKg?: number;
  bodyFatPct?: number;
}

export interface LoopLogSnapshot {
  todayIso: string;
  settings: AppSettingsModel;
  waterCard?: WaterCardModel;
  medCard?: MedCardModel;
  habits: HabitItemModel[];
  exercises: ExerciseModel[];
  templates: WorkoutTemplateModel[];
  sessions: WorkoutSessionModel[];
  bodyMetrics: BodyMetricModel[];
  circumference?: CircumferenceModel;
  activePlanSchedule?: ActivePlanScheduleSnapshotModel;
}
