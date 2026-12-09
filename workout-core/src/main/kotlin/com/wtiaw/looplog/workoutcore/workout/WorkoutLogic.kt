package com.wtiaw.looplog.workoutcore.workout

object WorkoutLogic {
    private const val HOUR_MS = 3_600_000L
    private const val RECENT_HOURS = 24
    private const val READY_HOURS = 48

    /** Returns the previous completed work for this exercise, skipping empty attempts. */
    fun prefillFromLastSession(exerciseId: String, completedSessions: Iterable<WorkoutSession>): List<PreviousSet> {
        var lastFinishedAt: Long? = null
        var lastSets: List<WorkoutSet> = emptyList()
        for (session in completedSessions) {
            val finishedAt = session.finishedAtEpochMs ?: continue
            if (lastFinishedAt != null && finishedAt <= lastFinishedAt) continue
            val sets = session.exercises.asSequence()
                .filter { it.exerciseId == exerciseId }
                .sortedBy(SessionExercise::sortOrder)
                .flatMap { exercise -> exercise.sets.filter(WorkoutSet::completed).sortedBy(WorkoutSet::setIndex) }
                .toList()
            if (sets.isEmpty()) continue
            lastFinishedAt = finishedAt
            lastSets = sets
        }
        return lastSets.map { PreviousSet(it.setIndex, it.weightKg, it.reps, it.durationSec, it.distanceMeters) }
    }

    fun calculateSessionVolumeKg(session: WorkoutSession): Double =
        session.exercises.asSequence()
            .flatMap { it.sets.asSequence() }
            .filter { it.completed && it.weightKg.isFinite() && it.weightKg > 0.0 && it.reps > 0 }
            .sumOf { it.weightKg * it.reps }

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
