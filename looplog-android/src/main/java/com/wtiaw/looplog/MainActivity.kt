package com.wtiaw.looplog

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.wtiaw.looplog.data.BodyRepository
import com.wtiaw.looplog.data.HabitSystemRepository
import com.wtiaw.looplog.data.PreferencesRepository
import com.wtiaw.looplog.data.TrackRepository
import com.wtiaw.looplog.data.WorkoutRepository
import com.wtiaw.looplog.ui.LoopLogApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appContext = applicationContext
        val prefsRepo = PreferencesRepository(appContext)
        val habitRepo = HabitSystemRepository.getInstance(appContext)
        val workoutRepo = WorkoutRepository.getInstance(appContext)
        val bodyRepo = BodyRepository.getInstance(appContext)
        val trackRepo = TrackRepository.getInstance(appContext)
        enableEdgeToEdge()
        setContent {
            LoopLogApp(
                preferencesRepository = prefsRepo,
                habitSystemRepository = habitRepo,
                workoutRepository = workoutRepo,
                bodyRepository = bodyRepo,
                trackRepository = trackRepo,
                onDarkThemeResolved = { isDark ->
                    val style = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                },
            )
        }
    }
}
