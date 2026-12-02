# Alarm reliability (read this if a reminder ever misses)

Moonbell schedules **alarm-clock class** alarms (`AlarmManager.setAlarmClock`) for the
bedtime and escalation waves, and exact `setExactAndAllowWhileIdle` alarms for the
gentle wind-down steps. That is the most reliable mechanism Android offers a
third-party app without a foreground service. It survives Doze, app standby, and
process death. Two things can still defeat it — and both have countermeasures.

## 1. The OS-level cases

| Situation | What happens | What to do |
|---|---|---|
| **Force-stop** (Settings → Apps → Force stop, or some "cleaner" apps) | Every alarm, job and pending intent is cancelled, and the package enters the *stopped state*. Nothing (not even WorkManager) can revive it until the app is opened again. | Reopen Moonbell once; the rolling 7-night window is reseeded. Swiping from Recents does **not** force-stop. |
| **Do Not Disturb** | The bedtime channel uses the alarm audio stream, so it sounds when the DND mode allows alarms ("Alarms only" or Priority with alarms). **Total silence** blocks even alarms. | Check your DND schedule, or allow alarms. |
| **Notification permission denied** | The alarm has no way to alert you; the full-screen intent shows nothing. | Grant notifications; Moonbell's Settings marks it red. |
| **"Notification cooldown"** (Android 15+) | The system may quiet repeated notifications from one app for up to 2 minutes. Alarm-class audio is normally exempt. | If reminders feel muted, allow Moonbell as an exception in Settings → Notifications. |

No third-party app can circumvent force-stop or "Total silence" — these are platform
guarantees for the user. We surface both in the UI instead of pretending otherwise.

## 2. Aggressive OEM ROMs (the big one in China)

Xiaomi (MIUI/HyperOS), Huawei (EMUI/HarmonyOS), OPPO/OnePlus (ColorOS), vivo
(OriginOS) and Samsung (One UI) ship battery managers that ignore standard Android
APIs and can silently kill scheduled alarms. Please do these once after installing:

### Xiaomi / Redmi (MIUI, HyperOS)

1. Settings → Apps → Moonbell → **Autostart** → allow.
2. Settings → Apps → Moonbell → Battery saver → **No restrictions**.
3. Recents screen → long-press Moonbell card → lock 🔒 (prevents "clean all").
4. Settings → Battery → Battery optimization → Moonbell → **Don't optimize**.

### Huawei / Honor (EMUI, HarmonyOS)

1. Settings → Battery → **App launch** → Moonbell → manage manually: enable
   Auto-launch, Secondary launch and Run in background.
2. Settings → Apps → Moonbell → Battery → **Power-intensive prompt** off.
3. Lock the Moonbell card in Recents.

### OPPO / OnePlus / realme (ColorOS)

1. Settings → Battery → **App battery management** → Moonbell → allow background
   activity / "Don't optimize".
2. Settings → Apps → Moonbell → **Allow auto launch**.
3. Lock the app card in Recents ("Lock" in the recent-tasks menu).

### vivo / iQOO (OriginOS)

1. Settings → Battery → Background power consumption management → Moonbell → allow.
2. Settings → Apps → Moonbell → **Autostart** on.
3. i管家 (iManager) → App manager → Moonbell → allow background.

### Samsung (One UI)

1. Settings → Battery → Background usage limits → make sure Moonbell is **not** in
   "Sleeping apps" or "Deep sleeping apps".
2. Settings → Apps → Moonbell → Battery → **Unrestricted**.

### Stock Android / Pixel

Nothing to do beyond the battery-optimization exemption Moonbell already asks for in
Settings.

> **Tip:** Moonbell's Settings screen has one-tap entries for the standard
> notification / exact-alarm / battery-optimization screens. The OEM menus above live
> behind vendor settings and cannot be deep-linked reliably; the
> [dontkillmyapp.com](https://dontkillmyapp.com) project tracks them per vendor.

## 3. Usage awareness (v0.2)

Usage checks are a second, behavior-driven loop: an exact alarm fires every N minutes
inside your evening window, the receiver reads the foreground app through Android's
usage access, and it posts a nudge only when a watched app is actually in front.

- **Usage access** is a manual AppOps grant (Settings → Special app access → Usage
  access). If it is revoked, usage nudges stop silently; the time-based wind-down and
  bedtime alarms are unaffected.
- No foreground service is used; each check schedules the next one. When the screen is
  off or locked, checks are skipped — there is nobody to nudge.
- Moonbell cannot close other apps. Android gives no non-invasive way to do that, and
  accessibility-based blockers are fragile and privacy-hostile. v0.3 adds voluntary
  friction (a snooze ledger), not force-closing.

## 4. Why there is no foreground service

A foreground service would add a permanent notification and drain battery without
improving exactness: alarm-clock alarms already wake the process and fire the
notification + full-screen intent. Moonbell therefore schedules a *rolling window*
(seven nights) and reseeds it from every entry point — app open, boot, timezone change,
exact-alarm permission change, and settings edits. One missed delivery cannot kill the
night.
