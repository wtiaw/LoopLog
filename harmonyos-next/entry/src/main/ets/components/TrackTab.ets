import {
  AppSettingsModel,
  BodyMetricModel,
  HabitItemModel,
  LoopLogSnapshot,
  MedSlotModel,
  ThemeMode,
  TrackDaySummaryModel,
  TrackFilterMode
} from '../model/LoopLogModels';
import { LoopLogStore } from '../data/LoopLogStore';
import { buildMonthSummaries } from '../core/TrackAggregator';
import { WarmPalette, getPalette } from '../theme/WarmSoftTheme';

type SnapshotRole = 'HABIT' | 'WATER' | 'TRAIN' | 'BODY';

interface TrackSnapshotRowItem {
  id: string;
  role: SnapshotRole;
  badgeText: string;
  title: string;
  subtitle: string;
  detailText: string;
}

interface CalendarDayCell {
  key: string;
  dayNum: number;
  dateIso: string;
  isBlank: boolean;
  isFuture: boolean;
  summary?: TrackDaySummaryModel;
}

interface CalendarWeekRow {
  rowKey: string;
  cells: CalendarDayCell[];
}

const WEEKDAY_HEADERS: string[] = ['一', '二', '三', '四', '五', '六', '日'];
const WEEKDAY_NAMES: string[] = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
const LIGHT_HEATMAP: string[] = ['#E3F0EC', '#B7DCD1', '#83BCAE', '#5B9A8B'];
const DARK_HEATMAP: string[] = ['#23332F', '#2F4F47', '#4E8779', '#7AC4B2'];

@Component
export struct TrackTab {
  @Prop @Watch('onSnapshotChanged') snapshot: LoopLogSnapshot;
  @Prop isDark: boolean = false;
  onOpenGuide: () => void = () => {};

  @State private currentYear: number = 2026;
  @State private currentMonth: number = 12;
  @State private selectedDateIso: string = '2026-12-09';
  @State private filterMode: TrackFilterMode = 'ALL';

  @State private showSettingsSheet: boolean = false;
  @State private inspectingItem?: TrackSnapshotRowItem = undefined;
  @State private showDetailSheet: boolean = false;

  // Settings draft fields
  @State private heightInput: string = '175';
  @State private targetWeightInput: string = '70';
  @State private profileError: string = '';

  aboutToAppear(): void {
    const parts: string[] = this.snapshot.todayIso.split('-');
    if (parts.length === 3) {
      const y: number = parseInt(parts[0], 10);
      const m: number = parseInt(parts[1], 10);
      if (Number.isFinite(y) && Number.isFinite(m) && m >= 1 && m <= 12) {
        this.currentYear = y;
        this.currentMonth = m;
      }
    }
    this.selectedDateIso = this.snapshot.todayIso;
    this.syncProfileDrafts();
  }

  onSnapshotChanged(): void {
    if (this.filterMode === 'TRAIN' && !this.snapshot.settings.trainEnabled) {
      this.filterMode = 'ALL';
    } else if (this.filterMode === 'BODY' && !this.snapshot.settings.bodyEnabled) {
      this.filterMode = 'ALL';
    }
  }

  private syncProfileDrafts(): void {
    this.heightInput = String(Math.round(this.snapshot.settings.heightCm));
    this.targetWeightInput = String(this.snapshot.settings.targetWeightKg);
    this.profileError = '';
  }

  private palette(): WarmPalette {
    return getPalette(this.isDark);
  }

  private pad2(n: number): string {
    return n < 10 ? `0${n}` : `${n}`;
  }

  private makeDateIso(year: number, month: number, day: number): string {
    return `${year}-${this.pad2(month)}-${this.pad2(day)}`;
  }

  private getMonthSummaries(): TrackDaySummaryModel[] {
    return buildMonthSummaries(this.snapshot, this.currentYear, this.currentMonth);
  }

  private getSummaryMap(): Map<string, TrackDaySummaryModel> {
    const list: TrackDaySummaryModel[] = this.getMonthSummaries();
    const map: Map<string, TrackDaySummaryModel> = new Map<string, TrackDaySummaryModel>();
    for (let i: number = 0; i < list.length; i++) {
      map.set(list[i].dateIso, list[i]);
    }
    return map;
  }

  private getMonthHabitRateText(): string {
    const list: TrackDaySummaryModel[] = this.getMonthSummaries();
    let doneSum: number = 0;
    let totalSum: number = 0;
    for (let i: number = 0; i < list.length; i++) {
      const item: TrackDaySummaryModel = list[i];
      if (item.dateIso <= this.snapshot.todayIso && item.habitTotalCount > 0) {
        doneSum += item.habitDoneCount;
        totalSum += item.habitTotalCount;
      }
    }
    if (totalSum <= 0) {
      return '--';
    }
    const pct: number = Math.min(100, Math.max(0, Math.round((doneSum / totalSum) * 100)));
    return `${pct}%`;
  }

  private getMonthWorkoutCountText(): string {
    const list: TrackDaySummaryModel[] = this.getMonthSummaries();
    let count: number = 0;
    for (let i: number = 0; i < list.length; i++) {
      const item: TrackDaySummaryModel = list[i];
      if (
        (item.workoutSplitShort !== undefined && item.workoutSplitShort.length > 0) ||
        (item.workoutTitle !== undefined && item.workoutTitle.length > 0)
      ) {
        count++;
      }
    }
    return `${count} 次`;
  }

  private getMonthBodyCountText(): string {
    const prefix: string = `${this.currentYear}-${this.pad2(this.currentMonth)}-`;
    let count: number = 0;
    const metrics: BodyMetricModel[] = this.snapshot.bodyMetrics;
    for (let i: number = 0; i < metrics.length; i++) {
      if (metrics[i].dateIso.startsWith(prefix)) {
        count++;
      }
    }
    return `${count} 次`;
  }

  private shiftMonth(delta: number): void {
    let nextMonth: number = this.currentMonth + delta;
    let nextYear: number = this.currentYear;
    if (nextMonth < 1) {
      nextMonth = 12;
      nextYear -= 1;
    } else if (nextMonth > 12) {
      nextMonth = 1;
      nextYear += 1;
    }
    this.currentYear = nextYear;
    this.currentMonth = nextMonth;
    const todayPrefix: string = `${nextYear}-${this.pad2(nextMonth)}-`;
    if (this.snapshot.todayIso.startsWith(todayPrefix)) {
      this.selectedDateIso = this.snapshot.todayIso;
    } else {
      this.selectedDateIso = this.makeDateIso(nextYear, nextMonth, 1);
    }
  }

  private buildCalendarWeeks(): CalendarWeekRow[] {
    const firstDay: Date = new Date(this.currentYear, this.currentMonth - 1, 1);
    const leadingBlanks: number = (firstDay.getDay() + 6) % 7;
    const daysInMonth: number = new Date(this.currentYear, this.currentMonth, 0).getDate();
    const summaryMap: Map<string, TrackDaySummaryModel> = this.getSummaryMap();

    const flatCells: CalendarDayCell[] = [];
    for (let i: number = 0; i < leadingBlanks; i++) {
      flatCells.push({
        key: `blank_pre_${i}`,
        dayNum: 0,
        dateIso: '',
        isBlank: true,
        isFuture: false
      });
    }
    for (let d: number = 1; d <= daysInMonth; d++) {
      const iso: string = this.makeDateIso(this.currentYear, this.currentMonth, d);
      flatCells.push({
        key: iso,
        dayNum: d,
        dateIso: iso,
        isBlank: false,
        isFuture: iso > this.snapshot.todayIso,
        summary: summaryMap.get(iso)
      });
    }
    while (flatCells.length % 7 !== 0) {
      const idx: number = flatCells.length;
      flatCells.push({
        key: `blank_post_${idx}`,
        dayNum: 0,
        dateIso: '',
        isBlank: true,
        isFuture: false
      });
    }

    const weeks: CalendarWeekRow[] = [];
    for (let r: number = 0; r < flatCells.length; r += 7) {
      weeks.push({
        rowKey: `week_${this.currentYear}_${this.currentMonth}_${r}`,
        cells: flatCells.slice(r, r + 7)
      });
    }
    return weeks;
  }

  private formatSnapshotTitle(dateIso: string): string {
    const parts: string[] = dateIso.split('-');
    if (parts.length !== 3) {
      return dateIso;
    }
    const y: number = parseInt(parts[0], 10);
    const m: number = parseInt(parts[1], 10);
    const d: number = parseInt(parts[2], 10);
    const dt: Date = new Date(y, m - 1, d);
    const wd: string = WEEKDAY_NAMES[dt.getDay()];
    return `${m}月${d}日 · ${wd}`;
  }

  private getHeatLevelIndex(ratio: number): number {
    if (ratio >= 0.90) {
      return 3;
    }
    if (ratio >= 0.65) {
      return 2;
    }
    if (ratio >= 0.35) {
      return 1;
    }
    if (ratio > 0.0) {
      return 0;
    }
    return -1;
  }

  private cellBackgroundColor(cell: CalendarDayCell, isSelected: boolean): string {
    const p: WarmPalette = this.palette();
    if (!cell.isFuture && this.filterMode === 'HABIT' && cell.summary !== undefined && cell.summary.habitTotalCount > 0) {
      const ratio: number = cell.summary.habitDoneCount / cell.summary.habitTotalCount;
      const lvl: number = this.getHeatLevelIndex(ratio);
      if (lvl >= 0) {
        return this.isDark ? DARK_HEATMAP[lvl] : LIGHT_HEATMAP[lvl];
      }
    }
    if (isSelected) {
      return p.workoutSoft;
    }
    return '#00000000';
  }

  private cellDayTextColor(cell: CalendarDayCell, isSelected: boolean): string {
    const p: WarmPalette = this.palette();
    if (cell.isFuture) {
      return p.textMuted;
    }
    if (this.filterMode === 'HABIT' && cell.summary !== undefined && cell.summary.habitTotalCount > 0) {
      const ratio: number = cell.summary.habitDoneCount / cell.summary.habitTotalCount;
      const lvl: number = this.getHeatLevelIndex(ratio);
      if (lvl >= 2) {
        return p.onAccent;
      }
      if (lvl >= 0) {
        return p.textPrimary;
      }
    }
    if (isSelected) {
      return p.workout;
    }
    return p.textPrimary;
  }

  private formatOneDecimal(value: number): string {
    if (!Number.isFinite(value)) {
      return '--';
    }
    return (Math.round(value * 10) / 10).toFixed(1);
  }

  private sourceLabel(source: 'MANUAL' | 'HUAWEI_HEALTH' | 'BLE_SCALE' | 'CSV_IMPORT'): string {
    if (source === 'HUAWEI_HEALTH') {
      return '华为健康';
    }
    if (source === 'BLE_SCALE') {
      return '蓝牙秤';
    }
    if (source === 'CSV_IMPORT') {
      return 'CSV导入';
    }
    return '手动';
  }

  private buildSelectedDaySnapshotItems(): TrackSnapshotRowItem[] {
    const dateIso: string = this.selectedDateIso;
    const items: TrackSnapshotRowItem[] = [];
    const summaryMap: Map<string, TrackDaySummaryModel> = this.getSummaryMap();
    const summary: TrackDaySummaryModel | undefined = summaryMap.get(dateIso);

    // 1. Habits completed on selected date
    const completedHabitNames: string[] = [];
    const habits: HabitItemModel[] = this.snapshot.habits;
    for (let i: number = 0; i < habits.length; i++) {
      const h: HabitItemModel = habits[i];
      if (h.completedDates.indexOf(dateIso) !== -1) {
        completedHabitNames.push(h.name);
      }
    }
    if (completedHabitNames.length > 0) {
      const joined: string = completedHabitNames.join(' · ');
      items.push({
        id: `habit_${dateIso}`,
        role: 'HABIT',
        badgeText: '习惯',
        title: `完成习惯 ${completedHabitNames.length} 项`,
        subtitle: joined,
        detailText: `当日已完成习惯：${completedHabitNames.join('、')}`
      });
    } else if (summary !== undefined && summary.habitDoneCount > 0) {
      items.push({
        id: `habit_sum_${dateIso}`,
        role: 'HABIT',
        badgeText: '习惯',
        title: `完成习惯 ${summary.habitDoneCount} / ${summary.habitTotalCount} 项`,
        subtitle: '日常打卡',
        detailText: `当日习惯完成率 ${Math.round((summary.habitDoneCount / Math.max(1, summary.habitTotalCount)) * 100)}%`
      });
    }

    // 2. Water & Medication snapshot (for today)
    if (dateIso === this.snapshot.todayIso) {
      const hasWater: boolean = this.snapshot.waterCard !== undefined;
      const hasMed: boolean = this.snapshot.medCard !== undefined && this.snapshot.medCard.slots.length > 0;
      if (hasWater || hasMed) {
        const waterMl: number = this.snapshot.waterCard !== undefined ? this.snapshot.waterCard.todayMl : 0;
        const waterTarget: number = this.snapshot.waterCard !== undefined ? this.snapshot.waterCard.targetMl : 2000;
        const medSlots: MedSlotModel[] = this.snapshot.medCard !== undefined ? this.snapshot.medCard.slots : [];
        let medDone: number = 0;
        for (let i: number = 0; i < medSlots.length; i++) {
          if (medSlots[i].done) {
            medDone++;
          }
        }
        const titleText: string = hasWater ? `饮水 ${waterMl} / ${waterTarget} ml` : `定时用药 ${medDone} / ${medSlots.length}`;
        const subText: string = hasWater && hasMed ? `定时用药 ${medDone} / ${medSlots.length}` : '日常补给记录';
        const detailParts: string[] = [];
        if (hasWater) {
          detailParts.push(`累计饮水 ${waterMl} ml（目标 ${waterTarget} ml）`);
        }
        if (hasMed) {
          detailParts.push(`定时用药已完成 ${medDone} / ${medSlots.length}`);
        }
        items.push({
          id: `water_med_${dateIso}`,
          role: 'WATER',
          badgeText: '补给',
          title: titleText,
          subtitle: subText,
          detailText: detailParts.join('；')
        });
      }
    }

    // 3. Workout session summary (read-only)
    if (this.snapshot.settings.trainEnabled && summary !== undefined) {
      const hasWorkoutTitle: boolean = summary.workoutTitle !== undefined && summary.workoutTitle.length > 0;
      const hasWorkoutSplit: boolean = summary.workoutSplitShort !== undefined && summary.workoutSplitShort.length > 0;
      if (hasWorkoutTitle || hasWorkoutSplit) {
        const wTitle: string = hasWorkoutTitle ? (summary.workoutTitle as string) : `${summary.workoutSplitShort as string}日训练`;
        const splitLabel: string = hasWorkoutSplit ? `${summary.workoutSplitShort as string}日` : '力量训练';
        items.push({
          id: `train_${dateIso}`,
          role: 'TRAIN',
          badgeText: '训记',
          title: wTitle,
          subtitle: splitLabel,
          detailText: `已完成训练：${wTitle}（${splitLabel}）`
        });
      }
    }

    // 4. Body metrics recorded on selected date (read-only)
    if (this.snapshot.settings.bodyEnabled) {
      const dayMetrics: BodyMetricModel[] = [];
      for (let i: number = 0; i < this.snapshot.bodyMetrics.length; i++) {
        if (this.snapshot.bodyMetrics[i].dateIso === dateIso) {
          dayMetrics.push(this.snapshot.bodyMetrics[i]);
        }
      }
      if (dayMetrics.length > 0) {
        const latest: BodyMetricModel = dayMetrics[0];
        const fatText: string = latest.bodyFatPct !== undefined
          ? ` · 体脂 ${this.formatOneDecimal(latest.bodyFatPct)}%`
          : '';
        const src: string = this.sourceLabel(latest.source);
        items.push({
          id: `body_${latest.id}`,
          role: 'BODY',
          badgeText: '体测',
          title: `体重 ${this.formatOneDecimal(latest.weightKg)} kg${fatText}`,
          subtitle: src,
          detailText: `体测记录：体重 ${this.formatOneDecimal(latest.weightKg)} kg${fatText}（来源：${src}）`
        });
      } else if (summary !== undefined && summary.weightKg !== undefined) {
        const fatStr: string = summary.bodyFatPct !== undefined ? ` · 体脂 ${this.formatOneDecimal(summary.bodyFatPct)}%` : '';
        items.push({
          id: `body_sum_${dateIso}`,
          role: 'BODY',
          badgeText: '体测',
          title: `体重 ${this.formatOneDecimal(summary.weightKg)} kg${fatStr}`,
          subtitle: '当日体测',
          detailText: `体重 ${this.formatOneDecimal(summary.weightKg)} kg${fatStr}`
        });
      }
    }

    return items;
  }

  private roleAccent(role: SnapshotRole): string {
    const p: WarmPalette = this.palette();
    if (role === 'WATER') {
      return p.water;
    }
    if (role === 'TRAIN') {
      return p.workout;
    }
    if (role === 'BODY') {
      return p.med;
    }
    return p.habit;
  }

  private roleSoft(role: SnapshotRole): string {
    const p: WarmPalette = this.palette();
    if (role === 'WATER') {
      return p.waterSoft;
    }
    if (role === 'TRAIN') {
      return p.workoutSoft;
    }
    if (role === 'BODY') {
      return p.medSoft;
    }
    return p.habitSoft;
  }

  private async saveSettingsAndClose(): Promise<void> {
    const h: number = Number(this.heightInput.trim());
    const w: number = Number(this.targetWeightInput.trim());
    if (!Number.isFinite(h) || h < 80 || h > 260) {
      this.profileError = '请输入有效身高（80 ~ 260 cm）';
      return;
    }
    if (!Number.isFinite(w) || w < 25 || w > 300) {
      this.profileError = '请输入有效目标体重（25 ~ 300 kg）';
      return;
    }
    const patch: Partial<AppSettingsModel> = {
      heightCm: h,
      targetWeightKg: w
    };
    await LoopLogStore.getInstance().updateSettings(patch);
    this.profileError = '';
    this.showSettingsSheet = false;
  }

  @Builder
  private summaryMetricColumn(value: string, label: string, color: string) {
    Column({ space: 2 }) {
      Text(value)
        .fontSize(18)
        .fontWeight(FontWeight.Bold)
        .fontColor(color)
      Text(label)
        .fontSize(11)
        .fontColor(this.palette().textSecondary)
    }
    .layoutWeight(1)
    .alignItems(HorizontalAlign.Center)
  }

  @Builder
  private filterPillBuilder(mode: TrackFilterMode, label: string, accent: string) {
    Row({ space: 4 }) {
      if (mode !== 'ALL') {
        Row()
          .width(6)
          .height(6)
          .borderRadius(3)
          .backgroundColor(this.filterMode === mode ? this.palette().onAccent : accent)
      }
      Text(label)
        .fontSize(11)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.filterMode === mode ? this.palette().onAccent : this.palette().textSecondary)
        .maxLines(1)
    }
    .padding({ left: 9, right: 9, top: 4, bottom: 4 })
    .backgroundColor(this.filterMode === mode ? accent : this.palette().canvas)
    .borderRadius(999)
    .border({
      width: 1,
      color: this.filterMode === mode ? accent : this.palette().borderSubtle
    })
    .onClick(() => {
      if (mode === 'ALL') {
        this.filterMode = 'ALL';
      } else {
        this.filterMode = this.filterMode === mode ? 'ALL' : mode;
      }
    })
  }

  @Builder
  private calendarCellBuilder(cell: CalendarDayCell) {
    if (cell.isBlank) {
      Column()
        .layoutWeight(1)
        .height(46)
    } else {
      Column({ space: 2 }) {
        Text(String(cell.dayNum))
          .fontSize(12)
          .fontWeight(this.selectedDateIso === cell.dateIso ? FontWeight.Bold : FontWeight.Medium)
          .fontColor(this.cellDayTextColor(cell, this.selectedDateIso === cell.dateIso))
          .maxLines(1)

        if (!cell.isFuture && cell.summary !== undefined) {
          if (this.filterMode === 'ALL') {
            Row({ space: 2.5 }) {
              if (cell.summary.habitDoneCount > 0) {
                Row().width(4.5).height(4.5).borderRadius(2.5).backgroundColor(this.palette().habit)
              }
              if (
                this.snapshot.settings.trainEnabled &&
                ((cell.summary.workoutSplitShort !== undefined && cell.summary.workoutSplitShort.length > 0) ||
                  (cell.summary.workoutTitle !== undefined && cell.summary.workoutTitle.length > 0))
              ) {
                Row().width(4.5).height(4.5).borderRadius(2.5).backgroundColor(this.palette().workout)
              }
              if (this.snapshot.settings.bodyEnabled && cell.summary.weightKg !== undefined) {
                Row().width(4.5).height(4.5).borderRadius(2.5).backgroundColor(this.palette().med)
              }
            }
            .height(10)
            .alignItems(VerticalAlign.Center)
          } else if (this.filterMode === 'HABIT') {
            if (cell.summary.habitTotalCount > 0 && cell.summary.habitDoneCount > 0) {
              Text(`${Math.min(100, Math.round((cell.summary.habitDoneCount / cell.summary.habitTotalCount) * 100))}%`)
                .fontSize(8.5)
                .fontColor(this.cellDayTextColor(cell, this.selectedDateIso === cell.dateIso))
                .height(10)
                .maxLines(1)
            } else {
              Row().height(10)
            }
          } else if (this.filterMode === 'TRAIN') {
            if (
              cell.summary.workoutSplitShort !== undefined &&
              cell.summary.workoutSplitShort.length > 0
            ) {
              Text(cell.summary.workoutSplitShort)
                .fontSize(8.5)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.palette().workout)
                .padding({ left: 4, right: 4, top: 1, bottom: 1 })
                .backgroundColor(this.palette().workoutSoft)
                .borderRadius(5)
                .maxLines(1)
            } else {
              Row().height(10)
            }
          } else if (this.filterMode === 'BODY') {
            if (cell.summary.weightKg !== undefined) {
              Text(this.formatOneDecimal(cell.summary.weightKg))
                .fontSize(8)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.palette().med)
                .padding({ left: 3, right: 3, top: 1, bottom: 1 })
                .backgroundColor(this.palette().medSoft)
                .borderRadius(5)
                .maxLines(1)
            } else {
              Row().height(10)
            }
          }
        } else {
          Row().height(10)
        }
      }
      .layoutWeight(1)
      .height(46)
      .opacity(cell.isFuture ? 0.45 : 1.0)
      .justifyContent(FlexAlign.Center)
      .alignItems(HorizontalAlign.Center)
      .backgroundColor(this.cellBackgroundColor(cell, this.selectedDateIso === cell.dateIso))
      .borderRadius(12)
      .border(this.selectedDateIso === cell.dateIso
        ? { width: 1.5, color: this.palette().workout }
        : { width: 0, color: Color.Transparent })
      .onClick(() => {
        this.selectedDateIso = cell.dateIso;
      })
    }
  }

  @Builder
  private themeOptionButton(mode: ThemeMode, label: string) {
    Button(label)
      .layoutWeight(1)
      .height(36)
      .fontSize(12)
      .fontWeight(FontWeight.Bold)
      .fontColor(this.snapshot.settings.themeMode === mode
        ? this.palette().onAccent
        : this.palette().textSecondary)
      .backgroundColor(this.snapshot.settings.themeMode === mode
        ? this.palette().habit
        : this.palette().surfaceMuted)
      .borderRadius(999)
      .onClick(async () => {
        const patch: Partial<AppSettingsModel> = { themeMode: mode };
        await LoopLogStore.getInstance().updateSettings(patch);
      })
  }

  @Builder
  private settingsSheetBuilder() {
    Scroll() {
      Column({ space: 12 }) {
        Row() {
          Text('设置')
            .fontSize(18)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.palette().textPrimary)
          Blank()
          Button('完成')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.palette().textPrimary)
            .backgroundColor(this.palette().surfaceMuted)
            .borderRadius(999)
            .height(30)
            .onClick(async () => {
              await this.saveSettingsAndClose();
            })
        }
        .width('100%')

        // Appearance
        Text('外观')
          .fontSize(11.5)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textMuted)
          .width('100%')

        Row({ space: 8 }) {
          this.themeOptionButton('LIGHT', '暖浅色')
          this.themeOptionButton('DARK', '暖深色')
          this.themeOptionButton('SYSTEM', '跟随系统')
        }
        .width('100%')

        // Module Toggles
        Text('模块按需开关')
          .fontSize(11.5)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textMuted)
          .width('100%')

        // Core Habit (locked on)
        Row() {
          Column({ space: 2 }) {
            Text('日常习惯')
              .fontSize(14)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.palette().textPrimary)
            Text('核心必选')
              .fontSize(11)
              .fontColor(this.palette().textSecondary)
          }
          .alignItems(HorizontalAlign.Start)
          .layoutWeight(1)

          Toggle({ type: ToggleType.Switch, isOn: true })
            .selectedColor(this.palette().habit)
            .enabled(false)
        }
        .width('100%')
        .padding({ left: 14, right: 14, top: 10, bottom: 10 })
        .backgroundColor(this.palette().canvas)
        .borderRadius(16)

        // Train Module
        Row() {
          Column({ space: 2 }) {
            Text('力量训练（训记）')
              .fontSize(14)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.palette().textPrimary)
            Text('关闭仅隐藏，本地记录保留')
              .fontSize(11)
              .fontColor(this.palette().textSecondary)
          }
          .alignItems(HorizontalAlign.Start)
          .layoutWeight(1)

          Toggle({ type: ToggleType.Switch, isOn: this.snapshot.settings.trainEnabled })
            .selectedColor(this.palette().habit)
            .onChange(async (isOn: boolean) => {
              const patch: Partial<AppSettingsModel> = { trainEnabled: isOn };
              await LoopLogStore.getInstance().updateSettings(patch);
            })
        }
        .width('100%')
        .padding({ left: 14, right: 14, top: 10, bottom: 10 })
        .backgroundColor(this.palette().canvas)
        .borderRadius(16)

        // Body Module
        Row() {
          Column({ space: 2 }) {
            Text('身体数据')
              .fontSize(14)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.palette().textPrimary)
            Text('关闭仅隐藏，本地记录保留')
              .fontSize(11)
              .fontColor(this.palette().textSecondary)
          }
          .alignItems(HorizontalAlign.Start)
          .layoutWeight(1)

          Toggle({ type: ToggleType.Switch, isOn: this.snapshot.settings.bodyEnabled })
            .selectedColor(this.palette().habit)
            .onChange(async (isOn: boolean) => {
              const patch: Partial<AppSettingsModel> = { bodyEnabled: isOn };
              await LoopLogStore.getInstance().updateSettings(patch);
            })
        }
        .width('100%')
        .padding({ left: 14, right: 14, top: 10, bottom: 10 })
        .backgroundColor(this.palette().canvas)
        .borderRadius(16)

        // Profile
        Text('个人档案')
          .fontSize(11.5)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textMuted)
          .width('100%')

        Row({ space: 10 }) {
          Column({ space: 4 }) {
            Text('身高 (cm)')
              .fontSize(11.5)
              .fontColor(this.palette().textSecondary)
            TextInput({ text: this.heightInput, placeholder: '175' })
              .type(InputType.NUMBER_DECIMAL)
              .backgroundColor(this.palette().canvas)
              .fontColor(this.palette().textPrimary)
              .borderRadius(14)
              .height(42)
              .onChange((val: string) => {
                this.heightInput = val;
                this.profileError = '';
              })
          }
          .alignItems(HorizontalAlign.Start)
          .layoutWeight(1)

          Column({ space: 4 }) {
            Text('目标体重 (kg)')
              .fontSize(11.5)
              .fontColor(this.palette().textSecondary)
            TextInput({ text: this.targetWeightInput, placeholder: '70.0' })
              .type(InputType.NUMBER_DECIMAL)
              .backgroundColor(this.palette().canvas)
              .fontColor(this.palette().textPrimary)
              .borderRadius(14)
              .height(42)
              .onChange((val: string) => {
                this.targetWeightInput = val;
                this.profileError = '';
              })
          }
          .alignItems(HorizontalAlign.Start)
          .layoutWeight(1)
        }
        .width('100%')

        if (this.profileError.length > 0) {
          Text(this.profileError)
            .fontSize(12)
            .fontColor(this.palette().danger)
            .width('100%')
        }

        // HarmonyOS NEXT Service Cards info
        Text('鸿蒙桌面服务卡片')
          .fontSize(11.5)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textMuted)
          .width('100%')

        Row({ space: 8 }) {
          Column({ space: 2 }) {
            Text('今日概览')
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.palette().habit)
            Text('2×4 卡片')
              .fontSize(10.5)
              .fontColor(this.palette().textSecondary)
          }
          .layoutWeight(1)
          .padding(10)
          .backgroundColor(this.palette().habitSoft)
          .borderRadius(14)
          .alignItems(HorizontalAlign.Center)

          Column({ space: 2 }) {
            Text('每日喝水')
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.palette().water)
            Text('2×2 卡片')
              .fontSize(10.5)
              .fontColor(this.palette().textSecondary)
          }
          .layoutWeight(1)
          .padding(10)
          .backgroundColor(this.palette().waterSoft)
          .borderRadius(14)
          .alignItems(HorizontalAlign.Center)

          Column({ space: 2 }) {
            Text('定时用药')
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.palette().med)
            Text('2×4 卡片')
              .fontSize(10.5)
              .fontColor(this.palette().textSecondary)
          }
          .layoutWeight(1)
          .padding(10)
          .backgroundColor(this.palette().medSoft)
          .borderRadius(14)
          .alignItems(HorizontalAlign.Center)
        }
        .width('100%')

        Text('长按桌面或上滑应用图标 → 服务卡片，即可一键添加至鸿蒙桌面')
          .fontSize(11)
          .fontColor(this.palette().textMuted)
          .width('100%')

        // Guide Entry
        Text('使用帮助')
          .fontSize(11.5)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textMuted)
          .width('100%')

        Button('查看功能与操作指引')
          .width('100%')
          .height(42)
          .fontSize(13)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textPrimary)
          .backgroundColor(this.palette().surfaceMuted)
          .borderRadius(999)
          .onClick(() => {
            this.showSettingsSheet = false;
            this.onOpenGuide();
          })
      }
      .width('100%')
      .padding({ left: 20, right: 20, top: 8, bottom: 24 })
    }
    .scrollBar(BarState.Off)
  }

  @Builder
  private readOnlyDetailSheetBuilder() {
    Column({ space: 12 }) {
      if (this.inspectingItem !== undefined) {
        Row() {
          Row({ space: 8 }) {
            Text(this.inspectingItem.badgeText)
              .fontSize(11)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.roleAccent(this.inspectingItem.role))
              .padding({ left: 8, right: 8, top: 4, bottom: 4 })
              .backgroundColor(this.roleSoft(this.inspectingItem.role))
              .borderRadius(8)

            Text(`${this.formatSnapshotTitle(this.selectedDateIso)} · ${this.inspectingItem.title}`)
              .fontSize(15)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.palette().textPrimary)
              .layoutWeight(1)
              .maxLines(2)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
          }
          .layoutWeight(1)

          Button('关闭')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.palette().textSecondary)
            .backgroundColor(this.palette().surfaceMuted)
            .borderRadius(999)
            .height(28)
            .onClick(() => {
              this.showDetailSheet = false;
            })
        }
        .width('100%')

        Column({ space: 6 }) {
          if (this.inspectingItem.subtitle.length > 0) {
            Text(this.inspectingItem.subtitle)
              .fontSize(12)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.roleAccent(this.inspectingItem.role))
          }
          Text(this.inspectingItem.detailText)
            .fontSize(14)
            .fontColor(this.palette().textPrimary)
        }
        .alignItems(HorizontalAlign.Start)
        .width('100%')
        .padding(14)
        .backgroundColor(this.palette().canvas)
        .borderRadius(16)
      }
    }
    .width('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  build() {
    Column() {
      // Sheet anchors
      Row().width(0).height(0)
        .bindSheet($$this.showSettingsSheet, this.settingsSheetBuilder(), {
          detents: [SheetSize.LARGE],
          showClose: false,
          dragBar: true,
          backgroundColor: this.palette().surface
        })

      Row().width(0).height(0)
        .bindSheet($$this.showDetailSheet, this.readOnlyDetailSheetBuilder(), {
          detents: [SheetSize.MEDIUM],
          showClose: false,
          dragBar: true,
          backgroundColor: this.palette().surface,
          onDisappear: () => {
            this.inspectingItem = undefined;
          }
        })

      Scroll() {
        Column({ space: 10 }) {
          // 1. Unified 42vp Header
          Row() {
            Text('轨迹')
              .fontSize(26)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.palette().textPrimary)
            Blank()
            Stack({ alignContent: Alignment.Center }) {
              SymbolGlyph($r('sys.symbol.gearshape'))
                .fontSize(20)
                .fontColor([this.palette().textPrimary])
            }
            .width(38)
            .height(38)
            .borderRadius(19)
            .backgroundColor(this.palette().surface)
            .border({ width: 1, color: this.palette().borderSubtle })
            .onClick(() => {
              this.syncProfileDrafts();
              this.showSettingsSheet = true;
            })
          }
          .width('100%')
          .height(42)
          .alignItems(VerticalAlign.Center)

          // 2. Monthly Summary Strip
          Row() {
            this.summaryMetricColumn(this.getMonthHabitRateText(), '本月习惯', this.palette().habit)
            if (this.snapshot.settings.trainEnabled) {
              this.summaryMetricColumn(this.getMonthWorkoutCountText(), '本月训记', this.palette().workout)
            }
            if (this.snapshot.settings.bodyEnabled) {
              this.summaryMetricColumn(this.getMonthBodyCountText(), '本月体测', this.palette().med)
            }
          }
          .width('100%')
          .padding({ left: 12, right: 12, top: 12, bottom: 12 })
          .backgroundColor(this.palette().surface)
          .borderRadius(20)
          .border({ width: 1, color: this.palette().borderSubtle })

          // 3. Monday-first 7-column Aggregated Calendar Card
          Column({ space: 10 }) {
            // Month navigation
            Row() {
              Row({ space: 6 }) {
                Button('‹')
                  .fontSize(15)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.palette().textSecondary)
                  .backgroundColor(this.palette().surfaceMuted)
                  .width(26)
                  .height(26)
                  .borderRadius(13)
                  .padding(0)
                  .onClick(() => {
                    this.shiftMonth(-1);
                  })

                Text(`${this.currentYear} 年 ${this.currentMonth} 月`)
                  .fontSize(15)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.palette().textPrimary)

                Button('›')
                  .fontSize(15)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.palette().textSecondary)
                  .backgroundColor(this.palette().surfaceMuted)
                  .width(26)
                  .height(26)
                  .borderRadius(13)
                  .padding(0)
                  .onClick(() => {
                    this.shiftMonth(1);
                  })
              }
              .alignItems(VerticalAlign.Center)

              Blank()
            }
            .width('100%')

            // Clickable filter pills
            Row({ space: 6 }) {
              this.filterPillBuilder('ALL', '全部', this.palette().textPrimary)
              this.filterPillBuilder('HABIT', '习惯', this.palette().habit)
              if (this.snapshot.settings.trainEnabled) {
                this.filterPillBuilder('TRAIN', '训记', this.palette().workout)
              }
              if (this.snapshot.settings.bodyEnabled) {
                this.filterPillBuilder('BODY', '身体', this.palette().med)
              }
            }
            .width('100%')

            // Monday-first weekday headers
            Row({ space: 4 }) {
              ForEach(WEEKDAY_HEADERS, (wd: string) => {
                Text(wd)
                  .layoutWeight(1)
                  .textAlign(TextAlign.Center)
                  .fontSize(11)
                  .fontColor(this.palette().textMuted)
              }, (wd: string) => wd)
            }
            .width('100%')

            // 7-column grid rows
            Column({ space: 4 }) {
              ForEach(this.buildCalendarWeeks(), (week: CalendarWeekRow) => {
                Row({ space: 4 }) {
                  ForEach(week.cells, (cell: CalendarDayCell) => {
                    this.calendarCellBuilder(cell)
                  }, (cell: CalendarDayCell) => cell.key)
                }
                .width('100%')
              }, (week: CalendarWeekRow) => week.rowKey)
            }
            .width('100%')
          }
          .width('100%')
          .padding(14)
          .backgroundColor(this.palette().surface)
          .borderRadius(20)
          .border({ width: 1, color: this.palette().borderSubtle })

          // 4. Pure Read-Only Day Snapshot Card (Zero edit/delete buttons)
          this.buildDaySnapshotCard()
        }
        .width('100%')
        .padding({ left: 16, right: 16, top: 8, bottom: 112 })
      }
      .scrollBar(BarState.Off)
      .layoutWeight(1)
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.palette().canvas)
  }

  @Builder
  private buildDaySnapshotCard() {
    Column({ space: 8 }) {
      Text(this.formatSnapshotTitle(this.selectedDateIso))
        .fontSize(15)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.palette().textPrimary)
        .width('100%')

      if (this.buildSelectedDaySnapshotItems().length === 0) {
        Column() {
          Text('这一天还没有留下记录')
            .fontSize(12)
            .fontColor(this.palette().textMuted)
        }
        .width('100%')
        .padding({ top: 18, bottom: 18 })
        .justifyContent(FlexAlign.Center)
        .alignItems(HorizontalAlign.Center)
      } else {
        ForEach(this.buildSelectedDaySnapshotItems(), (item: TrackSnapshotRowItem) => {
          Row({ space: 10 }) {
            Text(item.badgeText)
              .fontSize(10.5)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.roleAccent(item.role))
              .padding({ left: 8, right: 8, top: 6, bottom: 6 })
              .backgroundColor(this.roleSoft(item.role))
              .borderRadius(10)

            Column({ space: 2 }) {
              Text(item.title)
                .fontSize(12.5)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.palette().textPrimary)
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })

              if (item.subtitle.length > 0) {
                Text(item.subtitle)
                  .fontSize(11)
                  .fontColor(this.palette().textSecondary)
                  .maxLines(2)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })
              }
            }
            .alignItems(HorizontalAlign.Start)
            .layoutWeight(1)

            Text('›')
              .fontSize(16)
              .fontColor(this.palette().textMuted)
          }
          .width('100%')
          .padding({ left: 12, right: 12, top: 10, bottom: 10 })
          .backgroundColor(this.palette().canvas)
          .borderRadius(14)
          .alignItems(VerticalAlign.Center)
          .onClick(() => {
            this.inspectingItem = item;
            this.showDetailSheet = true;
          })
        }, (item: TrackSnapshotRowItem) => item.id)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(this.palette().surface)
    .borderRadius(20)
    .border({ width: 1, color: this.palette().borderSubtle })
  }
}
