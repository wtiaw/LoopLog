package com.wtiaw.looplog.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.dp
import com.wtiaw.looplog.data.AppUserSettings
import com.wtiaw.looplog.data.PreferencesRepository
import com.wtiaw.looplog.data.ThemeMode
import com.wtiaw.looplog.designsystem.BodyTrendIcon
import com.wtiaw.looplog.designsystem.DumbbellIcon
import com.wtiaw.looplog.designsystem.HabitCheckIcon
import com.wtiaw.looplog.designsystem.LoopLogFloatingBottomBar
import com.wtiaw.looplog.designsystem.LoopLogTheme
import com.wtiaw.looplog.designsystem.NavTabItem
import com.wtiaw.looplog.designsystem.TrackCalendarDotsIcon
import kotlinx.coroutines.launch

@Composable
fun LoopLogApp(
    preferencesRepository: PreferencesRepository,
    onDarkThemeResolved: (Boolean) -> Unit = {},
) {
    val settings by preferencesRepository.settingsFlow.collectAsState(initial = AppUserSettings())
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

        // Fall back to habits if active module was toggled off in settings
        LaunchedEffect(visibleTabs.map { it.id }) {
            if (visibleTabs.none { it.id == selectedTabId }) {
                selectedTabId = "habits"
            }
        }

        val showMsg: (String) -> Unit = { msg ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(msg)
            }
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
                    "habits" -> HabitsTabScreen(
                        trainEnabled = settings.modules.trainEnabled,
                        onQuickStartTrain = {
                            if (settings.modules.trainEnabled) selectedTabId = "train"
                        },
                        onShowMessage = showMsg,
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

            LoopLogFloatingBottomBar(
                tabs = visibleTabs,
                selectedTabId = selectedTabId,
                onTabSelected = { selectedTabId = it.id },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )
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
            )
        }
    }
}
