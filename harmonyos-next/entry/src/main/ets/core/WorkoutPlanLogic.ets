import type { ActivePlanScheduleSnapshotModel, PlanScheduleMode, ResolvedScheduleDayModel, ScheduleDayStatus,
  WorkoutPlanModel, WorkoutPlanSlotModel } from '../model/LoopLogModels';

const DAY_MS: number = 86400000;
const DAYS_IN_WEEK: number = 7;
const WEEKDAY_LABELS: string[] = ['一', '二', '三', '四', '五', '六', '日'];
const REST_TEMPLATE: string = '~';

export class WorkoutPlanLogic {
  static resolveSchedule(plan: WorkoutPlanModel, todayIso: string,
    completedDatesIso: Set<string>): ActivePlanScheduleSnapshotModel {
    const today: number = parseDay(todayIso);
    const todayIndex: number = weekdayIndex(today);
    const monday: number = today - todayIndex;
    const weekly: boolean = plan.scheduleMode === 'FIXED_WEEKLY';
    const anchor: number = weekly ? 0 : parseDay(plan.startDateIso);
    const cycleLength: number = Math.max(plan.slots.length, 1);
    const slots: Map<number, WorkoutPlanSlotModel> = new Map<number, WorkoutPlanSlotModel>();
    for (const slot of plan.slots) {
      slots.set(slot.dayKey, slot);
    }
    const postponed: Set<number> = new Set<number>();
    for (const dateIso of plan.postponedDatesIso) {
      postponed.add(parseDay(dateIso));
    }
    const waiting: WorkoutPlanSlotModel[] = [];
    if (weekly) {
      carryForwardWorkouts(monday, slots, postponed, waiting);
    }

    const weekDays: ResolvedScheduleDayModel[] = [];
    let next: ResolvedScheduleDayModel | undefined;
    for (let day: number = monday; day < monday + DAYS_IN_WEEK; day++) {
      const slot: WorkoutPlanSlotModel | undefined = weekly ?
        takeWeeklySlot(day, slots, postponed, waiting) : slots.get(floorMod(day - anchor, cycleLength));
      const resolved: ResolvedScheduleDayModel = resolveDay(day, today, slot, postponed.has(day), completedDatesIso);
      weekDays.push(resolved);
      if (next === undefined && isNextWorkout(resolved)) {
        next = resolved;
      }
    }

    // If the plan has workouts, the cycle will eventually reach one outside the visible week.
    if (next === undefined && hasWorkouts(slots, weekly ? 1 : 0, weekly ? DAYS_IN_WEEK : cycleLength - 1)) {
      for (let day: number = monday + DAYS_IN_WEEK; next === undefined; day++) {
        const slot: WorkoutPlanSlotModel | undefined = weekly ?
          takeWeeklySlot(day, slots, postponed, waiting) : slots.get(floorMod(day - anchor, cycleLength));
        if (slot?.templateId !== undefined && !postponed.has(day)) {
          const resolved: ResolvedScheduleDayModel = resolveDay(day, today, slot, false, completedDatesIso);
          if (isNextWorkout(resolved)) {
            next = resolved;
          }
        }
      }
    }

    return { plan: plan, weekDays: weekDays, todayDay: weekDays[todayIndex],
      nextWorkoutTemplateId: next?.templateId, nextWorkoutLabel: next?.shortLabel };
  }

  static postponeDate(plan: WorkoutPlanModel, dateIso: string): WorkoutPlanModel {
    const date: string = dayToIso(parseDay(dateIso));
    if (plan.postponedDatesIso.includes(date)) {
      return plan;
    }
    const dates: string[] = plan.postponedDatesIso.slice();
    dates.push(date);
    return withPostponement(plan, dates, 1);
  }

  static undoPostponeDate(plan: WorkoutPlanModel, dateIso: string): WorkoutPlanModel {
    const date: string = dayToIso(parseDay(dateIso));
    if (!plan.postponedDatesIso.includes(date)) {
      return plan;
    }
    return withPostponement(plan, plan.postponedDatesIso.filter((item: string): boolean => item !== date), -1);
  }

  // Keep Android's versioned, URL-escaped settings format, including reads of the original v1 records.
  static serializePlan(plan: WorkoutPlanModel): string {
    const fields: string[] = ['v2', encodeField(plan.id), encodeField(plan.name), encodeField(plan.cadenceBadge),
      encodeField(plan.scienceSummary), plan.scheduleMode, encodeField(plan.startDateIso), plan.isCustom.toString(),
      plan.postponedDatesIso.map(encodeField).join(',')];
    for (const slot of plan.slots) {
      const template: string = slot.templateId === undefined ? REST_TEMPLATE : encodeField(slot.templateId);
      fields.push(`${slot.dayKey},${template},${encodeField(slot.shortLabel)}`);
    }
    return fields.join('|');
  }

  static parsePlan(raw: string): WorkoutPlanModel | undefined {
    if (typeof raw !== 'string') {
      return undefined;
    }
    const fields: string[] = raw.split('|');
    const version: string = fields[0];
    const headerSize: number = version === 'v2' ? 9 : 8;
    if ((version !== 'v1' && version !== 'v2') || fields.length < headerSize) {
      return undefined;
    }
    const mode: string = fields[5];
    const isCustom: string = fields[7];
    if ((mode !== 'FIXED_WEEKLY' && mode !== 'ROLLING_CYCLE') || (isCustom !== 'true' && isCustom !== 'false')) {
      return undefined;
    }
    const scheduleMode: PlanScheduleMode = mode === 'FIXED_WEEKLY' ? 'FIXED_WEEKLY' : 'ROLLING_CYCLE';
    try {
      const startDateIso: string = decodeField(fields[6]);
      if (scheduleMode === 'ROLLING_CYCLE' || startDateIso.length > 0) {
        parseDay(startDateIso);
      }
      const postponed: string[] = [];
      if (version === 'v2' && fields[8].length > 0) {
        for (const field of fields[8].split(',')) {
          const date: string = decodeField(field);
          parseDay(date);
          postponed.push(date);
        }
      }

      const slots: WorkoutPlanSlotModel[] = [];
      const usedKeys: Set<number> = new Set<number>();
      const firstKey: number = scheduleMode === 'FIXED_WEEKLY' ? 1 : 0;
      const lastKey: number = scheduleMode === 'FIXED_WEEKLY' ? DAYS_IN_WEEK : fields.length - headerSize - 1;
      for (let index: number = headerSize; index < fields.length; index++) {
        const parts: string[] = fields[index].split(',');
        if (parts.length !== 3 || !/^\d+$/.test(parts[0])) {
          return undefined;
        }
        const key: number = Number(parts[0]);
        if (key < firstKey || key > lastKey || usedKeys.has(key)) {
          return undefined;
        }
        usedKeys.add(key);
        const slot: WorkoutPlanSlotModel = { dayKey: key, shortLabel: decodeField(parts[2]) };
        if (parts[1] !== REST_TEMPLATE) {
          slot.templateId = decodeField(parts[1]);
        }
        slots.push(slot);
      }
      return { id: decodeField(fields[1]), name: decodeField(fields[2]), cadenceBadge: decodeField(fields[3]),
        scienceSummary: decodeField(fields[4]), scheduleMode: scheduleMode, startDateIso: startDateIso, slots: slots,
        isCustom: isCustom === 'true', postponedDatesIso: postponed };
    } catch (error) {
      return undefined;
    }
  }
}

function takeWeeklySlot(day: number, slots: Map<number, WorkoutPlanSlotModel>, postponed: Set<number>,
  waiting: WorkoutPlanSlotModel[]): WorkoutPlanSlotModel | undefined {
  const original: WorkoutPlanSlotModel | undefined = slots.get(weekdayIndex(day) + 1);
  if (original !== undefined && original.templateId !== undefined) {
    waiting.push(original);
  }
  return postponed.has(day) ? undefined : waiting.shift() ?? original;
}

function carryForwardWorkouts(monday: number, slots: Map<number, WorkoutPlanSlotModel>, postponed: Set<number>,
  waiting: WorkoutPlanSlotModel[]): void {
  // An occupied day queues its own workout behind any deferred workouts still waiting.
  const earlier: number[] = Array.from(postponed).filter((day: number): boolean => day < monday);
  earlier.sort((a: number, b: number): number => a - b);
  let day: number = monday;
  for (const deferred of earlier) {
    while (day < deferred && waiting.length > 0) {
      takeWeeklySlot(day, slots, postponed, waiting);
      day++;
    }
    takeWeeklySlot(deferred, slots, postponed, waiting);
    day = deferred + 1;
  }
  while (day < monday && waiting.length > 0) {
    takeWeeklySlot(day, slots, postponed, waiting);
    day++;
  }
}

function resolveDay(day: number, today: number, slot: WorkoutPlanSlotModel | undefined, isPostponed: boolean,
  completedDatesIso: Set<string>): ResolvedScheduleDayModel {
  const dateIso: string = dayToIso(day);
  const templateId: string | undefined = isPostponed ? undefined : slot?.templateId;
  const isToday: boolean = day === today;
  let status: ScheduleDayStatus;
  if (isPostponed) {
    status = isToday ? 'TODAY_REST' : 'REST';
  } else if (completedDatesIso.has(dateIso)) {
    status = 'COMPLETED';
  } else if (isToday) {
    status = templateId === undefined ? 'TODAY_REST' : 'TODAY_WORKOUT';
  } else if (templateId === undefined) {
    status = 'REST';
  } else {
    status = day < today ? 'MISSED' : 'UPCOMING_WORKOUT';
  }
  return { dateIso: dateIso, dayLabel: isToday ? '今' : WEEKDAY_LABELS[weekdayIndex(day)], isToday: isToday,
    isRestDay: templateId === undefined, templateId: templateId, shortLabel: isPostponed ? '顺延' : slot?.shortLabel ?? '休',
    status: status };
}

function isNextWorkout(day: ResolvedScheduleDayModel): boolean {
  return day.status === 'TODAY_WORKOUT' || day.status === 'UPCOMING_WORKOUT';
}

function hasWorkouts(slots: Map<number, WorkoutPlanSlotModel>, first: number, last: number): boolean {
  for (const slot of slots.values()) {
    if (Number.isInteger(slot.dayKey) && slot.dayKey >= first && slot.dayKey <= last && slot.templateId !== undefined) {
      return true;
    }
  }
  return false;
}

function withPostponement(plan: WorkoutPlanModel, dates: string[], anchorShift: number): WorkoutPlanModel {
  const anchor: string = plan.scheduleMode === 'ROLLING_CYCLE' ?
    dayToIso(parseDay(plan.startDateIso) + anchorShift) : plan.startDateIso;
  return { id: plan.id, name: plan.name, cadenceBadge: plan.cadenceBadge, scienceSummary: plan.scienceSummary,
    scheduleMode: plan.scheduleMode, startDateIso: anchor, slots: plan.slots, isCustom: plan.isCustom,
    postponedDatesIso: dates };
}

function floorMod(value: number, divisor: number): number {
  return ((value % divisor) + divisor) % divisor;
}

function weekdayIndex(day: number): number {
  return floorMod(day + 3, DAYS_IN_WEEK); // The Unix epoch began on a Thursday.
}

function parseDay(dateIso: string): number {
  // Dates in the schedule are calendar days. UTC arithmetic keeps them independent of daylight-saving changes.
  const timestamp: number = Date.parse(dateIso + 'T00:00:00Z');
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dateIso) || !Number.isFinite(timestamp) || dayToIso(timestamp / DAY_MS) !== dateIso) {
    throw new Error(`Invalid workout plan date ${dateIso}`);
  }
  return timestamp / DAY_MS;
}

function dayToIso(day: number): string {
  return new Date(day * DAY_MS).toISOString().split('T')[0];
}

function encodeField(value: string): string {
  return encodeURIComponent(value).replace(/%20/g, '+').replace(/[!~'()]/g, (character: string): string =>
    '%' + character.charCodeAt(0).toString(16).toUpperCase());
}

function decodeField(value: string): string {
  return decodeURIComponent(value.replace(/\+/g, ' '));
}
