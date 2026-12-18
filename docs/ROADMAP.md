# Roadmap — what each version actually is

Moonbell ships in small, shippable steps. This page is the contract: what each
release contains, what it looks like on screen, and what we deliberately refuse to do.

**Principles (never change):** local-first · no accounts · no cloud · no ads · no
tracking · calm design · honest science. The app has no internet permission and never
will.

---

## v0.1 — Foundation ✅ (released 2026-12-02)

**What it is:** a complete bedtime companion. A 12-step, evidence-graded wind-down
protocol timed backwards from lights-out, exact-alarm scheduling with a 45-minute
escalation cascade, a strict full-screen bedtime screen, streaks, and the night-sky
glass UI. English + 简体中文.

**What you see:** Tonight (moon hero, countdown, timeline), Ritual (12 steps with
evidence badges), Settings (schedule, permissions), onboarding, full-screen "Time for
bed".

## v0.2 — Awareness ✅ (this release)

**What it is:** the app starts noticing *behavior*, not just the clock.

- **Usage access** (Android AppOps, on-device only): Moonbell can see which app is in
  the foreground and each app's total foreground time today.
- **Installed-app watchlist:** every launchable app, sorted by today's usage, with
  search and icons. You choose which ones count as "playing".
- **Evening check-ins with an interval:** from a start time you pick (default 19:00)
  until 45 minutes after lights-out, Moonbell checks every 10–60 minutes (default 20).
  If a watched app is in front, it posts: **"结束这个，不要玩了" / "Wrap this up."**
- **Four one-tap replies:** 看视频 / 在聊天 / 在工作 / 马上放下. The last one ends
  usage nudges for the night; the others record your state and let the interval carry
  on.
- **App-aware escalation:** at lights-out, the escalation copy names the watched app
  you're still on ("…（仍在用抖音）").
- **Language setting:** Follow system / 简体中文 / English. Default is 简体中文.

**What you see:** Settings → 使用感知 opens a permission-first page: usage access
status, evening-nudges switch, start time, interval, then the app list with checkboxes
and today's usage. The notification has four actions.

**Limits, stated honestly:** Moonbell cannot close or block other apps — that would
require an accessibility service (invasive, fragile, and still not a real block). v0.2
detects and nudges; friction arrives in v0.3.

## v0.3 — Friction & memory ✅ (this release)

**What it is:** consequences, learning, and control.

- **Snooze ledger ("借时额度"):** "借 5 分钟" borrows from a nightly budget
  (15 minutes by default) and a weekly budget (60 minutes by default). When either
  runs out, the borrow action disappears — only "马上放下" remains.
- **Optional hard friction:** with a single toggle, borrowing requires solving a
  small arithmetic challenge first (off by default). Cancelling means bed.
- **Reply history + weekly recap:** every reply and borrow is recorded locally
  (last 300 events). The usage screen summarises the week: reply count, borrowed
  minutes, the most-nudged app, and the peak hour. History can be cleared.
- **Editable ritual offsets:** every step except lights-out can be moved in
  15-minute increments and reset to its evidence-based default; alarms, the
  timeline and the ritual list all follow the override.
- **Local-only diagnostics:** opt-in, off by default. Logs are appended to a
  folder you choose (or an app-private folder) and only leave the phone through
  the system share sheet. No telemetry, no uploads, no network permission.

**What you see:** the usage screen gains a budget card ("今晚 / 本周" remaining,
allowances, hard-friction switch), a "本周回顾" card with a clear action, and the
ritual cards become tappable to adjust their times. Settings gains a Diagnostics
section (toggle, folder picker, share, clear, privacy note).

**Limits:** borrowing only exists on usage check-ins during the evening window;
the lights-out escalation stays strict and does not offer loans.

## v0.4 — Ritual & domestic surfaces ✅ (this release)

**What it is:** the morning anchor plus the open, vendor-SDK-free answer to Chinese
"islands"/capsules.

- **Morning light anchor:** a gentle notification at your fixed wake time ("open the
  curtains"), toggleable in Settings. Morning light is the strongest circadian anchor.
- **Live Update wind-down capsule:** from two hours before lights-out, one silent,
  ongoing Android 16 Live Update card (`ProgressStyle`, one point per ritual step, a
  chronometer counting down to lights-out, a "I'm in bed" action). It requests promotion
  only when the system allows it and falls back to a normal ongoing notification
  elsewhere. ColorOS 16+ and MagicOS 10+ consume Android Live Updates directly; overseas
  OriginOS 6 does; HyperOS 3.1+ is community-reported. Xiaomi's private 焦点通知/超级岛
  path is enterprise/signature-gated and is deliberately not used; the app only logs the
  capability locally so users can see why an island may not appear.
- **Wearable-friendly notifications:** ritual steps stay short, clearable and
  emoji-independent, which is what bands mirror; the ongoing capsule is intentionally
  separate because some bands drop ongoing notifications.
- **Capability diagnostics:** SDK, manufacturer, `canPostPromotedNotifications`,
  `notification_focus_protocol` and Xiaomi `canShowFocus` are written to the local log.
- **Documentation:** [docs/DOMESTIC.md](DOMESTIC.md) records exactly what works on each
  domestic ROM, band and watch, and what does not.

## v0.5 — Wear OS companion ✅ (released 2026-12-03)

**What it is:** the first native wearable companion, built as `:wear` in this repository.

- **Watch app** (same `applicationId` and signing key as the phone): lights-out countdown,
  the next ritual step and its time, tonight's confirmation state, and a single
  **我上床了 / I'm in bed** button.
- **Phone bridge:** `WearBridgeService` accepts the watch confirmation, routes it through
  the existing strict-mode acknowledgement path (streak, cancel notifications and
  escalation, dismiss the full-screen bedtime screen), and pushes the refreshed plan back
  to the watch. State also pushes on every settings change.
- **Nearby nodes only:** Data Layer messages go over the paired Bluetooth connection to
  nodes with `isNearby == true`; the phone APK still has **no INTERNET permission**, and CI
  fails the build if one ever appears. No accounts, no cloud relay, no telemetry.
- **Install:** `moonbell-v0.5.1.apk` on the phone plus `moonbell-wear-v0.5.1.apk` on the
  watch. Both are signed with the same stable release key (`CN=Moonbell`); sideload the watch APK over ADB.
- **Targets:** global Wear OS 3+ watches with Google Play services — Xiaomi Watch 2/2 Pro
  and Watch 5, OPPO Watch X2/X3, OnePlus, Samsung Galaxy Watch and Pixel Watch. Chinese
  Vela/HarmonyOS/RTOS bands still only mirror phone notifications.

**What you see:** a dark, round watch screen with the bedtime clock, "距离熄灯 …", the
next step, and one large confirm button; once confirmed it reads "已确认上床 · N 晚连续".

### v0.5.1 — Ambient surfaces ✅ (released 2026-12-03)

- **2×2 home-screen widget:** bedtime, countdown, next ritual step and a one-tap
  **我上床了** action; it refreshes on every settings change and every 30 minutes, and always
  reads the same local DataStore.
- **Wear OS tile:** bedtime, next step and confirmation state on the watch, refreshed when
  state arrives; tap it to open Moonbell on the watch.
- **Local wind-down rain:** an optional toggle that plays pink/brown noise synthesized on
  the phone itself through a media-playback foreground service. The notification has a
  Stop action, playback ends after 60 minutes, and it stops when you confirm bed. No audio
  asset, no network, no third-party sample.
- Both APKs are version 0.5.1; the watch tile is part of the existing watch APK and the
  widget is part of the phone APK. The watch must be Wear OS 3+.

## v0.6 — HarmonyOS edition (in this repo) 🧪 alpha

The user preferred one repository and one releases page, so the native edition lives in
`harmony/` (ArkTS/ArkUI, Stage model) instead of a separate project.

**Status:** 0.5.0 alpha compiles in GitHub Actions (`.github/workflows/harmony.yml`) and its
**unsigned** HAP is published in the `harmony-v0.5.0-alpha1` preview release. Debug HAP
signing requires Huawei-issued certificates/profiles (debug profiles bind device UDIDs);
AppGallery is optional; with no HarmonyOS device at hand, the alpha stays a buildable artifact and signing/device testing wait.

Implemented in the alpha: an immersive bedside mode (keep-screen-on big clock, hidden system
bars, lights-out countdown, next step, battery level, in-place confirmation; screen-on released after confirming), a 2×2 ArkTS service
card (lights-out, countdown, next step, cumulative confirmed nights, tap to open), per-step on/off
switches and 15-minute offset editing, 12-step proxy reminders that follow those choices, an
alarm-channel bedtime reminder (up to 30 min ring, snooze/close actions), in-app
"确认就寝 / Confirm bedtime" confirmation with cumulative confirmed
nights, nightly + weekly snooze ledger with a weekly recap, local-only diagnostics with
system-share export/clear, 7-day single-variable experiments (pick an enabled step, move it
earlier or later by 15–60 minutes, an honest start night that never counts a night already
confirmed, keep-or-restore at the end, mirrored on the Tonight line as "实验中 · 第 N/7 晚"),
a decluttered home (one Tonight row folds the nightly extras, an Advanced toggle folds the
log tools), Simplified Chinese + English.

Deliberately absent on HarmonyOS NEXT: usage awareness / app-aware escalation (no public
third-party API) and full-screen lock-screen takeover (reserved API).

Remaining (deferred until a HarmonyOS device is available): device testing, Huawei signing,
optional AppGallery listing, and — only after an entitlement — a Live View (实况窗) wind-down
capsule. HarmonyOS 4.x continues to run the
Android APK.

## v1.0 — Stable & distributable ✅ (released 2026-12-03)

**What it is:** the version you can recommend to a non-technical person.

- **Alarm & background health check:** Settings → 后台与闹钟 shows notifications, exact
  alarms, full-screen intent, battery exemption and optional capabilities, and can schedule
  a real 10-second test alarm through `AlarmManager`.
- **Chinese-ROM survival guide:** detected vendor family, five-step checklist and guarded
  buttons for Xiaomi/HyperOS, OPPO/OnePlus/realme, vivo/iQOO, HONOR, Huawei and Samsung,
  always falling back to app info. Details in [docs/BACKGROUND.md](BACKGROUND.md).
- **F-Droid metadata + fastlane** (`metadata/`, `fastlane/metadata/android/{en-US,zh-CN}`)
  and a CI job that builds the unsigned release twice and compares SHA-256. The metadata is
  in the repository, but the app is not in the F-Droid index yet; a tagged `foss` build
  and manual submission are still required.
- **Accessibility:** TalkBack can activate the bedtime confirm action without simulating the
  press-and-hold; the bottom tabs expose a selected Tab role and 48dp touch targets.
- Release APKs remain signed with the stable `CN=Moonbell` key; no behavior removed.

## v1.1 — Ambient entry points ✅ (released 2026-12-04)

**What it is:** the countdown and the “I’m in bed” action reachable without opening the app.

- **Quick Settings tile:** shows the lights-out countdown (or “past lights-out” / “confirmed”)
  and opens Moonbell on tap. It re-reads the plan whenever the panel opens.
- **Launcher shortcut:** long-press the app icon → “我上床了” records the same acknowledgement
  as the in-app button and disappears.
- **One acknowledgement path:** app, notification action, widget, watch and shortcut now share
  `BedtimeActions`, so every entry point stops the same escalations, audio and full-screen page,
  refreshes Glance widgets and pushes fresh state to the watch.
- Same local-first rules: no new permissions, no network.

## v1.x — Ambient work

The Quick Settings tile and 2×2 phone widget shipped in v0.5.1, the launcher shortcut in
v1.1, and the watch-face complications in v2.1. The tile can now also start and stop the
wind-down rain: inside the window a tap begins, a second tap ends; outside it still
opens the app.

## v2.0 — Local insights ✅ (released 2026-12-04)

**What it is:** the local report the earlier versions were collecting data for.

- **7/30-night report:** confirmed nights, average confirmation delay (early/late),
  borrow minutes, nudge replies, most-nudged app, and a per-night delay bar chart
  drawn with Compose primitives (no chart library).
- **Borrowed vs plain nights:** average confirmation delay on nights with borrowing
  compared with nights without, with an explicit “patterns, not causes” caveat.
- **CSV export:** one row per confirmed night through the system file picker
  (`ActivityResultContracts.CreateDocument`); escaped and BOM-prefixed for spreadsheets.
  Nothing leaves the phone unless the user picks a destination.
- **7-day single-variable experiment:** choose caffeine cutoff, phone-away or dim-lights,
  move it 30 minutes earlier for seven nights, and compare confirmation delay with the
  seven nights before. The previous step offset is stored and restored when the experiment
  ends; the active step is locked in the ritual screen.
- **Night log:** `SettingsRepository` stores a capped (400 nights) local record of
  planned lights-out, actual confirmation timestamp and streak. The confirmation
  timestamp is frozen at ack time, so later schedule edits do not rewrite history.
- No new permissions, no network. The report engine is pure JVM code covered by unit tests.

## v2.1 — Bedside & watch faces ✅ (released 2026-12-05)

**What it is:** the evening reaches the nightstand and the wrist without opening the app.

- **Bedside clock (床头模式):** a near-black, dimmed, keep-screen-on screen with the wall
  clock, the lights-out countdown, the next ritual step and, in the ack window, a single
  "I'm in bed" button. Entering dims the panel to 15% and holds it awake; confirming the
  night releases the keep-screen-on hold so the phone can sleep. Back or the close button
  leaves the mode and restores the previous brightness.
- **Wear OS watch-face complications:** a short-text countdown ("2时15分") and a ranged
  progress ring for watch faces that support it, refreshed when the phone pushes state.
  Tapping opens the watch app. No new permissions and no network.
- **Flexible 7-day experiment:** any enabled ritual step can be chosen, and the earlier
  amount is selectable (15/30/45/60 minutes) instead of a fixed 30. The baseline, lock and
  restore behaviour are unchanged.
- Both APKs are version 2.1.0 / versionCode 11.

## v2.2 — Immersive bedside & experiment memory ✅ (released 2026-12-05)

**What it is:** small ambient refinements plus a memory for the local experiments.

- **Immersive bedside mode:** the bedside screen hides the status and navigation bars
  (`WindowInsetsControllerCompat`, swipe to reveal them temporarily) and restores them when
  the mode exits; the panel stays dimmed and awake exactly as in v2.1. HarmonyOS 0.4.1 gets
  the same behaviour through `setWindowSystemBarEnable`.
- **Ritual progress:** the Tonight hero shows a slim progress bar with `done/total` enabled
  steps for the current night (confirmation fills it); the HarmonyOS app mirrors it with a
  linear `Progress`.
- **Experiment memory:** ending a 7-day experiment (naturally or early) freezes its
  baseline/during averages into `ExperimentArchive`, stored in a local `experiment_history`
  list (cap 8). The insights page lists past results — step, earlier amount, date span,
  both averages and the change — with a local "clear" action. Nothing is uploaded.
- Both APKs are version 2.2.0 / versionCode 12.

## v2.3 — Social jetlag & bedside battery ✅ (released 2026-12-05)

**What it is:** one deeper local insight and one calmer bedside glance.

- **Weekdays vs weekends:** `InsightsEngine.weekdayComparison` splits the period's
  confirmed nights into Mon–Fri and Sat–Sun and reports both averages plus the gap
  whenever both groups have at least one night. The insights page shows counts, the two
  averages and the direction of the difference — the local "social jetlag" signal — with
  the usual small-sample note. Unit-tested with a fixed week.
- **Bedside battery:** the bedside screen reads the sticky `ACTION_BATTERY_CHANGED`
  broadcast every five seconds and shows `82%` or `充电中 · 82%` under the date, so a
  nightstand phone can be checked without leaving the dark screen.
- **HarmonyOS 0.4.2:** `bedtimeForDisplay` now keeps the night in progress until eight
  hours after lights-out (matching Android's night window); the card, the confirmation,
  the borrowed-tonight counter and the ritual progress all use the displayed night's key,
  so after midnight they no longer roll over to the next evening.
- Both APKs are version 2.3.0 / versionCode 13.

## v2.4 — Bedtime consistency & a wake glance ✅ (released 2026-12-05)

**What it is:** one more honest local read on rhythm, plus the number that matters at night.

- **Bedtime consistency:** `InsightsEngine.regularity` pairs adjacent calendar nights
  (gaps are skipped, never imputed) and averages the absolute change of the confirmation
  offset between them. The insights page shows the pair count, the average change and a
  gentle band — steady (≤ 15 min), some drift (≤ 45 min) or large swings — with the usual
  small-sample note. Unit-tested with a fixed week that includes a gap.
- **Bedside wake glance:** while the night is under way (past lights-out or already
  confirmed) and the morning anchor is enabled, the bedside screen shows the configured
  wake time and how long is left until it, under the next-step line.
- **HarmonyOS 0.4.3:** the bedside overlay reads `@ohos.batteryInfo` on its 30-second
  refresh and shows `82%` or `充电中 · 82%` under the date, mirroring Android.
- Both APKs are version 2.4.0 / versionCode 14.

## v2.5 — Experiment follow-through & period trend ✅ (released 2026-12-05)

**What it is:** the experiment loop closes, and the report gains a sense of direction.

- **Keep this change:** when a 7-day experiment has finished, the result card offers
  both actions — end and restore the original time, or keep the tested offset
  permanently. `SettingsRepository.keepExperimentOffset` leaves the step where the
  experiment put it and archives the result with `applied = true`; the experiment
  history marks such records as kept. Unit-tested on the archive model.
- **Period trend:** `InsightsReport.previousAverageDelayMinutes` compares the selected
  period with the equally long period before it; the summary card shows “compared with
  the previous N days: X min earlier/later” (or about the same) with the same honesty
  rules as the rest of the report. Unit-tested with a fixed two-period night log.
- **HarmonyOS 0.4.4:** the bedside overlay shows the configured wake time and the time
  left while the night is in progress, mirroring Android’s wake glance.
- Both APKs are version 2.5.0 / versionCode 15.

## v2.6 — Repeatable experiments & HarmonyOS bedside streak ✅ (released 2026-12-06)

**What it is:** the experiment loop can now run again without re-picking anything.

- **Try this again:** every saved experiment in the insights history gains a one-tap
  “Try this again” row action. `SettingsRepository.repeatExperiment` delegates to the
  same `startExperiment` guards, so the step and advance are reused from the record,
  the run starts today, and it is refused while another experiment is running or the
  step has been switched off (the button is hidden in both cases).
- **HarmonyOS 0.4.5:** the bedside overlay shows the current streak — “12 晚连续” /
  “12-night streak” before confirming, and the good-night line carries it after
  (“晚安 · 已连续 12 晚”), matching Android’s bedside behavior. It also gains Android’s
  acknowledgement window: the in-bed button only appears from 15 minutes before
  lights-out, and any confirmation more than three hours before bedtime is rejected,
  so a daytime tap cannot count a future night or push tonight’s lights-out reminder
  to tomorrow.
- Both APKs are version 2.6.0 / versionCode 16.

## v2.7 — Experiment visibility & watch wording ✅ (released 2026-12-06)

**What it is:** the running experiment surfaces on the screen the user looks at every night,
and the watch surfaces finally speak the watch's language.

- **Experiment line on Tonight:** between the hero card and the next-step card, a slim line
  shows the active experiment — “实验中 · 手机去客厅充电 提前 30 分钟 · 第 4/7 晚” —
  or, after it ends, “7 天实验已结束 · 查看结果”. Tapping opens insights directly.
  Hidden when no experiment exists, before it starts, or when the step was removed.
- **Watch tile & complication wording:** the tile service and the complication data source
  no longer hardcode Chinese — every label, the acked states, the “open sync” hint, the
  duration format (“3时5分” / “3h 5m”) and the preview step now come from `values` /
  `values-en`, following the watch's language.
- Both APKs are version 2.7.0 / versionCode 17.

## v2.8 — Either-way experiments ✅ (released 2026-12-06)

**What it is:** the local experiment is no longer one-directional.

- **Move a step later as well as earlier:** choosing an experiment step now opens a
  direction row (Earlier / Later) above the amount. The amount options follow the
  direction, and a step that sits within 15 minutes of lights-out offers only
  Earlier, with a one-line note saying why. The repository enforces the ritual
  editor's own bound (the moved step must stay between 720 minutes before
  lights-out and five minutes before it), so an experiment can never push a step
  past bedtime; the old silent clamp is gone — an out-of-range request simply does
  not start.
- **Direction-aware wording:** the Tonight experiment line, the result card, the
  history rows and the start dialog all read earlier / later (提前 / 推迟) with the
  amount, and repeating an archived experiment replays its stored direction.
- **Honest start night:** if the lights-out of the night in progress has already
  passed when the experiment starts (late evening or after midnight), the run
  counts from the next night, so it never claims a night that was confirmed
  before the experiment existed.
- Both APKs are version 2.8.0 / versionCode 18.

## v2.9 — Proactive pulls ✅ (released 2026-12-07)

**What it is:** the app now reaches into the evening, not just the bedroom.

- **High-priority pull-back:** once a watched app has taken 45 minutes in the
  evening window, the next check-in arrives on its own high-importance
  notification channel — a heads-up banner over whatever is on screen. Tapping
  the banner opens the full “Time to wrap up” page, which offers one-tap “Open
  Moonbell”, “15 more minutes” (snoozes the nudges), and a jump to the system
  display settings for eye comfort; the notification in the shade carries the
  same two exits. It runs at most once per night, and a switch in usage settings
  turns it off. The usage total counts from the start of the evening window, so
  a 00:30 bedtime does not reset it at midnight. `PullBackGate` keeps the
  gating pure and unit-tested.
- Both APKs are version 2.9.0 / versionCode 19.

**What it deliberately is not:** no accessibility-based app blocking, no
background activity launch, no overlay permission, and no full-screen hijack
while the phone is already unlocked — Android 14+ refuses to start a full-screen
intent in that state, and an IMPORTANCE_DEFAULT channel produces no heads-up at
all. The pull-back is a banner the user can see, ignore or switch off, not a
hijack.

## v2.10 — Promise follow-through ✅ (released 2026-12-07)

**What it is:** “15 more minutes” becomes a promise the app keeps for you.

- **One follow-up, no second snooze:** pressing “15 more minutes” on the
  pull-back now arms a one-shot follow-up for the moment the snooze ends. If
  the same watched app is still in front, the pull-back returns once on the
  same high-priority channel — this time with only two exits: open Moonbell, or
  put the phone down (which silences the rest of the night's nudges and is
  counted as a kept promise). The regular check-in chain is moved past that
  moment so the two alarms cannot land back to back.
- **Local pull-back ledger:** every pull-back shown, every promise follow-up
  and every kept promise is appended to the same on-device event log that
  powers the weekly recap; the recap now shows “pulled back N× · kept the
  promise M×”. Markers never inflate reply counts, the most-nudged app or the
  peak hour.
- Both APKs are version 2.10.0 / versionCode 20.

**What it deliberately is not:** no second infinite snooze chain — one promise,
one follow-up. No accessibility or overlay tricks: the follow-up is the same
heads-up banner the user has already seen and can switch off wholesale in usage
settings.

## v2.11 — Warm-screen reminder ✅ (released 2026-12-08)

**What it is:** the evening check now looks at the screen, not only the apps.

- **One quiet suggestion a night:** the regular evening check also reads the
  system night-display state (`Settings.Secure` keys `night_display_activated`
  / `night_display_auto_mode` — read-only, no permission). When night mode is
  off — or the ROM does not expose the keys — one quiet default-importance
  shade note suggests turning it on, with one tap to the display settings and
  a “Not tonight” action that silences it for the rest of the night. The
  once-per-night slot burns only once the post reaches the shade, and an
  explicit “Not tonight” tap inside an open evening window burns it too.
- **Its own switch, no usage access:** the warm-screen reminder arms and fires
  with no watched apps, no usage access and the usage-nudges master switch off
  — it shares only the snooze and the evening window. While Moonbell itself is
  in front it is skipped, tracked by the app's own activity lifecycle so that
  works without usage access too. The notification's settings shortcut goes
  through a tiny translucent activity that falls back to the top-level settings
  when a ROM drops `ACTION_DISPLAY_SETTINGS`. `WarmScreenGate` keeps the
  once-per-night matrix pure and unit-tested; the usage screen shows the
  current system state, refreshed when the page opens.
- Both APKs are version 2.11.0 / versionCode 21.

**What it deliberately is not:** no overlay, no forced settings change and no
new permission — the note points at the system setting and lets the user decide.

## v2.12 — Honest ritual windows & optional daytime eye care ✅ (released 2026-12-09)

**What it is:** the ritual now says *when things stop*, not just when they happen — plus the first opt-in daytime layer.

- **Cutoff windows, honesty first:** the caffeine (−8 h), alcohol (−4 h) and hard-workout
  (−2.5 h) steps are cutoffs, not moments: their copy states the offset instead of a fixed
  clock time (the old copy hardcoded 13:00/17:00/18:30, true only for one bedtime), Tonight
  shows “until HH:MM lights-out” under the title, and the row stays bright with “in effect”
  until lights-out instead of showing a done check. `RitualStepKind`, `NightPlan.cutoffWindowOpen`
  and the row rendering are pure and unit-tested; after lights-out a cutoff dims like any
  finished step. The dinner, work-shutdown and phone-away bodies became time-free the same way.
- **Gentle breaks, graded honestly:** a new exact-alarm chain checks every 20 minutes
  between 08:00 and 22:00. After 40 minutes of continuous foreground app use (the launcher,
  the overnight gap and missed checks all reset the session) it posts one silent,
  low-importance reminder to look about 6 m away for 20 seconds. The evidence is moderate
  and labelled as such: a 2026 controlled study (PMID 42929271) found adherence preserved
  accommodation and vergence measures during prolonged digital work, and cross-sectional
  work (PMID 39559302) links prolonged phone use to accommodation and convergence strain.
  It is not a myopia treatment, so a 20-minute cooldown and a daily cap of 8 keep it
  a habit, not a nag; the cap only burns when the note actually posts.
- **Opt-in, off by default:** a switch in Settings. The night stays with the
  wind-down chain: reminders never fire inside the evening usage window. Acknowledging
  bedtime or switching the feature off dismisses the note.
- **Same rules:** no new permissions for either layer (eye care reuses the optional usage
  access), no network, no analytics.
- Both APKs are version 2.12.0 / versionCode 22.

**What it deliberately is not:** not a screen-time shamer with chat-style banners
(the interruption evidence says those cost attention), not a myopia claim, not another
nag on top of the evening chain — and the cutoff rows never pretend a passed window is
still running.

## v2.13 — Reliability, cumulative nights & daytime autonomy ✅ (released 2026-12-14)

**What it is:** the app stops pretending that silence means success, stops using a
resettable streak, and starts treating the daytime as part of the intervention.

- **Failure becomes visible:** Background & alarms gains a local overnight audit
  (green/amber/no records) anchored to the real alarm chain. No network, no telemetry.
- **D050 lands everywhere:** Android, Wear and HarmonyOS show “已确认累计 N 晚” /
  “N nights confirmed”. The count only grows, survives log trimming and never puts a
  missed night back in the user's face. The borrow card says “已用 / used”, not “剩余 / left”.
- **Bedtime is a checkpoint:** with optional usage awareness, one quiet, non-judgmental
  check can return at lights-out +90 and +180 minutes if a watched app is still in front.
  No app naming, no countdown and no full-screen takeover; each checkpoint fires at most
  once per night.
- **Celebrate the clean night:** when a night has no borrowed minutes, Tonight, the
  bedside surface, the widget and HarmonyOS use a quiet “got here on your own” line.
- **Treat the day:** an opt-in daily white-space nudge gives the user a chosen 20-minute
  block of autonomy on Android and HarmonyOS. Silent, off by default, and never part of
  the evening chain.
- **Make the first screen useful:** Tonight moves the next step above the bedtime card
  and compacts the clock; insight cards offer a one-tap “try one thing” experiment; the
  usage page folds behind its master switch; onboarding gently questions bedtime windows
  over 10 hours; the check-in vocabulary adds “看小说 / Reading”.
- **Make control ambient:** the Quick Settings tile starts and stops wind-down rain;
  HarmonyOS gets a two-step experiment picker, folded ritual editing and experiment
  history with repeat/clear.
- **Ship honest documents:** the 45-minute cap, self-regulation framing, backup exception,
  cumulative-nights wording, five replies and the ~41-minute caffeine figure are aligned
  across README, SCIENCE, PRINCIPLES and store metadata. `allowBackup=false` keeps local
  history out of system cloud backup.
- **Trim background wakes:** a process woken for one receiver no longer re-arms the
  seven-night window, pings the watch or redraws the widget when nothing changed; the
  daytime eye-care chain skips its scan while the screen is off and stops after its cap.
- Both APKs are version 2.13.0 / versionCode 23.

**What it deliberately is not:** no failure reports uploaded to a server, no “streak
broke” message, no late-night countdown, no app shaming, and no new permission. The
experiment result guard requires two same-direction runs of the same setup before
“keep” is offered.

---

## v2.14 — Ritual fold & respectful polish 🚀 (release-ready 2026-12-18)

**What it is:** the screen you use every night gets shorter and calmer, the copy stops
pushing, and the build gets an F-Droid shape.

- **Ritual fold:** the ritual page shows the next step and the two after it in effective
  time order; every other step folds behind one row (“Other steps · N other steps, still
  open to adjust”) that expands on demand. Before lights-out the anchor falls back to
  lights-out when no timed step is left, and a lights-out-only plan stays visible; at or
  after lights-out the page folds to one neutral “All steps have started” row. Disabled
  steps stay in the window so they can be switched back on.
- **Respectful nightly copy:** debt, shame and command-style bedtime copy is replaced by
  neutral facts; the tier-3 escalation says the chain stops 45 minutes after lights-out;
  usage nudges and pull-back surfaces say “this app” instead of naming the foreground
  app; borrowing is refused only when a nightly or weekly limit would actually be
  exceeded.
- **Borrow reporting:** the borrow notification reports the minutes actually used after
  borrowing (tonight and this week), matching the in-app card.
- **Chinese display serif:** a bundled Noto Serif SC subset (GB2312 level 1 + ASCII +
  punctuation, ~1.5 MB, OFL) gives Chinese display type the same serif hierarchy as
  English.
- **Screen-reader semantics:** setting rows that act as buttons announce as buttons, and
  the bedtime action is grouped with its target.
- **30-night soak report:** Background & alarms exports one CSV row per night for the last
  30 nights (planned lights-out, whether it actually rang, confirmation time, borrowed
  minutes, both late-night checks); audit events carry their night key and the ring
  buffer holds 768 entries.
- **foss flavor:** the phone app builds as `play` (keeps the Wear Data Layer bridge) or
  `foss` (no Google Play services, no watch companion). F-Droid metadata builds `foss`.
- **Docs & tooling:** README build commands match the flavors; the unused watch push
  helper is removed; the screenshot pipeline covers the v2.13 surfaces; F-Droid store copy
  fits the 500-character limit and the readiness wording matches reality.
- Both APKs are version 2.14.0 / versionCode 24.

**What it deliberately is not:** no new permissions, no new feature switches, no
network; the reliability core (AlarmManager, DataStore, permission semantics) is
untouched.

---

## Non-goals (explicit)

- No accounts, cloud sync, social feed, ads, or analytics SDKs.
- No accessibility-based app blocking or "force close other apps".
- No medical claims; it is a behavioral wellness tool, not insomnia treatment.

## Versioning scheme

`v0.x` = fast iterations with real features; `v1.0` = stable signed release with F-Droid submission metadata;
`v1.x` = ambient extensions; `v2.0` = local insights; `v2.1` = bedside and watch-face pass;
`v2.2` = immersive bedside and experiment history; `v2.3` = social-jetlag insight and the
HarmonyOS night-window fix; `v2.4` = bedtime consistency, a bedside wake glance and the
HarmonyOS bedside battery; `v2.5` = kept experiment changes, the period trend and the
HarmonyOS bedside wake time; `v2.6` = repeatable experiments and the HarmonyOS bedside
streak; `v2.7` = experiment status on Tonight and localized watch wording; `v2.8` =
experiments that can move a ritual step either earlier or later; `v2.9` = proactive
pulls into the evening; `v2.10` = the 15-minute promise follow-up and a local pull-back
recap; `v2.11` = the once-a-night warm-screen suggestion; `v2.12` = honest ritual cutoff
windows and opt-in daytime eye care; `v2.13` = visible reliability, cumulative nights
and daytime autonomy; `v2.14` = ritual fold, respectful nightly copy, a bundled Chinese
display serif, the 30-night soak export and a Google-Play-free `foss` flavor. We do not
plan a "V3" until v2 has shipped and earned it.
