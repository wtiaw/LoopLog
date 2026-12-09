import { MedSceneTag, MuscleGroup, ThemeMode } from '../model/LoopLogModels';

/**
 * Warm Soft (和蔼圆润) color palette contract for Light and Dark modes.
 */
export interface WarmPalette {
  isDark: boolean;
  canvas: string;
  surface: string;
  surfaceMuted: string;
  surfaceRest: string;
  floatingBar: string;
  onFloatingBar: string;
  textPrimary: string;
  textSecondary: string;
  textMuted: string;
  onAccent: string;
  habit: string;
  habitSoft: string;
  workout: string;
  workoutSoft: string;
  water: string;
  waterSoft: string;
  med: string;
  medSoft: string;
  link: string;
  linkSoft: string;
  danger: string;
  dangerSoft: string;
  borderSubtle: string;
  borderStrong: string;
  cardShadow: string;
}

export const LIGHT_PALETTE: WarmPalette = {
  isDark: false,
  canvas: '#FBF8F3',
  surface: '#FFFFFF',
  surfaceMuted: '#F4EFE6',
  surfaceRest: '#F9F6F0',
  floatingBar: '#342E2A',
  onFloatingBar: '#FFFFFF',
  textPrimary: '#2F2925',
  textSecondary: '#7A7068',
  textMuted: '#A69B92',
  onAccent: '#FFFFFF',
  habit: '#5B9A8B',
  habitSoft: '#E5F2EE',
  workout: '#E8835C',
  workoutSoft: '#FCECE5',
  water: '#5B9BD5',
  waterSoft: '#E6F1FA',
  med: '#D99B4E',
  medSoft: '#F9F0DD',
  link: '#D99B4E',
  linkSoft: '#F9F0DD',
  danger: '#D96B6B',
  dangerSoft: '#FBEAEA',
  borderSubtle: '#EAE2D7',
  borderStrong: '#D6CBBF',
  cardShadow: '#144A3A2A',
};

export const DARK_PALETTE: WarmPalette = {
  isDark: true,
  canvas: '#1D1916',
  surface: '#292420',
  surfaceMuted: '#352E29',
  surfaceRest: '#231E1B',
  floatingBar: '#3F3731',
  onFloatingBar: '#F6F0E8',
  textPrimary: '#F6F0E8',
  textSecondary: '#B5A89D',
  textMuted: '#7F746B',
  onAccent: '#1D1916',
  habit: '#7AC4B2',
  habitSoft: '#223631',
  workout: '#F29D7A',
  workoutSoft: '#3D2921',
  water: '#7DB4E3',
  waterSoft: '#22303D',
  med: '#E8B772',
  medSoft: '#3B3123',
  link: '#E8B772',
  linkSoft: '#3B3123',
  danger: '#EA8A8A',
  dangerSoft: '#3E2525',
  borderSubtle: '#3A332D',
  borderStrong: '#50463E',
  cardShadow: '#59000000',
};

export const WARM_CARD_RADIUS: number = 24;
export const WARM_LARGE_RADIUS: number = 26;
export const WARM_PANEL_RADIUS: number = 18;
export const WARM_INPUT_RADIUS: number = 12;
export const WARM_CELL_RADIUS: number = 11;
export const WARM_HEADER_HEIGHT: number = 42;

/**
 * Returns the Warm Soft palette for light or dark theme mode.
 */
export function getPalette(isDark: boolean): WarmPalette {
  return isDark ? DARK_PALETTE : LIGHT_PALETTE;
}

/**
 * Resolves dark-mode state from explicit user preference and system colorMode.
 * HarmonyOS ColorMode.COLOR_MODE_DARK === 0.
 */
export function resolveThemeIsDark(mode: ThemeMode, systemColorMode: number): boolean {
  if (mode === 'DARK') {
    return true;
  }
  if (mode === 'LIGHT') {
    return false;
  }
  return systemColorMode === 0;
}

/**
 * Localized label for a medication meal/time scene tag.
 */
export function sceneTagLabel(tag: MedSceneTag): string {
  switch (tag) {
    case 'BEFORE_MEAL':
      return '饭前';
    case 'AFTER_MEAL':
      return '饭后';
    case 'WITH_MEAL':
      return '随餐';
    case 'BEDTIME':
      return '睡前';
  }
}

/**
 * Localized short label for a muscle group.
 */
export function muscleGroupLabel(g: MuscleGroup): string {
  switch (g) {
    case 'CHEST':
      return '胸';
    case 'BACK':
      return '背';
    case 'LEGS':
      return '腿';
    case 'SHOULDERS':
      return '肩';
    case 'ARMS':
      return '臂';
    case 'CORE':
      return '核心';
    case 'CARDIO':
      return '有氧';
  }
}

/**
 * Formats an ISO date string (YYYY-MM-DD) into "M月D日 · 周X".
 */
export function formatTodayHeaderDate(isoDate: string): string {
  const parts: string[] = isoDate.split('-');
  if (parts.length !== 3) {
    return isoDate;
  }
  const year: number = parseInt(parts[0], 10);
  const month: number = parseInt(parts[1], 10);
  const day: number = parseInt(parts[2], 10);
  if (isNaN(year) || isNaN(month) || isNaN(day)) {
    return isoDate;
  }
  const dateObj: Date = new Date(year, month - 1, day);
  const weekdays: string[] = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
  const wd: string = weekdays[dateObj.getDay()] ?? '';
  return `${month}月${day}日 · ${wd}`;
}

/**
 * Formats an ISO date string (YYYY-MM-DD) into "M/D".
 */
export function formatShortMmDd(isoDate: string): string {
  const parts: string[] = isoDate.split('-');
  if (parts.length !== 3) {
    return isoDate;
  }
  const month: number = parseInt(parts[1], 10);
  const day: number = parseInt(parts[2], 10);
  if (isNaN(month) || isNaN(day)) {
    return isoDate;
  }
  return `${month}/${day}`;
}

/**
 * Shifts an ISO date string (YYYY-MM-DD) by `deltaDays` days and returns YYYY-MM-DD.
 */
export function shiftIsoDate(isoDate: string, deltaDays: number): string {
  const parts: string[] = isoDate.split('-');
  if (parts.length !== 3) {
    return isoDate;
  }
  const year: number = parseInt(parts[0], 10);
  const month: number = parseInt(parts[1], 10);
  const day: number = parseInt(parts[2], 10);
  if (isNaN(year) || isNaN(month) || isNaN(day)) {
    return isoDate;
  }
  const d: Date = new Date(year, month - 1, day + deltaDays);
  const yStr: string = d.getFullYear().toString();
  const mStr: string = (d.getMonth() + 1).toString().padStart(2, '0');
  const dStr: string = d.getDate().toString().padStart(2, '0');
  return `${yStr}-${mStr}-${dStr}`;
}

/**
 * Formats seconds as MM:SS.
 */
export function formatElapsedMmSs(sec: number): string {
  const safe: number = sec < 0 ? 0 : Math.floor(sec);
  const mins: number = Math.floor(safe / 60);
  const rem: number = safe % 60;
  return `${mins.toString().padStart(2, '0')}:${rem.toString().padStart(2, '0')}`;
}

/**
 * Formats a habit numeric value without trailing ".0".
 */
export function formatHabitNumber(val: number): string {
  if (Math.abs(val - Math.round(val)) < 0.001) {
    return Math.round(val).toString();
  }
  return val.toFixed(1);
}
