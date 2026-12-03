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

## v0.4 — Ritual & body (next)

**What it is:** closing the loop with morning and ambient surfaces.

- **Morning light anchor:** a fixed wake-time confirmation and a morning-light prompt.
- **Sleep-window suggestions** derived from your replies (suggested, never silent).
- **Home-screen widget** (2×2): countdown, next step, "I'm in bed".
- **Local wind-down audio:** breathing timer / soft chime (bundled files, still no
  network).

**What you see:** a morning card, a widget, a sound picker inside Ritual.

## v1.0 — Stable & distributable

**What it is:** the version you can recommend to non-technical people.

- F-Droid listing with reproducible builds and a release signing key.
- One-tap OEM onboarding for Xiaomi/Huawei/OPPO/vivo/Samsung battery managers.
- Accessibility audit, full translations, stable alarm health-check screen.
- No behavior changes; this is the "boring and reliable" release.

## v1.x — Ambient

Wear OS tile/companion (countdown, confirm "in bed" from the watch), quick-settings
tile to start tonight's wind-down. Same local-first rules.

## v2.0 — Insights (directional)

A fully local weekly/monthly report connecting usage and bedtime behavior, CSV export,
and one-variable habit experiments (e.g., move caffeine cutoff 30 minutes for a week
and compare). Still no cloud, no accounts.

---

## Non-goals (explicit)

- No accounts, cloud sync, social feed, ads, or analytics SDKs.
- No accessibility-based app blocking or "force close other apps".
- No medical claims; it is a behavioral wellness tool, not insomnia treatment.

## Versioning scheme

`v0.x` = fast iterations with real features; `v1.0` = stable F-Droid release;
`v1.x` = ambient extensions; `v2.0` = local insights. We do not plan a "V3" until
v2 has shipped and earned it.
