# Moonbell for HarmonyOS (experimental)

This is the **native HarmonyOS NEXT** edition of Moonbell, living in the same repository as
the Android app. It is a ground-up ArkTS/ArkUI rewrite — HarmonyOS 5/6/7 cannot install
Android APKs, so no Kotlin code is reused.

## Status

- **v0.2.0 alpha**: staged wind-down reminders, alarm-channel bedtime reminder with
  snooze/close actions, in-app “I’m in bed” confirmation with streaks, nightly + weekly
  snooze ledger with a weekly recap, local-only diagnostics with system-share export/clear,
  Simplified Chinese + English.
- **Builds in GitHub Actions** (`.github/workflows/harmony.yml`, unsigned HAP artifact;
  see the `harmony-v0.2.0-alpha1` preview release). Huawei signing is required before
  installing on a device; signing and device testing are deferred until a HarmonyOS device is available.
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
| 12-step wind-down timeline | ✅ daily proxy alarm reminders |
| Escalating +10/+20/+30 chain | ⚠️ one alarm-channel reminder ringing up to 30 min with snooze, instead of a text escalation chain |
| Full-screen bedtime takeover | ❌ impossible for third-party apps (`maxScreenWantAgent` is reserved) |
| In-app “I’m in bed” + streak | ✅ |
| Snooze ledger | ✅ nightly budget (weekly budget on the roadmap) |
| Usage awareness / app-aware escalation | ❌ no public third-party API |
| Local diagnostics log | ✅ app sandbox; export/share is a follow-up |
| Simplified Chinese default + English | ✅ |

## Roadmap for the HarmonyOS edition

1. Harden reminder scheduling and device testing (Huawei capability review for
   `PUBLISH_AGENT_REMINDER`; the system manages reminders after the app is frozen).
2. Diagnostics export/share and weekly ledger.
3. Live View (实况窗) wind-down capsule once the app has a scenario entitlement.
4. Optional AppGallery listing, privacy policy and privacy labels — only if distribution is ever wanted.
