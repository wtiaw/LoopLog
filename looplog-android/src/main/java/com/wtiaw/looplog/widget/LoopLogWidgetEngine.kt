package com.wtiaw.looplog.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.wtiaw.looplog.MainActivity
import com.wtiaw.looplog.R
import com.wtiaw.looplog.data.HabitSystemRepository
import com.wtiaw.looplog.data.HabitsDataSnapshot
import com.wtiaw.looplog.data.MatrixHabitData
import com.wtiaw.looplog.data.MedSlotStatus
import com.wtiaw.looplog.workoutcore.bridge.MedSceneTag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

object LoopLogWidgetActions {
    const val ACTION_ADD_WATER = "com.wtiaw.looplog.widget.ACTION_ADD_WATER"
    const val ACTION_TOGGLE_MED_SLOT = "com.wtiaw.looplog.widget.ACTION_TOGGLE_MED_SLOT"
    const val ACTION_TOGGLE_HABIT = "com.wtiaw.looplog.widget.ACTION_TOGGLE_HABIT"
    const val ACTION_REFRESH_ALL = "com.wtiaw.looplog.widget.ACTION_REFRESH_ALL"
    const val ACTION_MIUI_EXPOSURE_UPDATE = "miui.appwidget.action.APPWIDGET_UPDATE"

    const val EXTRA_WATER_ML = "extra_water_ml"
    const val EXTRA_MED_SLOT_ID = "extra_med_slot_id"
    const val EXTRA_HABIT_ID = "extra_habit_id"
}

enum class LoopLogWidgetKind(
    val title: String,
    val sizeBadge: String,
    val providerClass: Class<out BaseLoopLogWidgetProvider>,
) {
    TODAY("今日概览", "4×2", LoopLogTodayWidgetProvider::class.java),
    WATER("每日喝水", "2×2", LoopLogWaterWidgetProvider::class.java),
    MED("定时用药", "4×2", LoopLogMedWidgetProvider::class.java),
}

object LoopLogWidgetRefresher {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            runCatching { refreshAllSync(appContext) }
        }
    }

    suspend fun refreshAllSync(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val todayIds = manager.getAppWidgetIds(ComponentName(appContext, LoopLogTodayWidgetProvider::class.java))
        val waterIds = manager.getAppWidgetIds(ComponentName(appContext, LoopLogWaterWidgetProvider::class.java))
        val medIds = manager.getAppWidgetIds(ComponentName(appContext, LoopLogMedWidgetProvider::class.java))
        if (todayIds.isEmpty() && waterIds.isEmpty() && medIds.isEmpty()) return

        val today = LocalDate.now(ZoneId.systemDefault())
        val snapshot = HabitSystemRepository.getInstance(appContext).getTodaySnapshotOnce(today)

        if (todayIds.isNotEmpty()) {
            val views = buildTodayRemoteViews(appContext, snapshot, today)
            todayIds.forEach { id -> manager.updateAppWidget(id, views) }
        }
        if (waterIds.isNotEmpty()) {
            val views = buildWaterRemoteViews(appContext, snapshot)
            waterIds.forEach { id -> manager.updateAppWidget(id, views) }
        }
        if (medIds.isNotEmpty()) {
            val views = buildMedRemoteViews(appContext, snapshot)
            medIds.forEach { id -> manager.updateAppWidget(id, views) }
        }
    }

    fun requestPin(context: Context, kind: LoopLogWidgetKind): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, kind.providerClass)
        return runCatching {
            manager.requestPinAppWidget(provider, null, null)
        }.getOrDefault(false)
    }

    fun buildWaterRemoteViews(context: Context, snapshot: HabitsDataSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_water)
        views.setOnClickPendingIntent(R.id.widget_water_root, openAppPendingIntent(context, 1001))

        val water = snapshot.waterWidget
        val currentMl = water?.todayMl ?: 0
        val targetMl = (water?.targetMl ?: 2000).coerceAtLeast(1)
        val steps = water?.steps?.filter { it > 0 }?.takeIf { it.size >= 2 } ?: listOf(200, 300)
        val pct = ((currentMl.toFloat() / targetMl.toFloat()) * 100f).toInt().coerceIn(0, 100)

        views.setTextViewText(R.id.widget_water_current, currentMl.toString())
        views.setTextViewText(R.id.widget_water_target, "/ $targetMl ml")
        views.setProgressBar(R.id.widget_water_progress, 100, pct, false)

        val goalReached = water != null && water.targetMl > 0 && currentMl >= targetMl
        views.setTextViewText(R.id.widget_water_percent, "$pct%")
        views.setInt(
            R.id.widget_water_percent,
            "setBackgroundResource",
            if (goalReached) R.drawable.widget_pill_habit_soft else R.drawable.widget_pill_water_soft,
        )
        views.setTextColor(
            R.id.widget_water_percent,
            ContextCompat.getColor(context, if (goalReached) R.color.widget_habit else R.color.widget_water),
        )

        views.setTextViewText(R.id.widget_water_btn_1, "+${steps[0]}")
        views.setTextViewText(R.id.widget_water_btn_2, "+${steps[1]}")
        views.setOnClickPendingIntent(
            R.id.widget_water_btn_1,
            waterActionPendingIntent(context, steps[0], 2001),
        )
        views.setOnClickPendingIntent(
            R.id.widget_water_btn_2,
            waterActionPendingIntent(context, steps[1], 2002),
        )
        return views
    }

    fun buildMedRemoteViews(context: Context, snapshot: HabitsDataSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_med)
        views.setOnClickPendingIntent(R.id.widget_med_root, openAppPendingIntent(context, 1002))

        val slots = snapshot.medWidget?.slots.orEmpty()
        val doneCount = slots.count { it.done }
        val totalCount = slots.size
        val allDone = totalCount > 0 && doneCount == totalCount

        views.setTextViewText(
            R.id.widget_med_badge,
            if (allDone) "✓ 全部已服" else "$doneCount / $totalCount",
        )
        views.setInt(
            R.id.widget_med_badge,
            "setBackgroundResource",
            if (allDone) R.drawable.widget_pill_habit_soft else R.drawable.widget_pill_med_soft,
        )
        views.setDynamicTextColor(
            context,
            R.id.widget_med_badge,
            if (allDone) R.color.widget_habit else R.color.widget_med_time_text,
        )

        if (slots.isEmpty()) {
            views.setViewVisibility(R.id.widget_med_empty, View.VISIBLE)
            views.setViewVisibility(R.id.widget_med_list, View.GONE)
            views.setViewVisibility(R.id.widget_med_footer, View.GONE)
            return views
        }

        views.setViewVisibility(R.id.widget_med_empty, View.GONE)
        views.setViewVisibility(R.id.widget_med_list, View.VISIBLE)
        views.setViewVisibility(
            R.id.widget_med_footer,
            if (slots.size <= 2) View.VISIBLE else View.GONE,
        )

        val rowIds = intArrayOf(R.id.widget_med_row_0, R.id.widget_med_row_1, R.id.widget_med_row_2)
        val timeIds = intArrayOf(R.id.widget_med_time_0, R.id.widget_med_time_1, R.id.widget_med_time_2)
        val sceneIds = intArrayOf(R.id.widget_med_scene_0, R.id.widget_med_scene_1, R.id.widget_med_scene_2)
        val itemIds = intArrayOf(R.id.widget_med_items_0, R.id.widget_med_items_1, R.id.widget_med_items_2)
        val actionIds = intArrayOf(R.id.widget_med_action_0, R.id.widget_med_action_1, R.id.widget_med_action_2)

        // Prioritize due/pending slots first if user has >3 slots
        val displaySlots = if (slots.size <= 3) {
            slots
        } else {
            (slots.filter { !it.done } + slots.filter { it.done }).take(3)
        }

        for (i in 0..2) {
            val slot = displaySlots.getOrNull(i)
            if (slot == null) {
                views.setViewVisibility(rowIds[i], View.GONE)
                continue
            }
            views.setViewVisibility(rowIds[i], View.VISIBLE)
            views.setTextViewText(timeIds[i], slot.planTime)
            views.setTextViewText(sceneIds[i], slot.sceneTag.toShortZhLabel())
            views.setTextViewText(itemIds[i], slot.itemsSummary)

            val rowBg = when {
                slot.done -> R.drawable.widget_row_done_bg
                slot.isDue -> R.drawable.widget_row_due_bg
                else -> R.drawable.widget_row_bg
            }
            views.setInt(rowIds[i], "setBackgroundResource", rowBg)

            val actionLabel = if (slot.done) "✓ ${slot.actualTime.orEmpty()}".trim() else "服药"
            val actionBg = when {
                slot.done -> R.drawable.widget_pill_habit_soft
                slot.isDue -> R.drawable.widget_pill_workout_primary
                else -> R.drawable.widget_pill_surface
            }
            val actionColor = when {
                slot.done -> R.color.widget_habit
                slot.isDue -> R.color.widget_on_accent
                else -> R.color.widget_text_primary
            }
            views.setTextViewText(actionIds[i], actionLabel)
            views.setInt(actionIds[i], "setBackgroundResource", actionBg)
            views.setDynamicTextColor(context, actionIds[i], actionColor)

            val pi = medActionPendingIntent(context, slot.slotId, 3000 + i)
            views.setOnClickPendingIntent(rowIds[i], pi)
            views.setOnClickPendingIntent(actionIds[i], pi)
        }
        return views
    }

    fun buildTodayRemoteViews(
        context: Context,
        snapshot: HabitsDataSnapshot,
        today: LocalDate,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_today)
        views.setOnClickPendingIntent(R.id.widget_today_root, openAppPendingIntent(context, 1003))
        views.setTextViewText(R.id.widget_today_cal_day, today.dayOfMonth.toString())
        views.setTextViewText(R.id.widget_today_date, formatWidgetMonthWeekday(today))

        val items = buildTodayQuickItems(snapshot)
        val totalItems = countTotalDailyItems(snapshot)
        val doneItems = countDoneDailyItems(snapshot)
        val allDone = totalItems > 0 && doneItems == totalItems
        views.setTextViewText(
            R.id.widget_today_badge,
            when {
                allDone -> "✓ 今日全达成"
                totalItems > 0 -> "$doneItems / $totalItems"
                else -> "0 / 0"
            },
        )
        views.setInt(
            R.id.widget_today_badge,
            "setBackgroundResource",
            if (allDone) R.drawable.widget_pill_habit_primary else R.drawable.widget_pill_habit_soft,
        )
        views.setDynamicTextColor(
            context,
            R.id.widget_today_badge,
            if (allDone) R.color.widget_on_accent else R.color.widget_habit,
        )

        if (items.isEmpty()) {
            views.setViewVisibility(R.id.widget_today_empty, View.VISIBLE)
            views.setViewVisibility(R.id.widget_today_list, View.GONE)
            views.setViewVisibility(R.id.widget_today_footer, View.GONE)
            return views
        }

        views.setViewVisibility(R.id.widget_today_empty, View.GONE)
        views.setViewVisibility(R.id.widget_today_list, View.VISIBLE)
        views.setViewVisibility(
            R.id.widget_today_footer,
            if (items.size <= 2) View.VISIBLE else View.GONE,
        )

        val rowIds = intArrayOf(R.id.widget_today_row_0, R.id.widget_today_row_1, R.id.widget_today_row_2)
        val dotIds = intArrayOf(R.id.widget_today_dot_0, R.id.widget_today_dot_1, R.id.widget_today_dot_2)
        val titleIds = intArrayOf(R.id.widget_today_title_0, R.id.widget_today_title_1, R.id.widget_today_title_2)
        val subIds = intArrayOf(R.id.widget_today_sub_0, R.id.widget_today_sub_1, R.id.widget_today_sub_2)
        val actionIds = intArrayOf(R.id.widget_today_action_0, R.id.widget_today_action_1, R.id.widget_today_action_2)

        for (i in 0..2) {
            val entry = items.getOrNull(i)
            if (entry == null) {
                views.setViewVisibility(rowIds[i], View.GONE)
                continue
            }
            views.setViewVisibility(rowIds[i], View.VISIBLE)
            views.setImageViewResource(dotIds[i], entry.dotDrawableRes)
            views.setTextViewText(titleIds[i], entry.title)
            if (entry.subtitle.isBlank()) {
                views.setViewVisibility(subIds[i], View.GONE)
            } else {
                views.setViewVisibility(subIds[i], View.VISIBLE)
                views.setTextViewText(subIds[i], entry.subtitle)
            }
            views.setTextViewText(actionIds[i], entry.actionText)
            views.setInt(rowIds[i], "setBackgroundResource", entry.rowBgRes)
            views.setInt(actionIds[i], "setBackgroundResource", entry.actionBgRes)
            views.setDynamicTextColor(context, actionIds[i], entry.actionTextColorRes)

            val pi = when (entry.action) {
                is TodayQuickAction.AddWater -> waterActionPendingIntent(context, entry.action.ml, 4000 + i)
                is TodayQuickAction.ToggleMed -> medActionPendingIntent(context, entry.action.slotId, 4100 + i)
                is TodayQuickAction.ToggleHabit -> habitActionPendingIntent(context, entry.action.habitId, 4200 + i)
            }
            views.setOnClickPendingIntent(rowIds[i], pi)
            views.setOnClickPendingIntent(actionIds[i], pi)
        }
        return views
    }

    private sealed interface TodayQuickAction {
        data class AddWater(val ml: Int) : TodayQuickAction
        data class ToggleMed(val slotId: String) : TodayQuickAction
        data class ToggleHabit(val habitId: Long) : TodayQuickAction
    }

    private data class TodayQuickRow(
        val title: String,
        val subtitle: String,
        val actionText: String,
        val dotDrawableRes: Int,
        val rowBgRes: Int,
        val actionBgRes: Int,
        val actionTextColorRes: Int,
        val action: TodayQuickAction,
    )

    private fun buildTodayQuickItems(snapshot: HabitsDataSnapshot): List<TodayQuickRow> {
        val result = mutableListOf<TodayQuickRow>()

        // 1. Water quick row (if enabled)
        snapshot.waterWidget?.let { water ->
            val step = water.steps.firstOrNull { it > 0 } ?: 200
            val done = water.todayMl >= water.targetMl && water.targetMl > 0
            result += TodayQuickRow(
                title = "每日喝水",
                subtitle = "${water.todayMl}/${water.targetMl}ml",
                actionText = "+${step}ml",
                dotDrawableRes = R.drawable.widget_dot_water,
                rowBgRes = if (done) R.drawable.widget_row_done_bg else R.drawable.widget_row_bg,
                actionBgRes = R.drawable.widget_pill_water_primary,
                actionTextColorRes = R.color.widget_on_accent,
                action = TodayQuickAction.AddWater(step),
            )
        }

        // 2. Next pending medication slot (or latest done slot if all done)
        val medSlots = snapshot.medWidget?.slots.orEmpty()
        val pickedSlot: MedSlotStatus? = medSlots.firstOrNull { !it.done && it.isDue }
            ?: medSlots.firstOrNull { !it.done }
            ?: medSlots.firstOrNull()
        pickedSlot?.let { slot ->
            result += TodayQuickRow(
                title = "${slot.planTime} · ${slot.itemsSummary}",
                subtitle = slot.sceneTag.toShortZhLabel(),
                actionText = if (slot.done) "✓" else "服药",
                dotDrawableRes = if (slot.isDue && !slot.done) R.drawable.widget_dot_workout else R.drawable.widget_dot_med,
                rowBgRes = when {
                    slot.done -> R.drawable.widget_row_done_bg
                    slot.isDue -> R.drawable.widget_row_due_bg
                    else -> R.drawable.widget_row_bg
                },
                actionBgRes = when {
                    slot.done -> R.drawable.widget_pill_habit_soft
                    slot.isDue -> R.drawable.widget_pill_workout_primary
                    else -> R.drawable.widget_pill_surface
                },
                actionTextColorRes = when {
                    slot.done -> R.color.widget_habit
                    slot.isDue -> R.color.widget_on_accent
                    else -> R.color.widget_text_primary
                },
                action = TodayQuickAction.ToggleMed(slot.slotId),
            )
        }

        // 3. Fill remaining slots (up to 3 total) with matrix habits (pending first)
        val orderedHabits: List<MatrixHabitData> =
            snapshot.matrixHabits.filter { !it.todayDone } + snapshot.matrixHabits.filter { it.todayDone }
        for (habit in orderedHabits) {
            if (result.size >= 3) break
            result += TodayQuickRow(
                title = habit.name,
                subtitle = habit.meta,
                actionText = if (habit.todayDone) "✓" else "打卡",
                dotDrawableRes = R.drawable.widget_dot_habit,
                rowBgRes = if (habit.todayDone) R.drawable.widget_row_done_bg else R.drawable.widget_row_bg,
                actionBgRes = if (habit.todayDone) R.drawable.widget_pill_habit_primary else R.drawable.widget_pill_surface,
                actionTextColorRes = if (habit.todayDone) R.color.widget_on_accent else R.color.widget_text_primary,
                action = TodayQuickAction.ToggleHabit(habit.habitId),
            )
        }

        return result.take(3)
    }

    private fun countTotalDailyItems(snapshot: HabitsDataSnapshot): Int {
        var total = snapshot.matrixHabits.size
        if (snapshot.waterWidget != null) total += 1
        total += snapshot.medWidget?.slots?.size ?: 0
        return total
    }

    private fun countDoneDailyItems(snapshot: HabitsDataSnapshot): Int {
        var done = snapshot.matrixHabits.count { it.todayDone }
        snapshot.waterWidget?.let { if (it.targetMl > 0 && it.todayMl >= it.targetMl) done += 1 }
        done += snapshot.medWidget?.slots?.count { it.done } ?: 0
        return done
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun waterActionPendingIntent(context: Context, ml: Int, requestCode: Int): PendingIntent {
        val intent = Intent(context, LoopLogWaterWidgetProvider::class.java).apply {
            action = LoopLogWidgetActions.ACTION_ADD_WATER
            putExtra(LoopLogWidgetActions.EXTRA_WATER_ML, ml)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun medActionPendingIntent(context: Context, slotId: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, LoopLogMedWidgetProvider::class.java).apply {
            action = LoopLogWidgetActions.ACTION_TOGGLE_MED_SLOT
            putExtra(LoopLogWidgetActions.EXTRA_MED_SLOT_ID, slotId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun habitActionPendingIntent(context: Context, habitId: Long, requestCode: Int): PendingIntent {
        val intent = Intent(context, LoopLogTodayWidgetProvider::class.java).apply {
            action = LoopLogWidgetActions.ACTION_TOGGLE_HABIT
            putExtra(LoopLogWidgetActions.EXTRA_HABIT_ID, habitId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun RemoteViews.setDynamicTextColor(
        context: Context,
        viewId: Int,
        @ColorRes colorRes: Int,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setColorStateList(viewId, "setTextColor", colorRes)
        } else {
            setTextColor(viewId, ContextCompat.getColor(context, colorRes))
        }
    }

    private fun MedSceneTag.toShortZhLabel(): String = when (this) {
        MedSceneTag.BEFORE_MEAL -> "饭前"
        MedSceneTag.AFTER_MEAL -> "饭后"
        MedSceneTag.WITH_MEAL -> "随餐"
        MedSceneTag.BEDTIME -> "睡前"
    }

    private fun formatWidgetMonthWeekday(date: LocalDate): String {
        val week = when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "周一"
            DayOfWeek.TUESDAY -> "周二"
            DayOfWeek.WEDNESDAY -> "周三"
            DayOfWeek.THURSDAY -> "周四"
            DayOfWeek.FRIDAY -> "周五"
            DayOfWeek.SATURDAY -> "周六"
            DayOfWeek.SUNDAY -> "周日"
        }
        return "${date.monthValue}月 · $week"
    }
}
