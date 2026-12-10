import { curves, LengthMetrics, promptAction } from '@kit.ArkUI';
import {
  BodyMetricModel,
  HabitItemModel,
  HabitPresetType,
  HabitTargetDirection,
  LoopLogSnapshot,
  MedCardModel,
  MedItemInput,
  MedSceneTag,
  MedSlotModel,
  WaterCardModel,
  WaterLogModel,
  WorkoutTemplateModel,
  WorkoutTriggerScope,
} from '../model/LoopLogModels';
import { LoopLogStore } from '../data/LoopLogStore';
import {
  formatHabitNumber,
  formatShortMmDd,
  formatTodayHeaderDate,
  getPalette,
  sceneTagLabel,
  shiftIsoDate,
  WARM_CARD_RADIUS,
  WARM_CELL_RADIUS,
  WARM_HEADER_HEIGHT,
  WARM_INPUT_RADIUS,
  WARM_PANEL_RADIUS,
  WarmPalette,
} from '../theme/WarmSoftTheme';

type LoopCellState = 'DONE' | 'TODAY_TODO' | 'MISSED' | 'REST';

interface BoolFreqOption {
  label: string;
  freqNum: number;
  freqDen: number;
}

interface MedCourseOption {
  label: string;
  days: number;
}

const BOOL_FREQ_OPTIONS: BoolFreqOption[] = [
  { label: '每天', freqNum: 1, freqDen: 1 },
  { label: '每周 3 次', freqNum: 3, freqDen: 7 },
  { label: '每周 5 次', freqNum: 5, freqDen: 7 },
  { label: '每隔 2 天', freqNum: 1, freqDen: 2 },
];

const MED_COURSE_OPTIONS: MedCourseOption[] = [
  { label: '长期每日', days: 0 },
  { label: '7天疗程', days: 7 },
  { label: '14天疗程', days: 14 },
];

const MED_SCENE_TAGS: MedSceneTag[] = ['BEFORE_MEAL', 'AFTER_MEAL', 'WITH_MEAL', 'BEDTIME'];
const WORKOUT_WEEKLY_TARGETS: number[] = [2, 3, 4, 5];

@Component
struct WaterWaveBar {
  @Prop @Watch('onProgressChange') progress: number = 0;
  @Prop @Watch('onProgressChange') fillColor: string = '#5B9BD5';
  @Prop @Watch('onProgressChange') trackColor: string = '#E6F1FA';
  @Prop barHeight: number = 9;
  @Prop animateWave: boolean = true;

  @State phase: number = 0;
  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private ctx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);
  private canvasW: number = 240;
  private canvasH: number = 9;
  private waveTimerId: number = -1;

  aboutToAppear(): void {
    if (this.animateWave) {
      this.waveTimerId = setInterval((): void => {
        this.phase = (this.phase + 0.045) % (Math.PI * 2);
        this.drawWave();
      }, 45);
    }
  }

  aboutToDisappear(): void {
    if (this.waveTimerId >= 0) {
      clearInterval(this.waveTimerId);
      this.waveTimerId = -1;
    }
  }

  onProgressChange(): void {
    this.drawWave();
  }

  private drawWave(): void {
    const c: CanvasRenderingContext2D = this.ctx;
    const w: number = this.canvasW;
    const h: number = this.canvasH;
    if (w <= 0 || h <= 0) {
      return;
    }
    c.clearRect(0, 0, w, h);

    // Track pill
    const r: number = h / 2;
    c.fillStyle = this.trackColor;
    c.beginPath();
    c.roundRect(0, 0, w, h, r);
    c.fill();

    const clamped: number = Math.max(0, Math.min(1, this.progress));
    if (clamped <= 0.005) {
      return;
    }

    c.save();
    c.beginPath();
    c.roundRect(0, 0, w, h, r);
    c.clip();

    const fillW: number = Math.max(h, w * clamped);
    c.fillStyle = this.fillColor;
    if (!this.animateWave || clamped >= 0.995) {
      c.beginPath();
      c.roundRect(0, 0, fillW, h, r);
      c.fill();
      c.restore();
      return;
    }

    const amp: number = Math.min(2.2, h * 0.22);
    c.beginPath();
    c.moveTo(0, 0);
    c.lineTo(fillW, 0);
    for (let y: number = 0; y <= h; y += 2) {
      const waveX: number = fillW + Math.sin((y / h) * Math.PI * 2 + this.phase) * amp;
      c.lineTo(waveX, y);
    }
    c.lineTo(0, h);
    c.closePath();
    c.fill();
    c.restore();
  }

  build() {
    Canvas(this.ctx)
      .width('100%')
      .height(this.barHeight)
      .onAreaChange((_oldArea: Area, newArea: Area): void => {
        this.canvasW = Number(newArea.width);
        this.canvasH = Number(newArea.height);
        this.drawWave();
      })
      .onReady((): void => {
        this.drawWave();
      })
  }
}

@Component
struct LoopCheckCellView {
  @Prop @Watch('onCellStateChange') cellState: LoopCellState = 'TODAY_TODO';
  @Prop accentColor: string = '#5B9A8B';
  @Prop onAccentColor: string = '#FFFFFF';
  @Prop mutedSurfaceColor: string = '#F4EFE6';
  @Prop restSurfaceColor: string = '#F9F6F0';
  @Prop mutedTextColor: string = '#A69B92';
  @Prop isToday: boolean = false;
  @Prop cellSize: number = 30;
  onTapCell: () => void = (): void => {};
  onLongPressCell: () => void = (): void => {};

  @State cellScale: number = 1.0;
  private prevState: LoopCellState = 'TODAY_TODO';

  aboutToAppear(): void {
    this.prevState = this.cellState;
  }

  onCellStateChange(): void {
    if (this.cellState === 'DONE' && this.prevState !== 'DONE') {
      this.cellScale = 0.84;
      this.getUIContext().animateTo(
        { duration: 320, curve: curves.springMotion(0.32, 0.56) },
        (): void => {
          this.cellScale = 1.0;
        },
      );
    }
    this.prevState = this.cellState;
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      if (this.cellState === 'DONE') {
        Row()
          .width('100%')
          .height('100%')
          .borderRadius(WARM_CELL_RADIUS)
          .backgroundColor(this.accentColor)
        Text('✓')
          .fontSize(14)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.onAccentColor)
      } else if (this.cellState === 'TODAY_TODO') {
        Row()
          .width('100%')
          .height('100%')
          .borderRadius(WARM_CELL_RADIUS)
          .backgroundColor(this.accentColor)
          .opacity(0.14)
        Row()
          .width('100%')
          .height('100%')
          .borderRadius(WARM_CELL_RADIUS)
          .border({
            width: 1.5,
            color: this.accentColor,
            style: BorderStyle.Dashed,
          })
        Text('+')
          .fontSize(15)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.accentColor)
      } else if (this.cellState === 'REST') {
        Row()
          .width('100%')
          .height('100%')
          .borderRadius(WARM_CELL_RADIUS)
          .backgroundColor(this.restSurfaceColor)
        Text('−')
          .fontSize(13)
          .fontWeight(FontWeight.Medium)
          .fontColor(this.mutedTextColor)
      } else {
        Row()
          .width('100%')
          .height('100%')
          .borderRadius(WARM_CELL_RADIUS)
          .backgroundColor(this.mutedSurfaceColor)
      }
    }
    .width(this.cellSize)
    .height(this.cellSize)
    .scale({ x: this.cellScale, y: this.cellScale })
    .onClick((): void => {
      this.onTapCell();
    })
    .gesture(
      LongPressGesture({ repeat: false, duration: 450 })
        .onAction((): void => {
          if (!this.isToday) {
            this.onLongPressCell();
          }
        }),
    )
  }
}

@Component
struct HabitBadgeIcon {
  @Prop presetType: HabitPresetType = 'STANDARD_BOOL';
  @Prop @Watch('onTintChange') tint: string = '#5B9A8B';
  @Prop bgColor: string = '#E5F2EE';

  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private ctx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);

  onTintChange(): void {
    this.drawGlyph();
  }

  private drawGlyph(): void {
    const c: CanvasRenderingContext2D = this.ctx;
    c.clearRect(0, 0, 18, 18);
    c.strokeStyle = this.tint;
    c.fillStyle = this.tint;
    c.lineWidth = 1.9;
    c.lineCap = 'round';
    c.lineJoin = 'round';

    if (this.presetType === 'HYDRATION') {
      c.beginPath();
      c.moveTo(9, 2.5);
      c.quadraticCurveTo(14, 8.2, 14, 11.4);
      c.arc(9, 11.4, 5, 0, Math.PI, false);
      c.quadraticCurveTo(4, 8.2, 9, 2.5);
      c.stroke();
    } else if (this.presetType === 'MEDICATION') {
      c.save();
      c.translate(9, 9);
      c.rotate(-Math.PI / 4);
      c.beginPath();
      c.roundRect(-6, -3, 12, 6, 3);
      c.stroke();
      c.beginPath();
      c.moveTo(0, -3);
      c.lineTo(0, 3);
      c.stroke();
      c.restore();
    } else if (this.presetType === 'WORKOUT_LINK') {
      c.beginPath();
      c.moveTo(5.6, 9);
      c.lineTo(12.4, 9);
      c.moveTo(4.8, 5.5);
      c.lineTo(4.8, 12.5);
      c.moveTo(13.2, 5.5);
      c.lineTo(13.2, 12.5);
      c.stroke();
      c.beginPath();
      c.roundRect(2.2, 6.5, 2.2, 5, 1);
      c.roundRect(13.6, 6.5, 2.2, 5, 1);
      c.stroke();
    } else {
      c.beginPath();
      c.arc(9, 9, 6.2, 0, Math.PI * 2);
      c.stroke();
      c.beginPath();
      c.moveTo(6.1, 9.2);
      c.lineTo(8.3, 11.4);
      c.lineTo(12.2, 7.0);
      c.stroke();
    }
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      Canvas(this.ctx)
        .width(18)
        .height(18)
        .onReady((): void => {
          this.drawGlyph();
        })
    }
    .width(32)
    .height(32)
    .borderRadius(10)
    .backgroundColor(this.bgColor)
  }
}

interface WaterBurstParticle {
  angle: number;
  distance: number;
  radius: number;
  color: string;
  isDroplet: boolean;
}

@Component
struct WaterCardView {
  @Prop @Watch('onWaterChange') todayMl: number = 0;
  @Prop @Watch('onWaterChange') targetMl: number = 2000;
  @Prop step0: number = 200;
  @Prop step1: number = 300;
  @Prop step2: number = 500;
  @Prop hasLogs: boolean = false;
  @Prop isDark: boolean = false;
  onOpenLogs: () => void = (): void => {};
  onAddWater: (ml: number) => void = (): void => {};
  onUndoWater: () => void = (): void => {};

  @State cardScale: number = 1.0;
  @State isCelebrating: boolean = false;

  private prevGoalReached: boolean = false;
  private cardW: number = 320;
  private cardH: number = 112;
  private burstTimerId: number = -1;
  private burstStartMs: number = 0;
  private particles: WaterBurstParticle[] = [];
  private burstSettings: RenderingContextSettings = new RenderingContextSettings(true);
  private burstCtx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.burstSettings);

  aboutToAppear(): void {
    this.prevGoalReached = this.isGoalReached();
  }

  aboutToDisappear(): void {
    this.stopBurst();
  }

  private getPalette(): WarmPalette {
    return getPalette(this.isDark);
  }

  private isGoalReached(): boolean {
    return this.targetMl > 0 && this.todayMl >= this.targetMl;
  }

  private getProgress(): number {
    if (this.targetMl <= 0) {
      return 0;
    }
    return Math.max(0, Math.min(1, this.todayMl / this.targetMl));
  }

  private getAccentColor(): string {
    const p: WarmPalette = this.getPalette();
    return this.isGoalReached() ? p.habit : p.water;
  }

  private getSoftBgColor(): string {
    const p: WarmPalette = this.getPalette();
    return this.isGoalReached() ? p.habitSoft : p.waterSoft;
  }

  private getSoftSageBorder(): string {
    return this.isDark ? '#4D7AC4B2' : '#405B9A8B';
  }

  onWaterChange(): void {
    const nowReached: boolean = this.isGoalReached();
    if (!this.prevGoalReached && nowReached) {
      this.triggerCelebration();
    }
    this.prevGoalReached = nowReached;
  }

  private triggerCelebration(): void {
    // Jelly spring scale pulse (1.0 -> 1.03 -> 1.0)
    this.cardScale = 1.0;
    this.getUIContext().animateTo(
      {
        duration: 180,
        curve: curves.springMotion(0.32, 0.56),
        onFinish: (): void => {
          this.getUIContext().animateTo(
            { duration: 320, curve: curves.springMotion(0.38, 0.68) },
            (): void => {
              this.cardScale = 1.0;
            },
          );
        },
      },
      (): void => {
        this.cardScale = 1.03;
      },
    );

    // Canvas radial sparkle/droplet burst (~800ms)
    this.stopBurst();
    const p: WarmPalette = this.getPalette();
    const paletteColors: string[] = [p.habit, p.water, p.med, p.workout];
    const count: number = 18;
    const list: WaterBurstParticle[] = [];
    for (let i: number = 0; i < count; i++) {
      const baseAngle: number = (Math.PI * 2 * i) / count;
      const jitter: number = ((i % 3) - 1) * 0.11;
      const dist: number = 38 + (i % 4) * 14;
      const radius: number = 2.6 + (i % 3) * 0.85;
      list.push({
        angle: baseAngle + jitter,
        distance: dist,
        radius: radius,
        color: paletteColors[i % paletteColors.length],
        isDroplet: i % 2 === 1,
      });
    }
    this.particles = list;
    this.burstStartMs = Date.now();
    this.isCelebrating = true;
    this.burstTimerId = setInterval((): void => {
      this.stepBurst();
    }, 16);
  }

  private stepBurst(): void {
    const elapsed: number = Date.now() - this.burstStartMs;
    const t: number = Math.min(1, elapsed / 800);
    this.drawBurstFrame(t);
    if (t >= 1) {
      this.stopBurst();
    }
  }

  private stopBurst(): void {
    if (this.burstTimerId >= 0) {
      clearInterval(this.burstTimerId);
      this.burstTimerId = -1;
    }
    if (this.cardW > 0 && this.cardH > 0) {
      this.burstCtx.clearRect(0, 0, this.cardW, this.cardH);
    }
    this.isCelebrating = false;
  }

  private drawBurstFrame(t: number): void {
    const w: number = this.cardW;
    const h: number = this.cardH;
    if (w <= 0 || h <= 0) {
      return;
    }
    const c: CanvasRenderingContext2D = this.burstCtx;
    c.clearRect(0, 0, w, h);

    const ease: number = 1 - Math.pow(1 - t, 3);
    const alpha: number = t < 0.2 ? t / 0.2 : Math.max(0, 1 - (t - 0.2) / 0.8);
    const originX: number = w * 0.5;
    const originY: number = h * 0.42;
    const p: WarmPalette = this.getPalette();

    c.save();
    c.globalAlpha = (1 - t) * 0.35;
    c.strokeStyle = p.habit;
    c.lineWidth = 2.0 * (1 - t * 0.5);
    c.beginPath();
    c.arc(originX, originY, 10 + 54 * ease, 0, Math.PI * 2);
    c.stroke();
    c.restore();

    for (let i: number = 0; i < this.particles.length; i++) {
      const pt: WaterBurstParticle = this.particles[i];
      const dist: number = pt.distance * ease;
      const px: number = originX + Math.cos(pt.angle) * dist;
      const py: number = originY + Math.sin(pt.angle) * dist + 10 * t * t;
      const scale: number = 1 - t * 0.35;
      const r: number = pt.radius * scale;

      c.save();
      c.globalAlpha = alpha;
      c.fillStyle = pt.color;
      c.translate(px, py);
      if (pt.isDroplet) {
        c.rotate(pt.angle + Math.PI / 2);
        c.beginPath();
        c.moveTo(0, -r * 1.45);
        c.quadraticCurveTo(r * 1.1, 0, 0, r * 1.1);
        c.quadraticCurveTo(-r * 1.1, 0, 0, -r * 1.45);
        c.closePath();
        c.fill();
      } else {
        const inner: number = r * 0.42;
        const outer: number = r * 1.35;
        c.beginPath();
        c.moveTo(0, -outer);
        c.lineTo(inner, -inner);
        c.lineTo(outer, 0);
        c.lineTo(inner, inner);
        c.lineTo(0, outer);
        c.lineTo(-inner, inner);
        c.lineTo(-outer, 0);
        c.lineTo(-inner, -inner);
        c.closePath();
        c.fill();
      }
      c.restore();
    }
  }

  build() {
    Stack() {
      Column({ space: 9 }) {
        Row({ space: 10 }) {
          HabitBadgeIcon({
            presetType: 'HYDRATION',
            tint: this.getAccentColor(),
            bgColor: this.getSoftBgColor(),
          })
          Column({ space: 5 }) {
            Row({ space: 6 }) {
              Text('每日喝水')
                .fontSize(14)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.getPalette().textPrimary)
              if (this.isGoalReached()) {
                Text('✓ 已达标')
                  .fontSize(11)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.getPalette().habit)
                  .padding({ left: 7, right: 7, top: 2, bottom: 2 })
                  .borderRadius(999)
                  .backgroundColor(this.getPalette().habitSoft)
              }
              Blank()
              Text(`${this.todayMl} / ${this.targetMl} ml ›`)
                .fontSize(13)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.getAccentColor())
            }
            .width('100%')
            .alignItems(VerticalAlign.Center)

            WaterWaveBar({
              progress: this.getProgress(),
              fillColor: this.getAccentColor(),
              trackColor: this.getSoftBgColor(),
              barHeight: 9,
              animateWave: true,
            })
          }
          .layoutWeight(1)
        }
        .width('100%')
        .onClick((): void => {
          this.onOpenLogs();
        })

        Row({ space: 6 }) {
          Text(`+${this.step0}ml`)
            .layoutWeight(1)
            .textAlign(TextAlign.Center)
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.isGoalReached() ? this.getPalette().habit : this.getPalette().water)
            .padding({ top: 7, bottom: 7 })
            .borderRadius(999)
            .backgroundColor(this.isGoalReached() ? this.getPalette().habitSoft : this.getPalette().waterSoft)
            .onClick((): void => {
              this.onAddWater(this.step0);
            })

          Text(`+${this.step1}ml`)
            .layoutWeight(1)
            .textAlign(TextAlign.Center)
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.isGoalReached() ? this.getPalette().habit : this.getPalette().water)
            .padding({ top: 7, bottom: 7 })
            .borderRadius(999)
            .backgroundColor(this.isGoalReached() ? this.getPalette().habitSoft : this.getPalette().waterSoft)
            .onClick((): void => {
              this.onAddWater(this.step1);
            })

          Text(`+${this.step2}ml`)
            .layoutWeight(1)
            .textAlign(TextAlign.Center)
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.isGoalReached() ? this.getPalette().habit : this.getPalette().water)
            .padding({ top: 7, bottom: 7 })
            .borderRadius(999)
            .backgroundColor(this.isGoalReached() ? this.getPalette().habitSoft : this.getPalette().waterSoft)
            .onClick((): void => {
              this.onAddWater(this.step2);
            })

          Stack({ alignContent: Alignment.Center }) {
            Text('↺')
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().textPrimary)
          }
          .width(32)
          .height(32)
          .borderRadius(999)
          .backgroundColor(this.getPalette().surfaceMuted)
          .opacity(this.hasLogs ? 1.0 : 0.42)
          .onClick((): void => {
            if (this.hasLogs) {
              this.onUndoWater();
            }
          })
        }
        .width('100%')
      }
      .width('100%')
      .padding({ left: 14, right: 14, top: 12, bottom: 12 })

      if (this.isCelebrating) {
        Canvas(this.burstCtx)
          .width('100%')
          .height('100%')
          .hitTestBehavior(HitTestMode.None)
          .onReady((): void => {
            const elapsed: number = Date.now() - this.burstStartMs;
            this.drawBurstFrame(Math.min(1, Math.max(0, elapsed / 800)));
          })
      }
    }
    .width('100%')
    .borderRadius(WARM_CARD_RADIUS)
    .backgroundColor(this.getPalette().surface)
    .border({
      width: this.isGoalReached() ? 1.5 : (this.isDark ? 1 : 0),
      color: this.isGoalReached() ? this.getSoftSageBorder() : this.getPalette().borderSubtle,
    })
    .shadow({ radius: 16, color: this.getPalette().cardShadow, offsetX: 0, offsetY: 6 })
    .scale({ x: this.cardScale, y: this.cardScale })
    .clip(true)
    .onAreaChange((_oldArea: Area, newArea: Area): void => {
      this.cardW = Number(newArea.width);
      this.cardH = Number(newArea.height);
    })
  }
}

@Component
export struct HabitsTab {
  @Prop snapshot: LoopLogSnapshot;
  @Prop isDark: boolean = false;
  onQuickStartWorkout: (templateHint?: string) => void = (): void => {};

  @State windowOffsetDays: number = 0;
  @State showWaterLogSheet: boolean = false;
  @State showMedManageSheet: boolean = false;
  @State showCreateTypeSheet: boolean = false;
  @State showEditorSheet: boolean = false;

  // Unified Editor State
  @State editorType: HabitPresetType = 'STANDARD_BOOL';
  @State editorIsEdit: boolean = false;
  @State editingHabitId: string = '';
  @State editingSlotId: string = '';
  @State editorConfirmDelete: boolean = false;

  // Bool form
  @State formBoolName: string = '';
  @State formBoolFreqIdx: number = 0;
  @State formBoolReminder: string = '';

  // Num form
  @State formNumName: string = '';
  @State formNumUnit: string = '次';
  @State formNumDirection: HabitTargetDirection = 'AT_LEAST';
  @State formNumTargetText: string = '30';
  @State formNumStepText: string = '10';
  @State formNumPinHome: boolean = true;

  // Water form
  @State formWaterTargetText: string = '2000';
  @State formWaterStep0Text: string = '200';
  @State formWaterStep1Text: string = '300';
  @State formWaterStep2Text: string = '500';

  // Med form
  @State formMedSceneTag: MedSceneTag = 'AFTER_MEAL';
  @State formMedHourText: string = '21';
  @State formMedMinuteText: string = '30';
  @State formMedName: string = '';
  @State formMedAmount: string = '';
  @State formMedCourseDays: number = 0; // -1 = preserve existing end date
  @State formMedExistingCourseEnd: string = '';

  // Workout link form
  @State formWorkoutWeeklyTarget: number = 3;
  @State formWorkoutScope: WorkoutTriggerScope = 'ANY_WORKOUT';
  @State formWorkoutRotate: boolean = true;

  @State confirmRemoveWaterDrawer: boolean = false;
  @State confirmRemoveMedManage: boolean = false;

  private rulerDragStartX: number = 0;

  private getPalette(): WarmPalette {
    return getPalette(this.isDark);
  }

  private getTodayIso(): string {
    return this.snapshot.todayIso;
  }

  private getWindowEndIso(): string {
    return shiftIsoDate(this.getTodayIso(), this.windowOffsetDays);
  }

  private getWindowDates(): string[] {
    const endIso: string = this.getWindowEndIso();
    const dates: string[] = [];
    for (let d: number = -4; d <= 0; d++) {
      dates.push(shiftIsoDate(endIso, d));
    }
    return dates;
  }

  private getDateLabel(dateIso: string): string {
    if (dateIso === this.getTodayIso()) {
      return '今';
    }
    return formatShortMmDd(dateIso);
  }

  private getMatrixHabits(): HabitItemModel[] {
    const trainEnabled: boolean = this.snapshot.settings.trainEnabled;
    return this.snapshot.habits.filter((h: HabitItemModel): boolean => {
      if (h.presetType === 'HYDRATION' || h.presetType === 'MEDICATION') {
        return false;
      }
      if (h.presetType === 'WORKOUT_LINK' && !trainEnabled) {
        return false;
      }
      return true;
    });
  }

  private getPinnedNumericals(): HabitItemModel[] {
    return this.snapshot.habits.filter((h: HabitItemModel): boolean => {
      return h.presetType === 'STANDARD_NUM' && h.pinHomeCard;
    });
  }

  private hasWorkoutLinkHabit(): boolean {
    return this.snapshot.habits.some((h: HabitItemModel): boolean => h.presetType === 'WORKOUT_LINK');
  }

  private findWorkoutLinkHabit(): HabitItemModel | undefined {
    return this.snapshot.habits.find((h: HabitItemModel): boolean => h.presetType === 'WORKOUT_LINK');
  }

  private isCompletelyEmpty(): boolean {
    return this.snapshot.waterCard === undefined &&
      this.snapshot.medCard === undefined &&
      this.getPinnedNumericals().length === 0 &&
      this.getMatrixHabits().length === 0;
  }

  private getLatestWeightKg(): number | undefined {
    const list: BodyMetricModel[] = this.snapshot.bodyMetrics;
    if (list.length === 0) {
      return undefined;
    }
    let latest: BodyMetricModel = list[0];
    for (let i: number = 1; i < list.length; i++) {
      if (list[i].timestampMs > latest.timestampMs) {
        latest = list[i];
      }
    }
    return latest.weightKg;
  }

  private getRecommendedWaterMl(): number {
    const weight: number | undefined = this.getLatestWeightKg();
    if (weight === undefined || weight <= 0) {
      return 2000;
    }
    return Math.round((weight * 33) / 50) * 50;
  }

  private getWaterSteps(water: WaterCardModel): number[] {
    const base: number[] = water.steps.filter((s: number): boolean => s > 0);
    if (base.length >= 3) {
      return [base[0], base[1], base[2]];
    }
    if (base.length === 2) {
      return [base[0], base[1], 500];
    }
    if (base.length === 1) {
      return [base[0], 300, 500];
    }
    return [200, 300, 500];
  }

  private getMedDoneCount(med: MedCardModel): number {
    let cnt: number = 0;
    for (let i: number = 0; i < med.slots.length; i++) {
      if (med.slots[i].done) {
        cnt++;
      }
    }
    return cnt;
  }

  private formatMedTime(hour: number, minute: number): string {
    return `${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}`;
  }

  private formatMedItemsSummary(items: MedItemInput[]): string {
    const parts: string[] = [];
    for (let i: number = 0; i < items.length; i++) {
      const it: MedItemInput = items[i];
      const n: string = it.name.trim();
      if (n.length === 0) {
        continue;
      }
      const a: string = it.amount.trim();
      parts.push(a.length > 0 ? `${n} × ${a}` : n);
    }
    return parts.join(' + ');
  }

  private getHabitAccent(habit: HabitItemModel, p: WarmPalette): string {
    if (habit.presetType === 'WORKOUT_LINK') {
      return p.workout;
    }
    if (habit.presetType === 'STANDARD_NUM') {
      return p.med;
    }
    return p.habit;
  }

  private getHabitSoftBg(habit: HabitItemModel, p: WarmPalette): string {
    if (habit.presetType === 'WORKOUT_LINK') {
      return p.workoutSoft;
    }
    if (habit.presetType === 'STANDARD_NUM') {
      return p.medSoft;
    }
    return p.habitSoft;
  }

  private getHabitMetaText(habit: HabitItemModel): string {
    if (habit.presetType === 'WORKOUT_LINK') {
      return `每周 ${habit.workoutWeeklyTarget} 次`;
    }
    if (habit.presetType === 'STANDARD_NUM') {
      const dir: string = habit.targetDirection === 'AT_MOST' ? '不超过' : '目标';
      return `${dir} ${formatHabitNumber(habit.targetValue)} ${habit.unit}`;
    }
    if (habit.freqNum === 1 && habit.freqDen === 1) {
      return habit.completedDates.length > 0 ? `每天 · 累计 ${habit.completedDates.length} 天` : '每天';
    }
    if (habit.freqDen === 7) {
      return `每周 ${habit.freqNum} 次`;
    }
    if (habit.freqNum === 1 && habit.freqDen > 1) {
      return `每隔 ${habit.freqDen} 天`;
    }
    return `${habit.freqNum}/${habit.freqDen}`;
  }

  private isHabitDoneOnDate(habit: HabitItemModel, dateIso: string): boolean {
    return habit.completedDates.indexOf(dateIso) >= 0;
  }

  private getCellState(habit: HabitItemModel, dateIso: string): LoopCellState {
    if (this.isHabitDoneOnDate(habit, dateIso)) {
      return 'DONE';
    }
    if (dateIso === this.getTodayIso()) {
      return 'TODAY_TODO';
    }
    // Non-daily frequency habits render unscheduled past gaps softly as REST
    if (habit.freqDen > habit.freqNum) {
      const parts: string[] = dateIso.split('-');
      const dayNum: number = parts.length === 3 ? parseInt(parts[2], 10) : 1;
      if (habit.freqDen === 2 && dayNum % 2 === 1) {
        return 'REST';
      }
      if (habit.freqDen === 7 && habit.presetType === 'WORKOUT_LINK') {
        return 'REST';
      }
    }
    return 'MISSED';
  }

  private getRecommendedTemplate(habit: HabitItemModel): WorkoutTemplateModel | undefined {
    const tpls: WorkoutTemplateModel[] = this.snapshot.templates;
    if (tpls.length === 0) {
      return undefined;
    }
    if (!habit.workoutRotateTemplates || this.snapshot.sessions.length === 0) {
      return tpls[0];
    }
    const lastSession = this.snapshot.sessions[0];
    if (lastSession.templateId !== undefined) {
      for (let i: number = 0; i < tpls.length; i++) {
        if (tpls[i].id === lastSession.templateId) {
          return tpls[(i + 1) % tpls.length];
        }
      }
    }
    return tpls[0];
  }

  private getRecommendedTemplateLabel(habit: HabitItemModel): string {
    const tpl: WorkoutTemplateModel | undefined = this.getRecommendedTemplate(habit);
    return tpl !== undefined ? tpl.name : '自由训练';
  }

  private openEditorForNew(preset: HabitPresetType): void {
    this.editorType = preset;
    this.editorConfirmDelete = false;
    this.editingHabitId = '';
    this.editingSlotId = '';

    if (preset === 'STANDARD_BOOL') {
      this.editorIsEdit = false;
      this.formBoolName = '';
      this.formBoolFreqIdx = 0;
      this.formBoolReminder = '';
    } else if (preset === 'STANDARD_NUM') {
      this.editorIsEdit = false;
      this.formNumName = '';
      this.formNumUnit = '次';
      this.formNumDirection = 'AT_LEAST';
      this.formNumTargetText = '30';
      this.formNumStepText = '10';
      this.formNumPinHome = true;
    } else if (preset === 'HYDRATION') {
      const existing: WaterCardModel | undefined = this.snapshot.waterCard;
      this.editorIsEdit = existing !== undefined;
      this.editingHabitId = existing !== undefined ? existing.habitId : '';
      this.formWaterTargetText = (existing !== undefined ? existing.targetMl : this.getRecommendedWaterMl()).toString();
      const steps: number[] = existing !== undefined ? this.getWaterSteps(existing) : [200, 300, 500];
      this.formWaterStep0Text = steps[0].toString();
      this.formWaterStep1Text = steps[1].toString();
      this.formWaterStep2Text = steps[2].toString();
    } else if (preset === 'MEDICATION') {
      const med: MedCardModel | undefined = this.snapshot.medCard;
      this.editorIsEdit = false;
      this.formMedSceneTag = 'AFTER_MEAL';
      this.formMedHourText = '21';
      this.formMedMinuteText = '30';
      this.formMedName = '';
      this.formMedAmount = '';
      this.formMedExistingCourseEnd = med !== undefined && med.courseEndDateIso !== undefined ? med.courseEndDateIso : '';
      this.formMedCourseDays = this.formMedExistingCourseEnd.length > 0 ? -1 : 0;
    } else {
      const existingWl: HabitItemModel | undefined = this.findWorkoutLinkHabit();
      this.editorIsEdit = existingWl !== undefined;
      this.editingHabitId = existingWl !== undefined ? existingWl.id : '';
      this.formWorkoutWeeklyTarget = existingWl !== undefined ? existingWl.workoutWeeklyTarget : 3;
      this.formWorkoutScope = existingWl !== undefined ? existingWl.workoutTriggerScope : 'ANY_WORKOUT';
      this.formWorkoutRotate = existingWl !== undefined ? existingWl.workoutRotateTemplates : true;
    }
    this.showEditorSheet = true;
  }

  private openEditorForHabit(habit: HabitItemModel): void {
    this.editorType = habit.presetType;
    this.editorIsEdit = true;
    this.editingHabitId = habit.id;
    this.editingSlotId = '';
    this.editorConfirmDelete = false;

    if (habit.presetType === 'STANDARD_BOOL') {
      this.formBoolName = habit.name;
      let matchIdx: number = 0;
      for (let i: number = 0; i < BOOL_FREQ_OPTIONS.length; i++) {
        if (BOOL_FREQ_OPTIONS[i].freqNum === habit.freqNum && BOOL_FREQ_OPTIONS[i].freqDen === habit.freqDen) {
          matchIdx = i;
          break;
        }
      }
      this.formBoolFreqIdx = matchIdx;
      this.formBoolReminder = habit.reminderCopy;
    } else if (habit.presetType === 'STANDARD_NUM') {
      this.formNumName = habit.name;
      this.formNumUnit = habit.unit.length > 0 ? habit.unit : '次';
      this.formNumDirection = habit.targetDirection;
      this.formNumTargetText = formatHabitNumber(habit.targetValue);
      this.formNumStepText = formatHabitNumber(habit.quickStep);
      this.formNumPinHome = habit.pinHomeCard;
    } else if (habit.presetType === 'WORKOUT_LINK') {
      this.formWorkoutWeeklyTarget = habit.workoutWeeklyTarget;
      this.formWorkoutScope = habit.workoutTriggerScope;
      this.formWorkoutRotate = habit.workoutRotateTemplates;
    }
    this.showEditorSheet = true;
  }

  private openEditorForMedSlot(slot: MedSlotModel | undefined): void {
    const med: MedCardModel | undefined = this.snapshot.medCard;
    this.editorType = 'MEDICATION';
    this.editorConfirmDelete = false;
    this.editingHabitId = med !== undefined ? med.habitId : '';
    this.formMedExistingCourseEnd = med !== undefined && med.courseEndDateIso !== undefined ? med.courseEndDateIso : '';

    if (slot !== undefined) {
      this.editorIsEdit = true;
      this.editingSlotId = slot.id;
      this.formMedSceneTag = slot.sceneTag;
      this.formMedHourText = slot.hour.toString().padStart(2, '0');
      this.formMedMinuteText = slot.minute.toString().padStart(2, '0');
      const firstItem: MedItemInput | undefined = slot.items.length > 0 ? slot.items[0] : undefined;
      this.formMedName = firstItem !== undefined ? firstItem.name : '';
      this.formMedAmount = firstItem !== undefined ? firstItem.amount : '';
      this.formMedCourseDays = this.formMedExistingCourseEnd.length > 0 ? -1 : 0;
    } else {
      this.editorIsEdit = false;
      this.editingSlotId = '';
      this.formMedSceneTag = 'AFTER_MEAL';
      this.formMedHourText = '21';
      this.formMedMinuteText = '30';
      this.formMedName = '';
      this.formMedAmount = '';
      this.formMedCourseDays = this.formMedExistingCourseEnd.length > 0 ? -1 : 0;
    }
    this.showEditorSheet = true;
  }

  private getEditorTitle(): string {
    switch (this.editorType) {
      case 'STANDARD_BOOL':
        return this.editorIsEdit ? '编辑是非打卡' : '新建是非打卡';
      case 'STANDARD_NUM':
        return this.editorIsEdit ? '编辑数值目标' : '新建数值目标';
      case 'HYDRATION':
        return this.editorIsEdit ? '编辑每日喝水' : '配置每日喝水';
      case 'MEDICATION':
        return this.editorIsEdit ? '编辑用药时段' : '添加用药时段';
      case 'WORKOUT_LINK':
        return this.editorIsEdit ? '编辑训记联动' : '配置训记联动';
    }
  }

  private getEditorSaveAccent(p: WarmPalette): string {
    switch (this.editorType) {
      case 'HYDRATION':
        return p.water;
      case 'MEDICATION':
        return p.med;
      case 'WORKOUT_LINK':
        return p.workout;
      default:
        return p.habit;
    }
  }

  private getEditorDeleteLabel(): string {
    switch (this.editorType) {
      case 'HYDRATION':
        return '移除每日喝水';
      case 'MEDICATION':
        return '删除此时段';
      case 'WORKOUT_LINK':
        return '移除训记联动';
      default:
        return '删除此习惯';
    }
  }

  private getParsedNumTarget(): number {
    const n: number = parseFloat(this.formNumTargetText);
    return isNaN(n) || n <= 0 ? 0 : n;
  }

  private getParsedNumStep(): number {
    const n: number = parseFloat(this.formNumStepText);
    return isNaN(n) || n <= 0 ? 0 : n;
  }

  private getParsedWaterTarget(): number {
    const n: number = parseInt(this.formWaterTargetText, 10);
    return isNaN(n) || n <= 0 ? 0 : n;
  }

  private getParsedWaterSteps(): number[] {
    const s0: number = parseInt(this.formWaterStep0Text, 10);
    const s1: number = parseInt(this.formWaterStep1Text, 10);
    const s2: number = parseInt(this.formWaterStep2Text, 10);
    return [
      isNaN(s0) || s0 <= 0 ? 0 : s0,
      isNaN(s1) || s1 <= 0 ? 0 : s1,
      isNaN(s2) || s2 <= 0 ? 0 : s2,
    ];
  }

  private getParsedMedHour(): number {
    const n: number = parseInt(this.formMedHourText, 10);
    if (isNaN(n)) {
      return 21;
    }
    return Math.max(0, Math.min(23, n));
  }

  private getParsedMedMinute(): number {
    const n: number = parseInt(this.formMedMinuteText, 10);
    if (isNaN(n)) {
      return 30;
    }
    return Math.max(0, Math.min(59, n));
  }

  private getSingleMedItem(): MedItemInput | undefined {
    const name: string = this.formMedName.trim();
    if (name.length === 0) {
      return undefined;
    }
    return { name: name, amount: this.formMedAmount.trim() };
  }

  private canSaveEditor(): boolean {
    switch (this.editorType) {
      case 'STANDARD_BOOL':
        return this.formBoolName.trim().length > 0;
      case 'STANDARD_NUM':
        return this.formNumName.trim().length > 0 &&
          this.formNumUnit.trim().length > 0 &&
          this.getParsedNumTarget() > 0 &&
          this.getParsedNumStep() > 0;
      case 'HYDRATION': {
        const steps: number[] = this.getParsedWaterSteps();
        return this.getParsedWaterTarget() > 0 && steps[0] > 0 && steps[1] > 0 && steps[2] > 0;
      }
      case 'MEDICATION':
        return this.getSingleMedItem() !== undefined;
      case 'WORKOUT_LINK':
        return true;
    }
  }

  private saveEditor(): void {
    const store: LoopLogStore = LoopLogStore.getInstance();
    if (this.editorType === 'HYDRATION') {
      store.saveWaterConfig(this.getParsedWaterTarget(), this.getParsedWaterSteps());
      this.showEditorSheet = false;
      return;
    }
    if (this.editorType === 'MEDICATION') {
      const singleItem: MedItemInput | undefined = this.getSingleMedItem();
      if (singleItem === undefined) {
        return;
      }
      const validItems: MedItemInput[] = [singleItem];
      const slotId: string = this.editingSlotId;
      let existingDone: boolean = false;
      let existingActual: string | undefined = undefined;
      if (this.snapshot.medCard !== undefined && this.editingSlotId.length > 0) {
        const slots: MedSlotModel[] = this.snapshot.medCard.slots;
        for (let i: number = 0; i < slots.length; i++) {
          if (slots[i].id === this.editingSlotId) {
            existingDone = slots[i].done;
            existingActual = slots[i].actualTime;
            break;
          }
        }
      }
      const slot: MedSlotModel = {
        id: slotId,
        hour: this.getParsedMedHour(),
        minute: this.getParsedMedMinute(),
        sceneTag: this.formMedSceneTag,
        items: validItems,
        done: existingDone,
        actualTime: existingActual,
        isDue: false,
      };
      let courseEnd: string | undefined = undefined;
      if (this.formMedCourseDays === -1 && this.formMedExistingCourseEnd.length > 0) {
        courseEnd = this.formMedExistingCourseEnd;
      } else if (this.formMedCourseDays > 0) {
        courseEnd = shiftIsoDate(this.getTodayIso(), this.formMedCourseDays - 1);
      }
      store.saveMedSlot(slot, courseEnd);
      this.showEditorSheet = false;
      return;
    }

    const existing: HabitItemModel | undefined = this.editingHabitId.length > 0
      ? this.snapshot.habits.find((h: HabitItemModel): boolean => h.id === this.editingHabitId)
      : undefined;

    if (this.editorType === 'STANDARD_BOOL') {
      const freqOpt: BoolFreqOption = BOOL_FREQ_OPTIONS[this.formBoolFreqIdx] ?? BOOL_FREQ_OPTIONS[0];
      const habit: HabitItemModel = {
        id: existing !== undefined ? existing.id : `habit_${Date.now()}`,
        name: this.formBoolName.trim(),
        presetType: 'STANDARD_BOOL',
        freqNum: freqOpt.freqNum,
        freqDen: freqOpt.freqDen,
        reminderCopy: this.formBoolReminder.trim(),
        unit: '',
        targetValue: 1,
        targetDirection: 'AT_LEAST',
        quickStep: 1,
        pinHomeCard: false,
        workoutWeeklyTarget: 3,
        workoutTriggerScope: 'ANY_WORKOUT',
        workoutRotateTemplates: true,
        completedDates: existing !== undefined ? existing.completedDates.slice() : [],
        todayValue: existing !== undefined ? existing.todayValue : 0,
      };
      store.saveHabit(habit);
    } else if (this.editorType === 'STANDARD_NUM') {
      const habit: HabitItemModel = {
        id: existing !== undefined ? existing.id : `habit_${Date.now()}`,
        name: this.formNumName.trim(),
        presetType: 'STANDARD_NUM',
        freqNum: 1,
        freqDen: 1,
        reminderCopy: '',
        unit: this.formNumUnit.trim(),
        targetValue: this.getParsedNumTarget(),
        targetDirection: this.formNumDirection,
        quickStep: this.getParsedNumStep(),
        pinHomeCard: this.formNumPinHome,
        workoutWeeklyTarget: 3,
        workoutTriggerScope: 'ANY_WORKOUT',
        workoutRotateTemplates: true,
        completedDates: existing !== undefined ? existing.completedDates.slice() : [],
        todayValue: existing !== undefined ? existing.todayValue : 0,
      };
      store.saveHabit(habit);
    } else {
      const habit: HabitItemModel = {
        id: existing !== undefined ? existing.id : `habit_workout_link_${Date.now()}`,
        name: existing !== undefined ? existing.name : '力量训练',
        presetType: 'WORKOUT_LINK',
        freqNum: this.formWorkoutWeeklyTarget,
        freqDen: 7,
        reminderCopy: '',
        unit: '',
        targetValue: 1,
        targetDirection: 'AT_LEAST',
        quickStep: 1,
        pinHomeCard: false,
        workoutWeeklyTarget: this.formWorkoutWeeklyTarget,
        workoutTriggerScope: this.formWorkoutScope,
        workoutRotateTemplates: this.formWorkoutRotate,
        completedDates: existing !== undefined ? existing.completedDates.slice() : [],
        todayValue: existing !== undefined ? existing.todayValue : 0,
      };
      store.saveHabit(habit);
    }
    this.showEditorSheet = false;
  }

  private deleteFromEditor(): void {
    const store: LoopLogStore = LoopLogStore.getInstance();
    if (this.editorType === 'HYDRATION') {
      store.deleteWaterWidget();
    } else if (this.editorType === 'MEDICATION') {
      if (this.editingSlotId.length > 0) {
        store.deleteMedSlot(this.editingSlotId);
      }
    } else if (this.editingHabitId.length > 0) {
      store.deleteHabit(this.editingHabitId);
    }
    this.showEditorSheet = false;
  }

  private sanitizeDigits(raw: string, maxLen: number): string {
    let out: string = '';
    for (let i: number = 0; i < raw.length; i++) {
      const ch: string = raw.charAt(i);
      if (ch >= '0' && ch <= '9') {
        out += ch;
        if (out.length >= maxLen) {
          break;
        }
      }
    }
    return out;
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

  private showPastHintToast(): void {
    try {
      promptAction.showToast({ message: '长按过去日期可补卡或撤销', duration: 1500 });
    } catch (_e) {
      // Ignore in non-UI test contexts
    }
  }

  @Builder
  private buildSwipeButtons(p: WarmPalette, onEdit: () => void, onDelete: () => void) {
    Row({ space: 6 }) {
      Text('编辑')
        .fontSize(12)
        .fontWeight(FontWeight.Bold)
        .fontColor(p.onAccent)
        .padding({ left: 14, right: 14, top: 10, bottom: 10 })
        .borderRadius(14)
        .backgroundColor(p.habit)
        .onClick((): void => {
          onEdit();
        })
      Text('删除')
        .fontSize(12)
        .fontWeight(FontWeight.Bold)
        .fontColor(p.onAccent)
        .padding({ left: 14, right: 14, top: 10, bottom: 10 })
        .borderRadius(14)
        .backgroundColor(p.danger)
        .onClick((): void => {
          onDelete();
        })
    }
    .padding({ left: 8, right: 8 })
    .height('100%')
    .alignItems(VerticalAlign.Center)
  }

  @Builder
  private buildWaterCard(water: WaterCardModel, p: WarmPalette) {
    WaterCardView({
      todayMl: water.todayMl,
      targetMl: water.targetMl,
      step0: this.getWaterSteps(water)[0],
      step1: this.getWaterSteps(water)[1],
      step2: this.getWaterSteps(water)[2],
      hasLogs: water.logs.length > 0,
      isDark: p.isDark,
      onOpenLogs: (): void => {
        this.confirmRemoveWaterDrawer = false;
        this.showWaterLogSheet = true;
      },
      onAddWater: (ml: number): void => {
        LoopLogStore.getInstance().addWater(ml);
      },
      onUndoWater: (): void => {
        LoopLogStore.getInstance().undoLastWater();
      },
    })
  }

  @Builder
  private buildMedHeader(med: MedCardModel, p: WarmPalette) {
    Row() {
      Row({ space: 10 }) {
        HabitBadgeIcon({
          presetType: 'MEDICATION',
          tint: p.med,
          bgColor: p.medSoft,
        })
        Text('定时用药')
          .fontSize(14)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
      }
      Blank()
      Text(`${this.getMedDoneCount(med)} / ${med.slots.length}`)
        .fontSize(12)
        .fontWeight(FontWeight.Bold)
        .fontColor(med.slots.length > 0 && this.getMedDoneCount(med) === med.slots.length ? p.habit : p.med)
        .padding({ left: 9, right: 9, top: 3, bottom: 3 })
        .borderRadius(999)
        .backgroundColor(med.slots.length > 0 && this.getMedDoneCount(med) === med.slots.length ? p.habitSoft : p.medSoft)
    }
    .width('100%')
    .padding({ left: 14, right: 14, top: 12, bottom: 8 })
    .onClick((): void => {
      this.confirmRemoveMedManage = false;
      this.showMedManageSheet = true;
    })
  }

  @Builder
  private buildMedSlotRow(slot: MedSlotModel, p: WarmPalette) {
    Row({ space: 8 }) {
      Row({ space: 6 }) {
        Text(this.formatMedTime(slot.hour, slot.minute))
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
        Text(sceneTagLabel(slot.sceneTag))
          .fontSize(11)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textSecondary)
          .padding({ left: 6, right: 6, top: 2, bottom: 2 })
          .borderRadius(999)
          .backgroundColor(p.surface)
        Text(this.formatMedItemsSummary(slot.items))
          .fontSize(12)
          .fontColor(p.textPrimary)
          .maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)
      }
      .layoutWeight(1)

      if (slot.done) {
        Text(`✓ ${slot.actualTime !== undefined && slot.actualTime.length > 0 ? slot.actualTime : this.formatMedTime(slot.hour, slot.minute)}`)
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.habit)
          .padding({ left: 8, right: 8, top: 4, bottom: 4 })
          .borderRadius(999)
          .onClick((): void => {
            LoopLogStore.getInstance().toggleMedSlot(slot.id);
          })
      } else {
        Text('服药')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(slot.isDue ? p.onAccent : p.textPrimary)
          .padding({ left: 12, right: 12, top: 5, bottom: 5 })
          .borderRadius(999)
          .backgroundColor(slot.isDue ? p.workout : p.surface)
          .onClick((): void => {
            LoopLogStore.getInstance().toggleMedSlot(slot.id);
          })
      }
    }
    .width('100%')
    .padding({ left: 11, right: 11, top: 8, bottom: 8 })
    .borderRadius(13)
    .backgroundColor(slot.done ? p.habitSoft : (slot.isDue ? p.workoutSoft : p.surfaceMuted))
  }

  @Builder
  private buildPinnedNumCard(habit: HabitItemModel, p: WarmPalette) {
    Column({ space: 8 }) {
      Row() {
        Text(habit.name)
          .fontSize(14)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)
        Text(`${formatHabitNumber(habit.todayValue)} / ${formatHabitNumber(habit.targetValue)} ${habit.unit} (${habit.targetDirection === 'AT_MOST' ? '上限' : '目标'})`)
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(habit.targetDirection === 'AT_MOST' && habit.todayValue > habit.targetValue ? p.danger : p.habit)
      }
      .width('100%')

      Row({ space: 10 }) {
        Row() {
          WaterWaveBar({
            progress: habit.targetValue > 0 ? Math.min(1, habit.todayValue / habit.targetValue) : 0,
            fillColor: habit.targetDirection === 'AT_MOST' && habit.todayValue > habit.targetValue ? p.danger : p.habit,
            trackColor: habit.targetDirection === 'AT_MOST' && habit.todayValue > habit.targetValue ? p.workoutSoft : p.habitSoft,
            barHeight: 9,
            animateWave: false,
          })
        }
        .layoutWeight(1)

        Text(`+${formatHabitNumber(habit.quickStep)} ${habit.unit}`)
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.onAccent)
          .padding({ left: 11, right: 11, top: 6, bottom: 6 })
          .borderRadius(999)
          .backgroundColor(p.habit)
          .onClick((): void => {
            LoopLogStore.getInstance().bumpNumericalHabit(habit.id, habit.quickStep);
          })
      }
      .width('100%')
    }
    .width('100%')
    .padding({ left: 14, right: 14, top: 11, bottom: 11 })
    .borderRadius(WARM_CARD_RADIUS)
    .backgroundColor(p.surface)
    .border({ width: p.isDark ? 1 : 0, color: p.borderSubtle })
    .shadow({ radius: 16, color: p.cardShadow, offsetX: 0, offsetY: 6 })
    .onClick((): void => {
      this.openEditorForHabit(habit);
    })
  }

  @Builder
  private buildMatrixHeader(p: WarmPalette) {
    Column() {
      Row() {
        Row({ space: 4 }) {
          Stack({ alignContent: Alignment.Center }) {
            Text('‹')
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textSecondary)
          }
          .width(22)
          .height(22)
          .borderRadius(999)
          .backgroundColor(p.surfaceMuted)
          .onClick((): void => {
            this.windowOffsetDays -= 1;
          })

          Stack({ alignContent: Alignment.Center }) {
            Text('›')
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textSecondary)
          }
          .width(22)
          .height(22)
          .borderRadius(999)
          .backgroundColor(p.surfaceMuted)
          .opacity(this.windowOffsetDays < 0 ? 1.0 : 0.35)
          .onClick((): void => {
            if (this.windowOffsetDays < 0) {
              this.windowOffsetDays += 1;
            }
          })

          if (this.windowOffsetDays < 0) {
            Text('回今日')
              .fontSize(10)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.habit)
              .padding({ left: 7, right: 7, top: 3, bottom: 3 })
              .borderRadius(999)
              .backgroundColor(p.habitSoft)
              .onClick((): void => {
                this.windowOffsetDays = 0;
              })
          }
        }

        Blank()

        Row({ space: 6 }) {
          ForEach(this.getWindowDates(), (dateIso: string): void => {
            Text(this.getDateLabel(dateIso))
              .width(30)
              .textAlign(TextAlign.Center)
              .fontSize(10)
              .fontWeight(dateIso === this.getTodayIso() ? FontWeight.Bold : FontWeight.Medium)
              .fontColor(dateIso === this.getTodayIso() ? p.habit : p.textMuted)
              .maxLines(1)
          }, (dateIso: string): string => dateIso)
        }
      }
      .width('100%')
      .padding({ left: 14, right: 14, top: 12, bottom: 9 })
      .gesture(
        PanGesture({ direction: PanDirection.Horizontal })
          .onActionStart((event: GestureEvent): void => {
            this.rulerDragStartX = event.offsetX;
          })
          .onActionEnd((event: GestureEvent): void => {
            const delta: number = event.offsetX - this.rulerDragStartX;
            if (delta > 36) {
              this.windowOffsetDays -= 1;
            } else if (delta < -36 && this.windowOffsetDays < 0) {
              this.windowOffsetDays += 1;
            }
          }),
      )

      Divider()
        .strokeWidth(1)
        .color(p.borderSubtle)
        .padding({ left: 14, right: 14 })
    }
    .width('100%')
  }

  @Builder
  private buildMatrixRow(habit: HabitItemModel, p: WarmPalette) {
    Column({ space: 6 }) {
      Row({ space: 8 }) {
        Row({ space: 8 }) {
          HabitBadgeIcon({
            presetType: habit.presetType,
            tint: this.getHabitAccent(habit, p),
            bgColor: this.getHabitSoftBg(habit, p),
          })
          Column({ space: 2 }) {
            Text(habit.name)
              .fontSize(14)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textPrimary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
            Text(this.getHabitMetaText(habit))
              .fontSize(11)
              .fontColor(p.textSecondary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
          }
          .alignItems(HorizontalAlign.Start)
          .layoutWeight(1)
        }
        .layoutWeight(1)
        .onClick((): void => {
          this.openEditorForHabit(habit);
        })

        Row({ space: 6 }) {
          ForEach(this.getWindowDates(), (dateIso: string): void => {
            LoopCheckCellView({
              cellState: this.getCellState(habit, dateIso),
              accentColor: this.getHabitAccent(habit, p),
              onAccentColor: p.onAccent,
              mutedSurfaceColor: p.surfaceMuted,
              restSurfaceColor: p.surfaceRest,
              mutedTextColor: p.textMuted,
              isToday: dateIso === this.getTodayIso(),
              cellSize: 30,
              onTapCell: (): void => {
                if (dateIso === this.getTodayIso()) {
                  LoopLogStore.getInstance().toggleHabitDate(habit.id, dateIso);
                } else {
                  this.showPastHintToast();
                }
              },
              onLongPressCell: (): void => {
                LoopLogStore.getInstance().toggleHabitDate(habit.id, dateIso);
              },
            })
          }, (dateIso: string): string => `${habit.id}_${dateIso}`)
        }
      }
      .width('100%')

      if (habit.presetType === 'WORKOUT_LINK' &&
        this.snapshot.settings.trainEnabled &&
        !this.isHabitDoneOnDate(habit, this.getTodayIso())) {
        Row() {
          Text(`推荐 · ${this.getRecommendedTemplateLabel(habit)}`)
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.workout)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .layoutWeight(1)
          Text('▶ 去开练')
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.onAccent)
            .padding({ left: 10, right: 10, top: 5, bottom: 5 })
            .borderRadius(999)
            .backgroundColor(p.workout)
            .onClick((): void => {
              const tpl: WorkoutTemplateModel | undefined = this.getRecommendedTemplate(habit);
              this.onQuickStartWorkout(tpl !== undefined ? tpl.id : undefined);
            })
        }
        .width('100%')
        .padding({ left: 10, right: 10, top: 6, bottom: 6 })
        .borderRadius(11)
        .backgroundColor(p.workoutSoft)
      }
    }
    .width('100%')
    .padding({ left: 14, right: 14, top: 9, bottom: 9 })
    .backgroundColor(p.surface)
  }

  @Builder
  private buildWaterLogDrawerSheet(p: WarmPalette) {
    Column({ space: 12 }) {
      Row() {
        Text('今日饮水明细')
          .fontSize(17)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
        Blank()
        Row({ space: 8 }) {
          Text('编辑目标')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.water)
            .padding({ left: 12, right: 12, top: 6, bottom: 6 })
            .borderRadius(999)
            .backgroundColor(p.waterSoft)
            .onClick((): void => {
              this.showWaterLogSheet = false;
              this.openEditorForNew('HYDRATION');
            })
          Text('关闭')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.textPrimary)
            .padding({ left: 12, right: 12, top: 6, bottom: 6 })
            .borderRadius(999)
            .backgroundColor(p.surfaceMuted)
            .onClick((): void => {
              this.showWaterLogSheet = false;
            })
        }
      }
      .width('100%')

      if (this.snapshot.waterCard !== undefined) {
        Row() {
          Text(`累计 ${this.snapshot.waterCard.todayMl} ml`)
            .fontSize(14)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.water)
          Blank()
          Text(`目标 ${this.snapshot.waterCard.targetMl} ml`)
            .fontSize(14)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.water)
        }
        .width('100%')
        .padding({ left: 14, right: 14, top: 12, bottom: 12 })
        .borderRadius(15)
        .backgroundColor(p.waterSoft)

        if (this.snapshot.waterCard.logs.length === 0) {
          Text('今天还没有喝水记录')
            .fontSize(13)
            .fontColor(p.textMuted)
            .padding({ top: 24, bottom: 24 })
        } else {
          Scroll() {
            Column({ space: 2 }) {
              ForEach(this.snapshot.waterCard.logs, (log: WaterLogModel, idx: number): void => {
                Column() {
                  Row() {
                    Text(log.timeText)
                      .fontSize(14)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.textPrimary)
                    Blank()
                    Text(`+${log.ml} ml`)
                      .fontSize(14)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.water)
                      .margin({ right: 12 })
                    Text('删除')
                      .fontSize(12)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.textPrimary)
                      .padding({ left: 10, right: 10, top: 5, bottom: 5 })
                      .borderRadius(999)
                      .backgroundColor(p.surfaceMuted)
                      .onClick((): void => {
                        LoopLogStore.getInstance().deleteWaterLog(log.id);
                      })
                  }
                  .width('100%')
                  .padding({ top: 8, bottom: 8 })

                  if (idx < (this.snapshot.waterCard?.logs.length ?? 0) - 1) {
                    Divider().strokeWidth(1).color(p.borderSubtle)
                  }
                }
              }, (log: WaterLogModel): string => log.id)
            }
            .width('100%')
          }
          .constraintSize({ maxHeight: 260 })
        }

        Divider().strokeWidth(1).color(p.borderSubtle)

        Text(this.confirmRemoveWaterDrawer ? '再次点击确认移除每日喝水组件' : '移除每日喝水组件')
          .width('100%')
          .textAlign(TextAlign.Center)
          .fontSize(13)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.danger)
          .padding({ top: 10, bottom: 10 })
          .borderRadius(999)
          .backgroundColor(this.confirmRemoveWaterDrawer ? p.dangerSoft : p.surface)
          .onClick((): void => {
            if (this.confirmRemoveWaterDrawer) {
              this.showWaterLogSheet = false;
              LoopLogStore.getInstance().deleteWaterWidget();
            } else {
              this.confirmRemoveWaterDrawer = true;
            }
          })
      }
    }
    .width('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  @Builder
  private buildMedManageSheet(p: WarmPalette) {
    Column({ space: 12 }) {
      Row() {
        Text('管理 · 定时用药')
          .fontSize(17)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
        Blank()
        Row({ space: 8 }) {
          Text('+ 加时段')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.onAccent)
            .padding({ left: 12, right: 12, top: 6, bottom: 6 })
            .borderRadius(999)
            .backgroundColor(p.med)
            .onClick((): void => {
              this.showMedManageSheet = false;
              this.openEditorForMedSlot(undefined);
            })
          Text('完成')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.textPrimary)
            .padding({ left: 12, right: 12, top: 6, bottom: 6 })
            .borderRadius(999)
            .backgroundColor(p.surfaceMuted)
            .onClick((): void => {
              this.showMedManageSheet = false;
            })
        }
      }
      .width('100%')

      if (this.snapshot.medCard !== undefined) {
        if (this.snapshot.medCard.slots.length === 0) {
          Text('暂无用药时段，点击右上角「+ 加时段」添加')
            .fontSize(13)
            .fontColor(p.textMuted)
            .padding({ top: 16, bottom: 16 })
        } else {
          Scroll() {
            Column({ space: 8 }) {
              ForEach(this.snapshot.medCard.slots, (slot: MedSlotModel): void => {
                Row({ space: 8 }) {
                  Column({ space: 2 }) {
                    Text(`${this.formatMedTime(slot.hour, slot.minute)} · ${sceneTagLabel(slot.sceneTag)}`)
                      .fontSize(14)
                      .fontWeight(FontWeight.Bold)
                      .fontColor(p.textPrimary)
                    Text(this.formatMedItemsSummary(slot.items))
                      .fontSize(12)
                      .fontColor(p.textSecondary)
                      .maxLines(1)
                      .textOverflow({ overflow: TextOverflow.Ellipsis })
                  }
                  .alignItems(HorizontalAlign.Start)
                  .layoutWeight(1)

                  Text('编辑')
                    .fontSize(12)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(p.textPrimary)
                    .padding({ left: 10, right: 10, top: 5, bottom: 5 })
                    .borderRadius(999)
                    .backgroundColor(p.surface)
                    .onClick((): void => {
                      this.showMedManageSheet = false;
                      this.openEditorForMedSlot(slot);
                    })

                  Text('删除')
                    .fontSize(12)
                    .fontWeight(FontWeight.Bold)
                    .fontColor(p.danger)
                    .padding({ left: 10, right: 10, top: 5, bottom: 5 })
                    .borderRadius(999)
                    .backgroundColor(p.surface)
                    .onClick((): void => {
                      LoopLogStore.getInstance().deleteMedSlot(slot.id);
                    })
                }
                .width('100%')
                .padding({ left: 12, right: 12, top: 10, bottom: 10 })
                .borderRadius(15)
                .backgroundColor(p.canvas)
                .onClick((): void => {
                  this.showMedManageSheet = false;
                  this.openEditorForMedSlot(slot);
                })
              }, (slot: MedSlotModel): string => slot.id)
            }
            .width('100%')
          }
          .constraintSize({ maxHeight: 280 })
        }

        Divider().strokeWidth(1).color(p.borderSubtle)

        Text(this.confirmRemoveMedManage ? '再次点击确认移除定时用药' : '移除定时用药组件')
          .width('100%')
          .textAlign(TextAlign.Center)
          .fontSize(13)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.danger)
          .padding({ top: 10, bottom: 10 })
          .borderRadius(999)
          .backgroundColor(this.confirmRemoveMedManage ? p.dangerSoft : p.surface)
          .onClick((): void => {
            if (this.confirmRemoveMedManage) {
              this.showMedManageSheet = false;
              LoopLogStore.getInstance().deleteMedWidget();
            } else {
              this.confirmRemoveMedManage = true;
            }
          })
      }
    }
    .width('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  @Builder
  private buildTypeRow(
    title: string,
    preset: HabitPresetType,
    accent: string,
    softBg: string,
    badgeText: string,
    p: WarmPalette,
  ) {
    Row() {
      Row({ space: 10 }) {
        HabitBadgeIcon({
          presetType: preset,
          tint: accent,
          bgColor: softBg,
        })
        Text(title)
          .fontSize(14)
          .fontWeight(FontWeight.Bold)
          .fontColor(p.textPrimary)
      }
      Blank()
      if (badgeText.length > 0) {
        Text(badgeText)
          .fontSize(11)
          .fontWeight(FontWeight.Bold)
          .fontColor(accent)
          .padding({ left: 9, right: 9, top: 4, bottom: 4 })
          .borderRadius(999)
          .backgroundColor(p.surfaceMuted)
      } else {
        Text('›')
          .fontSize(18)
          .fontColor(accent)
      }
    }
    .width('100%')
    .padding({ left: 12, right: 12, top: 11, bottom: 11 })
    .borderRadius(16)
    .backgroundColor(p.canvas)
    .border({ width: 1, color: p.borderSubtle })
    .onClick((): void => {
      this.showCreateTypeSheet = false;
      this.openEditorForNew(preset);
    })
  }

  @Builder
  private buildCreateTypeSheet(p: WarmPalette) {
    Column({ space: 10 }) {
      Row() {
        Text('新建习惯')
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
            this.showCreateTypeSheet = false;
          })
      }
      .width('100%')

      Text('基础习惯')
        .fontSize(12)
        .fontWeight(FontWeight.Bold)
        .fontColor(p.textMuted)
        .width('100%')

      this.buildTypeRow('是非打卡', 'STANDARD_BOOL', p.habit, p.habitSoft, '', p)
      this.buildTypeRow('数值目标', 'STANDARD_NUM', p.med, p.medSoft, '', p)

      Text('专属组件')
        .fontSize(12)
        .fontWeight(FontWeight.Bold)
        .fontColor(p.textMuted)
        .width('100%')
        .margin({ top: 4 })

      this.buildTypeRow(
        '每日喝水',
        'HYDRATION',
        p.water,
        p.waterSoft,
        this.snapshot.waterCard !== undefined ? '已添加 · 编辑' : '添加',
        p,
      )
      this.buildTypeRow(
        '定时用药 / 补剂',
        'MEDICATION',
        p.med,
        p.medSoft,
        this.snapshot.medCard !== undefined ? '已添加 · 加时段' : '添加',
        p,
      )
      if (this.snapshot.settings.trainEnabled) {
        this.buildTypeRow(
          '训记联动',
          'WORKOUT_LINK',
          p.workout,
          p.workoutSoft,
          this.hasWorkoutLinkHabit() ? '已添加 · 编辑' : '添加',
          p,
        )
      }
    }
    .width('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  @Builder
  private buildLivePreviewStage(p: WarmPalette) {
    Column() {
      if (this.editorType === 'STANDARD_BOOL') {
        Row() {
          Row({ space: 8 }) {
            HabitBadgeIcon({ presetType: 'STANDARD_BOOL', tint: p.habit, bgColor: p.habitSoft })
            Column({ space: 2 }) {
              Text(this.formBoolName.trim().length > 0 ? this.formBoolName.trim() : '新习惯')
                .fontSize(14)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.textPrimary)
              Text(BOOL_FREQ_OPTIONS[this.formBoolFreqIdx].label)
                .fontSize(11)
                .fontColor(p.textSecondary)
            }
            .alignItems(HorizontalAlign.Start)
          }
          Blank()
          LoopCheckCellView({
            cellState: 'TODAY_TODO',
            accentColor: p.habit,
            onAccentColor: p.onAccent,
            mutedSurfaceColor: p.surfaceMuted,
            restSurfaceColor: p.surfaceRest,
            mutedTextColor: p.textMuted,
            isToday: true,
            cellSize: 30,
          })
        }
        .width('100%')
        .padding(10)
        .borderRadius(14)
        .backgroundColor(p.surface)
      } else if (this.editorType === 'STANDARD_NUM') {
        Column({ space: 8 }) {
          Row() {
            Text(this.formNumName.trim().length > 0 ? this.formNumName.trim() : '数值目标')
              .fontSize(14)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textPrimary)
            Blank()
            Text(`0 / ${formatHabitNumber(this.getParsedNumTarget() > 0 ? this.getParsedNumTarget() : 30)} ${this.formNumUnit.trim().length > 0 ? this.formNumUnit.trim() : '次'} (${this.formNumDirection === 'AT_MOST' ? '上限' : '目标'})`)
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.habit)
          }
          .width('100%')

          Row({ space: 8 }) {
            Row() {
              WaterWaveBar({
                progress: 0.35,
                fillColor: p.habit,
                trackColor: p.habitSoft,
                barHeight: 8,
                animateWave: false,
              })
            }
            .layoutWeight(1)

            if (this.formNumPinHome) {
              Text(`+${formatHabitNumber(this.getParsedNumStep() > 0 ? this.getParsedNumStep() : 10)} ${this.formNumUnit.trim().length > 0 ? this.formNumUnit.trim() : '次'}`)
                .fontSize(11)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.onAccent)
                .padding({ left: 10, right: 10, top: 4, bottom: 4 })
                .borderRadius(999)
                .backgroundColor(p.habit)
            }
          }
          .width('100%')
        }
        .width('100%')
        .padding(10)
        .borderRadius(14)
        .backgroundColor(p.surface)
      } else if (this.editorType === 'HYDRATION') {
        Column({ space: 8 }) {
          Row() {
            Text('每日喝水')
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textPrimary)
            Blank()
            Text(`0 / ${this.getParsedWaterTarget() > 0 ? this.getParsedWaterTarget() : this.getRecommendedWaterMl()} ml`)
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.water)
          }
          .width('100%')

          WaterWaveBar({
            progress: 0.28,
            fillColor: p.water,
            trackColor: p.waterSoft,
            barHeight: 8,
            animateWave: false,
          })

          Row({ space: 6 }) {
            Text(`+${this.getParsedWaterSteps()[0] > 0 ? this.getParsedWaterSteps()[0] : 200}`)
              .layoutWeight(1).textAlign(TextAlign.Center).fontSize(11).fontWeight(FontWeight.Bold)
              .fontColor(p.water).padding({ top: 5, bottom: 5 }).borderRadius(999).backgroundColor(p.waterSoft)
            Text(`+${this.getParsedWaterSteps()[1] > 0 ? this.getParsedWaterSteps()[1] : 300} ml`)
              .layoutWeight(1).textAlign(TextAlign.Center).fontSize(11).fontWeight(FontWeight.Bold)
              .fontColor(p.onAccent).padding({ top: 5, bottom: 5 }).borderRadius(999).backgroundColor(p.water)
            Text(`+${this.getParsedWaterSteps()[2] > 0 ? this.getParsedWaterSteps()[2] : 500}`)
              .layoutWeight(1).textAlign(TextAlign.Center).fontSize(11).fontWeight(FontWeight.Bold)
              .fontColor(p.textPrimary).padding({ top: 5, bottom: 5 }).borderRadius(999).backgroundColor(p.surfaceMuted)
          }
          .width('100%')
        }
        .width('100%')
        .padding(10)
        .borderRadius(14)
        .backgroundColor(p.surface)
      } else if (this.editorType === 'MEDICATION') {
        Row({ space: 8 }) {
          Row({ space: 6 }) {
            Text(this.formatMedTime(this.getParsedMedHour(), this.getParsedMedMinute()))
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textPrimary)
            Text(sceneTagLabel(this.formMedSceneTag))
              .fontSize(11)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textSecondary)
              .padding({ left: 6, right: 6, top: 2, bottom: 2 })
              .borderRadius(999)
              .backgroundColor(p.surface)
            Text(this.formatMedItemsSummary([{ name: this.formMedName, amount: this.formMedAmount }]).length > 0
              ? this.formatMedItemsSummary([{ name: this.formMedName, amount: this.formMedAmount }])
              : '鱼油 2粒')
              .fontSize(12)
              .fontColor(p.textPrimary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .layoutWeight(1)
          }
          .layoutWeight(1)

          Text('服药')
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.textPrimary)
            .padding({ left: 10, right: 10, top: 4, bottom: 4 })
            .borderRadius(999)
            .backgroundColor(p.surface)
        }
        .width('100%')
        .padding({ left: 10, right: 10, top: 9, bottom: 9 })
        .borderRadius(13)
        .backgroundColor(p.surfaceMuted)
      } else {
        Column({ space: 6 }) {
          Row() {
            Row({ space: 8 }) {
              HabitBadgeIcon({ presetType: 'WORKOUT_LINK', tint: p.workout, bgColor: p.workoutSoft })
              Column({ space: 2 }) {
                Text('力量训练')
                  .fontSize(14)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(p.textPrimary)
                Text(`每周 ${this.formWorkoutWeeklyTarget} 次 · ${this.formWorkoutScope === 'ANY_WORKOUT' ? '任意训练' : '指定模板'}`)
                  .fontSize(11)
                  .fontColor(p.textSecondary)
              }
              .alignItems(HorizontalAlign.Start)
            }
            Blank()
            LoopCheckCellView({
              cellState: 'TODAY_TODO',
              accentColor: p.workout,
              onAccentColor: p.onAccent,
              mutedSurfaceColor: p.surfaceMuted,
              restSurfaceColor: p.surfaceRest,
              mutedTextColor: p.textMuted,
              isToday: true,
              cellSize: 30,
            })
          }
          .width('100%')

          Row() {
            Text(this.formWorkoutRotate ? '推荐 · 推 / 拉 / 腿轮换' : '推荐 · 自由训练')
              .fontSize(11)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.workout)
            Blank()
            Text('▶ 去开练')
              .fontSize(11)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.onAccent)
              .padding({ left: 9, right: 9, top: 4, bottom: 4 })
              .borderRadius(999)
              .backgroundColor(p.workout)
          }
          .width('100%')
          .padding({ left: 10, right: 10, top: 6, bottom: 6 })
          .borderRadius(10)
          .backgroundColor(p.workoutSoft)
        }
        .width('100%')
        .padding(10)
        .borderRadius(14)
        .backgroundColor(p.surface)
      }
    }
    .width('100%')
    .padding(10)
    .borderRadius(WARM_PANEL_RADIUS)
    .backgroundColor(p.canvas)
    .border({ width: 1, color: p.borderSubtle })
  }

  @Builder
  private buildChip(label: string, selected: boolean, activeColor: string, p: WarmPalette, onTap: () => void) {
    Text(label)
      .fontSize(12)
      .fontWeight(FontWeight.Bold)
      .fontColor(selected ? p.onAccent : p.textPrimary)
      .padding({ left: 12, right: 12, top: 7, bottom: 7 })
      .borderRadius(999)
      .backgroundColor(selected ? activeColor : p.surfaceMuted)
      .onClick((): void => {
        onTap();
      })
  }

  @Builder
  private buildUnifiedEditorSheet(p: WarmPalette) {
    Scroll() {
      Column({ space: 12 }) {
        Row() {
          Text(this.getEditorTitle())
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
              this.showEditorSheet = false;
            })
        }
        .width('100%')

        // Live Mini-Card Preview Stage
        this.buildLivePreviewStage(p)

        // Form Fields per Type
        if (this.editorType === 'STANDARD_BOOL') {
          Column({ space: 6 }) {
            Text('习惯名称').fontSize(12).fontColor(p.textSecondary)
            TextInput({ text: this.formBoolName, placeholder: '例如：睡前阅读' })
              .height(44)
              .borderRadius(WARM_INPUT_RADIUS)
              .backgroundColor(p.canvas)
              .fontColor(p.textPrimary)
              .placeholderColor(p.textMuted)
              .onChange((val: string): void => {
                this.formBoolName = val;
              })
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)

          Column({ space: 6 }) {
            Text('打卡频率').fontSize(12).fontColor(p.textSecondary)
            Flex({ wrap: FlexWrap.Wrap, space: { main: LengthMetrics.vp(6), cross: LengthMetrics.vp(6) } }) {
              ForEach(BOOL_FREQ_OPTIONS, (opt: BoolFreqOption, idx: number): void => {
                this.buildChip(opt.label, this.formBoolFreqIdx === idx, p.habit, p, (): void => {
                  this.formBoolFreqIdx = idx;
                })
              })
            }
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)

          Column({ space: 6 }) {
            Text('自定义提醒文案').fontSize(12).fontColor(p.textSecondary)
            TextInput({ text: this.formBoolReminder, placeholder: '例如：深呼吸，放松 10 分钟' })
              .height(44)
              .borderRadius(WARM_INPUT_RADIUS)
              .backgroundColor(p.canvas)
              .fontColor(p.textPrimary)
              .placeholderColor(p.textMuted)
              .onChange((val: string): void => {
                this.formBoolReminder = val;
              })
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)
        } else if (this.editorType === 'STANDARD_NUM') {
          Row({ space: 8 }) {
            Column({ space: 6 }) {
              Text('习惯名称').fontSize(12).fontColor(p.textSecondary)
              TextInput({ text: this.formNumName, placeholder: '例如：背单词' })
                .height(44)
                .borderRadius(WARM_INPUT_RADIUS)
                .backgroundColor(p.canvas)
                .fontColor(p.textPrimary)
                .placeholderColor(p.textMuted)
                .onChange((val: string): void => {
                  this.formNumName = val;
                })
            }
            .layoutWeight(1.4)
            .alignItems(HorizontalAlign.Start)

            Column({ space: 6 }) {
              Text('单位').fontSize(12).fontColor(p.textSecondary)
              TextInput({ text: this.formNumUnit, placeholder: '个' })
                .height(44)
                .borderRadius(WARM_INPUT_RADIUS)
                .backgroundColor(p.canvas)
                .fontColor(p.textPrimary)
                .placeholderColor(p.textMuted)
                .onChange((val: string): void => {
                  this.formNumUnit = val;
                })
            }
            .layoutWeight(0.6)
            .alignItems(HorizontalAlign.Start)
          }
          .width('100%')

          Column({ space: 6 }) {
            Text('目标方向').fontSize(12).fontColor(p.textSecondary)
            Row({ space: 8 }) {
              this.buildChip('至少达到', this.formNumDirection === 'AT_LEAST', p.habit, p, (): void => {
                this.formNumDirection = 'AT_LEAST';
              })
              this.buildChip('不超过', this.formNumDirection === 'AT_MOST', p.workout, p, (): void => {
                this.formNumDirection = 'AT_MOST';
              })
            }
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)

          Row({ space: 8 }) {
            Column({ space: 6 }) {
              Text('目标值').fontSize(12).fontColor(p.textSecondary)
              TextInput({ text: this.formNumTargetText, placeholder: '30' })
                .height(44)
                .borderRadius(WARM_INPUT_RADIUS)
                .backgroundColor(p.canvas)
                .fontColor(p.textPrimary)
                .type(InputType.NUMBER_DECIMAL)
                .onChange((val: string): void => {
                  this.formNumTargetText = this.sanitizeDecimal(val);
                })
            }
            .layoutWeight(1)
            .alignItems(HorizontalAlign.Start)

            Column({ space: 6 }) {
              Text('快捷步进').fontSize(12).fontColor(p.textSecondary)
              TextInput({ text: this.formNumStepText, placeholder: '10' })
                .height(44)
                .borderRadius(WARM_INPUT_RADIUS)
                .backgroundColor(p.canvas)
                .fontColor(p.textPrimary)
                .type(InputType.NUMBER_DECIMAL)
                .onChange((val: string): void => {
                  this.formNumStepText = this.sanitizeDecimal(val);
                })
            }
            .layoutWeight(1)
            .alignItems(HorizontalAlign.Start)
          }
          .width('100%')

          Row() {
            Text('在首页展开为快捷卡片')
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textPrimary)
            Blank()
            Toggle({ type: ToggleType.Switch, isOn: this.formNumPinHome })
              .selectedColor(p.habit)
              .onChange((isOn: boolean): void => {
                this.formNumPinHome = isOn;
              })
          }
          .width('100%')
          .padding({ left: 12, right: 12, top: 8, bottom: 8 })
          .borderRadius(14)
          .backgroundColor(p.canvas)
        } else if (this.editorType === 'HYDRATION') {
          Row() {
            Column({ space: 2 }) {
              Text('每日目标 (ml)')
                .fontSize(13)
                .fontWeight(FontWeight.Bold)
                .fontColor(p.textPrimary)
              Text(`体重参考 ${this.getRecommendedWaterMl()} ml`)
                .fontSize(11)
                .fontColor(p.water)
            }
            .alignItems(HorizontalAlign.Start)
            Blank()
            TextInput({ text: this.formWaterTargetText, placeholder: '2000' })
              .width(120)
              .height(44)
              .borderRadius(WARM_INPUT_RADIUS)
              .backgroundColor(p.canvas)
              .fontColor(p.textPrimary)
              .type(InputType.Number)
              .onChange((val: string): void => {
                this.formWaterTargetText = this.sanitizeDigits(val, 5);
              })
          }
          .width('100%')

          Row({ space: 8 }) {
            Column({ space: 4 }) {
              Text('杯量 1 (ml)').fontSize(11).fontColor(p.textSecondary)
              TextInput({ text: this.formWaterStep0Text, placeholder: '200' })
                .height(42).borderRadius(WARM_INPUT_RADIUS).backgroundColor(p.canvas)
                .fontColor(p.textPrimary).type(InputType.Number)
                .onChange((v: string): void => { this.formWaterStep0Text = this.sanitizeDigits(v, 4); })
            }.layoutWeight(1).alignItems(HorizontalAlign.Start)

            Column({ space: 4 }) {
              Text('杯量 2 (ml)').fontSize(11).fontColor(p.textSecondary)
              TextInput({ text: this.formWaterStep1Text, placeholder: '300' })
                .height(42).borderRadius(WARM_INPUT_RADIUS).backgroundColor(p.canvas)
                .fontColor(p.textPrimary).type(InputType.Number)
                .onChange((v: string): void => { this.formWaterStep1Text = this.sanitizeDigits(v, 4); })
            }.layoutWeight(1).alignItems(HorizontalAlign.Start)

            Column({ space: 4 }) {
              Text('杯量 3 (ml)').fontSize(11).fontColor(p.textSecondary)
              TextInput({ text: this.formWaterStep2Text, placeholder: '500' })
                .height(42).borderRadius(WARM_INPUT_RADIUS).backgroundColor(p.canvas)
                .fontColor(p.textPrimary).type(InputType.Number)
                .onChange((v: string): void => { this.formWaterStep2Text = this.sanitizeDigits(v, 4); })
            }.layoutWeight(1).alignItems(HorizontalAlign.Start)
          }
          .width('100%')
        } else if (this.editorType === 'MEDICATION') {
          Column({ space: 6 }) {
            Text('服药场景').fontSize(12).fontColor(p.textSecondary)
            Row({ space: 6 }) {
              ForEach(MED_SCENE_TAGS, (tag: MedSceneTag): void => {
                this.buildChip(sceneTagLabel(tag), this.formMedSceneTag === tag, p.workout, p, (): void => {
                  this.formMedSceneTag = tag;
                })
              })
            }
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)

          Column({ space: 6 }) {
            Text('计划时间').fontSize(12).fontColor(p.textSecondary)
            Row({ space: 8 }) {
              TextInput({ text: this.formMedHourText, placeholder: '21' })
                .layoutWeight(1)
                .height(44)
                .borderRadius(WARM_INPUT_RADIUS)
                .backgroundColor(p.canvas)
                .fontColor(p.textPrimary)
                .textAlign(TextAlign.Center)
                .type(InputType.Number)
                .onChange((val: string): void => {
                  const d: string = this.sanitizeDigits(val, 2);
                  const n: number = parseInt(d, 10);
                  this.formMedHourText = !isNaN(n) && n > 23 ? '23' : d;
                })

              Text(':').fontSize(18).fontWeight(FontWeight.Bold).fontColor(p.textSecondary)

              TextInput({ text: this.formMedMinuteText, placeholder: '30' })
                .layoutWeight(1)
                .height(44)
                .borderRadius(WARM_INPUT_RADIUS)
                .backgroundColor(p.canvas)
                .fontColor(p.textPrimary)
                .textAlign(TextAlign.Center)
                .type(InputType.Number)
                .onChange((val: string): void => {
                  const d: string = this.sanitizeDigits(val, 2);
                  const n: number = parseInt(d, 10);
                  this.formMedMinuteText = !isNaN(n) && n > 59 ? '59' : d;
                })
            }
            .width('100%')
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)

          // Single-Medication Editor: 药物名 + 数量
          Column({ space: 8 }) {
            Text('药物与数量').fontSize(12).fontColor(p.textSecondary)
            Row({ space: 8 }) {
              TextInput({ text: this.formMedName, placeholder: '药物名（如 维D3）' })
                .layoutWeight(1.35)
                .height(42)
                .borderRadius(WARM_INPUT_RADIUS)
                .backgroundColor(p.canvas)
                .fontColor(p.textPrimary)
                .placeholderColor(p.textMuted)
                .onChange((val: string): void => {
                  this.formMedName = val;
                })

              TextInput({ text: this.formMedAmount, placeholder: '数量（如 2粒）' })
                .layoutWeight(1.0)
                .height(42)
                .borderRadius(WARM_INPUT_RADIUS)
                .backgroundColor(p.canvas)
                .fontColor(p.textPrimary)
                .placeholderColor(p.textMuted)
                .onChange((val: string): void => {
                  this.formMedAmount = val;
                })
            }
            .width('100%')
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)

          Column({ space: 6 }) {
            Text('服药周期').fontSize(12).fontColor(p.textSecondary)
            Flex({ wrap: FlexWrap.Wrap, space: { main: LengthMetrics.vp(6), cross: LengthMetrics.vp(6) } }) {
              if (this.formMedExistingCourseEnd.length > 0) {
                this.buildChip(
                  `保持当前 (至 ${this.formMedExistingCourseEnd})`,
                  this.formMedCourseDays === -1,
                  p.habit,
                  p,
                  (): void => {
                    this.formMedCourseDays = -1;
                  },
                )
              }
              ForEach(MED_COURSE_OPTIONS, (opt: MedCourseOption): void => {
                this.buildChip(opt.label, this.formMedCourseDays === opt.days, p.habit, p, (): void => {
                  this.formMedCourseDays = opt.days;
                })
              })
            }
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)
        } else {
          Column({ space: 6 }) {
            Text('每周频次').fontSize(12).fontColor(p.textSecondary)
            Row({ space: 6 }) {
              ForEach(WORKOUT_WEEKLY_TARGETS, (cnt: number): void => {
                this.buildChip(`每周 ${cnt} 次`, this.formWorkoutWeeklyTarget === cnt, p.workout, p, (): void => {
                  this.formWorkoutWeeklyTarget = cnt;
                })
              })
            }
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)

          Column({ space: 6 }) {
            Text('触发条件').fontSize(12).fontColor(p.textSecondary)
            Row({ space: 8 }) {
              this.buildChip('任意训练', this.formWorkoutScope === 'ANY_WORKOUT', p.habit, p, (): void => {
                this.formWorkoutScope = 'ANY_WORKOUT';
              })
              this.buildChip('指定模板', this.formWorkoutScope === 'SPECIFIC_TEMPLATE', p.habit, p, (): void => {
                this.formWorkoutScope = 'SPECIFIC_TEMPLATE';
              })
            }
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)

          Row() {
            Text('轮换推荐模板')
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(p.textPrimary)
            Blank()
            Toggle({ type: ToggleType.Switch, isOn: this.formWorkoutRotate })
              .selectedColor(p.habit)
              .onChange((isOn: boolean): void => {
                this.formWorkoutRotate = isOn;
              })
          }
          .width('100%')
          .padding({ left: 12, right: 12, top: 8, bottom: 8 })
          .borderRadius(14)
          .backgroundColor(p.canvas)
        }

        Button(this.editorIsEdit ? '保存修改' : '保存')
          .width('100%')
          .height(44)
          .borderRadius(999)
          .backgroundColor(this.getEditorSaveAccent(p))
          .fontColor(p.onAccent)
          .fontSize(14)
          .fontWeight(FontWeight.Bold)
          .opacity(this.canSaveEditor() ? 1.0 : 0.45)
          .enabled(this.canSaveEditor())
          .onClick((): void => {
            this.saveEditor();
          })

        if (this.editorIsEdit) {
          Divider().strokeWidth(1).color(p.borderSubtle)
          Text(this.editorConfirmDelete ? `再次点击确认${this.getEditorDeleteLabel()}` : this.getEditorDeleteLabel())
            .width('100%')
            .textAlign(TextAlign.Center)
            .fontSize(13)
            .fontWeight(FontWeight.Bold)
            .fontColor(p.danger)
            .padding({ top: 10, bottom: 10 })
            .borderRadius(999)
            .backgroundColor(this.editorConfirmDelete ? p.dangerSoft : p.surface)
            .onClick((): void => {
              if (this.editorConfirmDelete) {
                this.deleteFromEditor();
              } else {
                this.editorConfirmDelete = true;
              }
            })
        }
      }
      .width('100%')
      .padding({ left: 20, right: 20, top: 8, bottom: 28 })
    }
    .width('100%')
    .constraintSize({ maxHeight: '86%' })
    .scrollBar(BarState.Off)
  }

  build() {
    Stack() {
      List({ space: 10 }) {
        // Unified 42vp Tab Header
        ListItem() {
          Row() {
            Row({ space: 8 }) {
              Text('习惯')
                .fontSize(26)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.getPalette().textPrimary)
              Text(formatTodayHeaderDate(this.getTodayIso()))
                .fontSize(12)
                .fontColor(this.getPalette().textSecondary)
                .margin({ bottom: 2 })
            }
            .alignItems(VerticalAlign.Bottom)

            Blank()

            Text('+ 新建')
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.getPalette().onAccent)
              .padding({ left: 13, right: 13, top: 7, bottom: 7 })
              .borderRadius(999)
              .backgroundColor(this.getPalette().habit)
              .onClick((): void => {
                this.showCreateTypeSheet = true;
              })
          }
          .width('100%')
          .height(WARM_HEADER_HEIGHT)
        }

        // Upper Zone 1: Slim 2-Row Water Card
        if (this.snapshot.waterCard !== undefined) {
          ListItem() {
            this.buildWaterCard(this.snapshot.waterCard, this.getPalette())
          }
          .swipeAction({
            end: {
              builder: (): void => {
                this.buildSwipeButtons(
                  this.getPalette(),
                  (): void => {
                    this.openEditorForNew('HYDRATION');
                  },
                  (): void => {
                    LoopLogStore.getInstance().deleteWaterWidget();
                  },
                );
              },
            },
          })
        }

        // Upper Zone 2: Slim Timed Medication Card (ListItemGroup with swipeable MedSlotRows)
        if (this.snapshot.medCard !== undefined) {
          ListItemGroup({
            header: (): void => {
              if (this.snapshot.medCard !== undefined) {
                this.buildMedHeader(this.snapshot.medCard, this.getPalette());
              }
            },
            space: 6,
          }) {
            if (this.snapshot.medCard.slots.length === 0) {
              ListItem() {
                Text('暂无用药时段，点击卡片头部添加')
                  .fontSize(12)
                  .fontColor(this.getPalette().textMuted)
                  .padding({ left: 14, right: 14, top: 6, bottom: 12 })
                  .width('100%')
                  .onClick((): void => {
                    this.confirmRemoveMedManage = false;
                    this.showMedManageSheet = true;
                  })
              }
            } else {
              ForEach(this.snapshot.medCard.slots, (slot: MedSlotModel): void => {
                ListItem() {
                  Column() {
                    this.buildMedSlotRow(slot, this.getPalette())
                  }
                  .width('100%')
                  .padding({ left: 14, right: 14 })
                }
                .swipeAction({
                  end: {
                    builder: (): void => {
                      this.buildSwipeButtons(
                        this.getPalette(),
                        (): void => {
                          this.openEditorForMedSlot(slot);
                        },
                        (): void => {
                          LoopLogStore.getInstance().deleteMedSlot(slot.id);
                        },
                      );
                    },
                  },
                })
              }, (slot: MedSlotModel): string => slot.id)
            }
          }
          .padding({ bottom: 12 })
          .borderRadius(WARM_CARD_RADIUS)
          .backgroundColor(this.getPalette().surface)
          .border({ width: this.isDark ? 1 : 0, color: this.getPalette().borderSubtle })
          .shadow({ radius: 16, color: this.getPalette().cardShadow, offsetX: 0, offsetY: 6 })
          .clip(true)
        }

        // Upper Zone 3: Pinned Numerical Cards
        ForEach(this.getPinnedNumericals(), (item: HabitItemModel): void => {
          ListItem() {
            this.buildPinnedNumCard(item, this.getPalette())
          }
          .swipeAction({
            end: {
              builder: (): void => {
                this.buildSwipeButtons(
                  this.getPalette(),
                  (): void => {
                    this.openEditorForHabit(item);
                  },
                  (): void => {
                    LoopLogStore.getInstance().deleteHabit(item.id);
                  },
                );
              },
            },
          })
        }, (item: HabitItemModel): string => `pin_${item.id}`)

        // Empty State or Lower Zone: 5-day Loop Matrix Card
        if (this.isCompletelyEmpty()) {
          ListItem() {
            Column({ space: 12 }) {
              HabitBadgeIcon({
                presetType: 'STANDARD_BOOL',
                tint: this.getPalette().habit,
                bgColor: this.getPalette().habitSoft,
              })
              Text('还没有习惯')
                .fontSize(16)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.getPalette().textPrimary)
              Text('+ 新建习惯')
                .fontSize(13)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.getPalette().onAccent)
                .padding({ left: 18, right: 18, top: 9, bottom: 9 })
                .borderRadius(999)
                .backgroundColor(this.getPalette().habit)
                .onClick((): void => {
                  this.showCreateTypeSheet = true;
                })
            }
            .width('100%')
            .padding({ top: 32, bottom: 32 })
            .borderRadius(WARM_CARD_RADIUS)
            .backgroundColor(this.getPalette().surface)
            .border({ width: this.isDark ? 1 : 0, color: this.getPalette().borderSubtle })
            .shadow({ radius: 16, color: this.getPalette().cardShadow, offsetX: 0, offsetY: 6 })
          }
        } else {
          ListItemGroup({
            header: (): void => {
              this.buildMatrixHeader(this.getPalette());
            },
          }) {
            if (this.getMatrixHabits().length === 0) {
              ListItem() {
                Text('暂无打卡习惯，点击右上角 + 新建')
                  .width('100%')
                  .textAlign(TextAlign.Center)
                  .fontSize(12)
                  .fontColor(this.getPalette().textMuted)
                  .padding({ top: 20, bottom: 20 })
              }
            } else {
              ForEach(this.getMatrixHabits(), (habit: HabitItemModel, idx: number): void => {
                ListItem() {
                  Column() {
                    this.buildMatrixRow(habit, this.getPalette())
                    if (idx < this.getMatrixHabits().length - 1) {
                      Divider()
                        .strokeWidth(1)
                        .color(this.getPalette().borderSubtle)
                        .padding({ left: 14, right: 14 })
                    }
                  }
                  .width('100%')
                }
                .swipeAction({
                  end: {
                    builder: (): void => {
                      this.buildSwipeButtons(
                        this.getPalette(),
                        (): void => {
                          this.openEditorForHabit(habit);
                        },
                        (): void => {
                          LoopLogStore.getInstance().deleteHabit(habit.id);
                        },
                      );
                    },
                  },
                })
              }, (habit: HabitItemModel): string => habit.id)
            }
          }
          .padding({ bottom: 6 })
          .borderRadius(WARM_CARD_RADIUS)
          .backgroundColor(this.getPalette().surface)
          .border({ width: this.isDark ? 1 : 0, color: this.getPalette().borderSubtle })
          .shadow({ radius: 16, color: this.getPalette().cardShadow, offsetX: 0, offsetY: 6 })
          .clip(true)
        }
      }
      .width('100%')
      .height('100%')
      .padding({ left: 16, right: 16, top: 8 })
      .contentEndOffset(124)
      .scrollBar(BarState.Off)
      .edgeEffect(EdgeEffect.Spring)

      // Dedicated invisible sheet anchors (1 bindSheet per node in ArkUI)
      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showWaterLogSheet, this.buildWaterLogDrawerSheet(this.getPalette()), {
          height: SheetSize.FIT_CONTENT,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showMedManageSheet, this.buildMedManageSheet(this.getPalette()), {
          height: SheetSize.FIT_CONTENT,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showCreateTypeSheet, this.buildCreateTypeSheet(this.getPalette()), {
          height: SheetSize.FIT_CONTENT,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
        })

      Column()
        .width(0)
        .height(0)
        .bindSheet($$this.showEditorSheet, this.buildUnifiedEditorSheet(this.getPalette()), {
          height: SheetSize.LARGE,
          dragBar: true,
          showClose: false,
          backgroundColor: this.getPalette().surface,
        })
    }
    .width('100%')
    .height('100%')
  }
}
