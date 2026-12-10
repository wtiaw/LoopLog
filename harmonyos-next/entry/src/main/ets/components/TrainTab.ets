import { curves, LengthMetrics } from '@kit.ArkUI';
import {
  ActivePlanScheduleSnapshotModel,
  BuiltInPlanBundleModel,
  ExerciseModel,
  HabitItemModel,
  LoopLogSnapshot,
  MuscleGroup,
  PlanScheduleMode,
  PrescribedSetModel,
  ProgressionRecommendationModel,
  ProgressionStrategy,
  ResolvedScheduleDayModel,
  TemplateExerciseModel,
  WorkoutExerciseLogModel,
  WorkoutPlanModel,
  WorkoutPlanSlotModel,
  WorkoutSessionModel,
  WorkoutSetModel,
  WorkoutTemplateModel,
} from '../model/LoopLogModels';
import { LoopLogStore } from '../data/LoopLogStore';
import { BUILT_IN_PLAN_BUNDLES } from '../core/BuiltInWorkoutSeeds';
import {
  PreviousSet,
  WorkoutLogic,
  calcSessionVolumeKg,
  estimateOneRm,
  formatRestDuration,
} from '../core/WorkoutLogic';
import {
  formatElapsedMmSs,
  formatTodayHeaderDate,
  getPalette,
  muscleGroupLabel,
  WARM_CARD_RADIUS,
  WARM_HEADER_HEIGHT,
  WARM_INPUT_RADIUS,
  WARM_LARGE_RADIUS,
  WarmPalette,
} from '../theme/WarmSoftTheme';

type RecoveryLevel = 'READY' | 'RECOVERING' | 'RECENT';

interface MuscleRecoveryItem {
  group: MuscleGroup;
  label: string;
  statusText: string;
  level: RecoveryLevel;
}

interface DayPillVisual {
  bg: string;
  border: string;
  borderWidth: number;
  top: string;
  bottom: string;
}

interface TemplateExercisePreviewRow {
  key: string;
  name: string;
  summary: string;
}

interface PrescribedSetDraft {
  id: string;
  weightText: string;
  repsText: string;
}

interface TemplateExerciseDraft {
  key: string;
  exerciseId: string;
  exerciseName: string;
  muscleLabel: string;
  weightText: string;
  repsText: string;
  setsText: string;
  restSecText: string;
  progressionStrategy: ProgressionStrategy;
  incrementStepKg: number;
  repMaxText: string;
  targetPercent1Rm: number;
  isCustomSetsExpanded: boolean;
  customSets: PrescribedSetDraft[];
  originalPrescription?: TemplateExerciseModel;
  wasReplaced?: boolean;
}

interface ExerciseSwapTarget {
  mode: 'LIVE_SWAP' | 'TEMPLATE_SWAP';
  index: number;
  exerciseName: string;
  preferredMuscleGroup?: MuscleGroup;
  excludeExerciseId?: string;
}

interface StrategyOption {
  strategy: ProgressionStrategy;
  label: string;
}

interface CyclePresetOption {
  label: string;
  onDays: number;
  offDays: number;
}

interface PlanSheetTabOption {
  index: number;
  label: string;
}

interface PlanCustomSlotRow {
  index: number;
  dayTitle: string;
  templateId: string;
  templateName: string;
  splitShort: string;
}

const MUSCLE_GROUPS: MuscleGroup[] = ['CHEST', 'BACK', 'LEGS', 'SHOULDERS', 'ARMS', 'CORE', 'CARDIO'];
const RECOVERY_GROUPS: MuscleGroup[] = ['CHEST', 'BACK', 'LEGS', 'SHOULDERS', 'ARMS', 'CORE'];
const SPLIT_OPTIONS: string[] = ['推', '拉', '腿', '上', '下', '全', '力'];
const CUSTOM_REST_OPTIONS: number[] = [60, 75, 90, 120, 150];
const PROGRESSION_STEPS_ALL: number[] = [1.25, 2.5, 5];
const PROGRESSION_STEPS_PERCENT: number[] = [1.25, 2.5];
const PERCENT_1RM_OPTIONS: number[] = [0.70, 0.75, 0.80, 0.85];
const WEEKDAY_FULL_LABELS: string[] = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];
const WEEKDAY_SHORT_LABELS: string[] = ['一', '二', '三', '四', '五', '六', '日'];
const PLAN_PREVIEW_CHIPS: string[] = ['一周 3 练 · 全身', '一周 4 练 · 上下肢', '练一休一 · 滚动循环', '一周 5 练'];
const PLAN_SHEET_TABS: PlanSheetTabOption[] = [
  { index: 0, label: '科学计划' },
  { index: 1, label: '自定义排期' },
];
const STRATEGY_OPTIONS: StrategyOption[] = [
  { strategy: 'CUSTOM', label: '自定义' },
  { strategy: 'LINEAR', label: '线性渐进' },
  { strategy: 'DOUBLE', label: '双重渐进' },
  { strategy: 'PERCENT_1RM', label: '%1RM' },
];
const CYCLE_PRESETS: CyclePresetOption[] = [
  { label: '练一休一', onDays: 1, offDays: 1 },
  { label: '练二休一', onDays: 2, offDays: 1 },
  { label: '练三休一', onDays: 3, offDays: 1 },
];

function sanitizeDecimalInput(raw: string): string {
  let out: string = '';
  let hasDot: boolean = false;
  for (let i: number = 0; i < raw.length; i++) {
    const ch: string = raw.charAt(i);
    if (ch >= '0' && ch <= '9') {
      out += ch;
    } else if (ch === '.' && !hasDot) {
      hasDot = true;
      if (out.length === 0) {
        out = '0';
      }
      out += '.';
    }
    if (out.length >= 6) {
      break;
    }
  }
  return out;
}

function sanitizeIntegerInput(raw: string): string {
  let out: string = '';
  for (let i: number = 0; i < raw.length; i++) {
    const ch: string = raw.charAt(i);
    if (ch >= '0' && ch <= '9') {
      out += ch;
      if (out.length >= 4) {
        break;
      }
    }
  }
  return out;
}

function formatCompactKg(kg: number): string {
  if (!Number.isFinite(kg) || kg <= 0) {
    return '';
  }
  return kg.toFixed(2).replace(/(\.\d*?)0+$/, '$1').replace(/\.$/, '');
}

function formatStepKgLabel(stepKg: number): string {
  const rounded: number = Math.round(stepKg);
  if (Math.abs(stepKg - rounded) < 0.01) {
    return rounded.toString();
  }
  return stepKg.toFixed(2).replace(/(\.\d*?)0+$/, '$1').replace(/\.$/, '');
}

function formatVolumeKgText(kg: number): string {
  if (!Number.isFinite(kg) || kg <= 0) {
    return '0 kg';
  }
  const rounded: number = Math.round(kg);
  if (Math.abs(kg - rounded) < 0.05) {
    return `${rounded} kg`;
  }
  return `${kg.toFixed(1)} kg`;
}

function withHexAlpha(hex: string, alphaHex: string): string {
  if (hex.startsWith('#') && hex.length === 7) {
    return `#${alphaHex}${hex.slice(1)}`;
  }
  return hex;
}

function strategyBadgeLabel(strategy: ProgressionStrategy): string {
  switch (strategy) {
    case 'DOUBLE':
      return '双重渐进';
    case 'LINEAR':
      return '线性渐进';
    case 'PERCENT_1RM':
      return '%1RM';
    case 'CUSTOM':
      return '自定义';
  }
}

function draftEffectiveSetCount(draft: TemplateExerciseDraft): number {
  if (draft.customSets.length > 0) {
    return draft.customSets.length;
  }
  const parsed: number = parseInt(draft.setsText, 10);
  return isNaN(parsed) || parsed < 0 ? 0 : parsed;
}

function computeDraftVolumeKg(draft: TemplateExerciseDraft): number {
  if (draft.customSets.length > 0) {
    let total: number = 0;
    for (let i: number = 0; i < draft.customSets.length; i++) {
      const s: PrescribedSetDraft = draft.customSets[i];
      const w: number = parseFloat(s.weightText);
      const r: number = parseInt(s.repsText, 10);
      if (Number.isFinite(w) && w > 0 && !isNaN(r) && r > 0) {
        total += w * r;
      }
    }
    return total;
  }
  const w: number = parseFloat(draft.weightText);
  const r: number = parseInt(draft.repsText, 10);
  const s: number = parseInt(draft.setsText, 10);
  if (!Number.isFinite(w) || w <= 0 || isNaN(r) || r <= 0 || isNaN(s) || s <= 0) {
    return 0;
  }
  return w * r * s;
}

function readTemplateExerciseDraft(draft: TemplateExerciseDraft): TemplateExerciseModel {
  const parsedW: number = parseFloat(draft.weightText);
  const safeW: number = Number.isFinite(parsedW) && parsedW >= 0 ? parsedW : 0;
  const parsedR: number = parseInt(draft.repsText, 10);
  const safeR: number = !isNaN(parsedR) && parsedR >= 1 ? parsedR : 8;
  const parsedS: number = parseInt(draft.setsText, 10);
  const safeS: number = !isNaN(parsedS) && parsedS >= 1 ? parsedS : 3;
  const parsedRest: number = parseInt(draft.restSecText, 10);
  const safeRest: number = !isNaN(parsedRest) && parsedRest >= 0 ? parsedRest : 90;

  let prescribedSets: PrescribedSetModel[] | undefined = undefined;
  if (draft.customSets.length > 0) {
    prescribedSets = [];
    for (let i: number = 0; i < draft.customSets.length; i++) {
      const item: PrescribedSetDraft = draft.customSets[i];
      const sw: number = parseFloat(item.weightText);
      const sr: number = parseInt(item.repsText, 10);
      prescribedSets.push({
        setIndex: i,
        weightKg: Number.isFinite(sw) && sw >= 0 ? sw : 0,
        reps: !isNaN(sr) && sr >= 1 ? sr : 1,
      });
    }
  }

  const effectiveSets: number = prescribedSets !== undefined ? prescribedSets.length : safeS;
  const effectiveWeight: number = prescribedSets !== undefined && prescribedSets.length > 0
    ? prescribedSets[0].weightKg
    : safeW;
  const effectiveReps: number = prescribedSets !== undefined && prescribedSets.length > 0
    ? prescribedSets[0].reps
    : safeR;

  let repRangeMin: number | undefined = undefined;
  let repRangeMax: number | undefined = undefined;
  if (draft.progressionStrategy === 'DOUBLE') {
    repRangeMin = effectiveReps;
    const parsedMax: number = parseInt(draft.repMaxText, 10);
    repRangeMax = !isNaN(parsedMax) ? Math.max(effectiveReps, parsedMax) : effectiveReps + 4;
  }

  let targetPercent1Rm: number | undefined = undefined;
  if (draft.progressionStrategy === 'PERCENT_1RM') {
    targetPercent1Rm = Math.min(1.0, Math.max(0.40, draft.targetPercent1Rm));
  }

  return {
    exerciseId: draft.exerciseId,
    targetSets: effectiveSets,
    targetReps: effectiveReps,
    repRangeMin: repRangeMin,
    repRangeMax: repRangeMax,
    targetWeightKg: effectiveWeight,
    restSec: safeRest,
    progressionStrategy: draft.progressionStrategy,
    incrementStepKg: draft.incrementStepKg,
    targetPercent1Rm: targetPercent1Rm,
    prescribedSets: prescribedSets,
  };
}

function templateExerciseToDraft(
  item: TemplateExerciseModel,
  key: string,
  name: string,
  muscleLabel: string,
): TemplateExerciseDraft {
  const customSets: PrescribedSetDraft[] = [];
  if (item.prescribedSets !== undefined && item.prescribedSets.length > 0) {
    for (let i: number = 0; i < item.prescribedSets.length; i++) {
      const ps: PrescribedSetModel = item.prescribedSets[i];
      customSets.push({
        id: `${key}_set_${i}`,
        weightText: formatCompactKg(ps.weightKg),
        repsText: Math.max(1, ps.reps).toString(),
      });
    }
  }
  const safeReps: number = Math.max(1, item.targetReps);
  const safeSets: number = Math.max(1, item.targetSets);
  const safeRepMax: number = item.repRangeMax !== undefined ? Math.max(safeReps, item.repRangeMax) : safeReps + 4;
  return {
    key: key,
    exerciseId: item.exerciseId,
    exerciseName: name,
    muscleLabel: muscleLabel,
    weightText: formatCompactKg(item.targetWeightKg),
    repsText: safeReps.toString(),
    setsText: safeSets.toString(),
    restSecText: Math.max(0, item.restSec).toString(),
    progressionStrategy: item.progressionStrategy,
    incrementStepKg: item.incrementStepKg > 0 ? item.incrementStepKg : 2.5,
    repMaxText: safeRepMax.toString(),
    targetPercent1Rm: item.targetPercent1Rm ?? 0.80,
    isCustomSetsExpanded: false,
    customSets: customSets,
    originalPrescription: item,
  };
}

function draftToTemplateExercise(draft: TemplateExerciseDraft): TemplateExerciseModel {
  const model: TemplateExerciseModel = readTemplateExerciseDraft(draft);
  const original: TemplateExerciseModel | undefined = draft.originalPrescription;
  if (!draft.wasReplaced || original === undefined) {
    return model;
  }

  // Keep stored prescription values where the corresponding editor values have not changed.
  const baseline: TemplateExerciseDraft = templateExerciseToDraft(original, draft.key, '', '');
  const baselineModel: TemplateExerciseModel = readTemplateExerciseDraft(baseline);
  const keepsCustomSets: boolean = draft.customSets.length === baseline.customSets.length &&
    draft.customSets.every((set: PrescribedSetDraft, index: number): boolean =>
      set.weightText === baseline.customSets[index].weightText && set.repsText === baseline.customSets[index].repsText);
  model.targetSets = model.targetSets === baselineModel.targetSets ? original.targetSets : model.targetSets;
  model.targetReps = model.targetReps === baselineModel.targetReps ? original.targetReps : model.targetReps;
  model.targetWeightKg = model.targetWeightKg === baselineModel.targetWeightKg
    ? original.targetWeightKg
    : model.targetWeightKg;
  model.restSec = model.restSec === baselineModel.restSec ? original.restSec : model.restSec;
  model.incrementStepKg = model.incrementStepKg === baselineModel.incrementStepKg
    ? original.incrementStepKg
    : model.incrementStepKg;
  if (model.progressionStrategy === baselineModel.progressionStrategy) {
    model.repRangeMin = model.repRangeMin === baselineModel.repRangeMin ? original.repRangeMin : model.repRangeMin;
    model.repRangeMax = model.repRangeMax === baselineModel.repRangeMax ? original.repRangeMax : model.repRangeMax;
    model.targetPercent1Rm = model.targetPercent1Rm === baselineModel.targetPercent1Rm
      ? original.targetPercent1Rm
      : model.targetPercent1Rm;
  }
  model.prescribedSets = keepsCustomSets ? original.prescribedSets : model.prescribedSets;
  return model;
}

@Component
struct LiveSetRowView {
  @Prop setItem: WorkoutSetModel;
  @Prop setNumber: number = 1;
  @Prop restSec: number = 90;
  @Prop isDark: boolean = false;
  onUpdateSet: (weightKg: number, reps: number, completed: boolean, triggerRest: boolean) => void =
    (): void => {};

  @State weightText: string = '';
  @State repsText: string = '';
  @State checkScale: number = 1.0;

  aboutToAppear(): void {
    this.weightText = formatCompactKg(this.setItem.weightKg);
    this.repsText = this.setItem.reps > 0 ? this.setItem.reps.toString() : '';
  }

  private getPalette(): WarmPalette {
    return getPalette(this.isDark);
  }

  private parsePrevAndApply(): void {
    const raw: string = this.setItem.prevText.trim();
    if (raw.length === 0 || raw === '—') {
      return;
    }
    const parts: string[] = raw.split('×');
    if (parts.length !== 2) {
      return;
    }
    const pw: string = parts[0].trim();
    const pr: string = parts[1].trim();
    const wNum: number = parseFloat(pw);
    const rNum: number = parseInt(pr, 10);
    if (!isNaN(wNum) && !isNaN(rNum)) {
      this.weightText = pw;
      this.repsText = pr;
      this.onUpdateSet(wNum, rNum, this.setItem.completed, false);
    }
  }

  private parsedWeight(): number {
    const n: number = parseFloat(this.weightText);
    return isNaN(n) || n < 0 ? 0 : n;
  }

  private parsedReps(): number {
    const n: number = parseInt(this.repsText, 10);
    return isNaN(n) || n < 0 ? 0 : n;
  }

  private toggleComplete(): void {
    const nextDone: boolean = !this.setItem.completed;
    if (nextDone) {
      this.checkScale = 0.85;
      this.getUIContext().animateTo(
        { duration: 300, curve: curves.springMotion(0.32, 0.56) },
        (): void => {
          this.checkScale = 1.0;
        },
      );
    }
    this.onUpdateSet(this.parsedWeight(), this.parsedReps(), nextDone, nextDone);
  }

  build() {
    Row({ space: 6 }) {
      Text(this.setNumber.toString())
        .width(28)
        .textAlign(TextAlign.Center)
        .fontSize(13)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.setItem.completed ? this.getPalette().habit : this.getPalette().textSecondary)

      Text(this.setItem.prevText.length > 0 ? this.setItem.prevText : '—')
        .width(66)
        .textAlign(TextAlign.Center)
        .fontSize(11)
        .fontColor(this.setItem.completed ? this.getPalette().habit : this.getPalette().textMuted)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .padding({ top: 5, bottom: 5 })
        .borderRadius(8)
        .onClick((): void => {
          this.parsePrevAndApply();
        })

      TextInput({ text: this.weightText, placeholder: '0' })
        .layoutWeight(1)
        .height(34)
        .padding({ left: 4, right: 4 })
        .textAlign(TextAlign.Center)
        .fontSize(13)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.getPalette().textPrimary)
        .placeholderColor(this.getPalette().textMuted)
        .borderRadius(10)
        .backgroundColor(this.isDark ? this.getPalette().canvas : this.getPalette().surface)
        .border({ width: 1, color: this.getPalette().borderSubtle })
        .type(InputType.NUMBER_DECIMAL)
        .onChange((val: string): void => {
          const clean: string = sanitizeDecimalInput(val);
          this.weightText = clean;
          const wNum: number = parseFloat(clean);
          this.onUpdateSet(isNaN(wNum) ? 0 : wNum, this.parsedReps(), this.setItem.completed, false);
        })

      TextInput({ text: this.repsText, placeholder: '0' })
        .layoutWeight(0.85)
        .height(34)
        .padding({ left: 4, right: 4 })
        .textAlign(TextAlign.Center)
        .fontSize(13)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.getPalette().textPrimary)
        .placeholderColor(this.getPalette().textMuted)
        .borderRadius(10)
        .backgroundColor(this.isDark ? this.getPalette().canvas : this.getPalette().surface)
        .border({ width: 1, color: this.getPalette().borderSubtle })
        .type(InputType.Number)
        .onChange((val: string): void => {
          const clean: string = sanitizeIntegerInput(val);
          this.repsText = clean;
          const rNum: number = parseInt(clean, 10);
          this.onUpdateSet(this.parsedWeight(), isNaN(rNum) ? 0 : rNum, this.setItem.completed, false);
        })

      Stack({ alignContent: Alignment.Center }) {
        Text('✓')
          .fontSize(14)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.setItem.completed ? this.getPalette().onAccent : this.getPalette().textMuted)
      }
      .width(48)
      .height(30)
      .borderRadius(999)
      .backgroundColor(this.setItem.completed
        ? this.getPalette().habit
        : (this.isDark ? this.getPalette().floatingBar : this.getPalette().surfaceMuted))
      .scale({ x: this.checkScale, y: this.checkScale })
      .onClick((): void => {
        this.toggleComplete();
      })
    }
    .width('100%')
    .padding({ left: 6, right: 6, top: 6, bottom: 6 })
    .borderRadius(14)
    .backgroundColor(this.setItem.completed
      ? this.getPalette().habitSoft
      : (this.isDark ? this.getPalette().surfaceMuted : this.getPalette().canvas))
  }
}

@Component
struct CustomSetRowView {
  @Prop setDraft: PrescribedSetDraft;
  @Prop setNumber: number = 1;
  @Prop canDelete: boolean = false;
  @Prop isDark: boolean = false;
  onChangeSet: (weightText: string, repsText: string) => void = (): void => {};
  onDeleteSet: () => void = (): void => {};

  @State weightText: string = '';
  @State repsText: string = '';

  aboutToAppear(): void {
    this.weightText = this.setDraft.weightText;
    this.repsText = this.setDraft.repsText;
  }

  private getPalette(): WarmPalette {
    return getPalette(this.isDark);
  }

  build() {
    Row({ space: 6 }) {
      Text(`第${this.setNumber}组`)
        .width(42)
        .fontSize(11)
        .fontColor(this.getPalette().textSecondary)

      TextInput({ text: this.weightText, placeholder: 'kg' })
        .layoutWeight(1)
        .height(32)
        .padding({ left: 4, right: 4 })
        .textAlign(TextAlign.Center)
        .fontSize(13)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.getPalette().textPrimary)
        .placeholderColor(this.getPalette().textMuted)
        .borderRadius(10)
        .backgroundColor(this.getPalette().surface)
        .border({ width: 1, color: this.getPalette().borderSubtle })
        .type(InputType.NUMBER_DECIMAL)
        .onChange((val: string): void => {
          const clean: string = sanitizeDecimalInput(val);
          this.weightText = clean;
          this.onChangeSet(clean, this.repsText);
        })

      Text('×')
        .fontSize(12)
        .fontColor(this.getPalette().textMuted)

      TextInput({ text: this.repsText, placeholder: '次' })
        .layoutWeight(0.85)
        .height(32)
        .padding({ left: 4, right: 4 })
        .textAlign(TextAlign.Center)
        .fontSize(13)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.getPalette().textPrimary)
        .placeholderColor(this.getPalette().textMuted)
        .borderRadius(10)
        .backgroundColor(this.getPalette().surface)
        .border({ width: 1, color: this.getPalette().borderSubtle })
        .type(InputType.Number)
        .onChange((val: string): void => {
          const clean: string = sanitizeIntegerInput(val);
          this.repsText = clean;
          this.onChangeSet(this.weightText, clean);
        })

      if (this.canDelete) {
        Stack({ alignContent: Alignment.Center }) {
          Text('×')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.getPalette().textSecondary)
        }
        .width(24)
        .height(24)
        .borderRadius(999)
        .backgroundColor(this.getPalette().surfaceMuted)
        .onClick((): void => {
          this.onDeleteSet();
        })
      } else {
        Row().width(24).height(24)
      }
    }
    .width('100%')
  }
}

@Component
struct TemplateExerciseEditorCard {
  @Prop draft: TemplateExerciseDraft;
  @Prop index: number = 0;
  @Prop isDark: boolean = false;
  onUpdate: (updated: TemplateExerciseDraft) => void = (): void => {};
  onRemove: () => void = (): void => {};
  onReplace: () => void = (): void => {};

  @State weightText: string = '';
  @State repsText: string = '8';
  @State setsText: string = '3';
  @State restSecText: string = '90';
  @State repMaxText: string = '12';
  private customSetSeq: number = 0;

  aboutToAppear(): void {
    this.weightText = this.draft.weightText;
    this.repsText = this.draft.repsText;
    this.setsText = this.draft.setsText;
    this.restSecText = this.draft.restSecText;
    this.repMaxText = this.draft.repMaxText;
    this.customSetSeq = this.draft.customSets.length;
  }

  private getPalette(): WarmPalette {
    return getPalette(this.isDark);
  }

  private emitUpdated(
    progressionStrategy: ProgressionStrategy,
    incrementStepKg: number,
    targetPercent1Rm: number,
    isCustomSetsExpanded: boolean,
    customSets: PrescribedSetDraft[],
  ): void {
    this.onUpdate({
      key: this.draft.key,
      exerciseId: this.draft.exerciseId,
      exerciseName: this.draft.exerciseName,
      muscleLabel: this.draft.muscleLabel,
      weightText: this.weightText,
      repsText: this.repsText,
      setsText: this.setsText,
      restSecText: this.restSecText,
      progressionStrategy: progressionStrategy,
      incrementStepKg: incrementStepKg,
      repMaxText: this.repMaxText,
      targetPercent1Rm: targetPercent1Rm,
      isCustomSetsExpanded: isCustomSetsExpanded,
      customSets: customSets,
      originalPrescription: this.draft.originalPrescription,
      wasReplaced: this.draft.wasReplaced,
    });
  }

  private toggleCustomSets(): void {
    if (this.draft.isCustomSetsExpanded) {
      this.emitUpdated(
        this.draft.progressionStrategy,
        this.draft.incrementStepKg,
        this.draft.targetPercent1Rm,
        false,
        this.draft.customSets,
      );
      return;
    }
    if (this.draft.customSets.length > 0) {
      this.emitUpdated(
        this.draft.progressionStrategy,
        this.draft.incrementStepKg,
        this.draft.targetPercent1Rm,
        true,
        this.draft.customSets,
      );
      return;
    }
    const parsedSets: number = parseInt(this.setsText, 10);
    const count: number = isNaN(parsedSets) ? 3 : Math.min(20, Math.max(1, parsedSets));
    const parsedReps: number = parseInt(this.repsText, 10);
    const seedReps: string = (!isNaN(parsedReps) && parsedReps >= 1 ? parsedReps : 8).toString();
    const seeded: PrescribedSetDraft[] = [];
    for (let i: number = 0; i < count; i++) {
      this.customSetSeq += 1;
      seeded.push({
        id: `${this.draft.key}_cs_${this.customSetSeq}`,
        weightText: this.weightText,
        repsText: seedReps,
      });
    }
    this.emitUpdated(
      this.draft.progressionStrategy,
      this.draft.incrementStepKg,
      this.draft.targetPercent1Rm,
      true,
      seeded,
    );
  }

  private restoreUnifiedPrescription(): void {
    const firstSet: PrescribedSetDraft | undefined =
      this.draft.customSets.length > 0 ? this.draft.customSets[0] : undefined;
    this.setsText = Math.max(1, this.draft.customSets.length).toString();
    if (firstSet !== undefined) {
      this.weightText = firstSet.weightText;
      this.repsText = firstSet.repsText;
    }
    this.emitUpdated(
      this.draft.progressionStrategy,
      this.draft.incrementStepKg,
      this.draft.targetPercent1Rm,
      false,
      [],
    );
  }

  private updateCustomSet(setIdx: number, weightText: string, repsText: string): void {
    const next: PrescribedSetDraft[] = this.draft.customSets.slice();
    if (setIdx >= 0 && setIdx < next.length) {
      next[setIdx] = {
        id: next[setIdx].id,
        weightText: weightText,
        repsText: repsText,
      };
      this.emitUpdated(
        this.draft.progressionStrategy,
        this.draft.incrementStepKg,
        this.draft.targetPercent1Rm,
        this.draft.isCustomSetsExpanded,
        next,
      );
    }
  }

  private removeCustomSet(setIdx: number): void {
    if (this.draft.customSets.length <= 1) {
      return;
    }
    const next: PrescribedSetDraft[] = [];
    for (let i: number = 0; i < this.draft.customSets.length; i++) {
      if (i !== setIdx) {
        next.push(this.draft.customSets[i]);
      }
    }
    this.emitUpdated(
      this.draft.progressionStrategy,
      this.draft.incrementStepKg,
      this.draft.targetPercent1Rm,
      this.draft.isCustomSetsExpanded,
      next,
    );
  }

  private appendCustomSet(): void {
    const last: PrescribedSetDraft | undefined =
      this.draft.customSets.length > 0 ? this.draft.customSets[this.draft.customSets.length - 1] : undefined;
    this.customSetSeq += 1;
    const next: PrescribedSetDraft[] = this.draft.customSets.slice();
    next.push({
      id: `${this.draft.key}_cs_${this.customSetSeq}`,
      weightText: last !== undefined ? last.weightText : this.weightText,
      repsText: last !== undefined ? last.repsText : (this.repsText.length > 0 ? this.repsText : '8'),
    });
    this.emitUpdated(
      this.draft.progressionStrategy,
      this.draft.incrementStepKg,
      this.draft.targetPercent1Rm,
      this.draft.isCustomSetsExpanded,
      next,
    );
  }

  private getSingleVolumeKg(): number {
    return computeDraftVolumeKg(this.draft);
  }

  private getCustomToggleLabel(): string {
    if (this.draft.isCustomSetsExpanded) {
      return '收起每组 ▾';
    }
    if (this.draft.customSets.length > 0) {
      return `自定义每组 (${this.draft.customSets.length}组) ▸`;
    }
    return '自定义每组 ▸';
  }

  private getStepOptions(): number[] {
    return this.draft.progressionStrategy === 'PERCENT_1RM'
      ? PROGRESSION_STEPS_PERCENT
      : PROGRESSION_STEPS_ALL;
  }

  build() {
    Column({ space: 9 }) {
      // Row 1: index badge + exercise name + single-exercise volume pill + remove
      Row() {
        Row({ space: 7 }) {
          Stack({ alignContent: Alignment.Center }) {
            Text(`${this.index + 1}`)
              .fontSize(11)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().onAccent)
          }
          .width(22)
          .height(22)
          .borderRadius(999)
          .backgroundColor(this.getPalette().workout)

          Text(this.draft.exerciseName)
            .fontSize(14)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.getPalette().textPrimary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .layoutWeight(1)
        }
        .layoutWeight(1)
        .padding({ right: 6 })

        Row({ space: 6 }) {
          Text(formatVolumeKgText(this.getSingleVolumeKg()))
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.getSingleVolumeKg() > 0 ? this.getPalette().workout : this.getPalette().textMuted)
            .padding({ left: 8, right: 8, top: 3, bottom: 3 })
            .borderRadius(999)
            .backgroundColor(this.getSingleVolumeKg() > 0 ? this.getPalette().workoutSoft : this.getPalette().surfaceMuted)

          Button('替换')
            .height(28)
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.getPalette().workout)
            .padding({ left: 9, right: 9 })
            .borderRadius(999)
            .backgroundColor(this.getPalette().workoutSoft)
            .onClick((): void => {
              this.onReplace();
            })

          Stack({ alignContent: Alignment.Center }) {
            Text('×')
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().textSecondary)
          }
          .width(24)
          .height(24)
          .borderRadius(999)
          .backgroundColor(this.getPalette().surfaceMuted)
          .onClick((): void => {
            this.onRemove();
          })
        }
      }
      .width('100%')

      // Row 2: Target weight / reps / sets / restSec (or custom sets banner + restSec)
      if (this.draft.customSets.length === 0) {
        Row({ space: 6 }) {
          Column({ space: 3 }) {
            Text('重量(kg)').fontSize(10).fontColor(this.getPalette().textMuted)
            TextInput({ text: this.weightText, placeholder: '0' })
              .height(32)
              .padding({ left: 4, right: 4 })
              .textAlign(TextAlign.Center)
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().textPrimary)
              .placeholderColor(this.getPalette().textMuted)
              .borderRadius(10)
              .backgroundColor(this.getPalette().surface)
              .border({ width: 1, color: this.getPalette().borderSubtle })
              .type(InputType.NUMBER_DECIMAL)
              .onChange((val: string): void => {
                this.weightText = sanitizeDecimalInput(val);
                this.emitUpdated(
                  this.draft.progressionStrategy,
                  this.draft.incrementStepKg,
                  this.draft.targetPercent1Rm,
                  this.draft.isCustomSetsExpanded,
                  this.draft.customSets,
                );
              })
          }
          .layoutWeight(1.1)

          Column({ space: 3 }) {
            Text('次数').fontSize(10).fontColor(this.getPalette().textMuted)
            TextInput({ text: this.repsText, placeholder: '8' })
              .height(32)
              .padding({ left: 4, right: 4 })
              .textAlign(TextAlign.Center)
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().textPrimary)
              .placeholderColor(this.getPalette().textMuted)
              .borderRadius(10)
              .backgroundColor(this.getPalette().surface)
              .border({ width: 1, color: this.getPalette().borderSubtle })
              .type(InputType.Number)
              .onChange((val: string): void => {
                this.repsText = sanitizeIntegerInput(val);
                this.emitUpdated(
                  this.draft.progressionStrategy,
                  this.draft.incrementStepKg,
                  this.draft.targetPercent1Rm,
                  this.draft.isCustomSetsExpanded,
                  this.draft.customSets,
                );
              })
          }
          .layoutWeight(0.9)

          Column({ space: 3 }) {
            Text('组数').fontSize(10).fontColor(this.getPalette().textMuted)
            TextInput({ text: this.setsText, placeholder: '3' })
              .height(32)
              .padding({ left: 4, right: 4 })
              .textAlign(TextAlign.Center)
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().textPrimary)
              .placeholderColor(this.getPalette().textMuted)
              .borderRadius(10)
              .backgroundColor(this.getPalette().surface)
              .border({ width: 1, color: this.getPalette().borderSubtle })
              .type(InputType.Number)
              .onChange((val: string): void => {
                this.setsText = sanitizeIntegerInput(val);
                this.emitUpdated(
                  this.draft.progressionStrategy,
                  this.draft.incrementStepKg,
                  this.draft.targetPercent1Rm,
                  this.draft.isCustomSetsExpanded,
                  this.draft.customSets,
                );
              })
          }
          .layoutWeight(0.9)

          Column({ space: 3 }) {
            Text('休(秒)').fontSize(10).fontColor(this.getPalette().textMuted)
            TextInput({ text: this.restSecText, placeholder: '90' })
              .height(32)
              .padding({ left: 4, right: 4 })
              .textAlign(TextAlign.Center)
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().textPrimary)
              .placeholderColor(this.getPalette().textMuted)
              .borderRadius(10)
              .backgroundColor(this.getPalette().surface)
              .border({ width: 1, color: this.getPalette().borderSubtle })
              .type(InputType.Number)
              .onChange((val: string): void => {
                this.restSecText = sanitizeIntegerInput(val);
                this.emitUpdated(
                  this.draft.progressionStrategy,
                  this.draft.incrementStepKg,
                  this.draft.targetPercent1Rm,
                  this.draft.isCustomSetsExpanded,
                  this.draft.customSets,
                );
              })
          }
          .layoutWeight(0.95)
        }
        .width('100%')
      } else {
        Row() {
          Text(`已启用每组自定义 · ${this.draft.customSets.length} 组`)
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.getPalette().habit)
            .padding({ left: 10, right: 10, top: 5, bottom: 5 })
            .borderRadius(999)
            .backgroundColor(this.getPalette().habitSoft)
          Blank()
          Row({ space: 6 }) {
            Text('休(秒)').fontSize(11).fontColor(this.getPalette().textSecondary)
            TextInput({ text: this.restSecText, placeholder: '90' })
              .width(64)
              .height(32)
              .padding({ left: 4, right: 4 })
              .textAlign(TextAlign.Center)
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().textPrimary)
              .placeholderColor(this.getPalette().textMuted)
              .borderRadius(10)
              .backgroundColor(this.getPalette().surface)
              .border({ width: 1, color: this.getPalette().borderSubtle })
              .type(InputType.Number)
              .onChange((val: string): void => {
                this.restSecText = sanitizeIntegerInput(val);
                this.emitUpdated(
                  this.draft.progressionStrategy,
                  this.draft.incrementStepKg,
                  this.draft.targetPercent1Rm,
                  this.draft.isCustomSetsExpanded,
                  this.draft.customSets,
                );
              })
          }
        }
        .width('100%')
      }

      // Row 3: Progression strategy chips
      Flex({ wrap: FlexWrap.Wrap, space: { main: LengthMetrics.vp(6), cross: LengthMetrics.vp(6) } }) {
        ForEach(STRATEGY_OPTIONS, (opt: StrategyOption): void => {
          Text(opt.label)
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.draft.progressionStrategy === opt.strategy
              ? this.getPalette().onAccent
              : this.getPalette().textPrimary)
            .padding({ left: 10, right: 10, top: 5, bottom: 5 })
            .borderRadius(999)
            .backgroundColor(this.draft.progressionStrategy === opt.strategy
              ? this.getPalette().workout
              : this.getPalette().surfaceMuted)
            .onClick((): void => {
              const safeStep: number = opt.strategy === 'PERCENT_1RM' && this.draft.incrementStepKg > 2.5
                ? 2.5
                : this.draft.incrementStepKg;
              this.emitUpdated(
                opt.strategy,
                safeStep,
                this.draft.targetPercent1Rm,
                this.draft.isCustomSetsExpanded,
                this.draft.customSets,
              );
            })
        }, (opt: StrategyOption): string => opt.strategy)
      }
      .width('100%')

      // Strategy sub-options
      if (this.draft.progressionStrategy === 'LINEAR') {
        Row({ space: 6 }) {
          Text('递增步长').fontSize(11).fontColor(this.getPalette().textSecondary)
          ForEach(this.getStepOptions(), (step: number): void => {
            Text(`+${formatStepKgLabel(step)}kg`)
              .fontSize(11)
              .fontWeight(FontWeight.Bold)
              .fontColor(Math.abs(this.draft.incrementStepKg - step) < 0.01
                ? this.getPalette().onAccent
                : this.getPalette().textPrimary)
              .padding({ left: 10, right: 10, top: 5, bottom: 5 })
              .borderRadius(999)
              .backgroundColor(Math.abs(this.draft.incrementStepKg - step) < 0.01
                ? this.getPalette().habit
                : this.getPalette().surfaceMuted)
              .onClick((): void => {
                this.emitUpdated(
                  this.draft.progressionStrategy,
                  step,
                  this.draft.targetPercent1Rm,
                  this.draft.isCustomSetsExpanded,
                  this.draft.customSets,
                );
              })
          }, (step: number): string => step.toString())
        }
        .width('100%')
      } else if (this.draft.progressionStrategy === 'DOUBLE') {
        Flex({
          wrap: FlexWrap.Wrap,
          space: { main: LengthMetrics.vp(6), cross: LengthMetrics.vp(6) },
          alignItems: ItemAlign.Center,
        }) {
          Row({ space: 4 }) {
            Text('上限次数').fontSize(11).fontColor(this.getPalette().textSecondary)
            TextInput({ text: this.repMaxText, placeholder: '12' })
              .width(50)
              .height(30)
              .padding({ left: 4, right: 4 })
              .textAlign(TextAlign.Center)
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().textPrimary)
              .borderRadius(10)
              .backgroundColor(this.getPalette().surface)
              .border({ width: 1, color: this.getPalette().borderSubtle })
              .type(InputType.Number)
              .onChange((val: string): void => {
                this.repMaxText = sanitizeIntegerInput(val);
                this.emitUpdated(
                  this.draft.progressionStrategy,
                  this.draft.incrementStepKg,
                  this.draft.targetPercent1Rm,
                  this.draft.isCustomSetsExpanded,
                  this.draft.customSets,
                );
              })
          }

          ForEach(this.getStepOptions(), (step: number): void => {
            Text(`+${formatStepKgLabel(step)}kg`)
              .fontSize(11)
              .fontWeight(FontWeight.Bold)
              .fontColor(Math.abs(this.draft.incrementStepKg - step) < 0.01
                ? this.getPalette().onAccent
                : this.getPalette().textPrimary)
              .padding({ left: 10, right: 10, top: 5, bottom: 5 })
              .borderRadius(999)
              .backgroundColor(Math.abs(this.draft.incrementStepKg - step) < 0.01
                ? this.getPalette().habit
                : this.getPalette().surfaceMuted)
              .onClick((): void => {
                this.emitUpdated(
                  this.draft.progressionStrategy,
                  step,
                  this.draft.targetPercent1Rm,
                  this.draft.isCustomSetsExpanded,
                  this.draft.customSets,
                );
              })
          }, (step: number): string => step.toString())
        }
        .width('100%')
      } else if (this.draft.progressionStrategy === 'PERCENT_1RM') {
        Flex({
          wrap: FlexWrap.Wrap,
          space: { main: LengthMetrics.vp(6), cross: LengthMetrics.vp(6) },
          alignItems: ItemAlign.Center,
        }) {
          ForEach(PERCENT_1RM_OPTIONS, (pct: number): void => {
            Text(`${Math.round(pct * 100)}%`)
              .fontSize(11)
              .fontWeight(FontWeight.Bold)
              .fontColor(Math.abs(this.draft.targetPercent1Rm - pct) < 0.01
                ? this.getPalette().onAccent
                : this.getPalette().textPrimary)
              .padding({ left: 10, right: 10, top: 5, bottom: 5 })
              .borderRadius(999)
              .backgroundColor(Math.abs(this.draft.targetPercent1Rm - pct) < 0.01
                ? this.getPalette().workout
                : this.getPalette().surfaceMuted)
              .onClick((): void => {
                this.emitUpdated(
                  this.draft.progressionStrategy,
                  this.draft.incrementStepKg,
                  pct,
                  this.draft.isCustomSetsExpanded,
                  this.draft.customSets,
                );
              })
          }, (pct: number): string => pct.toString())

          ForEach(this.getStepOptions(), (step: number): void => {
            Text(`${formatStepKgLabel(step)}kg`)
              .fontSize(11)
              .fontWeight(FontWeight.Bold)
              .fontColor(Math.abs(this.draft.incrementStepKg - step) < 0.01
                ? this.getPalette().onAccent
                : this.getPalette().textPrimary)
              .padding({ left: 10, right: 10, top: 5, bottom: 5 })
              .borderRadius(999)
              .backgroundColor(Math.abs(this.draft.incrementStepKg - step) < 0.01
                ? this.getPalette().habit
                : this.getPalette().surfaceMuted)
              .onClick((): void => {
                this.emitUpdated(
                  this.draft.progressionStrategy,
                  step,
                  this.draft.targetPercent1Rm,
                  this.draft.isCustomSetsExpanded,
                  this.draft.customSets,
                );
              })
          }, (step: number): string => step.toString())
        }
        .width('100%')
      }

      // Row 4: Optional per-set override toggle & editor
      Row() {
        Text(this.getCustomToggleLabel())
          .fontSize(11)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.getPalette().workout)
          .padding({ left: 6, right: 6, top: 3, bottom: 3 })
          .onClick((): void => {
            this.toggleCustomSets();
          })

        Blank()

        if (this.draft.customSets.length > 0) {
          Text('恢复统一处方')
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.getPalette().textSecondary)
            .padding({ left: 6, right: 6, top: 3, bottom: 3 })
            .onClick((): void => {
              this.restoreUnifiedPrescription();
            })
        }
      }
      .width('100%')

      if (this.draft.isCustomSetsExpanded) {
        Column({ space: 6 }) {
          ForEach(this.draft.customSets, (setDraft: PrescribedSetDraft, setIdx: number): void => {
            CustomSetRowView({
              setDraft: setDraft,
              setNumber: setIdx + 1,
              canDelete: this.draft.customSets.length > 1,
              isDark: this.isDark,
              onChangeSet: (wText: string, rText: string): void => {
                this.updateCustomSet(setIdx, wText, rText);
              },
              onDeleteSet: (): void => {
                this.removeCustomSet(setIdx);
              },
            })
          }, (setDraft: PrescribedSetDraft): string => setDraft.id)

          Text('+ 加一组')
            .width('100%')
            .textAlign(TextAlign.Center)
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.getPalette().textPrimary)
            .padding({ top: 6, bottom: 6 })
            .borderRadius(999)
            .backgroundColor(this.getPalette().surfaceMuted)
            .onClick((): void => {
              this.appendCustomSet();
            })
        }
        .width('100%')
        .padding(8)
        .borderRadius(12)
        .backgroundColor(this.getPalette().surface)
        .border({ width: 1, color: this.getPalette().borderSubtle })
      }
    }
    .width('100%')
    .padding(12)
    .borderRadius(18)
    .backgroundColor(this.getPalette().canvas)
    .border({ width: 1, color: this.getPalette().borderSubtle })
  }
}

@Component
export struct TrainTab {
  @StorageProp('statusBarHeightVp') statusBarHeightVp: number = 36;
  @StorageProp('navBarHeightVp') navBarHeightVp: number = 16;

  @Prop snapshot: LoopLogSnapshot;
  @Prop isDark: boolean = false;
  @Prop @Watch('onPendingTemplateChange') pendingTemplateId: string = '';
  onConsumedPendingTemplate: () => void = (): void => {};
  onLiveOverlayChange: (open: boolean) => void = (): void => {};

  // Sheets in Hub
  @State showLibrarySheet: boolean = false;
  @State showTemplateSheet: boolean = false;
  @State showHistorySheet: boolean = false;
  @State showPlanSheet: boolean = false;
  @State selectedHistorySession: WorkoutSessionModel | undefined = undefined;

  // Workout Plan sheet state
  @State planSheetTab: number = 0;
  @State planConfirmClear: boolean = false;
  @State customPlanName: string = '我的自定义计划';
  @State customPlanMode: PlanScheduleMode = 'FIXED_WEEKLY';
  @State customWeeklyTemplateIds: string[] = ['', '', '', '', '', '', ''];
  @State customCycleTemplateIds: string[] = ['', ''];

  // Library custom exercise form
  @State libFilterGroup: MuscleGroup | undefined = undefined;
  @State libShowCreateForm: boolean = false;
  @State libCustomName: string = '';
  @State libCustomGroup: MuscleGroup = 'CHEST';
  @State libCustomRestSec: number = 90;

  // Template editor state
  @State editingTemplateId: string = '';
  @State tplNameInput: string = '';
  @State tplSplitShort: string = '推';
  @State tplFilterGroup: MuscleGroup | undefined = undefined;
  @State tplDrafts: TemplateExerciseDraft[] = [];
  @State tplPickerExpanded: boolean = true;
  @State tplConfirmDelete: boolean = false;
  private nextDraftSeq: number = 0;

  // Live Workout State
  @State activeSession: WorkoutSessionModel | undefined = undefined;
  @State liveExerciseHints: (ProgressionRecommendationModel | undefined)[] = [];
  @State liveTargetVolumeKg: number = 0;
  @State isLiveOverlayOpen: boolean = false;
  @State liveElapsedSec: number = 0;
  @State restRunning: boolean = false;
  @State restRemainingSec: number = 0;
  @State restTotalSec: number = 90;
  @State restExerciseName: string = '';
  @State showLiveSummarySheet: boolean = false;
  @State summarySaveTemplateName: string = '';
  @State summaryConfirmDiscard: boolean = false;

  @State showExercisePicker: boolean = false;
  @State exercisePickerFilterGroup: MuscleGroup | undefined = undefined;
  @State exercisePickerQuery: string = '';
  @State exerciseSwapTarget: ExerciseSwapTarget | undefined = undefined;

  private tickTimerId: number = -1;

  aboutToAppear(): void {
    this.consumePendingIfNeeded();
  }

  aboutToDisappear(): void {
    this.stopSessionTicker();
  }

  onPendingTemplateChange(): void {
    this.consumePendingIfNeeded();
  }

  private consumePendingIfNeeded(): void {
    if (this.pendingTemplateId.length === 0) {
      return;
    }
    const hint: string = this.pendingTemplateId;
    this.onConsumedPendingTemplate();
    if (this.activeSession !== undefined) {
      this.openLiveOverlay();
      return;
    }
    if (hint === '__RECOMMENDED__') {
      const rec: WorkoutTemplateModel | undefined = this.getRecommendedTemplate();
      if (rec !== undefined) {
        this.startTemplateWorkout(rec);
      } else {
        this.startFreeWorkout();
      }
      return;
    }
    const found: WorkoutTemplateModel | undefined = this.snapshot.templates.find(
      (t: WorkoutTemplateModel): boolean => t.id === hint,
    );
    if (found !== undefined) {
      this.startTemplateWorkout(found);
    } else {
      this.startFreeWorkout();
    }
  }

  private getPalette(): WarmPalette {
    return getPalette(this.isDark);
  }

  private startSessionTicker(): void {
    if (this.tickTimerId >= 0) {
      return;
    }
    this.tickTimerId = setInterval((): void => {
      if (this.activeSession !== undefined) {
        this.liveElapsedSec = Math.max(0, Math.floor((Date.now() - this.activeSession.startedAtMs) / 1000));
      }
      if (this.restRunning) {
        if (this.restRemainingSec > 1) {
          this.restRemainingSec -= 1;
        } else {
          this.restRemainingSec = 0;
          this.restRunning = false;
        }
      }
    }, 1000);
  }

  private stopSessionTicker(): void {
    if (this.tickTimerId >= 0) {
      clearInterval(this.tickTimerId);
      this.tickTimerId = -1;
    }
  }

  private openLiveOverlay(): void {
    this.isLiveOverlayOpen = true;
    this.onLiveOverlayChange(true);
  }

  private closeLiveOverlay(): void {
    this.isLiveOverlayOpen = false;
    this.onLiveOverlayChange(false);
  }

  private findExerciseById(id: string): ExerciseModel | undefined {
    return this.snapshot.exercises.find((e: ExerciseModel): boolean => e.id === id);
  }

  private getExerciseMuscleLabel(exerciseId: string): string {
    const ex: ExerciseModel | undefined = this.findExerciseById(exerciseId);
    return ex !== undefined ? muscleGroupLabel(ex.muscleGroup) : '';
  }

  private getPreviousSetsForExercise(exerciseId: string): WorkoutSetModel[] {
    const sorted: WorkoutSessionModel[] = this.getSortedCompletedSessions();
    for (let i: number = 0; i < sorted.length; i++) {
      const sess: WorkoutSessionModel = sorted[i];
      for (let j: number = 0; j < sess.exercises.length; j++) {
        if (sess.exercises[j].exerciseId === exerciseId) {
          const completed: WorkoutSetModel[] = sess.exercises[j].sets.filter(
            (s: WorkoutSetModel): boolean => s.completed,
          );
          if (completed.length > 0) {
            return completed;
          }
        }
      }
    }
    return [];
  }

  private buildExerciseLog(exercise: ExerciseModel): WorkoutExerciseLogModel {
    const prevSets: WorkoutSetModel[] = this.getPreviousSetsForExercise(exercise.id);
    const sets: WorkoutSetModel[] = [];
    const targetCount: number = prevSets.length > 0 ? Math.min(4, Math.max(3, prevSets.length)) : 3;
    for (let i: number = 0; i < targetCount; i++) {
      const prev: WorkoutSetModel | undefined = prevSets[i];
      const prevText: string = prev !== undefined && prev.weightKg > 0 && prev.reps > 0
        ? `${formatCompactKg(prev.weightKg)} × ${prev.reps}`
        : '—';
      sets.push({
        id: `set_${exercise.id}_${Date.now()}_${i}`,
        weightKg: prev !== undefined ? prev.weightKg : 0,
        reps: prev !== undefined ? prev.reps : 0,
        completed: false,
        prevText: prevText,
      });
    }
    return {
      exerciseId: exercise.id,
      exerciseName: exercise.name,
      restSec: exercise.defaultRestSec,
      sets: sets,
    };
  }

  private buildPrescribedExerciseLog(
    item: TemplateExerciseModel,
    ex: ExerciseModel,
    completedSessions: WorkoutSessionModel[],
    rec: ProgressionRecommendationModel,
  ): WorkoutExerciseLogModel {
    const prevSets: PreviousSet[] = WorkoutLogic.prefillFromLastSession(item.exerciseId, completedSessions);
    const sets: WorkoutSetModel[] = [];
    const now: number = Date.now();
    if (item.prescribedSets !== undefined && item.prescribedSets.length > 0) {
      for (let i: number = 0; i < item.prescribedSets.length; i++) {
        const ps: PrescribedSetModel = item.prescribedSets[i];
        const prev: PreviousSet | undefined = prevSets[i];
        const prevText: string = prev !== undefined && prev.weightKg > 0 && prev.reps > 0
          ? `${formatCompactKg(prev.weightKg)} × ${prev.reps}`
          : '—';
        sets.push({
          id: `set_${ex.id}_${now}_${i}`,
          weightKg: ps.weightKg,
          reps: Math.max(1, ps.reps),
          completed: false,
          prevText: prevText,
        });
      }
    } else {
      const targetCount: number = Math.max(1, item.targetSets);
      for (let i: number = 0; i < targetCount; i++) {
        const prev: PreviousSet | undefined = prevSets[i];
        const prevText: string = prev !== undefined && prev.weightKg > 0 && prev.reps > 0
          ? `${formatCompactKg(prev.weightKg)} × ${prev.reps}`
          : '—';
        const prefillWeight: number = rec.suggestedWeightKg > 0
          ? rec.suggestedWeightKg
          : (prev !== undefined ? prev.weightKg : 0);
        const prefillReps: number = rec.suggestedReps > 0
          ? rec.suggestedReps
          : (prev !== undefined ? prev.reps : Math.max(1, item.targetReps));
        sets.push({
          id: `set_${ex.id}_${now}_${i}`,
          weightKg: prefillWeight,
          reps: prefillReps,
          completed: false,
          prevText: prevText,
        });
      }
    }
    const restSec: number = item.restSec >= 0 ? item.restSec : ex.defaultRestSec;
    return {
      exerciseId: ex.id,
      exerciseName: ex.name,
      restSec: restSec,
      sets: sets,
    };
  }

  private startFreeWorkout(): void {
    const sess: WorkoutSessionModel = {
      id: `session_${Date.now()}`,
      title: '自由训练',
      splitShort: '自由',
      templateId: undefined,
      startedAtMs: Date.now(),
      finishedAtMs: undefined,
      exercises: [],
    };
    this.activeSession = sess;
    this.liveExerciseHints = [];
    this.liveTargetVolumeKg = 0;
    this.liveElapsedSec = 0;
    this.restRunning = false;
    this.summarySaveTemplateName = '';
    this.summaryConfirmDiscard = false;
    this.startSessionTicker();
    this.openLiveOverlay();
  }

  private startTemplateWorkout(tpl: WorkoutTemplateModel): void {
    const exLogs: WorkoutExerciseLogModel[] = [];
    const hints: (ProgressionRecommendationModel | undefined)[] = [];
    const completedSessions: WorkoutSessionModel[] = this.getSortedCompletedSessions();
    if (tpl.exercises !== undefined && tpl.exercises.length > 0) {
      for (let i: number = 0; i < tpl.exercises.length; i++) {
        const item: TemplateExerciseModel = tpl.exercises[i];
        const ex: ExerciseModel | undefined = this.findExerciseById(item.exerciseId);
        if (ex !== undefined) {
          const rec: ProgressionRecommendationModel = WorkoutLogic.computeNextPrescription(item, completedSessions);
          exLogs.push(this.buildPrescribedExerciseLog(item, ex, completedSessions, rec));
          hints.push(rec);
        }
      }
    } else {
      for (let i: number = 0; i < tpl.exerciseIds.length; i++) {
        const ex: ExerciseModel | undefined = this.findExerciseById(tpl.exerciseIds[i]);
        if (ex !== undefined) {
          exLogs.push(this.buildExerciseLog(ex));
          hints.push(undefined);
        }
      }
    }
    const sess: WorkoutSessionModel = {
      id: `session_${Date.now()}`,
      title: tpl.name,
      splitShort: tpl.splitShort,
      templateId: tpl.id,
      startedAtMs: Date.now(),
      finishedAtMs: undefined,
      exercises: exLogs,
    };
    this.activeSession = sess;
    this.liveExerciseHints = hints;
    this.liveTargetVolumeKg = WorkoutLogic.calculateTemplatePrescribedVolumeKg(tpl);
    this.liveElapsedSec = 0;
    this.restRunning = false;
    this.summarySaveTemplateName = '';
    this.summaryConfirmDiscard = false;
    this.startSessionTicker();
    this.openLiveOverlay();
  }

  private startTemplateById(templateId: string | undefined): void {
    if (templateId === undefined) {
      this.startFreeWorkout();
      return;
    }
    const tpl: WorkoutTemplateModel | undefined = this.snapshot.templates.find(
      (t: WorkoutTemplateModel): boolean => t.id === templateId,
    );
    if (tpl !== undefined) {
      this.startTemplateWorkout(tpl);
    } else {
      this.startFreeWorkout();
    }
  }

  private addExerciseToLiveSession(ex: ExerciseModel): void {
    if (this.activeSession === undefined) {
      return;
    }
    const nextExercises: WorkoutExerciseLogModel[] = this.activeSession.exercises.slice();
    nextExercises.push(this.buildExerciseLog(ex));
    const nextHints: (ProgressionRecommendationModel | undefined)[] = this.liveExerciseHints.slice();
    nextHints.push(undefined);
    this.liveExerciseHints = nextHints;
    this.activeSession = {
      id: this.activeSession.id,
      title: this.activeSession.title,
      splitShort: this.activeSession.splitShort,
      templateId: this.activeSession.templateId,
      startedAtMs: this.activeSession.startedAtMs,
      finishedAtMs: this.activeSession.finishedAtMs,
      exercises: nextExercises,
    };
  }

  private replaceLiveExercise(target: ExerciseSwapTarget, replacement: ExerciseModel): void {
    const session: WorkoutSessionModel | undefined = this.activeSession;
    const current: WorkoutExerciseLogModel | undefined = session?.exercises[target.index];
    if (session === undefined || current === undefined || current.exerciseId !== target.excludeExerciseId) {
      return;
    }

    const history: PreviousSet[] = WorkoutLogic.prefillFromLastSession(replacement.id, this.getSortedCompletedSessions());
    const nextSets: WorkoutSetModel[] = current.sets.map((set: WorkoutSetModel, index: number): WorkoutSetModel => {
      if (set.completed) {
        return set;
      }
      const previous: PreviousSet | undefined = history.find((item: PreviousSet): boolean => item.setIndex === index);
      return {
        id: set.id,
        weightKg: previous?.weightKg ?? 0,
        reps: previous?.reps ?? 0,
        completed: false,
        prevText: previous !== undefined && previous.reps > 0
          ? `${formatCompactKg(previous.weightKg) || '0'} × ${previous.reps}`
          : '—',
      };
    });
    const nextExercises: WorkoutExerciseLogModel[] = session.exercises.slice();
    nextExercises[target.index] = {
      exerciseId: replacement.id,
      exerciseName: replacement.name,
      restSec: replacement.defaultRestSec,
      sets: nextSets,
    };
    const nextHints: (ProgressionRecommendationModel | undefined)[] = this.liveExerciseHints.slice();
    nextHints[target.index] = undefined;
    this.liveExerciseHints = nextHints;
    this.activeSession = {
      id: session.id,
      title: session.title,
      splitShort: session.splitShort,
      templateId: session.templateId,
      startedAtMs: session.startedAtMs,
      finishedAtMs: session.finishedAtMs,
      exercises: nextExercises,
    };
  }

  private addSetToExercise(exIndex: number): void {
    if (this.activeSession === undefined) {
      return;
    }
    const nextExercises: WorkoutExerciseLogModel[] = [];
    for (let i: number = 0; i < this.activeSession.exercises.length; i++) {
      const cur: WorkoutExerciseLogModel = this.activeSession.exercises[i];
      if (i === exIndex) {
        const lastSet: WorkoutSetModel | undefined = cur.sets.length > 0 ? cur.sets[cur.sets.length - 1] : undefined;
        const nextSets: WorkoutSetModel[] = cur.sets.slice();
        nextSets.push({
          id: `set_${cur.exerciseId}_${Date.now()}_${nextSets.length}`,
          weightKg: lastSet !== undefined ? lastSet.weightKg : 0,
          reps: lastSet !== undefined ? lastSet.reps : 0,
          completed: false,
          prevText: lastSet !== undefined ? lastSet.prevText : '—',
        });
        nextExercises.push({
          exerciseId: cur.exerciseId,
          exerciseName: cur.exerciseName,
          restSec: cur.restSec,
          sets: nextSets,
        });
      } else {
        nextExercises.push(cur);
      }
    }
    this.activeSession = {
      id: this.activeSession.id,
      title: this.activeSession.title,
      splitShort: this.activeSession.splitShort,
      templateId: this.activeSession.templateId,
      startedAtMs: this.activeSession.startedAtMs,
      finishedAtMs: this.activeSession.finishedAtMs,
      exercises: nextExercises,
    };
  }

  private updateLiveSet(
    exIndex: number,
    setIndex: number,
    weightKg: number,
    reps: number,
    completed: boolean,
    triggerRest: boolean,
  ): void {
    if (this.activeSession === undefined) {
      return;
    }
    let triggerExName: string = '';
    let triggerRestSec: number = 90;
    const nextExercises: WorkoutExerciseLogModel[] = [];
    for (let i: number = 0; i < this.activeSession.exercises.length; i++) {
      const cur: WorkoutExerciseLogModel = this.activeSession.exercises[i];
      if (i === exIndex) {
        triggerExName = cur.exerciseName;
        triggerRestSec = cur.restSec > 0 ? cur.restSec : 90;
        const nextSets: WorkoutSetModel[] = [];
        for (let s: number = 0; s < cur.sets.length; s++) {
          const oldSet: WorkoutSetModel = cur.sets[s];
          if (s === setIndex) {
            nextSets.push({
              id: oldSet.id,
              weightKg: weightKg,
              reps: reps,
              completed: completed,
              prevText: oldSet.prevText,
            });
          } else {
            nextSets.push(oldSet);
          }
        }
        nextExercises.push({
          exerciseId: cur.exerciseId,
          exerciseName: cur.exerciseName,
          restSec: cur.restSec,
          sets: nextSets,
        });
      } else {
        nextExercises.push(cur);
      }
    }
    this.activeSession = {
      id: this.activeSession.id,
      title: this.activeSession.title,
      splitShort: this.activeSession.splitShort,
      templateId: this.activeSession.templateId,
      startedAtMs: this.activeSession.startedAtMs,
      finishedAtMs: this.activeSession.finishedAtMs,
      exercises: nextExercises,
    };

    if (triggerRest) {
      this.restTotalSec = triggerRestSec;
      this.restRemainingSec = triggerRestSec;
      this.restExerciseName = triggerExName;
      this.restRunning = true;
    }
  }

  private adjustRest(deltaSec: number): void {
    const next: number = Math.max(0, this.restRemainingSec + deltaSec);
    if (next <= 0) {
      this.restRemainingSec = 0;
      this.restRunning = false;
    } else {
      this.restRemainingSec = next;
      if (next > this.restTotalSec) {
        this.restTotalSec = next;
      }
    }
  }

  private getActiveCompletedSetCount(): number {
    if (this.activeSession === undefined) {
      return 0;
    }
    let cnt: number = 0;
    for (let i: number = 0; i < this.activeSession.exercises.length; i++) {
      const sets: WorkoutSetModel[] = this.activeSession.exercises[i].sets;
      for (let j: number = 0; j < sets.length; j++) {
        if (sets[j].completed) {
          cnt++;
        }
      }
    }
    return cnt;
  }

  private getActiveVolumeKg(): number {
    if (this.activeSession === undefined) {
      return 0;
    }
    return calcSessionVolumeKg(this.activeSession);
  }

  private getLinkedWorkoutHabitName(): string {
    const found: HabitItemModel | undefined = this.snapshot.habits.find(
      (h: HabitItemModel): boolean => h.presetType === 'WORKOUT_LINK',
    );
    return found !== undefined ? found.name : '';
  }

  private finishActiveWorkout(): void {
    if (this.activeSession === undefined) {
      return;
    }
    const store: LoopLogStore = LoopLogStore.getInstance();
    const finished: WorkoutSessionModel = {
      id: this.activeSession.id,
      title: this.activeSession.title,
      splitShort: this.activeSession.splitShort,
      templateId: this.activeSession.templateId,
      startedAtMs: this.activeSession.startedAtMs,
      finishedAtMs: Date.now(),
      exercises: this.activeSession.exercises,
    };
    store.finishWorkoutSession(finished);

    if (this.activeSession.templateId === undefined && this.summarySaveTemplateName.trim().length > 0) {
      const exIds: string[] = [];
      const templateExercises: TemplateExerciseModel[] = [];
      for (let i: number = 0; i < this.activeSession.exercises.length; i++) {
        const exLog: WorkoutExerciseLogModel = this.activeSession.exercises[i];
        exIds.push(exLog.exerciseId);
        const firstSet: WorkoutSetModel | undefined = exLog.sets.length > 0 ? exLog.sets[0] : undefined;
        templateExercises.push({
          exerciseId: exLog.exerciseId,
          targetSets: Math.max(1, exLog.sets.length),
          targetReps: firstSet !== undefined && firstSet.reps > 0 ? firstSet.reps : 8,
          targetWeightKg: firstSet !== undefined && firstSet.weightKg > 0 ? firstSet.weightKg : 0,
          restSec: exLog.restSec >= 0 ? exLog.restSec : 90,
          progressionStrategy: 'CUSTOM',
          incrementStepKg: 2.5,
        });
      }
      if (exIds.length > 0) {
        const tpl: WorkoutTemplateModel = {
          id: `tpl_${Date.now()}`,
          name: this.summarySaveTemplateName.trim(),
          splitShort: '全',
          exerciseIds: exIds,
          exercises: templateExercises,
        };
        store.saveTemplate(tpl);
      }
    }

    this.showLiveSummarySheet = false;
    this.restRunning = false;
    this.activeSession = undefined;
    this.liveExerciseHints = [];
    this.liveTargetVolumeKg = 0;
    this.stopSessionTicker();
    this.closeLiveOverlay();
  }

  private discardActiveWorkout(): void {
    this.showLiveSummarySheet = false;
    this.restRunning = false;
    this.activeSession = undefined;
    this.liveExerciseHints = [];
    this.liveTargetVolumeKg = 0;
    this.stopSessionTicker();
    this.closeLiveOverlay();
  }

  private getSortedCompletedSessions(): WorkoutSessionModel[] {
    const completed: WorkoutSessionModel[] = this.snapshot.sessions.filter(
      (s: WorkoutSessionModel): boolean => s.finishedAtMs !== undefined,
    );
    completed.sort((a: WorkoutSessionModel, b: WorkoutSessionModel): number => {
      return (b.finishedAtMs ?? b.startedAtMs) - (a.finishedAtMs ?? a.startedAtMs);
    });
    return completed;
  }

  private getRecentSessions(): WorkoutSessionModel[] {
    return this.getSortedCompletedSessions().slice(0, 5);
  }

  private getWeeklySessions(): WorkoutSessionModel[] {
    const weekAgoMs: number = Date.now() - 7 * 24 * 3600 * 1000;
    return this.getSortedCompletedSessions().filter((s: WorkoutSessionModel): boolean => {
      return (s.finishedAtMs ?? s.startedAtMs) >= weekAgoMs;
    });
  }

  private getWeeklyVolumeTonsText(): string {
    const list: WorkoutSessionModel[] = this.getWeeklySessions();
    let totalKg: number = 0;
    for (let i: number = 0; i < list.length; i++) {
      totalKg += calcSessionVolumeKg(list[i]);
    }
    return (totalKg / 1000).toFixed(1);
  }

  private getRecoveryChips(): MuscleRecoveryItem[] {
    const sessions: WorkoutSessionModel[] = this.getSortedCompletedSessions();
    const nowMs: number = Date.now();
    const chips: MuscleRecoveryItem[] = [];

    for (let g: number = 0; g < RECOVERY_GROUPS.length; g++) {
      const group: MuscleGroup = RECOVERY_GROUPS[g];
      let latestMs: number = 0;
      for (let s: number = 0; s < sessions.length; s++) {
        const sess: WorkoutSessionModel = sessions[s];
        const tMs: number = sess.finishedAtMs ?? sess.startedAtMs;
        let hit: boolean = false;
        for (let e: number = 0; e < sess.exercises.length; e++) {
          const ex: ExerciseModel | undefined = this.findExerciseById(sess.exercises[e].exerciseId);
          if (ex !== undefined && ex.muscleGroup === group) {
            hit = true;
            break;
          }
        }
        if (hit) {
          latestMs = tMs;
          break;
        }
      }
      if (latestMs === 0) {
        chips.push({
          group: group,
          label: muscleGroupLabel(group),
          statusText: '已恢复',
          level: 'READY',
        });
      } else {
        const hours: number = (nowMs - latestMs) / 3600000;
        if (hours < 24) {
          chips.push({
            group: group,
            label: muscleGroupLabel(group),
            statusText: '刚练完',
            level: 'RECENT',
          });
        } else if (hours < 48) {
          chips.push({
            group: group,
            label: muscleGroupLabel(group),
            statusText: '恢复中',
            level: 'RECOVERING',
          });
        } else {
          chips.push({
            group: group,
            label: muscleGroupLabel(group),
            statusText: '已恢复',
            level: 'READY',
          });
        }
      }
    }
    return chips;
  }

  private getRecommendedTemplate(): WorkoutTemplateModel | undefined {
    const tpls: WorkoutTemplateModel[] = this.snapshot.templates;
    if (tpls.length === 0) {
      return undefined;
    }
    const schedule: ActivePlanScheduleSnapshotModel | undefined = this.snapshot.activePlanSchedule;
    if (schedule !== undefined) {
      const planRecId: string | undefined = schedule.todayDay.status === 'TODAY_WORKOUT'
        ? schedule.todayDay.templateId
        : schedule.nextWorkoutTemplateId;
      if (planRecId !== undefined) {
        const planned: WorkoutTemplateModel | undefined = tpls.find(
          (t: WorkoutTemplateModel): boolean => t.id === planRecId,
        );
        if (planned !== undefined) {
          return planned;
        }
      }
    }
    const nextId: string | undefined = WorkoutLogic.recommendNextTemplate(
      tpls.map((t: WorkoutTemplateModel): string => t.id),
      this.getSortedCompletedSessions(),
    );
    if (nextId !== undefined) {
      const found: WorkoutTemplateModel | undefined = tpls.find(
        (t: WorkoutTemplateModel): boolean => t.id === nextId,
      );
      if (found !== undefined) {
        return found;
      }
    }
    return tpls[0];
  }

  private isRecommendedTemplate(tpl: WorkoutTemplateModel): boolean {
    const rec: WorkoutTemplateModel | undefined = this.getRecommendedTemplate();
    return rec !== undefined && rec.id === tpl.id;
  }

  private getTemplateSummary(tpl: WorkoutTemplateModel): string {
    const names: string[] = [];
    for (let i: number = 0; i < tpl.exerciseIds.length; i++) {
      const ex: ExerciseModel | undefined = this.findExerciseById(tpl.exerciseIds[i]);
      if (ex !== undefined) {
        names.push(ex.name);
      }
    }
    return names.join(' · ');
  }

  private getTemplateExerciseCount(tpl: WorkoutTemplateModel): number {
    if (tpl.exercises !== undefined && tpl.exercises.length > 0) {
      return tpl.exercises.length;
    }
    return tpl.exerciseIds.length;
  }

  private getTemplateTotalSets(tpl: WorkoutTemplateModel): number {
    if (tpl.exercises !== undefined && tpl.exercises.length > 0) {
      let total: number = 0;
      for (let i: number = 0; i < tpl.exercises.length; i++) {
        const item: TemplateExerciseModel = tpl.exercises[i];
        total += item.prescribedSets !== undefined && item.prescribedSets.length > 0
          ? item.prescribedSets.length
          : Math.max(1, item.targetSets);
      }
      return total;
    }
    return tpl.exerciseIds.length * 3;
  }

  private getTemplateStrategyBadge(tpl: WorkoutTemplateModel): string {
    if (tpl.exercises === undefined || tpl.exercises.length === 0) {
      return '自定义';
    }
    let linearCount: number = 0;
    let doubleCount: number = 0;
    let percentCount: number = 0;
    for (let i: number = 0; i < tpl.exercises.length; i++) {
      const s: ProgressionStrategy = tpl.exercises[i].progressionStrategy;
      if (s === 'LINEAR') {
        linearCount += 1;
      } else if (s === 'DOUBLE') {
        doubleCount += 1;
      } else if (s === 'PERCENT_1RM') {
        percentCount += 1;
      }
    }
    if (linearCount === 0 && doubleCount === 0 && percentCount === 0) {
      return '自定义';
    }
    if (doubleCount >= linearCount && doubleCount >= percentCount) {
      return '双重渐进';
    }
    if (linearCount >= percentCount) {
      return '线性渐进';
    }
    return '%1RM';
  }

  private getTemplatePredictedVolumeText(tpl: WorkoutTemplateModel): string {
    const vol: number = WorkoutLogic.calculateTemplatePrescribedVolumeKg(tpl);
    return `预计容量 ${formatVolumeKgText(vol)}`;
  }

  private getTemplateLastUsedText(tpl: WorkoutTemplateModel): string {
    const completed: WorkoutSessionModel[] = this.getSortedCompletedSessions();
    for (let i: number = 0; i < completed.length; i++) {
      if (completed[i].templateId === tpl.id) {
        const tMs: number = completed[i].finishedAtMs ?? completed[i].startedAtMs;
        const diffDays: number = Math.max(0, Math.floor((Date.now() - tMs) / 86400000));
        if (diffDays === 0) {
          return '今天';
        }
        if (diffDays === 1) {
          return '昨天';
        }
        return `${diffDays} 天前`;
      }
    }
    return '';
  }

  private getTemplateRestText(tpl: WorkoutTemplateModel): string {
    if (tpl.exercises !== undefined && tpl.exercises.length > 0) {
      let sum: number = 0;
      for (let i: number = 0; i < tpl.exercises.length; i++) {
        sum += Math.max(0, tpl.exercises[i].restSec);
      }
      return formatRestDuration(Math.round(sum / tpl.exercises.length));
    }
    if (tpl.exerciseIds.length > 0) {
      let sum: number = 0;
      let cnt: number = 0;
      for (let i: number = 0; i < tpl.exerciseIds.length; i++) {
        const ex: ExerciseModel | undefined = this.findExerciseById(tpl.exerciseIds[i]);
        if (ex !== undefined) {
          sum += ex.defaultRestSec;
          cnt += 1;
        }
      }
      if (cnt > 0) {
        return formatRestDuration(Math.round(sum / cnt));
      }
    }
    return formatRestDuration(90);
  }

  private formatExercisePrescriptionSummary(item: TemplateExerciseModel): string {
    const setsCount: number = item.prescribedSets !== undefined && item.prescribedSets.length > 0
      ? item.prescribedSets.length
      : Math.max(1, item.targetSets);
    if (item.prescribedSets !== undefined && item.prescribedSets.length > 0) {
      const first: PrescribedSetModel = item.prescribedSets[0];
      let allSame: boolean = true;
      let minW: number = first.weightKg;
      let maxW: number = first.weightKg;
      for (let i: number = 1; i < item.prescribedSets.length; i++) {
        const cur: PrescribedSetModel = item.prescribedSets[i];
        if (Math.abs(cur.weightKg - first.weightKg) > 0.01 || cur.reps !== first.reps) {
          allSame = false;
        }
        minW = Math.min(minW, cur.weightKg);
        maxW = Math.max(maxW, cur.weightKg);
      }
      if (allSame) {
        const wLabel: string = first.weightKg > 0 ? `${formatCompactKg(first.weightKg)}kg×` : '';
        const rSuffix: string = first.weightKg > 0 ? `${first.reps}` : `${first.reps}次`;
        return `${wLabel}${rSuffix} · ${setsCount}组 · 休${item.restSec}s`;
      }
      if (maxW > minW) {
        return `${formatCompactKg(minW)}–${formatCompactKg(maxW)}kg · ${setsCount}组 · 休${item.restSec}s`;
      }
      const startW: string = first.weightKg > 0 ? `${formatCompactKg(first.weightKg)}kg×` : '';
      return `${startW}${first.reps}起 · ${setsCount}组 · 休${item.restSec}s`;
    }
    const repsStr: string = item.progressionStrategy === 'DOUBLE' &&
      item.repRangeMax !== undefined && item.repRangeMax > item.targetReps
      ? `${item.targetReps}–${item.repRangeMax}`
      : `${Math.max(1, item.targetReps)}`;
    const weightStr: string = item.targetWeightKg > 0
      ? `${formatCompactKg(item.targetWeightKg)}kg×${repsStr}`
      : `${repsStr}次`;
    return `${weightStr} · ${setsCount}组 · 休${item.restSec}s`;
  }

  private getTemplatePreviewRows(tpl: WorkoutTemplateModel): TemplateExercisePreviewRow[] {
    if (tpl.exercises === undefined || tpl.exercises.length === 0) {
      return [];
    }
    const rows: TemplateExercisePreviewRow[] = [];
    const limit: number = Math.min(3, tpl.exercises.length);
    for (let i: number = 0; i < limit; i++) {
      const item: TemplateExerciseModel = tpl.exercises[i];
      const ex: ExerciseModel | undefined = this.findExerciseById(item.exerciseId);
      rows.push({
        key: `${tpl.id}_prev_${i}_${item.exerciseId}`,
        name: ex !== undefined ? ex.name : item.exerciseId,
        summary: this.formatExercisePrescriptionSummary(item),
      });
    }
    return rows;
  }

  private getTemplateExtraCount(tpl: WorkoutTemplateModel): number {
    if (tpl.exercises === undefined) {
      return 0;
    }
    return tpl.exercises.length > 3 ? tpl.exercises.length - 3 : 0;
  }

  private formatSessionDateMmDd(sess: WorkoutSessionModel): string {
    const d: Date = new Date(sess.finishedAtMs ?? sess.startedAtMs);
    const m: string = (d.getMonth() + 1).toString().padStart(2, '0');
    const day: string = d.getDate().toString().padStart(2, '0');
    return `${m}/${day}`;
  }

  private getSessionCompletedSets(sess: WorkoutSessionModel): number {
    let cnt: number = 0;
    for (let i: number = 0; i < sess.exercises.length; i++) {
      for (let j: number = 0; j < sess.exercises[i].sets.length; j++) {
        if (sess.exercises[i].sets[j].completed) {
          cnt++;
        }
      }
    }
    return cnt;
  }

  private getSessionDurationText(sess: WorkoutSessionModel): string {
    const end: number = sess.finishedAtMs ?? sess.startedAtMs;
    const mins: number = Math.max(1, Math.round((end - sess.startedAtMs) / 60000));
    return `${mins} min`;
  }

  private getSessionExerciseBreakdown(sess: WorkoutSessionModel): string[] {
    const lines: string[] = [];
    for (let i: number = 0; i < sess.exercises.length; i++) {
      const ex: WorkoutExerciseLogModel = sess.exercises[i];
      let setsDone: number = 0;
      let exVol: number = 0;
      let best1Rm: number = 0;
      for (let j: number = 0; j < ex.sets.length; j++) {
        const s: WorkoutSetModel = ex.sets[j];
        if (!s.completed) {
          continue;
        }
        setsDone++;
        if (s.weightKg > 0 && s.reps > 0) {
          exVol += s.weightKg * s.reps;
          const rm: number = estimateOneRm(s.weightKg, s.reps);
          if (rm > best1Rm) {
            best1Rm = rm;
          }
        }
      }
      const rmSuffix: string = best1Rm > 0 ? ` · 1RM ${Math.round(best1Rm)} kg` : '';
      lines.push(`${ex.exerciseName} · ${setsDone} 组 · ${Math.round(exVol)} kg${rmSuffix}`);
    }
    return lines;
  }

  private getFilteredExercises(group: MuscleGroup | undefined): ExerciseModel[] {
    if (group === undefined) {
      return this.snapshot.exercises;
    }
    return this.snapshot.exercises.filter((e: ExerciseModel): boolean => e.muscleGroup === group);
  }

  private openExercisePicker(target?: ExerciseSwapTarget): void {
    this.exerciseSwapTarget = target;
    this.exercisePickerFilterGroup = undefined;
    this.exercisePickerQuery = '';
    this.showExercisePicker = true;
  }

  private openExerciseSwap(mode: 'LIVE_SWAP' | 'TEMPLATE_SWAP', index: number, exerciseId: string, name: string): void {
    this.openExercisePicker({
      mode: mode,
      index: index,
      exerciseName: name,
      preferredMuscleGroup: this.findExerciseById(exerciseId)?.muscleGroup,
      excludeExerciseId: exerciseId,
    });
  }

  private getExercisePickerTitle(): string {
    const target: ExerciseSwapTarget | undefined = this.exerciseSwapTarget;
    if (target === undefined) {
      return '添加动作';
    }
    return target.exerciseName.length > 0 ? `替换动作 · ${target.exerciseName}` : '替换动作';
  }

  private getExercisePickerResults(): ExerciseModel[] {
    const target: ExerciseSwapTarget | undefined = this.exerciseSwapTarget;
    const query: string = this.exercisePickerQuery.trim().toLowerCase();
    const matches: ExerciseModel[] = this.getFilteredExercises(this.exercisePickerFilterGroup).filter(
      (exercise: ExerciseModel): boolean => exercise.id !== target?.excludeExerciseId &&
        (target?.mode !== 'TEMPLATE_SWAP' || !this.isExerciseInDrafts(exercise.id)) &&
        exercise.name.toLowerCase().includes(query),
    );
    const preferred: MuscleGroup | undefined = target?.preferredMuscleGroup;
    if (preferred !== undefined) {
      matches.sort((left: ExerciseModel, right: ExerciseModel): number =>
        Number(right.muscleGroup === preferred) - Number(left.muscleGroup === preferred));
    }
    return matches;
  }

  private selectExerciseFromPicker(exercise: ExerciseModel): void {
    const target: ExerciseSwapTarget | undefined = this.exerciseSwapTarget;
    if (exercise.id === target?.excludeExerciseId) {
      return;
    }
    if (target?.mode === 'TEMPLATE_SWAP') {
      this.replaceTemplateExercise(target, exercise);
    } else if (target?.mode === 'LIVE_SWAP') {
      this.replaceLiveExercise(target, exercise);
    } else {
      this.addExerciseToLiveSession(exercise);
    }
    this.showExercisePicker = false;
  }

  private openCreateTemplateSheet(existing?: WorkoutTemplateModel): void {
    this.tplConfirmDelete = false;
    this.tplFilterGroup = undefined;
    const drafts: TemplateExerciseDraft[] = [];
    if (existing !== undefined) {
      this.editingTemplateId = existing.id;
      this.tplNameInput = existing.name;
      this.tplSplitShort = existing.splitShort;
      if (existing.exercises !== undefined && existing.exercises.length > 0) {
        for (let i: number = 0; i < existing.exercises.length; i++) {
          const item: TemplateExerciseModel = existing.exercises[i];
          const ex: ExerciseModel | undefined = this.findExerciseById(item.exerciseId);
          this.nextDraftSeq += 1;
          drafts.push(templateExerciseToDraft(
            item,
            `draft_${this.nextDraftSeq}_${item.exerciseId}`,
            ex !== undefined ? ex.name : item.exerciseId,
            ex !== undefined ? muscleGroupLabel(ex.muscleGroup) : '胸',
          ));
        }
      } else {
        for (let i: number = 0; i < existing.exerciseIds.length; i++) {
          const exId: string = existing.exerciseIds[i];
          const ex: ExerciseModel | undefined = this.findExerciseById(exId);
          this.nextDraftSeq += 1;
          drafts.push({
            key: `draft_${this.nextDraftSeq}_${exId}`,
            exerciseId: exId,
            exerciseName: ex !== undefined ? ex.name : exId,
            muscleLabel: ex !== undefined ? muscleGroupLabel(ex.muscleGroup) : '胸',
            weightText: '',
            repsText: '8',
            setsText: '3',
            restSecText: (ex !== undefined ? ex.defaultRestSec : 90).toString(),
            progressionStrategy: 'CUSTOM',
            incrementStepKg: 2.5,
            repMaxText: '12',
            targetPercent1Rm: 0.80,
            isCustomSetsExpanded: false,
            customSets: [],
          });
        }
      }
      this.tplPickerExpanded = drafts.length === 0;
    } else {
      this.editingTemplateId = '';
      this.tplNameInput = '';
      this.tplSplitShort = '推';
      this.tplPickerExpanded = true;
    }
    this.tplDrafts = drafts;
    this.showTemplateSheet = true;
  }

  private isExerciseInDrafts(exId: string): boolean {
    for (let i: number = 0; i < this.tplDrafts.length; i++) {
      if (this.tplDrafts[i].exerciseId === exId) {
        return true;
      }
    }
    return false;
  }

  private toggleTemplateExercise(ex: ExerciseModel): void {
    if (this.isExerciseInDrafts(ex.id)) {
      this.tplDrafts = this.tplDrafts.filter((d: TemplateExerciseDraft): boolean => d.exerciseId !== ex.id);
    } else {
      this.nextDraftSeq += 1;
      const next: TemplateExerciseDraft[] = this.tplDrafts.slice();
      next.push({
        key: `draft_${this.nextDraftSeq}_${ex.id}`,
        exerciseId: ex.id,
        exerciseName: ex.name,
        muscleLabel: muscleGroupLabel(ex.muscleGroup),
        weightText: '',
        repsText: '8',
        setsText: '3',
        restSecText: ex.defaultRestSec.toString(),
        progressionStrategy: 'CUSTOM',
        incrementStepKg: 2.5,
        repMaxText: '12',
        targetPercent1Rm: 0.80,
        isCustomSetsExpanded: false,
        customSets: [],
      });
      this.tplDrafts = next;
    }
  }

  private updateTemplateDraftAt(index: number, updated: TemplateExerciseDraft): void {
    if (index < 0 || index >= this.tplDrafts.length) {
      return;
    }
    const next: TemplateExerciseDraft[] = this.tplDrafts.slice();
    next[index] = updated;
    this.tplDrafts = next;
  }

  private replaceTemplateExercise(target: ExerciseSwapTarget, replacement: ExerciseModel): void {
    const draft: TemplateExerciseDraft | undefined = this.tplDrafts[target.index];
    if (draft === undefined || draft.exerciseId !== target.excludeExerciseId || this.isExerciseInDrafts(replacement.id)) {
      return;
    }
    this.updateTemplateDraftAt(target.index, {
      key: draft.key,
      exerciseId: replacement.id,
      exerciseName: replacement.name,
      muscleLabel: muscleGroupLabel(replacement.muscleGroup),
      weightText: draft.weightText,
      repsText: draft.repsText,
      setsText: draft.setsText,
      restSecText: draft.restSecText,
      progressionStrategy: draft.progressionStrategy,
      incrementStepKg: draft.incrementStepKg,
      repMaxText: draft.repMaxText,
      targetPercent1Rm: draft.targetPercent1Rm,
      isCustomSetsExpanded: draft.isCustomSetsExpanded,
      customSets: draft.customSets,
      originalPrescription: draft.originalPrescription,
      wasReplaced: true,
    });
  }

  private removeTemplateDraftAt(index: number): void {
    if (index < 0 || index >= this.tplDrafts.length) {
      return;
    }
    const next: TemplateExerciseDraft[] = [];
    for (let i: number = 0; i < this.tplDrafts.length; i++) {
      if (i !== index) {
        next.push(this.tplDrafts[i]);
      }
    }
    this.tplDrafts = next;
  }

  private getEditorTotalVolumeText(): string {
    let total: number = 0;
    for (let i: number = 0; i < this.tplDrafts.length; i++) {
      total += computeDraftVolumeKg(this.tplDrafts[i]);
    }
    return formatVolumeKgText(total);
  }

  private getEditorTotalSets(): number {
    let total: number = 0;
    for (let i: number = 0; i < this.tplDrafts.length; i++) {
      total += draftEffectiveSetCount(this.tplDrafts[i]);
    }
    return total;
  }

  private saveTemplateFromSheet(): void {
    const name: string = this.tplNameInput.trim();
    if (name.length === 0 || this.tplDrafts.length === 0) {
      return;
    }
    const exercises: TemplateExerciseModel[] = [];
    const exerciseIds: string[] = [];
    for (let i: number = 0; i < this.tplDrafts.length; i++) {
      const model: TemplateExerciseModel = draftToTemplateExercise(this.tplDrafts[i]);
      exercises.push(model);
      exerciseIds.push(model.exerciseId);
    }
    const tpl: WorkoutTemplateModel = {
      id: this.editingTemplateId.length > 0 ? this.editingTemplateId : `tpl_${Date.now()}`,
      name: name,
      splitShort: this.tplSplitShort,
      exerciseIds: exerciseIds,
      exercises: exercises,
    };
    LoopLogStore.getInstance().saveTemplate(tpl);
    this.showTemplateSheet = false;
  }

  private openPlanSheet(): void {
    this.planConfirmClear = false;
    if (this.snapshot.templates.length > 0 &&
      this.customCycleTemplateIds.every((id: string): boolean => id.length === 0)) {
      this.customCycleTemplateIds = [this.snapshot.templates[0].id, ''];
    }
    this.showPlanSheet = true;
  }

  private isDayPostponed(day: ResolvedScheduleDayModel, plan: WorkoutPlanModel): boolean {
    return day.shortLabel === '顺延' || (day.isToday && plan.postponedDatesIso.includes(day.dateIso));
  }

  private getDayPillVisual(day: ResolvedScheduleDayModel, plan: WorkoutPlanModel, p: WarmPalette): DayPillVisual {
    const postponed: boolean = this.isDayPostponed(day, plan);
    if (day.status === 'COMPLETED') {
      return {
        bg: p.habitSoft,
        border: withHexAlpha(p.habit, '47'),
        borderWidth: 1,
        top: p.habit,
        bottom: p.habit,
      };
    }
    if (day.status === 'TODAY_WORKOUT') {
      return {
        bg: p.workoutSoft,
        border: p.workout,
        borderWidth: 1.5,
        top: p.workout,
        bottom: p.workout,
      };
    }
    if (day.status === 'TODAY_REST') {
      if (postponed) {
        return {
          bg: p.medSoft,
          border: p.med,
          borderWidth: 1.5,
          top: p.med,
          bottom: p.med,
        };
      }
      return {
        bg: p.surfaceMuted,
        border: p.borderStrong,
        borderWidth: 1,
        top: p.textPrimary,
        bottom: p.textSecondary,
      };
    }
    if (day.status === 'UPCOMING_WORKOUT') {
      return {
        bg: p.canvas,
        border: p.borderSubtle,
        borderWidth: 1,
        top: p.textSecondary,
        bottom: p.textPrimary,
      };
    }
    if (day.status === 'REST') {
      if (postponed) {
        return {
          bg: withHexAlpha(p.medSoft, 'A6'),
          border: p.medSoft,
          borderWidth: 0,
          top: p.med,
          bottom: p.med,
        };
      }
      return {
        bg: p.surfaceRest,
        border: p.surfaceRest,
        borderWidth: 0,
        top: p.textMuted,
        bottom: p.textMuted,
      };
    }
    return {
      bg: withHexAlpha(p.surfaceMuted, 'B3'),
      border: p.surfaceMuted,
      borderWidth: 0,
      top: p.textMuted,
      bottom: p.textMuted,
    };
  }

  private getPlanTodayTemplate(schedule: ActivePlanScheduleSnapshotModel): WorkoutTemplateModel | undefined {
    const tid: string | undefined = schedule.todayDay.templateId;
    if (tid === undefined) {
      return undefined;
    }
    return this.snapshot.templates.find((t: WorkoutTemplateModel): boolean => t.id === tid);
  }

  private getPlanTodayTemplateName(schedule: ActivePlanScheduleSnapshotModel): string {
    const tpl: WorkoutTemplateModel | undefined = this.getPlanTodayTemplate(schedule);
    return tpl !== undefined ? tpl.name : '今日训练';
  }

  private getPlanTodayMetricsText(schedule: ActivePlanScheduleSnapshotModel): string {
    const tpl: WorkoutTemplateModel | undefined = this.getPlanTodayTemplate(schedule);
    if (tpl === undefined) {
      return '';
    }
    const exCount: number = this.getTemplateExerciseCount(tpl);
    if (exCount <= 0) {
      return '';
    }
    const vol: number = WorkoutLogic.calculateTemplatePrescribedVolumeKg(tpl);
    return `${exCount} 动作 · 预计容量 ${formatVolumeKgText(vol)}`;
  }

  private getSlotDayCaption(plan: WorkoutPlanModel, slot: WorkoutPlanSlotModel): string {
    if (plan.scheduleMode === 'FIXED_WEEKLY') {
      return WEEKDAY_SHORT_LABELS[slot.dayKey - 1] ?? `${slot.dayKey}`;
    }
    return `D${slot.dayKey + 1}`;
  }

  private cycleTemplateSelection(currentId: string): string {
    const tpls: WorkoutTemplateModel[] = this.snapshot.templates;
    if (tpls.length === 0) {
      return '';
    }
    if (currentId.length === 0) {
      return tpls[0].id;
    }
    for (let i: number = 0; i < tpls.length; i++) {
      if (tpls[i].id === currentId) {
        return i + 1 < tpls.length ? tpls[i + 1].id : '';
      }
    }
    return tpls[0].id;
  }

  private cycleWeeklySlotAt(index: number): void {
    if (index < 0 || index >= this.customWeeklyTemplateIds.length) {
      return;
    }
    const next: string[] = this.customWeeklyTemplateIds.slice();
    next[index] = this.cycleTemplateSelection(next[index]);
    this.customWeeklyTemplateIds = next;
  }

  private cycleCycleSlotAt(index: number): void {
    if (index < 0 || index >= this.customCycleTemplateIds.length) {
      return;
    }
    const next: string[] = this.customCycleTemplateIds.slice();
    next[index] = this.cycleTemplateSelection(next[index]);
    this.customCycleTemplateIds = next;
  }

  private applyCyclePreset(onDays: number, offDays: number): void {
    const tpls: WorkoutTemplateModel[] = this.snapshot.templates;
    const next: string[] = [];
    for (let i: number = 0; i < onDays; i++) {
      next.push(tpls.length > 0 ? tpls[i % tpls.length].id : '');
    }
    for (let i: number = 0; i < offDays; i++) {
      next.push('');
    }
    this.customCycleTemplateIds = next;
  }

  private addCycleSlotDay(): void {
    const next: string[] = this.customCycleTemplateIds.slice();
    next.push('');
    this.customCycleTemplateIds = next;
  }

  private removeCycleSlotDay(index: number): void {
    if (this.customCycleTemplateIds.length <= 2) {
      return;
    }
    const next: string[] = [];
    for (let i: number = 0; i < this.customCycleTemplateIds.length; i++) {
      if (i !== index) {
        next.push(this.customCycleTemplateIds[i]);
      }
    }
    this.customCycleTemplateIds = next;
  }

  private getCustomSlotRows(isWeekly: boolean): PlanCustomSlotRow[] {
    const source: string[] = isWeekly ? this.customWeeklyTemplateIds : this.customCycleTemplateIds;
    const rows: PlanCustomSlotRow[] = [];
    for (let i: number = 0; i < source.length; i++) {
      const tid: string = source[i];
      const tpl: WorkoutTemplateModel | undefined = tid.length > 0
        ? this.snapshot.templates.find((t: WorkoutTemplateModel): boolean => t.id === tid)
        : undefined;
      rows.push({
        index: i,
        dayTitle: isWeekly ? (WEEKDAY_FULL_LABELS[i] ?? `周${i + 1}`) : `第 ${i + 1} 天`,
        templateId: tpl !== undefined ? tpl.id : '',
        templateName: tpl !== undefined ? tpl.name : '休息日',
        splitShort: tpl !== undefined ? tpl.splitShort : '',
      });
    }
    return rows;
  }

  private hasCustomWorkoutSlot(): boolean {
    const source: string[] = this.customPlanMode === 'FIXED_WEEKLY'
      ? this.customWeeklyTemplateIds
      : this.customCycleTemplateIds;
    for (let i: number = 0; i < source.length; i++) {
      const tid: string = source[i];
      if (tid.length > 0 && this.snapshot.templates.some((t: WorkoutTemplateModel): boolean => t.id === tid)) {
        return true;
      }
    }
    return false;
  }

  private saveCustomPlanFromSheet(): void {
    if (!this.hasCustomWorkoutSlot()) {
      return;
    }
    const isWeekly: boolean = this.customPlanMode === 'FIXED_WEEKLY';
    const source: string[] = isWeekly ? this.customWeeklyTemplateIds : this.customCycleTemplateIds;
    const slots: WorkoutPlanSlotModel[] = [];
    let workoutCount: number = 0;
    for (let i: number = 0; i < source.length; i++) {
      const tid: string = source[i];
      const tpl: WorkoutTemplateModel | undefined = tid.length > 0
        ? this.snapshot.templates.find((t: WorkoutTemplateModel): boolean => t.id === tid)
        : undefined;
      const dayKey: number = isWeekly ? i + 1 : i;
      if (tpl !== undefined) {
        workoutCount += 1;
        const shortLabel: string = tpl.splitShort.trim().length > 0
          ? tpl.splitShort
          : (tpl.name.length > 0 ? tpl.name.slice(0, 2) : '练');
        slots.push({ dayKey: dayKey, templateId: tpl.id, shortLabel: shortLabel });
      } else {
        slots.push({ dayKey: dayKey, shortLabel: '休' });
      }
    }
    const restCount: number = slots.length - workoutCount;
    const safeName: string = this.customPlanName.trim().length > 0 ? this.customPlanName.trim() : '我的自定义计划';
    const badge: string = isWeekly ? `一周 ${workoutCount} 练` : `练${workoutCount}休${restCount}`;
    const summary: string = isWeekly
      ? `自定义按星期排期 · 每周 ${workoutCount} 次训练`
      : `自定义 ${slots.length} 天滚动循环 · ${workoutCount} 练 ${restCount} 休`;
    const plan: WorkoutPlanModel = {
      id: `custom_${Date.now()}`,
      name: safeName,
      cadenceBadge: badge,
      scienceSummary: summary,
      scheduleMode: this.customPlanMode,
      startDateIso: this.snapshot.todayIso,
      slots: slots,
      isCustom: true,
      postponedDatesIso: [],
    };
    LoopLogStore.getInstance().saveCustomPlan(plan);
    this.showPlanSheet = false;
  }

  private getLiveHint(exIdx: number): ProgressionRecommendationModel | undefined {
    if (exIdx < 0 || exIdx >= this.liveExerciseHints.length) {
      return undefined;
    }
    return this.liveExerciseHints[exIdx];
  }

  private getExerciseCompletedVolumeKg(exLog: WorkoutExerciseLogModel): number {
    let total: number = 0;
    for (let i: number = 0; i < exLog.sets.length; i++) {
      const s: WorkoutSetModel = exLog.sets[i];
      if (s.completed && s.weightKg > 0 && s.reps > 0) {
        total += s.weightKg * s.reps;
      }
    }
    return total;
  }

  @Builder
  private buildSplitBadge(splitShort: string, p: WarmPalette) {
    Stack({ alignContent: Alignment.Center }) {
      Text(splitShort.length > 0 ? splitShort : '练')
        .fontSize(12)
        .fontWeight(FontWeight.Bold)
        .fontColor(p.workout)
        .maxLines(1)
    }
    .width(28)
    .height(28)
    .borderRadius(10)
    .backgroundColor(p.workoutSoft)
  }

  @Builder
  private buildMuscleFilterBar(
    getSelected: () => MuscleGroup | undefined,
    p: WarmPalette,
    onSelect: (g: MuscleGroup | undefined) => void,
  ) {
    Scroll() {
      Row({ space: 6 }) {
        Text('全部')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(getSelected() === undefined ? p.onAccent : p.textPrimary)
          .padding({ left: 12, right: 12, top: 6, bottom: 6 })
          .borderRadius(999)
          .backgroundColor(getSelected() === undefined ? p.workout : p.surfaceMuted)
          .onClick((): void => {
            onSelect(undefined);
          })

        ForEach(MUSCLE_GROUPS, (g: MuscleGroup): void => {
          Text(muscleGroupLabel(g))
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(getSelected() === g ? p.onAccent : p.textPrimary)
            .padding({ left: 12, right: 12, top: 6, bottom: 6 })
            .borderRadius(999)
            .backgroundColor(getSelected() === g ? p.workout : p.surfaceMuted)
            .onClick((): void => {
              onSelect(g);
            })
        }, (g: MuscleGroup): string => g)
      }
    }
    .width('100%')
    .scrollable(ScrollDirection.Horizontal)
    .scrollBar(BarState.Off)
  }

  @Builder
  private buildWorkoutPlanCard(p: WarmPalette) {
    Column({ space: 12 }) {
      if (this.snapshot.activePlanSchedule === undefined) {
        Column({ space: 10 }) {
          Column({ space: 3 }) {
            Text('选择科学训练计划')
              .fontSize(16)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textPrimary)
            Text('循证分化编排与 7 日课表，支持临时顺延与自定义循环')
              .fontSize(12)
              .fontColor(p.textSecondary)
          }
          .alignItems(HorizontalAlign.Start)
          .width('100%')

          Flex({ wrap: FlexWrap.Wrap, space: { main: LengthMetrics.vp(6), cross: LengthMetrics.vp(6) } }) {
            ForEach(PLAN_PREVIEW_CHIPS, (chipLabel: string): void => {
              Text(chipLabel)
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.workout)
                .padding({ left: 10, right: 10, top: 5, bottom: 5 })
                .borderRadius(999)
                .backgroundColor(p.workoutSoft)
                .onClick((): void => {
                  this.openPlanSheet();
                })
            }, (chipLabel: string): string => chipLabel)
          }
          .width('100%')

          Button('挑选 / 排期计划')
            .width('100%')
            .height(42)
            .borderRadius(999)
            .backgroundColor(p.workout)
            .fontColor(p.onAccent)
            .fontSize(13)
            .fontWeight(FontWeight.Bold)
            .onClick((): void => {
              this.openPlanSheet();
            })
        }
        .width('100%')
      } else {
        // Header row: Plan name + cadence badge + switch/schedule button
        Row() {
          Row({ space: 8 }) {
            Text(this.snapshot.activePlanSchedule.plan.name)
              .fontSize(14)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textPrimary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .layoutWeight(1)
            Text(this.snapshot.activePlanSchedule.plan.cadenceBadge)
              .fontSize(11)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.workout)
              .maxLines(1)
              .padding({ left: 8, right: 8, top: 3, bottom: 3 })
              .borderRadius(999)
              .backgroundColor(p.workoutSoft)
          }
          .layoutWeight(1)
          .padding({ right: 8 })

          Text('切换/排期')
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.textPrimary)
            .padding({ left: 11, right: 11, top: 5, bottom: 5 })
            .borderRadius(999)
            .backgroundColor(p.surfaceMuted)
            .onClick((): void => {
              this.openPlanSheet();
            })
        }
        .width('100%')

        // 7-day Schedule Strip
        Row({ space: 5 }) {
          ForEach(this.snapshot.activePlanSchedule.weekDays, (day: ResolvedScheduleDayModel): void => {
            Column({ space: 3 }) {
              Text(day.dayLabel)
                .fontSize(11)
                .fontWeight(day.isToday ? FontWeight.Bold : FontWeight.Medium)
                .fontColor(this.getDayPillVisual(day, this.snapshot.activePlanSchedule!.plan, p).top)
                .textAlign(TextAlign.Center)
                .maxLines(1)
              Text(day.status === 'COMPLETED' ? '✓' : day.shortLabel)
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.getDayPillVisual(day, this.snapshot.activePlanSchedule!.plan, p).bottom)
                .textAlign(TextAlign.Center)
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
            }
            .layoutWeight(1)
            .padding({ top: 8, bottom: 8, left: 2, right: 2 })
            .borderRadius(14)
            .backgroundColor(this.getDayPillVisual(day, this.snapshot.activePlanSchedule!.plan, p).bg)
            .border({
              width: this.getDayPillVisual(day, this.snapshot.activePlanSchedule!.plan, p).borderWidth,
              color: this.getDayPillVisual(day, this.snapshot.activePlanSchedule!.plan, p).border,
            })
          }, (day: ResolvedScheduleDayModel): string => day.dateIso)
        }
        .width('100%')

        // Today Action Box
        if (this.snapshot.activePlanSchedule.todayDay.status === 'TODAY_WORKOUT' &&
          this.snapshot.activePlanSchedule.todayDay.templateId !== undefined) {
          Column({ space: 10 }) {
            Column({ space: 2 }) {
              Text(this.getPlanTodayTemplateName(this.snapshot.activePlanSchedule))
                .fontSize(14)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.textPrimary)
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
              if (this.getPlanTodayMetricsText(this.snapshot.activePlanSchedule).length > 0) {
                Text(this.getPlanTodayMetricsText(this.snapshot.activePlanSchedule))
                  .fontSize(11)
                  .fontColor(p.textSecondary)
              }
            }
            .alignItems(HorizontalAlign.Start)
            .width('100%')

            Row({ space: 8 }) {
              Button('开始今日训练')
                .layoutWeight(1.4)
                .height(38)
                .borderRadius(999)
                .backgroundColor(p.workout)
                .fontColor(p.onAccent)
                .fontSize(13)
                .fontWeight(FontWeight.Bold)
                .onClick((): void => {
                  this.startTemplateById(this.snapshot.activePlanSchedule?.todayDay.templateId);
                })

              Button('顺延 1 天')
                .layoutWeight(1)
                .height(38)
                .borderRadius(999)
                .backgroundColor(p.surface)
                .border({ width: 1.5, color: p.workout })
                .fontColor(p.workout)
                .fontSize(13)
                .fontWeight(FontWeight.Bold)
                .onClick((): void => {
                  LoopLogStore.getInstance().postponeTodaySchedule();
                })
            }
            .width('100%')
          }
          .width('100%')
          .padding(12)
          .borderRadius(16)
          .backgroundColor(withHexAlpha(p.workoutSoft, '8C'))
          .border({ width: 1, color: withHexAlpha(p.workout, '38') })
        } else if (this.snapshot.activePlanSchedule.todayDay.status === 'COMPLETED') {
          Row() {
            Column({ space: 2 }) {
              Text('今日计划已完成 ✓')
                .fontSize(14)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.habit)
              if (this.snapshot.activePlanSchedule.todayDay.templateId !== undefined) {
                Text(this.getPlanTodayTemplateName(this.snapshot.activePlanSchedule))
                  .fontSize(11)
                  .fontColor(p.textSecondary)
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })
              }
            }
            .alignItems(HorizontalAlign.Start)
            .layoutWeight(1)

            if (this.snapshot.activePlanSchedule.nextWorkoutLabel !== undefined &&
              this.snapshot.activePlanSchedule.nextWorkoutLabel.length > 0) {
              Text(`下一课 · ${this.snapshot.activePlanSchedule.nextWorkoutLabel}`)
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.habit)
            }
          }
          .width('100%')
          .padding({ left: 14, right: 14, top: 12, bottom: 12 })
          .borderRadius(16)
          .backgroundColor(p.habitSoft)
          .border({ width: 1, color: withHexAlpha(p.habit, '47') })
        } else if (this.isDayPostponed(this.snapshot.activePlanSchedule.todayDay, this.snapshot.activePlanSchedule.plan)) {
          Column({ space: 8 }) {
            Text('今日已顺延 · 明日继续训练')
              .fontSize(14)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.med)
              .width('100%')

            Row({ space: 8 }) {
              Button('撤销顺延')
                .layoutWeight(1)
                .height(36)
                .borderRadius(999)
                .backgroundColor(p.surface)
                .border({ width: 1.5, color: p.med })
                .fontColor(p.med)
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .onClick((): void => {
                  LoopLogStore.getInstance().undoPostponeTodaySchedule();
                })

              if (this.snapshot.activePlanSchedule.nextWorkoutTemplateId !== undefined) {
                Button(this.snapshot.activePlanSchedule.nextWorkoutLabel !== undefined &&
                  this.snapshot.activePlanSchedule.nextWorkoutLabel.length > 0
                  ? `提前开练 · ${this.snapshot.activePlanSchedule.nextWorkoutLabel}`
                  : '提前开练')
                  .layoutWeight(1)
                  .height(36)
                  .borderRadius(999)
                  .backgroundColor(p.surfaceMuted)
                  .fontColor(p.textPrimary)
                  .fontSize(12)
                  .fontWeight(FontWeight.Bold)
                  .onClick((): void => {
                    this.startTemplateById(this.snapshot.activePlanSchedule?.nextWorkoutTemplateId);
                  })
              }
            }
            .width('100%')
          }
          .width('100%')
          .padding(12)
          .borderRadius(16)
          .backgroundColor(withHexAlpha(p.medSoft, 'B8'))
          .border({ width: 1, color: withHexAlpha(p.med, '47') })
        } else {
          Row() {
            Column({ space: 2 }) {
              Text('今日休息 · 肌群恢复日')
                .fontSize(14)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.textPrimary)
              if (this.snapshot.activePlanSchedule.nextWorkoutLabel !== undefined &&
                this.snapshot.activePlanSchedule.nextWorkoutLabel.length > 0) {
                Text(`下一课：${this.snapshot.activePlanSchedule.nextWorkoutLabel}`)
                  .fontSize(11)
                  .fontColor(p.textSecondary)
              }
            }
            .alignItems(HorizontalAlign.Start)
            .layoutWeight(1)
            .padding({ right: 8 })

            if (this.snapshot.activePlanSchedule.nextWorkoutTemplateId !== undefined) {
              Text('提前开练下一课')
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.workout)
                .padding({ left: 11, right: 11, top: 7, bottom: 7 })
                .borderRadius(999)
                .backgroundColor(p.workoutSoft)
                .border({ width: 1.5, color: p.workout })
                .onClick((): void => {
                  this.startTemplateById(this.snapshot.activePlanSchedule?.nextWorkoutTemplateId);
                })
            }
          }
          .width('100%')
          .padding({ left: 12, right: 12, top: 11, bottom: 11 })
          .borderRadius(16)
          .backgroundColor(p.surfaceRest)
          .border({ width: 1, color: p.borderSubtle })
        }
      }
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 14, bottom: 14 })
    .borderRadius(WARM_CARD_RADIUS)
    .backgroundColor(p.surface)
    .border({ width: p.isDark ? 1 : 0, color: p.borderSubtle })
    .shadow({ radius: 16, color: p.cardShadow, offsetX: 0, offsetY: 6 })
  }

  @Builder
  private buildWorkoutPlanSheet(p: WarmPalette) {
    Column({ space: 12 }) {
      Row() {
        Text('训练计划与排期')
          .fontSize(17)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
        Blank()
        Text('关闭')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
          .padding({ left: 12, right: 12, top: 6, bottom: 6 })
          .borderRadius(999)
          .backgroundColor(p.surfaceMuted)
          .onClick((): void => {
            this.showPlanSheet = false;
          })
      }
      .width('100%')

      // Segmented tabs: 科学计划 | 自定义排期
      Row({ space: 4 }) {
        ForEach(PLAN_SHEET_TABS, (tab: PlanSheetTabOption): void => {
          Text(tab.label)
            .layoutWeight(1)
            .textAlign(TextAlign.Center)
            .fontSize(13)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.planSheetTab === tab.index ? p.onAccent : p.textSecondary)
            .padding({ top: 8, bottom: 8 })
            .borderRadius(999)
            .backgroundColor(this.planSheetTab === tab.index ? p.workout : p.surfaceMuted)
            .onClick((): void => {
              this.planSheetTab = tab.index;
            })
        }, (tab: PlanSheetTabOption): string => tab.index.toString())
      }
      .width('100%')
      .padding(4)
      .borderRadius(999)
      .backgroundColor(p.surfaceMuted)

      if (this.planSheetTab === 0) {
        Scroll() {
          Column({ space: 10 }) {
            ForEach(BUILT_IN_PLAN_BUNDLES, (bundle: BuiltInPlanBundleModel): void => {
              Column({ space: 10 }) {
                Row() {
                  Text(bundle.plan.name)
                    .fontSize(14)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(p.textPrimary)
                    .maxLines(1)
                    .textOverflow({ overflow: TextOverflow.Ellipsis })
                    .layoutWeight(1)
                    .padding({ right: 8 })

                  Row({ space: 6 }) {
                    if (this.snapshot.activePlanSchedule?.plan.id === bundle.plan.id) {
                      Text('当前启用 ✓')
                        .fontSize(11)
                        .fontWeight(FontWeight.Bold)
                        .fontColor(p.habit)
                        .padding({ left: 8, right: 8, top: 3, bottom: 3 })
                        .borderRadius(999)
                        .backgroundColor(p.habitSoft)
                    }
                    Text(bundle.plan.cadenceBadge)
                      .fontSize(11)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.workout)
                      .padding({ left: 8, right: 8, top: 3, bottom: 3 })
                      .borderRadius(999)
                      .backgroundColor(p.workoutSoft)
                  }
                }
                .width('100%')

                Row({ space: 4 }) {
                  ForEach(bundle.plan.slots, (slot: WorkoutPlanSlotModel): void => {
                    Column({ space: 1 }) {
                      Text(this.getSlotDayCaption(bundle.plan, slot))
                        .fontSize(10)
                        .fontColor(p.textMuted)
                        .maxLines(1)
                      Text(slot.shortLabel)
                        .fontSize(11)
                        .fontWeight(FontWeight.Bold)
                        .fontColor(slot.templateId === undefined ? p.textMuted : p.workout)
                        .maxLines(1)
                        .textOverflow({ overflow: TextOverflow.Ellipsis })
                    }
                    .layoutWeight(1)
                    .padding({ top: 5, bottom: 5, left: 2, right: 2 })
                    .borderRadius(10)
                    .backgroundColor(slot.templateId === undefined ? p.surfaceMuted : p.workoutSoft)
                  }, (slot: WorkoutPlanSlotModel): string => `${bundle.plan.id}_slot_${slot.dayKey}`)
                }
                .width('100%')

                Text(bundle.plan.scienceSummary)
                  .fontSize(11)
                  .fontColor(p.textSecondary)
                  .width('100%')

                Button(this.snapshot.activePlanSchedule?.plan.id === bundle.plan.id ? '重新启用此计划' : '启用此计划')
                  .width('100%')
                  .height(38)
                  .borderRadius(999)
                  .backgroundColor(this.snapshot.activePlanSchedule?.plan.id === bundle.plan.id
                    ? p.workoutSoft
                    : p.workout)
                  .border({
                    width: this.snapshot.activePlanSchedule?.plan.id === bundle.plan.id ? 1.5 : 0,
                    color: p.workout,
                  })
                  .fontColor(this.snapshot.activePlanSchedule?.plan.id === bundle.plan.id ? p.workout : p.onAccent)
                  .fontSize(13)
                  .fontWeight(FontWeight.Bold)
                  .onClick((): void => {
                    LoopLogStore.getInstance().activateBuiltInPlan(bundle.plan.id);
                    this.showPlanSheet = false;
                  })
              }
              .width('100%')
              .padding(14)
              .borderRadius(18)
              .backgroundColor(p.canvas)
              .border({
                width: this.snapshot.activePlanSchedule?.plan.id === bundle.plan.id ? 1.5 : 1,
                color: this.snapshot.activePlanSchedule?.plan.id === bundle.plan.id ? p.workout : p.borderSubtle,
              })
            }, (bundle: BuiltInPlanBundleModel): string => bundle.plan.id)

            if (this.snapshot.activePlanSchedule !== undefined) {
              Text(this.planConfirmClear ? '再次点击确认停用当前计划' : '停用当前计划')
                .width('100%')
                .textAlign(TextAlign.Center)
                .fontSize(13)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.planConfirmClear ? p.danger : p.textSecondary)
                .padding({ top: 9, bottom: 9 })
                .borderRadius(999)
                .backgroundColor(this.planConfirmClear ? p.dangerSoft : p.surfaceMuted)
                .onClick((): void => {
                  if (this.planConfirmClear) {
                    LoopLogStore.getInstance().clearActivePlan();
                    this.showPlanSheet = false;
                  } else {
                    this.planConfirmClear = true;
                  }
                })
            }
          }
          .width('100%')
        }
        .layoutWeight(1)
        .scrollBar(BarState.Off)
      } else {
        Scroll() {
          Column({ space: 10 }) {
            TextInput({ text: this.customPlanName, placeholder: '我的自定义计划' })
              .height(44)
              .borderRadius(WARM_INPUT_RADIUS)
              .backgroundColor(p.canvas)
              .fontColor(p.textPrimary)
              .placeholderColor(p.textMuted)
              .onChange((val: string): void => {
                this.customPlanName = val;
              })

            Row({ space: 8 }) {
              Text('按星期排期')
                .layoutWeight(1)
                .textAlign(TextAlign.Center)
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.customPlanMode === 'FIXED_WEEKLY' ? p.onAccent : p.textPrimary)
                .padding({ top: 8, bottom: 8 })
                .borderRadius(999)
                .backgroundColor(this.customPlanMode === 'FIXED_WEEKLY' ? p.workout : p.surfaceMuted)
                .onClick((): void => {
                  this.customPlanMode = 'FIXED_WEEKLY';
                })

              Text('滚动循环')
                .layoutWeight(1)
                .textAlign(TextAlign.Center)
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.customPlanMode === 'ROLLING_CYCLE' ? p.onAccent : p.textPrimary)
                .padding({ top: 8, bottom: 8 })
                .borderRadius(999)
                .backgroundColor(this.customPlanMode === 'ROLLING_CYCLE' ? p.workout : p.surfaceMuted)
                .onClick((): void => {
                  this.customPlanMode = 'ROLLING_CYCLE';
                })
            }
            .width('100%')

            if (this.snapshot.templates.length === 0) {
              Text('当前还没有可用训练模板，请先切换到「科学计划」启用一套计划，或返回主页点击「+ 新建」创建模板。')
                .width('100%')
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.med)
                .padding(12)
                .borderRadius(14)
                .backgroundColor(p.medSoft)
            }

            if (this.customPlanMode === 'FIXED_WEEKLY') {
              ForEach(this.getCustomSlotRows(true), (row: PlanCustomSlotRow): void => {
                Row() {
                  Row({ space: 10 }) {
                    Text(row.dayTitle)
                      .width(46)
                      .fontSize(12)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.textSecondary)

                    if (row.templateId.length === 0) {
                      Text('休息日')
                        .fontSize(13)
                        .fontWeight(FontWeight.Bold)
                        .fontColor(p.textMuted)
                    } else {
                      Row({ space: 6 }) {
                        this.buildSplitBadge(row.splitShort, p)
                        Text(row.templateName)
                          .fontSize(13)
                          .fontWeight(FontWeight.Bold)
                          .fontColor(p.textPrimary)
                          .maxLines(1)
                          .textOverflow({ overflow: TextOverflow.Ellipsis })
                          .layoutWeight(1)
                      }
                      .layoutWeight(1)
                    }
                  }
                  .layoutWeight(1)

                  Text('点击切换')
                    .fontSize(11)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(p.workout)
                }
                .width('100%')
                .padding({ left: 12, right: 12, top: 10, bottom: 10 })
                .borderRadius(14)
                .backgroundColor(p.canvas)
                .border({ width: 1, color: p.borderSubtle })
                .onClick((): void => {
                  this.cycleWeeklySlotAt(row.index);
                })
              }, (row: PlanCustomSlotRow): string => `w_${row.index}_${row.templateId}`)
            } else {
              Column({ space: 6 }) {
                Text('快捷节律预设')
                  .fontSize(11)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(p.textSecondary)
                  .width('100%')

                Row({ space: 8 }) {
                  ForEach(CYCLE_PRESETS, (preset: CyclePresetOption): void => {
                    Text(preset.label)
                      .layoutWeight(1)
                      .textAlign(TextAlign.Center)
                      .fontSize(12)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.textPrimary)
                      .padding({ top: 7, bottom: 7 })
                      .borderRadius(999)
                      .backgroundColor(p.surfaceMuted)
                      .onClick((): void => {
                        this.applyCyclePreset(preset.onDays, preset.offDays);
                      })
                  }, (preset: CyclePresetOption): string => preset.label)
                }
                .width('100%')
              }
              .width('100%')

              ForEach(this.getCustomSlotRows(false), (row: PlanCustomSlotRow): void => {
                Row() {
                  Row({ space: 10 }) {
                    Text(row.dayTitle)
                      .width(52)
                      .fontSize(12)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.textSecondary)

                    if (row.templateId.length === 0) {
                      Text('休息日')
                        .fontSize(13)
                        .fontWeight(FontWeight.Bold)
                        .fontColor(p.textMuted)
                    } else {
                      Row({ space: 6 }) {
                        this.buildSplitBadge(row.splitShort, p)
                        Text(row.templateName)
                          .fontSize(13)
                          .fontWeight(FontWeight.Bold)
                          .fontColor(p.textPrimary)
                          .maxLines(1)
                          .textOverflow({ overflow: TextOverflow.Ellipsis })
                          .layoutWeight(1)
                      }
                      .layoutWeight(1)
                    }
                  }
                  .layoutWeight(1)

                  Row({ space: 8 }) {
                    Text('切换')
                      .fontSize(11)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.workout)

                    if (this.customCycleTemplateIds.length > 2) {
                      Stack({ alignContent: Alignment.Center }) {
                        Text('×')
                          .fontSize(12)
                          .fontWeight(FontWeight.Bold)
                          .fontColor(p.textSecondary)
                      }
                      .width(22)
                      .height(22)
                      .borderRadius(999)
                      .backgroundColor(p.surfaceMuted)
                      .onClick((): void => {
                        this.removeCycleSlotDay(row.index);
                      })
                    }
                  }
                }
                .width('100%')
                .padding({ left: 12, right: 12, top: 10, bottom: 10 })
                .borderRadius(14)
                .backgroundColor(p.canvas)
                .border({ width: 1, color: p.borderSubtle })
                .onClick((): void => {
                  this.cycleCycleSlotAt(row.index);
                })
              }, (row: PlanCustomSlotRow): string => `c_${row.index}_${row.templateId}_${this.customCycleTemplateIds.length}`)

              Text('+ 添加循环日')
                .width('100%')
                .textAlign(TextAlign.Center)
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.workout)
                .padding({ top: 9, bottom: 9 })
                .borderRadius(999)
                .backgroundColor(p.workoutSoft)
                .border({ width: 1.5, color: p.workout })
                .onClick((): void => {
                  this.addCycleSlotDay();
                })
            }
          }
          .width('100%')
        }
        .layoutWeight(1)
        .scrollBar(BarState.Off)

        Button(this.hasCustomWorkoutSlot() ? '保存并启用排期' : '保存并启用排期（请至少安排 1 个训练日）')
          .width('100%')
          .height(44)
          .borderRadius(999)
          .backgroundColor(p.workout)
          .fontColor(p.onAccent)
          .fontSize(14)
          .fontWeight(FontWeight.Bold)
          .enabled(this.hasCustomWorkoutSlot())
          .opacity(this.hasCustomWorkoutSlot() ? 1.0 : 0.45)
          .onClick((): void => {
            this.saveCustomPlanFromSheet();
          })
      }
    }
    .width('100%')
    .height('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  @Builder
  private buildHeroCard(p: WarmPalette) {
    Column() {
      if (this.activeSession === undefined) {
        Row() {
          Text('自由训练')
            .fontSize(16)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.isDark ? p.workout : '#FFFFFF')
          Blank()
          Text('+ 开始训练')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.isDark ? p.onAccent : p.workout)
            .padding({ left: 14, right: 14, top: 8, bottom: 8 })
            .borderRadius(999)
            .backgroundColor(p.isDark ? p.workout : '#FFFFFF')
            .onClick((): void => {
              this.startFreeWorkout();
            })
        }
        .width('100%')
        .onClick((): void => {
          this.startFreeWorkout();
        })
      } else {
        Row() {
          Column({ space: 4 }) {
            Row({ space: 8 }) {
              Row()
                .width(9)
                .height(9)
                .borderRadius(999)
                .backgroundColor(p.isDark ? p.workout : '#FFFFFF')
              Text(`继续训练 · ${this.activeSession.title}`)
                .fontSize(15)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.isDark ? p.workout : '#FFFFFF')
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
                .layoutWeight(1)
            }
            Text(formatElapsedMmSs(this.liveElapsedSec))
              .fontSize(14)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.isDark ? p.workout : '#E6FFFFFF')
          }
          .alignItems(HorizontalAlign.Start)
          .layoutWeight(1)
          .padding({ right: 10 })

          Text('继续')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.isDark ? p.onAccent : p.workout)
            .padding({ left: 14, right: 14, top: 8, bottom: 8 })
            .borderRadius(999)
            .backgroundColor(p.isDark ? p.workout : '#FFFFFF')
            .onClick((): void => {
              this.openLiveOverlay();
            })
        }
        .width('100%')
        .onClick((): void => {
          this.openLiveOverlay();
        })
      }
    }
    .width('100%')
    .padding({ left: 18, right: 18, top: 15, bottom: 15 })
    .borderRadius(WARM_CARD_RADIUS)
    .backgroundColor(p.isDark ? p.workoutSoft : p.workout)
    .shadow({ radius: 16, color: p.cardShadow, offsetX: 0, offsetY: 6 })
  }

  @Builder
  private buildWeeklyRecoveryCard(p: WarmPalette) {
    Column({ space: 10 }) {
      Row() {
        Text('本周训练')
          .fontSize(14)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
        Blank()
        Text(`${this.getWeeklySessions().length} 练 · ${this.getWeeklyVolumeTonsText()} 吨`)
          .fontSize(14)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.workout)
      }
      .width('100%')

      Flex({ wrap: FlexWrap.Wrap, space: { main: LengthMetrics.vp(6), cross: LengthMetrics.vp(6) } }) {
        ForEach(this.getRecoveryChips(), (chip: MuscleRecoveryItem): void => {
          Text(`${chip.label} · ${chip.statusText}`)
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(chip.level === 'READY' ? p.habit : (chip.level === 'RECENT' ? p.workout : p.textSecondary))
            .padding({ left: 10, right: 10, top: 4, bottom: 4 })
            .borderRadius(999)
            .backgroundColor(chip.level === 'READY' ? p.habitSoft : (chip.level === 'RECENT' ? p.workoutSoft : p.surfaceMuted))
        }, (chip: MuscleRecoveryItem): string => chip.group)
      }
      .width('100%')
    }
    .width('100%')
    .padding({ left: 18, right: 18, top: 14, bottom: 14 })
    .borderRadius(WARM_CARD_RADIUS)
    .backgroundColor(p.surface)
    .border({ width: p.isDark ? 1 : 0, color: p.borderSubtle })
    .shadow({ radius: 16, color: p.cardShadow, offsetX: 0, offsetY: 6 })
  }

  @Builder
  private buildTemplateCard(tpl: WorkoutTemplateModel, p: WarmPalette) {
    Column({ space: 8 }) {
      Row() {
        Row({ space: 8 }) {
          this.buildSplitBadge(tpl.splitShort, p)
          Text(tpl.name)
            .fontSize(14)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.textPrimary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .layoutWeight(1)
        }
        .layoutWeight(1)
        .padding({ right: 8 })

        Text('开练')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.isRecommendedTemplate(tpl) ? p.onAccent : p.workout)
          .padding({ left: 14, right: 14, top: 6, bottom: 6 })
          .borderRadius(999)
          .backgroundColor(this.isRecommendedTemplate(tpl) ? p.workout : p.workoutSoft)
          .border({
            width: this.isRecommendedTemplate(tpl) ? 0 : 1.5,
            color: p.workout,
          })
          .onClick((): void => {
            this.startTemplateWorkout(tpl);
          })
      }
      .width('100%')

      Flex({
        wrap: FlexWrap.Wrap,
        space: { main: LengthMetrics.vp(6), cross: LengthMetrics.vp(6) },
        alignItems: ItemAlign.Center,
      }) {
        if (this.isRecommendedTemplate(tpl)) {
          Text('推荐')
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.workout)
            .padding({ left: 8, right: 8, top: 3, bottom: 3 })
            .borderRadius(999)
            .backgroundColor(p.workoutSoft)
        }

        Text(this.getTemplateStrategyBadge(tpl))
          .fontSize(11)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.habit)
          .padding({ left: 8, right: 8, top: 3, bottom: 3 })
          .borderRadius(999)
          .backgroundColor(p.habitSoft)

        Text(this.getTemplatePredictedVolumeText(tpl))
          .fontSize(11)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
          .padding({ left: 8, right: 8, top: 3, bottom: 3 })
          .borderRadius(999)
          .backgroundColor(p.surfaceMuted)

        Text(`${this.getTemplateExerciseCount(tpl)} 动作 · ${this.getTemplateTotalSets(tpl)} 组`)
          .fontSize(11)
          .fontColor(p.textSecondary)

        Text(this.getTemplateRestText(tpl))
          .fontSize(11)
          .fontColor(p.textSecondary)

        if (this.getTemplateLastUsedText(tpl).length > 0) {
          Text(`· ${this.getTemplateLastUsedText(tpl)}`)
            .fontSize(11)
            .fontColor(p.textMuted)
        }
      }
      .width('100%')

      if (this.getTemplatePreviewRows(tpl).length > 0) {
        Column({ space: 4 }) {
          ForEach(this.getTemplatePreviewRows(tpl), (row: TemplateExercisePreviewRow): void => {
            Row() {
              Text(row.name)
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.textPrimary)
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
                .layoutWeight(1)
                .padding({ right: 8 })
              Text(row.summary)
                .fontSize(11)
                .fontColor(p.textSecondary)
                .maxLines(1)
            }
            .width('100%')
          }, (row: TemplateExercisePreviewRow): string => row.key)

          if (this.getTemplateExtraCount(tpl) > 0) {
            Text(`还有 ${this.getTemplateExtraCount(tpl)} 个动作…`)
              .fontSize(11)
              .fontColor(p.textMuted)
              .width('100%')
          }
        }
        .width('100%')
        .padding({ left: 10, right: 10, top: 8, bottom: 8 })
        .borderRadius(12)
        .backgroundColor(p.canvas)
      } else if (this.getTemplateSummary(tpl).length > 0) {
        Text(this.getTemplateSummary(tpl))
          .fontSize(12)
          .fontColor(p.textSecondary)
          .maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .width('100%')
      }
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 14, bottom: 14 })
    .borderRadius(WARM_CARD_RADIUS)
    .backgroundColor(p.surface)
    .border({ width: p.isDark ? 1 : 0, color: p.borderSubtle })
    .shadow({ radius: 16, color: p.cardShadow, offsetX: 0, offsetY: 6 })
    .onClick((): void => {
      this.openCreateTemplateSheet(tpl);
    })
  }

  @Builder
  private buildTemplateSwipeButtons(tpl: WorkoutTemplateModel, p: WarmPalette) {
    Row({ space: 6 }) {
      Text('编辑')
        .fontSize(12)
        .fontWeight(FontWeight.Bold)
        .fontColor(p.onAccent)
        .padding({ left: 14, right: 14, top: 10, bottom: 10 })
        .borderRadius(14)
        .backgroundColor(p.habit)
        .onClick((): void => {
          this.openCreateTemplateSheet(tpl);
        })
      Text('删除')
        .fontSize(12)
        .fontWeight(FontWeight.Bold)
        .fontColor(p.onAccent)
        .padding({ left: 14, right: 14, top: 10, bottom: 10 })
        .borderRadius(14)
        .backgroundColor(p.danger)
        .onClick((): void => {
          LoopLogStore.getInstance().deleteTemplate(tpl.id);
        })
    }
    .padding({ left: 8, right: 8 })
    .height('100%')
    .alignItems(VerticalAlign.Center)
  }

  @Builder
  private buildRecentWorkoutsCard(p: WarmPalette) {
    Column({ space: 8 }) {
      Text('近期训练记录')
        .fontSize(14)
        .fontWeight(FontWeight.Bold)
        .fontColor(p.textPrimary)
        .width('100%')

      if (this.getRecentSessions().length === 0) {
        Text('暂无训练记录')
          .fontSize(12)
          .fontColor(p.textMuted)
          .padding({ top: 8, bottom: 8 })
          .width('100%')
      } else {
        ForEach(this.getRecentSessions(), (sess: WorkoutSessionModel, idx: number): void => {
          Column() {
            if (idx > 0) {
              Divider().strokeWidth(1).color(p.borderSubtle)
            }
            Row({ space: 10 }) {
              this.buildSplitBadge(sess.splitShort, p)
              Column({ space: 2 }) {
                Text(sess.title)
                  .fontSize(14)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(p.textPrimary)
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })
                Text(`${this.formatSessionDateMmDd(sess)} · ${sess.exercises.length} 动作 · ${this.getSessionCompletedSets(sess)} 组 · ${formatVolumeKgText(calcSessionVolumeKg(sess))}`)
                  .fontSize(11)
                  .fontColor(p.textSecondary)
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })
              }
              .alignItems(HorizontalAlign.Start)
              .layoutWeight(1)

              Text(`${this.getSessionDurationText(sess)} ›`)
                .fontSize(11)
                .fontColor(p.textMuted)
            }
            .width('100%')
            .padding({ top: 8, bottom: 8 })
            .onClick((): void => {
              this.selectedHistorySession = sess;
              this.showHistorySheet = true;
            })
          }
        }, (sess: WorkoutSessionModel): string => sess.id)
      }
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 14, bottom: 14 })
    .borderRadius(WARM_CARD_RADIUS)
    .backgroundColor(p.surface)
    .border({ width: p.isDark ? 1 : 0, color: p.borderSubtle })
    .shadow({ radius: 16, color: p.cardShadow, offsetX: 0, offsetY: 6 })
  }

  @Builder
  private buildExerciseLibrarySheet(p: WarmPalette) {
    Column({ space: 10 }) {
      Row() {
        Row({ space: 8 }) {
          Text('动作库')
            .fontSize(17)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.textPrimary)
          Text(`${this.getFilteredExercises(this.libFilterGroup).length}`)
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.workout)
            .padding({ left: 8, right: 8, top: 2, bottom: 2 })
            .borderRadius(999)
            .backgroundColor(p.workoutSoft)
        }
        Blank()
        Text('关闭')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
          .padding({ left: 12, right: 12, top: 6, bottom: 6 })
          .borderRadius(999)
          .backgroundColor(p.surfaceMuted)
          .onClick((): void => {
            this.showLibrarySheet = false;
          })
      }
      .width('100%')

      this.buildMuscleFilterBar(
        (): MuscleGroup | undefined => this.libFilterGroup,
        p,
        (group: MuscleGroup | undefined): void => {
          this.libFilterGroup = group;
        },
      )

      Scroll() {
        Column({ space: 8 }) {
          ForEach(this.getFilteredExercises(this.libFilterGroup), (ex: ExerciseModel): void => {
            Row() {
              Row({ space: 8 }) {
                Text(ex.name)
                  .fontSize(14)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(p.textPrimary)
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })
                Text(muscleGroupLabel(ex.muscleGroup))
                  .fontSize(11)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(p.workout)
                  .padding({ left: 7, right: 7, top: 2, bottom: 2 })
                  .borderRadius(999)
                  .backgroundColor(p.workoutSoft)
                if (ex.isCustom) {
                  Text('自定义')
                    .fontSize(11)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(p.habit)
                    .padding({ left: 7, right: 7, top: 2, bottom: 2 })
                    .borderRadius(999)
                    .backgroundColor(p.habitSoft)
                }
              }
              .layoutWeight(1)

              Text(formatRestDuration(ex.defaultRestSec))
                .fontSize(11)
                .fontColor(p.textSecondary)
            }
            .width('100%')
            .padding({ left: 12, right: 12, top: 10, bottom: 10 })
            .borderRadius(14)
            .backgroundColor(p.canvas)
          }, (ex: ExerciseModel): string => ex.id)
        }
        .width('100%')
      }
      .constraintSize({ maxHeight: 300 })

      if (this.libShowCreateForm) {
        Column({ space: 10 }) {
          Text('新增自定义动作')
            .fontSize(13)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.textPrimary)
            .width('100%')

          TextInput({ text: this.libCustomName, placeholder: '动作名称（如 史密斯上斜卧推）' })
            .height(42)
            .borderRadius(WARM_INPUT_RADIUS)
            .backgroundColor(p.surface)
            .fontColor(p.textPrimary)
            .placeholderColor(p.textMuted)
            .onChange((val: string): void => {
              this.libCustomName = val;
            })

          Flex({ wrap: FlexWrap.Wrap, space: { main: LengthMetrics.vp(6), cross: LengthMetrics.vp(6) } }) {
            ForEach(MUSCLE_GROUPS, (g: MuscleGroup): void => {
              Text(muscleGroupLabel(g))
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.libCustomGroup === g ? p.onAccent : p.textPrimary)
                .padding({ left: 10, right: 10, top: 5, bottom: 5 })
                .borderRadius(999)
                .backgroundColor(this.libCustomGroup === g ? p.workout : p.surfaceMuted)
                .onClick((): void => {
                  this.libCustomGroup = g;
                })
            })
          }
          .width('100%')

          Row({ space: 6 }) {
            Text('⏱ 休')
              .fontSize(11)
              .fontColor(p.textSecondary)
            ForEach(CUSTOM_REST_OPTIONS, (sec: number): void => {
              Text(`${sec}s`)
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.libCustomRestSec === sec ? p.onAccent : p.textPrimary)
                .padding({ left: 10, right: 10, top: 5, bottom: 5 })
                .borderRadius(999)
                .backgroundColor(this.libCustomRestSec === sec ? p.workout : p.surfaceMuted)
                .onClick((): void => {
                  this.libCustomRestSec = sec;
                })
            })
          }
          .width('100%')

          Row({ space: 8 }) {
            Button('取消')
              .layoutWeight(1)
              .height(40)
              .borderRadius(999)
              .backgroundColor(p.surfaceMuted)
              .fontColor(p.textPrimary)
              .fontSize(13)
              .onClick((): void => {
                this.libShowCreateForm = false;
              })

            Button('保存动作')
              .layoutWeight(1)
              .height(40)
              .borderRadius(999)
              .backgroundColor(p.workout)
              .fontColor(p.onAccent)
              .fontSize(13)
              .enabled(this.libCustomName.trim().length > 0)
              .opacity(this.libCustomName.trim().length > 0 ? 1.0 : 0.45)
              .onClick((): void => {
                const trimmed: string = this.libCustomName.trim();
                if (trimmed.length > 0) {
                  LoopLogStore.getInstance().addCustomExercise(trimmed, this.libCustomGroup, this.libCustomRestSec);
                  this.libCustomName = '';
                  this.libShowCreateForm = false;
                }
              })
          }
          .width('100%')
        }
        .width('100%')
        .padding(12)
        .borderRadius(18)
        .backgroundColor(p.canvas)
        .border({ width: 1, color: p.borderSubtle })
      } else {
        Text('+ 新增自定义动作')
          .width('100%')
          .textAlign(TextAlign.Center)
          .fontSize(13)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.workout)
          .padding({ top: 11, bottom: 11 })
          .borderRadius(999)
          .backgroundColor(p.workoutSoft)
          .border({ width: 1.5, color: p.workout })
          .onClick((): void => {
            this.libCustomGroup = this.libFilterGroup ?? 'CHEST';
            this.libShowCreateForm = true;
          })
      }
    }
    .width('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  @Builder
  private buildTemplateEditorSheet(p: WarmPalette) {
    Column({ space: 10 }) {
      Row() {
        Text(this.editingTemplateId.length > 0 ? `编辑 · ${this.tplNameInput}` : '新建训练模板')
          .fontSize(17)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)
        Text('取消')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
          .padding({ left: 12, right: 12, top: 6, bottom: 6 })
          .borderRadius(999)
          .backgroundColor(p.surfaceMuted)
          .onClick((): void => {
            this.showTemplateSheet = false;
          })
      }
      .width('100%')

      // Live summary pill strip
      Row() {
        Text(`预计总容量 ${this.getEditorTotalVolumeText()}`)
          .fontSize(13)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.workout)
        Blank()
        Text(`${this.tplDrafts.length} 动作 · ${this.getEditorTotalSets()} 组`)
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
      }
      .width('100%')
      .padding({ left: 12, right: 12, top: 8, bottom: 8 })
      .borderRadius(14)
      .backgroundColor(p.workoutSoft)

      Scroll() {
        Column({ space: 10 }) {
          TextInput({ text: this.tplNameInput, placeholder: '模板名称（如 推日 · 胸 / 肩 / 三头）' })
            .height(44)
            .borderRadius(WARM_INPUT_RADIUS)
            .backgroundColor(p.canvas)
            .fontColor(p.textPrimary)
            .placeholderColor(p.textMuted)
            .onChange((val: string): void => {
              this.tplNameInput = val;
            })

          Row({ space: 8 }) {
            Text('分化').fontSize(12).fontColor(p.textSecondary)
            Flex({ wrap: FlexWrap.Wrap, space: { main: LengthMetrics.vp(6), cross: LengthMetrics.vp(6) } }) {
              ForEach(SPLIT_OPTIONS, (opt: string): void => {
                Text(opt)
                  .fontSize(12)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.tplSplitShort === opt ? p.onAccent : p.textPrimary)
                  .padding({ left: 11, right: 11, top: 6, bottom: 6 })
                  .borderRadius(999)
                  .backgroundColor(this.tplSplitShort === opt ? p.workout : p.surfaceMuted)
                  .onClick((): void => {
                    this.tplSplitShort = opt;
                  })
              }, (opt: string): string => opt)
            }
            .layoutWeight(1)
          }
          .width('100%')

          if (this.tplDrafts.length === 0) {
            Text('请从下方选择动作，即可设定重量、次数、组数、休息时间及渐进超负荷策略。')
              .width('100%')
              .fontSize(12)
              .fontColor(p.textSecondary)
              .padding({ left: 14, right: 14, top: 14, bottom: 14 })
              .borderRadius(16)
              .backgroundColor(p.canvas)
              .border({ width: 1, color: p.borderSubtle })
          } else {
            ForEach(this.tplDrafts, (draft: TemplateExerciseDraft, idx: number): void => {
              TemplateExerciseEditorCard({
                draft: draft,
                index: idx,
                isDark: this.isDark,
                onUpdate: (updated: TemplateExerciseDraft): void => {
                  this.updateTemplateDraftAt(idx, updated);
                },
                onRemove: (): void => {
                  this.removeTemplateDraftAt(idx);
                },
                onReplace: (): void => {
                  this.openExerciseSwap('TEMPLATE_SWAP', idx, draft.exerciseId, draft.exerciseName);
                },
              })
            }, (draft: TemplateExerciseDraft, idx: number): string => `${draft.key}_${draft.exerciseId}_${idx}`)
          }

          // Collapsible exercise picker toggle
          Row() {
            Text(this.tplPickerExpanded ? '+ 添加动作 ▾' : '+ 添加动作 ▸')
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.workout)
            Blank()
            Text(`动作库 ${this.snapshot.exercises.length} 项`)
              .fontSize(11)
              .fontColor(p.textSecondary)
          }
          .width('100%')
          .padding({ left: 14, right: 14, top: 10, bottom: 10 })
          .borderRadius(14)
          .backgroundColor(this.tplPickerExpanded ? p.workoutSoft : p.surfaceMuted)
          .onClick((): void => {
            this.tplPickerExpanded = !this.tplPickerExpanded;
          })

          if (this.tplPickerExpanded) {
            this.buildMuscleFilterBar(
              (): MuscleGroup | undefined => this.tplFilterGroup,
              p,
              (group: MuscleGroup | undefined): void => {
                this.tplFilterGroup = group;
              },
            )

            ForEach(this.getFilteredExercises(this.tplFilterGroup), (ex: ExerciseModel): void => {
              Row() {
                Row({ space: 8 }) {
                  Text(ex.name)
                    .fontSize(14)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(p.textPrimary)
                    .maxLines(1)
                    .textOverflow({ overflow: TextOverflow.Ellipsis })
                    .layoutWeight(1)
                  Text(muscleGroupLabel(ex.muscleGroup))
                    .fontSize(11)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(p.workout)
                    .padding({ left: 7, right: 7, top: 2, bottom: 2 })
                    .borderRadius(999)
                    .backgroundColor(p.workoutSoft)
                }
                .layoutWeight(1)
                .padding({ right: 8 })

                Row({ space: 8 }) {
                  Text(formatRestDuration(ex.defaultRestSec))
                    .fontSize(11)
                    .fontColor(p.textSecondary)
                  Text(this.isExerciseInDrafts(ex.id) ? '已选 ✓' : '+ 添加')
                    .fontSize(11)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(this.isExerciseInDrafts(ex.id) ? p.workout : p.textSecondary)
                }
              }
              .width('100%')
              .padding({ left: 12, right: 12, top: 10, bottom: 10 })
              .borderRadius(14)
              .backgroundColor(this.isExerciseInDrafts(ex.id) ? p.workoutSoft : p.canvas)
              .border({
                width: this.isExerciseInDrafts(ex.id) ? 1.5 : 1,
                color: this.isExerciseInDrafts(ex.id) ? p.workout : p.borderSubtle,
              })
              .onClick((): void => {
                this.toggleTemplateExercise(ex);
              })
            }, (ex: ExerciseModel): string => ex.id)
          }
        }
        .width('100%')
      }
      .layoutWeight(1)
      .scrollBar(BarState.Off)

      Button(this.editingTemplateId.length > 0
        ? `保存修改 (${this.tplDrafts.length} 个动作)`
        : `保存模板 (${this.tplDrafts.length} 个动作)`)
        .width('100%')
        .height(44)
        .borderRadius(999)
        .backgroundColor(p.workout)
        .fontColor(p.onAccent)
        .fontSize(14)
        .fontWeight(FontWeight.Bold)
        .enabled(this.tplNameInput.trim().length > 0 && this.tplDrafts.length > 0)
        .opacity(this.tplNameInput.trim().length > 0 && this.tplDrafts.length > 0 ? 1.0 : 0.45)
        .onClick((): void => {
          this.saveTemplateFromSheet();
        })

      if (this.editingTemplateId.length > 0) {
        Text(this.tplConfirmDelete ? '再次点击确认删除此模板' : '删除此模板')
          .width('100%')
          .textAlign(TextAlign.Center)
          .fontSize(13)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.danger)
          .padding({ top: 9, bottom: 9 })
          .borderRadius(999)
          .backgroundColor(this.tplConfirmDelete ? p.dangerSoft : p.surface)
          .onClick((): void => {
            if (this.tplConfirmDelete) {
              LoopLogStore.getInstance().deleteTemplate(this.editingTemplateId);
              this.showTemplateSheet = false;
            } else {
              this.tplConfirmDelete = true;
            }
          })
      }
    }
    .width('100%')
    .height('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  @Builder
  private buildHistoryDetailSheet(p: WarmPalette) {
    Column({ space: 12 }) {
      if (this.selectedHistorySession !== undefined) {
        Row() {
          Row({ space: 8 }) {
            this.buildSplitBadge(this.selectedHistorySession.splitShort, p)
            Column({ space: 2 }) {
              Text(this.selectedHistorySession.title)
                .fontSize(16)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.textPrimary)
              Text(`${this.formatSessionDateMmDd(this.selectedHistorySession)} · 时长 ${this.getSessionDurationText(this.selectedHistorySession)}`)
                .fontSize(11)
                .fontColor(p.textSecondary)
            }
            .alignItems(HorizontalAlign.Start)
          }
          .layoutWeight(1)

          Text('关闭')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.textPrimary)
            .padding({ left: 12, right: 12, top: 6, bottom: 6 })
            .borderRadius(999)
            .backgroundColor(p.surfaceMuted)
            .onClick((): void => {
              this.showHistorySheet = false;
            })
        }
        .width('100%')

        Row({ space: 8 }) {
          Column({ space: 2 }) {
            Text(`${this.selectedHistorySession.exercises.length}`)
              .fontSize(18).fontWeight(FontWeight.Bold).fontColor(p.workout)
            Text('动作').fontSize(11).fontColor(p.textSecondary)
          }
          .layoutWeight(1).padding({ top: 12, bottom: 12 }).borderRadius(16).backgroundColor(p.surfaceMuted)

          Column({ space: 2 }) {
            Text(`${this.getSessionCompletedSets(this.selectedHistorySession)}`)
              .fontSize(18).fontWeight(FontWeight.Bold).fontColor(p.habit)
            Text('完成组').fontSize(11).fontColor(p.textSecondary)
          }
          .layoutWeight(1).padding({ top: 12, bottom: 12 }).borderRadius(16).backgroundColor(p.surfaceMuted)

          Column({ space: 2 }) {
            Text(formatVolumeKgText(calcSessionVolumeKg(this.selectedHistorySession)))
              .fontSize(18).fontWeight(FontWeight.Bold).fontColor(p.med)
            Text('总容量').fontSize(11).fontColor(p.textSecondary)
          }
          .layoutWeight(1).padding({ top: 12, bottom: 12 }).borderRadius(16).backgroundColor(p.surfaceMuted)
        }
        .width('100%')

        Scroll() {
          Column({ space: 6 }) {
            ForEach(this.getSessionExerciseBreakdown(this.selectedHistorySession), (line: string, idx: number): void => {
              Row({ space: 8 }) {
                Text(`${idx + 1}.`).fontSize(13).fontWeight(FontWeight.Bold).fontColor(p.textMuted)
                Text(line).fontSize(13).fontWeight(FontWeight.Bold).fontColor(p.textPrimary).layoutWeight(1)
              }
              .width('100%')
              .padding({ left: 12, right: 12, top: 10, bottom: 10 })
              .borderRadius(14)
              .backgroundColor(p.canvas)
            })
          }
          .width('100%')
        }
        .constraintSize({ maxHeight: 280 })
      }
    }
    .width('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  @Builder
  private buildExercisePickerSheet(p: WarmPalette) {
    Column({ space: 10 }) {
      Row({ space: 8 }) {
        Text(this.getExercisePickerTitle())
          .fontSize(17)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)
        Text('取消')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
          .padding({ left: 12, right: 12, top: 6, bottom: 6 })
          .borderRadius(999)
          .backgroundColor(p.surfaceMuted)
          .onClick((): void => {
            this.showExercisePicker = false;
          })
      }
      .width('100%')

      if (this.exerciseSwapTarget !== undefined) {
        TextInput({ text: this.exercisePickerQuery, placeholder: '搜索动作' })
          .width('100%')
          .height(40)
          .fontSize(14)
          .fontColor(p.textPrimary)
          .placeholderColor(p.textMuted)
          .borderRadius(WARM_INPUT_RADIUS)
          .backgroundColor(p.canvas)
          .onChange((query: string): void => {
            this.exercisePickerQuery = query;
          })
      }

      this.buildMuscleFilterBar(
        (): MuscleGroup | undefined => this.exercisePickerFilterGroup,
        p,
        (group: MuscleGroup | undefined): void => {
          this.exercisePickerFilterGroup = group;
        },
      )

      Scroll() {
        Column({ space: 8 }) {
          ForEach(this.getExercisePickerResults(), (ex: ExerciseModel): void => {
            Row({ space: 8 }) {
              Text(ex.name)
                .fontSize(14)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.textPrimary)
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
                .layoutWeight(1)

              Text(muscleGroupLabel(ex.muscleGroup))
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.workout)
                .padding({ left: 7, right: 7, top: 2, bottom: 2 })
                .borderRadius(999)
                .backgroundColor(p.workoutSoft)

              if (ex.muscleGroup === this.exerciseSwapTarget?.preferredMuscleGroup) {
                Text('同肌群')
                  .fontSize(11)
                  .fontColor(p.textSecondary)
                  .padding({ left: 7, right: 7, top: 2, bottom: 2 })
                  .borderRadius(999)
                  .backgroundColor(p.surfaceMuted)
              }

              Text(formatRestDuration(ex.defaultRestSec))
                .fontSize(11)
                .fontColor(p.textSecondary)
            }
            .width('100%')
            .padding({ left: 12, right: 12, top: 11, bottom: 11 })
            .borderRadius(14)
            .backgroundColor(p.canvas)
            .onClick((): void => {
              this.selectExerciseFromPicker(ex);
            })
          }, (ex: ExerciseModel): string => ex.id)

          if (this.getExercisePickerResults().length === 0) {
            Text('没有符合条件的动作')
              .width('100%')
              .padding({ top: 16, bottom: 16 })
              .textAlign(TextAlign.Center)
              .fontSize(13)
              .fontColor(p.textSecondary)
          }
        }
        .width('100%')
      }
      .constraintSize({ maxHeight: 340 })
    }
    .width('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  @Builder
  private buildLiveSummarySheet(p: WarmPalette) {
    Column({ space: 12 }) {
      Stack({ alignContent: Alignment.Center }) {
        Text('✓')
          .fontSize(22)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.habit)
      }
      .width(46)
      .height(46)
      .borderRadius(999)
      .backgroundColor(p.habitSoft)

      Text('训练完成')
        .fontSize(20)
        .fontWeight(FontWeight.Bold)
        .fontColor(p.textPrimary)

      Row({ space: 8 }) {
        Column({ space: 2 }) {
          Text(`${this.getActiveCompletedSetCount()}`)
            .fontSize(18).fontWeight(FontWeight.Bold).fontColor(p.workout)
          Text('完成组数').fontSize(11).fontColor(p.textSecondary)
        }
        .layoutWeight(1).padding({ top: 12, bottom: 12 }).borderRadius(16).backgroundColor(p.surfaceMuted)

        Column({ space: 2 }) {
          Text(`${Math.round(this.getActiveVolumeKg())}`)
            .fontSize(18).fontWeight(FontWeight.Bold).fontColor(p.habit)
          Text('总容量 kg').fontSize(11).fontColor(p.textSecondary)
        }
        .layoutWeight(1).padding({ top: 12, bottom: 12 }).borderRadius(16).backgroundColor(p.surfaceMuted)

        Column({ space: 2 }) {
          Text(formatElapsedMmSs(this.liveElapsedSec))
            .fontSize(18).fontWeight(FontWeight.Bold).fontColor(p.med)
          Text('训练时长').fontSize(11).fontColor(p.textSecondary)
        }
        .layoutWeight(1).padding({ top: 12, bottom: 12 }).borderRadius(16).backgroundColor(p.surfaceMuted)
      }
      .width('100%')

      if (this.getLinkedWorkoutHabitName().length > 0) {
        Row() {
          Text(`✓ 同步打卡：${this.getLinkedWorkoutHabitName()}`)
            .fontSize(13)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.habit)
        }
        .width('100%')
        .padding({ left: 12, right: 12, top: 10, bottom: 10 })
        .borderRadius(14)
        .backgroundColor(p.habitSoft)
      }

      if (this.activeSession !== undefined && this.activeSession.templateId === undefined) {
        Column({ space: 6 }) {
          Text('存为训练模板')
            .fontSize(12)
            .fontColor(p.textSecondary)
          TextInput({ text: this.summarySaveTemplateName, placeholder: '留空则不保存（如 全身分化）' })
            .height(44)
            .borderRadius(WARM_INPUT_RADIUS)
            .backgroundColor(p.canvas)
            .fontColor(p.textPrimary)
            .placeholderColor(p.textMuted)
            .onChange((val: string): void => {
              this.summarySaveTemplateName = val;
            })
        }
        .width('100%')
        .alignItems(HorizontalAlign.Start)
      }

      Button('完成')
        .width('100%')
        .height(44)
        .borderRadius(999)
        .backgroundColor(p.habit)
        .fontColor(p.onAccent)
        .fontSize(14)
        .fontWeight(FontWeight.Bold)
        .onClick((): void => {
          this.finishActiveWorkout();
        })

      if (!this.summaryConfirmDiscard) {
        Text('放弃本次训练')
          .fontSize(13)
          .fontColor(p.textMuted)
          .padding({ left: 14, right: 14, top: 6, bottom: 6 })
          .onClick((): void => {
            this.summaryConfirmDiscard = true;
          })
      } else {
        Row() {
          Text('放弃本次训练？')
            .fontSize(13)
            .fontColor(p.danger)
          Blank()
          Row({ space: 8 }) {
            Text('取消')
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textPrimary)
              .padding({ left: 12, right: 12, top: 6, bottom: 6 })
              .borderRadius(999)
              .backgroundColor(p.surface)
              .onClick((): void => {
                this.summaryConfirmDiscard = false;
              })
            Text('确认放弃')
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.onAccent)
              .padding({ left: 12, right: 12, top: 6, bottom: 6 })
              .borderRadius(999)
              .backgroundColor(p.danger)
              .onClick((): void => {
                this.discardActiveWorkout();
              })
          }
        }
        .width('100%')
        .padding({ left: 12, right: 12, top: 8, bottom: 8 })
        .borderRadius(14)
        .backgroundColor(p.surfaceMuted)
      }
    }
    .width('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  @Builder
  private buildFloatingRestBar(p: WarmPalette) {
    Column({ space: 9 }) {
      Stack({ alignContent: Alignment.Start }) {
        Row()
          .width('100%')
          .height(5)
          .borderRadius(999)
          .backgroundColor('#29FFFFFF')
        Row()
          .width(`${this.restTotalSec > 0 ? Math.max(0, Math.min(100, (this.restRemainingSec / this.restTotalSec) * 100)) : 0}%`)
          .height(5)
          .borderRadius(999)
          .backgroundColor(p.workout)
      }
      .width('100%')

      Row() {
        Row({ space: 10 }) {
          Row()
            .width(9)
            .height(9)
            .borderRadius(999)
            .backgroundColor(p.workout)
          Column({ space: 2 }) {
            Text(this.restExerciseName.length > 0 ? `⏱ 组间休息 · ${this.restExerciseName}` : '⏱ 组间休息')
              .fontSize(11)
              .fontColor(p.onFloatingBar)
              .opacity(0.8)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
            Text(formatElapsedMmSs(this.restRemainingSec))
              .fontSize(22)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.onFloatingBar)
          }
          .alignItems(HorizontalAlign.Start)
        }
        .layoutWeight(1)

        Row({ space: 6 }) {
          Text('-15s')
            .fontSize(12).fontWeight(FontWeight.Bold).fontColor(p.onFloatingBar)
            .padding({ left: 12, right: 12, top: 7, bottom: 7 })
            .borderRadius(999).backgroundColor('#29FFFFFF')
            .onClick((): void => {
              this.adjustRest(-15);
            })
          Text('+15s')
            .fontSize(12).fontWeight(FontWeight.Bold).fontColor(p.onFloatingBar)
            .padding({ left: 12, right: 12, top: 7, bottom: 7 })
            .borderRadius(999).backgroundColor('#29FFFFFF')
            .onClick((): void => {
              this.adjustRest(15);
            })
          Text('跳过')
            .fontSize(12).fontWeight(FontWeight.Bold).fontColor(p.onAccent)
            .padding({ left: 12, right: 12, top: 7, bottom: 7 })
            .borderRadius(999).backgroundColor(p.workout)
            .onClick((): void => {
              this.restRunning = false;
              this.restRemainingSec = 0;
            })
        }
      }
      .width('100%')
    }
    .width('100%')
    .padding({ left: 15, right: 15, top: 12, bottom: 12 })
    .borderRadius(WARM_LARGE_RADIUS)
    .backgroundColor(p.floatingBar)
    .border({ width: 1, color: '#14FFFFFF' })
    .shadow({ radius: 20, color: p.cardShadow, offsetX: 0, offsetY: 8 })
  }

  @Builder
  private buildLiveWorkoutOverlay(p: WarmPalette) {
    Stack({ alignContent: Alignment.Bottom }) {
      Column() {
        // Live Top Bar
        Column({ space: 8 }) {
          Row() {
            Row({ space: 10 }) {
              Text('收起')
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.textPrimary)
                .padding({ left: 12, right: 12, top: 7, bottom: 7 })
                .borderRadius(999)
                .backgroundColor(p.surfaceMuted)
                .onClick((): void => {
                  this.closeLiveOverlay();
                })

              Column({ space: 2 }) {
                Text(this.activeSession?.title ?? '')
                  .fontSize(16)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(p.textPrimary)
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })
                Row({ space: 6 }) {
                  Row()
                    .width(8)
                    .height(8)
                    .borderRadius(999)
                    .backgroundColor(p.workout)
                  Text(formatElapsedMmSs(this.liveElapsedSec))
                    .fontSize(12)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(p.workout)
                }
              }
              .alignItems(HorizontalAlign.Start)
              .layoutWeight(1)
            }
            .layoutWeight(1)

            Text('完成')
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.onAccent)
              .padding({ left: 16, right: 16, top: 8, bottom: 8 })
              .borderRadius(999)
              .backgroundColor(p.habit)
              .onClick((): void => {
                this.summaryConfirmDiscard = false;
                this.showLiveSummarySheet = true;
              })
          }
          .width('100%')

          Column({ space: 6 }) {
            Row() {
              Text(this.liveTargetVolumeKg > 0 ? '已完成 / 预计容量' : '已完成容量')
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.textSecondary)
              Blank()
              if (this.liveTargetVolumeKg > 0) {
                Row({ space: 3 }) {
                  Text(formatCompactKg(this.getActiveVolumeKg()).length > 0
                    ? formatCompactKg(this.getActiveVolumeKg())
                    : '0')
                    .fontSize(13)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(this.getActiveVolumeKg() >= this.liveTargetVolumeKg ? p.habit : p.workout)
                  Text(`/ ${formatVolumeKgText(this.liveTargetVolumeKg)}`)
                    .fontSize(11)
                    .fontColor(p.textSecondary)
                }
              } else {
                Text(formatVolumeKgText(this.getActiveVolumeKg()))
                  .fontSize(13)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(p.workout)
              }
            }
            .width('100%')

            if (this.liveTargetVolumeKg > 0) {
              Stack({ alignContent: Alignment.Start }) {
                Row()
                  .width('100%')
                  .height(4)
                  .borderRadius(999)
                  .backgroundColor(p.surfaceMuted)
                Row()
                  .width(`${Math.max(0, Math.min(100, (this.getActiveVolumeKg() / this.liveTargetVolumeKg) * 100))}%`)
                  .height(4)
                  .borderRadius(999)
                  .backgroundColor(this.getActiveVolumeKg() >= this.liveTargetVolumeKg ? p.habit : p.workout)
              }
              .width('100%')
            }
          }
          .width('100%')
          .padding({ left: 12, right: 12, top: 8, bottom: 8 })
          .borderRadius(14)
          .backgroundColor(p.surface)
          .border({ width: 1, color: p.borderSubtle })
        }
        .width('100%')
        .padding({ left: 16, right: 16, top: 10, bottom: 10 })

        List({ space: 12 }) {
          ForEach(this.activeSession?.exercises ?? [], (exLog: WorkoutExerciseLogModel, exIdx: number): void => {
            ListItem() {
              Column({ space: 8 }) {
                Row({ space: 8 }) {
                  Row({ space: 7 }) {
                    Text(`${exIdx + 1}. ${exLog.exerciseName}`)
                      .fontSize(15)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.textPrimary)
                      .maxLines(1)
                      .textOverflow({ overflow: TextOverflow.Ellipsis })
                      .layoutWeight(1)
                    if (this.getExerciseMuscleLabel(exLog.exerciseId).length > 0) {
                      Text(this.getExerciseMuscleLabel(exLog.exerciseId))
                        .fontSize(11)
                        .fontWeight(FontWeight.Bold)
                        .fontColor(p.workout)
                        .padding({ left: 8, right: 8, top: 2, bottom: 2 })
                        .borderRadius(999)
                        .backgroundColor(p.workoutSoft)
                    }
                  }
                  .layoutWeight(1)

                  Text(formatRestDuration(exLog.restSec))
                    .fontSize(11)
                    .fontColor(p.textSecondary)

                  Button('替换')
                    .height(30)
                    .fontSize(12)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(p.workout)
                    .padding({ left: 10, right: 10 })
                    .borderRadius(999)
                    .backgroundColor(p.workoutSoft)
                    .onClick((): void => {
                      this.openExerciseSwap('LIVE_SWAP', exIdx, exLog.exerciseId, exLog.exerciseName);
                    })
                }
                .width('100%')

                // Live exercise volume + Progressive Overload recommendation reason banner
                Flex({
                  wrap: FlexWrap.Wrap,
                  space: { main: LengthMetrics.vp(6), cross: LengthMetrics.vp(6) },
                  alignItems: ItemAlign.Center,
                }) {
                  Text(`本动作 ${formatVolumeKgText(this.getExerciseCompletedVolumeKg(exLog))}`)
                    .fontSize(11)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(this.getExerciseCompletedVolumeKg(exLog) > 0 ? p.workout : p.textSecondary)
                    .padding({ left: 9, right: 9, top: 3, bottom: 3 })
                    .borderRadius(999)
                    .backgroundColor(this.getExerciseCompletedVolumeKg(exLog) > 0 ? p.workoutSoft : p.surfaceMuted)

                  if (this.getLiveHint(exIdx) !== undefined && this.getLiveHint(exIdx)!.reason.length > 0) {
                    Text(this.getLiveHint(exIdx)!.reason)
                      .fontSize(11)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(this.getLiveHint(exIdx)!.isDeload ? p.danger : p.habit)
                      .padding({ left: 9, right: 9, top: 3, bottom: 3 })
                      .borderRadius(999)
                      .backgroundColor(this.getLiveHint(exIdx)!.isDeload ? p.dangerSoft : p.habitSoft)
                      .maxLines(2)
                      .textOverflow({ overflow: TextOverflow.Ellipsis })
                  }
                }
                .width('100%')

                // 5-Column Header: 组 | 上次 | 重量 kg | 次数 | ✓
                Row({ space: 6 }) {
                  Text('组').width(28).textAlign(TextAlign.Center).fontSize(11).fontColor(p.textMuted)
                  Text('上次').width(66).textAlign(TextAlign.Center).fontSize(11).fontColor(p.textMuted)
                  Text('重量 kg').layoutWeight(1).textAlign(TextAlign.Center).fontSize(11).fontColor(p.textMuted)
                  Text('次数').layoutWeight(0.85).textAlign(TextAlign.Center).fontSize(11).fontColor(p.textMuted)
                  Text('✓').width(48).textAlign(TextAlign.Center).fontSize(11).fontColor(p.textMuted)
                }
                .width('100%')
                .padding({ left: 6, right: 6 })

                ForEach(exLog.sets, (setItem: WorkoutSetModel, setIdx: number): void => {
                  LiveSetRowView({
                    setItem: setItem,
                    setNumber: setIdx + 1,
                    restSec: exLog.restSec,
                    isDark: this.isDark,
                    onUpdateSet: (w: number, r: number, done: boolean, triggerRest: boolean): void => {
                      this.updateLiveSet(exIdx, setIdx, w, r, done, triggerRest);
                    },
                  })
                }, (setItem: WorkoutSetModel): string => setItem.id)

                Text('+ 添加一组')
                  .width('100%')
                  .textAlign(TextAlign.Center)
                  .fontSize(12)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(p.textPrimary)
                  .padding({ top: 8, bottom: 8 })
                  .borderRadius(999)
                  .backgroundColor(p.surfaceMuted)
                  .onClick((): void => {
                    this.addSetToExercise(exIdx);
                  })
              }
              .width('100%')
              .padding(14)
              .borderRadius(WARM_LARGE_RADIUS)
              .backgroundColor(p.surface)
              .border({ width: p.isDark ? 1 : 0, color: p.borderSubtle })
              .shadow({ radius: 16, color: p.cardShadow, offsetX: 0, offsetY: 6 })
            }
          }, (exLog: WorkoutExerciseLogModel, idx: number): string => `${exLog.exerciseId}_${idx}`)

          ListItem() {
            Text('+ 添加动作')
              .width('100%')
              .textAlign(TextAlign.Center)
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.workout)
              .padding({ top: 12, bottom: 12 })
              .borderRadius(999)
              .backgroundColor(p.workoutSoft)
              .border({ width: 1.5, color: p.workout })
              .onClick((): void => {
                this.openExercisePicker();
              })
          }
        }
        .width('100%')
        .layoutWeight(1)
        .padding({ left: 16, right: 16, top: 6 })
        .contentEndOffset(this.restRunning ? 136 : 48)
        .scrollBar(BarState.Off)
      }
      .width('100%')
      .height('100%')
      .padding({ bottom: this.navBarHeightVp })

      if (this.restRunning) {
        Column() {
          this.buildFloatingRestBar(p)
        }
        .width('100%')
        .padding({ left: 14, right: 14, bottom: this.navBarHeightVp + 12 })
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor(p.canvas)
  }

  build() {
    Stack() {
      List({ space: 10 }) {
        // Unified 42vp Tab Header
        ListItem() {
          Row() {
            Row({ space: 8 }) {
              Text('训记')
                .fontSize(26)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.getPalette().textPrimary)
              Text(formatTodayHeaderDate(this.snapshot.todayIso))
                .fontSize(12)
                .fontColor(this.getPalette().textSecondary)
                .margin({ bottom: 2 })
            }
            .alignItems(VerticalAlign.Bottom)

            Blank()

            Text('动作库')
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().textPrimary)
              .padding({ left: 13, right: 13, top: 7, bottom: 7 })
              .borderRadius(999)
              .backgroundColor(this.getPalette().surfaceMuted)
              .onClick((): void => {
                this.libFilterGroup = undefined;
                this.libShowCreateForm = false;
                this.showLibrarySheet = true;
              })
          }
          .width('100%')
          .height(WARM_HEADER_HEIGHT)
        }

        // Active session resume stays top-most when a live workout is running;
        // otherwise place the Workout Plan & 7-Day Schedule Card right at the top.
        if (this.activeSession !== undefined) {
          ListItem() {
            this.buildHeroCard(this.getPalette())
          }
          ListItem() {
            this.buildWorkoutPlanCard(this.getPalette())
          }
        } else {
          ListItem() {
            this.buildWorkoutPlanCard(this.getPalette())
          }
          ListItem() {
            this.buildHeroCard(this.getPalette())
          }
        }

        // Weekly Volume & Muscle Recovery Card
        ListItem() {
          this.buildWeeklyRecoveryCard(this.getPalette())
        }

        // Templates Section Header
        ListItem() {
          Row() {
            Text('我的模板')
              .fontSize(16)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().textPrimary)
            Blank()
            Text('+ 新建')
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().workout)
              .padding({ left: 8, right: 8, top: 4, bottom: 4 })
              .onClick((): void => {
                this.openCreateTemplateSheet(undefined);
              })
          }
          .width('100%')
          .padding({ top: 2 })
        }

        // Templates Empty State or Swipeable List
        if (this.snapshot.templates.length === 0) {
          ListItem() {
            Column({ space: 10 }) {
              Column({ space: 3 }) {
                Text('暂无训练模板')
                  .fontSize(14)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.getPalette().textPrimary)
                Text('一键导入 5 套科学预设（推/拉/腿 · 上下肢）或自由创建')
                  .fontSize(12)
                  .fontColor(this.getPalette().textSecondary)
              }
              .alignItems(HorizontalAlign.Start)
              .width('100%')

              Row({ space: 8 }) {
                Text('导入科学预设')
                  .layoutWeight(1)
                  .textAlign(TextAlign.Center)
                  .fontSize(12)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.getPalette().onAccent)
                  .padding({ left: 12, right: 12, top: 9, bottom: 9 })
                  .borderRadius(999)
                  .backgroundColor(this.getPalette().workout)
                  .onClick((): void => {
                    LoopLogStore.getInstance().importBuiltInTemplates();
                  })
                Text('+ 新建模板')
                  .layoutWeight(1)
                  .textAlign(TextAlign.Center)
                  .fontSize(12)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.getPalette().workout)
                  .padding({ left: 12, right: 12, top: 9, bottom: 9 })
                  .borderRadius(999)
                  .backgroundColor(this.getPalette().workoutSoft)
                  .border({ width: 1.5, color: this.getPalette().workout })
                  .onClick((): void => {
                    this.openCreateTemplateSheet(undefined);
                  })
              }
              .width('100%')
            }
            .width('100%')
            .padding({ left: 16, right: 16, top: 16, bottom: 16 })
            .borderRadius(WARM_CARD_RADIUS)
            .backgroundColor(this.getPalette().surface)
            .border({ width: this.isDark ? 1 : 0, color: this.getPalette().borderSubtle })
            .shadow({ radius: 16, color: this.getPalette().cardShadow, offsetX: 0, offsetY: 6 })
          }
        } else {
          ForEach(this.snapshot.templates, (tpl: WorkoutTemplateModel): void => {
            ListItem() {
              this.buildTemplateCard(tpl, this.getPalette())
            }
            .swipeAction({
              end: {
                builder: (): void => {
                  this.buildTemplateSwipeButtons(tpl, this.getPalette());
                },
              },
            })
          }, (tpl: WorkoutTemplateModel): string => tpl.id)
        }

        // Recent Workout History Card
        ListItem() {
          this.buildRecentWorkoutsCard(this.getPalette())
        }
      }
      .width('100%')
      .height('100%')
      .padding({ left: 16, right: 16, top: 8 })
      .contentEndOffset(124)
      .scrollBar(BarState.Off)
      .edgeEffect(EdgeEffect.Spring)

      // Full-screen Live Workout Overlay
      if (this.isLiveOverlayOpen && this.activeSession !== undefined) {
        this.buildLiveWorkoutOverlay(this.getPalette())
      }

      // Dedicated invisible bindSheet anchors
      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showLibrarySheet, this.buildExerciseLibrarySheet(this.getPalette()), {
          height: SheetSize.LARGE,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showPlanSheet, this.buildWorkoutPlanSheet(this.getPalette()), {
          height: SheetSize.LARGE,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showTemplateSheet, this.buildTemplateEditorSheet(this.getPalette()), {
          height: SheetSize.LARGE,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showHistorySheet, this.buildHistoryDetailSheet(this.getPalette()), {
          height: SheetSize.FIT_CONTENT,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showExercisePicker, this.buildExercisePickerSheet(this.getPalette()), {
          height: SheetSize.LARGE,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showLiveSummarySheet, this.buildLiveSummarySheet(this.getPalette()), {
          height: SheetSize.FIT_CONTENT,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
        })
    }
    .width('100%')
    .height('100%')
  }
}
