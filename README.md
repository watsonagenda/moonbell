# 晚钟 · Moonbell

**A bedtime companion that starts winding you down hours before bed — and doesn't take "one more video" for an answer.**

Moonbell is a free, open-source Android app. You tell it when you want to be asleep; it computes an evidence-based wind-down routine backwards from that moment, nudges you through it, and then gets stubborn at bedtime until you confirm you're actually in bed.

English | [简体中文](README.zh-CN.md)

---

## Why Moonbell exists

Scrolling past bedtime isn't a willpower problem — it's a design problem. By the time a bedtime alarm fires, the decision was already lost: you're in bed, phone in hand, one more video away from 1 a.m.

The research points the same way:

- Caffeine **6 hours** before bed still costs about an hour of sleep ([Drake et al., 2013](https://doi.org/10.5664/jcsm.3170)).
- Evening light suppresses melatonin and delays the circadian clock ([Chang et al., 2015](https://doi.org/10.1073/pnas.1418490112)).
- A 5-minute **to-do list dump** before bed helps you fall asleep faster ([Scullin et al., 2018](https://doi.org/10.1037/xge0000465)).
- A warm shower **1–2 hours** before bed shortens sleep onset ([Haghayegh et al., 2019](https://doi.org/10.1016/j.smrv.2019.06.005)).

So Moonbell doesn't just ring once. It stages the whole evening: a quiet, science-backed cue cascade starting two hours before lights-out, then an escalating, full-screen bedtime alarm that keeps going until you're in bed.

The open-source corner of this space is nearly vacant: the closest prior art, [GotoSleep](https://github.com/CorvetteCole/GotoSleep), was archived in 2020 and delisted. Commercial apps have a single bedtime notification. Nobody combines a staged scientific routine, unmissable escalation, and a genuinely beautiful night-sky UI. That's Moonbell.

## Features

- **Staged wind-down protocol** — 9 science-backed steps from an afternoon caffeine cutoff to lights-out, timed backwards from *your* bedtime.
- **Escalating bedtime alarm** — at lights-out, reminders repeat on a tightening schedule (3 → 6 → 9 … minutes) with a tone that hardens from gentle to *actually go to bed*.
- **Strict mode** — a full-screen, lock-screen-penetrating bedtime screen. One deliberate press-and-hold of the moon confirms you're in bed; nothing else stops the chain.
- **Exact, self-healing scheduling** — `AlarmManager` alarm-clock alarms rescheduled on boot, timezone changes and app updates. No foreground service, no battery drain.
- **Survives Do Not Disturb** — the bedtime channel uses the alarm audio stream, so it sounds when the system's "allow alarms" switch is on.
- **Honest evidence** — every step shows its evidence grade and citation; the full reference list lives in [docs/SCIENCE.md](docs/SCIENCE.md).
- **Bilingual** — English and 简体中文 out of the box.
- **Private by design** — no accounts, no analytics, no ads, no network permission.

## The default protocol

Example for a 21:00 lights-out (all offsets configurable via bedtime):

| Time | Step | Why |
|---|---|---|
| 13:00 | Last caffeine | Caffeine 6 h before bed costs ~1 h of sleep |
| 17:00 | Wrap up hard workouts | Let the body cool down and wind down |
| 18:00 | Close the kitchen | Big meals and alcohol fragment sleep |
| 19:00 | Dim the lights | Bright light suppresses melatonin |
| 19:30 | Park the day | A 5-minute to-do list dump speeds sleep onset |
| 19:45 | Warm shower | Passive body heating 1–2 h before bed helps |
| 20:30 | Phone to its charger | The single biggest anti-scroll move |
| 20:45 | Wind down in bed | Cool, dark, slow breathing |
| 21:00 | Lights out | Escalation begins until you're in bed |

## Install

1. Grab the latest APK from [Releases](../../releases).
2. Allow installing apps from this source when Android asks.
3. Open Moonbell, pick your bedtime and wake time, and grant notifications + exact alarms.

The APK is debug-signed for now (normal for pre-1.0 open-source sideloading); F-Droid will re-sign its own builds. Sideloading onto a personal device is expected and fine.

## Permissions, and why

| Permission | Why Moonbell needs it |
|---|---|
| Notifications | Every reminder |
| Exact alarms (`USE_EXACT_ALARM`) | The whole point: fire at 20:30, not 20:47 |
| Full-screen intent | Strict-mode bedtime alarm over the lock screen |
| Battery optimization exemption | OEM battery savers kill alarms otherwise |
| Boot completed | Reschedule the alarm window after a reboot |
| Vibration | Gentle haptics |

No internet, no location, no usage access, no accounts.

## Build from source

Moonbell is developed **cloud-first**: every push is compiled and unit-tested by GitHub Actions, so you don't need an Android SDK to hack on it — just push a branch and read the logs.

Local build (optional):

```bash
./gradlew :app:assembleDebug
```

Requirements: JDK 17+ and an Android SDK with API 36. The first Gradle run downloads everything.

## Tech

Kotlin 2.4 · Jetpack Compose (BOM 2026.11) · Material 3 · [Haze](https://github.com/chrisbanes/haze) liquid glass · DataStore · AlarmManager · minSdk 26 · targetSdk 36.

## Roadmap

- [ ] Play/F-Droid metadata and reproducible release signing
- [ ] Last-snooze ledger ("borrow 5 minutes from tomorrow" budget)
- [ ] Optional phone-use awareness at bedtime (usage access)
- [ ] Morning light anchor notification
- [ ] Widgets and Wear OS companion

## Contributing

Issues and pull requests are welcome. Keep the philosophy intact: calm design, honest science, no dark patterns, no network.

## License

[MIT](LICENSE) © 2026 Moonbell contributors.

Fonts: [Instrument Serif](https://github.com/google/fonts/tree/main/ofl/instrumentserif) and [Manrope](https://github.com/google/fonts/tree/main/ofl/manrope), SIL Open Font License 1.1 (licenses in `licenses/`). Icons: Material Icons, Apache 2.0. [Haze](https://github.com/chrisbanes/haze), Apache 2.0.
