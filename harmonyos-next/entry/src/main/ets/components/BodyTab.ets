import {
  BodyMetricModel,
  CircumferenceModel,
  LoopLogSnapshot
} from '../model/LoopLogModels';
import { LoopLogStore } from '../data/LoopLogStore';
import { calcBmi, calcLeanMassKg } from '../core/BodyMetricCalculator';
import { WarmPalette, getPalette } from '../theme/WarmSoftTheme';

type BodyChartMetric = 'WEIGHT' | 'BODY_FAT' | 'BMI';

interface ChartPointEntry {
  metric: BodyMetricModel;
  value: number;
  dateLabel: string;
  sourceLabel: string;
}

interface ChartCoord {
  x: number;
  y: number;
}

const SAMPLE_VENDOR_CSV: string = [
  'date,weight_kg,body_fat_pct,source',
  '2026-12-01,72.1,16.7,HUAWEI',
  '2026-12-05,71.8,16.5,XIAOMI',
  '2026-12-09,71.4,16.2,OPPO'
].join('\n');

@Component
export struct BodyTab {
  @Prop @Watch('onPropsChanged') snapshot: LoopLogSnapshot;
  @Prop @Watch('onPropsChanged') isDark: boolean = false;

  @State private selectedMetric: BodyChartMetric = 'WEIGHT';
  @State private selectedPointIndex: number = -1;

  @State private showSyncSheet: boolean = false;
  @State private showManualSheet: boolean = false;
  @State private showCircumferenceSheet: boolean = false;

  // Manual / Edit form state
  @State private editingMetricId: string = '';
  @State private editingDateIso: string = '';
  @State private editingSource: 'MANUAL' | 'HUAWEI_HEALTH' | 'BLE_SCALE' | 'CSV_IMPORT' = 'MANUAL';
  @State private editingTimestampMs: number = 0;
  @State private weightInput: string = '';
  @State private bodyFatInput: string = '';
  @State private manualError: string = '';
  @State private confirmDeleteInSheet: boolean = false;

  // Circumference form state
  @State private waistInput: string = '';
  @State private chestInput: string = '';
  @State private armInput: string = '';
  @State private thighInput: string = '';
  @State private circumferenceError: string = '';

  // Sync sheet state
  @State private isBleScanning: boolean = false;
  @State private bleStatusText: string = '支持标准蓝牙体脂秤（GATT 0x181D / 0x181B）';
  @State private healthKitStatusText: string = '点击检查 HarmonyOS Health Service Kit 授权状态';
  @State private csvInputText: string = '';
  @State private csvImportStatus: string = '';

  private chartSettings: RenderingContextSettings = new RenderingContextSettings(true);
  private chartContext: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.chartSettings);
  private chartWidth: number = 0;
  private chartHeight: number = 142;

  onPropsChanged(): void {
    this.drawChart();
  }

  private palette(): WarmPalette {
    return getPalette(this.isDark);
  }

  private getSortedMetricsAsc(): BodyMetricModel[] {
    const copy: BodyMetricModel[] = this.snapshot.bodyMetrics.slice();
    copy.sort((a: BodyMetricModel, b: BodyMetricModel): number => {
      if (a.timestampMs !== b.timestampMs) {
        return a.timestampMs - b.timestampMs;
      }
      return a.dateIso < b.dateIso ? -1 : (a.dateIso > b.dateIso ? 1 : 0);
    });
    return copy;
  }

  private getSortedMetricsDesc(): BodyMetricModel[] {
    const asc: BodyMetricModel[] = this.getSortedMetricsAsc();
    return asc.reverse();
  }

  private formatOneDecimal(value: number): string {
    if (!Number.isFinite(value)) {
      return '--';
    }
    return (Math.round(value * 10) / 10).toFixed(1);
  }

  private formatSignedDelta(delta: number, suffix: string): string {
    if (!Number.isFinite(delta)) {
      return '';
    }
    const tenths: number = Math.round(delta * 10);
    const arrow: string = tenths < 0 ? '↓' : (tenths > 0 ? '↑' : '→');
    const absStr: string = (Math.abs(tenths) / 10).toFixed(1);
    return `${arrow}${absStr}${suffix}`;
  }

  private formatShortDate(dateIso: string): string {
    const parts: string[] = dateIso.split('-');
    if (parts.length === 3) {
      return `${parts[1]}/${parts[2]}`;
    }
    return dateIso;
  }

  private formatTimestampDate(ms: number): string {
    if (ms <= 0) {
      return '';
    }
    const d: Date = new Date(ms);
    const m: string = String(d.getMonth() + 1).padStart(2, '0');
    const day: string = String(d.getDate()).padStart(2, '0');
    return `${m}/${day}`;
  }

  private sourceDisplayLabel(source: 'MANUAL' | 'HUAWEI_HEALTH' | 'BLE_SCALE' | 'CSV_IMPORT'): string {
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

  private getChartEntries(): ChartPointEntry[] {
    const asc: BodyMetricModel[] = this.getSortedMetricsAsc();
    const heightCm: number = this.snapshot.settings.heightCm;
    const entries: ChartPointEntry[] = [];
    for (let i: number = 0; i < asc.length; i++) {
      const m: BodyMetricModel = asc[i];
      let val: number | undefined = undefined;
      if (this.selectedMetric === 'WEIGHT') {
        val = m.weightKg;
      } else if (this.selectedMetric === 'BODY_FAT') {
        val = m.bodyFatPct;
      } else {
        const bmi: number = calcBmi(m.weightKg, heightCm);
        if (Number.isFinite(bmi) && bmi > 0) {
          val = bmi;
        }
      }
      if (val !== undefined && Number.isFinite(val)) {
        entries.push({
          metric: m,
          value: val,
          dateLabel: this.formatShortDate(m.dateIso),
          sourceLabel: this.sourceDisplayLabel(m.source)
        });
      }
    }
    return entries;
  }

  private resolveSafeIndex(count: number): number {
    if (count <= 0) {
      return 0;
    }
    if (this.selectedPointIndex < 0 || this.selectedPointIndex >= count) {
      return count - 1;
    }
    return this.selectedPointIndex;
  }

  private chartAccentColor(p: WarmPalette): string {
    if (this.selectedMetric === 'BODY_FAT') {
      return p.workout;
    }
    if (this.selectedMetric === 'BMI') {
      return p.med;
    }
    return p.habit;
  }

  private chartMetricLabel(metric: BodyChartMetric): string {
    if (metric === 'BODY_FAT') {
      return '体脂 %';
    }
    if (metric === 'BMI') {
      return 'BMI';
    }
    return '体重 kg';
  }

  private chartMetricUnit(metric: BodyChartMetric): string {
    if (metric === 'BODY_FAT') {
      return '%';
    }
    if (metric === 'BMI') {
      return '';
    }
    return 'kg';
  }

  private hexToRgba(hex: string, alpha: number): string {
    const clean: string = hex.replace('#', '');
    if (clean.length === 6) {
      const r: number = parseInt(clean.substring(0, 2), 16);
      const g: number = parseInt(clean.substring(2, 4), 16);
      const b: number = parseInt(clean.substring(4, 6), 16);
      return `rgba(${r}, ${g}, ${b}, ${alpha})`;
    }
    if (clean.length === 8) {
      const r: number = parseInt(clean.substring(2, 4), 16);
      const g: number = parseInt(clean.substring(4, 6), 16);
      const b: number = parseInt(clean.substring(6, 8), 16);
      return `rgba(${r}, ${g}, ${b}, ${alpha})`;
    }
    return hex;
  }

  private drawChart(): void {
    const ctx: CanvasRenderingContext2D = this.chartContext;
    const w: number = this.chartWidth > 0 ? this.chartWidth : ctx.width;
    const h: number = this.chartHeight > 0 ? this.chartHeight : ctx.height;
    if (w <= 0 || h <= 0) {
      return;
    }
    ctx.clearRect(0, 0, w, h);

    const entries: ChartPointEntry[] = this.getChartEntries();
    if (entries.length < 2) {
      return;
    }

    const p: WarmPalette = this.palette();
    const lineColor: string = this.chartAccentColor(p);
    const safeIdx: number = this.resolveSafeIndex(entries.length);

    let rawMin: number = entries[0].value;
    let rawMax: number = entries[0].value;
    for (let i: number = 1; i < entries.length; i++) {
      if (entries[i].value < rawMin) {
        rawMin = entries[i].value;
      }
      if (entries[i].value > rawMax) {
        rawMax = entries[i].value;
      }
    }
    const padVal: number = Math.max((rawMax - rawMin) * 0.18, 0.4);
    const minVal: number = rawMin - padVal;
    const maxVal: number = rawMax + padVal;
    const span: number = Math.max(maxVal - minVal, 0.1);

    const padLeft: number = 36;
    const padRight: number = 14;
    const padTop: number = 14;
    const padBottom: number = 24;
    const chartW: number = Math.max(w - padLeft - padRight, 1);
    const chartH: number = Math.max(h - padTop - padBottom, 1);
    const baselineY: number = padTop + chartH;

    // Reference grid lines
    const gridYs: number[] = [padTop, padTop + chartH * 0.5, baselineY];
    ctx.strokeStyle = p.borderSubtle;
    ctx.lineWidth = 1;
    for (let i: number = 0; i < gridYs.length; i++) {
      ctx.beginPath();
      ctx.moveTo(padLeft, gridYs[i]);
      ctx.lineTo(w - padRight, gridYs[i]);
      ctx.stroke();
    }

    // Y-axis max/min labels
    ctx.fillStyle = p.textMuted;
    ctx.font = '10vp sans-serif';
    ctx.textAlign = 'left';
    ctx.textBaseline = 'top';
    ctx.fillText(this.formatOneDecimal(maxVal), 0, 4);
    ctx.textBaseline = 'bottom';
    ctx.fillText(this.formatOneDecimal(minVal), 0, baselineY);

    // Coordinates
    const coords: ChartCoord[] = [];
    for (let i: number = 0; i < entries.length; i++) {
      const ratioX: number = i / (entries.length - 1);
      const ratioY: number = Math.min(Math.max((entries[i].value - minVal) / span, 0), 1);
      coords.push({
        x: padLeft + ratioX * chartW,
        y: baselineY - ratioY * chartH
      });
    }

    // Area gradient fill under smooth cubic Bezier curve
    ctx.beginPath();
    ctx.moveTo(coords[0].x, coords[0].y);
    for (let i: number = 0; i < coords.length - 1; i++) {
      const p0: ChartCoord = coords[i];
      const p1: ChartCoord = coords[i + 1];
      const cx: number = (p0.x + p1.x) * 0.5;
      ctx.bezierCurveTo(cx, p0.y, cx, p1.y, p1.x, p1.y);
    }
    ctx.lineTo(coords[coords.length - 1].x, baselineY);
    ctx.lineTo(coords[0].x, baselineY);
    ctx.closePath();

    const grad: CanvasGradient = ctx.createLinearGradient(0, padTop, 0, baselineY);
    grad.addColorStop(0.0, this.hexToRgba(lineColor, 0.28));
    grad.addColorStop(1.0, this.hexToRgba(lineColor, 0.0));
    ctx.fillStyle = grad;
    ctx.fill();

    // Smooth cubic Bezier stroke
    ctx.beginPath();
    ctx.moveTo(coords[0].x, coords[0].y);
    for (let i: number = 0; i < coords.length - 1; i++) {
      const p0: ChartCoord = coords[i];
      const p1: ChartCoord = coords[i + 1];
      const cx: number = (p0.x + p1.x) * 0.5;
      ctx.bezierCurveTo(cx, p0.y, cx, p1.y, p1.x, p1.y);
    }
    ctx.strokeStyle = lineColor;
    ctx.lineWidth = 2.8;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.stroke();

    // Data point markers
    for (let i: number = 0; i < coords.length; i++) {
      const pt: ChartCoord = coords[i];
      if (i === safeIdx) {
        ctx.beginPath();
        ctx.arc(pt.x, pt.y, 9.5, 0, Math.PI * 2);
        ctx.fillStyle = this.hexToRgba(p.workout, 0.20);
        ctx.fill();

        ctx.beginPath();
        ctx.arc(pt.x, pt.y, 5.5, 0, Math.PI * 2);
        ctx.fillStyle = p.surface;
        ctx.fill();

        ctx.beginPath();
        ctx.arc(pt.x, pt.y, 4.0, 0, Math.PI * 2);
        ctx.fillStyle = p.workout;
        ctx.fill();
      } else {
        ctx.beginPath();
        ctx.arc(pt.x, pt.y, 3.8, 0, Math.PI * 2);
        ctx.fillStyle = p.surface;
        ctx.fill();
        ctx.strokeStyle = lineColor;
        ctx.lineWidth = 2.0;
        ctx.stroke();
      }
    }

    // Bottom X-axis date labels
    const labelIndices: number[] = [];
    if (entries.length <= 5) {
      for (let i: number = 0; i < entries.length; i++) {
        labelIndices.push(i);
      }
    } else {
      const candidates: number[] = [
        0,
        Math.floor(entries.length / 3),
        Math.floor((entries.length * 2) / 3),
        entries.length - 1
      ];
      for (let i: number = 0; i < candidates.length; i++) {
        if (labelIndices.indexOf(candidates[i]) === -1) {
          labelIndices.push(candidates[i]);
        }
      }
    }

    ctx.textBaseline = 'bottom';
    for (let i: number = 0; i < labelIndices.length; i++) {
      const idx: number = labelIndices[i];
      const ptX: number = coords[idx].x;
      ctx.fillStyle = idx === safeIdx ? p.textPrimary : p.textMuted;
      ctx.font = idx === safeIdx ? 'bold 10vp sans-serif' : '10vp sans-serif';
      if (i === 0) {
        ctx.textAlign = 'left';
      } else if (i === labelIndices.length - 1) {
        ctx.textAlign = 'right';
      } else {
        ctx.textAlign = 'center';
      }
      ctx.fillText(entries[idx].dateLabel, ptX, h - 2);
    }
  }

  private handleChartTap(tapX: number): void {
    const entries: ChartPointEntry[] = this.getChartEntries();
    if (entries.length < 2) {
      return;
    }
    const w: number = this.chartWidth > 0 ? this.chartWidth : this.chartContext.width;
    if (w <= 0) {
      return;
    }
    const padLeft: number = 36;
    const padRight: number = 14;
    const chartW: number = Math.max(w - padLeft - padRight, 1);
    let bestIdx: number = 0;
    let bestDist: number = Number.MAX_VALUE;
    for (let i: number = 0; i < entries.length; i++) {
      const px: number = padLeft + (i / (entries.length - 1)) * chartW;
      const dist: number = Math.abs(tapX - px);
      if (dist < bestDist) {
        bestDist = dist;
        bestIdx = i;
      }
    }
    this.selectedPointIndex = bestIdx;
    this.drawChart();
  }

  private openCreateMetricSheet(): void {
    const desc: BodyMetricModel[] = this.getSortedMetricsDesc();
    const latest: BodyMetricModel | undefined = desc.length > 0 ? desc[0] : undefined;
    this.editingMetricId = '';
    this.editingDateIso = this.snapshot.todayIso;
    this.editingSource = 'MANUAL';
    this.editingTimestampMs = Date.now();
    this.weightInput = latest !== undefined ? this.formatOneDecimal(latest.weightKg) : '';
    this.bodyFatInput = latest !== undefined && latest.bodyFatPct !== undefined
      ? this.formatOneDecimal(latest.bodyFatPct)
      : '';
    this.manualError = '';
    this.confirmDeleteInSheet = false;
    this.showManualSheet = true;
  }

  private openEditMetricSheet(row: BodyMetricModel): void {
    this.editingMetricId = row.id;
    this.editingDateIso = row.dateIso;
    this.editingSource = row.source;
    this.editingTimestampMs = row.timestampMs;
    this.weightInput = this.formatOneDecimal(row.weightKg);
    this.bodyFatInput = row.bodyFatPct !== undefined ? this.formatOneDecimal(row.bodyFatPct) : '';
    this.manualError = '';
    this.confirmDeleteInSheet = false;
    this.showManualSheet = true;
  }

  private openCircumferenceEditor(): void {
    const c: CircumferenceModel | undefined = this.snapshot.circumference;
    this.waistInput = c !== undefined && c.waistCm !== undefined ? this.formatOneDecimal(c.waistCm) : '';
    this.chestInput = c !== undefined && c.chestCm !== undefined ? this.formatOneDecimal(c.chestCm) : '';
    this.armInput = c !== undefined && c.armCm !== undefined ? this.formatOneDecimal(c.armCm) : '';
    this.thighInput = c !== undefined && c.thighCm !== undefined ? this.formatOneDecimal(c.thighCm) : '';
    this.circumferenceError = '';
    this.showCircumferenceSheet = true;
  }

  private async submitManualMetric(): Promise<void> {
    const weight: number = Number(this.weightInput.trim());
    if (!Number.isFinite(weight) || weight <= 0 || weight > 400) {
      this.manualError = '请输入有效体重（0 ~ 400 kg）';
      return;
    }

    const fatTrimmed: string = this.bodyFatInput.trim();
    let parsedFat: number | undefined = undefined;
    if (fatTrimmed.length > 0) {
      const fatVal: number = Number(fatTrimmed);
      if (!Number.isFinite(fatVal) || fatVal < 1 || fatVal > 75) {
        this.manualError = '体脂率需在 1.0% ~ 75.0% 之间';
        return;
      }
      parsedFat = fatVal;
    }

    const isEdit: boolean = this.editingMetricId.length > 0;
    const metric: BodyMetricModel = {
      id: isEdit ? this.editingMetricId : `body_${Date.now()}_${Math.floor(Math.random() * 1000)}`,
      dateIso: isEdit ? this.editingDateIso : this.snapshot.todayIso,
      weightKg: weight,
      bodyFatPct: parsedFat,
      source: isEdit ? this.editingSource : 'MANUAL',
      timestampMs: isEdit ? this.editingTimestampMs : Date.now()
    };

    await LoopLogStore.getInstance().saveBodyMetric(metric);
    this.showManualSheet = false;
    this.selectedPointIndex = -1;
    this.drawChart();
  }

  private parseOptionalCm(raw: string): number | undefined {
    const trimmed: string = raw.trim();
    if (trimmed.length === 0) {
      return undefined;
    }
    const v: number = Number(trimmed);
    if (!Number.isFinite(v) || v < 5 || v > 300) {
      return NaN;
    }
    return v;
  }

  private async submitCircumference(): Promise<void> {
    const waist: number | undefined = this.parseOptionalCm(this.waistInput);
    const chest: number | undefined = this.parseOptionalCm(this.chestInput);
    const arm: number | undefined = this.parseOptionalCm(this.armInput);
    const thigh: number | undefined = this.parseOptionalCm(this.thighInput);

    if (
      (waist !== undefined && Number.isNaN(waist)) ||
      (chest !== undefined && Number.isNaN(chest)) ||
      (arm !== undefined && Number.isNaN(arm)) ||
      (thigh !== undefined && Number.isNaN(thigh))
    ) {
      this.circumferenceError = '请输入有效的围度数值（5 ~ 300 cm）';
      return;
    }

    if (waist === undefined && chest === undefined && arm === undefined && thigh === undefined) {
      this.circumferenceError = '请至少填写一项围度数据';
      return;
    }

    const model: CircumferenceModel = {
      waistCm: waist,
      chestCm: chest,
      armCm: arm,
      thighCm: thigh,
      updatedAtMs: Date.now()
    };
    await LoopLogStore.getInstance().saveCircumference(model);
    this.showCircumferenceSheet = false;
  }

  private async submitCsvImport(): Promise<void> {
    const text: string = this.csvInputText.trim();
    if (text.length === 0) {
      this.csvImportStatus = '请先粘贴华为、小米或 OPPO 导出的 CSV 内容';
      return;
    }
    const importedCount: number = await LoopLogStore.getInstance().importBodyCsv(text);
    if (importedCount > 0) {
      this.csvImportStatus = `成功导入 ${importedCount} 条体测记录`;
      this.csvInputText = '';
      this.selectedPointIndex = -1;
      this.drawChart();
    } else {
      this.csvImportStatus = '未识别到有效记录，请检查 CSV 列是否包含日期与体重';
    }
  }

  @Builder
  private kpiTileBuilder(label: string, value: string, unit: string, sub: string, subColor: string) {
    Column({ space: 3 }) {
      Text(label)
        .fontSize(11)
        .fontColor(this.palette().textSecondary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })

      Row({ space: 2 }) {
        Text(value)
          .fontSize(22)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textPrimary)
          .maxLines(1)
        Text(unit)
          .fontSize(11)
          .fontColor(this.palette().textSecondary)
          .margin({ bottom: 2 })
      }
      .alignItems(VerticalAlign.Bottom)

      Text(sub)
        .fontSize(10.5)
        .fontWeight(FontWeight.Bold)
        .fontColor(subColor)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
    }
    .alignItems(HorizontalAlign.Start)
    .layoutWeight(1)
    .padding({ left: 12, right: 12, top: 12, bottom: 12 })
    .backgroundColor(this.palette().surface)
    .borderRadius(18)
    .border({ width: 1, color: this.palette().borderSubtle })
  }

  @Builder
  private historySwipeBuilder(row: BodyMetricModel) {
    Row({ space: 6 }) {
      Button('编辑')
        .fontSize(12)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.palette().onAccent)
        .backgroundColor(this.palette().habit)
        .borderRadius(10)
        .height(38)
        .onClick(() => {
          this.openEditMetricSheet(row);
        })

      Button('删除')
        .fontSize(12)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.palette().onAccent)
        .backgroundColor(this.palette().danger)
        .borderRadius(10)
        .height(38)
        .onClick(async () => {
          await LoopLogStore.getInstance().deleteBodyMetric(row.id);
          this.selectedPointIndex = -1;
          this.drawChart();
        })
    }
    .padding({ left: 8, right: 4 })
    .alignItems(VerticalAlign.Center)
  }

  @Builder
  private circumferenceCellBuilder(label: string, valueCm?: number) {
    Row() {
      Text(label)
        .fontSize(12)
        .fontColor(this.palette().textSecondary)
      Blank()
      Row({ space: 2 }) {
        Text(valueCm !== undefined ? this.formatOneDecimal(valueCm) : '--')
          .fontSize(15)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textPrimary)
        Text('cm')
          .fontSize(11)
          .fontColor(this.palette().textMuted)
      }
      .alignItems(VerticalAlign.Bottom)
    }
    .layoutWeight(1)
    .padding({ left: 12, right: 12, top: 10, bottom: 10 })
    .backgroundColor(this.palette().canvas)
    .borderRadius(14)
  }

  @Builder
  private manualSheetBuilder() {
    Column({ space: 12 }) {
      Row() {
        Text(this.editingMetricId.length > 0
          ? `编辑 · ${this.formatShortDate(this.editingDateIso)} 体测`
          : '记录体测数据')
          .fontSize(18)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textPrimary)
        Blank()
        Button('取消')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textSecondary)
          .backgroundColor(this.palette().surfaceMuted)
          .borderRadius(999)
          .height(30)
          .onClick(() => {
            this.showManualSheet = false;
          })
      }
      .width('100%')

      Row({ space: 10 }) {
        Column({ space: 6 }) {
          Text('体重 (kg)')
            .fontSize(12)
            .fontWeight(FontWeight.Medium)
            .fontColor(this.palette().textSecondary)
          TextInput({ text: this.weightInput, placeholder: '例如 71.4' })
            .type(InputType.NUMBER_DECIMAL)
            .backgroundColor(this.palette().canvas)
            .fontColor(this.palette().textPrimary)
            .borderRadius(14)
            .height(44)
            .onChange((val: string) => {
              this.weightInput = val;
              this.manualError = '';
            })
        }
        .alignItems(HorizontalAlign.Start)
        .layoutWeight(1)

        Column({ space: 6 }) {
          Text('体脂率 (%) 选填')
            .fontSize(12)
            .fontWeight(FontWeight.Medium)
            .fontColor(this.palette().textSecondary)
          TextInput({ text: this.bodyFatInput, placeholder: '例如 16.2' })
            .type(InputType.NUMBER_DECIMAL)
            .backgroundColor(this.palette().canvas)
            .fontColor(this.palette().textPrimary)
            .borderRadius(14)
            .height(44)
            .onChange((val: string) => {
              this.bodyFatInput = val;
              this.manualError = '';
            })
        }
        .alignItems(HorizontalAlign.Start)
        .layoutWeight(1)
      }
      .width('100%')

      if (this.manualError.length > 0) {
        Text(this.manualError)
          .fontSize(12)
          .fontColor(this.palette().danger)
          .width('100%')
      }

      Button(this.editingMetricId.length > 0 ? '保存修改' : '保存')
        .width('100%')
        .height(44)
        .fontSize(14)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.palette().onAccent)
        .backgroundColor(this.palette().habit)
        .borderRadius(999)
        .onClick(async () => {
          await this.submitManualMetric();
        })

      if (this.editingMetricId.length > 0) {
        Button(this.confirmDeleteInSheet ? '再次点击确认删除此记录' : '删除此记录')
          .width('100%')
          .height(38)
          .fontSize(13)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().danger)
          .backgroundColor(this.confirmDeleteInSheet ? this.palette().dangerSoft : this.palette().surface)
          .borderRadius(999)
          .onClick(async () => {
            if (!this.confirmDeleteInSheet) {
              this.confirmDeleteInSheet = true;
              return;
            }
            await LoopLogStore.getInstance().deleteBodyMetric(this.editingMetricId);
            this.showManualSheet = false;
            this.selectedPointIndex = -1;
            this.drawChart();
          })
      }
    }
    .width('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  @Builder
  private circumferenceSheetBuilder() {
    Column({ space: 12 }) {
      Row() {
        Text('记录身体围度 (cm)')
          .fontSize(18)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textPrimary)
        Blank()
        Button('取消')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textSecondary)
          .backgroundColor(this.palette().surfaceMuted)
          .borderRadius(999)
          .height(30)
          .onClick(() => {
            this.showCircumferenceSheet = false;
          })
      }
      .width('100%')

      Row({ space: 10 }) {
        Column({ space: 6 }) {
          Text('腰围 (cm)')
            .fontSize(12)
            .fontColor(this.palette().textSecondary)
          TextInput({ text: this.waistInput, placeholder: '78.5' })
            .type(InputType.NUMBER_DECIMAL)
            .backgroundColor(this.palette().canvas)
            .fontColor(this.palette().textPrimary)
            .borderRadius(14)
            .height(42)
            .onChange((v: string) => {
              this.waistInput = v;
              this.circumferenceError = '';
            })
        }
        .alignItems(HorizontalAlign.Start)
        .layoutWeight(1)

        Column({ space: 6 }) {
          Text('胸围 (cm)')
            .fontSize(12)
            .fontColor(this.palette().textSecondary)
          TextInput({ text: this.chestInput, placeholder: '99.0' })
            .type(InputType.NUMBER_DECIMAL)
            .backgroundColor(this.palette().canvas)
            .fontColor(this.palette().textPrimary)
            .borderRadius(14)
            .height(42)
            .onChange((v: string) => {
              this.chestInput = v;
              this.circumferenceError = '';
            })
        }
        .alignItems(HorizontalAlign.Start)
        .layoutWeight(1)
      }
      .width('100%')

      Row({ space: 10 }) {
        Column({ space: 6 }) {
          Text('臂围 (cm)')
            .fontSize(12)
            .fontColor(this.palette().textSecondary)
          TextInput({ text: this.armInput, placeholder: '36.2' })
            .type(InputType.NUMBER_DECIMAL)
            .backgroundColor(this.palette().canvas)
            .fontColor(this.palette().textPrimary)
            .borderRadius(14)
            .height(42)
            .onChange((v: string) => {
              this.armInput = v;
              this.circumferenceError = '';
            })
        }
        .alignItems(HorizontalAlign.Start)
        .layoutWeight(1)

        Column({ space: 6 }) {
          Text('大腿围 (cm)')
            .fontSize(12)
            .fontColor(this.palette().textSecondary)
          TextInput({ text: this.thighInput, placeholder: '56.5' })
            .type(InputType.NUMBER_DECIMAL)
            .backgroundColor(this.palette().canvas)
            .fontColor(this.palette().textPrimary)
            .borderRadius(14)
            .height(42)
            .onChange((v: string) => {
              this.thighInput = v;
              this.circumferenceError = '';
            })
        }
        .alignItems(HorizontalAlign.Start)
        .layoutWeight(1)
      }
      .width('100%')

      if (this.circumferenceError.length > 0) {
        Text(this.circumferenceError)
          .fontSize(12)
          .fontColor(this.palette().danger)
          .width('100%')
      }

      Button('保存围度')
        .width('100%')
        .height(44)
        .fontSize(14)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.palette().onAccent)
        .backgroundColor(this.palette().habit)
        .borderRadius(999)
        .onClick(async () => {
          await this.submitCircumference();
        })
    }
    .width('100%')
    .padding({ left: 20, right: 20, top: 8, bottom: 24 })
  }

  @Builder
  private syncSheetBuilder() {
    Scroll() {
      Column({ space: 12 }) {
        Row() {
          Text('同步与导入')
            .fontSize(18)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.palette().textPrimary)
          Blank()
          Button('关闭')
            .fontSize(12)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.palette().textSecondary)
            .backgroundColor(this.palette().surfaceMuted)
            .borderRadius(999)
            .height(30)
            .onClick(() => {
              this.isBleScanning = false;
              this.showSyncSheet = false;
            })
        }
        .width('100%')

        // 1. HarmonyOS Health Service Kit
        Column({ space: 8 }) {
          Button('💚 HarmonyOS Health Service Kit')
            .width('100%')
            .height(42)
            .fontSize(13)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.palette().onAccent)
            .backgroundColor(this.palette().habit)
            .borderRadius(999)
            .onClick(() => {
              this.healthKitStatusText = 'Health Service Kit 已就绪：请在 AGC 开通运动健康体重/体脂读取权限并在设置中授权同步';
            })

          Text(this.healthKitStatusText)
            .fontSize(11.5)
            .fontColor(this.palette().textSecondary)
            .width('100%')
        }
        .width('100%')
        .padding(12)
        .backgroundColor(this.palette().habitSoft)
        .borderRadius(16)

        // 2. BLE Scale direct connect
        Column({ space: 8 }) {
          Button(this.isBleScanning ? '取消蓝牙体脂秤扫描' : '📡 蓝牙体脂秤直连（BLE）')
            .width('100%')
            .height(42)
            .fontSize(13)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.isBleScanning ? this.palette().workout : this.palette().onAccent)
            .backgroundColor(this.isBleScanning ? this.palette().surface : this.palette().workout)
            .borderRadius(999)
            .border({ width: 1, color: this.palette().workout })
            .onClick(() => {
              this.isBleScanning = !this.isBleScanning;
              this.bleStatusText = this.isBleScanning
                ? '正在扫描附近 BLE 体脂秤广播（请赤脚上秤唤醒设备）…'
                : '已停止扫描 · 请确保系统蓝牙已开启并授予周边设备权限';
            })

          Text(this.bleStatusText)
            .fontSize(11.5)
            .fontColor(this.isBleScanning ? this.palette().workout : this.palette().textSecondary)
            .width('100%')
        }
        .width('100%')
        .padding(12)
        .backgroundColor(this.palette().workoutSoft)
        .borderRadius(16)

        // 3. Huawei / Xiaomi / OPPO CSV paste & import
        Column({ space: 8 }) {
          Row() {
            Text('📦 华为 / 小米 / OPPO CSV 导入')
              .fontSize(13)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.palette().textPrimary)
            Blank()
            Button('填入示例')
              .fontSize(11)
              .fontColor(this.palette().textSecondary)
              .backgroundColor(this.palette().surface)
              .borderRadius(999)
              .height(26)
              .onClick(() => {
                this.csvInputText = SAMPLE_VENDOR_CSV;
                this.csvImportStatus = '';
              })
          }
          .width('100%')

          TextArea({
            text: this.csvInputText,
            placeholder: '粘贴导出 CSV 文本（如 date,weight_kg,body_fat_pct）'
          })
            .height(92)
            .fontSize(12)
            .backgroundColor(this.palette().surface)
            .fontColor(this.palette().textPrimary)
            .borderRadius(12)
            .onChange((val: string) => {
              this.csvInputText = val;
              this.csvImportStatus = '';
            })

          Button('解析并导入 CSV')
            .width('100%')
            .height(40)
            .fontSize(13)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.palette().onAccent)
            .backgroundColor(this.palette().med)
            .borderRadius(999)
            .onClick(async () => {
              await this.submitCsvImport();
            })

          if (this.csvImportStatus.length > 0) {
            Text(this.csvImportStatus)
              .fontSize(11.5)
              .fontColor(this.palette().textPrimary)
              .width('100%')
          }
        }
        .width('100%')
        .padding(12)
        .backgroundColor(this.palette().surfaceMuted)
        .borderRadius(16)
      }
      .width('100%')
      .padding({ left: 20, right: 20, top: 8, bottom: 24 })
    }
    .scrollBar(BarState.Off)
  }

  build() {
    Column() {
      // Sheet anchors
      Row().width(0).height(0)
        .bindSheet($$this.showManualSheet, this.manualSheetBuilder(), {
          detents: [SheetSize.MEDIUM, SheetSize.LARGE],
          showClose: false,
          dragBar: true,
          backgroundColor: this.palette().surface,
          onDisappear: () => {
            this.editingMetricId = '';
            this.confirmDeleteInSheet = false;
          }
        })
      Row().width(0).height(0)
        .bindSheet($$this.showCircumferenceSheet, this.circumferenceSheetBuilder(), {
          detents: [SheetSize.MEDIUM, SheetSize.LARGE],
          showClose: false,
          dragBar: true,
          backgroundColor: this.palette().surface
        })
      Row().width(0).height(0)
        .bindSheet($$this.showSyncSheet, this.syncSheetBuilder(), {
          detents: [SheetSize.LARGE],
          showClose: false,
          dragBar: true,
          backgroundColor: this.palette().surface,
          onDisappear: () => {
            this.isBleScanning = false;
          }
        })

      Scroll() {
        Column({ space: 10 }) {
          // 1. Unified 42vp Header
          Row() {
            Text('身体')
              .fontSize(26)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.palette().textPrimary)
            Blank()
            Row({ space: 8 }) {
              Button('↻ 同步')
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.palette().textPrimary)
                .backgroundColor(this.palette().surfaceMuted)
                .borderRadius(999)
                .height(32)
                .padding({ left: 13, right: 13 })
                .onClick(() => {
                  this.csvImportStatus = '';
                  this.showSyncSheet = true;
                })

              Button('+ 记录')
                .fontSize(12)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.palette().onAccent)
                .backgroundColor(this.palette().habit)
                .borderRadius(999)
                .height(32)
                .padding({ left: 13, right: 13 })
                .onClick(() => {
                  this.openCreateMetricSheet();
                })
            }
          }
          .width('100%')
          .height(42)
          .alignItems(VerticalAlign.Center)

          // 2. Dynamic 3 KPI Cards (Weight + BMI, Body Fat, Lean Mass + Target Delta)
          this.buildKpiRow()

          // 3. Interactive Smooth Cubic Bezier Line Chart Card
          this.buildChartCard()

          // 4. Historical Body Metric List with SwipeAction
          this.buildHistoryCard()

          // 5. 2x2 Circumference Card
          this.buildCircumferenceCard()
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
  private buildKpiRow() {
    Row({ space: 8 }) {
      this.kpiTileBuilder(
        '体重',
        this.getLatestWeightText(),
        'kg',
        this.getWeightSubtitle(),
        this.palette().habit
      )
      this.kpiTileBuilder(
        '体脂率',
        this.getLatestBodyFatText(),
        '%',
        this.getBodyFatSubtitle(),
        this.palette().workout
      )
      this.kpiTileBuilder(
        '瘦体重',
        this.getLatestLeanMassText(),
        'kg',
        this.getLeanMassSubtitle(),
        this.palette().med
      )
    }
    .width('100%')
  }

  private getLatestMetric(): BodyMetricModel | undefined {
    const desc: BodyMetricModel[] = this.getSortedMetricsDesc();
    return desc.length > 0 ? desc[0] : undefined;
  }

  private getLatestWeightText(): string {
    const latest: BodyMetricModel | undefined = this.getLatestMetric();
    return latest !== undefined ? this.formatOneDecimal(latest.weightKg) : '--';
  }

  private getWeightSubtitle(): string {
    const desc: BodyMetricModel[] = this.getSortedMetricsDesc();
    if (desc.length === 0) {
      return '待记录';
    }
    const latest: BodyMetricModel = desc[0];
    const parts: string[] = [];
    const bmi: number = calcBmi(latest.weightKg, this.snapshot.settings.heightCm);
    if (Number.isFinite(bmi) && bmi > 0) {
      parts.push(`BMI ${this.formatOneDecimal(bmi)}`);
    }
    if (desc.length >= 2) {
      parts.push(this.formatSignedDelta(latest.weightKg - desc[1].weightKg, ''));
    }
    return parts.length > 0 ? parts.join(' · ') : '待记录';
  }

  private getLatestBodyFatText(): string {
    const desc: BodyMetricModel[] = this.getSortedMetricsDesc();
    for (let i: number = 0; i < desc.length; i++) {
      const fat: number | undefined = desc[i].bodyFatPct;
      if (fat !== undefined) {
        return this.formatOneDecimal(fat);
      }
    }
    return '--';
  }

  private getBodyFatSubtitle(): string {
    const desc: BodyMetricModel[] = this.getSortedMetricsDesc();
    let firstFat: number | undefined = undefined;
    let firstSource: string = '';
    let secondFat: number | undefined = undefined;
    for (let i: number = 0; i < desc.length; i++) {
      const fat: number | undefined = desc[i].bodyFatPct;
      if (fat !== undefined) {
        if (firstFat === undefined) {
          firstFat = fat;
          firstSource = this.sourceDisplayLabel(desc[i].source);
        } else if (secondFat === undefined) {
          secondFat = fat;
          break;
        }
      }
    }
    if (firstFat === undefined) {
      return '待记录';
    }
    const parts: string[] = [];
    if (secondFat !== undefined) {
      parts.push(this.formatSignedDelta(firstFat - secondFat, '%'));
    }
    if (firstSource.length > 0) {
      parts.push(firstSource);
    }
    return parts.length > 0 ? parts.join(' · ') : '待记录';
  }

  private getLatestLeanMassText(): string {
    const desc: BodyMetricModel[] = this.getSortedMetricsDesc();
    for (let i: number = 0; i < desc.length; i++) {
      const lean: number | undefined = calcLeanMassKg(desc[i].weightKg, desc[i].bodyFatPct);
      if (lean !== undefined && Number.isFinite(lean)) {
        return this.formatOneDecimal(lean);
      }
    }
    return '--';
  }

  private getLeanMassSubtitle(): string {
    const latest: BodyMetricModel | undefined = this.getLatestMetric();
    if (latest === undefined) {
      return '待记录';
    }
    const target: number = this.snapshot.settings.targetWeightKg;
    if (!Number.isFinite(target) || target <= 0) {
      return '待设目标';
    }
    const diff: number = latest.weightKg - target;
    if (diff > 0.05) {
      return `距目标 ${this.formatOneDecimal(diff)} kg`;
    }
    return '已达目标';
  }

  @Builder
  private metricTogglePill(metric: BodyChartMetric) {
    Text(this.chartMetricLabel(metric))
      .fontSize(11)
      .fontWeight(FontWeight.Bold)
      .fontColor(this.selectedMetric === metric ? this.palette().onAccent : this.palette().textSecondary)
      .padding({ left: 10, right: 10, top: 5, bottom: 5 })
      .backgroundColor(this.selectedMetric === metric ? this.chartAccentColor(this.palette()) : Color.Transparent)
      .borderRadius(999)
      .onClick(() => {
        this.selectedMetric = metric;
        this.selectedPointIndex = -1;
        this.drawChart();
      })
  }

  @Builder
  private buildChartCard() {
    Column({ space: 10 }) {
      Row() {
        Row({ space: 2 }) {
          this.metricTogglePill('WEIGHT')
          this.metricTogglePill('BODY_FAT')
          this.metricTogglePill('BMI')
        }
        .padding(3)
        .backgroundColor(this.palette().surfaceMuted)
        .borderRadius(999)

        Blank()

        if (this.getChartEntries().length > 0) {
          Text(this.getSelectedPointSummary())
            .fontSize(11)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.palette().textPrimary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .margin({ left: 8 })
        }
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      if (this.getChartEntries().length < 2) {
        Column() {
          Text('记录 2 条以上数据后展示趋势曲线')
            .fontSize(12)
            .fontColor(this.palette().textMuted)
        }
        .width('100%')
        .height(128)
        .justifyContent(FlexAlign.Center)
        .alignItems(HorizontalAlign.Center)
        .backgroundColor(this.palette().canvas)
        .borderRadius(14)
      } else {
        Canvas(this.chartContext)
          .width('100%')
          .height(142)
          .onReady(() => {
            this.chartWidth = this.chartContext.width;
            this.chartHeight = this.chartContext.height;
            this.drawChart();
          })
          .onAreaChange((_oldVal: Area, newVal: Area) => {
            const w: number = Number(newVal.width);
            const h: number = Number(newVal.height);
            if (w > 0 && h > 0) {
              this.chartWidth = w;
              this.chartHeight = h;
              this.drawChart();
            }
          })
          .onClick((event: ClickEvent) => {
            this.handleChartTap(event.x);
          })
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(this.palette().surface)
    .borderRadius(20)
    .border({ width: 1, color: this.palette().borderSubtle })
  }

  private getSelectedPointSummary(): string {
    const entries: ChartPointEntry[] = this.getChartEntries();
    if (entries.length === 0) {
      return '';
    }
    const idx: number = this.resolveSafeIndex(entries.length);
    const entry: ChartPointEntry = entries[idx];
    const unit: string = this.chartMetricUnit(this.selectedMetric);
    const unitPart: string = unit.length > 0 ? ` ${unit}` : '';
    return `${entry.dateLabel} · ${this.formatOneDecimal(entry.value)}${unitPart} · ${entry.sourceLabel}`;
  }

  @Builder
  private buildHistoryCard() {
    Column({ space: 8 }) {
      Row() {
        Text('历史体测明细')
          .fontSize(15)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textPrimary)
        Blank()
        if (this.snapshot.bodyMetrics.length > 0) {
          Text('左滑编辑 / 删除')
            .fontSize(11)
            .fontColor(this.palette().textMuted)
        }
      }
      .width('100%')

      if (this.snapshot.bodyMetrics.length === 0) {
        Text('暂无体测记录，可点击右上角「+ 记录」或「↻ 同步」')
          .fontSize(12)
          .fontColor(this.palette().textMuted)
          .textAlign(TextAlign.Center)
          .width('100%')
          .padding({ top: 14, bottom: 14 })
      } else {
        List({ space: 0 }) {
          ForEach(this.getSortedMetricsDesc(), (row: BodyMetricModel) => {
            ListItem() {
              Row() {
                Text(this.formatShortDate(row.dateIso))
                  .fontSize(13)
                  .fontColor(this.palette().textSecondary)

                Blank()

                Text(row.bodyFatPct !== undefined
                  ? `${this.formatOneDecimal(row.weightKg)} kg · ${this.formatOneDecimal(row.bodyFatPct)}%`
                  : `${this.formatOneDecimal(row.weightKg)} kg`)
                  .fontSize(14)
                  .fontWeight(FontWeight.Bold)
                  .fontColor(this.palette().textPrimary)

                Blank()

                Text(this.sourceDisplayLabel(row.source))
                  .fontSize(11)
                  .fontColor(this.palette().textSecondary)
                  .padding({ left: 8, right: 8, top: 3, bottom: 3 })
                  .backgroundColor(this.palette().surfaceMuted)
                  .borderRadius(999)
              }
              .width('100%')
              .height(48)
              .backgroundColor(this.palette().surface)
              .alignItems(VerticalAlign.Center)
              .onClick(() => {
                this.openEditMetricSheet(row);
              })
            }
            .swipeAction({
              end: {
                builder: () => {
                  this.historySwipeBuilder(row);
                }
              }
            })
          }, (row: BodyMetricModel) => `${row.id}_${row.weightKg}_${row.bodyFatPct ?? 'x'}_${row.timestampMs}`)
        }
        .width('100%')
        .height(this.snapshot.bodyMetrics.length * 48 + Math.max(0, this.snapshot.bodyMetrics.length - 1))
        .divider({ strokeWidth: 1, color: this.palette().borderSubtle })
        .scrollBar(BarState.Off)
        .enableScrollInteraction(false)
      }
    }
    .width('100%')
    .padding(14)
    .backgroundColor(this.palette().surface)
    .borderRadius(20)
    .border({ width: 1, color: this.palette().borderSubtle })
  }

  @Builder
  private buildCircumferenceCard() {
    Column({ space: 10 }) {
      Row() {
        Row({ space: 8 }) {
          Text('身体围度')
            .fontSize(15)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.palette().textPrimary)
          if (this.snapshot.circumference !== undefined && this.snapshot.circumference.updatedAtMs > 0) {
            Text(this.formatTimestampDate(this.snapshot.circumference.updatedAtMs))
              .fontSize(11)
              .fontColor(this.palette().textMuted)
          }
        }
        .alignItems(VerticalAlign.Center)

        Blank()

        Button(this.snapshot.circumference !== undefined ? '更新围度' : '+ 记围度')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.palette().textPrimary)
          .backgroundColor(this.palette().surfaceMuted)
          .borderRadius(999)
          .height(28)
          .padding({ left: 11, right: 11 })
          .onClick(() => {
            this.openCircumferenceEditor();
          })
      }
      .width('100%')

      Row({ space: 8 }) {
        this.circumferenceCellBuilder('腰围', this.snapshot.circumference?.waistCm)
        this.circumferenceCellBuilder('胸围', this.snapshot.circumference?.chestCm)
      }
      .width('100%')

      Row({ space: 8 }) {
        this.circumferenceCellBuilder('臂围', this.snapshot.circumference?.armCm)
        this.circumferenceCellBuilder('大腿围', this.snapshot.circumference?.thighCm)
      }
      .width('100%')
    }
    .width('100%')
    .padding(14)
    .backgroundColor(this.palette().surface)
    .borderRadius(20)
    .border({ width: 1, color: this.palette().borderSubtle })
  }
}
