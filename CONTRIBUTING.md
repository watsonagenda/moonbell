# Contributing to Moonbell

Thanks for helping people get to bed on time. This project is small on purpose — a
single Android module, no backend, no accounts — so contributions stay reviewable.

## Ground rules

- **Calm design.** Moonbell is a bedtime app: no neon overload, no attention-hacking
  motion, no 60fps ambient animation. Read [docs/DESIGN.md](docs/DESIGN.md) before
  touching UI.
- **Honest science.** If you add or change a ritual step, bring a citation and grade
  the evidence honestly (strong / good / gentle habit). Update
  [docs/SCIENCE.md](docs/SCIENCE.md).
- **No network.** The app has no internet permission and should keep it that way.
- **No dark patterns.** Strict mode may be stubborn, but it never shames the user.

## Development workflow

All builds and tests run on GitHub Actions (the repo is public, so this is free).
You do **not** need an Android SDK locally to contribute:

1. Fork the repo and create a branch.
2. Make your change.
3. Push and let the `Android CI` workflow compile it and run unit tests.
4. Open a pull request. Screenshots or a screen recording are appreciated for UI
   changes — you can trigger the `Instrumented tests & screenshots` workflow on your
   branch and attach the artifact.

If you do build locally: `./gradlew :app:assembleDebug` (JDK 21 + Android SDK 37.1).

## Branches and pull requests (humans and agents)

- One task per branch; branch prefix `claude/` or `codex/`; never push `main`
  directly.
- `main` is protected: open a pull request and keep the `Android CI` run
  (job `Build & unit tests`) green; the reviewer merges after CI passes.
- Two agents may work in parallel only on disjoint files, and the task brief
  must whitelist which files each agent may touch.
- Pull requests use [.github/pull_request_template.md](.github/pull_request_template.md);
  keep commits free of AI attribution (no `Co-Authored-By` lines, no "Generated with").

## Toolchain notes (December 2026)

- Kotlin 2.4.21 runs through **AGP 9's built-in Kotlin**; do not apply
  `org.jetbrains.kotlin.android` — only `org.jetbrains.kotlin.plugin.compose`.
- `compileSdk` is 37.1 via `compileSdk { version = release(37) { minorApiLevel = 1 } }`;
  targetSdk stays 36 until the Android 17 alarm/audio changes are device-tested.
- Haze 2.1 refraction glass is wired behind the debug extra `--es hero haze`; the
  default surfaces use the hand-tuned dark glass because Haze's daylight material
  fights the night palette. Long lists must always use the cheap glass fallback.

## Commit style

Short imperative subject, and a body that explains the *why* when it isn't obvious.
Squash noise before opening a PR.

## Reporting bugs

Please include: device + Android version, ROM (if not stock), whether strict mode was
on, and the output of `adb logcat -s Moonbell` around the missed reminder. Alarm
reliability on aggressive OEM ROMs (MIUI/EMUI/One UI) is the hardest part of this
app — repro details matter.

## License

By contributing you agree your work is licensed under the project's [MIT license](LICENSE).
