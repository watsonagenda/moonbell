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

## v0.3 — Friction & memory (next)

**What it is:** consequences and learning.

- **Snooze ledger ("借时额度"):** "再看 5 分钟" borrows from a nightly/weekly budget.
  When the budget is gone, the only remaining action is 马上放下.
- **Reply history + weekly local recap:** when you tend to open which app, how often
  you choose "看视频" vs "马上放下".
- **Optional hard friction:** to keep using a watched app past lights-out, solve a
  short challenge first (default off — no dark patterns by default).
- **Editable ritual:** add/remove steps, change offsets, duplicate a weekday plan.

**What you see:** a "borrow 5 minutes" secondary action on the nudge; a compact
"本周回顾" card on Tonight; an editable Ritual list.

## v0.4 — Ritual & body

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
