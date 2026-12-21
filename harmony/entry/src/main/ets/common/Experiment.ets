import { dateKey } from './Plan';

export type ExperimentDirection = 'earlier' | 'later';

/** One running 7-day experiment: a single ritual step moved by one amount. */
export interface RitualExperiment {
  stepKey: string;
  direction: ExperimentDirection;
  amountMinutes: number;
  /** dateKey of the night the run counts from (the first experiment night). */
  startNight: string;
  /**
   * The step's own offset before the run, when the user had customized it;
   * restoring puts exactly this back. Absent means "no custom override".
   */
  previousOffsetMinutes?: number;
}

/** A finished experiment, frozen for the history list. */
export interface ExperimentArchive {
  stepKey: string;
  direction: ExperimentDirection;
  amountMinutes: number;
  startNight: string;
  endNight: string;
  /** True when the tested offset was kept; false when it was restored. */
  applied: boolean;
}

export const EXPERIMENT_NIGHTS = 7;
export const EXPERIMENT_AMOUNTS = [15, 30, 45, 60];
/** The ritual editor's own guardrail: a moved step stays ±60 minutes from default. */
export const EXPERIMENT_SPAN_MINUTES = 60;

export function canStartExperiment(active: RitualExperiment | null): boolean {
  // One at a time, same as Android: a second run would fight over offsets.
  return active === null;
}

export function canExperimentStep(key: string, active: RitualExperiment | null): boolean {
  // Lights-out is the anchor of the whole plan and never moves.
  if (key === 'lightsout') {
    return false;
  }
  return active === null || active.stepKey !== key;
}

/**
 * The night a fresh experiment counts from: the night currently displayed,
 * unless its lights-out has already passed, in which case tomorrow's — a run
 * started after midnight counts from the next evening, never from a night
 * that has already happened.
 */
export function experimentStartNight(now: Date, displayedBedtime: Date): string {
  if (displayedBedtime.getTime() >= now.getTime()) {
    return dateKey(displayedBedtime);
  }
  const next = new Date(displayedBedtime.getTime());
  next.setDate(next.getDate() + 1);
  return dateKey(next);
}

/**
 * The tested offset for a step, clamped to the ritual editor's ±60 range and
 * to the phone's absolute floor (SettingsRepository.startExperiment refuses
 * any target past -5): a tested step never lands at or after lights-out.
 * [baseOffset] is the step's current effective offset, so a step the user
 * already customized moves from where it stands, not from the default.
 */
export function experimentOffset(
  defaultOffset: number,
  baseOffset: number,
  direction: ExperimentDirection,
  amountMinutes: number
): number {
  const moved = baseOffset + (direction === 'later' ? amountMinutes : -amountMinutes);
  return Math.min(
    -5,
    Math.max(defaultOffset - EXPERIMENT_SPAN_MINUTES, Math.min(defaultOffset + EXPERIMENT_SPAN_MINUTES, moved))
  );
}

function parseDay(key: string): Date {
  const parts = key.split('-');
  return new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2]));
}

/** 1-based experiment night for the displayed night; 0 before the run starts. */
export function experimentNightIndex(active: RitualExperiment, displayedNightKey: string): number {
  if (displayedNightKey < active.startNight) {
    return 0;
  }
  const diff = Math.round(
    (parseDay(displayedNightKey).getTime() - parseDay(active.startNight).getTime()) / 86400000
  );
  return diff + 1;
}

export function experimentDaysLeft(active: RitualExperiment, displayedNightKey: string): number {
  return Math.max(0, EXPERIMENT_NIGHTS - experimentNightIndex(active, displayedNightKey) + 1);
}

export function experimentFinished(active: RitualExperiment, displayedNightKey: string): boolean {
  return experimentNightIndex(active, displayedNightKey) > EXPERIMENT_NIGHTS;
}

export function archiveFrom(
  active: RitualExperiment,
  endNight: string,
  applied: boolean
): ExperimentArchive {
  return {
    stepKey: active.stepKey,
    direction: active.direction,
    amountMinutes: active.amountMinutes,
    startNight: active.startNight,
    endNight: endNight,
    applied: applied
  };
}

/** Newest first, capped: a local list, not an archive. */
export function withArchive(history: ExperimentArchive[], entry: ExperimentArchive): ExperimentArchive[] {
  return [entry, ...history].slice(0, 8);
}

// ArkTS bans `any`/`unknown`, so persisted JSON is decoded through explicit
// Record types with typeof-narrowed field access.
function validExperiment(value: Record<string, Object>): RitualExperiment | null {
  const stepKey = value['stepKey'];
  if (typeof stepKey !== 'string' || stepKey.length === 0) {
    return null;
  }
  const startNight = value['startNight'];
  if (typeof startNight !== 'string' || startNight.length === 0) {
    return null;
  }
  const direction = value['direction'];
  if (typeof direction !== 'string' || (direction !== 'earlier' && direction !== 'later')) {
    return null;
  }
  const amountMinutes = value['amountMinutes'];
  if (typeof amountMinutes !== 'number' || !Number.isFinite(amountMinutes) ||
    amountMinutes <= 0) {
    return null;
  }
  // Exclusion checks do not narrow Object to the literal union, so build it.
  const moved: ExperimentDirection = direction === 'later' ? 'later' : 'earlier';
  const experiment: RitualExperiment = {
    stepKey: stepKey,
    direction: moved,
    amountMinutes: amountMinutes,
    startNight: startNight
  };
  const previousOffsetMinutes = value['previousOffsetMinutes'];
  if (typeof previousOffsetMinutes === 'number' && Number.isFinite(previousOffsetMinutes)) {
    experiment.previousOffsetMinutes = previousOffsetMinutes;
  }
  return experiment;
}

export function encodeExperiment(active: RitualExperiment | null): string {
  return active === null ? '' : JSON.stringify(active);
}

export function decodeExperiment(raw: string): RitualExperiment | null {
  if (raw.length === 0) {
    return null;
  }
  try {
    const parsed = JSON.parse(raw) as Record<string, Object>;
    return validExperiment(parsed);
  } catch (error) {
    // A corrupt preference must never take the ritual screen down.
    return null;
  }
}

export function encodeHistory(history: ExperimentArchive[]): string {
  return JSON.stringify(history);
}

export function decodeHistory(raw: string): ExperimentArchive[] {
  if (raw.length === 0) {
    return [];
  }
  try {
    const parsed = JSON.parse(raw) as Object[];
    if (!Array.isArray(parsed)) {
      return [];
    }
    const result: ExperimentArchive[] = [];
    for (const item of parsed) {
      if (typeof item !== 'object' || item === null) {
        continue;
      }
      const rawItem = item as Record<string, Object>;
      const stepKey = rawItem['stepKey'];
      const endNight = rawItem['endNight'];
      if (typeof stepKey !== 'string' || typeof endNight !== 'string') {
        continue;
      }
      const amountMinutes = rawItem['amountMinutes'];
      const applied = rawItem['applied'];
      const direction = rawItem['direction'];
      const startNight = rawItem['startNight'];
      result.push({
        stepKey: stepKey,
        direction: typeof direction === 'string' && direction === 'later' ? 'later' : 'earlier',
        amountMinutes: typeof amountMinutes === 'number' ? amountMinutes : 0,
        startNight: typeof startNight === 'string' ? startNight : '',
        endNight: endNight,
        applied: applied === true
      });
    }
    return result;
  } catch (error) {
    return [];
  }
}
