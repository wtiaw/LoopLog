package com.wtiaw.looplog

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.wtiaw.looplog.data.HabitSystemRepository
import com.wtiaw.looplog.data.PreferencesRepository
import com.wtiaw.looplog.ui.LoopLogApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefsRepo = PreferencesRepository(applicationContext)
        val habitRepo = HabitSystemRepository.getInstance(applicationContext)
        enableEdgeToEdge()
        setContent {
            LoopLogApp(
                preferencesRepository = prefsRepo,
                habitSystemRepository = habitRepo,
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
