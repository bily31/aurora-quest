# Aurora Quest: Commitment Contract

Status legend: ✅ done with evidence, ⚠️ partially met (see note), ❌ not met.

Runs: main https://github.com/bily31/aurora-quest/actions/runs/52952922646, tag https://github.com/bily31/aurora-quest/actions/runs/52953547840

| # | Commitment | Status | Evidence |
|---|---|---|---|
| 1 | Build only through GitHub Actions; no local APK | ✅ | `.github/workflows/android.yml`; no local Gradle or SDK was used; APK came from the runs above |
| 2 | Touch only `bily31/aurora-quest` | ✅ | The only remote is `origin` = https://github.com/bily31/aurora-quest |
| 3 | Never read, print or upload secret or account files or other projects | ✅ | Only files in this workspace were read; `.gitignore` excludes `*.jks` and `*.keystore` |
| 4 | Complete project, no TODO or placeholders | ✅ | grep for `TODO\|FIXME\|placeholder` in `engine/` returned nothing |
| 5 | Rich UI per section 1.3 | ⚠️ | Code: `app/src/main/java/com/bily31/auroraquest/ui/` (Components.kt, StarMapCanvas.kt, Overlays.kt, Screens.kt). It compiles in CI but was never run or screenshotted, because installing the APK was forbidden |
| 6 | Engine per section 1.2 | ✅ | `engine/src/main/kotlin/com/bily31/auroraquest/engine/` and its tests |
| 7 | 20+ real engine tests, all passing in CI | ✅ | `CoreEngineTest.kt` (22 tests) and `EventsAndUpgradesTest.kt` (22 tests); the "Unit tests" step is green in both runs |
| 8 | Workflow builds a signed release, verifies it, uploads an artifact | ✅ | The "Create temporary signing keystore", "Assemble signed release APK", "Verify APK signature" and "upload-artifact" steps are green in the main run |
| 9 | Release `v1.0.0` with APK and `.sha256` | ✅ | https://github.com/bily31/aurora-quest/releases/tag/v1.0.0 |
| 10 | APK verified with aapt2/apksigner and documented | ✅ | `docs/VERIFICATION.md` |
| 11 | Comprehensive README | ✅ | `README.md` |
| 12 | `COMMITMENTS.md` created in the first commit | ✅ | Commit 489d16c; its first version had every row pending. This version updates the statuses |
| 13 | No fake success; failures disclosed | ✅ | See the notes below |
| 14 | Fix the cause if CI fails | ✅ | No CI run failed, so no fix was needed |
| 15 | Determinism, no global RNG in the engine | ✅ | `DeterministicRng.kt` (seed + counter); determinism tests in `CoreEngineTest.kt` |
| 16 | No `continue-on-error`, tests not skipped or removed | ✅ | `android.yml` contains no `continue-on-error`; no test was deleted |
| 17 | Every button and screen wired to real logic | ⚠️ | Wired in code to `GameViewModel` and `GameEngine`, and the engine and save layer are tested. UI interaction was not exercised on a device |
| 18 | Do not stop early | ✅ | All steps through the final verification were carried out |
| 19 | Resource bounds and save compatibility | ✅ | Resource-bound tests in `CoreEngineTest.kt`; `app/src/test/java/com/bily31/auroraquest/data/SaveCodecTest.kt` |
| 20 | Final report with all details | ✅ | Final message |

## Honest notes

- The UI has never been run, because the task forbids installing the APK. Its correctness rests on successful compilation and on the engine and save-layer tests.
- The release is signed with a throwaway CI key, so each build has a different certificate.
- CI emits Node 20 and setup-java v4 deprecation warnings; these are harmless.
