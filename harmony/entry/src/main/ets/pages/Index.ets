import { common } from '@kit.AbilityKit';
import { notificationManager } from '@kit.NotificationKit';
import { window } from '@kit.ArkUI';
import { batteryInfo } from '@kit.BasicServicesKit';
import { MoonbellSettings, SettingsStore } from '../common/Settings';
import { RITUAL_STEPS, RitualStep, stepBody, stepTitle, tr } from '../common/Protocol';
import {
  bedtimeForDisplay,
  dateKey,
  formatDuration,
  isStepEnabled,
  minutesBetween,
  nextStep,
  pad2,
  setStepEnabled,
  stepOffset,
  stepTime,
  weekStartKey,
  withStepOffset,
  withoutStepOffset
} from '../common/Plan';
import { Reminders } from '../common/Reminders';
import { Diagnostics } from '../common/Diagnostics';
import { CardStore } from '../common/CardStore';
import {
  EXPERIMENT_AMOUNTS,
  EXPERIMENT_NIGHTS,
  ExperimentArchive,
  ExperimentDirection,
  RitualExperiment,
  archiveFrom,
  canExperimentStep,
  canStartExperiment,
  decodeExperiment,
  decodeHistory,
  encodeExperiment,
  encodeHistory,
  experimentNightIndex,
  experimentOffset,
  experimentStartNight,
  withArchive
} from '../common/Experiment';

interface StepRow {
  key: string;
  time: string;
  title: string;
  body: string;
  past: boolean;
  isNext: boolean;
  enabled: boolean;
  offsetMinutes: number;
  defaultOffset: number;
  /** The step the running experiment owns; the editor leaves it alone. */
  locked: boolean;
}

@Entry
@Component
struct Index {
  @State tab: number = 0;
  @State bedtimeHour: number = 21;
  @State bedtimeMinute: number = 30;
  @State wakeHour: number = 6;
  @State wakeMinute: number = 30;
  @State strictMode: boolean = true;
  @State diagnosticsEnabled: boolean = false;
  @State whiteSpaceEnabled: boolean = false;
  @State whiteSpaceHour: number = 14;
  @State whiteSpaceMinute: number = 0;
  @State streak: number = 0;
  @State cumulativeNights: number = 0;
  @State cleanTonight: boolean = false;
  @State ackedToday: boolean = false;
  @State nearBedtime: boolean = false;
  @State dateLabel: string = '';
  @State bedtimeText: string = '21:30';
  @State countdownText: string = '';
  @State nextTitle: string = '';
  @State nextTimeText: string = '';
  @State rows: StepRow[] = [];
  @State ritualRows: StepRow[] = [];
  @State reminderStatus: string = '';
  @State notificationsEnabled: boolean = false;
  @State borrowedTonight: number = 0;
  @State nightlyBudget: number = 15;
  @State borrowedThisWeek: number = 0;
  @State weeklyBudget: number = 60;
  @State weekBorrowCount: number = 0;
  @State weekConfirmCount: number = 0;
  @State logPath: string = '';
  @State logMessage: string = '';
  @State ambient: boolean = false;
  @State ambientTime: string = '';
  @State ambientDate: string = '';
  @State ambientBattery: string = '';
  @State ambientWake: string = '';
  @State ritualDone: number = 0;
  @State ritualTotal: number = 0;
  // 7-day experiment (local, opt-in, one at a time)
  @State experiment: RitualExperiment | null = null;
  @State experimentHistory: ExperimentArchive[] = [];
  @State experimentNight: number = 0;
  @State tonightDetailsOpen: boolean = false;
  @State advancedOpen: boolean = false;
  @State expandedRitualKey: string = '';
  @State historyOpen: boolean = false;
  @State experimentStartLabel: string = '';
  @State experimentStepLabel: string = '';
  @State experimentPickerOpen: boolean = false;
  @State experimentChosenKey: string = '';
  @State experimentDirection: ExperimentDirection = 'earlier';
  @State experimentAmount: number = 30;
  private timerId: number = -1;
  private pageVisible: boolean = false;
  private initialized: boolean = false;
  private saveDebounceId: number = -1;
  private experimentCacheValid: boolean = false;
  private cachedExperimentJson: string = '';
  private cachedExperiment: RitualExperiment | null = null;
  private historyCacheValid: boolean = false;
  private cachedHistoryJson: string = '';
  private cachedHistory: ExperimentArchive[] = [];

  aboutToAppear(): void {
    this.initialize();
  }

  aboutToDisappear(): void {
    this.pageVisible = false;
    this.stopTimer();
    this.flushPendingSave();
  }

  onPageShow(): void {
    this.pageVisible = true;
    if (this.initialized) {
      this.refresh();
    }
    this.startTimer();
  }

  onPageHide(): void {
    this.pageVisible = false;
    this.stopTimer();
    this.flushPendingSave();
  }

  /** All displayed values change at minute boundaries; align ticks so each minute costs one pass. */
  private startTimer(): void {
    this.stopTimer();
    this.timerId = setTimeout((): void => {
      this.timerId = -1;
      this.refresh();
      if (this.pageVisible) {
        this.startTimer();
      }
    }, this.nextTickDelay());
  }

  private stopTimer(): void {
    if (this.timerId >= 0) {
      clearTimeout(this.timerId);
      this.timerId = -1;
    }
  }

  private nextTickDelay(): number {
    const now = new Date();
    const msIntoMinute = now.getSeconds() * 1000 + now.getMilliseconds();
    return Math.max(500, 60000 - msIntoMinute);
  }

  // Back leaves bedside mode first, restoring brightness, instead of closing the app.
  onBackPress(): boolean {
    if (this.ambient) {
      this.exitAmbient();
      return true;
    }
    return false;
  }

  private async initialize(): Promise<void> {
    const context = getContext(this) as common.UIAbilityContext;
    await SettingsStore.load(context);
    this.syncFromSettings();
    this.notificationsEnabled = await notificationManager.isNotificationEnabled();
    this.logPath = Diagnostics.path(context);
    await this.ensureReminders(context);
    this.initialized = true;
    this.refresh();
  }

  private syncFromSettings(): void {
    const s = SettingsStore.current;
    this.bedtimeHour = s.bedtimeHour;
    this.bedtimeMinute = s.bedtimeMinute;
    this.wakeHour = s.wakeHour;
    this.wakeMinute = s.wakeMinute;
    this.strictMode = s.strictMode;
    this.diagnosticsEnabled = s.diagnostics;
    this.whiteSpaceEnabled = s.whiteSpaceEnabled;
    this.whiteSpaceHour = s.whiteSpaceHour;
    this.whiteSpaceMinute = s.whiteSpaceMinute;
    this.streak = s.streak;
    this.cumulativeNights = s.cumulativeNights;
    this.nightlyBudget = s.nightlyBudget;
    this.weeklyBudget = s.weeklyBudget;
  }

  private async ensureReminders(context: common.UIAbilityContext): Promise<void> {
    const today = dateKey(new Date());
    if (SettingsStore.current.lastPublishDate === today) {
      this.reminderStatus = tr('提醒已排期', 'Reminders scheduled');
      return;
    }
    const ok = await Reminders.publishAll(context, false);
    this.reminderStatus = ok
      ? tr('提醒已排期', 'Reminders scheduled')
      : tr('排期失败：请检查通知与代理提醒权限', 'Failed — check notifications & reminder permission');
  }

  private refresh(): void {
    const now = new Date();
    const s = SettingsStore.current;
    const bedtime = bedtimeForDisplay(now, s);
    this.dateLabel = `${now.getFullYear()}年${now.getMonth() + 1}月${now.getDate()}日`;
    this.ambientDate = `${now.getMonth() + 1}月${now.getDate()}日`;
    if (this.ambient) {
      const soc = batteryInfo.batterySOC;
      const status = batteryInfo.chargingStatus;
      const charging = status === batteryInfo.BatteryChargeState.ENABLE ||
        status === batteryInfo.BatteryChargeState.FULL;
      this.ambientBattery = soc >= 0 && soc <= 100
        ? (charging ? tr(`充电中 · ${soc}%`, `Charging · ${soc}%`) : `${soc}%`)
        : '';
    }
    this.ambientTime = `${pad2(now.getHours())}:${pad2(now.getMinutes())}`;
    this.bedtimeText = `${pad2(s.bedtimeHour)}:${pad2(s.bedtimeMinute)}`;
    const minutes = minutesBetween(now, bedtime);
    if (minutes > 0) {
      this.countdownText = tr(`距离熄灯 ${formatDuration(minutes)}`, `${formatDuration(minutes)} to lights-out`);
    } else {
      this.countdownText = tr('已过熄灯时间', 'Past lights-out');
    }
    if (this.ambient) {
      const inNight = s.ackedDate === dateKey(bedtime) || minutes <= 0;
      if (inNight) {
        const wake = new Date(now.getTime());
        wake.setHours(s.wakeHour, s.wakeMinute, 0, 0);
        let wakeAt = wake.getTime();
        const wallMatches = wake.getHours() === s.wakeHour && wake.getMinutes() === s.wakeMinute;
        if (!wallMatches || wakeAt <= now.getTime()) {
          // A DST fall-back repeats the wake hour and setHours picks the
          // earlier occurrence; scan the next three hours for the same wall
          // time before falling back to tomorrow.
          wakeAt = 0;
          for (let add = 15; add <= 180; add += 15) {
            const candidate = new Date(wake.getTime() + add * 60000);
            if (candidate.getHours() === s.wakeHour &&
              candidate.getMinutes() === s.wakeMinute &&
              candidate.getTime() > now.getTime()) {
              wakeAt = candidate.getTime();
              break;
            }
          }
          if (wakeAt === 0) {
            const tomorrow = new Date(now.getTime());
            tomorrow.setDate(tomorrow.getDate() + 1);
            tomorrow.setHours(s.wakeHour, s.wakeMinute, 0, 0);
            wakeAt = tomorrow.getTime();
          }
        }
        const left = Math.ceil((wakeAt - now.getTime()) / 60000);
        this.ambientWake = tr(
          `起床 ${pad2(s.wakeHour)}:${pad2(s.wakeMinute)} · 还有 ${formatDuration(left)}`,
          `Wake ${pad2(s.wakeHour)}:${pad2(s.wakeMinute)} · ${formatDuration(left)} left`
        );
      } else {
        this.ambientWake = '';
      }
    }
    const upcoming = nextStep(now, bedtime, s);
    this.nextTitle = upcoming === null ? tr('准备上床', 'Get into bed') : stepTitle(upcoming);
    this.nextTimeText = upcoming === null ? '' : this.timeText(stepTime(bedtime, stepOffset(s, upcoming)));
    const list: StepRow[] = [];
    const ritual: StepRow[] = [];
    const activeExperiment = this.decodedExperiment(s.experimentJson);
    for (let index = 0; index < RITUAL_STEPS.length; index++) {
      const step = RITUAL_STEPS[index];
      const offset = stepOffset(s, step);
      const at = stepTime(bedtime, offset);
      const enabled = isStepEnabled(s, step.key);
      const row: StepRow = {
        key: step.key,
        time: this.timeText(at),
        title: stepTitle(step),
        body: stepBody(step),
        past: at.getTime() < now.getTime(),
        isNext: upcoming !== null && upcoming.key === step.key,
        enabled: enabled,
        offsetMinutes: offset,
        defaultOffset: step.offsetMinutes,
        locked: activeExperiment !== null && activeExperiment.stepKey === step.key
      };
      ritual.push(row);
      if (enabled) {
        list.push(row);
      }
    }
    if (!this.rowsMatch(this.rows, list)) {
      this.rows = list;
    }
    if (!this.rowsMatch(this.ritualRows, ritual)) {
      this.ritualRows = ritual;
    }
    if (this.experiment !== activeExperiment) {
      this.experiment = activeExperiment;
    }
    const history = this.decodedHistory(s.experimentHistoryJson);
    if (this.experimentHistory !== history) {
      this.experimentHistory = history;
    }
    const active = this.experiment;
    if (active === null) {
      this.experimentNight = 0;
      this.experimentStartLabel = '';
      this.experimentStepLabel = '';
      if (this.experimentPickerOpen) {
        this.experimentPickerOpen = false;
      }
    } else {
      this.experimentNight = experimentNightIndex(active, dateKey(bedtime));
      this.experimentStartLabel = active.startNight;
      const step = this.stepByKey(active.stepKey);
      this.experimentStepLabel = step === undefined ? active.stepKey : stepTitle(step);
    }
    this.ackedToday = s.ackedDate === dateKey(bedtime);
    // Match Android: the in-bed button only appears near or past lights-out,
    // so a daytime tap cannot confirm a night that has not happened.
    this.nearBedtime = now.getTime() >= bedtime.getTime() - 15 * 60000;
    this.streak = s.streak;
    this.cumulativeNights = s.cumulativeNights;
    let total = 0;
    let done = 0;
    for (let index = 0; index < RITUAL_STEPS.length; index++) {
      const step = RITUAL_STEPS[index];
      if (!isStepEnabled(s, step.key)) {
        continue;
      }
      total += 1;
      if (stepTime(bedtime, stepOffset(s, step)).getTime() <= now.getTime()) {
        done += 1;
      }
    }
    this.ritualTotal = total;
    this.ritualDone = this.ackedToday ? total : done;
    const today = dateKey(bedtime);
    this.borrowedTonight = s.borrowDate === today ? s.borrowedTonight : 0;
    // A clean night: confirmed bed without borrowing time. HarmonyOS has no
    // pull-back snooze, so the borrow ledger is the whole escape-hatch set.
    this.cleanTonight = this.ackedToday && this.borrowedTonight === 0;
    const week = weekStartKey(now);
    this.borrowedThisWeek = s.weekStart === week ? s.borrowedThisWeek : 0;
    this.weekBorrowCount = s.weekStart === week ? s.weekBorrowCount : 0;
    this.weekConfirmCount = s.weekStart === week ? s.weekConfirmCount : 0;
  }

  /** Decodes once per distinct JSON string; repeated ticks with unchanged settings skip the parse. */
  private decodedExperiment(json: string): RitualExperiment | null {
    if (!this.experimentCacheValid || json !== this.cachedExperimentJson) {
      this.cachedExperimentJson = json;
      this.cachedExperiment = decodeExperiment(json);
      this.experimentCacheValid = true;
    }
    return this.cachedExperiment;
  }

  private decodedHistory(json: string): ExperimentArchive[] {
    if (!this.historyCacheValid || json !== this.cachedHistoryJson) {
      this.cachedHistoryJson = json;
      this.cachedHistory = decodeHistory(json);
      this.historyCacheValid = true;
    }
    return this.cachedHistory;
  }

  /** Skips the ForEach re-diff when the rebuilt rows carry the same values as the current ones. */
  private rowsMatch(a: StepRow[], b: StepRow[]): boolean {
    if (a.length !== b.length) {
      return false;
    }
    for (let i = 0; i < a.length; i++) {
      if (a[i].key !== b[i].key || a[i].time !== b[i].time || a[i].title !== b[i].title ||
        a[i].body !== b[i].body || a[i].past !== b[i].past || a[i].isNext !== b[i].isNext ||
        a[i].enabled !== b[i].enabled || a[i].offsetMinutes !== b[i].offsetMinutes ||
        a[i].defaultOffset !== b[i].defaultOffset || a[i].locked !== b[i].locked) {
        return false;
      }
    }
    return true;
  }

  private timeText(date: Date): string {
    return `${pad2(date.getHours())}:${pad2(date.getMinutes())}`;
  }

  private async saveSettings(): Promise<void> {
    const context = getContext(this) as common.UIAbilityContext;
    const s = SettingsStore.current;
    s.bedtimeHour = this.bedtimeHour;
    s.bedtimeMinute = this.bedtimeMinute;
    s.wakeHour = this.wakeHour;
    s.wakeMinute = this.wakeMinute;
    s.strictMode = this.strictMode;
    s.diagnostics = this.diagnosticsEnabled;
    s.whiteSpaceEnabled = this.whiteSpaceEnabled;
    s.whiteSpaceHour = this.whiteSpaceHour;
    s.whiteSpaceMinute = this.whiteSpaceMinute;
    await SettingsStore.save(context);
    const ok = await Reminders.publishAll(context, false);
    this.notificationsEnabled = await notificationManager.isNotificationEnabled();
    this.reminderStatus = ok
      ? tr('设置已保存，提醒已重排', 'Saved — reminders rescheduled')
      : tr('设置已保存，但提醒排期失败', 'Saved, but scheduling failed');
    Diagnostics.log(context, 'Settings', `saved bedtime=${this.bedtimeText} strict=${this.strictMode}`);
    CardStore.refresh(context);
    this.syncFromSettings();
    this.refresh();
  }

  private async enableNotifications(): Promise<void> {
    const context = getContext(this) as common.UIAbilityContext;
    await Reminders.requestPermission(context);
    this.notificationsEnabled = await notificationManager.isNotificationEnabled();
    if (this.notificationsEnabled) {
      await Reminders.publishAll(context, false);
      this.reminderStatus = tr('通知已开启', 'Notifications enabled');
    } else {
      this.reminderStatus = tr('通知仍未开启，提醒无法显示', 'Notifications still off');
    }
  }

  private async acknowledge(): Promise<void> {
    const context = getContext(this) as common.UIAbilityContext;
    const s = SettingsStore.current;
    const now = new Date();
    const bedtime = bedtimeForDisplay(now, s);
    const night = dateKey(bedtime);
    // Match Android's acknowledge window: reject taps more than three hours
    // before lights-out so a stray daytime tap cannot count a future night or
    // push tonight's lights-out reminder to tomorrow.
    if (now.getTime() < bedtime.getTime() - 3 * 3600 * 1000) {
      Diagnostics.log(context, 'Ack', 'rejected early tap before the bedtime window');
      return;
    }
    if (s.ackedDate !== night) {
      const previousNight = new Date(bedtime.getTime());
      previousNight.setDate(previousNight.getDate() - 1);
      s.streak = s.ackedDate === dateKey(previousNight) ? s.streak + 1 : 1;
      // D050: the cumulative count only grows — a missed night never resets it.
      s.cumulativeNights = s.cumulativeNights + 1;
      s.ackedDate = night;
      const week = weekStartKey(now);
      if (s.weekStart !== week) {
        s.weekStart = week;
        s.borrowedThisWeek = 0;
        s.weekBorrowCount = 0;
        s.weekConfirmCount = 0;
      }
      s.weekConfirmCount += 1;
    }
    await SettingsStore.save(context);
    // Only skip the next lights-out while it is still ahead: an after-midnight
    // confirmation acknowledges last night and must not swallow tonight's alarm.
    const ok = await Reminders.publishAll(context, now.getTime() < bedtime.getTime());
    Diagnostics.log(context, 'Ack', `in bed date=${night} streak=${s.streak}`);
    this.reminderStatus = ok
      ? tr('已确认就寝，今晚不再催', 'Bedtime confirmed — no more nudges tonight')
      : tr('已记录，但提醒重排失败', 'Recorded, but rescheduling failed');
    CardStore.refresh(context);
    if (this.ambient) {
      await this.applyAmbientWindow(false);
    }
    this.syncFromSettings();
    this.refresh();
  }

  private async enterAmbient(): Promise<void> {
    this.ambient = true;
    this.refresh();
    await this.applyAmbientWindow(!this.ackedToday);
    await this.applyAmbientBars(true);
  }

  private async exitAmbient(): Promise<void> {
    this.ambient = false;
    await this.applyAmbientWindow(false);
    await this.applyAmbientBars(false);
  }

  /** Bedside mode hides the status and navigation bars; leaving puts them back. */
  private async applyAmbientBars(hidden: boolean): Promise<void> {
    const context = getContext(this) as common.UIAbilityContext;
    try {
      const win = await window.getLastWindow(context);
      if (hidden) {
        await win.setWindowSystemBarEnable([]);
      } else {
        await win.setWindowSystemBarEnable(['status', 'navigation']);
      }
    } catch (error) {
      // System bars are best-effort; the dark overlay still covers the screen.
    }
  }

  /** Bedside mode dims the panel and holds it awake until the night is confirmed. */
  private async applyAmbientWindow(keepAwake: boolean): Promise<void> {
    const context = getContext(this) as common.UIAbilityContext;
    try {
      const win = await window.getLastWindow(context);
      await win.setWindowKeepScreenOn(keepAwake);
      await win.setWindowBrightness(keepAwake ? 0.15 : -1);
    } catch (error) {
      // Keep-screen-on / brightness are best-effort; the dark layout still works.
    }
  }

  private async borrowFive(): Promise<void> {
    const context = getContext(this) as common.UIAbilityContext;
    const s = SettingsStore.current;
    const now = new Date();
    const today = dateKey(bedtimeForDisplay(now, s));
    const week = weekStartKey(now);
    if (s.weekStart !== week) {
      s.weekStart = week;
      s.borrowedThisWeek = 0;
      s.weekBorrowCount = 0;
      s.weekConfirmCount = 0;
    }
    if (s.borrowDate !== today) {
      s.borrowDate = today;
      s.borrowedTonight = 0;
    }
    if (s.borrowedTonight + 5 > s.nightlyBudget || s.borrowedThisWeek + 5 > s.weeklyBudget) {
      this.reminderStatus = tr('今晚或本周的借时已到上限', 'The borrowing limit for tonight or this week has been reached');
      this.refresh();
      return;
    }
    s.borrowedTonight += 5;
    s.borrowedThisWeek += 5;
    s.weekBorrowCount += 1;
    await SettingsStore.save(context);
    Diagnostics.log(
      context,
      'Ledger',
      `borrowed 5 tonight=${s.borrowedTonight} week=${s.borrowedThisWeek}`
    );
    CardStore.refresh(context);
    this.syncFromSettings();
    this.refresh();
  }

  private persistRitual(): void {
    // The visible state updates right away from the in-memory settings.
    this.syncFromSettings();
    this.refresh();
    // Preferences reach disk starting now — a process death must not lose the
    // edit. The debounce only coalesces the expensive reminder republish
    // (cancel-all and re-create over system IPC) so rapid +/- taps settle into
    // one republish.
    this.savePreferences();
    this.scheduleRepublish();
  }

  private async savePreferences(): Promise<void> {
    const context = getContext(this) as common.UIAbilityContext;
    await SettingsStore.save(context);
  }

  private scheduleRepublish(): void {
    if (this.saveDebounceId >= 0) {
      clearTimeout(this.saveDebounceId);
    }
    this.saveDebounceId = setTimeout((): void => {
      this.saveDebounceId = -1;
      this.republishReminders();
    }, 500);
  }

  /** Flushes a pending debounced republish before the page leaves the foreground. */
  private flushPendingSave(): void {
    if (this.saveDebounceId >= 0) {
      clearTimeout(this.saveDebounceId);
      this.saveDebounceId = -1;
      this.republishReminders();
    }
  }

  private async republishReminders(): Promise<void> {
    const context = getContext(this) as common.UIAbilityContext;
    const now = new Date();
    const s = SettingsStore.current;
    const bedtime = bedtimeForDisplay(now, s);
    // The same rule the confirm tap uses: an acknowledged evening has no
    // lights-out reminder left to re-arm, even when a late debounce publishes.
    const skipTonight = s.ackedDate === dateKey(bedtime) && now.getTime() < bedtime.getTime();
    const ok = await Reminders.publishAll(context, skipTonight);
    this.reminderStatus = ok
      ? tr('仪式已更新，提醒已重排', 'Ritual updated — reminders rescheduled')
      : tr('仪式已保存，但提醒排期失败', 'Saved, but scheduling failed');
    CardStore.refresh(context);
  }

  private async toggleStep(key: string, enabled: boolean): Promise<void> {
    // The running experiment owns its step for the seven nights.
    if (this.experiment !== null && this.experiment.stepKey === key) {
      return;
    }
    const context = getContext(this) as common.UIAbilityContext;
    setStepEnabled(SettingsStore.current, key, enabled);
    Diagnostics.log(context, 'Ritual', `step ${key} enabled=${enabled}`);
    this.persistRitual();
  }

  private async shiftStep(key: string, delta: number): Promise<void> {
    if (this.experiment !== null && this.experiment.stepKey === key) {
      return;
    }
    const s = SettingsStore.current;
    for (let index = 0; index < RITUAL_STEPS.length; index++) {
      const step = RITUAL_STEPS[index];
      if (step.key !== key) {
        continue;
      }
      const current = stepOffset(s, step);
      // Same absolute bound as the phone editor (RitualScreen.kt coerces to
      // -720..-5): a step near lights-out must never land at or past it.
      const next = Math.min(
        -5,
        Math.max(
          step.offsetMinutes - 60,
          Math.min(step.offsetMinutes + 60, current + delta)
        )
      );
      s.stepOffsets = withStepOffset(s.stepOffsets, key, next);
      break;
    }
    this.persistRitual();
  }

  private async resetStep(key: string): Promise<void> {
    if (this.experiment !== null && this.experiment.stepKey === key) {
      return;
    }
    SettingsStore.current.stepOffsets =
      withoutStepOffset(SettingsStore.current.stepOffsets, key);
    this.persistRitual();
  }

  // --- 7-day experiment ----------------------------------------------------

  private stepByKey(key: string): RitualStep | undefined {
    for (let index = 0; index < RITUAL_STEPS.length; index++) {
      if (RITUAL_STEPS[index].key === key) {
        return RITUAL_STEPS[index];
      }
    }
    return undefined;
  }

  private openExperimentPicker(): void {
    this.experimentChosenKey = '';
    this.experimentDirection = 'earlier';
    this.experimentAmount = 30;
    this.experimentPickerOpen = true;
  }

  private chooseExperimentStep(key: string, label: string): void {
    this.experimentChosenKey = key;
    this.experimentStepLabel = label;
  }

  private async startExperiment(): Promise<void> {
    const s = SettingsStore.current;
    const key = this.experimentChosenKey;
    const step = this.stepByKey(key);
    if (step === undefined || !canStartExperiment(this.experiment)) {
      return;
    }
    const context = getContext(this) as common.UIAbilityContext;
    const now = new Date();
    const active: RitualExperiment = {
      stepKey: key,
      direction: this.experimentDirection,
      amountMinutes: this.experimentAmount,
      // A run started after lights-out counts from the next evening, never
      // from a night that has already happened.
      startNight: experimentStartNight(now, bedtimeForDisplay(now, s))
    };
    // The run moves the step from where it stands now, and remembers the
    // user's own offset so an un-keep puts exactly that back.
    const currentOffset = stepOffset(s, step);
    if (currentOffset !== step.offsetMinutes) {
      active.previousOffsetMinutes = currentOffset;
    }
    // The step must be on: a moved toggle nobody hears would fake 7 nights.
    setStepEnabled(s, key, true);
    s.stepOffsets = withStepOffset(
      s.stepOffsets,
      key,
      experimentOffset(step.offsetMinutes, currentOffset, active.direction, active.amountMinutes)
    );
    s.experimentJson = encodeExperiment(active);
    this.experimentPickerOpen = false;
    Diagnostics.log(context, 'Experiment', `start ${key} ${active.direction} ${active.amountMinutes}m`);
    this.persistRitual();
  }

  private async finishExperiment(applied: boolean): Promise<void> {
    const s = SettingsStore.current;
    const active = this.experiment;
    if (active === null) {
      return;
    }
    const context = getContext(this) as common.UIAbilityContext;
    const endNight = dateKey(bedtimeForDisplay(new Date(), s));
    if (!applied) {
      const previous = active.previousOffsetMinutes;
      // A pre-fix stored offset can sit past lights-out; restoring must not
      // resurrect it, so the same absolute bound applies here too.
      s.stepOffsets = previous === undefined
        ? withoutStepOffset(s.stepOffsets, active.stepKey)
        : withStepOffset(s.stepOffsets, active.stepKey, Math.min(-5, previous));
    }
    s.experimentHistoryJson = encodeHistory(
      withArchive(this.decodedHistory(s.experimentHistoryJson), archiveFrom(active, endNight, applied))
    );
    s.experimentJson = encodeExperiment(null);
    Diagnostics.log(context, 'Experiment', `end ${active.stepKey} applied=${applied}`);
    this.persistRitual();
  }

  private experimentLineText(): string {
    const active = this.experiment;
    if (active === null) {
      return '';
    }
    const night = this.experimentNight;
    const step = this.experimentStepLabel;
    const arrow = active.direction === 'earlier'
      ? tr('提前', 'earlier')
      : tr('推迟', 'later');
    if (night > EXPERIMENT_NIGHTS) {
      return tr(
        `7 天实验已结束 · ${step} ${arrow} ${active.amountMinutes} 分钟 · 去保留或恢复`,
        `7-day experiment over · ${step} ${arrow} ${active.amountMinutes} min · keep or restore`
      );
    }
    if (night <= 0) {
      return tr(
        `实验中 · ${step} ${arrow} ${active.amountMinutes} 分钟 · 明天开始`,
        `Experiment set · ${step} ${arrow} ${active.amountMinutes} min · starts tomorrow`
      );
    }
    return tr(
      `实验中 · ${step} ${arrow} ${active.amountMinutes} 分钟 · 第 ${night}/${EXPERIMENT_NIGHTS} 晚`,
      `Experiment · ${step} ${arrow} ${active.amountMinutes} min · night ${night}/${EXPERIMENT_NIGHTS}`
    );
  }

  /** Re-runs an archived experiment: same step, direction and amount, a fresh honest start night. */
  private async repeatExperiment(entry: ExperimentArchive): Promise<void> {
    const s = SettingsStore.current;
    const step = this.stepByKey(entry.stepKey);
    if (step === undefined || !canStartExperiment(this.experiment)) {
      return;
    }
    // The step must still be on; a switched-off step cannot repeat.
    if (!isStepEnabled(s, entry.stepKey)) {
      return;
    }
    const context = getContext(this) as common.UIAbilityContext;
    const now = new Date();
    const active: RitualExperiment = {
      stepKey: entry.stepKey,
      direction: entry.direction,
      amountMinutes: entry.amountMinutes,
      startNight: experimentStartNight(now, bedtimeForDisplay(now, s))
    };
    // Same honesty as a fresh start: move from where the step stands now and
    // remember the user's own offset so an un-keep puts exactly that back.
    const currentOffset = stepOffset(s, step);
    if (currentOffset !== step.offsetMinutes) {
      active.previousOffsetMinutes = currentOffset;
    }
    s.stepOffsets = withStepOffset(
      s.stepOffsets,
      entry.stepKey,
      experimentOffset(step.offsetMinutes, currentOffset, entry.direction, entry.amountMinutes)
    );
    s.experimentJson = encodeExperiment(active);
    // Flip the visible state synchronously: the persists below await native
    // calls, and a second tap in that window would stack another run.
    this.experimentPickerOpen = false;
    this.experiment = active;
    Diagnostics.log(context, 'Experiment', `repeat ${entry.stepKey} ${entry.direction} ${entry.amountMinutes}m`);
    this.persistRitual();
  }

  private canRepeatExperiment(entry: ExperimentArchive): boolean {
    // The step must still exist in the protocol and be switched on, and no
    // other run may be in flight.
    return this.stepByKey(entry.stepKey) !== undefined
      && canStartExperiment(this.experiment)
      && isStepEnabled(SettingsStore.current, entry.stepKey);
  }

  private async clearExperimentHistory(): Promise<void> {
    SettingsStore.current.experimentHistoryJson = encodeHistory([]);
    this.experimentHistory = [];
    this.historyOpen = false;
    const context = getContext(this) as common.UIAbilityContext;
    Diagnostics.log(context, 'Experiment', 'history cleared');
    this.persistRitual();
  }

  private historyEntryLabel(entry: ExperimentArchive): string {
    const step = this.stepByKey(entry.stepKey);
    const title = step === undefined ? entry.stepKey : stepTitle(step);
    const arrow = entry.direction === 'earlier'
      ? tr('提前', 'earlier')
      : tr('推迟', 'later');
    const outcome = entry.applied
      ? tr('已保留', 'kept')
      : tr('已恢复', 'restored');
    return tr(
      `${entry.startNight} 起 · ${title} ${arrow} ${entry.amountMinutes} 分钟 · ${outcome}`,
      `from ${entry.startNight} · ${title} ${arrow} ${entry.amountMinutes} min · ${outcome}`
    );
  }

  private async shareLog(): Promise<void> {
    const context = getContext(this) as common.UIAbilityContext;
    const shared = await Diagnostics.share(context);
    this.logMessage = shared
      ? tr('已打开系统分享面板', 'Share sheet opened')
      : tr('暂无日志：先开启采集并操作一会儿', 'No log yet — enable collection and use the app first');
  }

  private clearLog(): void {
    const context = getContext(this) as common.UIAbilityContext;
    Diagnostics.clear(context);
    this.logMessage = tr('日志已清空', 'Log cleared');
  }

  private offsetLabel(row: StepRow): string {
    const diff = row.offsetMinutes - row.defaultOffset;
    if (diff === 0) {
      return tr('默认时间', 'Default time');
    }
    const sign = diff > 0 ? '+' : '';
    return tr(`偏移 ${sign}${diff} 分钟`, `Offset ${sign}${diff} min`);
  }

  @Builder
  private TopBar() {
    Row() {
      Column() {
        Text(tr('晚钟', 'Moonbell'))
          .fontSize(24)
          .fontWeight(FontWeight.Bold)
          .fontColor('#F5F3FF')
        Text(tr('收好今天，安心入睡', 'Wind down. Lights out. Sleep.'))
          .fontSize(12)
          .fontColor('#A9A5CC')
          .margin({ top: 2 })
      }
      .alignItems(HorizontalAlign.Start)
      Blank()
      if (this.cumulativeNights > 0) {
        Row() {
          Text('🌙').fontSize(13)
          Text(tr(`累计确认 ${this.cumulativeNights} 晚`, `${this.cumulativeNights} nights confirmed`))
            .fontSize(11)
            .fontColor('#A9A5CC')
            .margin({ left: 4 })
        }
        .padding({ left: 12, right: 12, top: 7, bottom: 7 })
        .borderRadius(20)
        .backgroundColor('#14FFFFFF')
      }
    }
    .width('100%')
    .padding({ left: 20, right: 20, top: 14, bottom: 8 })
  }

  @Builder
  private Tonight() {
    Column({ space: 14 }) {
      Column({ space: 10 }) {
        Image($r('app.media.moon')).width(96).height(96)
        Text(this.bedtimeText)
          .fontSize(62)
          .fontWeight(FontWeight.Lighter)
          .fontColor('#F5F3FF')
        Text(tr('熄灯', 'LIGHTS OUT'))
          .fontSize(11)
          .letterSpacing(2)
          .fontColor('#A9A5CC')
        Text(this.countdownText)
          .fontSize(14)
          .fontColor('#F7E8C2')
        Row() {
          Text(tr('仪式进度', 'Ritual progress')).fontSize(10).fontColor('#6E6A93')
          Blank()
          Text(`${this.ritualDone}/${this.ritualTotal}`)
            .fontSize(10)
            .fontColor(this.ritualDone >= this.ritualTotal ? '#69E6B1' : '#A9A5CC')
        }
        .width('86%')
        Progress({ value: this.ritualDone, total: Math.max(1, this.ritualTotal), type: ProgressType.Linear })
          .width('86%')
          .height(8)
          .color(this.ritualDone >= this.ritualTotal ? '#69E6B1' : '#F7E8C2')
          .backgroundColor('#22FFFFFF')
          .style({ strokeWidth: 3 })
        Text(tr(
          `睡眠窗口 ${this.bedtimeText} → ${pad2(this.wakeHour)}:${pad2(this.wakeMinute)}`,
          `Sleep window ${this.bedtimeText} → ${pad2(this.wakeHour)}:${pad2(this.wakeMinute)}`
        ))
        .fontSize(11)
        .fontColor('#6E6A93')
      }
      .width('100%')
      .padding({ top: 22, bottom: 22 })
      .borderRadius(30)
      .backgroundColor('#14FFFFFF')
      .border({ width: 1, color: '#2EFFFFFF' })

      // Experiment status: the line Android shows on Tonight, tapping jumps to the ritual.
      if (this.experiment !== null) {
        Row() {
          Text(this.experimentLineText())
            .fontSize(11)
            .fontColor('#F7E8C2')
            .layoutWeight(1)
            .maxLines(1)
          Text(tr('查看', 'View'))
            .fontSize(11)
            .fontColor('#6E6A93')
        }
        .width('100%')
        .padding({ left: 16, right: 16, top: 10, bottom: 10 })
        .borderRadius(16)
        .backgroundColor('#12FFFFFF')
        .onClick((): void => {
          this.tab = 1;
        })
      }

      Row() {
        Column() {
          Text(tr('下一项', 'NEXT UP')).fontSize(10).letterSpacing(1).fontColor('#6E6A93')
          Text(this.nextTitle).fontSize(17).fontColor('#F5F3FF').margin({ top: 3 })
        }
        .alignItems(HorizontalAlign.Start)
        Blank()
        Column() {
          Text(this.nextTimeText).fontSize(16).fontColor('#F7E8C2')
          Text(this.countdownText).fontSize(10).fontColor('#6E6A93')
        }
        .alignItems(HorizontalAlign.End)
      }
      .width('100%')
      .padding(16)
      .borderRadius(22)
      .backgroundColor('#14FFFFFF')

      Text(this.dateLabel).fontSize(12).fontColor('#6E6A93').width('100%')

      ForEach(this.rows, (row: StepRow) => {
        this.TimelineRow(row)
      }, (row: StepRow) => row.key)

      if (!this.ackedToday && this.nearBedtime) {
        Button(tr('确认就寝', 'Confirm bedtime'))
          .width('100%')
          .height(52)
          .borderRadius(26)
          .backgroundColor('#8B7CF6')
          .fontColor('#0B0A18')
          .fontSize(17)
          .fontWeight(FontWeight.Bold)
          .onClick((): void => {
            this.acknowledge();
          })
      } else {
        Text(this.cleanTonight
          ? tr('今晚没借时，自己走到的。', 'No borrowed time tonight — you got here on your own.')
          : tr('晚安。明早见。', 'Good night. See you in the morning.'))
          .width('100%')
          .textAlign(TextAlign.Center)
          .fontSize(14)
          .fontColor('#69E6B1')
          .padding(12)
      }

      // The nightly extras live behind one tap, so the glance stays clean:
      // one row summarises them, and the full cards open on demand.
      Row() {
        Text(tr('今晚', 'Tonight')).fontSize(13).fontColor('#F5F3FF')
        Text(tr(
          `今晚已用 ${this.borrowedTonight} · 本周已用 ${this.borrowedThisWeek}`,
          `${this.borrowedTonight} min used tonight · ${this.borrowedThisWeek} min used this week`
        ))
        .fontSize(11)
        .fontColor('#6E6A93')
        .layoutWeight(1)
        .maxLines(1)
        .textAlign(TextAlign.End)
        .margin({ right: 8 })
        Text(this.tonightDetailsOpen ? tr('收起', 'Less') : tr('展开', 'More'))
          .fontSize(11)
          .fontColor('#F7E8C2')
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 12, bottom: 12 })
      .borderRadius(16)
      .backgroundColor('#0EFFFFFF')
      .onClick((): void => {
        this.tonightDetailsOpen = !this.tonightDetailsOpen;
      })

      if (this.tonightDetailsOpen) {
      Column({ space: 8 }) {
        Row() {
          Text(tr('借时额度', 'Snooze budget')).fontSize(14).fontColor('#F5F3FF')
          Blank()
          Text(tr(`每周上限 ${this.weeklyBudget} 分钟`, `${this.weeklyBudget} min/week`))
            .fontSize(11)
            .fontColor('#6E6A93')
        }
        Text(tr(
          `今晚已用 ${this.borrowedTonight} 分钟 · 本周已用 ${this.borrowedThisWeek} 分钟`,
          `${this.borrowedTonight} min used tonight · ${this.borrowedThisWeek} min this week`
        ))
        .fontSize(12)
        .fontColor('#F7E8C2')
        Row() {
          Button(tr('借 5 分钟', 'Borrow 5 min'))
            .backgroundColor('#22FFFFFF')
            .fontColor('#F5F3FF')
            .fontSize(13)
            .height(38)
            .borderRadius(19)
            .onClick((): void => {
              this.borrowFive();
            })
          Blank()
          Text(this.reminderStatus).fontSize(11).fontColor('#6E6A93').maxLines(1)
        }
      }
      .width('100%')
      .padding(14)
      .borderRadius(22)
      .backgroundColor('#10FFFFFF')

      Column({ space: 6 }) {
        Row() {
          Column() {
            Text(tr('床头模式', 'Bedside clock')).fontSize(14).fontColor('#F5F3FF')
            Text(tr(
              '屏幕常亮的大时钟、熄灯倒计时和下一项仪式；确认就寝后不再常亮。',
              'A big always-on clock with the countdown and next step; screen-on ends after you confirm.'
            ))
            .fontSize(11)
            .fontColor('#6E6A93')
            .margin({ top: 2 })
          }
          .layoutWeight(1)
          .alignItems(HorizontalAlign.Start)
          Button(tr('打开', 'Open'))
            .height(34)
            .fontSize(12)
            .borderRadius(17)
            .backgroundColor('#22FFFFFF')
            .fontColor('#F5F3FF')
            .onClick((): void => {
              this.enterAmbient();
            })
        }
        .width('100%')
      }
      .width('100%')
      .padding(14)
      .borderRadius(22)
      .backgroundColor('#10FFFFFF')

      if (this.weekBorrowCount > 0 || this.weekConfirmCount > 0) {
        Column({ space: 4 }) {
          Text(tr('本周回顾', 'This week')).fontSize(13).fontColor('#F5F3FF')
          Text(tr(
            `借时 ${this.weekBorrowCount} 次 · ${this.borrowedThisWeek} 分钟 · 确认 ${this.weekConfirmCount} 晚`,
            `${this.weekBorrowCount} borrows · ${this.borrowedThisWeek} min · ${this.weekConfirmCount} nights confirmed`
          ))
          .fontSize(11)
          .fontColor('#A9A5CC')
        }
        .width('100%')
        .padding(14)
        .borderRadius(22)
        .backgroundColor('#0EFFFFFF')
        .alignItems(HorizontalAlign.Start)
      }
      }
    }
    .width('100%')
  }

  @Builder
  private TimelineRow(row: StepRow) {
    Row() {
      Text(row.time).fontSize(11).fontColor('#6E6A93').width(52)
      Column() {
        Text(row.title)
          .fontSize(14)
          .fontColor(row.past ? '#6E6A93' : '#F5F3FF')
        Text(row.body)
          .fontSize(11)
          .fontColor('#6E6A93')
          .maxLines(2)
          .margin({ top: 2 })
      }
      .alignItems(HorizontalAlign.Start)
      .layoutWeight(1)
      if (row.isNext) {
        Text('●').fontSize(10).fontColor('#F7E8C2')
      }
    }
    .width('100%')
    .padding({ left: 12, right: 12, top: 10, bottom: 10 })
    .borderRadius(18)
    .backgroundColor(row.isNext ? '#1FFFFFFF' : '#0EFFFFFF')
  }

  @Builder
  private Ritual() {
    Column({ space: 12 }) {
      Text(tr('你的睡前仪式', 'Your wind-down ritual'))
        .fontSize(28)
        .fontColor('#F5F3FF')
        .width('100%')
      Text(tr(
        '每一步都从熄灯时间倒推而来。可以关掉不需要的步骤，或把时间前后移动 15 分钟。',
        'Every step is timed backwards from lights-out. Turn off what you do not need, or move a step by 15 minutes.'
      ))
      .fontSize(13)
      .fontColor('#A9A5CC')
      .width('100%')
      // 7-day single-variable experiment, mirroring the Android ritual editor.
      if (this.experiment === null && !this.experimentPickerOpen) {
        Column({ space: 6 }) {
          Text(tr('7 天单变量实验', '7-day experiment')).fontSize(14).fontColor('#F5F3FF')
          Text(tr(
            '选一个步骤，把它提前或推迟，连做七晚，再决定保留还是恢复。实验期间这一步被锁定。',
            'Move one step earlier or later for seven nights, then keep it or restore it. The step is locked while it runs.'
          ))
          .fontSize(11)
          .fontColor('#6E6A93')
          Button(tr('开始一个实验', 'Start an experiment'))
            .height(36)
            .fontSize(13)
            .fontColor('#F5F3FF')
            .backgroundColor('#22FFFFFF')
            .borderRadius(18)
            .onClick((): void => {
              this.openExperimentPicker();
            })
        }
        .width('100%')
        .padding(16)
        .borderRadius(22)
        .backgroundColor('#12FFFFFF')
        .alignItems(HorizontalAlign.Start)
      }

      if (this.experimentPickerOpen) {
        Column({ space: 10 }) {
          Text(tr('选择要移动的步骤', 'Step to move')).fontSize(13).fontColor('#6E6A93')
          ForEach(
            this.ritualRows.filter((row: StepRow) => row.enabled && canExperimentStep(row.key, null)),
            (row: StepRow) => {
              Button(`${row.title}`)
                .width('100%')
                .height(38)
                .fontSize(13)
                .fontColor(this.experimentChosenKey === row.key ? '#0B0E1E' : '#F5F3FF')
                .backgroundColor(this.experimentChosenKey === row.key ? '#F7E8C2' : '#1AFFFFFF')
                .borderRadius(14)
                .onClick((): void => {
                  this.chooseExperimentStep(row.key, row.title);
                })
            }
          )
          if (this.experimentChosenKey.length > 0) {
          Row({ space: 8 }) {
            Text(tr('方向', 'Direction')).fontSize(13).fontColor('#6E6A93')
            Blank()
            Button(tr('提前', 'Earlier'))
              .height(32)
              .fontSize(12)
              .fontColor(this.experimentDirection === 'earlier' ? '#0B0E1E' : '#F5F3FF')
              .backgroundColor(this.experimentDirection === 'earlier' ? '#F7E8C2' : '#1AFFFFFF')
              .borderRadius(16)
              .onClick((): void => {
                this.experimentDirection = 'earlier';
              })
            Button(tr('推迟', 'Later'))
              .height(32)
              .fontSize(12)
              .fontColor(this.experimentDirection === 'later' ? '#0B0E1E' : '#F5F3FF')
              .backgroundColor(this.experimentDirection === 'later' ? '#F7E8C2' : '#1AFFFFFF')
              .borderRadius(16)
              .onClick((): void => {
                this.experimentDirection = 'later';
              })
          }
          .width('100%')
          Row({ space: 8 }) {
            Text(tr('幅度', 'Amount')).fontSize(13).fontColor('#6E6A93')
            Blank()
            ForEach(EXPERIMENT_AMOUNTS, (amount: number) => {
              Button(tr(`${amount} 分钟`, `${amount} min`))
                .height(32)
                .fontSize(12)
                .fontColor(this.experimentAmount === amount ? '#0B0E1E' : '#F5F3FF')
                .backgroundColor(this.experimentAmount === amount ? '#F7E8C2' : '#1AFFFFFF')
                .borderRadius(16)
                .onClick((): void => {
                  this.experimentAmount = amount;
                })
            })
          }
          .width('100%')
          Row({ space: 8 }) {
            Button(tr('取消', 'Cancel'))
              .layoutWeight(1)
              .height(38)
              .fontSize(13)
              .fontColor('#F5F3FF')
              .backgroundColor('#00000000')
              .onClick((): void => {
                this.experimentPickerOpen = false;
              })
            Button(tr('开始 7 晚', 'Start 7 nights'))
              .layoutWeight(1)
              .height(38)
              .fontSize(13)
              .fontColor('#0B0E1E')
              .backgroundColor('#F7E8C2')
              .onClick((): void => {
                this.startExperiment();
              })
          }
          .width('100%')
          }
        }
        .width('100%')
        .padding(16)
        .borderRadius(22)
        .backgroundColor('#12FFFFFF')
        .alignItems(HorizontalAlign.Start)
      }

      if (this.experiment !== null) {
        Column({ space: 6 }) {
          Text(this.experimentLineText())
            .fontSize(13)
            .fontColor('#F7E8C2')
          if (this.experimentNight > EXPERIMENT_NIGHTS) {
            Text(tr(
              '七晚已记满。保留这一步的新时间，或恢复到实验前。',
              'Seven nights are in. Keep the tested time, or restore the original.'
            ))
            .fontSize(11)
            .fontColor('#6E6A93')
            Row({ space: 8 }) {
              Button(tr('保留新时间', 'Keep it'))
                .layoutWeight(1)
                .height(36)
                .fontSize(13)
                .fontColor('#0B0E1E')
                .backgroundColor('#F7E8C2')
                .borderRadius(18)
                .onClick((): void => {
                  this.finishExperiment(true);
                })
              Button(tr('恢复原时间', 'Restore'))
                .layoutWeight(1)
                .height(36)
                .fontSize(13)
                .fontColor('#F5F3FF')
                .backgroundColor('#22FFFFFF')
                .borderRadius(18)
                .onClick((): void => {
                  this.finishExperiment(false);
                })
            }
            .width('100%')
          } else {
            Text(tr(
              `实验期间这一步被锁定，第 1 晚从 ${this.experimentStartLabel} 算起。`,
              `Locked while it runs; night 1 counts from ${this.experimentStartLabel}.`
            ))
            .fontSize(11)
            .fontColor('#6E6A93')
            Button(tr('提前结束', 'End early'))
              .height(34)
              .fontSize(12)
              .fontColor('#F5F3FF')
              .backgroundColor('#1AFFFFFF')
              .borderRadius(17)
              .onClick((): void => {
                this.finishExperiment(false);
              })
          }
        }
        .width('100%')
        .padding(16)
        .borderRadius(22)
        .backgroundColor('#12FFFFFF')
        .alignItems(HorizontalAlign.Start)
      }

      // Finished experiments: a folded row, same interaction language as the
      // Tonight and Advanced folds. One tap repeats, one clears.
      if (this.experimentHistory.length > 0) {
        Row() {
          Text(tr(`实验记录（${this.experimentHistory.length}）`, `Experiments (${this.experimentHistory.length})`))
            .fontSize(13)
            .fontColor('#F5F3FF')
          Blank()
          Text(this.historyOpen ? tr('收起', 'Hide') : tr('展开', 'Show'))
            .fontSize(11)
            .fontColor('#F7E8C2')
        }
        .width('100%')
        .padding({ left: 16, right: 16, top: 12, bottom: 12 })
        .borderRadius(16)
        .backgroundColor('#0EFFFFFF')
        .onClick((): void => {
          this.historyOpen = !this.historyOpen;
        })

        if (this.historyOpen) {
          Column({ space: 8 }) {
            ForEach(this.experimentHistory, (entry: ExperimentArchive) => {
              Row() {
                Text(this.historyEntryLabel(entry))
                  .fontSize(11)
                  .fontColor('#A9A5CC')
                  .layoutWeight(1)
                // No dead button: a repeat needs an idle experiment slot and
                // a step that is still switched on.
                if (this.canRepeatExperiment(entry)) {
                  Button(tr('再跑一次', 'Repeat'))
                    .height(30)
                    .fontSize(11)
                    .fontColor('#0B0E1E')
                    .backgroundColor('#F7E8C2')
                    .borderRadius(15)
                    .onClick((): void => {
                      this.repeatExperiment(entry);
                    })
                }
              }
              .width('100%')
            }, (entry: ExperimentArchive, index: number) => `${entry.stepKey}-${entry.startNight}-${index}-${this.canRepeatExperiment(entry) ? 'on' : 'off'}`)
            Button(tr('清空记录', 'Clear'))
              .width('100%')
              .height(34)
              .fontSize(12)
              .fontColor('#A9A5CC')
              .backgroundColor('#14FFFFFF')
              .borderRadius(17)
              .onClick((): void => {
                this.clearExperimentHistory();
              })
          }
          .width('100%')
          .padding(14)
          .borderRadius(22)
          .backgroundColor('#10FFFFFF')
          .alignItems(HorizontalAlign.Start)
        }
      }

      ForEach(this.ritualRows, (row: StepRow) => {
        Column({ space: 8 }) {
          Row() {
            Column() {
              Row() {
                Text(row.time).fontSize(11).fontColor('#6E6A93').width(52)
                Text(row.title)
                  .fontSize(15)
                  .fontColor(row.enabled ? '#F5F3FF' : '#6E6A93')
                  .layoutWeight(1)
              }
              .width('100%')
              Text(row.body)
                .fontSize(12)
                .fontColor(row.enabled ? '#A9A5CC' : '#514E6E')
                .margin({ top: 4, left: 52 })
                .width('100%')
            }
            .layoutWeight(1)
            .alignItems(HorizontalAlign.Start)
            .onClick((): void => {
              this.expandedRitualKey = this.expandedRitualKey === row.key ? '' : row.key;
            })

            if (row.key !== 'lightsout') {
              Toggle({ type: ToggleType.Switch, isOn: row.enabled })
                .enabled(!row.locked)
                .onChange((isOn: boolean): void => {
                  this.toggleStep(row.key, isOn);
                })
            }
          }
          .width('100%')

          if (this.expandedRitualKey === row.key && row.key !== 'lightsout' && row.enabled && !row.locked) {
            Row({ space: 6 }) {
              Text(this.offsetLabel(row))
                .fontSize(10)
                .fontColor('#6E6A93')
              Blank()
              Button('−15')
                .height(28)
                .fontSize(11)
                .fontColor('#F5F3FF')
                .backgroundColor('#1AFFFFFF')
                .enabled(row.offsetMinutes > row.defaultOffset - 60)
                .onClick((): void => {
                  this.shiftStep(row.key, -15);
                })
              Button('+15')
                .height(28)
                .fontSize(11)
                .fontColor('#F5F3FF')
                .backgroundColor('#1AFFFFFF')
                .enabled(row.offsetMinutes < row.defaultOffset + 60)
                .onClick((): void => {
                  this.shiftStep(row.key, 15);
                })
              if (row.offsetMinutes !== row.defaultOffset) {
                Button(tr('恢复', 'Reset'))
                  .height(28)
                  .fontSize(11)
                  .fontColor('#F7E8C2')
                  .backgroundColor('#00000000')
                  .onClick((): void => {
                    this.resetStep(row.key);
                  })
              }
            }
            .width('100%')
          }
        }
        .width('100%')
        .padding(14)
        .borderRadius(20)
        .backgroundColor(row.enabled ? '#12FFFFFF' : '#0AFFFFFF')
      }, (row: StepRow) => row.key)
    }
    .width('100%')
  }

  @Builder
  private SettingsPage() {
    Column({ space: 12 }) {
      Text(tr('设置', 'Settings')).fontSize(28).fontColor('#F5F3FF').width('100%')

      Column({ space: 6 }) {
        Text(tr('就寝时间', 'Bedtime')).fontSize(14).fontColor('#F5F3FF')
        TimePicker({ selected: new Date(2024, 0, 1, this.bedtimeHour, this.bedtimeMinute) })
          .useMilitaryTime(true)
          .onChange((value: TimePickerResult): void => {
            this.bedtimeHour = value.hour;
            this.bedtimeMinute = value.minute;
          })
      }
      .width('100%')
      .padding(16)
      .borderRadius(22)
      .backgroundColor('#12FFFFFF')
      .alignItems(HorizontalAlign.Start)

      Column({ space: 6 }) {
        Text(tr('起床时间', 'Wake-up time')).fontSize(14).fontColor('#F5F3FF')
        TimePicker({ selected: new Date(2024, 0, 1, this.wakeHour, this.wakeMinute) })
          .useMilitaryTime(true)
          .onChange((value: TimePickerResult): void => {
            this.wakeHour = value.hour;
            this.wakeMinute = value.minute;
          })
      }
      .width('100%')
      .padding(16)
      .borderRadius(22)
      .backgroundColor('#12FFFFFF')
      .alignItems(HorizontalAlign.Start)

      Row() {
        Text(tr('严格模式（闹钟级提醒）', 'Strict reminder (alarm channel)')).fontSize(14).fontColor('#F5F3FF')
        Blank()
        Toggle({ type: ToggleType.Switch, isOn: this.strictMode })
          .onChange((isOn: boolean): void => {
            this.strictMode = isOn;
          })
      }
      .width('100%')
      .padding(16)
      .borderRadius(22)
      .backgroundColor('#12FFFFFF')

      Row() {
        Column() {
          Text(tr('白天白空间', 'Daytime white space')).fontSize(14).fontColor('#F5F3FF')
          Text(tr(
            '每天一条安静的提醒：拿回真正属于你的 20 分钟。',
            'One quiet daily nudge: take 20 minutes that are genuinely yours.'
          ))
          .fontSize(11)
          .fontColor('#6E6A93')
          .margin({ top: 2 })
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Start)
        Toggle({ type: ToggleType.Switch, isOn: this.whiteSpaceEnabled })
          .onChange((isOn: boolean): void => {
            this.whiteSpaceEnabled = isOn;
          })
      }
      .width('100%')
      .padding(16)
      .borderRadius(22)
      .backgroundColor('#12FFFFFF')

      if (this.whiteSpaceEnabled) {
        Column({ space: 6 }) {
          Text(tr('提醒时间', 'Nudge time')).fontSize(14).fontColor('#F5F3FF')
          TimePicker({ selected: new Date(2024, 0, 1, this.whiteSpaceHour, this.whiteSpaceMinute) })
            .useMilitaryTime(true)
            .onChange((value: TimePickerResult): void => {
              this.whiteSpaceHour = value.hour;
              this.whiteSpaceMinute = value.minute;
            })
        }
        .width('100%')
        .padding(16)
        .borderRadius(22)
        .backgroundColor('#12FFFFFF')
        .alignItems(HorizontalAlign.Start)
      }

      // The advanced section stays folded by default: the glance shows
      // schedule and strict mode only.
      Row() {
        Text(tr('高级', 'Advanced')).fontSize(13).fontColor('#F5F3FF')
        Blank()
        Text(this.advancedOpen ? tr('收起', 'Hide') : tr('展开', 'Show'))
          .fontSize(11)
          .fontColor('#F7E8C2')
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 12, bottom: 12 })
      .borderRadius(16)
      .backgroundColor('#0EFFFFFF')
      .onClick((): void => {
        this.advancedOpen = !this.advancedOpen;
      })

      if (this.advancedOpen) {
      Row() {
        Text(tr('诊断日志（仅本地）', 'Diagnostics (local only)')).fontSize(14).fontColor('#F5F3FF')
        Blank()
        Toggle({ type: ToggleType.Switch, isOn: this.diagnosticsEnabled })
          .onChange((isOn: boolean): void => {
            this.diagnosticsEnabled = isOn;
          })
      }
      .width('100%')
      .padding(16)
      .borderRadius(22)
      .backgroundColor('#12FFFFFF')

      Text(tr(`日志：${this.logPath}`, `Log: ${this.logPath}`))
        .fontSize(10)
        .fontColor('#6E6A93')
        .width('100%')

      Row({ space: 10 }) {
        Button(tr('分享日志', 'Share log'))
          .layoutWeight(1)
          .height(40)
          .borderRadius(20)
          .backgroundColor('#22FFFFFF')
          .fontColor('#F5F3FF')
          .fontSize(13)
          .onClick((): void => {
            this.shareLog();
          })
        Button(tr('清空日志', 'Clear log'))
          .layoutWeight(1)
          .height(40)
          .borderRadius(20)
          .backgroundColor('#14FFFFFF')
          .fontColor('#A9A5CC')
          .fontSize(13)
          .onClick((): void => {
            this.clearLog();
          })
      }
      .width('100%')

      if (this.logMessage.length > 0) {
        Text(this.logMessage).fontSize(11).fontColor('#F7E8C2').width('100%')
      }
      }

      Text(tr(
        `通知：${this.notificationsEnabled ? '已开启' : '未开启'} · ${this.reminderStatus}`,
        `Notifications: ${this.notificationsEnabled ? 'on' : 'off'} · ${this.reminderStatus}`
      ))
      .fontSize(11)
      .fontColor('#A9A5CC')
      .width('100%')

      Button(tr('开启通知', 'Enable notifications'))
        .width('100%')
        .height(44)
        .borderRadius(22)
        .backgroundColor('#22FFFFFF')
        .fontColor('#F5F3FF')
        .onClick((): void => {
          this.enableNotifications();
        })

      Button(tr('保存并重排提醒', 'Save & reschedule reminders'))
        .width('100%')
        .height(50)
        .borderRadius(25)
        .backgroundColor('#8B7CF6')
        .fontColor('#0B0A18')
        .fontSize(16)
        .fontWeight(FontWeight.Bold)
        .onClick((): void => {
          this.saveSettings();
        })

      Text(tr(
        '鸿蒙版为提醒版：系统代理提醒、闹钟级就寝提醒与应用内确认；使用感知与全屏锁屏接管在 HarmonyOS NEXT 上不可用。',
        'The HarmonyOS edition is reminder-only: proxy reminders, an alarm-channel bedtime reminder and in-app confirmation. Usage awareness and lock-screen takeover are not available on HarmonyOS NEXT.'
      ))
      .fontSize(11)
      .fontColor('#6E6A93')
      .width('100%')
      .margin({ top: 6 })
    }
    .width('100%')
    .padding({ bottom: 20 })
  }

  @Builder
  private AmbientOverlay() {
    Column() {
      Row() {
        Text(tr('床头模式', 'BEDSIDE'))
          .fontSize(10)
          .letterSpacing(3)
          .fontColor('#6E6A93')
        Blank()
        Button(tr('退出', 'Exit'))
          .height(30)
          .fontSize(11)
          .borderRadius(15)
          .backgroundColor('#1AFFFFFF')
          .fontColor('#A9A5CC')
          .onClick((): void => {
            this.exitAmbient();
          })
      }
      .width('100%')

      Column({ space: 10 }) {
        Text(this.ambientTime)
          .fontSize(96)
          .fontWeight(FontWeight.Lighter)
          .fontColor('#F5F3FF')
        Text(this.ambientDate).fontSize(12).fontColor('#6E6A93')
        if (this.ambientBattery.length > 0) {
          Text(this.ambientBattery).fontSize(11).fontColor('#6E6A93')
        }
        Text(this.ackedToday
          ? (this.cleanTonight
            ? tr('晚安 · 自己走到的', 'Good night · on your own')
            : this.cumulativeNights > 0
            ? tr(`晚安 · 已确认累计 ${this.cumulativeNights} 晚`, `Good night · ${this.cumulativeNights} nights confirmed`)
            : tr('晚安', 'Good night'))
          : this.countdownText)
          .fontSize(16)
          .fontColor('#F7E8C2')
          .margin({ top: 12 })
        Text(this.ackedToday
          ? tr('明早见', 'See you in the morning')
          : (this.nextTimeText.length > 0
            ? tr(`下一项：${this.nextTitle} · ${this.nextTimeText}`, `Next: ${this.nextTitle} · ${this.nextTimeText}`)
            : tr('准备上床', 'Get into bed')))
          .fontSize(13)
          .fontColor('#A9A5CC')
        if (this.ambientWake.length > 0) {
          Text(this.ambientWake)
            .fontSize(12)
            .fontColor('#6E6A93')
        }
        if (!this.ackedToday && this.cumulativeNights > 0) {
          Text(tr(`累计确认 ${this.cumulativeNights} 晚`, `${this.cumulativeNights} nights confirmed`))
            .fontSize(11)
            .fontColor('#6E6A93')
        }
      }
      .layoutWeight(1)
      .justifyContent(FlexAlign.Center)

      if (!this.ackedToday && this.nearBedtime) {
        Button(tr('确认就寝', 'Confirm bedtime'))
          .width('86%')
          .height(50)
          .borderRadius(25)
          .backgroundColor('#8B7CF6')
          .fontColor('#0B0A18')
          .fontSize(16)
          .fontWeight(FontWeight.Bold)
          .onClick((): void => {
            this.acknowledge();
          })
      }
    }
    .width('100%')
    .height('100%')
    .padding({ left: 24, right: 24, top: 16, bottom: 24 })
    .backgroundColor('#FA04040B')
    .alignItems(HorizontalAlign.Center)
    // Keep taps and swipes from reaching the (invisible) page underneath.
    .hitTestBehavior(HitTestMode.Block)
  }

  @Builder
  private BottomTabs() {
    Row() {
      this.TabItem(0, tr('今晚', 'Tonight'), '🌙')
      this.TabItem(1, tr('仪式', 'Ritual'), '✦')
      this.TabItem(2, tr('设置', 'Settings'), '⚙')
    }
    .width('100%')
    .padding({ left: 18, right: 18, top: 8, bottom: 14 })
  }

  @Builder
  private TabItem(index: number, label: string, icon: string) {
    Row() {
      Text(icon).fontSize(15).fontColor(this.tab === index ? '#F7E8C2' : '#6E6A93')
      Text(label)
        .fontSize(12)
        .fontColor(this.tab === index ? '#F7E8C2' : '#6E6A93')
        .margin({ left: 5 })
    }
    .layoutWeight(1)
    .height(44)
    .justifyContent(FlexAlign.Center)
    .borderRadius(22)
    .backgroundColor(this.tab === index ? '#1CFFFFFF' : '#00000000')
    .onClick((): void => {
      this.tab = index;
    })
  }

  build() {
    Stack() {
      Column()
        .width('100%')
        .height('100%')
        .linearGradient({
          angle: 180,
          colors: [['#0B0E1E', 0.0], ['#05060E', 0.55], ['#04040B', 1.0]]
        })
      Column() {
        this.TopBar()
        Scroll() {
          Column({ space: 12 }) {
            if (this.tab === 0) {
              this.Tonight()
            } else if (this.tab === 1) {
              this.Ritual()
            } else {
              this.SettingsPage()
            }
          }
          .width('100%')
          .padding({ left: 20, right: 20, top: 6, bottom: 10 })
        }
        .layoutWeight(1)
        .scrollBar(BarState.Off)
        this.BottomTabs()
      }
      .width('100%')
      .height('100%')
      if (this.ambient) {
        this.AmbientOverlay()
      }
    }
    .width('100%')
    .height('100%')
  }
}
