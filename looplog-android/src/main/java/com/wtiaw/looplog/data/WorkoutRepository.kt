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
import com.wtiaw.looplog.workoutcore.workout.BuiltInTemplateSeeds
import com.wtiaw.looplog.workoutcore.workout.Exercise
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup
import com.wtiaw.looplog.workoutcore.workout.MuscleRecoveryStatus
import com.wtiaw.looplog.workoutcore.workout.TemplateExercise
import com.wtiaw.looplog.workoutcore.workout.WorkoutLogic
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

    /** Optional one-tap helper to import the built-in PPL starter templates when the user asks for them. */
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

    fun observeWorkoutHubSnapshot(): Flow<WorkoutHubSnapshot> {
        val completed = dao.observeCompletedSessions().map { rows -> rows.map(SessionWithExercises::toDomain) }
        val completedAndTime = combine(completed, minuteClock()) { sessions, now -> sessions to now }
        return combine(
            dao.observeAllExercises(),
            dao.observeAllTemplates(),
            completedAndTime,
            dao.observeInProgressSession(),
            db.workoutLinks().observeAll(),
        ) { exerciseRows, templateRows, (completed, now), active, links ->
            val templates = templateRows.map { it.toDomain() }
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
            )
        }.distinctUntilChanged()
    }

    suspend fun startSessionFromTemplate(templateId: String): String = db.withTransaction {
        dao.findInProgressSession()?.let { return@withTransaction it.session.id }
        val template = requireNotNull(dao.findTemplate(templateId)) { "Unknown template $templateId" }.toDomain()
        val session = WorkoutSession(newId(), template.name, clock.millis(), template.id, template.splitShort)
        dao.upsertSession(session.toEntity(0.0))
        val history = completedSessionDetails()
        for (item in template.exercises) {
            insertSessionExercise(session.id, item.exerciseId, item.sortOrder, history, item.targetSets)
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
            require(name.isNotBlank() && exerciseIds.isNotEmpty())
            val exercises = exerciseIds.mapIndexed { index, id ->
                val exercise = requireNotNull(dao.findExercise(id)) { "Unknown exercise $id" }
                TemplateExercise(newId(), id, index, DEFAULT_SET_COUNT, exercise.defaultRestSec)
            }
            val template = WorkoutTemplate(newId(), name.trim(), splitShort.trim().ifEmpty { "全" }, exercises)
            saveTemplate(template)
            template.id
        }

    suspend fun updateTemplate(
        templateId: String,
        name: String,
        splitShort: String,
        exerciseIds: List<String>,
    ) = db.withTransaction {
        require(name.isNotBlank() && exerciseIds.isNotEmpty())
        val existing = requireNotNull(dao.findTemplate(templateId)) { "Unknown template $templateId" }
        val exercises = exerciseIds.mapIndexed { index, id ->
            val exercise = requireNotNull(dao.findExercise(id)) { "Unknown exercise $id" }
            TemplateExercise(newId(), id, index, DEFAULT_SET_COUNT, exercise.defaultRestSec)
        }
        val updated = WorkoutTemplate(
            id = templateId,
            name = name.trim(),
            splitShort = splitShort.trim().ifEmpty { "全" },
            exercises = exercises,
            lastUsedAtEpochMs = existing.template.lastUsedAtMs,
        )
        saveTemplate(updated)
    }

    suspend fun deleteTemplate(templateId: String) = db.withTransaction {
        dao.deleteTemplateExercises(templateId)
        dao.deleteTemplateRow(templateId)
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
        targetSets: Int? = null,
    ) {
        val exercise = requireNotNull(dao.findExercise(exerciseId)) { "Unknown exercise $exerciseId" }
        val row = SessionExerciseEntity(newId(), sessionId, exerciseId, sortOrder, exercise.muscleGroup)
        dao.upsertSessionExercise(row)
        val previous = WorkoutLogic.prefillFromLastSession(exerciseId, history)
        val setCount = targetSets ?: previous.size.takeIf { it > 0 } ?: DEFAULT_SET_COUNT
        repeat(setCount) { index ->
            val prior = previous.getOrNull(index)
            val set = WorkoutSet(
                newId(), index, prior?.weightKg ?: 0.0, prior?.reps ?: 0,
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
            val targetSets = exercise.sets.count(WorkoutSet::completed).takeIf { it > 0 }
                ?: exercise.sets.size.coerceAtLeast(1)
            TemplateExercise(newId(), exercise.exerciseId, index, targetSets, restByExercise[exercise.exerciseId] ?: library.defaultRestSec)
        }
        val template = WorkoutTemplate(newId(), name, session.splitShort, exercises)
        saveTemplate(template)
        return template.id
    }

    private suspend fun saveTemplate(template: WorkoutTemplate) {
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
