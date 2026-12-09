# Task: Phase 2 Habits UI & `+ 新建` Two-Step Flow (`:looplog-android`)

## Goal
Build the complete, polished Phase 2 Habits UI package (`com.wtiaw.looplog.ui.habits`) in `:looplog-android` matching the v2.0 product design spec (`docs/design/looplog-design-spec.md`) and prototype (`docs/design/prototype.html`), using our `:design-system` Warm Soft theme/motion/components. Keep UI cleanly state-driven via immutable UI state + callbacks so it compiles independently and wires cleanly to `HabitSystemRepository` during integration.

## Context & Target Files
- Workspace/Dir: `D:\project\LoopLog` (your assigned child worktree)
- Reference files (read-only):
  - `docs/design/looplog-design-spec.md` (Section 2.1 & Section 3.1)
  - `docs/design/prototype.html`
  - `design-system/src/main/java/com/wtiaw/looplog/designsystem/LoopLogComponents.kt`
  - `design-system/src/main/java/com/wtiaw/looplog/designsystem/LoopLogIcons.kt`
  - `design-system/src/main/java/com/wtiaw/looplog/designsystem/LoopLogMotion.kt`
  - `workout-core/src/main/kotlin/com/wtiaw/looplog/workoutcore/body/BodyMetricCalculator.kt`
  - `workout-core/src/main/kotlin/com/wtiaw/looplog/workoutcore/bridge/HabitBridgeModels.kt`

## Editable Scope (Strict)
- Allowed to edit:
  - `looplog-android/src/main/java/com/wtiaw/looplog/ui/habits/**` ONLY
- Do NOT edit: `looplog-android/src/main/java/com/wtiaw/looplog/data/**`, `looplog-android/src/main/java/com/wtiaw/looplog/ui/TabScreens.kt`, `looplog-android/src/main/java/com/wtiaw/looplog/ui/LoopLogApp.kt`, `looplog-android/src/main/java/com/wtiaw/looplog/MainActivity.kt`, `design-system/**`, `workout-core/**`, `uhabits-core/**`, Gradle files

## Requirements & Constraints
1. **State & Action Contracts (`HabitsUiModels.kt`)**:
   - Define clean immutable UI models:
     - `WaterLogUi(id: String, timeText: String, ml: Int)`
     - `WaterCardUi(habitId: Long, todayMl: Int, targetMl: Int, steps: List<Int>, logs: List<WaterLogUi>)`
     - `MedSlotUi(id: String, planTime: String, sceneLabel: String, itemsSummary: String, done: Boolean, actualTime: String?, isDue: Boolean)`
     - `MedCardUi(habitId: Long, slots: List<MedSlotUi>)`
     - `PinnedNumericalUi(habitId: Long, name: String, unit: String, todayValue: Double, targetValue: Double, direction: HabitTargetDirection, step: Double)`
     - `MatrixHabitUi(habitId: Long, name: String, meta: String, presetType: HabitPresetType, accentColorHex: Long?, cellStates: List<LoopCheckState>, todayDone: Boolean, recommendedTemplateName: String?)`
     - `HabitsScreenUiState(todayDate: LocalDate, windowEndDate: LocalDate, dateLabels: List<String>, dates: List<LocalDate>, trainEnabled: Boolean, userWeightKg: Double?, waterCard: WaterCardUi?, medCard: MedCardUi?, pinnedNumericals: List<PinnedNumericalUi>, matrixHabits: List<MatrixHabitUi>, hasWaterWidget: Boolean, hasMedWidget: Boolean, hasWorkoutLink: Boolean)`
     - `CreateHabitPayload` sealed interface covering all 5 creation/edit types:
       - `CreateBoolHabit(name: String, freqNum: Int, freqDen: Int, reminderCopy: String)`
       - `CreateNumHabit(name: String, unit: String, direction: HabitTargetDirection, target: Double, quickStep: Double, pinHomeCard: Boolean)`
       - `SaveWaterWidget(targetMl: Int, steps: List<Int>)`
       - `AddMedSlot(hour: Int, minute: Int, sceneTag: MedSceneTag, itemsText: String, courseDays: Int?)`
       - `SaveWorkoutLink(weeklyTarget: Int, triggerScope: WorkoutTriggerScope, rotateTemplates: Boolean)`
   - Define `HabitsScreenCallbacks` for all interactions: water add/undo/delete, med slot toggle, pinned numerical bump, ruler shift (`onShiftWindow(deltaDays: Int)`, `onResetWindowToToday()`), matrix today click, past cell long-press backfill, quick-start workout, and `onCreateOrUpdateHabit(payload: CreateHabitPayload)`.
2. **Habits Screen (`HabitsHomeScreen.kt`)**:
   - **Header**: `"习惯"` + today's date (`M月d日 · 周X`, cleanly below status bar — zero explanatory subtitles!) + right `"+ 新建"` pill button.
   - **Upper Zone (Rich Widgets)**:
     - **Slim 2-Row Water Card**: Row 1 = `WaterDropIcon` + `"每日喝水"` + `"1450 / 2000 ml ›"` + `WaterWaveProgressBar`; Row 2 = 3 customizable step pills + `"↺"` undo button. Clicking Row 1 opens `WaterLogDrawerSheet` (shows daily total vs target, chronological drink entries with timestamps and per-row `"删除"` button — NO log chips cluttered on the main card!).
     - **Slim Med Card**: Header (`PillCapsuleIcon` + `"定时用药"` + `"done / total"` badge); each slot has **NO left hollow circle**, left shows `planTime` + scene pill (`饭前`/`饭后`/`随餐`/`睡前`) + merged `itemsSummary`, right shows unique `"服药"` button or `"✓ actualTime"` (actual taken time, clearly distinct from plan time).
     - **Pinned Numerical Cards**: concise title, `val / target unit`, progress bar, and `+step` button.
   - **Lower Zone (Loop 5-Day Matrix Card)**:
     - **Shared 5-Day Date Ruler**: Left has compact `<` / `>` buttons and `"回今日"` pill (when `windowEndDate < todayDate`), right has 5 strictly aligned `30.dp` columns (`M/d`... and `"今"` highlighted in `colors.habit`).
     - Support horizontal swipe gesture on the matrix card to scroll the 5-day window earlier/later!
     - Each habit row displays icon badge + name + meta + 5 `LoopCheckCell`s aligned strictly beneath the ruler columns.
     - **Anti-accidental tap**: clicking today's cell invokes `onToggleHabitDay(habitId, date)`; short-clicking a past cell triggers `onShowHint("长按过去日期可补卡或撤销")`; long-pressing a past cell invokes `onToggleHabitDay(habitId, date)`.
     - **Workout Quick-Start Strip**: renders beneath `WORKOUT_LINK` habit ONLY when `state.trainEnabled && !habit.todayDone`, animated cleanly with `AnimatedVisibility`.
3. **`+ 新建` Two-Step Flow (`CreateHabitFlowSheets.kt`)**:
   - **Step 1 (`CreateHabitTypeSheet` ModalBottomSheet)**:
     - Section `"基础习惯"`: `"是非打卡"`, `"数值目标"`
     - Section `"专属组件"`: `"每日喝水"` (shows `"已添加 · 编辑"` pill if `hasWaterWidget`), `"定时用药 / 补剂"` (shows `"已添加 · 编辑"` if `hasMedWidget`), `"训记联动"` (ONLY visible when `trainEnabled == true`, shows `"已添加 · 编辑"` if `hasWorkoutLink`).
   - **Step 2 (`CreateHabitConfigSheet` ModalBottomSheet)**:
     - **Top Live Mini-Card Preview**: renders an authentic miniature preview card styled with `LoopLogCard` that updates live as the user edits name, frequency, direction, target, cup sizes, or med time/items!
     - **Tailored Minimal Forms**:
       - `是非打卡`: 名称 + 4 种频率芯片（`每天` 1/1、`每周 3 次` 3/7、`每周 5 次` 5/7、`每隔 2 天` 1/2）+ 自定义提醒文案
       - `数值目标`: 名称 + 单位 + 方向切换（`至少达到` / `不超过`）+ 目标值 + 快捷步进 + `"在首页展开为快捷卡片"` Switch
       - `每日喝水`: 自动展示基于体重的参考值（`BodyMetricCalculator.recommendedDailyWaterMl(userWeightKg)`），目标 ml + 3 档可编辑杯量，**0 修改可直接点保存**
       - `定时用药 / 补剂`: 场景选择（`饭前` / `饭后` / `随餐` / `睡前`）+ 计划时间（小时:分钟）+ 同时间点多药合并输入（如 `"鱼油 2粒 + 镁 1片"`）+ 周期芯片（`长期每日` / `7天疗程` / `14天疗程`）
       - `训记联动`: 每周频次（2/3/4/5 次）+ 触发条件（`任意训练` / `指定模板`）+ 轮换推荐模板 Switch
4. **Clean Copy Rule**:
   - Follow the v2.0 restraint rule: NO feature marketing/explainer subtitles under headers or cards!

## Verification & Required Evidence
- Environment in PowerShell:
  ```powershell
  $env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot'
  $env:ANDROID_HOME = 'C:\Users\96422\AppData\Local\Android\Sdk'
  $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
  .\gradlew.bat :looplog-android:compileDebugKotlin --no-configuration-cache
  ```
- Deliverable in `worker_done`:
  1. Summary of created files and public Composable signatures in `com.wtiaw.looplog.ui.habits`
  2. Exact verification command run, exit code, and output
  3. Any notes for Coordinator wiring to `HabitSystemRepository`

Placement: this machine (local), the user named it.
