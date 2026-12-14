# Soak: 30 nights on a real phone

The one thing that decides whether Moonbell works is whether the reminder actually
sounds at 22:00 on a real phone, after a week of normal use. This is the run that
produces that evidence, and the report that holds it.

## Before you start

1. Install the release APK (not a debug build) from the latest GitHub release.
2. Open **Settings → Reliability** and walk the health rows. Notifications, exact
   alarms and battery "don't optimize" must all be green. The OEM section at the
   bottom is not optional on MIUI / HyperOS / ColorOS — do those steps once.
3. Run the **test alarm** on that same screen and confirm it arrives. If the test
   alarm is dropped, fix that first; a 30-night run on a phone that drops alarms
   only proves the phone is broken.
4. **Keep the bedtime schedule unchanged for the whole run.** Every night's planned
   lights-out is frozen at the moment you confirm it; if you move your bedtime
   mid-run, nights exported afterwards infer their planned time from the new one.
5. Leave diagnostics alone unless you are sending something to us. The soak report
   does not need diagnostics to be on.

## Every morning

Open **Settings → Reliability**. The audit line at the top is the whole verdict:

| Audit says | Meaning | What to do |
| ---|---|---|
| Green, minutes since lights-out | The chain rang last night | Nothing. This is the normal case. |
| Red / stale | Last night's lights-out is missing or too old | Tap **"Last night didn't ring"** on that screen. It attaches the audit trail to your report. |
| "No data yet" | The audit ring has not seen a lights-out since the buffer was reset | Only expected on a fresh install. |

## Every week

Same screen, **Export soak report**. Share it to yourself (Notes, mail, a folder —
wherever you keep it) and keep one file per week, 4 files for a 30-night run.

The CSV has one row per night and these columns:

```text
night,planned_lights_out_at,lights_out_fired_at,confirmed_at,borrowed_minutes,late_night_90_checked_at,late_night_90_fired_at,late_night_180_checked_at,late_night_180_fired_at
```

- `lights_out_fired_at` is the one that matters most. Empty means the bedtime alarm
  never reached the phone that night.
- `late_night_90_checked_at` empty but `late_night_90_fired_at` empty too means the
  check alarm never arrived; checked-but-not-fired means it arrived and correctly
  decided not to nag.
- `borrowed_minutes` counts the 5-minute escapes you took that night, not app usage.

## What counts as a failure

Any of these is a real failure and should be reported, not absorbed:

1. `lights_out_fired_at` empty on a night you were home and asleep.
2. Lights-out rang more than 60 minutes late.
3. The bedtime chain rang after you confirmed bedtime (the chain should stop).
4. A late-night check alarm arrived but posted no notification when a watched app
   was in the foreground.
5. You found the app force-stopped or killed by a cleaner app.

Nothing here is a failure: a night you stayed out on purpose, a night you put the
phone in another room, or a night you turned the ringer off yourself.

## When something fails

1. On the Reliability screen, tap **"Last night didn't ring"**. It writes the audit
   trail into the diagnostics log and opens the share sheet.
2. Export the soak report from the same screen.
3. Send both together, plus what you remember: were you home, was the phone
   charging, did the screen show the notification but not sound.

## What the report is not

It never leaves your phone unless you share it: no network, no account, no
identifier. Empty cells are the point — a night that missed must stay visible as an
empty row rather than quietly disappearing from the record.
