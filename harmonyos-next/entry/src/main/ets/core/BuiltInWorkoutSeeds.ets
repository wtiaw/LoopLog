import type { ExerciseModel, MuscleGroup, WorkoutTemplateModel } from '../model/LoopLogModels';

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

export const DEFAULT_PPL_TEMPLATES: WorkoutTemplateModel[] = [
  {
    id: 'push', name: '推日 · 胸 / 肩 / 三头', splitShort: '推',
    exerciseIds: ['barbell-bench-press', 'incline-dumbbell-press', 'dumbbell-shoulder-press',
      'dumbbell-lateral-raise', 'cable-triceps-pushdown'],
  },
  {
    id: 'pull', name: '拉日 · 背 / 后束 / 二头', splitShort: '拉',
    exerciseIds: ['lat-pulldown', 'barbell-row', 'seated-cable-row', 'reverse-pec-deck', 'dumbbell-curl'],
  },
  {
    id: 'legs', name: '腿日 · 下肢 / 核心', splitShort: '腿',
    exerciseIds: ['barbell-back-squat', 'romanian-deadlift', 'seated-leg-curl', 'standing-calf-raise', 'plank'],
  },
];

export function defaultTemplateSetCount(templateId: string | undefined, exerciseId: string): number {
  const template: WorkoutTemplateModel | undefined = DEFAULT_PPL_TEMPLATES.find(
    (item: WorkoutTemplateModel): boolean => item.id === templateId);
  return template?.exerciseIds[3] === exerciseId ? 2 : 3;
}
