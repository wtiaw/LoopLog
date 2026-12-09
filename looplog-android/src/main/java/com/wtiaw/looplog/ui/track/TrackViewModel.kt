package com.wtiaw.looplog.ui.track

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wtiaw.looplog.data.PreferencesRepository
import com.wtiaw.looplog.data.TrackRepository
import com.wtiaw.looplog.workoutcore.body.BodyMetricSource
import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType
import com.wtiaw.looplog.workoutcore.bridge.TrackDaySummary
import com.wtiaw.looplog.workoutcore.bridge.TrackMonthSummary
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class TrackViewModel(
    private val trackRepository: TrackRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val selectedDate = MutableStateFlow(LocalDate.now())

    private val monthSummaryFlow = combine(
        selectedMonth,
        preferencesRepository.settingsFlow,
    ) { month, settings ->
        month to settings.modules
    }.flatMapLatest { (month, modules) ->
        trackRepository.observeTrackMonth(month, modules)
    }

    val uiState: StateFlow<TrackScreenUiState> = combine(
        monthSummaryFlow,
        preferencesRepository.settingsFlow,
        selectedDate,
    ) { summary, settings, pickedDate ->
        mapToUiState(
            summary = summary,
            trainEnabled = settings.modules.trainEnabled,
            bodyEnabled = settings.modules.bodyEnabled,
            selectedDate = pickedDate,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrackScreenUiState(
            month = YearMonth.now(),
            selectedDate = LocalDate.now(),
        ),
    )

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun previousMonth() {
        val target = selectedMonth.value.minusMonths(1)
        selectedMonth.value = target
        selectedDate.value = target.atDay(1)
    }

    fun nextMonth() {
        val currentMonth = YearMonth.now()
        val next = selectedMonth.value.plusMonths(1)
        if (!next.isAfter(currentMonth)) {
            selectedMonth.value = next
            selectedDate.value = if (next == currentMonth) LocalDate.now() else next.atDay(1)
        }
    }

    private fun mapToUiState(
        summary: TrackMonthSummary,
        trainEnabled: Boolean,
        bodyEnabled: Boolean,
        selectedDate: LocalDate,
    ): TrackScreenUiState {
        val today = LocalDate.now()
        val clampedSelected = if (YearMonth.from(selectedDate) == summary.month) {
            selectedDate
        } else if (summary.month == YearMonth.from(today)) {
            today
        } else {
            summary.month.atDay(1)
        }

        val dayCells = summary.days.map { day -> day.toCellUi(today) }

        return TrackScreenUiState(
            month = summary.month,
            monthHabitRatePct = summary.habitCompletionRate?.times(100.0)?.roundToInt(),
            monthWorkoutCount = if (trainEnabled) summary.workoutCount else null,
            monthBodyCount = if (bodyEnabled) summary.bodyMetricCount else null,
            trainEnabled = trainEnabled,
            bodyEnabled = bodyEnabled,
            days = dayCells,
            selectedDate = clampedSelected,
        )
    }

    private fun TrackDaySummary.toCellUi(today: LocalDate): TrackDayCellUi {
        val isFuture = date.isAfter(today)
        val completedHabits = habits.filter { it.completed }
        val items = buildList {
            for (h in completedHabits) {
                val accent = when (h.presetType) {
                    HabitPresetType.HYDRATION -> TrackAccentRole.WATER
                    HabitPresetType.WORKOUT_LINK -> TrackAccentRole.TRAIN
                    else -> TrackAccentRole.HABIT
                }
                add(
                    TrackSnapshotItemUi(
                        id = "habit_${h.habitId}_${date}",
                        title = h.name,
                        subtitle = h.detail,
                        detailText = h.detail?.let { "${h.name}：$it" } ?: "${h.name} · 已完成",
                        accentRole = accent,
                    ),
                )
            }
            for (w in workouts) {
                val volText = if (w.totalVolumeKg >= 1000.0) {
                    val t = (w.totalVolumeKg / 100.0).roundToInt()
                    "${t / 10}.${t % 10} t"
                } else {
                    "${w.totalVolumeKg.roundToInt()} kg"
                }
                add(
                    TrackSnapshotItemUi(
                        id = "workout_${w.sessionId}",
                        title = w.title,
                        subtitle = "容量 $volText",
                        detailText = "${w.title}（${w.splitShort}）· 总容量 $volText",
                        accentRole = TrackAccentRole.TRAIN,
                    ),
                )
            }
            for (m in bodyMetrics) {
                val weightStr = "${formatTrackWeightTag(m.weightKg)} kg"
                val fatStr = m.bodyFatPct?.let { " · 体脂 ${formatTrackWeightTag(it)}%" }.orEmpty()
                val src = when (m.source) {
                    BodyMetricSource.MANUAL -> "手动"
                    BodyMetricSource.BLE_SCALE -> "蓝牙秤"
                    BodyMetricSource.HEALTH_CONNECT -> "Health Connect"
                    BodyMetricSource.HUAWEI_EXPORT -> "华为导入"
                    BodyMetricSource.XIAOMI_EXPORT -> "小米导入"
                    BodyMetricSource.OPPO_EXPORT -> "OPPO导入"
                }
                add(
                    TrackSnapshotItemUi(
                        id = "body_${m.id}",
                        title = "体测 $weightStr",
                        subtitle = "$src$fatStr",
                        detailText = "体重 $weightStr$fatStr · 来源：$src",
                        accentRole = TrackAccentRole.BODY,
                    ),
                )
            }
        }

        return TrackDayCellUi(
            date = date,
            dayOfMonth = date.dayOfMonth,
            isFuture = isFuture,
            habitRatio = if (isFuture) null else habitCompletionRate,
            workoutSplitShort = workouts.firstOrNull()?.splitShort,
            latestWeightKg = latestWeightKg,
            hasHabit = completedHabits.isNotEmpty(),
            hasWorkout = workouts.isNotEmpty(),
            hasBody = bodyMetrics.isNotEmpty(),
            snapshotItems = items,
        )
    }

    class Factory(
        private val trackRepository: TrackRepository,
        private val preferencesRepository: PreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TrackViewModel(trackRepository, preferencesRepository) as T
    }
}
