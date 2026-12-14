# Moonbell for Wear OS

This is the native Wear OS companion for Moonbell. It lives in the same repository and
uses the **same `applicationId` and signing key** as the phone app, so the Wear Data Layer
trusts the pair.

## What it does

- Shows the lights-out clock and a live countdown.
- Shows the next wind-down step (for example, “Phone to the hallway”) and its time.
- Shows tonight’s confirmation state and cumulative confirmed nights.
- One **确认就寝 / Confirm bedtime** button sends a nearby-node message to the phone. The phone
  confirms the night through the same path as its own button: the cumulative count grows,
  notifications and the escalation chain stop, and the full-screen bedtime screen closes.
- Refreshes automatically; if the watch starts before the phone, it asks the phone for
  state again.
- A **Wear OS tile** shows the bedtime, next step and confirmation state; tap it to open
  the watch app. The tile refreshes when new state arrives.
- A **watch-face complication** offers the lights-out countdown as short text and, on
  watch faces that support ranged values, a wind-down progress ring. Tap it to open the
  watch app; it refreshes whenever the phone pushes new state.

## What it deliberately does not do

- No account, no cloud, no socket. Messages are restricted to nodes with
  `isNearby == true` and travel over the paired Bluetooth connection via Google Play
  services. The phone APK has no `INTERNET` permission (CI checks the merged manifest).
- No usage data leaves the phone. The watch receives only the bedtime, the next step title
  and time, the confirmation flag and the cumulative confirmed nights.

## Requirements

- A **global Wear OS 3+ watch with Google Play services** (Xiaomi Watch 2/2 Pro and
  Watch 5, OPPO Watch X2/X3, OnePlus Watch, Samsung Galaxy Watch, Pixel Watch). Chinese
  Vela/HarmonyOS/RTOS bands cannot install this APK; they still mirror phone notifications.
- The phone APK installed and paired with the watch through the Wear OS app.
- Both release APKs are signed with Moonbell's stable release key (`CN=Moonbell`); CI verifies the signer matches. If you had a pre-v0.5.0 debug-signed phone build, uninstall it once before installing the latest release.

## Install

1. Install `moonbell-v2.13.0.apk` on the phone as usual.
2. On the watch, enable developer options, then sideload the watch APK over ADB (Bluetooth
   or Wi-Fi debugging):

   ```bash
   adb install -r moonbell-wear-v2.13.0.apk
   ```

3. Open Moonbell on the watch. If the phone app is installed and paired, the watch shows
   “同步中” briefly and then the current plan.

There is no Play Store listing for the watch app yet; sideloading is expected for now.

After launching the app once, add the Moonbell tile from the Wear OS tile carousel, or pick
the Moonbell countdown complication from a compatible watch face. Both read the last state
received over the Data Layer.

## Build

```bash
./gradlew :wear:assembleDebug
```

The debug APK lands in `wear/build/outputs/apk/debug/`. GitHub Actions runs this on every
push (`.github/workflows/android.yml`) and attaches the watch APK to releases
(`.github/workflows/release.yml`).

## Protocol

The two sides exchange small `DataMap` payloads on these message paths:

| Path | Direction | Meaning |
|---|---|---|
| `/moonbell/state` | phone → watch | bedtime, countdown anchor, next step, time, confirmed flag, cumulative confirmed nights |
| `/moonbell/request_state` | watch → phone | “send me the current plan” |
| `/moonbell/confirm_in_bed` | watch → phone | “Confirm bedtime” — acknowledge tonight |

Only nearby nodes are addressed on both sides. There is no internet fallback.
