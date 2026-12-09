import type { HabitItemModel, LoopLogSnapshot, TrackDaySummaryModel, TrackFilterMode,
  WorkoutSessionModel } from '../model/LoopLogModels';

export function localDateIso(timestampMs: number): string {
  const date: Date = new Date(timestampMs);
  return date.getFullYear().toString().padStart(4, '0') + '-' +
    (date.getMonth() + 1).toString().padStart(2, '0') + '-' + date.getDate().toString().padStart(2, '0');
}

export function buildMonthSummaries(snapshot: LoopLogSnapshot, year: number, month: number): TrackDaySummaryModel[] {
  return TrackAggregator.aggregate(snapshot, year, month);
}

export class TrackAggregator {
  static aggregate(snapshot: LoopLogSnapshot, year: number, month: number,
    filter: TrackFilterMode = 'ALL'): TrackDaySummaryModel[] {
    if (!Number.isInteger(year) || !Number.isInteger(month) || month < 1 || month > 12) {
      return [];
    }

    const start: Date = new Date(0);
    start.setFullYear(year, month - 1, 1);
    start.setHours(0, 0, 0, 0);
    const monthPrefix: string = localDateIso(start.getTime()).slice(0, 7);
    const end: Date = new Date(start.getTime());
    end.setMonth(month, 0);

    const byDate: Map<string, TrackDaySummaryModel> = new Map<string, TrackDaySummaryModel>();
    const days: TrackDaySummaryModel[] = [];
    for (let day: number = 1; day <= end.getDate(); day++) {
      const dateIso: string = monthPrefix + '-' + day.toString().padStart(2, '0');
      const summary: TrackDaySummaryModel = { dateIso: dateIso, habitDoneCount: 0, habitTotalCount: 0 };
      days.push(summary);
      byDate.set(dateIso, summary);
    }

    if (filter === 'ALL' || filter === 'HABIT') {
      TrackAggregator.addHabits(days, snapshot);
    }
    if (snapshot.settings.trainEnabled && (filter === 'ALL' || filter === 'TRAIN')) {
      const latest: Map<string, number> = new Map<string, number>();
      for (const session of snapshot.sessions) {
        TrackAggregator.addWorkout(byDate, latest, session);
      }
    }
    if (snapshot.settings.bodyEnabled && (filter === 'ALL' || filter === 'BODY')) {
      const latest: Map<string, number> = new Map<string, number>();
      for (const metric of snapshot.bodyMetrics) {
        const day: TrackDaySummaryModel | undefined = byDate.get(metric.dateIso);
        if (day !== undefined && metric.timestampMs > (latest.get(metric.dateIso) ?? -Infinity)) {
          day.weightKg = metric.weightKg;
          day.bodyFatPct = metric.bodyFatPct;
          latest.set(metric.dateIso, metric.timestampMs);
        }
      }
    }
    return days;
  }

  private static addHabits(days: TrackDaySummaryModel[], snapshot: LoopLogSnapshot): void {
    for (const habit of snapshot.habits) {
      if (!snapshot.settings.trainEnabled && habit.presetType === 'WORKOUT_LINK') {
        continue;
      }
      const firstDate: string = TrackAggregator.firstKnownDate(habit, snapshot.todayIso);
      const completed: Set<string> = new Set<string>(habit.completedDates);
      const courseEnd: string | undefined = habit.presetType === 'MEDICATION' &&
        snapshot.medCard?.habitId === habit.id ? snapshot.medCard?.courseEndDateIso : undefined;
      for (const day of days) {
        if (day.dateIso < firstDate || day.dateIso > snapshot.todayIso ||
          (courseEnd !== undefined && day.dateIso > courseEnd)) {
          continue;
        }
        day.habitTotalCount++;
        if (completed.has(day.dateIso)) {
          day.habitDoneCount++;
        }
      }
    }
  }

  private static firstKnownDate(habit: HabitItemModel, todayIso: string): string {
    let first: string = todayIso;
    for (const date of habit.completedDates) {
      if (date < first) {
        first = date;
      }
    }
    return first;
  }

  private static addWorkout(days: Map<string, TrackDaySummaryModel>, latest: Map<string, number>,
    session: WorkoutSessionModel): void {
    const finishedAt: number | undefined = session.finishedAtMs;
    if (finishedAt === undefined) {
      return;
    }
    const dateIso: string = localDateIso(finishedAt);
    const day: TrackDaySummaryModel | undefined = days.get(dateIso);
    if (day !== undefined && finishedAt > (latest.get(dateIso) ?? -Infinity)) {
      day.workoutSplitShort = session.splitShort === '自由' ? '全' : session.splitShort;
      day.workoutTitle = session.title;
      latest.set(dateIso, finishedAt);
    }
  }
}
