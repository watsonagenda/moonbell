# Moonbell for HarmonyOS (experimental)

This is the **native HarmonyOS NEXT** edition of Moonbell, living in the same repository as
the Android app. It is a ground-up ArkTS/ArkUI rewrite — HarmonyOS 5/6/7 cannot install
Android APKs, so no Kotlin code is reused.

## Status

- **v0.5.0 alpha**: an immersive bedside mode (dimmed, keep-screen-on big clock with the
  lights-out countdown and next step; the status and navigation bars are hidden while it
  is open and restored on exit; screen-on is released after confirming), a Tonight ritual
  progress bar, a 2×2 home-screen service card (lights-out, countdown, next step, tap to
  open), per-step on/off switches and 15-minute offset editing for the wind-down ritual,
  staged reminders that follow those choices, the alarm-channel bedtime reminder with
  snooze/close actions, in-app “确认就寝 / Confirm bedtime” confirmation with a cumulative confirmed-nights count, nightly + weekly
  snooze ledger with a weekly recap, local-only diagnostics with system-share
  export/clear, Simplified Chinese + English. The night window now matches Android: after
  midnight the countdown, progress and confirmation stay on the night in progress until
  eight hours after lights-out. The bedside screen also shows battery level and charging state, and while the night is in progress it shows the wake time, the time left and the cumulative confirmed nights.
 7-day single-variable experiments: pick an enabled ritual step, move it earlier or later by
 15–60 minutes, and the step is locked while the run counts seven honest nights (a run
 started after lights-out begins the next evening); at the end keep the tested time or
 restore the original. Android's confirmation-delay comparisons stay Android-only: the
 HarmonyOS edition keeps the experiment mechanics without the insight charts.
- **Builds in GitHub Actions** (`.github/workflows/harmony.yml`), and the unsigned HAP is
  published in the `harmony-v0.5.0-alpha1` preview release. Huawei signing is required
  before installing on a device; signing and device testing are deferred until a HarmonyOS
  device is available.
- **Not available on HarmonyOS**: usage awareness / app-aware escalation (system-only
  APIs) and full-screen lock-screen takeover (reserved API). The Android edition keeps
  those features; the HarmonyOS edition is intentionally reminder-only.
- Distribution: AppGallery is optional and not a current goal. HAP sideloading is
  developer-only (UDID-bound debug signing), so the GitHub Release carries a build
  artifact for developers/testers until a HarmonyOS device and signing setup exist.

## Build from source

Prerequisites: DevEco Studio (latest, API 26 / HarmonyOS 7) or Huawei command-line tools.

```bash
cd harmony
ohpm install --all
hvigorw assembleHap --mode module -p product=default -p buildMode=debug --no-daemon
```

Or open the `harmony/` folder directly in DevEco Studio.

CI: `.github/workflows/harmony.yml` builds a debug HAP on GitHub Actions with
[ErBWs/setup-ohos](https://github.com/ErBWs/setup-ohos). Signing with Huawei-issued
certificates/profiles is required before installing on a device; configure
`signingConfigs` in `build-profile.json5` (or let DevEco auto-sign) and never commit the
certificate material.

## Permissions

| Permission | Why |
|---|---|
| `ohos.permission.PUBLISH_AGENT_REMINDER` | System proxy reminders (agent-powered reminders) |
| `ohos.permission.VIBRATE` | Alarm/reminder vibration |

No internet permission.

## What maps from Android, and what does not

| Android feature | HarmonyOS edition |
|---|---|
| 12-step wind-down timeline | ✅ daily proxy alarm reminders; each step can be switched off or moved ±60 min in 15-minute steps |
| Bedside clock | ✅ keep-screen-on, dimmed big clock with countdown, next step and confirmation (brightness/keep-screen restored on exit) |
| 2×2 home widget | ✅ ArkTS service card with bedtime, countdown, next step and cumulative confirmed nights; refreshed immediately by the app and every 30 min as a fallback |
| Escalating +10/+20/+30 chain | ⚠️ one alarm-channel reminder ringing up to 30 min with snooze, instead of a text escalation chain |
| Full-screen bedtime takeover | ❌ impossible for third-party apps (`maxScreenWantAgent` is reserved) |
| In-app “确认就寝 / Confirm bedtime” + cumulative confirmed nights | ✅ |
| Snooze ledger | ✅ nightly and weekly budgets with a weekly recap |
| Usage awareness / app-aware escalation | ❌ no public third-party API |
| Local diagnostics log | ✅ app sandbox; optional system-share export and clear |
| Simplified Chinese default + English | ✅ |

## Roadmap for the HarmonyOS edition

1. Harden reminder scheduling and device testing (Huawei capability review for
   `PUBLISH_AGENT_REMINDER`; the system manages reminders after the app is frozen).
2. Live View (实况窗) wind-down capsule once the app has a scenario entitlement.
3. Optional AppGallery listing, privacy policy and privacy labels — only if distribution is ever wanted.
