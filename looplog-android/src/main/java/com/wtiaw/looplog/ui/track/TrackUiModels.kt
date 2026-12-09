package com.wtiaw.looplog.ui.track

import androidx.compose.runtime.Immutable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToLong

enum class TrackFilterMode {
    ALL,
    HABIT,
    TRAIN,
    BODY,
}

enum class TrackAccentRole {
    HABIT,
    WATER,
    TRAIN,
    BODY,
}

@Immutable
data class TrackSnapshotItemUi(
    val id: String,
    val title: String,
    val subtitle: String?,
    val detailText: String,
    val accentRole: TrackAccentRole,
)

@Immutable
data class TrackDayCellUi(
    val date: LocalDate,
    val dayOfMonth: Int,
    val isFuture: Boolean,
    val habitRatio: Double?,
    val workoutSplitShort: String?,
    val latestWeightKg: Double?,
    val hasHabit: Boolean,
    val hasWorkout: Boolean,
    val hasBody: Boolean,
    val snapshotItems: List<TrackSnapshotItemUi>,
)

@Immutable
data class TrackScreenUiState(
    val month: YearMonth,
    val monthHabitRatePct: Int? = null,
    val monthWorkoutCount: Int? = null,
    val monthBodyCount: Int? = null,
    val trainEnabled: Boolean = true,
    val bodyEnabled: Boolean = true,
    val days: List<TrackDayCellUi> = emptyList(),
    val selectedDate: LocalDate = LocalDate.now(),
)

@Immutable
data class TrackScreenCallbacks(
    val onSelectDate: (LocalDate) -> Unit = {},
    val onPreviousMonth: () -> Unit = {},
    val onNextMonth: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

internal fun formatTrackSnapshotTitle(date: LocalDate): String {
    val weekday = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }
    return "${date.monthValue} 月 ${date.dayOfMonth} 日 · $weekday"
}

internal fun formatTrackWeightTag(weightKg: Double): String {
    if (!weightKg.isFinite()) return "--"
    val tenths = (weightKg * 10.0).roundToLong()
    val absTenths = abs(tenths)
    val whole = absTenths / 10L
    val frac = absTenths % 10L
    val sign = if (tenths < 0L) "-" else ""
    return "$sign$whole.$frac"
}
