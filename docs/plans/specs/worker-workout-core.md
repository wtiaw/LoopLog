# Task: Build `:workout-core` Pure Kotlin Domain Module & Unit Tests

## Goal
Implement the `:workout-core` pure Kotlin/JVM library module (`com.wtiaw.looplog.workoutcore`) per `docs/design/looplog-design-spec.md` (v2.0). Deliver clean, framework-free domain models, built-in exercise library & PPL template seeds, workout session/previous-performance/volume/rotation logic, body metric calculations + Approach 1–3 parsers (BLE smart scale advertisement parser, Huawei/Xiaomi/OPPO CSV/ZIP export parser with deduplication), habit-workout bridge rules, medication completion rate mapping, and comprehensive JUnit unit tests.

## Context & Target Files
- Workspace/Dir: `D:\project\LoopLog` (or your assigned child worktree)
- Reference specs (read-only):
  - `docs/design/looplog-design-spec.md`
  - `docs/plans/phase1-3-implementation-plan.md`
- Module build file: `workout-core/build.gradle.kts` (already wired in `settings.gradle.kts` and `gradle/libs.versions.toml`)

## Editable Scope (Strict)
- Allowed to edit: `workout-core/**` ONLY
- Do NOT edit: `uhabits-core/**`, `uhabits-android/**`, `design-system/**`, `looplog-android/**`, root `settings.gradle.kts`, `build.gradle.kts`, `gradle/**`, `docs/**`

## Requirements & Constraints
1. **Workout Domain & Seeds (`com.wtiaw.looplog.workoutcore.workout`)**:
   - Enums & data classes: `MuscleGroup` (`CHEST`, `BACK`, `LEGS`, `SHOULDERS`, `ARMS`, `CORE`, `CARDIO`), `ExerciseRecordType`, `Exercise`, `WorkoutTemplate` (with `splitShort` e.g. `"推"`, `"拉"`, `"腿"`), `TemplateExercise`, `WorkoutSession`, `SessionExercise`, `WorkoutSet`.
   - `BuiltInExerciseSeeds`: 40+ well-curated Chinese fitness exercises across all 7 muscle groups with sensible `defaultRestSec` (60–120s).
   - `BuiltInTemplateSeeds`: default PPL (`推日 · 胸 / 肩 / 三头`, `拉日 · 背 / 后束 / 二头`, `腿日 · 下肢 / 核心`) templates referencing built-in exercises.
   - `WorkoutLogic`:
     - `prefillFromLastSession(exerciseId, completedSessions)`: extracts last completed sets for that exercise as reference `PreviousSet` values.
     - `calculateSessionVolumeKg(session)`: total weight × reps of completed sets.
     - `recommendNextTemplate(rotationTemplateIds, completedSessions)`: recommends next split in rotation (e.g., 推 → 拉 → 腿).
     - `estimateMuscleRecovery(completedSessions, nowEpochMs)`: returns recovery status (`READY`, `RECOVERING`, `RECENT`) per major muscle group based on elapsed hours since last trained.
     - `formatRestDuration(restSec)`: returns `"休 ${restSec}s"` (never ambiguous `"(90s)"`).
2. **Body Metrics & Approach 1–3 Parsers (`com.wtiaw.looplog.workoutcore.body`)**:
   - Models: `BodyMetricSource` (`MANUAL`, `BLE_SCALE`, `HEALTH_CONNECT`, `HUAWEI_EXPORT`, `XIAOMI_EXPORT`, `OPPO_EXPORT`), `BodyMetricRecord`, `BodyCircumferenceRecord`.
   - `BodyMetricCalculator`: `calculateBmi(weightKg, heightCm)`, `calculateLeanMassKg(weightKg, bodyFatPct)`, `recommendedDailyWaterMl(weightKg)` (rounded to nearest 50ml, fallback 2000ml if null/invalid).
   - `BleScaleParser`: decodes standard Xiaomi Mi Body Composition Scale 2 (UUID `0x181B` 13-byte payload: stabilized weight + impedance + unit flags, deriving weightKg and estimated bodyFatPct via BIA formula when user height/age/sex provided, or weight-only when impedance absent) and standard BLE Weight Scale `0x181D` measurement frames.
   - `VendorExportParser`: parses CSV streams (and ZIP archives containing CSVs) exported by Huawei Health, Xiaomi Fitness/Zepp Life, and OPPO HeyTap Health — auto-detecting common Chinese/English header columns (`体重`/`weight`, `体脂`/`bodyFat`/`fatRate`, `时间`/`date`/`timestamp`), converting units (`jin`/`lb`/`kg`) cleanly, and providing `deduplicateRecords(existing, incoming)` (by `source + externalId` or minute-bucket timestamp).
3. **Habit Extension & Bridge Rules (`com.wtiaw.looplog.workoutcore.bridge`)**:
   - Enums & models: `HabitPresetType` (`STANDARD_BOOL`, `STANDARD_NUM`, `HYDRATION`, `MEDICATION`, `WORKOUT_LINK`), `HabitTargetDirection` (`AT_LEAST`, `AT_MOST`), `MedSceneTag` (`BEFORE_MEAL`, `AFTER_MEAL`, `WITH_MEAL`, `BEDTIME`), `MedScheduleSlot`, `MedSlotItem`, `HabitWorkoutLinkRule`, `ModuleVisibilityConfig`.
   - `HabitWorkoutBridge`: determines which linked habits should auto-check when a `WorkoutSession` finishes (`ANY_WORKOUT` vs `SPECIFIC_TEMPLATE`), and determines whether to show the compact `"去开练"` bar (ONLY when `modules.trainEnabled && !isHabitCompletedToday`).
   - `MedicationMapper`: computes daily completion rate (`completedSlots / totalEnabledSlots`) and maps to `uhabits-core` compatible numerical/completion integer value (scaled × 1000 as Loop numerical habits use, or 0..100%).
   - `TrackAggregator`: pure function that merges habit entries, workout sessions, and body metrics for a month into read-only `TrackDaySummary` & `TrackMonthSummary` respecting `ModuleVisibilityConfig` (hiding disabled modules without deleting data).
4. **Testing**:
   - Comprehensive JUnit 5 / Kotlin Test unit tests covering: prefill from last session, volume & rotation recommendation, muscle recovery, BMI/lean mass/water recommendation, BLE scale `0x181B` & `0x181D` byte decoding, Huawei/Xiaomi/OPPO CSV + ZIP parsing & deduplication, Habit-Workout bridge, Medication mapping, and TrackAggregator module filtering.

## Verification & Required Evidence
- Environment in PowerShell (set before running Gradle):
  ```powershell
  $env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot'
  $env:ANDROID_HOME = 'C:\Users\96422\AppData\Local\Android\Sdk'
  $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
  .\gradlew.bat :workout-core:test --no-configuration-cache
  ```
- Deliverable in `worker_done`:
  1. Summary of created packages, classes, and test suites
  2. Exact verification commands run, exit codes, and test counts/results
  3. Any edge cases or integration notes for `:looplog-android`

Placement: this machine (local), the user named it.
