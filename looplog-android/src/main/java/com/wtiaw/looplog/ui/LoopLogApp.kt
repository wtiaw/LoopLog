package com.wtiaw.looplog.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wtiaw.looplog.data.AppUserSettings
import com.wtiaw.looplog.data.HabitSystemRepository
import com.wtiaw.looplog.data.PreferencesRepository
import com.wtiaw.looplog.data.ThemeMode
import com.wtiaw.looplog.designsystem.BodyTrendIcon
import com.wtiaw.looplog.designsystem.DumbbellIcon
import com.wtiaw.looplog.designsystem.HabitCheckIcon
import com.wtiaw.looplog.designsystem.LoopLogFloatingBottomBar
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.NavTabItem
import com.wtiaw.looplog.designsystem.TrackCalendarDotsIcon
import com.wtiaw.looplog.ui.habits.HabitsHomeScreen
import com.wtiaw.looplog.ui.habits.HabitsScreenCallbacks
import com.wtiaw.looplog.ui.habits.HabitsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun LoopLogApp(
    preferencesRepository: PreferencesRepository,
    habitSystemRepository: HabitSystemRepository,
    onDarkThemeResolved: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val settings by preferencesRepository.settingsFlow.collectAsState(initial = AppUserSettings())
    val habitsViewModel: HabitsViewModel = viewModel(
        factory = remember(habitSystemRepository, preferencesRepository) {
            HabitsViewModel.Factory(habitSystemRepository, preferencesRepository)
        },
    )
    val habitsUiState by habitsViewModel.uiState.collectAsState()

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

        val showMsg: (String) -> Unit = { msg ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(msg)
            }
        }

        // SAF Document Picker: Import original Loop .db
        val importLauncher = rememberLauncherForActivityResult(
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
        val exportLauncher = rememberLauncherForActivityResult(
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

        val visibleTabs = buildList {
            add(
                NavTabItem(
                    id = "habits",
                    label = "习惯",
                    activeColor = colors.habit,
                    pillColor = colors.habitSoft,
                ) { _, tint -> HabitCheckIcon(size = 18.dp, tint = tint) },
            )
            if (settings.modules.trainEnabled) {
                add(
                    NavTabItem(
                        id = "train",
                        label = "训记",
                        activeColor = colors.workout,
                        pillColor = colors.workoutSoft,
                    ) { _, tint -> DumbbellIcon(size = 18.dp, tint = tint) },
                )
            }
            if (settings.modules.bodyEnabled) {
                add(
                    NavTabItem(
                        id = "body",
                        label = "身体",
                        activeColor = colors.habit,
                        pillColor = colors.habitSoft,
                    ) { _, tint -> BodyTrendIcon(size = 18.dp, tint = tint) },
                )
            }
            add(
                NavTabItem(
                    id = "track",
                    label = "轨迹",
                    activeColor = colors.habit,
                    pillColor = colors.habitSoft,
                ) { _, tint ->
                    TrackCalendarDotsIcon(
                        showTrainDot = settings.modules.trainEnabled,
                        showBodyDot = settings.modules.bodyEnabled,
                        size = 18.dp,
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

        val habitsCallbacks = remember(habitsViewModel, settings.modules.trainEnabled) {
            HabitsScreenCallbacks(
                onAddWater = { ml -> habitsViewModel.addWater(ml) { err -> err?.let(showMsg) } },
                onUndoWater = { habitsViewModel.undoWater { err -> err?.let(showMsg) } },
                onDeleteWaterLog = { id -> habitsViewModel.deleteWaterLog(id) { err -> err?.let(showMsg) } },
                onToggleMedSlot = { slotId -> habitsViewModel.toggleMedSlot(slotId) { err -> err?.let(showMsg) } },
                onBumpNumerical = { id, delta -> habitsViewModel.bumpNumerical(id, delta) { err -> err?.let(showMsg) } },
                onShiftWindow = { delta -> habitsViewModel.shiftWindow(delta) },
                onResetWindowToToday = { habitsViewModel.resetWindowToToday() },
                onToggleHabitDay = { id, date -> habitsViewModel.toggleHabitDay(id, date) { err -> err?.let(showMsg) } },
                onQuickStartWorkout = {
                    if (settings.modules.trainEnabled) selectedTabId = "train"
                },
                onCreateOrUpdateHabit = { payload -> habitsViewModel.createOrUpdateHabit(payload, showMsg) },
                onShowHint = showMsg,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .statusBarsPadding(),
        ) {
            Crossfade(
                targetState = selectedTabId,
                label = "LoopLogTabCrossfade",
                modifier = Modifier.fillMaxSize(),
            ) { tabId ->
                when (tabId) {
                    "habits" -> HabitsHomeScreen(
                        state = habitsUiState,
                        callbacks = habitsCallbacks,
                    )
                    "train" -> TrainTabScreen(onShowMessage = showMsg)
                    "body" -> BodyTabScreen(settings = settings, onShowMessage = showMsg)
                    "track" -> TrackTabScreen(
                        settings = settings,
                        onOpenSettings = { showSettings = true },
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp, start = 16.dp, end = 16.dp),
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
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
                    selectedTabId = selectedTabId,
                    onTabSelected = { selectedTabId = it.id },
                )
            }
        }

        if (!settings.onboardingCompleted) {
            OnboardingModuleSheet(
                initialTrainEnabled = settings.modules.trainEnabled,
                initialBodyEnabled = settings.modules.bodyEnabled,
                onConfirm = { train, body ->
                    scope.launch { preferencesRepository.completeOnboarding(train, body) }
                },
            )
        }

        if (showSettings) {
            SettingsBottomSheet(
                settings = settings,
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
                    importLauncher.launch(arrayOf("*/*"))
                },
                onExportLoopDb = {
                    showSettings = false
                    exportLauncher.launch("uhabits-looplog-backup.db")
                },
            )
        }
    }
}
