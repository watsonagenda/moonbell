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
  if (bedtime.getTime() > now.getTime()) {
    // The clock time is still ahead today. If last night's lights-out was less
    // than eight hours ago, that night is still the one being displayed.
    const previous = new Date(bedtime.getTime());
    previous.setDate(previous.getDate() - 1);
    if (now.getTime() - previous.getTime() < 8 * 3600 * 1000) {
      return previous;
    }
    return bedtime;
  }
  // The clock time already passed today; eight hours on, the night is over
  // and the next evening's bedtime is the one to show.
  if (now.getTime() - bedtime.getTime() >= 8 * 3600 * 1000) {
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

/** Commas-and-equals encoding keeps preferences simple and human-readable. */
export function isStepEnabled(settings: MoonbellSettings, key: string): boolean {
  if (key === 'lightsout') {
    return true;
  }
  if (settings.disabledSteps.length === 0) {
    return true;
  }
  const parts = settings.disabledSteps.split(',');
  for (let i = 0; i < parts.length; i++) {
    if (parts[i] === key) {
      return false;
    }
  }
  return true;
}

export function stepOffset(settings: MoonbellSettings, step: RitualStep): number {
  if (settings.stepOffsets.length === 0) {
    return step.offsetMinutes;
  }
  const prefix = `${step.key}=`;
  const parts = settings.stepOffsets.split(',');
  for (let i = 0; i < parts.length; i++) {
    const part = parts[i];
    if (part.startsWith(prefix)) {
      const value = Number(part.substring(prefix.length));
      if (!Number.isNaN(value)) {
        return value;
      }
    }
  }
  return step.offsetMinutes;
}

export function withStepOffset(raw: string, key: string, value: number): string {
  const kept: string[] = [];
  const prefix = `${key}=`;
  if (raw.length > 0) {
    const parts = raw.split(',');
    for (let i = 0; i < parts.length; i++) {
      if (parts[i].length > 0 && !parts[i].startsWith(prefix)) {
        kept.push(parts[i]);
      }
    }
  }
  kept.push(`${key}=${value}`);
  return kept.join(',');
}

export function withoutStepOffset(raw: string, key: string): string {
  const kept: string[] = [];
  const prefix = `${key}=`;
  if (raw.length > 0) {
    const parts = raw.split(',');
    for (let i = 0; i < parts.length; i++) {
      if (parts[i].length > 0 && !parts[i].startsWith(prefix)) {
        kept.push(parts[i]);
      }
    }
  }
  return kept.join(',');
}

export function setStepEnabled(settings: MoonbellSettings, key: string, enabled: boolean): void {
  const kept: string[] = [];
  if (settings.disabledSteps.length > 0) {
    const parts = settings.disabledSteps.split(',');
    for (let i = 0; i < parts.length; i++) {
      if (parts[i].length > 0 && parts[i] !== key) {
        kept.push(parts[i]);
      }
    }
  }
  if (!enabled && key !== 'lightsout') {
    kept.push(key);
  }
  settings.disabledSteps = kept.join(',');
}

export function minutesBetween(from: Date, to: Date): number {
  // Ceil so a countdown inside the final minute still reads as one minute
  // instead of flipping to "past lights-out" early.
  return Math.ceil((to.getTime() - from.getTime()) / 60000);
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

export function nextStep(now: Date, bedtime: Date, settings: MoonbellSettings): RitualStep | null {
  for (let i = 0; i < RITUAL_STEPS.length; i++) {
    const step = RITUAL_STEPS[i];
    if (step.offsetMinutes === 0) {
      continue;
    }
    if (!isStepEnabled(settings, step.key)) {
      continue;
    }
    if (stepTime(bedtime, stepOffset(settings, step)).getTime() > now.getTime()) {
      return step;
    }
  }
  return null;
}
