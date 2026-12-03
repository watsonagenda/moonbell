# Background survival and alarm health

Moonbell does not need a foreground service to remind you. Lights-out and escalation use
`AlarmManager.setAlarmClock()`; the other ritual steps use `setExactAndAllowWhileIdle()`.
`ReminderReceiver` posts a notification from the alarm broadcast. The optional local rain
is the only foreground service (`mediaPlayback`) and is started by the user from Tonight.

That design still depends on four things:

| Requirement | Why | Where |
|---|---|---|
| Notifications (`POST_NOTIFICATIONS`, API 33+) | every reminder and the full-screen alarm | Settings → 后台与闹钟 |
| Exact alarms (`USE_EXACT_ALARM`, `SCHEDULE_EXACT_ALARM` for old devices) | fire at the chosen minute, not whenever Doze wakes up | Settings → 后台与闹钟 |
| Battery-optimization exemption | Doze/App Standby and OEM freezers; also lifts some Android 12+ background-FGS restrictions | Settings → 后台与闹钟 |
| Full-screen intent (API 34+) | strict-mode bedtime screen over the lock screen | Settings → 后台与闹钟 |

The `后台与闹钟 / Background & alarms` screen (Settings → 后台与闹钟) checks all of these,
can send a real 10-second test alarm through `AlarmManager`, and opens the relevant system
pages. The test is a true alarm broadcast, not a fake toast.

## Chinese ROM survival guide

Vendor autostart pages are not a public Android API. Component names differ by ROM, region
and point release; some builds do not export them. Moonbell only **opens the page** — it
never force-stops other apps, uses an accessibility service, or changes another app's
settings. Every attempt is wrapped and the final fallback is the system app-info page.

| Family | Manual path | Moonbell tries |
|---|---|---|
| Xiaomi HyperOS / MIUI | Settings → Apps → Manage apps → Moonbell → Autostart on; Battery saver → No restrictions; optionally lock the recents card | `com.miui.securitycenter/...AutoStartManagementActivity`, then MIUI power settings |
| OPPO / OnePlus / realme ColorOS | Settings → Battery → App battery management → Moonbell → allow auto-launch and background activity; alternatively Settings → Apps → Auto-launch | `com.oplus.safecenter`, `com.oplus.battery`, `com.coloros.safecenter`, `com.oppo.safe` startup pages |
| vivo / iQOO OriginOS / Funtouch | Settings → Apps & permissions → Permission manager → Autostart → allow; Settings → Battery → Background power consumption → allow high background power | `com.vivo.permissionmanager/...BgStartUpManagerActivity`, iQOO secure whitelist |
| HONOR MagicOS | Settings → Apps → App launch → Moonbell → Manage manually → allow auto-launch, secondary launch and background activity | `com.hihonor.systemmanager/...StartupNormalAppListActivity` and battery page |
| Huawei HarmonyOS 4.x / EMUI | Settings → Apps & services → App launch → Moonbell → Manage manually → enable all three | `com.huawei.systemmanager/...StartupNormalAppListActivity`, app control and protected apps |
| Samsung One UI | Settings → Battery → Background usage limits → Never sleeping apps → add Moonbell; Apps → Moonbell → Battery → Unrestricted | Samsung battery and RAM managers |
| Stock Android 15/16 | Apps → Moonbell → App battery usage → Unrestricted; Special app access → Alarms & reminders / Battery optimization | AOSP settings only |

The screen shows the detected family and a five-step checklist. If a vendor page is absent,
Moonbell falls back to app info and says so. The checklist acknowledgment is stored locally;
it cannot prove that the vendor setting was applied, because Android exposes no read API.

## Android 12+ restrictions

- An app in the background cannot start a foreground service except in exemptions
  (visible activity, notification action, exact alarm, boot/time change, battery
  exemption, etc.). Moonbell does not start an FGS from an alarm.
- Android 14 adds foreground-service types and while-in-use checks. The optional rain is
  UI-started with the `mediaPlayback` type and a `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
  permission.
- Android 15 forbids starting a `mediaPlayback` FGS from `BOOT_COMPLETED`. Moonbell's boot
  receiver only reschedules alarms.
- Android 16 adds promoted Live Updates (already used when available) and tighter intent
  matching, which is why all vendor intents are guarded.

## Maintenance

When a vendor changes a component, users see the fallback rather than a crash. Update the
candidate list in `data/OemGuidance.kt`, the localized steps in `strings.xml`, and this
page together. Keep the checklist guidance-only; do not add accessibility-based blockers
or force-stop behavior.
