import { preferences } from '@kit.ArkData';
import { common } from '@kit.AbilityKit';

export class MoonbellSettings {
  bedtimeHour: number = 21;
  bedtimeMinute: number = 30;
  wakeHour: number = 6;
  wakeMinute: number = 30;
  strictMode: boolean = true;
  diagnostics: boolean = false;
  ackedDate: string = '';
  streak: number = 0;
  /** D050: cumulative confirmed nights, only grows, never resets. */
  cumulativeNights: number = 0;
  lastPublishDate: string = '';
  borrowDate: string = '';
  borrowedTonight: number = 0;
  nightlyBudget: number = 15;
  weekStart: string = '';
  borrowedThisWeek: number = 0;
  weeklyBudget: number = 60;
  weekBorrowCount: number = 0;
  weekConfirmCount: number = 0;
  /** Daytime white space: one quiet daily nudge that uncommitted time exists. */
  whiteSpaceEnabled: boolean = false;
  whiteSpaceHour: number = 14;
  whiteSpaceMinute: number = 0;
  /** Comma-separated ritual step keys the user has switched off. */
  disabledSteps: string = '';
  /** Comma-separated key=offset overrides in minutes relative to lights-out. */
  stepOffsets: string = '';
  /** The running 7-day experiment as JSON; empty when none. */
  experimentJson: string = '';
  /** Finished experiments (newest first) as JSON. */
  experimentHistoryJson: string = '';
}

export class SettingsStore {
  private static prefs: preferences.Preferences | null = null;
  static current: MoonbellSettings = new MoonbellSettings();

  /** Synchronous read for the service card, which must answer in a single call. */
  static peek(context: common.Context): MoonbellSettings {
    const s = new MoonbellSettings();
    try {
      const store = preferences.getPreferencesSync(context, { name: 'moonbell' });
      s.bedtimeHour = store.getSync('bedtimeHour', 21) as number;
      s.bedtimeMinute = store.getSync('bedtimeMinute', 30) as number;
      s.wakeHour = store.getSync('wakeHour', 6) as number;
      s.wakeMinute = store.getSync('wakeMinute', 30) as number;
      s.ackedDate = store.getSync('ackedDate', '') as string;
      s.streak = store.getSync('streak', 0) as number;
      s.cumulativeNights = store.getSync('cumulativeNights', 0) as number;
      s.disabledSteps = store.getSync('disabledSteps', '') as string;
      s.stepOffsets = store.getSync('stepOffsets', '') as string;
    } catch (error) {
      // First launch or an unreadable store: defaults are the right fallback.
    }
    return s;
  }

  static async load(context: common.UIAbilityContext): Promise<void> {
    if (SettingsStore.prefs === null) {
      SettingsStore.prefs = await preferences.getPreferences(context, 'moonbell');
    }
    const store = SettingsStore.prefs;
    if (store === null) {
      return;
    }
    const s = SettingsStore.current;
    s.bedtimeHour = await store.get('bedtimeHour', 21) as number;
    s.bedtimeMinute = await store.get('bedtimeMinute', 30) as number;
    s.wakeHour = await store.get('wakeHour', 6) as number;
    s.wakeMinute = await store.get('wakeMinute', 30) as number;
    s.strictMode = await store.get('strictMode', true) as boolean;
    s.diagnostics = await store.get('diagnostics', false) as boolean;
    s.ackedDate = await store.get('ackedDate', '') as string;
    s.streak = await store.get('streak', 0) as number;
    s.cumulativeNights = await store.get('cumulativeNights', 0) as number;
    s.lastPublishDate = await store.get('lastPublishDate', '') as string;
    s.borrowDate = await store.get('borrowDate', '') as string;
    s.borrowedTonight = await store.get('borrowedTonight', 0) as number;
    s.nightlyBudget = await store.get('nightlyBudget', 15) as number;
    s.weekStart = await store.get('weekStart', '') as string;
    s.borrowedThisWeek = await store.get('borrowedThisWeek', 0) as number;
    s.weeklyBudget = await store.get('weeklyBudget', 60) as number;
    s.weekBorrowCount = await store.get('weekBorrowCount', 0) as number;
    s.weekConfirmCount = await store.get('weekConfirmCount', 0) as number;
    s.whiteSpaceEnabled = await store.get('whiteSpaceEnabled', false) as boolean;
    s.whiteSpaceHour = await store.get('whiteSpaceHour', 14) as number;
    s.whiteSpaceMinute = await store.get('whiteSpaceMinute', 0) as number;
    s.disabledSteps = await store.get('disabledSteps', '') as string;
    s.stepOffsets = await store.get('stepOffsets', '') as string;
    s.experimentJson = await store.get('experimentJson', '') as string;
    s.experimentHistoryJson = await store.get('experimentHistoryJson', '') as string;
  }

  static async save(context: common.UIAbilityContext): Promise<void> {
    if (SettingsStore.prefs === null) {
      SettingsStore.prefs = await preferences.getPreferences(context, 'moonbell');
    }
    const store = SettingsStore.prefs;
    if (store === null) {
      return;
    }
    const s = SettingsStore.current;
    await store.put('bedtimeHour', s.bedtimeHour);
    await store.put('bedtimeMinute', s.bedtimeMinute);
    await store.put('wakeHour', s.wakeHour);
    await store.put('wakeMinute', s.wakeMinute);
    await store.put('strictMode', s.strictMode);
    await store.put('diagnostics', s.diagnostics);
    await store.put('ackedDate', s.ackedDate);
    await store.put('streak', s.streak);
    await store.put('cumulativeNights', s.cumulativeNights);
    await store.put('lastPublishDate', s.lastPublishDate);
    await store.put('borrowDate', s.borrowDate);
    await store.put('borrowedTonight', s.borrowedTonight);
    await store.put('nightlyBudget', s.nightlyBudget);
    await store.put('weekStart', s.weekStart);
    await store.put('borrowedThisWeek', s.borrowedThisWeek);
    await store.put('weeklyBudget', s.weeklyBudget);
    await store.put('weekBorrowCount', s.weekBorrowCount);
    await store.put('weekConfirmCount', s.weekConfirmCount);
    await store.put('whiteSpaceEnabled', s.whiteSpaceEnabled);
    await store.put('whiteSpaceHour', s.whiteSpaceHour);
    await store.put('whiteSpaceMinute', s.whiteSpaceMinute);
    await store.put('disabledSteps', s.disabledSteps);
    await store.put('stepOffsets', s.stepOffsets);
    await store.put('experimentJson', s.experimentJson);
    await store.put('experimentHistoryJson', s.experimentHistoryJson);
    await store.flush();
  }
}
