# Task: Phase 2 Data Layer — `uhabits.db` Bridge + Room `looplog_ext.db` + `HabitSystemRepository`

## Goal
Implement the complete local persistence layer in `:looplog-android` under `com.wtiaw.looplog.data`:
1. Zero-invasion bridge to `uhabits-core` (`uhabits.db`) using Android SQLite + upstream SQL migrations (`migrations/09.sql`..`26.sql` already packaged in `looplog-android` assets) + `SQLModelFactory` + `SQLiteHabitList` + `LoopDBImporter`.
2. Room extension database (`looplog_ext.db`) storing habit UI metadata (`HABIT_META_EXT`), medication slots & merged items (`MED_SCHEDULE_SLOT`, `MED_SLOT_ITEM`), water/med detail logs (`HABIT_ENTRY_LOG`), habit-workout links (`HABIT_WORKOUT_LINK`), plus Phase-3-ready workout & body tables.
3. Unified `HabitSystemRepository` coordinating both databases as a single reactive source of truth (`StateFlow`/`Flow`), including daily hydration sum sync and medication completion rate sync back to `uhabits.db`, Loop `.db` import/export, and unit tests.

## Context & Target Files
- Workspace/Dir: `D:\project\LoopLog` (your assigned child worktree)
- Reference files (read-only):
  - `docs/design/looplog-design-spec.md` (Section 3.2 ER schema)
  - `uhabits-android/src/main/java/org/isoron/uhabits/database/AndroidDatabase.kt` (reference for `org.isoron.platform.io.Database` adapter)
  - `uhabits-android/src/main/java/org/isoron/uhabits/database/AndroidDatabaseOpener.kt`
  - `uhabits-android/src/main/java/org/isoron/platform/io/AndroidFiles.kt`
  - `uhabits-core/src/commonMain/kotlin/org/isoron/uhabits/core/models/Habit.kt`
  - `uhabits-core/src/commonMain/kotlin/org/isoron/uhabits/core/models/Entry.kt`
  - `uhabits-core/src/commonMain/kotlin/org/isoron/uhabits/core/models/sqlite/SQLModelFactory.kt`
  - `uhabits-core/src/commonMain/kotlin/org/isoron/uhabits/core/io/LoopDBImporter.kt`
  - `workout-core/src/main/kotlin/com/wtiaw/looplog/workoutcore/bridge/HabitBridgeModels.kt`
  - `workout-core/src/main/kotlin/com/wtiaw/looplog/workoutcore/bridge/MedicationMapper.kt`
  - `looplog-android/build.gradle.kts` (Room + KSP + Coroutines + `:uhabits-core` + `:workout-core` already configured)

## Editable Scope (Strict)
- Allowed to edit:
  - `looplog-android/src/main/java/com/wtiaw/looplog/data/**` (do NOT break existing `PreferencesRepository.kt` public API!)
  - `looplog-android/src/test/java/com/wtiaw/looplog/data/**`
- Do NOT edit: `uhabits-core/**`, `uhabits-android/**`, `design-system/**`, `workout-core/**`, `looplog-android/src/main/java/com/wtiaw/looplog/ui/**`, `looplog-android/src/main/java/com/wtiaw/looplog/MainActivity.kt`, Gradle files

## Requirements & Constraints
1. **Zero-Invasion `uhabits.db` Bridge (`com.wtiaw.looplog.data.uhabits`)**:
   - Implement `LoopAndroidDatabase`, `LoopAndroidDatabaseOpener`, `LoopAndroidFileOpener`, and `UHabitsStore` (opening `File(context.filesDir, "uhabits.db")`).
   - Run upstream migrations up to `org.isoron.uhabits.core.DATABASE_VERSION` (`26`) from assets `migrations/%02d.sql` on first open / upgrade (`db.migrateTo(DATABASE_VERSION)`).
   - Provide clean synchronized/IO-dispatched operations:
     - `getActiveHabits(): List<Habit>` (recomputed and sorted by position)
     - `createBooleanHabit(name, freqNum, freqDen, colorIndex, question, reminderHour, reminderMin, reminderDays): Long`
     - `createNumericalHabit(name, unit, targetValue, targetType, colorIndex, freqNum, freqDen): Long`
     - `toggleBooleanEntry(habitId: Long, date: java.time.LocalDate): Int` (toggles `Entry.YES_MANUAL` <-> `Entry.NO`, persists to `originalEntries`, calls `habit.recompute()`)
     - `setNumericalValue(habitId: Long, date: java.time.LocalDate, value: Double)` (stores `Math.round(value * 1000.0).toInt()`, calls `habit.recompute()`)
     - `deleteHabit(habitId: Long)`
     - `importLoopDb(sourceFile: File)` (copies/opens via `LoopDBImporter` with `CommandRunner` + simple `Logging`)
     - `exportLoopDb(destFile: File)`
   - Helper `toLoopLocalDate(date: java.time.LocalDate): org.isoron.platform.time.LocalDate` and pure mapper `mapEntryToCellStatus(entry: Entry, isToday: Boolean): HabitCellStatus` (`DONE`, `TODAY_TODO`, `MISSED`, `REST` — where `YES_MANUAL` -> `DONE`, `YES_AUTO`/`SKIP` -> `REST`, `NO`/`UNKNOWN` -> `TODAY_TODO` if today else `MISSED`).
2. **Room Extension DB (`com.wtiaw.looplog.data.ext`)**:
   - `LoopLogExtDatabase` (`looplog_ext.db`, version = 1, `exportSchema = false`).
   - Entities:
     - `HabitMetaExtEntity` (`habitId` PK, `presetType`, `targetDirection`, `pinHomeCard`, `quickStepsCsv`, `customReminderCopy`, `courseEndDateIso`)
     - `MedScheduleSlotEntity` (`id` PK, `habitId`, `hour`, `minute`, `sceneTag`, `enabled`)
     - `MedSlotItemEntity` (`id` PK, `slotId`, `medName`, `doseText`)
     - `HabitEntryLogEntity` (`id` PK, `habitId`, `slotId`, `dateIso`, `actualLoggedAtMs`, `amount`, `snapshotText`)
     - `HabitWorkoutLinkEntity` (`habitId` PK, `weeklyTarget`, `triggerScope`, `templateId`, `rotationTemplateIdsCsv`)
     - `BodyMetricEntity` & `BodyCircumferenceEntity` (ready for Phase 3)
     - `WorkoutTemplateEntity`, `WorkoutSessionEntity`, `WorkoutSetEntity` (ready for Phase 3)
   - DAOs with reactive `Flow` queries for metadata, med slots + items, entry logs by date/habit, workout links.
3. **Unified Repository (`com.wtiaw.looplog.data.HabitSystemRepository.kt`)**:
   - Expose reactive `observeHabitsSnapshot(today: java.time.LocalDate, windowEndDate: java.time.LocalDate): Flow<HabitsDataSnapshot>` combining `uhabits.db` refresh ticks + Room flows!
   - Snapshot includes:
     - `waterWidget: WaterWidgetData?` (habitId, todayMl, targetMl, steps: List<Int>, todayLogs: List<WaterLogItem>)
     - `medWidget: MedWidgetData?` (habitId, slots: List<MedSlotStatus> with `planTime`, `sceneTag`, `itemsSummary`, `items`, `done`, `actualTime`, `isDue`)
     - `pinnedNumericalHabits: List<PinnedNumericalData>` (habitId, name, unit, todayVal, targetVal, direction, step)
     - `matrixHabits: List<MatrixHabitData>` (habitId, name, meta, presetType, colorIndex, cellStates: Map<java.time.LocalDate, HabitCellStatus>, todayDone: Boolean, recommendedTemplateName: String?)
     - Singleton flags: `hasWaterWidget`, `hasMedWidget`, `hasWorkoutLink`
   - Actions:
     - `ensureSeedDataIfEmpty(defaultWeightKg: Double?)`: if `uhabits.db` has 0 habits and `looplog_ext.db` has 0 meta rows, seeds 1 Water widget (`2000 ml`, `[200,300,500]`), 1 Med widget (3 slots: `07:30 饭前 护胃药 2粒`, `12:30 饭后 维D3 2粒`, `19:00 饭后 鱼油 2粒 + 镁 1片`), 1 WorkoutLink (`力量训练`, 每周3次), 1 Boolean (`睡前阅读`, 每天), and 1 Numerical (`控糖不超过 1 杯`, `AT_MOST`, target 1.0) so fresh installs are immediately rich and persistent!
     - `addWater(ml: Int, date: LocalDate)` / `undoLastWater(date: LocalDate)` / `deleteWaterLog(logId: String, date: LocalDate)` — persists log in Room AND writes summed ml back to `uhabits.db`.
     - `toggleMedSlot(slotId: String, date: LocalDate)` — persists/deletes log with actual timestamp AND writes completion percentage via `MedicationMapper` back to `uhabits.db`.
     - `toggleMatrixDay(habitId: Long, date: LocalDate)` — toggles in `uhabits.db` (for boolean/link) or increments numerical habit by step.
     - `bumpPinnedNumerical(habitId: Long, delta: Double, date: LocalDate)`
     - Create / Update methods matching the `+ 新建` two-step flow:
       - `createBooleanHabit(...)`
       - `createNumericalHabit(..., pinHomeCard: Boolean, quickStep: Double)`
       - `saveOrUpdateWaterWidget(targetMl: Int, steps: List<Int>)` (singleton!)
       - `addOrUpdateMedSlot(hour, minute, sceneTag, itemsText, courseEndDateIso)` (singleton med habit!)
       - `saveOrUpdateWorkoutLink(weeklyTarget, triggerScope, templateId, rotate)` (singleton!)
     - `importLoopDatabase(sourceFile: File)` / `exportLoopDatabase(destFile: File)`
4. **Unit Tests (`looplog-android/src/test/java/com/wtiaw/looplog/data/`)**:
   - Pure JVM unit tests verifying `mapEntryToCellStatus` (all 4 states + today vs past), `parseQuickStepsCsv` / `formatQuickStepsCsv`, `parseMedItemsText` (merging `"鱼油 2粒 + 镁 1片"`), and date conversion to `org.isoron.platform.time.LocalDate` (round-trip without timezone off-by-one bugs!).

## Verification & Required Evidence
- Environment in PowerShell:
  ```powershell
  $env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot'
  $env:ANDROID_HOME = 'C:\Users\96422\AppData\Local\Android\Sdk'
  $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
  .\gradlew.bat :looplog-android:compileDebugKotlin :looplog-android:testDebugUnitTest --no-configuration-cache
  ```
- Deliverable in `worker_done`:
  1. Summary of created files, Room schema, `UHabitsStore`, and `HabitSystemRepository` public APIs
  2. Exact verification commands run, exit codes, and unit test counts/results
  3. Any notes for Coordinator wiring into `LoopLogApp.kt`

Placement: this machine (local), the user named it.
