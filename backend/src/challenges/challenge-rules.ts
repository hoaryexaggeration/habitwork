export interface MemberWindow {
  userId: string;
  joinedDay: string;
}

export interface StreakResult {
  current: number;
  best: number;
}

export interface GroupStreakResult {
  current: number;
  best: number;
  sharedToday: boolean;
}

const DAY_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

export function utcDay(date: Date = new Date()): string {
  return date.toISOString().slice(0, 10);
}

export function isValidDayKey(value: string): boolean {
  if (!DAY_PATTERN.test(value)) return false;
  const parsed = new Date(`${value}T00:00:00.000Z`);
  return !Number.isNaN(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value;
}

export function addDays(dayKey: string, days: number): string {
  const date = new Date(`${dayKey}T00:00:00.000Z`);
  date.setUTCDate(date.getUTCDate() + days);
  return utcDay(date);
}

export function personalStreak(
  checkInDays: Iterable<string>,
  joinDay: string,
  startDay: string,
  endDay: string,
  today: string,
): StreakResult {
  const checked = new Set(checkInDays);
  const from = joinDay > startDay ? joinDay : startDay;
  const endLimit = today < endDay ? today : endDay;
  if (from > endLimit) return { current: 0, best: 0 };

  let best = 0;
  let run = 0;
  for (let day = from; day <= endLimit; day = addDays(day, 1)) {
    if (checked.has(day)) {
      run += 1;
      if (run > best) best = run;
    } else {
      run = 0;
    }
  }

  let anchor: string | null = null;
  if (checked.has(endLimit)) {
    anchor = endLimit;
  } else if (endLimit === today && today <= endDay) {
    const yesterday = addDays(today, -1);
    if (yesterday >= from && checked.has(yesterday)) anchor = yesterday;
  }
  let current = 0;
  if (anchor) {
    for (let day = anchor; day >= from && checked.has(day); day = addDays(day, -1)) {
      current += 1;
    }
  }
  return { current, best };
}

export function groupStreak(
  members: MemberWindow[],
  checkInsByUser: Map<string, Set<string>>,
  startDay: string,
  endDay: string,
  today: string,
): GroupStreakResult {
  const endLimit = today < endDay ? today : endDay;
  if (startDay > endLimit || members.length === 0) {
    return { current: 0, best: 0, sharedToday: false };
  }
  const shared = new Set<string>();
  for (let day = startDay; day <= endLimit; day = addDays(day, 1)) {
    const eligible = members.filter((m) => m.joinedDay <= day);
    if (eligible.length === 0) continue;
    const allChecked = eligible.every((m) => checkInsByUser.get(m.userId)?.has(day) === true);
    if (allChecked) shared.add(day);
  }

  let best = 0;
  let run = 0;
  for (let day = startDay; day <= endLimit; day = addDays(day, 1)) {
    if (shared.has(day)) {
      run += 1;
      if (run > best) best = run;
    } else {
      run = 0;
    }
  }

  let anchor: string | null = null;
  if (shared.has(endLimit)) {
    anchor = endLimit;
  } else if (endLimit === today && today <= endDay) {
    const yesterday = addDays(today, -1);
    if (yesterday >= startDay && shared.has(yesterday)) anchor = yesterday;
  }
  let current = 0;
  if (anchor) {
    for (let day = anchor; day >= startDay && shared.has(day); day = addDays(day, -1)) {
      current += 1;
    }
  }
  return { current, best, sharedToday: shared.has(today) };
}

export const STREAK_MILESTONES = [7, 14, 21, 30];
