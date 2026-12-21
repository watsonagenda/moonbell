# Design language

Moonbell should feel like a dark, quiet room with a window open to the night sky.
Every screen is built from four ingredients: a night-sky base, a slow aurora, a
breathing moon, and translucent glass that catches the light.

## Palette

| Token | Value | Use |
|---|---|---|
| Night base | `#05060E` | App background |
| Night deep | `#0B0E1E` | Elevated base, sheets |
| Night indigo | `#141232` | Vignettes, pressed states |
| Aurora violet | `#8B7CF6` | Primary accent, switches |
| Aurora teal | `#5EEAD4` | Secondary accent, links |
| Aurora blue | `#4C7CF5` | Low aurora blob |
| Aurora rose | `#B58BF0` | Tertiary accent |
| Moon cream | `#F7E8C2` | Time display, moon, key numerals |
| Moon warm | `#E3C892` | Moon gradient end |
| Text primary | `#F5F3FF` | Headlines and body |
| Text secondary | `#B7B3D8` | Supporting copy |
| Text tertiary | `#A9A5CC` | Labels, metadata |
| Success | `#69E6B1` | Confirmed bedtime, strong evidence |
| Warning | `#FFC46B` | Weak evidence, pending permissions |
| Danger | `#FF8095` | Past lights-out, escalation |

Pure black and pure white are never used; the palette keeps a violet cast so the
screen reads as "night" rather than "OLED demo".

## Typography

- **Instrument Serif** (OFL) — display only: the big bedtime numeral, headlines at
  24sp+, the wordmark. Tight tracking (-1 to -2sp) at display sizes.
- **Manrope** (OFL, variable) — all UI text at weights 400/500/600.
- **Noto Serif SC** (OFL, bundled subset) — the Chinese display face. Android ships
  no CJK serif, so Chinese headlines would otherwise fall back to the platform's
  sans CJK face and the serif hierarchy would exist only in English. The bundled
  file covers GB2312 level 1 (3755 common characters), printable ASCII, and the
  punctuation in its original subset, which keeps it to ~1.5 MB.
- Regenerating the CJK subset: download `NotoSerifSC[wght].ttf` from
  `google/fonts/ofl/notoserifsc`. Build `subset-glyphs.txt` from GB2312 level 1,
  printable ASCII (`U+0020`–`U+007E`), and the current punctuation:
  `·–—‘’“”…、。《》「」！（），：；？`
  (`U+00B7`, `U+2013`, `U+2014`, `U+2018`, `U+2019`, `U+201C`, `U+201D`,
  `U+2026`, `U+3001`, `U+3002`, `U+300A`, `U+300B`, `U+300C`, `U+300D`,
  `U+FF01`, `U+FF08`, `U+FF09`, `U+FF0C`, `U+FF1A`, `U+FF1B`, `U+FF1F`).
  Pin the weight and subset the pinned file:

  ```bash
  fonttools varLib.instancer 'NotoSerifSC[wght].ttf' wght=400 \
    --update-name-table --output=NotoSerifSC-Regular.ttf
  fonttools subset NotoSerifSC-Regular.ttf \
    --text-file=subset-glyphs.txt \
    --layout-features=kern,liga,locl \
    --no-hinting \
    --desubroutinize \
    --output-file=app/src/main/res/font/noto_serif_sc.ttf
  ```

  Add any rare character a new string needs and re-run; otherwise that glyph alone
  falls back to the system sans face.
- Numerals that change on a schedule (countdowns) use the serif face; time pickers
  and dense rows use Manrope.

## Glass recipe

The signature surface is a hand-tuned dark glass slab; a Haze 2.1 refraction variant
sits behind a debug flag (`--es hero haze`) for Android 12+, but the default is tuned
because Haze's daylight material fights the night palette.

1. **Base** — translucent white (`white @ 7%`) over the night sky, or `#0B0E1E @ 90%`
   for chrome like the bottom navigation.
2. **Specular sweep** — a vertical white gradient at 5.5% fading out by 32% of the
   surface height; this is what makes the top edge "catch the light".
3. **Gradient rim** — 1dp border from `white @ 25%` to `white @ 4%`.
4. **Grain** — optional 2–3% tiled noise (planned) to kill OLED banding.

Constraints, learned the hard way:

- At most **2–3 glass surfaces** on screen at once; long lists use the cheap
  translucent fallback (which is also the default everywhere).
- Never put a Haze surface inside `LazyColumn`/`LazyRow`; lists scroll the surface
  out of its cached layer. The Tonight screen therefore uses a plain scrolling
  `Column`.
- Below Android 12 (API 31) the same geometry renders without any blur — the design
  must look intentional on both paths.

## Motion

| Element | Motion |
|---|---|
| Crescent moon | Breathing scale 0.985 ↔ 1.02 over 6.5s, halo 28% ↔ 42% |
| Orbit ring | One dot per 30s revolution |
| Aurora | Stepped at ~1Hz (never 60fps): calm, battery-light, Haze-cache friendly |
| Stars | Opacity waves driven by the same 1Hz phase |
| Buttons | 0.97 scale on press, spring return |
| Escalation screens | No cheerful motion — slow, heavy, serious |

The 1Hz aurora is a deliberate product decision: a bedtime app must not animate at
60fps in the dark.

## Layout

- 24dp horizontal gutters; 14dp vertical rhythm between cards.
- Hero card: moon + lights-out time + countdown + sleep window.
- Timeline rows: time · icon · title, with a single glowing dot for "next up".
- Bottom navigation: one glass pill, three items, selected item gets a soft white
  gradient and a cream tint.
- All tappable targets ≥ 44dp; all text meets contrast on its actual glass backdrop
  (verified visually on device, not just in theory).

## Evidence and honesty in UI

- Every ritual step shows an evidence badge: strong (green), good (lavender),
  gentle habit (amber).
- Citations are visible on the ritual cards and in [SCIENCE.md](SCIENCE.md); the app
  never implies more certainty than the literature supports.
- The bedtime screen is deliberately the only screen with no playful motion.

## Reproducing the screenshots

Everything runs on GitHub Actions: run `Instrumented tests & screenshots` against
the branch (`gh workflow run "Instrumented tests & screenshots" -R watsonagenda/moonbell
--ref <branch>`). It installs the debug APK on a Pixel 6 emulator, walks the screens
with `am start` debug extras, and uploads `moonbell-screenshots`. No local build, no
local emulator — the APK and the screenshots must match what a user would get.

Each launch passes a debug extra; only the `screen`/`language`/`seed_*` ones read
state, the rest set initial UI state so no tap has to guess a coordinate. All of them
are ignored in release builds (`FLAG_DEBUGGABLE` gate in `MainActivity`).

| Screenshot | `screen` / extras | What it proves |
|---|---|---|
| `00-onboarding-zh` | _(none, first run)_ | onboarding first screen |
| `01-tonight-zh` | `tonight` | next step, hero, bedtime time |
| `01b-tonight-experiment-zh` | `tonight` + `seed_active_experiment` | experiment lock banner |
| `01c-tonight-experiment-done-zh` | `tonight` + `seed_experiment` | experiment finished banner |
| `01d-tonight-experiment-later-zh` | `tonight` + `seed_later_experiment` | experiment moved later |
| `02-day-zh` | `day` | daytime eye-care tab, off by default with usage-access notice |
| `02b-day-rest-zh` | `day_rest` | 20-second eye-rest countdown with optional breathing and done |
| `03-settings-zh` | `settings` | settings top half |
| `03b-settings-more-zh` | `settings` + scroll | settings bottom half |
| `03d-reliability-audit-zh` | `reliability` + `seed_audit` | audit panel with a lights-out record inside 24h (not "no data") |
| `03d1…03d3-insights-*` | `insights` + `seed_insights` | insights cards, weekday/regularity/history/experiment |
| `03e-ambient-zh` | `ambient` | bedside screen |
| `04-usage-zh` / `04b` / `04c` | `usage` + scrolls | usage budgets and comfort copy |
| `04d-day-granted-zh` | `day` + `force_usage_granted` | daytime tab after usage access is available; feature remains off until chosen |
| `04e-tonight-tools-closed-zh` | `tonight` | tools fold collapsed (default) |
| `04f-tonight-tools-open-zh` | `tonight` + `open_tools` | tools fold expanded, rows visible |
| `05-settings-advanced-closed-zh` | `settings` | Advanced fold collapsed |
| `05b-settings-advanced-open-zh` | `settings` + `open_advanced` | Advanced fold expanded |
| `05c-settings-backup-zh` | `settings` + scroll | backup create/restore rows |
| `05d-settings-restore-confirm-zh` | `settings` + `show_backup_restore` | restore confirmation dialog |
| `05-bedtime-zh` | `bedtime` | strict bedtime screen |
| `06-tonight-en` | `tonight` + `language en-US` | English parity |
| `06b-day-en` | `day` + `language en-US` | daytime eye-care English parity |
| `06c-day-rest-en` | `day_rest` after English Day | eye-rest countdown English parity |
| `07-pullback-zh` / `07b` | `pullback` + `pullback_*` | late-night pull-back and its promise variant |

When a surface's layout changes, keep its row honest: the seed parameters are the
only thing standing between a screenshot and a stale image, so update both the
extra and the row at the same time.