package com.wtiaw.looplog.ui

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wtiaw.looplog.data.AppUserSettings
import com.wtiaw.looplog.data.BleScaleScanner
import com.wtiaw.looplog.data.BodyRepository
import com.wtiaw.looplog.data.HabitSystemRepository
import com.wtiaw.looplog.data.PreferencesRepository
import com.wtiaw.looplog.data.ThemeMode
import com.wtiaw.looplog.data.TrackRepository
import com.wtiaw.looplog.data.WorkoutRepository
import com.wtiaw.looplog.designsystem.BodyTrendIcon
import com.wtiaw.looplog.designsystem.DumbbellIcon
import com.wtiaw.looplog.designsystem.HabitCheckIcon
import com.wtiaw.looplog.designsystem.LoopLogFloatingBottomBar
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.NavTabItem
import com.wtiaw.looplog.designsystem.TrackCalendarDotsIcon
import com.wtiaw.looplog.platform.DevicePlatform
import com.wtiaw.looplog.ui.body.BodyScreen
import com.wtiaw.looplog.ui.body.BodyScreenCallbacks
import com.wtiaw.looplog.ui.body.BodyViewModel
import com.wtiaw.looplog.ui.habits.HabitsHomeScreen
import com.wtiaw.looplog.ui.habits.HabitsScreenCallbacks
import com.wtiaw.looplog.ui.habits.HabitsViewModel
import com.wtiaw.looplog.ui.track.TrackScreen
import com.wtiaw.looplog.ui.track.TrackScreenCallbacks
import com.wtiaw.looplog.ui.track.TrackViewModel
import com.wtiaw.looplog.ui.train.LiveWorkoutCallbacks
import com.wtiaw.looplog.ui.train.LiveWorkoutScreen
import com.wtiaw.looplog.ui.train.TrainCallbacks
import com.wtiaw.looplog.ui.train.TrainHubScreen
import com.wtiaw.looplog.ui.train.TrainViewModel
import com.wtiaw.looplog.widget.LoopLogWidgetRefresher
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LoopLogApp(
    preferencesRepository: PreferencesRepository,
    habitSystemRepository: HabitSystemRepository,
    workoutRepository: WorkoutRepository,
    bodyRepository: BodyRepository,
    trackRepository: TrackRepository,
    onDarkThemeResolved: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val loadedSettings by preferencesRepository.settingsFlow.collectAsState(initial = null)
    val settings = loadedSettings ?: AppUserSettings()
    var splashAnimFinished by rememberSaveable { mutableStateOf(false) }
    val showSplash = !splashAnimFinished || loadedSettings == null

    val habitsViewModel: HabitsViewModel = viewModel(
        factory = remember(habitSystemRepository, preferencesRepository) {
            HabitsViewModel.Factory(habitSystemRepository, preferencesRepository)
        },
    )
    val trainViewModel: TrainViewModel = viewModel(
        factory = remember(appContext, workoutRepository, preferencesRepository) {
            TrainViewModel.Factory(appContext, workoutRepository, preferencesRepository)
        },
    )
    val bodyViewModel: BodyViewModel = viewModel(
        factory = remember(appContext, bodyRepository, preferencesRepository) {
            BodyViewModel.Factory(appContext, bodyRepository, preferencesRepository)
        },
    )
    val trackViewModel: TrackViewModel = viewModel(
        factory = remember(trackRepository, preferencesRepository) {
            TrackViewModel.Factory(trackRepository, preferencesRepository)
        },
    )

    val habitsUiState by habitsViewModel.uiState.collectAsState()
    val trainHubUiState by trainViewModel.hubUiState.collectAsState()
    val liveWorkoutUiState by trainViewModel.liveUiState.collectAsState()
    val isLiveOverlayOpen by trainViewModel.isLiveOverlayOpen.collectAsState()
    val bodyUiState by bodyViewModel.uiState.collectAsState()
    val trackUiState by trackViewModel.uiState.collectAsState()

    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }
    LaunchedEffect(darkTheme) { onDarkThemeResolved(darkTheme) }

    LoopLogTheme(darkTheme = darkTheme) {
        val colors = LoopLogTheme.colors
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        var selectedTabId by rememberSaveable { mutableStateOf("habits") }
        var showSettings by remember { mutableStateOf(false) }
        var firstLaunchGuideDone by rememberSaveable { mutableStateOf(false) }
        var manualGuideOpen by remember { mutableStateOf(false) }

        val showMsg: (String) -> Unit = { msg ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(msg)
            }
        }

        // SAF Document Picker: Import original Loop .db
        val importLoopDbLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val tempFile = withContext(Dispatchers.IO) {
                    val out = File(context.cacheDir, "import_loop_${System.currentTimeMillis()}.db")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("无法读取所选文件")
                    out
                }
                habitsViewModel.importLoopDatabase(tempFile) { _, msg ->
                    tempFile.delete()
                    showMsg(msg)
                }
            }
        }

        // SAF Document Creator: Export Loop-compatible .db
        val exportLoopDbLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
        ) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            val tempFile = File(context.cacheDir, "export_loop_${System.currentTimeMillis()}.db")
            habitsViewModel.exportLoopDatabase(tempFile) { ok, msg ->
                if (!ok) {
                    tempFile.delete()
                    showMsg(msg)
                    return@exportLoopDatabase
                }
                scope.launch {
                    val writeResult = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { output ->
                                tempFile.inputStream().use { input -> input.copyTo(output) }
                            } ?: error("无法写入目标路径")
                        }.also { tempFile.delete() }
                    }
                    writeResult.onSuccess { showMsg(msg) }
                        .onFailure { showMsg("导出写入失败：${it.message}") }
                }
            }
        }

        // SAF Document Picker: Vendor ZIP/CSV body export (Huawei / Xiaomi / OPPO)
        val importVendorExportLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val pair = withContext(Dispatchers.IO) {
                    runCatching {
                        val displayName = resolveDocumentDisplayName(context, uri)
                        val ext = if (displayName.endsWith(".zip", ignoreCase = true)) ".zip" else ".csv"
                        val out = File(context.cacheDir, "vendor_body_${System.currentTimeMillis()}$ext")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            out.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("无法读取导出包")
                        out to displayName
                    }
                }
                pair.onSuccess { (file, name) ->
                    bodyViewModel.importVendorExportFile(file, name) { msg ->
                        file.delete()
                        showMsg(msg)
                    }
                }.onFailure {
                    showMsg("读取导出文件失败：${it.message}")
                }
            }
        }

        // BLE runtime permissions launcher
        val blePermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) { grants ->
            if (grants.values.all { it }) {
                bodyViewModel.startBleScan(showMsg)
            } else {
                showMsg("未授予蓝牙权限，无法扫描体脂秤")
            }
        }

        // Health Connect permissions launcher
        val healthConnectPermissionLauncher = rememberLauncherForActivityResult(
            contract = remember(bodyViewModel) { bodyViewModel.healthConnectReader.createPermissionRequestContract() },
        ) { granted ->
            bodyViewModel.onHealthConnectPermissionsResult(granted, showMsg)
        }

        val visibleTabs = buildList {
            add(
                NavTabItem(
                    id = "habits",
                    label = "习惯",
                    activeColor = colors.textPrimary,
                    pillColor = if (darkTheme) SummaryTone.Mint.dark else SummaryTone.Mint.light,
                ) { _, tint -> HabitCheckIcon(size = 22.dp, tint = tint) },
            )
            if (settings.modules.trainEnabled) {
                add(
                    NavTabItem(
                        id = "train",
                        label = "训记",
                        activeColor = colors.textPrimary,
                        pillColor = if (darkTheme) SummaryTone.Peach.dark else SummaryTone.Peach.light,
                    ) { _, tint -> DumbbellIcon(size = 22.dp, tint = tint) },
                )
            }
            if (settings.modules.bodyEnabled) {
                add(
                    NavTabItem(
                        id = "body",
                        label = "身体",
                        activeColor = colors.textPrimary,
                        pillColor = if (darkTheme) SummaryTone.Lilac.dark else SummaryTone.Lilac.light,
                    ) { _, tint -> BodyTrendIcon(size = 22.dp, tint = tint) },
                )
            }
            add(
                NavTabItem(
                    id = "track",
                    label = "轨迹",
                    activeColor = colors.textPrimary,
                    pillColor = if (darkTheme) SummaryTone.Honey.dark else SummaryTone.Honey.light,
                ) { _, tint ->
                    TrackCalendarDotsIcon(
                        showTrainDot = settings.modules.trainEnabled,
                        showBodyDot = settings.modules.bodyEnabled,
                        size = 22.dp,
                        tint = tint,
                    )
                },
            )
        }

        LaunchedEffect(visibleTabs.map { it.id }) {
            if (visibleTabs.none { it.id == selectedTabId }) {
                selectedTabId = "habits"
            }
        }

        val habitsCallbacks = remember(habitsViewModel, trainViewModel, settings.modules.trainEnabled) {
            HabitsScreenCallbacks(
                onAddWater = { ml -> habitsViewModel.addWater(ml) { err -> err?.let(showMsg) } },
                onUndoWater = { habitsViewModel.undoWater { err -> err?.let(showMsg) } },
                onDeleteWaterLog = { id -> habitsViewModel.deleteWaterLog(id) { err -> err?.let(showMsg) } },
                onToggleMedSlot = { slotId -> habitsViewModel.toggleMedSlot(slotId) { err -> err?.let(showMsg) } },
                onDeleteMedSlot = { slotId -> habitsViewModel.deleteMedSlot(slotId, showMsg) },
                onBumpNumerical = { id, delta -> habitsViewModel.bumpNumerical(id, delta) { err -> err?.let(showMsg) } },
                onShiftWindow = { delta -> habitsViewModel.shiftWindow(delta) },
                onResetWindowToToday = { habitsViewModel.resetWindowToToday() },
                onToggleHabitDay = { id, date -> habitsViewModel.toggleHabitDay(id, date) { err -> err?.let(showMsg) } },
                onQuickStartWorkout = { templateHint ->
                    if (settings.modules.trainEnabled) {
                        selectedTabId = "train"
                        trainViewModel.startRecommendedOrNamedTemplate(templateHint, showMsg)
                    }
                },
                onCreateOrUpdateHabit = { payload -> habitsViewModel.createOrUpdateHabit(payload, showMsg) },
                onDeleteHabit = { id -> habitsViewModel.deleteHabit(id, showMsg) },
                onShowHint = showMsg,
            )
        }

        val trainCallbacks = remember(trainViewModel) {
            TrainCallbacks(
                onStartFreeWorkout = { trainViewModel.startFreeWorkout(showMsg) },
                onResumeActiveWorkout = { trainViewModel.openActiveWorkout() },
                onStartTemplate = { templateId -> trainViewModel.startTemplate(templateId, showMsg) },
                onCreateTemplate = { name, split, exercises ->
                    trainViewModel.createTemplate(name, split, exercises, showMsg)
                },
                onUpdateTemplate = { id, name, split, exercises ->
                    trainViewModel.updateTemplate(id, name, split, exercises, showMsg)
                },
                onDeleteTemplate = { templateId -> trainViewModel.deleteTemplate(templateId, showMsg) },
                onImportStarterTemplates = { trainViewModel.importStarterTemplates(showMsg) },
                onCreateCustomExercise = { name, group, rest ->
                    trainViewModel.createCustomExercise(name, group, rest, showMsg)
                },
                onActivateBuiltInPlan = { planId -> trainViewModel.activateBuiltInPlan(planId, showMsg) },
                onSaveCustomPlan = { plan -> trainViewModel.saveCustomPlan(plan, showMsg) },
                onSaveGuidedPlan = { bundle -> trainViewModel.saveGuidedPlan(bundle, showMsg) },
                onPostponeToday = { trainViewModel.postponeToday(showMsg) },
                onMakeUpMissed = { trainViewModel.adjustMissed(true, showMsg) },
                onSkipMissed = { trainViewModel.adjustMissed(false, showMsg) },
                onUndoAdjustment = { trainViewModel.undoAdjustment(showMsg) },
                onFollowProgress = { enabled -> trainViewModel.followProgress(enabled, showMsg) },
                onUndoPostponeToday = { trainViewModel.undoPostponeToday(showMsg) },
                onClearActivePlan = { trainViewModel.clearActivePlan(showMsg) },
            )
        }

        val liveWorkoutCallbacks = remember(trainViewModel) {
            LiveWorkoutCallbacks(
                onCollapse = { trainViewModel.collapseLiveWorkout() },
                onUpdateSet = { setId, weight, reps, completed, triggerRest, exerciseName ->
                    trainViewModel.updateSet(setId, weight, reps, completed, triggerRest, exerciseName, showMsg)
                },
                onAddSet = { seId -> trainViewModel.addSet(seId, showMsg) },
                onAddExercise = { exId -> trainViewModel.addExercise(exId, showMsg) },
                onReplaceExercise = { seId, newExId -> trainViewModel.replaceExercise(seId, newExId, showMsg) },
                onAdjustRest = { delta -> trainViewModel.adjustRest(delta) },
                onSkipRest = { trainViewModel.skipRest() },
                onFinishWorkout = { saveName -> trainViewModel.finishWorkout(saveName, showMsg) },
                onDiscardWorkout = { trainViewModel.discardWorkout(showMsg) },
            )
        }

        val bodyCallbacks = remember(bodyViewModel) {
            BodyScreenCallbacks(
                onSaveManualMetric = { kg, fat -> bodyViewModel.saveManualMetric(kg, fat, showMsg) },
                onUpdateMetric = { id, kg, fat -> bodyViewModel.updateMetric(id, kg, fat, showMsg) },
                onDeleteMetric = { id -> bodyViewModel.deleteMetric(id, showMsg) },
                onSaveCircumference = { w, c, a, t -> bodyViewModel.saveCircumference(w, c, a, t, showMsg) },
                onStartBleScan = {
                    if (bodyViewModel.bleScanner.hasPermissions()) {
                        bodyViewModel.startBleScan(showMsg)
                    } else {
                        blePermissionLauncher.launch(BleScaleScanner.requiredPermissions())
                    }
                },
                onStopBleScan = { bodyViewModel.stopBleScan() },
                onSyncHealthConnect = {
                    bodyViewModel.syncHealthConnect(
                        onNeedPermissions = { perms -> healthConnectPermissionLauncher.launch(perms) },
                        onMessage = showMsg,
                    )
                },
                onImportVendorExport = {
                    importVendorExportLauncher.launch(
                        arrayOf(
                            "application/zip",
                            "text/csv",
                            "text/comma-separated-values",
                            "text/plain",
                            "*/*",
                        ),
                    )
                },
            )
        }

        val trackCallbacks = remember(trackViewModel) {
            TrackScreenCallbacks(
                onSelectDate = { trackViewModel.selectDate(it) },
                onPreviousMonth = { trackViewModel.previousMonth() },
                onNextMonth = { trackViewModel.nextMonth() },
                onOpenSettings = { showSettings = true },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .statusBarsPadding(),
        ) {
            AnimatedContent(
                targetState = selectedTabId,
                label = "LoopLogTabSlide",
                transitionSpec = {
                    val source = visibleTabs.indexOfFirst { it.id == initialState }
                    val target = visibleTabs.indexOfFirst { it.id == targetState }
                    val direction = if (target > source) 1 else -1
                    (slideInHorizontally(tween(270)) { direction * it / 12 } +
                        fadeIn(tween(210))) togetherWith fadeOut(tween(130))
                },
                modifier = Modifier.fillMaxSize(),
            ) { tabId ->
                when (tabId) {
                    "habits" -> HabitsHomeScreen(
                        state = habitsUiState,
                        callbacks = habitsCallbacks,
                    )
                    "train" -> TrainHubScreen(
                        state = trainHubUiState,
                        callbacks = trainCallbacks,
                    )
                    "body" -> BodyScreen(
                        state = bodyUiState,
                        callbacks = bodyCallbacks,
                    )
                    "track" -> TrackScreen(
                        state = trackUiState,
                        callbacks = trackCallbacks,
                    )
                }
            }

            // Bottom floating bar hidden while full-screen Live Workout overlay is open
            AnimatedVisibility(
                visible = !(isLiveOverlayOpen && liveWorkoutUiState != null),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.28f to colors.canvas.copy(alpha = 0.88f),
                                0.55f to colors.canvas,
                                1.0f to colors.canvas,
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp),
                ) {
                    LoopLogFloatingBottomBar(
                        tabs = visibleTabs,
                        height = 68.dp,
                        selectedTabId = selectedTabId,
                        onTabSelected = { selectedTabId = it.id },
                    )
                }
            }

            // Full-screen Live Workout Overlay
            AnimatedVisibility(
                visible = isLiveOverlayOpen && liveWorkoutUiState != null,
                enter = slideInVertically { it / 4 } + fadeIn(),
                exit = slideOutVertically { it / 4 } + fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                liveWorkoutUiState?.let { liveState ->
                    LiveWorkoutScreen(
                        state = liveState,
                        callbacks = liveWorkoutCallbacks,
                        availableExercises = trainHubUiState.exercises,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.canvas),
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp, start = 16.dp, end = 16.dp),
            )

            // Interactive Visual Guide (first launch before module picker, or re-opened from Settings)
            val showFirstLaunchGuide = !showSplash && !settings.onboardingCompleted && !firstLaunchGuideDone
            AnimatedVisibility(
                visible = showFirstLaunchGuide || manualGuideOpen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                LoopLogGuideOverlay(
                    isFirstLaunch = showFirstLaunchGuide,
                    onFinish = {
                        if (showFirstLaunchGuide) firstLaunchGuideDone = true
                        manualGuideOpen = false
                    },
                )
            }

            // Warm Soft Launch Splash Overlay
            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                LoopLogSplashOverlay(
                    onFinished = { splashAnimFinished = true },
                )
            }
        }

        if (!showSplash && !settings.onboardingCompleted && firstLaunchGuideDone) {
            OnboardingModuleSheet(
                initialTrainEnabled = settings.modules.trainEnabled,
                initialBodyEnabled = settings.modules.bodyEnabled,
                onConfirm = { train, body ->
                    scope.launch { preferencesRepository.completeOnboarding(train, body) }
                },
            )
        }

        if (showSettings) {
            val deviceOsFamily = DevicePlatform.current()
            SettingsBottomSheet(
                settings = settings,
                deviceOsFamily = deviceOsFamily,
                onDismiss = { showSettings = false },
                onThemeModeChange = { mode ->
                    scope.launch { preferencesRepository.setThemeMode(mode) }
                },
                onTrainToggle = { enabled ->
                    scope.launch { preferencesRepository.setTrainEnabled(enabled) }
                },
                onBodyToggle = { enabled ->
                    scope.launch { preferencesRepository.setBodyEnabled(enabled) }
                },
                onProfileSave = { h, w ->
                    scope.launch { preferencesRepository.updateProfile(h, w) }
                },
                onImportLoopDb = {
                    showSettings = false
                    importLoopDbLauncher.launch(arrayOf("*/*"))
                },
                onExportLoopDb = {
                    showSettings = false
                    exportLoopDbLauncher.launch("uhabits-looplog-backup.db")
                },
                onOpenBackgroundKeepAliveSettings = {
                    if (!DevicePlatform.openBackgroundKeepAliveSettings(context)) {
                        Toast.makeText(context, "未能打开系统应用设置", Toast.LENGTH_SHORT).show()
                    }
                },
                onPinWidget = { kind ->
                    val ok = runCatching { LoopLogWidgetRefresher.requestPin(context, kind) }.getOrDefault(false)
                    showSettings = false
                    if (ok) {
                        showMsg("请在弹窗中确认添加「${kind.title}」到桌面")
                    } else {
                        Toast.makeText(context, DevicePlatform.widgetPinFallbackHint(deviceOsFamily), Toast.LENGTH_LONG)
                            .show()
                    }
                },
                onOpenGuide = {
                    showSettings = false
                    manualGuideOpen = true
                },
            )
        }
    }
}

private fun resolveDocumentDisplayName(context: android.content.Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val name = cursor.getString(0)
            if (!name.isNullOrBlank()) return name
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "export.csv"
}
