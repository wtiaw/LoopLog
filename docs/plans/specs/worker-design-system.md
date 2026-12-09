# Task: Build `:design-system` Compose Module (Warm Soft Theme, Motion & Icons)

## Goal
Implement the `:design-system` Android library module (`com.wtiaw.looplog.designsystem`) following the v2.0 Warm Soft ("和蔼圆润") design specification in `docs/design/looplog-design-spec.md` and `docs/design/tokens.json`. Deliver the complete Light/Dark theme, typography with tabular numerals (`tnum`), spring/seamless-loop motion primitives, custom rounded-duotone vector icons (including the 4-Tab bottom nav icons where Track is a minimal calendar grid with 2–3 dynamic color dots), and reusable core Compose components.

## Context & Target Files
- Workspace/Dir: `D:\project\LoopLog` (or your assigned child worktree)
- Reference specs (read-only):
  - `docs/design/looplog-design-spec.md`
  - `docs/design/tokens.json`
  - `docs/design/prototype.html`
- Module build file: `design-system/build.gradle.kts` (already wired in `settings.gradle.kts` and `gradle/libs.versions.toml`)

## Editable Scope (Strict)
- Allowed to edit: `design-system/**` ONLY
- Do NOT edit: `uhabits-core/**`, `uhabits-android/**`, `workout-core/**`, `looplog-android/**`, root `settings.gradle.kts`, `build.gradle.kts`, `gradle/**`, `docs/**`

## Requirements & Constraints
1. **Color System (`LoopLogColors.kt` & `LoopLogTheme.kt`)**:
   - Provide `LoopLogExtendedColors` via `CompositionLocalProvider` (`LocalLoopLogColors`) AND wire Material3 `lightColorScheme` / `darkColorScheme` cleanly.
   - Exact Warm Light tokens: `canvas=#FBF8F3`, `surface=#FFFFFF`, `surfaceMuted=#F4EFE6`, `surfaceRest=#F8F4ED`, `floatingBar=#342E2A`, `textPrimary=#2F2925`, `textSecondary=#7A7068`, `textMuted=#A69B92`, `onAccent=#FFFFFF`, `habit=#5B9A8B`, `habitSoft=#E5F2EE`, `workout=#E8835C`, `workoutSoft=#FCECE5`, `med=#D99B4E`, `medSoft=#F9F0DD`, `water=#5A96C8`, `waterSoft=#E6F1FA`, `danger=#D96B6B`, `borderSubtle=#EAE2D7`, `borderStrong=#D6CBBF`, heatmap levels `#E3F0EC/#B7DCD1/#83BCAE/#5B9A8B`.
   - Exact Warm Dark tokens: `canvas=#1C1815`, `surface=#27221E`, `surfaceMuted=#332C27`, `surfaceRest=#2D2722`, `floatingBar=#3F3731`, `textPrimary=#F6F0E8`, `textSecondary=#B3A69B`, `textMuted=#7D7269`, `onAccent=#1C1815`, `habit=#7AC4B2`, `habitSoft=#223631`, `workout=#F29D7A`, `workoutSoft=#3D2921`, `med=#E8B772`, `medSoft=#3B3123`, `water=#7DB4E3`, `waterSoft=#22303D`, `danger=#EA8A8A`, `borderSubtle=#3A332D`, `borderStrong=#50463E`, heatmap levels `#23332F/#2F4F47/#4E8779/#7AC4B2`.
2. **Typography & Shapes (`LoopLogTypography.kt`, `LoopLogShapes.kt`)**:
   - Rounded friendly hierarchy (`display`, `titleMd`, `titleSm`, `body`, `label`, `caption`, plus `numericDisplay`, `numericBody`, `timer` with `fontFeatureSettings = "tnum"`).
   - Shapes matching `tokens.json`: card `22.dp~24.dp`, panel `18.dp`, input `12.dp`, checkCell `10.dp~11.dp`, bottomBar `32.dp`, full pill `CircleShape`.
3. **Motion Choreography (`LoopLogMotion.kt`)**:
   - Spring specs for bottom nav sliding pill (`dampingRatio = 0.72f, stiffness = 460f`), jelly check (`dampingRatio = 0.56f, stiffness = 520f`), water fill (`dampingRatio = 0.78f, stiffness = 260f`), rest bar slide-in (`dampingRatio = 0.74f, stiffness = 380f`).
   - Seamless closed-loop animation helpers (e.g., `rememberSeamlessPulse()` using sinusoidal 0→1→0 cycle with zero seam jump; `WaterWaveProgressBar` with seamless repeating wave phase).
4. **Rounded-Duotone Icons (`LoopLogIcons.kt`)**:
   - Pure Compose `Canvas` / `ImageVector` composables (no external icon pack bloat):
     - `HabitCheckIcon`, `DumbbellIcon`, `BodyTrendIcon`, `TrackCalendarDotsIcon(showTrainDot: Boolean, showBodyDot: Boolean)` (minimal calendar grid with 1–3 dynamic color dots!), `WaterDropIcon`, `PillCapsuleIcon`, `SettingsGearIcon`, `StopwatchIcon`, `CheckmarkAnimatedIcon`.
5. **Reusable Core Components (`LoopLogComponents.kt`)**:
   - `LoopLogCard`: rounded warm surface card with subtle elevation in Light and warm tone contrast in Dark.
   - `LoopLogFloatingBottomBar`: accepts a dynamic list of 2–4 `NavTabItem`s and renders a **persistent sliding capsule indicator** that smoothly animates `offset` AND `width` via `animateDpAsState(spring(...))` whenever selected tab OR tab count changes!
   - `LoopCheckCell`: unified 4-state habit cell (`DONE`, `TODAY_TODO`, `MISSED`, `REST`) supporting `onClick` (today) and `onLongClick` (past backfill) with jelly bounce & animated checkmark draw.
   - `LoopLogPillButton` (solid primary, soft outlined secondary for non-primary workout templates, muted).
6. **Code Quality**:
   - Clean, idiomatic Kotlin + Jetpack Compose with `@Preview` functions.
   - Package root: `com.wtiaw.looplog.designsystem`.

## Verification & Required Evidence
- Environment in PowerShell (set before running Gradle, because child worktrees do not contain gitignored `local.properties`):
  ```powershell
  $env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot'
  $env:ANDROID_HOME = 'C:\Users\96422\AppData\Local\Android\Sdk'
  $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
  .\gradlew.bat :design-system:compileDebugKotlin :design-system:testDebugUnitTest --no-configuration-cache
  ```
- Deliverable in `worker_done`:
  1. Summary of created files and public APIs in `:design-system`
  2. Exact verification commands run, exit codes, and output
  3. Any remaining notes or follow-ups for `:looplog-android` integration

Placement: this machine (local), the user named it.
