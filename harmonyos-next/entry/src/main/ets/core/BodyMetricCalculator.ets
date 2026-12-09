import type { BodyMetricModel } from '../model/LoopLogModels';
import { localDateIso } from './TrackAggregator';

interface CsvColumns {
  date: number;
  weight: number;
  fat: number;
  id: number;
  unit: number;
  weightFactor: number;
}

interface WeightUnit {
  suffixes: string[];
  factor: number;
}

const WEIGHT_HEADERS: string[] = ['weight', 'bodyweight', '体重', '體重', '体质量', '體質量', '身体重量'];
const FAT_HEADERS: string[] = ['bodyfat', 'bodyfatpct', 'bodyfatrate', 'bodyfatpercentage', 'fatrate', 'fatpercentage',
  '体脂', '體脂', '体脂率', '體脂率'];
const DATE_HEADERS: string[] = ['timestamp', 'timestampms', 'datetime', 'date', 'dateiso', 'time', 'recordedat',
  'measurementtime', 'recordtime', 'starttime', '时间', '時間', '日期', '记录时间', '测量时间', '称重时间'];
const ID_HEADERS: string[] = ['externalid', 'recordid', 'dataid', 'id', '记录id', '记录编号'];
const UNIT_HEADERS: string[] = ['weightunit', 'bodyweightunit', 'unit', '体重单位', '體重單位', '单位', '單位'];
const WEIGHT_UNITS: WeightUnit[] = [
  { suffixes: ['kilograms', 'kilogram', '公斤', '千克', 'kg'], factor: 1 },
  { suffixes: ['pounds', 'pound', 'lbs', 'lb', '磅'], factor: 0.45359237 },
  { suffixes: ['catty', 'jin', '市斤', '斤'], factor: 0.5 },
];
const NUMBER_WITH_UNIT: RegExp = /^([+-]?(?:[0-9]+(?:[.,][0-9]+)?|[.,][0-9]+))\s*(.*)$/;
const DATE_PATTERN: RegExp = /^(\d{4})-(\d{1,2})-(\d{1,2})(?:[ T](\d{1,2}):(\d{1,2})(?::(\d{1,2})(?:\.(\d{1,9}))?)?\s*(Z|[+-]\d{2}:?\d{2})?)?$/i;
const CSV_ID_PREFIX: string = 'csv:external:';
const CSV_TIME_PREFIX: string = 'csv:time:';

export class BodyMetricCalculator {
  static calculateBmi(weightKg?: number | null, heightCm?: number | null): number | undefined {
    if (weightKg === undefined || weightKg === null || !Number.isFinite(weightKg) || weightKg <= 0 ||
      heightCm === undefined || heightCm === null || !Number.isFinite(heightCm) || heightCm <= 0) {
      return undefined;
    }
    const heightMeters: number = heightCm / 100;
    const bmi: number = weightKg / (heightMeters * heightMeters);
    return Number.isFinite(bmi) && bmi > 0 ? bmi : undefined;
  }

  static calculateLeanMassKg(weightKg?: number | null, bodyFatPct?: number | null): number | undefined {
    if (weightKg === undefined || weightKg === null || !Number.isFinite(weightKg) || weightKg <= 0 ||
      bodyFatPct === undefined || bodyFatPct === null || !Number.isFinite(bodyFatPct) || bodyFatPct < 0 ||
      bodyFatPct > 100) {
      return undefined;
    }
    return weightKg * (1 - bodyFatPct / 100);
  }

  static recommendedDailyWaterMl(weightKg?: number | null): number {
    const steps: number = (weightKg ?? 0) * 33 / 50;
    if (!Number.isFinite(steps) || steps < 0.5 || steps > Math.floor(2147483647 / 50)) {
      return 2000;
    }
    return Math.round(steps) * 50;
  }

  static parseCsv(csvText: string): BodyMetricModel[] {
    for (const separator of [',', ';', '\t']) {
      const rows: string[][] = splitRows(csvText, separator);
      for (let index: number = 0; index < rows.length; index++) {
        const columns: CsvColumns | undefined = findColumns(rows[index]);
        if (columns === undefined) {
          continue;
        }
        const records: BodyMetricModel[] = [];
        for (let rowIndex: number = index + 1; rowIndex < rows.length; rowIndex++) {
          const record: BodyMetricModel | undefined = parseRow(rows[rowIndex], columns);
          if (record !== undefined) {
            records.push(record);
          }
        }
        return records;
      }
    }
    return [];
  }

  static deduplicateRecords(existing: BodyMetricModel[], incoming: BodyMetricModel[]): BodyMetricModel[] {
    const knownIds: Set<string> = new Set<string>();
    const minutesWithMissingId: Map<string, boolean> = new Map<string, boolean>();
    const register = (record: BodyMetricModel, alreadyStored: boolean): boolean => {
      const minute: string = record.source + ':' + Math.floor(record.timestampMs / 60000);
      const hasId: boolean = record.source === 'CSV_IMPORT' ?
        !record.id.startsWith(CSV_TIME_PREFIX) && record.id.trim().length > 0 : record.id.trim().length > 0;
      const id: string = record.source + ':' + record.id;
      const missingIdInMinute: boolean | undefined = minutesWithMissingId.get(minute);
      const duplicate: boolean = hasId ? knownIds.has(id) || missingIdInMinute === true : missingIdInMinute !== undefined;
      if (duplicate && !alreadyStored) {
        return false;
      }
      minutesWithMissingId.set(minute, !hasId || missingIdInMinute === true);
      if (hasId) {
        knownIds.add(id);
      }
      return true;
    };
    for (const record of existing) {
      register(record, true);
    }
    return incoming.filter((record: BodyMetricModel): boolean => register(record, false));
  }
}

export function calcBmi(weightKg?: number, heightCm?: number): number {
  return BodyMetricCalculator.calculateBmi(weightKg, heightCm) ?? NaN;
}

export function calcLeanMassKg(weightKg?: number, bodyFatPct?: number): number | undefined {
  return BodyMetricCalculator.calculateLeanMassKg(weightKg, bodyFatPct);
}

function splitRows(csvText: string, separator: string): string[][] {
  const rows: string[][] = [];
  let row: string[] = [];
  let cell: string = '';
  let quoted: boolean = false;
  const content: string = csvText.replace(/^\uFEFF/, '');
  for (let index: number = 0; index < content.length; index++) {
    const ch: string = content.charAt(index);
    if (quoted) {
      if (ch === '"' && content.charAt(index + 1) === '"') {
        cell += '"';
        index++;
      } else if (ch === '"') {
        quoted = false;
      } else {
        cell += ch;
      }
    } else if (ch === '"' && cell.trim().length === 0) {
      cell = '';
      quoted = true;
    } else if (ch === separator) {
      row.push(cell);
      cell = '';
    } else if (ch === '\n' || ch === '\r') {
      row.push(cell);
      rows.push(row);
      row = [];
      cell = '';
      if (ch === '\r' && content.charAt(index + 1) === '\n') {
        index++;
      }
    } else {
      cell += ch;
    }
  }
  if (!quoted && (row.length > 0 || cell.length > 0)) {
    row.push(cell);
    rows.push(row);
  }
  return rows;
}

function normalize(value: string): string {
  return value.toLowerCase().replace(/[^\p{L}\p{N}]/gu, '');
}

function findColumns(row: string[]): CsvColumns | undefined {
  const names: string[] = row.map((cell: string): string => normalize(cell));
  const date: number = names.findIndex((name: string): boolean => DATE_HEADERS.includes(name));
  const fat: number = names.findIndex((name: string): boolean => FAT_HEADERS.includes(name));
  const id: number = names.findIndex((name: string): boolean => ID_HEADERS.includes(name));
  const unit: number = names.findIndex((name: string): boolean => UNIT_HEADERS.includes(name));
  if (date < 0) {
    return undefined;
  }
  for (let weight: number = 0; weight < names.length; weight++) {
    const name: string = names[weight];
    if (WEIGHT_HEADERS.includes(name)) {
      return { date: date, weight: weight, fat: fat, id: id, unit: unit, weightFactor: 1 };
    }
    for (const candidate of WEIGHT_UNITS) {
      const matches: boolean = candidate.suffixes.some((suffix: string): boolean =>
        name.endsWith(suffix) && WEIGHT_HEADERS.includes(name.slice(0, -suffix.length)));
      if (matches) {
        return { date: date, weight: weight, fat: fat, id: id, unit: unit, weightFactor: candidate.factor };
      }
    }
  }
  return undefined;
}

function parseRow(row: string[], columns: CsvColumns): BodyMetricModel | undefined {
  const timestampMs: number = parseTimestamp(row[columns.date] ?? '');
  const weight: RegExpMatchArray | null = (row[columns.weight] ?? '').trim().match(NUMBER_WITH_UNIT);
  if (!Number.isFinite(timestampMs) || weight === null) {
    return undefined;
  }
  const writtenUnit: string = normalize(weight[2] || row[columns.unit] || '');
  const unit: WeightUnit | undefined = WEIGHT_UNITS.find(
    (candidate: WeightUnit): boolean => candidate.suffixes.includes(writtenUnit));
  if (writtenUnit.length > 0 && unit === undefined) {
    return undefined;
  }
  const weightKg: number = Number(weight[1].replace(',', '.')) * (unit?.factor ?? columns.weightFactor);
  if (!Number.isFinite(weightKg) || weightKg <= 0) {
    return undefined;
  }
  const fatText: string = (row[columns.fat] ?? '').trim().replace(/[%％]+$/, '').trim().replace(',', '.');
  const fat: number = fatText === '' ? NaN : Number(fatText);
  const externalId: string = (row[columns.id] ?? '').trim();
  return {
    id: externalId.length > 0 ? CSV_ID_PREFIX + externalId : CSV_TIME_PREFIX + timestampMs,
    dateIso: localDateIso(timestampMs),
    weightKg: weightKg,
    bodyFatPct: Number.isFinite(fat) && fat >= 0 && fat <= 100 ? fat : undefined,
    source: 'CSV_IMPORT',
    timestampMs: timestampMs,
  };
}

function parseTimestamp(rawValue: string): number {
  const value: string = rawValue.trim();
  if (/^[+-]?\d{9,13}$/.test(value)) {
    const epoch: number = Number(value);
    return value.replace(/^[+-]/, '').length <= 10 ? epoch * 1000 : epoch;
  }
  const normalized: string = value.replace(/[/年月]/g, '-').replace('日', '').trim();
  const parts: RegExpMatchArray | null = normalized.match(DATE_PATTERN);
  if (parts === null) {
    return NaN;
  }
  const year: number = Number(parts[1]);
  const month: number = Number(parts[2]);
  const day: number = Number(parts[3]);
  const hours: number = Number(parts[4] ?? 0);
  const minutes: number = Number(parts[5] ?? 0);
  const seconds: number = Number(parts[6] ?? 0);
  const milliseconds: number = Number((parts[7] ?? '').padEnd(3, '0').slice(0, 3));
  if (month < 1 || month > 12 || day < 1 || hours > 23 || minutes > 59 || seconds > 59) {
    return NaN;
  }
  const utc: Date = new Date(0);
  utc.setUTCFullYear(year, month - 1, day);
  if (utc.getUTCDate() !== day) {
    return NaN;
  }
  const offset: string | undefined = parts[8];
  if (offset !== undefined) {
    const iso: string = parts[1] + '-' + parts[2].padStart(2, '0') + '-' + parts[3].padStart(2, '0') + 'T' +
      hours.toString().padStart(2, '0') + ':' + minutes.toString().padStart(2, '0') + ':' +
      seconds.toString().padStart(2, '0') + '.' + milliseconds.toString().padStart(3, '0') + offset.toUpperCase();
    return Date.parse(iso);
  }
  const local: Date = new Date(0);
  local.setFullYear(year, month - 1, day);
  local.setHours(hours, minutes, seconds, milliseconds);
  return local.getTime();
}
