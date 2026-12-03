import { MoonbellSettings } from './Settings';
import { RITUAL_STEPS, RitualStep, tr } from './Protocol';

export function pad2(value: number): string {
  return value < 10 ? `0${value}` : `${value}`;
}

export function dateKey(date: Date): string {
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`;
}

/** Monday of the current week, used by the weekly snooze ledger. */
export function weekStartKey(date: Date): string {
  const monday = new Date(date.getTime());
  const day = monday.getDay();
  const delta = day === 0 ? -6 : 1 - day;
  monday.setDate(monday.getDate() + delta);
  return dateKey(monday);
}

/** The bedtime of the night being displayed (today's, unless the night is already over). */
export function bedtimeForDisplay(now: Date, settings: MoonbellSettings): Date {
  const bedtime = new Date(now.getTime());
  bedtime.setHours(settings.bedtimeHour, settings.bedtimeMinute, 0, 0);
  if (bedtime.getTime() + 8 * 3600 * 1000 < now.getTime()) {
    bedtime.setDate(bedtime.getDate() + 1);
  }
  return bedtime;
}

/** The next future bedtime, used for calendar reminder occurrences. */
export function nextBedtime(now: Date, settings: MoonbellSettings): Date {
  const bedtime = new Date(now.getTime());
  bedtime.setHours(settings.bedtimeHour, settings.bedtimeMinute, 0, 0);
  if (bedtime.getTime() <= now.getTime()) {
    bedtime.setDate(bedtime.getDate() + 1);
  }
  return bedtime;
}

export function bedtimeHourMinute(settings: MoonbellSettings, offsetMinutes: number): number[] {
  const total = ((settings.bedtimeHour * 60 + settings.bedtimeMinute + offsetMinutes) % 1440 + 1440) % 1440;
  return [Math.floor(total / 60), total % 60];
}

export function stepTime(bedtime: Date, offsetMinutes: number): Date {
  return new Date(bedtime.getTime() + offsetMinutes * 60 * 1000);
}

export function minutesBetween(from: Date, to: Date): number {
  return Math.round((to.getTime() - from.getTime()) / 60000);
}

export function formatDuration(minutes: number): string {
  const safe = Math.max(0, minutes);
  const hours = Math.floor(safe / 60);
  const rest = safe % 60;
  if (hours > 0) {
    return tr(`${hours} 小时 ${rest} 分`, `${hours} h ${rest} m`);
  }
  return tr(`${rest} 分钟`, `${rest} m`);
}

export function nextStep(now: Date, bedtime: Date): RitualStep | null {
  for (let i = 0; i < RITUAL_STEPS.length; i++) {
    const step = RITUAL_STEPS[i];
    if (step.offsetMinutes === 0) {
      continue;
    }
    if (stepTime(bedtime, step.offsetMinutes).getTime() > now.getTime()) {
      return step;
    }
  }
  return null;
}
