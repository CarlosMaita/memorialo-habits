import {
  CONSOLIDATION_GOAL_DAYS,
  qualifiesFor21DayConsolidation,
  type DailyLogStatus,
  type FrequencyType,
} from "@memorialo/shared-contracts";

export interface LogSnapshotForMetrics {
  logDate: string; // YYYY-MM-DD
  loggedIntensity: number;
  targetSnapshot: number;
  status: DailyLogStatus;
}

export interface HabitMetricsResult {
  consolidatedDaysCount: number;
  shouldSetConsolidatedAt: boolean;
  currentStreak: number;
  bestStreak: number;
}

function parseUtcDate(yyyyMmDd: string): Date {
  const [y, m, d] = yyyyMmDd.split("-").map(Number);
  return new Date(Date.UTC(y, m - 1, d));
}

function formatUtcDate(date: Date): string {
  return date.toISOString().slice(0, 10);
}

function addDays(yyyyMmDd: string, delta: number): string {
  const dt = parseUtcDate(yyyyMmDd);
  dt.setUTCDate(dt.getUTCDate() + delta);
  return formatUtcDate(dt);
}

/**
 * ISO weekday bit index: Monday=0 .. Sunday=6.
 */
function isScheduledDate(
  yyyyMmDd: string,
  frequencyType: FrequencyType,
  frequencyValue: number,
): boolean {
  if (frequencyType === "DAILY") return true;
  if (frequencyType === "SPECIFIC_DAYS") {
    const jsDay = parseUtcDate(yyyyMmDd).getUTCDay(); // 0=Sun..6=Sat
    const isoBit = jsDay === 0 ? 6 : jsDay - 1;
    return (frequencyValue & (1 << isoBit)) !== 0;
  }
  return true;
}

function getIsoWeekKey(yyyyMmDd: string): string {
  const d = parseUtcDate(yyyyMmDd);
  const dayNum = d.getUTCDay() || 7;
  d.setUTCDate(d.getUTCDate() + 4 - dayNum);
  const yearStart = new Date(Date.UTC(d.getUTCFullYear(), 0, 1));
  const weekNo = Math.ceil(((d.getTime() - yearStart.getTime()) / 86400000 + 1) / 7);
  return `${d.getUTCFullYear()}-W${String(weekNo).padStart(2, "0")}`;
}

export function recomputeHabitMetrics(
  frequencyType: FrequencyType,
  frequencyValue: number,
  logs: LogSnapshotForMetrics[],
): HabitMetricsResult {
  const sorted = [...logs].sort((a, b) => a.logDate.localeCompare(b.logDate));

  let consolidatedDaysCount = 0;
  for (const log of sorted) {
    if (qualifiesFor21DayConsolidation(log.loggedIntensity, log.targetSnapshot, log.status)) {
      consolidatedDaysCount += 1;
    }
  }

  let runningStreak = 0;
  let bestStreak = 0;

  if (frequencyType === "TIMES_PER_WEEK") {
    // Group by ISO week: completed days in qualifying weeks extend streak
    const weekMap = new Map<string, { completed: number; frozen: number }>();
    for (const log of sorted) {
      const wk = getIsoWeekKey(log.logDate);
      const entry = weekMap.get(wk) ?? { completed: 0, frozen: 0 };
      if (log.status === "COMPLETED") entry.completed += 1;
      else if (log.status === "FROZEN") entry.frozen += 1;
      weekMap.set(wk, entry);
    }
    const weeks = Array.from(weekMap.entries()).sort((a, b) => a[0].localeCompare(b[0]));
    for (let i = 0; i < weeks.length; i += 1) {
      const [, counts] = weeks[i];
      const isLastWeek = i === weeks.length - 1;
      const metQuota = counts.completed + counts.frozen >= frequencyValue;
      if (metQuota) {
        runningStreak += counts.completed;
        bestStreak = Math.max(bestStreak, runningStreak);
      } else if (isLastWeek) {
        runningStreak += counts.completed;
        bestStreak = Math.max(bestStreak, runningStreak);
      } else {
        runningStreak = 0;
      }
    }
  } else {
    let prevDate: string | null = null;
    for (const log of sorted) {
      if (prevDate !== null) {
        let cursor = addDays(prevDate, 1);
        while (cursor < log.logDate) {
          if (isScheduledDate(cursor, frequencyType, frequencyValue)) {
            runningStreak = 0;
            break;
          }
          cursor = addDays(cursor, 1);
        }
      }

      if (log.status === "COMPLETED") {
        runningStreak += 1;
        bestStreak = Math.max(bestStreak, runningStreak);
      } else if (log.status === "FROZEN") {
        // Streak freeze preserves current_streak without incrementing it
        bestStreak = Math.max(bestStreak, runningStreak);
      } else if (isScheduledDate(log.logDate, frequencyType, frequencyValue)) {
        runningStreak = 0;
      }

      prevDate = log.logDate;
    }
  }

  return {
    consolidatedDaysCount,
    shouldSetConsolidatedAt: consolidatedDaysCount >= CONSOLIDATION_GOAL_DAYS,
    currentStreak: runningStreak,
    bestStreak,
  };
}
