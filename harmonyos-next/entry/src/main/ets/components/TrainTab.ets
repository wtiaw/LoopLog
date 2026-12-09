import { curves, LengthMetrics } from '@kit.ArkUI';
import {
  ExerciseModel,
  HabitItemModel,
  LoopLogSnapshot,
  MuscleGroup,
  WorkoutExerciseLogModel,
  WorkoutSessionModel,
  WorkoutSetModel,
  WorkoutTemplateModel,
} from '../model/LoopLogModels';
import { LoopLogStore } from '../data/LoopLogStore';
import {
  calcSessionVolumeKg,
  estimateOneRm,
  formatRestDuration,
} from '../core/WorkoutLogic';
import {
  formatElapsedMmSs,
  formatHabitNumber,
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

const MUSCLE_GROUPS: MuscleGroup[] = ['CHEST', 'BACK', 'LEGS', 'SHOULDERS', 'ARMS', 'CORE', 'CARDIO'];
const RECOVERY_GROUPS: MuscleGroup[] = ['CHEST', 'BACK', 'LEGS', 'SHOULDERS', 'ARMS', 'CORE'];
const SPLIT_OPTIONS: string[] = ['推', '拉', '腿', '上', '下', '全'];
const CUSTOM_REST_OPTIONS: number[] = [60, 75, 90, 120, 150];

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
    this.weightText = this.setItem.weightKg > 0 ? formatHabitNumber(this.setItem.weightKg) : '';
    this.repsText = this.setItem.reps > 0 ? this.setItem.reps.toString() : '';
  }

  private getPalette(): WarmPalette {
    return getPalette(this.isDark);
  }

  private sanitizeDecimal(raw: string): string {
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

  private sanitizeInt(raw: string): string {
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
          const clean: string = this.sanitizeDecimal(val);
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
          const clean: string = this.sanitizeInt(val);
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
  @State selectedHistorySession: WorkoutSessionModel | undefined = undefined;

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
  @State tplSelectedExerciseIds: string[] = [];
  @State tplConfirmDelete: boolean = false;

  // Live Workout State
  @State activeSession: WorkoutSessionModel | undefined = undefined;
  @State isLiveOverlayOpen: boolean = false;
  @State liveElapsedSec: number = 0;
  @State restRunning: boolean = false;
  @State restRemainingSec: number = 0;
  @State restTotalSec: number = 90;
  @State restExerciseName: string = '';
  @State showLiveExercisePicker: boolean = false;
  @State livePickerFilterGroup: MuscleGroup | undefined = undefined;
  @State showLiveSummarySheet: boolean = false;
  @State summarySaveTemplateName: string = '';
  @State summaryConfirmDiscard: boolean = false;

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
        ? `${formatHabitNumber(prev.weightKg)} × ${prev.reps}`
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
    this.liveElapsedSec = 0;
    this.restRunning = false;
    this.summarySaveTemplateName = '';
    this.summaryConfirmDiscard = false;
    this.startSessionTicker();
    this.openLiveOverlay();
  }

  private startTemplateWorkout(tpl: WorkoutTemplateModel): void {
    const exLogs: WorkoutExerciseLogModel[] = [];
    for (let i: number = 0; i < tpl.exerciseIds.length; i++) {
      const ex: ExerciseModel | undefined = this.findExerciseById(tpl.exerciseIds[i]);
      if (ex !== undefined) {
        exLogs.push(this.buildExerciseLog(ex));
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
    this.liveElapsedSec = 0;
    this.restRunning = false;
    this.summarySaveTemplateName = '';
    this.summaryConfirmDiscard = false;
    this.startSessionTicker();
    this.openLiveOverlay();
  }

  private addExerciseToLiveSession(ex: ExerciseModel): void {
    if (this.activeSession === undefined) {
      return;
    }
    const nextExercises: WorkoutExerciseLogModel[] = this.activeSession.exercises.slice();
    nextExercises.push(this.buildExerciseLog(ex));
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
      for (let i: number = 0; i < this.activeSession.exercises.length; i++) {
        exIds.push(this.activeSession.exercises[i].exerciseId);
      }
      if (exIds.length > 0) {
        const tpl: WorkoutTemplateModel = {
          id: `tpl_${Date.now()}`,
          name: this.summarySaveTemplateName.trim(),
          splitShort: '全',
          exerciseIds: exIds,
        };
        store.saveTemplate(tpl);
      }
    }

    this.showLiveSummarySheet = false;
    this.restRunning = false;
    this.activeSession = undefined;
    this.stopSessionTicker();
    this.closeLiveOverlay();
  }

  private discardActiveWorkout(): void {
    this.showLiveSummarySheet = false;
    this.restRunning = false;
    this.activeSession = undefined;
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
    const recent: WorkoutSessionModel[] = this.getSortedCompletedSessions();
    if (recent.length > 0 && recent[0].templateId !== undefined) {
      for (let i: number = 0; i < tpls.length; i++) {
        if (tpls[i].id === recent[0].templateId) {
          return tpls[(i + 1) % tpls.length];
        }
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

  private getTemplateRestText(tpl: WorkoutTemplateModel): string {
    if (tpl.exerciseIds.length > 0) {
      const ex: ExerciseModel | undefined = this.findExerciseById(tpl.exerciseIds[0]);
      if (ex !== undefined) {
        return formatRestDuration(ex.defaultRestSec);
      }
    }
    return formatRestDuration(90);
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

  private formatVolumeKgText(kg: number): string {
    return `${Math.round(kg)} kg`;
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

  private openCreateTemplateSheet(existing?: WorkoutTemplateModel): void {
    this.tplConfirmDelete = false;
    this.tplFilterGroup = undefined;
    if (existing !== undefined) {
      this.editingTemplateId = existing.id;
      this.tplNameInput = existing.name;
      this.tplSplitShort = existing.splitShort;
      this.tplSelectedExerciseIds = existing.exerciseIds.slice();
    } else {
      this.editingTemplateId = '';
      this.tplNameInput = '';
      this.tplSplitShort = '推';
      this.tplSelectedExerciseIds = [];
    }
    this.showTemplateSheet = true;
  }

  private toggleTemplateExercise(exId: string): void {
    const idx: number = this.tplSelectedExerciseIds.indexOf(exId);
    if (idx >= 0) {
      const next: string[] = [];
      for (let i: number = 0; i < this.tplSelectedExerciseIds.length; i++) {
        if (i !== idx) {
          next.push(this.tplSelectedExerciseIds[i]);
        }
      }
      this.tplSelectedExerciseIds = next;
    } else {
      const next: string[] = this.tplSelectedExerciseIds.slice();
      next.push(exId);
      this.tplSelectedExerciseIds = next;
    }
  }

  private saveTemplateFromSheet(): void {
    const name: string = this.tplNameInput.trim();
    if (name.length === 0 || this.tplSelectedExerciseIds.length === 0) {
      return;
    }
    const tpl: WorkoutTemplateModel = {
      id: this.editingTemplateId.length > 0 ? this.editingTemplateId : `tpl_${Date.now()}`,
      name: name,
      splitShort: this.tplSplitShort,
      exerciseIds: this.tplSelectedExerciseIds.slice(),
    };
    LoopLogStore.getInstance().saveTemplate(tpl);
    this.showTemplateSheet = false;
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
    selected: MuscleGroup | undefined,
    p: WarmPalette,
    onSelect: (g: MuscleGroup | undefined) => void,
  ) {
    Scroll() {
      Row({ space: 6 }) {
        Text('全部')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(selected === undefined ? p.onAccent : p.textPrimary)
          .padding({ left: 12, right: 12, top: 6, bottom: 6 })
          .borderRadius(999)
          .backgroundColor(selected === undefined ? p.workout : p.surfaceMuted)
          .onClick((): void => {
            onSelect(undefined);
          })

        ForEach(MUSCLE_GROUPS, (g: MuscleGroup): void => {
          Text(muscleGroupLabel(g))
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(selected === g ? p.onAccent : p.textPrimary)
            .padding({ left: 12, right: 12, top: 6, bottom: 6 })
            .borderRadius(999)
            .backgroundColor(selected === g ? p.workout : p.surfaceMuted)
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
    Column({ space: 7 }) {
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

      if (this.getTemplateSummary(tpl).length > 0) {
        Text(this.getTemplateSummary(tpl))
          .fontSize(12)
          .fontColor(p.textSecondary)
          .maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .width('100%')
      }

      Row({ space: 8 }) {
        Text(`${tpl.exerciseIds.length} 个动作`)
          .fontSize(11)
          .fontColor(p.textMuted)
        Text(this.getTemplateRestText(tpl))
          .fontSize(11)
          .fontColor(p.textSecondary)
      }
      .width('100%')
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
                Text(`${this.formatSessionDateMmDd(sess)} · ${sess.exercises.length} 动作 · ${this.getSessionCompletedSets(sess)} 组 · ${this.formatVolumeKgText(calcSessionVolumeKg(sess))}`)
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

      this.buildMuscleFilterBar(this.libFilterGroup, p, (g: MuscleGroup | undefined): void => {
        this.libFilterGroup = g;
      })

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
        })
      }
      .width('100%')

      this.buildMuscleFilterBar(this.tplFilterGroup, p, (g: MuscleGroup | undefined): void => {
        this.tplFilterGroup = g;
      })

      Scroll() {
        Column({ space: 8 }) {
          ForEach(this.getFilteredExercises(this.tplFilterGroup), (ex: ExerciseModel): void => {
            Row() {
              Row({ space: 8 }) {
                Stack({ alignContent: Alignment.Center }) {
                  if (this.tplSelectedExerciseIds.indexOf(ex.id) >= 0) {
                    Text(`${this.tplSelectedExerciseIds.indexOf(ex.id) + 1}`)
                      .fontSize(11)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.onAccent)
                  }
                }
                .width(22)
                .height(22)
                .borderRadius(999)
                .backgroundColor(this.tplSelectedExerciseIds.indexOf(ex.id) >= 0 ? p.workout : p.surfaceMuted)

                Text(ex.name)
                  .fontSize(14)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(p.textPrimary)
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })
              }
              .layoutWeight(1)

              Text(formatRestDuration(ex.defaultRestSec))
                .fontSize(11)
                .fontColor(p.textSecondary)
            }
            .width('100%')
            .padding({ left: 12, right: 12, top: 10, bottom: 10 })
            .borderRadius(14)
            .backgroundColor(this.tplSelectedExerciseIds.indexOf(ex.id) >= 0 ? p.workoutSoft : p.canvas)
            .border({
              width: this.tplSelectedExerciseIds.indexOf(ex.id) >= 0 ? 1.5 : 1,
              color: this.tplSelectedExerciseIds.indexOf(ex.id) >= 0 ? p.workout : p.borderSubtle,
            })
            .onClick((): void => {
              this.toggleTemplateExercise(ex.id);
            })
          }, (ex: ExerciseModel): string => ex.id)
        }
        .width('100%')
      }
      .constraintSize({ maxHeight: 260 })

      Button(this.editingTemplateId.length > 0
        ? `保存修改 (${this.tplSelectedExerciseIds.length} 个动作)`
        : `保存模板 (${this.tplSelectedExerciseIds.length} 个动作)`)
        .width('100%')
        .height(44)
        .borderRadius(999)
        .backgroundColor(p.workout)
        .fontColor(p.onAccent)
        .fontSize(14)
        .fontWeight(FontWeight.Bold)
        .enabled(this.tplNameInput.trim().length > 0 && this.tplSelectedExerciseIds.length > 0)
        .opacity(this.tplNameInput.trim().length > 0 && this.tplSelectedExerciseIds.length > 0 ? 1.0 : 0.45)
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
            Text(this.formatVolumeKgText(calcSessionVolumeKg(this.selectedHistorySession)))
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
  private buildLiveExercisePickerSheet(p: WarmPalette) {
    Column({ space: 10 }) {
      Row() {
        Text('添加动作')
          .fontSize(17)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
        Blank()
        Text('取消')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
          .padding({ left: 12, right: 12, top: 6, bottom: 6 })
          .borderRadius(999)
          .backgroundColor(p.surfaceMuted)
          .onClick((): void => {
            this.showLiveExercisePicker = false;
          })
      }
      .width('100%')

      this.buildMuscleFilterBar(this.livePickerFilterGroup, p, (g: MuscleGroup | undefined): void => {
        this.livePickerFilterGroup = g;
      })

      Scroll() {
        Column({ space: 8 }) {
          ForEach(this.getFilteredExercises(this.livePickerFilterGroup), (ex: ExerciseModel): void => {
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
              }
              .layoutWeight(1)

              Text(formatRestDuration(ex.defaultRestSec))
                .fontSize(11)
                .fontColor(p.textSecondary)
            }
            .width('100%')
            .padding({ left: 12, right: 12, top: 11, bottom: 11 })
            .borderRadius(14)
            .backgroundColor(p.canvas)
            .onClick((): void => {
              this.addExerciseToLiveSession(ex);
              this.showLiveExercisePicker = false;
            })
          }, (ex: ExerciseModel): string => ex.id)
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
  private buildLiveWorkoutOverlay(sess: WorkoutSessionModel, p: WarmPalette) {
    Stack({ alignContent: Alignment.Bottom }) {
      Column() {
        // Live Top Bar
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
              Text(sess.title)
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
        .padding({ left: 16, right: 16, top: 10, bottom: 10 })

        List({ space: 12 }) {
          ForEach(sess.exercises, (exLog: WorkoutExerciseLogModel, exIdx: number): void => {
            ListItem() {
              Column({ space: 8 }) {
                Row() {
                  Row({ space: 7 }) {
                    Text(`${exIdx + 1}. ${exLog.exerciseName}`)
                      .fontSize(15)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.textPrimary)
                      .maxLines(1)
                      .textOverflow({ overflow: TextOverflow.Ellipsis })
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
                this.livePickerFilterGroup = undefined;
                this.showLiveExercisePicker = true;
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

        // Hero Card
        ListItem() {
          this.buildHeroCard(this.getPalette())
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
            Row() {
              Text('暂无训练模板')
                .fontSize(13)
                .fontColor(this.getPalette().textSecondary)
              Blank()
              Row({ space: 8 }) {
                Text('导入推/拉/腿')
                  .fontSize(12)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.getPalette().textPrimary)
                  .padding({ left: 12, right: 12, top: 7, bottom: 7 })
                  .borderRadius(999)
                  .backgroundColor(this.getPalette().surfaceMuted)
                  .onClick((): void => {
                    LoopLogStore.getInstance().importDefaultPplTemplates();
                  })
                Text('+ 新建模板')
                  .fontSize(12)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.getPalette().workout)
                  .padding({ left: 12, right: 12, top: 7, bottom: 7 })
                  .borderRadius(999)
                  .backgroundColor(this.getPalette().workoutSoft)
                  .border({ width: 1.5, color: this.getPalette().workout })
                  .onClick((): void => {
                    this.openCreateTemplateSheet(undefined);
                  })
              }
            }
            .width('100%')
            .padding({ left: 16, right: 16, top: 18, bottom: 18 })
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
        this.buildLiveWorkoutOverlay(this.activeSession, this.getPalette())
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
          cornerRadius: { topLeft: 26, topRight: 26 },
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showTemplateSheet, this.buildTemplateEditorSheet(this.getPalette()), {
          height: SheetSize.LARGE,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
          cornerRadius: { topLeft: 26, topRight: 26 },
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showHistorySheet, this.buildHistoryDetailSheet(this.getPalette()), {
          height: SheetSize.FIT_CONTENT,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
          cornerRadius: { topLeft: 26, topRight: 26 },
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showLiveExercisePicker, this.buildLiveExercisePickerSheet(this.getPalette()), {
          height: SheetSize.LARGE,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
          cornerRadius: { topLeft: 26, topRight: 26 },
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showLiveSummarySheet, this.buildLiveSummarySheet(this.getPalette()), {
          height: SheetSize.FIT_CONTENT,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
          cornerRadius: { topLeft: 26, topRight: 26 },
        })
    }
    .width('100%')
    .height('100%')
  }
}
