# Aurora Quest

An offline space exploration and strategy game for Android, built with Kotlin, Jetpack Compose and Material 3.
Package `com.bily31.auroraquest`, version `1.0.0` (versionCode 1), minSdk 26, targetSdk 35.

## Idea

You captain a lone ship in a 9x9 sector of 18 star systems. Jump between systems, scan, harvest resources,
recover five ancient relics and return to Terra at (4,4) to win. Hull failure or being stranded without fuel
ends the run. No network access and no dangerous permissions are required.

## Architecture

- `:engine` is a pure Kotlin/JVM library with no Android dependencies.
  - `GameState` is immutable, `GameAction` is a sealed class, and `GameEngine.reduce(state, action)` returns the next state.
  - The RNG is `SplitMix64` over (seed, counter). The counter lives in `GameState`, so save and restore keep the stream. There is no global `Random`.
  - Invalid actions return the state unchanged.
  - `WorldGenerator` builds the deterministic sector: 18 uniquely named systems, 6 types, danger 0..3, 5 relics outside Terra, and a connected jump graph at base range.
- `:app` is the Compose UI.
  - `GameViewModel` exposes a `StateFlow<UiState>` and autosaves after each action.
  - `SaveRepository` and `SaveCodec` persist state and settings in SharedPreferences using kotlinx.serialization.

## Rules summary

- Ship caps: hull 100, fuel 100, energy 80, relics 0..5. Balance numbers are documented in `Balance` in the engine code.
- Actions: Jump (fuel by distance, turn +1, possible event by danger, refuel at Terra), Scan (energy), Harvest (once per system), Collect Relic (scanned system with a relic), Buy Upgrade (alloys and data), Resolve Event.
- 6 events, each with two choices: Distress Signal, Ion Storm, Ship Wreck, Rogue AI, Fuel Cache, Spatial Rift. While an event is pending, only resolving it is allowed.
- 9 upgrades in 3 categories (Propulsion, Defense, Science), 3 tiers each, with tier prerequisites. Each one changes engine behavior.
- Win: hold 5 relics and return to Terra. Loss: hull <= 0, or stranded with no fuel and no way to refuel.

## Screens

1. Bridge: animated radial gauges, mission and relic summary, telemetry sparkline, recent log, and context quick actions.
2. Star Map: custom Canvas with pan, pinch zoom and tap select, jump routes, pulsing stars, range, location and scanned highlights, and a bottom sheet with a Jump button.
3. Refit: upgrades grouped by category, resources, purchase state, and immediate effect.
4. Codex: searchable and filterable log and system codex.
5. Settings: accent color, reduced motion, text size, and save reset with a confirmation dialog.

Custom components: AuroraBackground, GlassCard, RadialGauge, TelemetrySparkline, StarMapCanvas, EventSheet, ResultOverlay.
Reduced motion stops infinite and large animations.

## Build

Builds run only in GitHub Actions (`.github/workflows/android.yml`): engine and app unit tests, signed `assembleRelease`
with a keystore generated in CI, `apksigner verify`, artifact upload, and on `v*` tags a GitHub Release with
`aurora-quest-v1.0.0.apk` and its `.sha256`.

- CI runs: https://github.com/bily31/aurora-quest/actions
- Releases: https://github.com/bily31/aurora-quest/releases

See `COMMITMENTS.md` for the commitment table and `docs/VERIFICATION.md` for APK verification evidence.
