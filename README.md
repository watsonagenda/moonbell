# 晚钟 · Moonbell

[![Android CI](https://github.com/watsonagenda/moonbell/actions/workflows/android.yml/badge.svg)](https://github.com/watsonagenda/moonbell/actions/workflows/android.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-8B7CF6.svg)](LICENSE)
[![minSdk 26](https://img.shields.io/badge/minSdk-26-5EEAD4.svg)](app/build.gradle.kts)

**A bedtime companion that starts winding you down hours before bed — and doesn't take "one more video" for an answer.**

Moonbell is a free, open-source Android app. You tell it when you want to be asleep; it computes an evidence-based wind-down routine backwards from that moment, nudges you through it, and then escalates at bedtime for up to 45 minutes past lights-out before it stops for the night.

English | [简体中文](README.zh-CN.md)

---

## Why Moonbell exists

Scrolling past bedtime is a self-regulation failure, not an information gap — the fix is a better setup, not more willpower. By the time a bedtime alarm fires, the decision was already lost: you're in bed, phone in hand, one more video away from 1 a.m.

The research points the same way:

- Caffeine **6 hours** before bed still costs about 41 minutes of sleep ([Drake et al., 2013](https://doi.org/10.5664/jcsm.3170)).
- Evening light suppresses melatonin and delays the circadian clock ([Chang et al., 2015](https://doi.org/10.1073/pnas.1418490112)).
- A 5-minute **to-do list dump** before bed helps you fall asleep faster ([Scullin et al., 2018](https://doi.org/10.1037/xge0000374)).
- A warm shower **1–2 hours** before bed shortens sleep onset ([Haghayegh et al., 2019](https://doi.org/10.1016/j.smrv.2019.04.008)).
- Alcohol shortens sleep onset but **fragments the second half** of the night ([Ebrahim et al., 2013](https://doi.org/10.1111/acer.12006)).

So Moonbell doesn't just ring once. It stages the whole evening: a quiet, science-backed cue cascade starting two hours before lights-out, then an escalating, full-screen bedtime alarm that runs for up to 45 minutes past lights-out before it stops.

The open-source corner of this space is nearly vacant: the closest prior art, [GotoSleep](https://github.com/CorvetteCole/GotoSleep), was archived in 2020 and delisted. Commercial apps have a single bedtime notification. Nobody combines a staged scientific routine, unmissable escalation, and a genuinely beautiful night-sky UI. That's Moonbell.

## Features

- **Staged wind-down protocol** — 12 science-backed steps from an afternoon caffeine cutoff to lights-out, timed backwards from *your* bedtime.
- **Escalating bedtime alarm** — at lights-out, reminders fire at +10, +20 and +30 minutes, then repeat every five minutes until +45 — with a tone that hardens from gentle to *actually go to bed*. Confirming stops the hard chain; with usage awareness on, two optional quiet late-night checkpoints can follow.
- **Usage awareness (v0.2)** — with usage access, Moonbell sees which app is actually in front, checks in every 10–60 minutes during your evening window, and offers five one-tap replies: watching video / chatting / working / reading / putting it down.
- **App-aware escalation** — at lights-out, the nudge names the watched app you're still on.
- **Snooze ledger (v0.3)** — “borrow 5 minutes” draws from a nightly (15 min) and weekly (60 min) budget; when it's gone, the only option left is putting the phone down. Optional math check before borrowing.
- **Weekly local recap (v0.3)** — reply counts, borrowed minutes, your most-nudged app and peak hour; clearable at any time.
- **Editable ritual (v0.3)** — move any wind-down step in 15-minute increments (and reset to the evidence default); alarms follow.
- **Morning light anchor (v0.4)** — a gentle wake-time reminder to catch morning light, the strongest circadian anchor.
- **Live Update wind-down capsule (v0.4)** — two hours before lights-out, a silent live card with a per-step progress track and a countdown; ColorOS 16+/MagicOS 10+ (and, by community report, HyperOS 3.1+) can surface it in their island/capsule.
- **Wearable-friendly notifications (v0.4)** — short, clearable step notifications that bands mirror.
- **Wear OS companion (v0.5)** — a separate watch APK shows the countdown and next ritual step; one press of “Confirm bedtime” sends a nearby-node Bluetooth message that stops the escalation on the phone. Global Wear OS watches with Google Play services only; the phone app still has no internet permission.
- **Home & wrist glances (v0.5.1)** — a 2×2 home-screen widget (bedtime, countdown, next step, one-tap “Confirm bedtime”) and a Wear OS tile that opens the watch app; both read the same on-device state.
- **Local wind-down rain (v0.5.1)** — optional pink/brown noise synthesized on the phone, played by a media foreground service with a Stop action and a 60-minute cap. No audio asset, no network.
- **Alarm & background check (v1.0)** — Settings → 后台与闹钟 checks notifications, exact alarms, full-screen intent and battery exemption, sends a real 10-second test alarm, and opens the autostart/battery pages of Xiaomi, OPPO/OnePlus, vivo, HONOR, Huawei and Samsung with safe fallbacks.
- **Reproducible builds (v1.0)** — a CI job builds the unsigned release twice and requires byte-identical SHA-256. F-Droid metadata, fastlane store assets, and the no-Google-Play-services `foss` flavor are in the repo. The app is not in the F-Droid index yet; a tagged `foss` build and manual submission are still required. Release APKs remain signed with `CN=Moonbell`.
- **Quick Settings tile & launcher shortcut (v1.1)** — the tile shows the lights-out countdown (or “past lights-out” / “confirmed”) and opens Moonbell on tap; long-pressing the app icon gives a one-tap “Confirm bedtime”. Every acknowledgement goes through one shared path, so the watch and widget refresh together.
- **Local insights (v2.0)** — Settings → 本地洞察 shows a 7- or 30-night report: confirmation delay per night, average delay, borrow minutes, nudge replies and the most-nudged app; compares borrowed vs plain nights; exports a CSV through the system file picker; and offers a 7-day single-variable experiment that moves one ritual step earlier or later and compares it with the seven nights before. All computed on the phone, no upload.
- **Bedside clock & watch faces (v2.1)** — a near-black, dimmed, keep-screen-on bedside screen with the wall clock, lights-out countdown and next step; screen-on ends once you confirm. The watch gains a countdown complication and a wind-down progress ring, and the 7-day experiment now takes any enabled ritual step and 15/30/45/60 minutes.
- **Immersive bedside & experiment memory (v2.2)** — bedside mode now hides the status and navigation bars (swipe to reveal them; restored on exit, on Android and HarmonyOS alike). The Tonight screen gains a slim ritual progress bar (`8/12`). Ending a 7-day experiment freezes its baseline and during averages into a local experiment history; the insights page lists the last eight results with their change, and you can clear them at any time. The app uploads nothing; Android system backup (Auto Backup) is the only path data takes off the device, and it is disabled in this app.
- **Social jetlag & bedside battery (v2.3)** — the insights page now compares weekday and weekend confirmation delays, the local “social jetlag” signal, whenever both are present. The bedside screen shows battery level and charging state under the date. HarmonyOS 0.4.2 fixes the after-midnight night window so the countdown, ritual progress and confirmation state match Android.
- **Bedtime consistency & a wake glance (v2.4)** — insights now measure bedtime consistency: how much your confirmation offset shifts between adjacent nights (gaps are skipped, not imputed), with a steady/drift/swing band. While the night is in progress, the bedside screen also shows your wake time and the time left. HarmonyOS 0.4.3 adds battery level and charging state to its bedside screen.
- **Experiment follow-through & period trend (v2.5)** — a finished 7-day experiment can be kept with one tap (“Keep this change”): the step stays at the tested time and the experiment history marks it as kept. The insights summary now compares your average confirmation with the previous equal-length period, so you can see whether the last week or month got earlier or later. HarmonyOS 0.4.4 shows the wake time and the time left on its bedside screen.
- **Repeat an experiment & HarmonyOS bedside streak (v2.6)** — saved experiments in the insights history gain a one-tap “Try this again”: the same step and the same advance, starting today (hidden while another experiment runs or the step is switched off). HarmonyOS 0.4.5 adds the current streak to its bedside screen.
- **Experiment on the Tonight page & watch wording (v2.7)** — while a 7-day experiment runs, the Tonight screen shows which night you are on and which step moved; once it is over it offers a prompt to see the result. Tapping the line opens insights. The watch tile and complication wording now comes from string resources, so watches set to English see English text.
- **Either-way experiments (v2.8)** — the 7-day experiment can move a ritual step earlier or later: pick the direction, then the amount. Options that would push a step past lights-out are not offered, and the result card, the history and the Tonight line all say which way the step moved.
- **Proactive pulls (v2.9)** — once a watched app has taken 45 minutes in the evening, the next check-in is a high-priority heads-up on its own channel: tap it for the “Time to wrap up” page — open Moonbell, take 15 more minutes, or jump straight to the display settings for eye comfort. The shade notification carries both exits too. The pull-back fires at most once a night and can be switched off in usage settings.
- **Promise follow-through (v2.10)** — “15 more minutes” is a promise, not an escape: when the snooze runs out and the same app is still in front, the pull-back comes back once — same high-priority banner, no second snooze, just open Moonbell or put the phone down for the night. The weekly recap now counts pull-backs and kept promises, all on the phone.
- **Warm-screen reminder (v2.11)** — once a night, if the system night mode / eye comfort is off (or unreadable on this ROM), a quiet shade note — not a banner — suggests turning it on: one tap opens the display settings, the other says “not tonight”. The usage screen shows the current night-mode state, refreshed when you open it. The reminder has its own switch and works without usage access; detection is read-only, happens only inside the evening check, and adds no permission.
- **Honest ritual windows (v2.12)** — the caffeine, alcohol and hard-workout steps are cutoffs, not moments: their copy states the offset (“8 hours before lights-out”) instead of a fixed clock time that only matched one bedtime. Tonight shows “until 21:30 lights-out” under each one, the row stays bright with “in effect” until lights-out, and after lights-out it ends like any finished step. Dinner, work-shutdown and phone-away copy became time-free the same way.
- **Optional daytime eye care (v2.12)** — off by default: after 40 minutes of continuous screen use between 08:00 and 22:00, one silent 20-20-20 nudge to look about 6 m away for 20 seconds. At most 8 a day, never inside the evening window, and the cap only burns when the note actually posts; it reuses the optional usage access and adds no permission.
- **Reliability you can see (v2.13)** — Background & alarms shows whether last night's alarm chain actually ran, with a green/amber local audit instead of a silent miss.
- **Cumulative nights (v2.13)** — confirmation surfaces say “N nights confirmed” with a counter that only grows; the borrow card shows time used, not time left.
- **Late-night quiet pull-back (v2.13)** — opt-in through usage awareness: at lights-out +90 and +180 minutes, one silent check can return if a watched app is still in front. It never names the app or shows a countdown.
- **Daytime autonomy (v2.13)** — a clean night gets a quiet “got here on your own” line, Tonight puts the next step first, and an opt-in daytime white-space nudge reserves 20 minutes for you earlier in the day.
- **Ritual fold (v2.14)** — the ritual page shows your next step and the two after it; the rest fold behind one row that opens on demand, and after lights-out the page folds to a single “All steps have started” row.
- **Respectful, factual nightly copy (v2.14)** — bedtime reminders state facts instead of debts, usage nudges say “this app” instead of naming it, and the last reminder says the chain stops 45 minutes after lights-out. Borrow notifications report the minutes used correctly.
- **Chinese display serif (v2.14)** — a bundled Noto Serif SC subset (GB2312 level 1 + ASCII + punctuation, ~1.5 MB, OFL) gives Chinese headlines the same serif hierarchy as English.
- **Screen-reader semantics (v2.14)** — setting rows that act as buttons announce as buttons, and the bedtime action is grouped with its target.
- **30-night soak report (v2.14)** — Background & alarms exports one CSV row per night for the last 30 nights: planned lights-out, whether it rang, confirmation time, borrowed minutes and both late-night checks.
- **No-Google-Play-services flavor (v2.14)** — the `foss` flavor builds without Google Play services for F-Droid; the `play` flavor keeps the watch companion.
- **Strict mode** — a full-screen, lock-screen-penetrating bedtime screen. One deliberate press-and-hold of the moon confirms you're in bed; nothing else stops the chain.
- **Exact, self-healing scheduling** — `AlarmManager` alarm-clock alarms rescheduled on boot, timezone changes and app updates. No foreground service, no battery drain.
- **Survives Do Not Disturb** — the bedtime channel uses the alarm audio stream, so it sounds when the system's "allow alarms" switch is on.
- **Honest evidence** — every step shows its evidence grade and citation; the full reference list lives in [docs/SCIENCE.md](docs/SCIENCE.md).
- **Bilingual** — Simplified Chinese by default, English switchable in Settings.
- **Private by design** — no accounts, no analytics, no ads, no network permission.
- **Local-only diagnostics (v0.3)** — opt-in, off by default. Logs are written to a folder you choose and only leave the phone when you share them yourself. No telemetry, no upload.

## The default protocol

Example for a 21:00 lights-out (all offsets configurable via bedtime):

| Time | Step | Why |
|---|---|---|
| 13:00 | Last caffeine | Caffeine 6 h before bed costs ~41 min of sleep |
| 17:00 | Last alcoholic drink | A nightcap fragments the second half of the night |
| 18:00 | Finish dinner | Going to bed overly full can worsen reflux and sleep |
| 18:30 | End hard workouts | Comfort rule — evening exercise doesn't hurt most sleep |
| 19:00 | Dim lights, warm screens | Evening light suppresses melatonin |
| 19:30 | Work offline | A clear boundary between work and wind-down |
| 19:45 | Warm shower or bath | Passive body heating 1–1.5 h before bed helps |
| 20:00 | Phone to the hallway | The single biggest anti-scroll move |
| 20:15 | Bedroom to sleep mode | Cool, dark, quiet — same short sequence every night |
| 20:30 | Dump tomorrow's list | A 5-minute to-do list dump speeds sleep onset |
| 20:45 | In bed with a paper book | Only if drowsy — no feeds, no short videos |
| 21:00 | Lights out | Escalation for 45 min, then stops |

## Install

1. Grab the latest phone APK (`moonbell-v2.14.0.apk`) from [Releases](../../releases).
2. Allow installing apps from this source when Android asks.
3. Open Moonbell, pick your bedtime and wake time, and grant notifications + exact alarms.

**Wear OS watch (optional):** install `moonbell-wear-v2.14.0.apk` on the watch and keep the phone APK installed. Both use the same package name and signing key, so the Wear Data Layer can pair them. On the watch, enable developer options and sideload over ADB (Bluetooth or Wi-Fi debugging). The watch app talks to the phone only over the paired, nearby connection; it never opens a socket. Only global Wear OS watches with Google Play services are supported. Long-press the phone home screen to add the 2×2 Moonbell widget; add the watch tile or the Moonbell countdown complication from the Wear OS pickers. No extra download.

F-Droid metadata is in the repository, but the app is not in the F-Droid index yet; until then use Releases. Release APKs from v0.5.0 onward are signed with Moonbell's stable release key (`CN=Moonbell`), and the phone and watch APKs share that signer (CI verifies it). If you installed a v0.4.0 or earlier debug-signed build, uninstall it once — Android will not accept a key change — then install the latest release (v2.14.0); later releases update in place. F-Droid will re-sign its own builds.

**F-Droid build and the watch companion:** this repository builds one app in two flavors. The Releases build (`play`) includes the Wear Data Layer bridge, so the optional watch app can pair with the phone. The F-Droid build (`foss`) leaves out Google Play services, because that is not a free dependency; it keeps everything else — reminders, escalation, backup, insights — and simply has no watch companion to talk to. Both flavors use the same application ID, so an F-Droid install takes the place of a release install instead of sitting beside it. Because F-Droid signs with its own key, moving from a release build to the F-Droid build needs one uninstall first, the same as the old debug-signed builds above; moving back does the same. Your nights and history live in the app's own storage, so export a backup from Settings before you switch if you want to carry them across.

**HarmonyOS:** the Android APK runs on HarmonyOS 4.x and earlier. HarmonyOS 5/6/7 ("NEXT") cannot install APKs, so this repository also contains a native ArkTS/ArkUI edition in [`harmony/`](harmony/README.md). It is an experimental 0.5.0 alpha: GitHub Actions compiles it, and the [HarmonyOS preview release](https://github.com/watsonagenda/moonbell/releases/tag/harmony-v0.5.0-alpha1) carries an **unsigned** HAP for developers/testers. The 0.5.0 alpha adds the 7-day ritual experiments (one variable, an honest start night, keep-or-restore) and a decluttered home (one Tonight row folds the nightly extras, an Advanced toggle folds the log tools); it keeps the immersive bedside mode, ritual progress bar and service card, matches Android’s after-midnight night window so countdown, progress and confirmation stay on last night until eight hours after lights-out, and shows battery level, charging state, wake time, the time left and the cumulative confirmed nights on the bedside screen. Huawei signing and device testing are deferred until a HarmonyOS device is available; AppGallery is optional and not a current goal.

## Domestic ecosystems

What actually works on Chinese ROMs, bands and watches — and what cannot — is documented
in [docs/DOMESTIC.md](docs/DOMESTIC.md). Short version: the open path is Android Live
Updates (ColorOS 16+, MagicOS 10+, overseas OriginOS 6, community-reported HyperOS 3.1+);
Xiaomi's private 焦点通知/超级岛 needs enterprise certification and a store-signed build, so
FOSS builds do not use it. Chinese bands and most watches only mirror phone notifications;
a native companion and tile ship for Wear OS watches (v0.5.1, global GMS SKUs only). The extra ROM steps are in [docs/BACKGROUND.md](docs/BACKGROUND.md).

## Permissions, and why

| Permission | Why Moonbell needs it |
|---|---|
| Notifications | Every reminder |
| Exact alarms (`USE_EXACT_ALARM`) | The whole point: fire at 20:30, not 20:47 |
| Full-screen intent | Strict-mode bedtime alarm over the lock screen |
| Battery optimization exemption | OEM battery savers kill alarms otherwise |
| Boot completed | Reschedule the alarm window after a reboot |
| Vibration | Gentle haptics |
| Usage access (optional, v0.2) | Detect the app in front and check in on an interval — used only on-device |
| Live card / promoted notifications (Android 16+) | Let the system feature the wind-down countdown on lock screens and islands |

No internet, no location, no accounts.

## Diagnostics (local only)

Settings → Diagnostics. Collection is **off by default** and stays entirely on your
phone: enable it, optionally pick a folder via the system picker, and Moonbell appends
`moonbell-log.txt` there (or in an app-private folder). Nothing is uploaded and the app
has no network permission. If you want to send a log for feedback, tap **Share log…**
and use your own share sheet.

## Roadmap

The full product shape per release lives in [docs/ROADMAP.md](docs/ROADMAP.md).

| Version | Theme | Headline |
|---|---|---|
| v0.1 ✅ | Foundation | Staged ritual, exact alarms, night-sky glass UI |
| v0.2 ✅ | Awareness | Usage access, interval nudges with one-tap states, 简体中文 default + language switch |
| v0.3 ✅ | Friction | Snooze ledger, optional math check, weekly recap, editable step offsets, local-only diagnostics |
| v0.4 ✅ | Ritual & domestic | Morning light anchor, Live Update capsule, wearable-friendly notifications |
| v0.5 ✅ | Wearables | Wear OS companion (watch countdown, next step, “I’m in bed” over nearby Bluetooth) |
| v0.5.1 ✅ | Ambient | 2×2 home widget, wearable tile, locally synthesized rain audio |
| v0.6 🧪 alpha | HarmonyOS | Native ArkTS edition in `harmony/` (0.5.0 alpha; unsigned HAP preview; signing/device test later) |
| v1.0 ✅ | Stable | Alarm/background health check, Chinese-ROM guide, F-Droid metadata, reproducible-build CI |
| v1.1 ✅ | Ambient | Quick Settings tile, “I’m in bed” launcher shortcut, one shared acknowledgement path |
| v2.0 ✅ | Insights | 7/30-night confirmation report, CSV export, 7-day single-variable experiment |
| v2.1 ✅ | Bedside & watch faces | Always-on bedside clock, Wear OS countdown/progress complication, adjustable experiment step and amount |
| v2.2 ✅ | Focus & history | Immersive bedside mode, tonight ritual progress, saved experiment history |
| v2.3 ✅ | Social jetlag | Weekday vs weekend insight, bedside battery/charging, HarmonyOS night-window fix |
| v2.4 ✅ | Consistency | Bedtime-consistency insight, bedside wake glance, HarmonyOS bedside battery |
| v2.5 ✅ | Follow-through | Keep a finished experiment’s change, period-over-period trend, HarmonyOS bedside wake time |
| v2.6 ✅ | Repeat | Try a saved experiment again from history, HarmonyOS bedside streak |
| v2.7 ✅ | Visibility | Experiment status on the Tonight page, watch tile/complication wording localized |
| v2.8 ✅ | Two-way experiments | A ritual step can move earlier or later in the 7-day experiment |
| v2.9 ✅ | Proactive pulls | High-priority pull-back after 45 min in a watched app, eye-comfort shortcut |
| v2.10 ✅ | Promise follow-through | The 15-minute snooze gets one unmissable follow-up; weekly recap counts pull-backs |
| v2.11 ✅ | Warm-screen reminder | A once-a-night quiet note when the system night mode is off, with a settings shortcut |
| v2.12 ✅ | Honest ritual windows & optional daytime eye care | Cutoff steps read as windows; a quiet daytime 20-20-20 reminder, off by default |
| v2.13 ✅ | Reliability & autonomy | Local overnight audit, cumulative confirmed nights, quiet late-night checks, clean-night line and daytime white space |
| v2.14 🚀 | Ritual fold & respectful polish | Ritual page folds to next step + two, neutral nightly copy, bundled Chinese serif, screen-reader semantics, 30-night soak export, foss flavor |
| v2.x | Next | More local experiments and ambient refinements, still with no cloud |

## Build from source

Moonbell is developed **cloud-first**: every push is compiled and unit-tested by GitHub Actions, so you don't need an Android SDK to hack on it — just push a branch and read the logs.

Local build (optional; `play` is the Google Play flavor and `foss` is the F-Droid flavor):

```bash
./gradlew :app:assemblePlayDebug
./gradlew :app:assembleFossDebug
```

Requirements: JDK 17+ and an Android SDK with API 36. The first Gradle run downloads everything.

## Tech

Kotlin 2.4 · Jetpack Compose (BOM 2026.11) · Material 3 · custom liquid-glass finish (Haze refraction available behind a debug flag) · DataStore · AlarmManager · minSdk 26 · targetSdk 36.

## Contributing

Issues and pull requests are welcome. Keep the philosophy intact: calm design, honest science, no dark patterns, no network.

## License

[MIT](LICENSE) © 2026 Moonbell contributors.

Fonts: [Instrument Serif](https://github.com/google/fonts/tree/main/ofl/instrumentserif), [Manrope](https://github.com/google/fonts/tree/main/ofl/manrope) and a bundled subset of [Noto Serif SC](https://github.com/google/fonts/tree/main/ofl/notoserifsc), SIL Open Font License 1.1 (licenses in `licenses/`). Icons: Material Icons, Apache 2.0. [Haze](https://github.com/chrisbanes/haze), Apache 2.0.
