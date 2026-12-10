import type { BuiltInPlanBundleModel, ExerciseModel, MuscleGroup, PlanScheduleMode, TemplateExerciseModel,
  WorkoutPlanSlotModel, WorkoutTemplateModel } from '../model/LoopLogModels';

function exercise(id: string, name: string, muscleGroup: MuscleGroup, defaultRestSec: number = 90): ExerciseModel {
  return { id: id, name: name, muscleGroup: muscleGroup, defaultRestSec: defaultRestSec, isCustom: false };
}

export const BUILT_IN_EXERCISES: ExerciseModel[] = [
  exercise('barbell-bench-press', '杠铃卧推', 'CHEST', 120),
  exercise('dumbbell-bench-press', '哑铃卧推', 'CHEST'),
  exercise('incline-dumbbell-press', '上斜哑铃卧推', 'CHEST'),
  exercise('machine-chest-press', '坐姿器械推胸', 'CHEST'),
  exercise('cable-fly', '绳索夹胸', 'CHEST', 60),
  exercise('pec-deck-fly', '蝴蝶机夹胸', 'CHEST', 60),
  exercise('push-up', '俯卧撑', 'CHEST', 60),

  exercise('pull-up', '引体向上', 'BACK', 120),
  exercise('lat-pulldown', '高位下拉', 'BACK'),
  exercise('barbell-row', '杠铃俯身划船', 'BACK', 120),
  exercise('single-arm-dumbbell-row', '单臂哑铃划船', 'BACK'),
  exercise('seated-cable-row', '坐姿绳索划船', 'BACK'),
  exercise('chest-supported-row', '胸托划船', 'BACK'),
  exercise('straight-arm-pulldown', '直臂下压', 'BACK', 60),

  exercise('barbell-back-squat', '杠铃深蹲', 'LEGS', 120),
  exercise('goblet-squat', '高脚杯深蹲', 'LEGS'),
  exercise('leg-press', '腿举', 'LEGS', 120),
  exercise('romanian-deadlift', '罗马尼亚硬拉', 'LEGS', 120),
  exercise('bulgarian-split-squat', '保加利亚分腿蹲', 'LEGS'),
  exercise('barbell-hip-thrust', '杠铃臀推', 'LEGS', 120),
  exercise('leg-extension', '坐姿腿屈伸', 'LEGS', 60),
  exercise('seated-leg-curl', '坐姿腿弯举', 'LEGS', 60),
  exercise('standing-calf-raise', '站姿提踵', 'LEGS', 60),

  exercise('barbell-overhead-press', '杠铃推举', 'SHOULDERS', 120),
  exercise('dumbbell-shoulder-press', '坐姿哑铃推肩', 'SHOULDERS'),
  exercise('dumbbell-lateral-raise', '哑铃侧平举', 'SHOULDERS', 60),
  exercise('reverse-pec-deck', '反向蝴蝶机飞鸟', 'SHOULDERS', 60),
  exercise('face-pull', '绳索面拉', 'SHOULDERS', 60),

  exercise('dumbbell-curl', '哑铃弯举', 'ARMS', 60),
  exercise('hammer-curl', '哑铃锤式弯举', 'ARMS', 60),
  exercise('ez-bar-curl', '曲杆弯举', 'ARMS', 60),
  exercise('cable-triceps-pushdown', '绳索三头下压', 'ARMS', 60),
  exercise('overhead-triceps-extension', '过顶绳索臂屈伸', 'ARMS', 60),
  exercise('parallel-bar-dip', '双杠臂屈伸', 'ARMS'),

  exercise('plank', '平板支撑', 'CORE', 60),
  exercise('side-plank', '侧平板支撑', 'CORE', 60),
  exercise('dead-bug', '死虫式', 'CORE', 60),
  exercise('hanging-knee-raise', '悬垂举膝', 'CORE', 60),
  exercise('cable-crunch', '绳索卷腹', 'CORE', 60),
  exercise('ab-wheel-rollout', '健腹轮滚动', 'CORE', 60),

  exercise('treadmill-running', '跑步机跑步', 'CARDIO', 60),
  exercise('stationary-bike', '室内单车', 'CARDIO', 60),
  exercise('rowing-ergometer', '划船机', 'CARDIO', 60),
  exercise('elliptical', '椭圆机', 'CARDIO', 60),
  exercise('jump-rope', '跳绳', 'CARDIO', 60),
];

function template(id: string, name: string, splitShort: string, exercises: TemplateExerciseModel[]): WorkoutTemplateModel {
  return { id: id, name: name, splitShort: splitShort,
    exerciseIds: exercises.map((item: TemplateExerciseModel): string => item.exerciseId), exercises: exercises };
}

function linear(exerciseId: string, weightKg: number, reps: number = 5, sets: number = 3,
  restSec: number = 120, stepKg: number = 2.5): TemplateExerciseModel {
  return { exerciseId: exerciseId, targetSets: sets, targetReps: reps, targetWeightKg: weightKg,
    restSec: restSec, progressionStrategy: 'LINEAR', incrementStepKg: stepKg };
}

function doubleProgression(exerciseId: string, weightKg: number, reps: number = 8, repMax: number = 12,
  sets: number = 3, restSec: number = 60, stepKg: number = 2.5): TemplateExerciseModel {
  return { exerciseId: exerciseId, targetSets: sets, targetReps: reps, repRangeMin: reps, repRangeMax: repMax,
    targetWeightKg: weightKg, restSec: restSec, progressionStrategy: 'DOUBLE', incrementStepKg: stepKg };
}

const push: WorkoutTemplateModel = template('push', '推日 · 胸 / 肩 / 三头', '推', [
  linear('barbell-bench-press', 20),
  doubleProgression('incline-dumbbell-press', 10, 8, 12, 3, 90),
  doubleProgression('dumbbell-shoulder-press', 7.5, 8, 12, 3, 90),
  doubleProgression('dumbbell-lateral-raise', 5, 12, 16, 2),
  doubleProgression('cable-triceps-pushdown', 12.5, 10, 14),
]);
const pull: WorkoutTemplateModel = template('pull', '拉日 · 背 / 后束 / 二头', '拉', [
  doubleProgression('lat-pulldown', 25, 8, 12, 3, 90),
  linear('barbell-row', 25),
  doubleProgression('seated-cable-row', 20, 8, 12, 3, 90),
  doubleProgression('reverse-pec-deck', 12.5, 12, 16, 2),
  doubleProgression('dumbbell-curl', 7.5, 10, 14),
]);
const legs: WorkoutTemplateModel = template('legs', '腿日 · 下肢 / 核心', '腿', [
  linear('barbell-back-squat', 25),
  linear('romanian-deadlift', 25, 6),
  doubleProgression('seated-leg-curl', 15, 10, 14),
  doubleProgression('standing-calf-raise', 10, 12, 16, 2),
  doubleProgression('cable-crunch', 12.5, 10, 14),
]);

const fullBodyA: WorkoutTemplateModel = template('fb_a', '全身 A · 蹲/推/拉', '全A', [
  linear('barbell-back-squat', 20),
  linear('barbell-bench-press', 20),
  doubleProgression('lat-pulldown', 20, 8, 12, 3, 90),
  doubleProgression('seated-leg-curl', 15, 10, 14, 2),
  doubleProgression('cable-crunch', 10, 10, 15, 2),
]);
const fullBodyB: WorkoutTemplateModel = template('fb_b', '全身 B · 铰链/推举/划船', '全B', [
  linear('romanian-deadlift', 25, 6),
  linear('barbell-overhead-press', 15),
  doubleProgression('seated-cable-row', 20, 8, 12, 3, 90),
  doubleProgression('leg-press', 40, 10, 14, 2, 90),
  doubleProgression('incline-dumbbell-press', 7.5, 8, 12, 2, 90),
]);
const fullBodyC: WorkoutTemplateModel = template('fb_c', '全身 C · 单腿/胸背/手臂', '全C', [
  linear('bulgarian-split-squat', 5, 8, 3, 90, 1),
  linear('dumbbell-bench-press', 10, 6, 3, 90),
  doubleProgression('chest-supported-row', 15, 8, 12, 3, 90),
  doubleProgression('dumbbell-curl', 5, 10, 14, 2, 60, 1),
  doubleProgression('cable-triceps-pushdown', 10, 10, 14, 2),
]);
const upperAExercises: TemplateExerciseModel[] = [
  linear('barbell-bench-press', 25),
  linear('barbell-row', 25, 6),
  doubleProgression('lat-pulldown', 25, 8, 12, 3, 90),
  doubleProgression('dumbbell-lateral-raise', 5, 12, 16, 2, 60, 1),
  doubleProgression('cable-triceps-pushdown', 12.5, 10, 14),
];
const lowerAExercises: TemplateExerciseModel[] = [
  linear('barbell-back-squat', 25),
  linear('romanian-deadlift', 30, 6),
  doubleProgression('leg-press', 45, 10, 14, 3, 90),
  doubleProgression('seated-leg-curl', 15, 10, 14),
  doubleProgression('standing-calf-raise', 10, 12, 16),
];
const upperA: WorkoutTemplateModel = template('ul_upper_a', '上肢 A · 水平推拉', '上A', upperAExercises);
const lowerA: WorkoutTemplateModel = template('ul_lower_a', '下肢 A · 深蹲与腿后侧', '下A', lowerAExercises);
const upperB: WorkoutTemplateModel = template('ul_upper_b', '上肢 B · 垂直推拉', '上B', [
  linear('barbell-overhead-press', 20),
  doubleProgression('lat-pulldown', 25, 8, 12, 3, 90),
  doubleProgression('incline-dumbbell-press', 10, 8, 12, 3, 90),
  doubleProgression('chest-supported-row', 15, 8, 12, 3, 90),
  doubleProgression('hammer-curl', 7.5, 10, 14, 3, 60, 1),
]);
const lowerB: WorkoutTemplateModel = template('ul_lower_b', '下肢 B · 臀推与单腿', '下B', [
  linear('barbell-hip-thrust', 30, 6),
  doubleProgression('bulgarian-split-squat', 7.5, 8, 12, 3, 90, 1),
  doubleProgression('leg-extension', 15, 10, 14),
  doubleProgression('seated-leg-curl', 15, 10, 14),
  doubleProgression('cable-crunch', 12.5, 10, 15),
]);

export const DEFAULT_PPL_TEMPLATES: WorkoutTemplateModel[] = [push, pull, legs,
  template('upper', upperA.name, '上', upperAExercises),
  template('lower', lowerA.name, '下', lowerAExercises),
];

const upperLowerTemplates: WorkoutTemplateModel[] = [upperA, lowerA, upperB, lowerB];

function planSlots(templates: (WorkoutTemplateModel | undefined)[], firstDayKey: number): WorkoutPlanSlotModel[] {
  return templates.map((item: WorkoutTemplateModel | undefined, index: number): WorkoutPlanSlotModel => {
    return { dayKey: firstDayKey + index, templateId: item?.id, shortLabel: item?.splitShort ?? '休' };
  });
}

function bundle(id: string, name: string, cadenceBadge: string, scienceSummary: string, scheduleMode: PlanScheduleMode,
  startDateIso: string, slots: WorkoutPlanSlotModel[], templates: WorkoutTemplateModel[]): BuiltInPlanBundleModel {
  return { plan: { id: id, name: name, cadenceBadge: cadenceBadge, scienceSummary: scienceSummary,
    scheduleMode: scheduleMode, startDateIso: startDateIso, slots: slots, isCustom: false, postponedDatesIso: [] },
    templates: templates };
}

const pplUpperLowerSlots: WorkoutPlanSlotModel[] = planSlots([push, pull, legs, undefined, upperA, lowerA, undefined], 1);
pplUpperLowerSlots[4].shortLabel = '上';
pplUpperLowerSlots[5].shortLabel = '下';

export const BUILT_IN_PLAN_BUNDLES: BuiltInPlanBundleModel[] = [
  bundle('plan_3x_fullbody', '一周 3 练 · 全身分化', '一周 3 练',
    'ACSM 推荐新手与时间紧凑方案：每肌群每周 3 次刺激，间隔 ≥48h 充分恢复', 'FIXED_WEEKLY', '',
    planSlots([fullBodyA, undefined, fullBodyB, undefined, fullBodyC, undefined, undefined], 1),
    [fullBodyA, fullBodyB, fullBodyC]),
  bundle('plan_4x_upper_lower', '一周 4 练 · 上下肢分化', '一周 4 练',
    'Schoenfeld 肌肥大黄金配比：每肌群每周 2 练、上下肢错开保护神经系统恢复', 'FIXED_WEEKLY', '',
    planSlots([upperA, lowerA, undefined, upperB, lowerB, undefined, undefined], 1), upperLowerTemplates),
  bundle('plan_1on1off_ul', '练一休一 · 滚动循环', '练一休一',
    '不绑定星期几，练一天休一天；关节与中枢神经恢复充分，适合自然健身长期坚持', 'ROLLING_CYCLE', '1970-01-05',
    planSlots([upperA, undefined, lowerA, undefined, upperB, undefined, lowerB, undefined], 0), upperLowerTemplates),
  bundle('plan_5x_ppl_ul', '一周 5 练 · 推拉腿+上下肢', '一周 5 练',
    '进阶高容量方案：每肌群每周累积 14–20 有效组，分散至 5 次 60 分钟内训练', 'FIXED_WEEKLY', '',
    pplUpperLowerSlots, [push, pull, legs, upperA, lowerA]),
];

export function defaultTemplateSetCount(templateId: string | undefined, exerciseId: string): number {
  const template: WorkoutTemplateModel | undefined = DEFAULT_PPL_TEMPLATES.find(
    (item: WorkoutTemplateModel): boolean => item.id === templateId);
  return template?.exercises?.find((item: TemplateExerciseModel): boolean => item.exerciseId === exerciseId)
    ?.targetSets ?? 3;
}
