package com.wtiaw.looplog.data

import android.content.Context
import androidx.room.withTransaction
import com.wtiaw.looplog.data.ext.HabitDailySyncEntity
import com.wtiaw.looplog.data.ext.LoopLogExtDatabase
import com.wtiaw.looplog.data.ext.SessionExerciseEntity
import com.wtiaw.looplog.data.ext.SessionWithExercises
import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType
import com.wtiaw.looplog.workoutcore.bridge.HabitWorkoutBridge
import com.wtiaw.looplog.workoutcore.bridge.HabitWorkoutLinkRule
import com.wtiaw.looplog.workoutcore.workout.BuiltInExerciseSeeds
import com.wtiaw.looplog.workoutcore.workout.BuiltInPlanSeeds
import com.wtiaw.looplog.workoutcore.workout.BuiltInPlanBundle
import com.wtiaw.looplog.workoutcore.workout.BuiltInTemplateSeeds
import com.wtiaw.looplog.workoutcore.workout.Exercise
import com.wtiaw.looplog.workoutcore.workout.ExerciseRecordType
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup
import com.wtiaw.looplog.workoutcore.workout.MuscleRecoveryStatus
import com.wtiaw.looplog.workoutcore.workout.PrescribedSet
import com.wtiaw.looplog.workoutcore.workout.ProgressionRecommendation
import com.wtiaw.looplog.workoutcore.workout.TemplateExercise
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic
import com.wtiaw.looplog.workoutcore.workout.WorkoutPlan
import com.wtiaw.looplog.workoutcore.workout.WorkoutPlanLogic
import com.wtiaw.looplog.workoutcore.workout.WorkoutSession
import com.wtiaw.looplog.workoutcore.workout.WorkoutSessionStatus
import com.wtiaw.looplog.workoutcore.workout.WorkoutSet
import com.wtiaw.looplog.workoutcore.workout.WorkoutTemplate
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

data class WorkoutSessionStats(val totalVolumeKg: Double, val completedSetCount: Int)

data class WorkoutHubSnapshot(
    val exercises: List<Exercise>,
    val templates: List<WorkoutTemplate>,
    val recommendedTemplateId: String?,
    val recentCompletedSessions: List<WorkoutSession>,
    val recentSessionStats: Map<String, WorkoutSessionStats>,
    val weeklyWorkoutCount: Int,
    val weeklyTotalVolumeKg: Double,
    val muscleRecovery: Map<MuscleGroup, MuscleRecoveryStatus>,
    val activeSession: WorkoutSession?,
    val templateRecommendations: Map<String, Map<String, ProgressionRecommendation>> = emptyMap(),
    val completedTemplatesByDate: Map<String, Set<String?>> = emptyMap(),
)

data class FinishSessionResult(
    val session: WorkoutSession,
    val totalVolumeKg: Double,
    val completedSetCount: Int,
    val autoCheckedHabitIds: Set<Long>,
    val savedTemplateId: String?,
)

class WorkoutRepository internal constructor(
    private val db: LoopLogExtDatabase,
    private val habits: HabitSystemRepository,
    private val clock: Clock,
) {
    private val dao = db.trainingAndBody()

    /** Seed only the built-in reference exercise catalog; keep user templates and history empty on fresh install. */
    suspend fun ensureWorkoutSeedsIfEmpty() = db.withTransaction {
        if (dao.countExercises() != 0) return@withTransaction
        dao.upsertExercises(BuiltInExerciseSeeds.exercises.map(Exercise::toEntity))
    }

    /** Imports starter templates while preserving any previously imported or edited copies. */
    suspend fun importBuiltInTemplates(): Int = db.withTransaction {
        if (dao.countExercises() == 0) {
            dao.upsertExercises(BuiltInExerciseSeeds.exercises.map(Exercise::toEntity))
        }
        var added = 0
        for (template in BuiltInTemplateSeeds.templates) {
            if (dao.findTemplate(template.id) == null) {
                saveTemplate(template)
                added++
            }
        }
        added
    }

    suspend fun activateBuiltInPlan(
        planId: String,
        today: LocalDate,
        preferences: PreferencesRepository,
    ): WorkoutPlan {
        val bundle = requireNotNull(BuiltInPlanSeeds.bundles.firstOrNull { it.plan.id == planId }) {
            "Unknown workout plan $planId"
        }
        db.withTransaction {
            val missingExercises = BuiltInExerciseSeeds.exercises
                .filter { dao.findExercise(it.id) == null }
                .map(Exercise::toEntity)
            if (missingExercises.isNotEmpty()) dao.upsertExercises(missingExercises)
            for (template in bundle.templates) {
                val previousUse = dao.findTemplate(template.id)?.template?.lastUsedAtMs
                saveTemplate(template.copy(lastUsedAtEpochMs = previousUse))
            }
        }
        val active = bundle.plan.copy(startDateIso = today.toString())
        preferences.setActiveWorkoutPlan(active)
        return active
    }

    suspend fun saveGuidedPlan(bundle: BuiltInPlanBundle, preferences: PreferencesRepository) {
        db.withTransaction {
            val missing = BuiltInExerciseSeeds.exercises.filter { dao.findExercise(it.id) == null }
            if (missing.isNotEmpty()) dao.upsertExercises(missing.map(Exercise::toEntity))
            // Reusing a plan must preserve edited templates, history and recorded weights.
            for (template in bundle.templates) {
                if (dao.findTemplate(template.id) == null) saveTemplate(template)
            }
        }
        preferences.setActiveWorkoutPlan(bundle.plan)
    }

    suspend fun saveCustomPlan(plan: WorkoutPlan, preferences: PreferencesRepository) {
        preferences.setActiveWorkoutPlan(plan)
    }

    suspend fun postponeTodaySchedule(today: LocalDate, preferences: PreferencesRepository): WorkoutPlan? =
        preferences.updateActiveWorkoutPlan { WorkoutPlanLogic.postponeDate(it, today.toString()) }

    suspend fun undoPostponeTodaySchedule(today: LocalDate, preferences: PreferencesRepository): WorkoutPlan? =
        preferences.updateActiveWorkoutPlan { WorkoutPlanLogic.undoPostponeDate(it, today.toString()) }

    fun observeWorkoutHubSnapshot(): Flow<WorkoutHubSnapshot> {
        val completed = dao.observeCompletedSessions().map { rows -> rows.map(SessionWithExercises::toDomain) }
            .distinctUntilChanged()
        val templates = dao.observeAllTemplates().map { rows -> rows.map { it.toDomain() } }.distinctUntilChanged()
        val plansAndHistory = combine(templates, completed) { plans, sessions ->
            val recommendations = plans.associate { plan ->
                plan.id to plan.exercises.associate { item ->
                    item.exerciseId to WorkoutLogic.computeNextPrescription(item, sessions)
                }
            }
            Triple(plans, sessions, recommendations)
        }
        return combine(
            dao.observeAllExercises(),
            plansAndHistory,
            minuteClock(),
            dao.observeInProgressSession(),
            db.workoutLinks().observeAll(),
        ) { exerciseRows, (templates, completed, recommendations), now, active, links ->
            val templateIds = templates.map(WorkoutTemplate::id)
            val rotation = links.sortedBy { it.habitId }.firstNotNullOfOrNull { link ->
                link.rotationTemplateIdsCsv.split(',').map(String::trim)
                    .filter { it in templateIds }.takeIf(List<String>::isNotEmpty)
            } ?: templateIds
            val weekStart = Instant.ofEpochMilli(now).atZone(clock.zone).toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .atStartOfDay(clock.zone).toInstant().toEpochMilli()
            val weekly = completed.filter { checkNotNull(it.finishedAtEpochMs) in weekStart..now }
            val recent = completed.take(10)
            // Progress-based cycles require the full history, not just the ten latest previews.
            val completedByDate = mutableMapOf<String, MutableSet<String?>>()
            for (session in completed) {
                val day = Instant.ofEpochMilli(checkNotNull(session.finishedAtEpochMs))
                    .atZone(clock.zone).toLocalDate().toString()
                completedByDate.getOrPut(day) { mutableSetOf() }.add(session.templateId)
            }
            WorkoutHubSnapshot(
                exercises = exerciseRows.map { it.toDomain() },
                templates = templates,
                recommendedTemplateId = WorkoutLogic.recommendNextTemplate(rotation, completed),
                recentCompletedSessions = recent,
                recentSessionStats = recent.associate { it.id to WorkoutSessionStats(volume(it), it.completedSetCount()) },
                weeklyWorkoutCount = weekly.size,
                weeklyTotalVolumeKg = weekly.sumOf(::volume),
                muscleRecovery = WorkoutLogic.estimateMuscleRecovery(completed, now),
                activeSession = active?.toDomain(),
                templateRecommendations = recommendations,
                completedTemplatesByDate = completedByDate,
            )
        }.distinctUntilChanged()
    }

    suspend fun startSessionFromTemplate(templateId: String, requireNew: Boolean = false): String = db.withTransaction {
        dao.findInProgressSession()?.let {
            check(!requireNew) { "已有训练进行中" }
            return@withTransaction it.session.id
        }
        val template = requireNotNull(dao.findTemplate(templateId)) { "Unknown template $templateId" }.toDomain()
        val session = WorkoutSession(newId(), template.name, clock.millis(), template.id, template.splitShort)
        dao.upsertSession(session.toEntity(0.0))
        val history = completedSessionDetails()
        for (item in template.exercises) {
            val recommendation = WorkoutLogic.computeNextPrescription(item, history)
            insertSessionExercise(session.id, item.exerciseId, item.sortOrder, history, recommendation.sets)
        }
        session.id
    }

    suspend fun startFreeSession(title: String = "自由训练"): String = db.withTransaction {
        dao.findInProgressSession()?.session?.id ?: WorkoutSession(
            newId(), title.trim().ifEmpty { "自由训练" }, clock.millis(),
        ).let { session ->
            dao.upsertSession(session.toEntity(0.0))
            session.id
        }
    }

    fun observeSession(sessionId: String): Flow<WorkoutSession?> =
        dao.observeSession(sessionId).map { it?.toDomain() }.distinctUntilChanged()

    suspend fun addExerciseToSession(sessionId: String, exerciseId: String) = db.withTransaction {
        val session = requireNotNull(dao.findSession(sessionId)?.takeIf { it.session.finishedAtMs == null }) {
            "Unknown or completed session $sessionId"
        }
        val nextOrder = (session.exercises.maxOfOrNull { it.exercise.sortOrder } ?: -1) + 1
        insertSessionExercise(sessionId, exerciseId, nextOrder, completedSessionDetails())
    }

    suspend fun replaceExerciseInSession(sessionExerciseId: String, newExerciseId: String): Unit = db.withTransaction {
        val row = requireNotNull(dao.findSessionExercise(sessionExerciseId)) {
            "Unknown session exercise $sessionExerciseId"
        }
        requireActiveSession(row.exercise.sessionId)
        val newExercise = requireNotNull(dao.findExercise(newExerciseId)) {
            "Unknown exercise $newExerciseId"
        }
        if (row.exercise.exerciseId == newExercise.id) return@withTransaction
        dao.upsertSessionExercise(
            row.exercise.copy(
                exerciseId = newExercise.id,
                muscleGroup = newExercise.muscleGroup,
            ),
        )
        val prefill = WorkoutLogic.prefillFromLastSession(newExercise.id, completedSessionDetails())
        val existingSets = row.sets.sortedBy { it.setIndex }
        if (existingSets.isEmpty()) {
            val prior = prefill.firstOrNull()
            dao.upsertSet(
                WorkoutSet(
                    id = newId(),
                    setIndex = 0,
                    weightKg = prior?.weightKg ?: 0.0,
                    reps = prior?.reps ?: 0,
                    completed = false,
                    durationSec = prior?.durationSec,
                    distanceMeters = prior?.distanceMeters,
                ).toEntity(row.exercise.id),
            )
        } else {
            for ((index, set) in existingSets.withIndex()) {
                if (set.completed) continue
                val prior = prefill.getOrNull(index)
                dao.upsertSet(
                    set.copy(
                        weightKg = prior?.weightKg ?: set.weightKg,
                        reps = prior?.reps ?: set.reps,
                        completed = false,
                        durationSec = prior?.durationSec ?: set.durationSec,
                        distanceMeters = prior?.distanceMeters ?: set.distanceMeters,
                    ),
                )
            }
        }
    }

    suspend fun addSet(sessionExerciseId: String) = db.withTransaction {
        val row = requireNotNull(dao.findSessionExercise(sessionExerciseId)) { "Unknown session exercise $sessionExerciseId" }
        requireActiveSession(row.exercise.sessionId)
        val previous = row.sets.maxByOrNull { it.setIndex }
        val set = previous?.copy(id = newId(), setIndex = previous.setIndex + 1, completed = false)
            ?: WorkoutSet(newId(), 0).toEntity(sessionExerciseId)
        dao.upsertSet(set)
    }

    suspend fun updateSet(setId: String, weightKg: Double, reps: Int, completed: Boolean) = db.withTransaction {
        require(weightKg.isFinite() && weightKg >= 0 && reps >= 0)
        val set = requireNotNull(dao.findSet(setId)) { "Unknown set $setId" }
        val exercise = checkNotNull(dao.findSessionExercise(set.sessionExerciseId))
        requireActiveSession(exercise.exercise.sessionId)
        dao.upsertSet(set.copy(weightKg = weightKg, reps = reps, completed = completed))
    }

    suspend fun finishSession(sessionId: String, saveAsTemplateName: String? = null): FinishSessionResult =
        habits.withHabitWriteRecovery {
            db.withTransaction {
                val stored = requireNotNull(dao.findSession(sessionId)) { "Unknown session $sessionId" }.toDomain()
                if (stored.status == WorkoutSessionStatus.COMPLETED) {
                    return@withTransaction FinishSessionResult(stored, volume(stored), stored.completedSetCount(), emptySet(), null)
                }
                val finishedAt = maxOf(clock.millis(), stored.startedAtEpochMs)
                val session = stored.copy(finishedAtEpochMs = finishedAt)
                val totalVolumeKg = volume(session)
                dao.upsertSession(session.toEntity(totalVolumeKg))
                session.templateId?.let { dao.updateLastUsedAt(it, finishedAt) }
                val savedTemplateId = saveAsTemplateName?.trim()?.takeIf(String::isNotEmpty)?.let { name ->
                    saveSessionAsTemplate(session, name)
                }
                val habitIds = queueHabitCheckIns(session, LocalDate.now(clock))
                FinishSessionResult(session, totalVolumeKg, session.completedSetCount(), habitIds, savedTemplateId)
            }
        }

    suspend fun discardSession(sessionId: String) = db.withTransaction {
        val session = dao.findSessionRow(sessionId) ?: return@withTransaction
        if (session.finishedAtMs == null) dao.deleteSession(sessionId)
    }

    suspend fun createCustomExercise(name: String, muscleGroup: MuscleGroup, defaultRestSec: Int): String =
        db.withTransaction {
            require(name.isNotBlank() && defaultRestSec >= 0)
            val exercise = Exercise(newId(), name.trim(), muscleGroup, defaultRestSec = defaultRestSec, isCustom = true)
            dao.upsertExercise(exercise.toEntity())
            exercise.id
        }

    suspend fun createTemplate(name: String, splitShort: String, exerciseIds: List<String>): String =
        db.withTransaction {
            val exercises = exerciseIds.mapIndexed { index, id -> defaultTemplateExercise(id, index) }
            createTemplateWithExercises(name, splitShort, exercises)
        }

    suspend fun createTemplateWithExercises(name: String, splitShort: String, exercises: List<TemplateExercise>): String =
        db.withTransaction {
            require(name.isNotBlank() && exercises.isNotEmpty())
            val template = WorkoutTemplate(
                newId(), name.trim(), splitShort.trim().ifEmpty { "全" }, exercises.map { it.copy(id = newId()) },
            )
            saveTemplate(template)
            template.id
        }

    suspend fun updateTemplate(
        templateId: String,
        name: String,
        splitShort: String,
        exerciseIds: List<String>,
    ) = db.withTransaction {
        val existing = requireNotNull(dao.findTemplate(templateId)) { "Unknown template $templateId" }.toDomain()
        val existingByExercise = existing.exercises.groupBy(TemplateExercise::exerciseId)
            .mapValues { (_, rows) -> ArrayDeque(rows) }
        val exercises = exerciseIds.mapIndexed { index, exerciseId ->
            existingByExercise[exerciseId]?.removeFirstOrNull()?.copy(sortOrder = index)
                ?: defaultTemplateExercise(exerciseId, index)
        }
        updateTemplateWithExercises(templateId, name, splitShort, exercises)
    }

    suspend fun updateTemplateWithExercises(
        templateId: String,
        name: String,
        splitShort: String,
        exercises: List<TemplateExercise>,
    ) = db.withTransaction {
        require(name.isNotBlank() && exercises.isNotEmpty())
        val existing = requireNotNull(dao.findTemplate(templateId)) { "Unknown template $templateId" }.toDomain()
        val existingIds = existing.exercises.mapTo(mutableSetOf(), TemplateExercise::id)
        val updated = exercises.map { exercise ->
            if (existingIds.remove(exercise.id)) exercise else exercise.copy(id = newId())
        }
        saveTemplate(existing.copy(name = name.trim(), splitShort = splitShort.trim().ifEmpty { "全" }, exercises = updated))
    }

    suspend fun deleteTemplate(templateId: String) = db.withTransaction {
        dao.deleteTemplateExercises(templateId)
        dao.deleteTemplateRow(templateId)
    }

    private suspend fun defaultTemplateExercise(exerciseId: String, sortOrder: Int): TemplateExercise {
        val exercise = requireNotNull(dao.findExercise(exerciseId)) { "Unknown exercise $exerciseId" }
        return TemplateExercise("", exercise.id, sortOrder, DEFAULT_SET_COUNT, exercise.defaultRestSec)
    }

    private suspend fun requireActiveSession(sessionId: String) {
        requireNotNull(dao.findSessionRow(sessionId)?.takeIf { it.finishedAtMs == null }) {
            "Unknown or completed session $sessionId"
        }
    }

    private suspend fun queueHabitCheckIns(session: WorkoutSession, today: LocalDate): Set<Long> {
        val links = db.workoutLinks().all()
        if (links.isEmpty()) return emptySet()
        val activeBooleanIds = habits.loop.readActiveHabits(today) { active ->
            active.filterNot { it.isNumerical }.mapNotNullTo(mutableSetOf()) { it.id }
        }
        val rules = links.mapNotNull { link ->
            if (link.habitId !in activeBooleanIds ||
                db.habitMeta().find(link.habitId)?.presetType != HabitPresetType.WORKOUT_LINK
            ) return@mapNotNull null
            HabitWorkoutLinkRule(link.habitId, link.weeklyTarget, link.triggerScope, link.templateId)
        }
        val habitIds = HabitWorkoutBridge.habitsToAutoCheck(session, rules)
        // Commit the check-ins with the workout so HabitSystemRepository can replay an interrupted write.
        for (id in habitIds) db.dailySync().mark(HabitDailySyncEntity(id, today.toString(), 1.0))
        return habitIds
    }

    private suspend fun insertSessionExercise(
        sessionId: String,
        exerciseId: String,
        sortOrder: Int,
        history: List<WorkoutSession>,
        prescribedSets: List<PrescribedSet>? = null,
    ) {
        val exercise = requireNotNull(dao.findExercise(exerciseId)) { "Unknown exercise $exerciseId" }
        val row = SessionExerciseEntity(newId(), sessionId, exerciseId, sortOrder, exercise.muscleGroup)
        dao.upsertSessionExercise(row)
        val previous = WorkoutLogic.prefillFromLastSession(exerciseId, history)
        val setCount = prescribedSets?.size ?: previous.size.takeIf { it > 0 } ?: DEFAULT_SET_COUNT
        repeat(setCount) { index ->
            val prior = previous.getOrNull(index)
            val planned = prescribedSets?.get(index)
            val set = WorkoutSet(
                newId(), index, planned?.weightKg ?: prior?.weightKg ?: 0.0, planned?.reps ?: prior?.reps ?: 0,
                durationSec = prior?.durationSec, distanceMeters = prior?.distanceMeters,
            )
            dao.upsertSet(set.toEntity(row.id))
        }
    }

    private suspend fun saveSessionAsTemplate(session: WorkoutSession, name: String): String {
        require(session.exercises.isNotEmpty()) { "A workout template needs at least one exercise" }
        val source = session.templateId?.let { dao.findTemplate(it) }
        val restByExercise = source?.exercises.orEmpty().associate { it.exerciseId to it.restSec }
        val exercises = session.exercises.mapIndexed { index, exercise ->
            val library = requireNotNull(dao.findExercise(exercise.exerciseId)) { "Unknown exercise ${exercise.exerciseId}" }
            val sets = exercise.sets.filter(WorkoutSet::completed).ifEmpty { exercise.sets }
            val prescribed = when (library.recordType) {
                ExerciseRecordType.WEIGHT_REPS, ExerciseRecordType.REPS_ONLY ->
                    sets.map { PrescribedSet(it.weightKg, it.reps.takeIf { reps -> reps > 0 } ?: 8) }
                ExerciseRecordType.DURATION, ExerciseRecordType.DISTANCE_DURATION -> emptyList()
            }
            val first = prescribed.firstOrNull()
            TemplateExercise(
                id = newId(),
                exerciseId = exercise.exerciseId,
                sortOrder = index,
                targetSets = sets.size.coerceAtLeast(1),
                restSec = restByExercise[exercise.exerciseId] ?: library.defaultRestSec,
                targetWeightKg = first?.weightKg ?: 0.0,
                targetReps = first?.reps ?: 8,
                customSets = prescribed.takeIf { it.any { set -> set != first } }.orEmpty(),
            )
        }
        val template = WorkoutTemplate(newId(), name, session.splitShort, exercises)
        saveTemplate(template)
        return template.id
    }

    private suspend fun saveTemplate(template: WorkoutTemplate) {
        require(template.exercises.all { item ->
            item.targetWeightKg.isFinite() && item.progressionStepKg.isFinite() &&
                item.targetPercent1Rm?.isFinite() != false &&
                item.customSets.all { it.weightKg.isFinite() && it.weightKg >= 0.0 && it.reps > 0 }
        }) { "Template prescriptions require finite weights and positive per-set reps" }
        dao.upsertTemplate(template.toEntity())
        dao.replaceTemplateExercises(template.id, template.exercises.map { it.toEntity(template.id) })
    }

    private suspend fun completedSessionDetails(): List<WorkoutSession> =
        dao.completedSessionDetails().map(SessionWithExercises::toDomain)

    private fun minuteClock(): Flow<Long> = flow {
        while (true) {
            val now = clock.millis()
            emit(now)
            delay(60_000 - Math.floorMod(now, 60_000L))
        }
    }

    private fun volume(session: WorkoutSession): Double = WorkoutLogic.calculateSessionVolumeKg(session)

    private fun newId(): String = UUID.randomUUID().toString()

    companion object {
        private const val DEFAULT_SET_COUNT = 3

        @Volatile
        private var instance: WorkoutRepository? = null

        fun getInstance(context: Context): WorkoutRepository = instance ?: synchronized(this) {
            instance ?: WorkoutRepository(
                LoopLogExtDatabase.getInstance(context),
                HabitSystemRepository.getInstance(context),
                Clock.systemDefaultZone(),
            ).also { instance = it }
        }
    }
}
