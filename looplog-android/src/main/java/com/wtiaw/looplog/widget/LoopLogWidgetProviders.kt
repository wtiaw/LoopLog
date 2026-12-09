package com.wtiaw.looplog.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.wtiaw.looplog.data.HabitSystemRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

abstract class BaseLoopLogWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                LoopLogWidgetRefresher.refreshAllSync(context)
            } catch (_: Throwable) {
                // Keep previous widget views if storage is momentarily busy.
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        when (action) {
            LoopLogWidgetActions.ACTION_ADD_WATER -> {
                val ml = intent.getIntExtra(LoopLogWidgetActions.EXTRA_WATER_ML, 0)
                if (ml > 0) {
                    runAsyncAction(context) { repo, today ->
                        val snap = repo.getTodaySnapshotOnce(today)
                        if (snap.waterWidget == null) {
                            repo.saveOrUpdateWaterWidget(targetMl = 2000, steps = listOf(200, 300, 500))
                        }
                        repo.addWater(ml, today)
                    }
                }
            }
            LoopLogWidgetActions.ACTION_TOGGLE_MED_SLOT -> {
                val slotId = intent.getStringExtra(LoopLogWidgetActions.EXTRA_MED_SLOT_ID)
                if (!slotId.isNullOrBlank()) {
                    runAsyncAction(context) { repo, today ->
                        repo.toggleMedSlot(slotId, today)
                    }
                }
            }
            LoopLogWidgetActions.ACTION_TOGGLE_HABIT -> {
                val habitId = intent.getLongExtra(LoopLogWidgetActions.EXTRA_HABIT_ID, -1L)
                if (habitId >= 0L) {
                    runAsyncAction(context) { repo, today ->
                        repo.toggleMatrixDay(habitId, today)
                    }
                }
            }
            LoopLogWidgetActions.ACTION_REFRESH_ALL,
            LoopLogWidgetActions.ACTION_MIUI_EXPOSURE_UPDATE,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val pendingResult = goAsync()
                widgetScope.launch {
                    try {
                        LoopLogWidgetRefresher.refreshAllSync(context)
                    } catch (_: Throwable) {
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            else -> super.onReceive(context, intent)
        }
    }

    private fun runAsyncAction(
        context: Context,
        block: suspend (HabitSystemRepository, LocalDate) -> Unit,
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        widgetScope.launch {
            try {
                val today = LocalDate.now(ZoneId.systemDefault())
                val repo = HabitSystemRepository.getInstance(appContext)
                block(repo, today)
                LoopLogWidgetRefresher.refreshAllSync(appContext)
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

class LoopLogTodayWidgetProvider : BaseLoopLogWidgetProvider()

class LoopLogWaterWidgetProvider : BaseLoopLogWidgetProvider()

class LoopLogMedWidgetProvider : BaseLoopLogWidgetProvider()
