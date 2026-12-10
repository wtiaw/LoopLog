package com.wtiaw.looplog.workoutcore.workout

import java.util.Locale
import kotlin.math.floor

object WorkoutLogic {
    private const val HOUR_MS = 3_600_000L
    private const val RECENT_HOURS = 24
    private const val READY_HOURS = 48
    private const val DEFAULT_PLATE_STEP_KG = 2.5
    private const val ESTIMATE_HISTORY_LIMIT = 8

    /** Returns the previous completed work for this exercise, skipping empty attempts. */
    fun prefillFromLastSession(exerciseId: String, completedSessions: Iterable<WorkoutSession>): List<PreviousSet> {
        var lastFinishedAt: Long? = null
        var lastSets: List<WorkoutSet> = emptyList()
        for (session in completedSessions) {
            val finishedAt = session.finishedAtEpochMs ?: continue
            if (lastFinishedAt != null && finishedAt <= lastFinishedAt) continue
            val sets = completedSets(session, exerciseId)
            if (sets.isEmpty()) continue
            lastFinishedAt = finishedAt
            lastSets = sets
        }
        return lastSets.map { PreviousSet(it.setIndex, it.weightKg, it.reps, it.durationSec, it.distanceMeters) }
    }

    fun calculateSessionVolumeKg(session: WorkoutSession): Double =
        session.exercises.asSequence()
            .flatMap { it.sets.asSequence() }
            .filter(WorkoutSet::completed)
            .sumOf { setVolumeKg(it.weightKg, it.reps) }

    fun effectivePrescribedSets(item: TemplateExercise): List<PrescribedSet> =
        item.customSets.ifEmpty {
            List(item.targetSets.coerceAtLeast(1)) {
                PrescribedSet(item.targetWeightKg.coerceAtLeast(0.0), item.targetReps.coerceAtLeast(1))
            }
        }

    fun calculateExercisePrescribedVolumeKg(item: TemplateExercise): Double =
        effectivePrescribedSets(item).sumOf { setVolumeKg(it.weightKg, it.reps) }

    fun calculateTemplatePrescribedVolumeKg(template: WorkoutTemplate): Double =
        template.exercises.sumOf(::calculateExercisePrescribedVolumeKg)

    fun estimateOneRmKg(weightKg: Double, reps: Int): Double {
        if (!weightKg.isFinite() || weightKg <= 0.0 || reps <= 0) return 0.0
        return if (reps == 1) weightKg else weightKg * (1.0 + reps / 30.0)
    }

    fun roundToPlateIncrement(weightKg: Double, stepKg: Double = DEFAULT_PLATE_STEP_KG): Double {
        if (!weightKg.isFinite() || weightKg <= 0.0) return 0.0
        val step = plateStep(stepKg)
        val rounded = floor(weightKg / step + 0.5) * step
        return rounded.takeIf(Double::isFinite) ?: weightKg
    }

    fun computeNextPrescription(
        item: TemplateExercise,
        completedSessions: Iterable<WorkoutSession>,
    ): ProgressionRecommendation {
        if (item.progressionScheme == ProgressionScheme.CUSTOM &&
            (item.customSets.isNotEmpty() || item.targetWeightKg > 0.0)
        ) {
            return ProgressionRecommendation(effectivePrescribedSets(item), "按模板处方执行")
        }

        val history = completedSessions.asSequence()
            .filter { it.finishedAtEpochMs != null }
            .sortedByDescending(WorkoutSession::finishedAtEpochMs)
            .map { completedSets(it, item.exerciseId) }
            .filter(List<WorkoutSet>::isNotEmpty)
        val targetReps = item.targetReps.coerceAtLeast(1)
        val setCount = item.targetSets.coerceAtLeast(1)
        val step = plateStep(item.progressionStepKg)

        return when (item.progressionScheme) {
            ProgressionScheme.CUSTOM -> {
                val lastSets = history.firstOrNull()
                    ?: return ProgressionRecommendation(effectivePrescribedSets(item), "自由记录重量与次数")
                val sets = List(setCount) { index ->
                    val previous = lastSets[index.coerceAtMost(lastSets.lastIndex)]
                    PrescribedSet(previous.weightKg, previous.reps)
                }
                ProgressionRecommendation(sets, "沿用上次完成记录")
            }

            ProgressionScheme.LINEAR -> {
                val recent = history.take(2).toList()
                if (recent.isEmpty()) {
                    return ProgressionRecommendation(effectivePrescribedSets(item), "首次线性计划 · 达标后下次 +${formatKg(step)}kg")
                }
                val lastWeight = heaviestWeight(recent.first())
                when {
                    meetsTarget(recent.first(), setCount, targetReps) -> {
                        val nextWeight = increasedWeight(lastWeight, step)
                        ProgressionRecommendation(
                            List(setCount) { PrescribedSet(nextWeight, targetReps) },
                            "线性递增 +${formatKg(step)}kg（上次全组达标）",
                        )
                    }
                    recent.size == 2 && !meetsTarget(recent.last(), setCount, targetReps) -> {
                        val deloadWeight = roundToPlateIncrement(lastWeight * 0.90, step)
                        ProgressionRecommendation(
                            List(setCount) { PrescribedSet(deloadWeight, targetReps) },
                            "连续2次未达标 · 建议减载 -10% 恢复",
                            isDeload = true,
                        )
                    }
                    else -> ProgressionRecommendation(
                        List(setCount) { PrescribedSet(lastWeight, targetReps) },
                        "保持 ${formatKg(lastWeight)}kg · 冲击全组 ${targetReps} 次",
                    )
                }
            }

            ProgressionScheme.DOUBLE -> {
                val defaultRepMax = targetReps + minOf(4, Int.MAX_VALUE - targetReps)
                val repMax = (item.targetRepMax ?: defaultRepMax).coerceAtLeast(targetReps)
                val lastSets = history.firstOrNull() ?: return ProgressionRecommendation(
                    effectivePrescribedSets(item), "双重渐进 ${targetReps}–${repMax}次 · 满上限后加重",
                )
                val lastWeight = heaviestWeight(lastSets)
                if (meetsTarget(lastSets, setCount, repMax)) {
                    val nextWeight = increasedWeight(lastWeight, step)
                    return ProgressionRecommendation(
                        List(setCount) { PrescribedSet(nextWeight, targetReps) },
                        "双重渐进 · 已达${repMax}次上限，加重 +${formatKg(step)}kg 回落${targetReps}次",
                    )
                }
                val sets = List(setCount) { index ->
                    val lastReps = lastSets.getOrNull(index)?.reps ?: targetReps
                    val reps = (minOf(lastReps, repMax - 1) + 1).coerceAtLeast(targetReps)
                    PrescribedSet(lastWeight, reps)
                }
                ProgressionRecommendation(sets, "双重渐进 · 保持 ${formatKg(lastWeight)}kg 冲击 ${targetReps}–${repMax} 次")
            }

            ProgressionScheme.PERCENT_1RM -> {
                val pct = (item.targetPercent1Rm?.takeUnless(Double::isNaN) ?: 0.80).coerceIn(0.40, 1.0)
                val percent = (pct * 100).toInt()
                val maxE1Rm = history.take(ESTIMATE_HISTORY_LIMIT).flatten()
                    .map { estimateOneRmKg(it.weightKg, it.reps) }
                    .filter(Double::isFinite)
                    .maxOrNull() ?: 0.0
                if (maxE1Rm <= 0.0) {
                    return ProgressionRecommendation(effectivePrescribedSets(item), "按 $percent% 1RM 计划（首次将自动估算 e1RM）")
                }
                val nextWeight = roundToPlateIncrement(maxE1Rm * pct, step)
                ProgressionRecommendation(
                    List(setCount) { PrescribedSet(nextWeight, targetReps) },
                    "按 $percent% e1RM(${formatKg(maxE1Rm)}kg) 推荐",
                    estimated1RmKg = maxE1Rm,
                )
            }
        }
    }

    fun formatPrescribedSummary(item: TemplateExercise): String {
        if (item.customSets.isNotEmpty()) return "自定义${item.customSets.size}组 · 休${item.restSec}s"
        val reps = item.targetReps.coerceAtLeast(1)
        val repRange = item.targetRepMax?.takeIf { it > reps }?.let { "$reps–$it" } ?: reps.toString()
        val work = if (item.targetWeightKg.isFinite() && item.targetWeightKg > 0.0) {
            "${formatKg(item.targetWeightKg)}kg×$repRange"
        } else {
            "${repRange}次"
        }
        return "$work · ${item.targetSets.coerceAtLeast(1)}组 · 休${item.restSec}s"
    }

    private fun completedSets(session: WorkoutSession, exerciseId: String): List<WorkoutSet> =
        session.exercises.asSequence()
            .filter { it.exerciseId == exerciseId }
            .sortedBy(SessionExercise::sortOrder)
            .flatMap { exercise -> exercise.sets.filter(WorkoutSet::completed).sortedBy(WorkoutSet::setIndex) }
            .toList()

    private fun setVolumeKg(weightKg: Double, reps: Int): Double {
        if (weightKg <= 0.0 || reps <= 0) return 0.0
        return (weightKg * reps).takeIf(Double::isFinite) ?: 0.0
    }

    private fun plateStep(stepKg: Double): Double =
        stepKg.takeIf { it.isFinite() && it > 0.0 } ?: DEFAULT_PLATE_STEP_KG

    private fun heaviestWeight(sets: List<WorkoutSet>): Double =
        sets.maxOf { if (it.weightKg.isFinite()) it.weightKg.coerceAtLeast(0.0) else 0.0 }

    private fun meetsTarget(sets: List<WorkoutSet>, setCount: Int, reps: Int): Boolean =
        sets.size >= setCount && sets.all { it.reps >= reps }

    private fun increasedWeight(lastWeight: Double, step: Double): Double {
        val nextWeight = roundToPlateIncrement(lastWeight + step, step)
        return if (nextWeight > lastWeight) nextWeight else Math.nextUp(lastWeight).takeIf(Double::isFinite) ?: lastWeight
    }

    private fun formatKg(kg: Double): String =
        String.format(Locale.ROOT, "%.2f", kg).trimEnd('0').trimEnd('.')

    fun recommendNextTemplate(
        rotationTemplateIds: List<String>,
        completedSessions: Iterable<WorkoutSession>,
    ): String? {
        val rotation = rotationTemplateIds.distinct()
        if (rotation.isEmpty()) return null
        val last = completedSessions.asSequence()
            .filter { it.finishedAtEpochMs != null && it.templateId in rotation }
            .maxByOrNull { it.finishedAtEpochMs!! }
        return rotation[(rotation.indexOf(last?.templateId) + 1) % rotation.size]
    }

    /** Estimates recovery from the last completed set's session finish, with 24-hour and 48-hour thresholds. */
    fun estimateMuscleRecovery(
        completedSessions: Iterable<WorkoutSession>,
        nowEpochMs: Long,
    ): Map<MuscleGroup, MuscleRecoveryStatus> {
        val lastTrained = mutableMapOf<MuscleGroup, Long>()
        for (session in completedSessions) {
            val finishedAt = session.finishedAtEpochMs ?: continue
            if (finishedAt > nowEpochMs) continue
            for (exercise in session.exercises) {
                if (exercise.sets.none(WorkoutSet::completed)) continue
                val group = exercise.muscleGroup ?: BuiltInExerciseSeeds.byId[exercise.exerciseId]?.muscleGroup ?: continue
                lastTrained[group] = maxOf(lastTrained[group] ?: finishedAt, finishedAt)
            }
        }
        return MuscleGroup.entries.associateWith { group ->
            val trainedAt = lastTrained[group] ?: return@associateWith MuscleRecoveryStatus.READY
            // An overflow here implies a gap longer than either recovery threshold.
            val elapsed = nowEpochMs - trainedAt
            when {
                elapsed < 0 || elapsed >= READY_HOURS * HOUR_MS -> MuscleRecoveryStatus.READY
                elapsed >= RECENT_HOURS * HOUR_MS -> MuscleRecoveryStatus.RECOVERING
                else -> MuscleRecoveryStatus.RECENT
            }
        }
    }

    fun formatRestDuration(restSec: Int): String = "休 ${restSec}s"
}
