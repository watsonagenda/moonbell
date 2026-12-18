# Domestic ecosystems — what Moonbell can and cannot do

Moonbell is local-first and has **no INTERNET permission**. That single rule decides most
of this page: every vendor integration that depends on a cloud push channel or an
enterprise account is out of scope, even when it looks attractive. What remains is the
open Android surface — Live Updates, notification mirroring, and (for watches) Wear OS.

## 1. Chinese ROM "islands" / live capsules

### What we ship (v0.4)

During the last two hours before lights-out, Moonbell posts one **Live Update** card:

- Android 16+ `Notification.ProgressStyle`, one point per ritual step, a chronometer that
  counts down to lights-out, and one action: **确认就寝 / Confirm bedtime**.
- The notification is ongoing and silent (`wind_down_live` channel, IMPORTANCE_LOW), and it
  requests promotion only when
  `Build.VERSION.SDK_INT >= 36 && NotificationManager.canPostPromotedNotifications()`.
- It is cancelled the moment you confirm bedtime (or complete tonight's flow). It is never
  the only reminder: every step keeps its own clearable notification.

### Which ROMs will show it

Promotion is always the system's decision, never guaranteed.

| ROM | What happens |
|---|---|
| **ColorOS 16+ / realme UI** | Implements Android 16 Live Updates; the fluid-cloud capsule can render our card. Some builds default the per-app switch off — the user may need to enable it. |
| **MagicOS 10+ (HONOR)** | Officially consumes Android Live Updates without an Honor SDK (demo: timer app in the 灵动胶囊). Older MagicOS falls back to a normal notification. |
| **OriginOS 6 (overseas)** | Integrates Android Live Updates. **China OriginOS 6 does not** (no `POST_PROMOTED_NOTIFICATIONS`) and strips `notification.superx.*` unless whitelisted. |
| **HyperOS 3.1+ (Xiaomi)** | Community-tested to promote standard Android Live Updates into 超级岛, but this is **not** in Xiaomi's official docs and cannot be promised. |
| **Stock Android 16/17** | The card appears as an expanded live card and status-bar chip. |

### Xiaomi 焦点通知 / 超级岛 (private path) — deliberately not used

Xiaomi's officially documented island path is not an open API: it needs enterprise
developer certification, a domestic Xiaomi Store listing, a signature-bound App ID,
scenario review (including UI), an OAID whitelist, and a 7–15 day gray rollout.
Debug-signed / sideloaded builds cannot pass the signature check, and our
no-network design rules out MiPush. A plain ongoing notification does **not** enter the
island. We therefore do not attach `miui.focus.param`; we only log the capability
(`canShowFocus`, `notification_focus_protocol`) to the local diagnostics file so users can
see why an island may not appear.

vivo 原子岛, OPPO's deep fluid cloud (UPK), HONOR YOYO 建议 and Huawei 实况窗 have the same
shape: private, whitelisted, app-store/enterprise-gated. They are documented here rather
than half-implemented.

## 2. Wearables

The only wearable platform an independent open-source app can build for, distribute and test is
**Wear OS**. Everything else is notification mirroring — which Moonbell already supports,
with one caveat: some bands drop *ongoing* notifications, so the ritual steps are short,
clearable notifications, while the ongoing capsule is a separate card for phones/islands.

| Device family | Platform | App support | Moonbell plan |
|---|---|---|---|
| Xiaomi Watch 2 / 2 Pro, Xiaomi Watch 5 | Wear OS 5/6 (global SKUs) | Full Wear OS apps | **Native companion + tile (v0.5.1)** ✅ |
| OPPO Watch X2 / X3, OnePlus Watch, Samsung Galaxy Watch, Pixel Watch | Wear OS 5/6/7 | Full Wear OS apps | **Native companion + tile (v0.5.1)** ✅ |
| Xiaomi Smart Band 8 Pro–11, Watch S3/S4/S5, REDMI Watch 5 | Vela / HyperOS watch | Vela JS quick apps, partner-gated install | Notification mirroring; optional Xiaomi focus bridge if Xiaomi grants permission |
| Huawei Watch 5/6/Ultimate | HarmonyOS 5+ watch | Curated AppGallery apps (review required) | Notification mirroring; native app deferred |
| Huawei Watch GT/Fit/Band | HarmonyOS lite | Curated only | Notification mirroring |
| OPPO ColorOS Watch, vivo BlueOS, HONOR MagicOS watches | RTOS | Curated stores / enterprise-gated | Notification mirroring |
| Amazfit (Zepp OS) | Zepp OS 4/5 | Public SDK, app store | Optional future target |

The in-app 后台与闹钟 screen has the exact vendor paths, health checks and a real test
alarm; see [BACKGROUND.md](BACKGROUND.md).

Mirroring limits to keep in mind: text only, no custom action buttons on most bands;
Mi Band 10 shows about 200 characters and may drop pinned/ongoing notifications when
pinning is enabled; Huawei can mute band alerts while the phone is in use. Moonbell's
step notifications are designed to stay short, clearable and emoji-independent where it
matters.

### Wear OS companion (v0.5.1, shipped)

- A separate `:wear` APK (`moonbell-wear-v1.0.0.apk`) with the lights-out countdown, the
  next ritual step and one **确认就寝 / Confirm bedtime** button. Same `applicationId` and
  signing key as the phone APK; install both.
- Phone bridge in `:app` accepts the confirmation and routes it through the existing
  strict-mode acknowledge path (cumulative confirmed nights, cancel notifications + escalation, dismiss the
  full-screen bedtime screen). State is pushed to the watch on launch, on request and on
  every settings change.
- Only nodes with `isNearby == true` are addressed, so messages use the paired Bluetooth
  connection. The phone APK keeps **no INTERNET permission**; CI checks the merged manifest
  and fails if one appears.
- v0.5.1 adds the **Wear OS tile**, the **2×2 phone widget** and a locally synthesized
  **rain loop** (media foreground service, Stop action, 60-minute cap). The tile is part of
  the watch APK; the widget is part of the phone APK.
- Global Wear OS watches with GMS only — Chinese Vela/HarmonyOS/RTOS bands remain
  notification-mirroring only.

## 3. HarmonyOS

HarmonyOS is two incompatible worlds:

- **HarmonyOS 4.x (AOSP-based)** — our existing APK installs and runs (no GMS needed). Turn
  off Huawei's automatic launch management and allow auto-start/secondary-launch/background
  activity, otherwise alarms and reboot rescheduling get killed. This is the only
  HarmonyOS line the APK reaches.
- **HarmonyOS 5/6/7 ("NEXT", native-only)** — cannot install APKs; 103M+ devices by late
  2026. A "HarmonyOS version" is therefore a ground-up ArkTS/ArkUI rewrite, not a port.

### What a HarmonyOS edition could and could not keep

| Feature | HarmonyOS NEXT |
|---|---|
| Staged wind-down reminders | ✅ via `reminderAgentManager` proxy reminders (sleep reminders are an eligible scenario; system-owned and survive app kill/reboot) |
| Escalating bedtime alarm | ✅ reminder chain with custom alarm-channel ringtone, up to 30-minute ring, snooze button |
| Full-screen lock-screen takeover | ❌ `maxScreenWantAgent` is reserved/unusable; only Live View (entitlement-gated) provides a sanctioned lock-screen surface |
| In-app bedtime confirm | ✅ user taps the reminder to open the app |
| Usage awareness / app-aware escalation | ❌ third-party usage APIs are system-only; Screen Time Guard requires an enterprise ACL |
| Snooze ledger, weekly recap of self-reports, diagnostics, bilingual UI | ✅ |

So a HarmonyOS edition is necessarily a **reminder-only companion**, not parity: no
usage-awareness, no over-lock-screen takeover.

### Distribution, build, effort

- Distribution: AppGallery only for ordinary users; HAP sideloading is developer-only
  (UDID-bound debug signing). An offline app can declare itself 单机APP; a privacy policy
  URL is still required. No comparable open distribution channel exists.
- CI: feasible on GitHub Actions with Huawei's Linux Command Line Tools +
  `ErBWs/setup-ohos@v2` + `hvigorw`; signing needs AGC-issued certificates/profiles
  (first-time certificate creation is easiest once on macOS/Windows); secrets in CI.
- Effort: roughly 1.5–2.5 person-months for a minimal v1 (staged reminders, alarm chain,
  snooze ledger, diagnostics, bilingual), 3–4 person-months for polished parity-minus.
  Proxy-reminder capability review takes about 8 working days; Live View review about 7.
- Plan/status: the edition lives in **`harmony/` in this repository** (one repo, one
  releases page, per the user's preference) rather than a separate project. Version
  0.5.0 alpha compiles in GitHub Actions and is published as an **unsigned** HAP in the
  `harmony-v0.5.0-alpha1` preview release; Huawei signing, device testing and AppGallery
  listing are next. Live View 实况窗 remains a later entitlement-gated enhancement (a
  wind-down countdown capsule), not the alarm mechanism.

Until then, the honest statement in the README is: the APK supports HarmonyOS 4.x and
earlier; HarmonyOS 5/6/7 requires the future native edition. Re-signing or wrapping the
APK cannot change this, and the 卓易通 Android container is not a supported path.

