package com.wtiaw.looplog.data.ext

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitMetaExtDao {
    @Query("SELECT * FROM HABIT_META_EXT ORDER BY habitId")
    fun observeAll(): Flow<List<HabitMetaExtEntity>>

    @Query("SELECT * FROM HABIT_META_EXT ORDER BY habitId")
    suspend fun all(): List<HabitMetaExtEntity>

    @Query("SELECT * FROM HABIT_META_EXT WHERE presetType = :presetType ORDER BY habitId LIMIT 1")
    suspend fun findPreset(presetType: HabitPresetType): HabitMetaExtEntity?

    @Query("SELECT * FROM HABIT_META_EXT WHERE habitId = :habitId")
    suspend fun find(habitId: Long): HabitMetaExtEntity?

    @Query("SELECT COUNT(*) FROM HABIT_META_EXT")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(meta: HabitMetaExtEntity)

    @Query("DELETE FROM HABIT_META_EXT WHERE habitId = :habitId")
    suspend fun deleteByHabitId(habitId: Long)
}

@Dao
interface MedicationDao {
    @Transaction
    @Query("SELECT * FROM MED_SCHEDULE_SLOT ORDER BY hour, minute")
    fun observeSlotsWithItems(): Flow<List<MedSlotWithItems>>

    @Transaction
    @Query("SELECT * FROM MED_SCHEDULE_SLOT ORDER BY hour, minute")
    suspend fun allSlotsWithItems(): List<MedSlotWithItems>

    @Transaction
    @Query("SELECT * FROM MED_SCHEDULE_SLOT WHERE habitId = :habitId ORDER BY hour, minute")
    suspend fun slotsWithItems(habitId: Long): List<MedSlotWithItems>

    @Upsert
    suspend fun upsertSlot(slot: MedScheduleSlotEntity)

    @Query("DELETE FROM MED_SLOT_ITEM WHERE slotId = :slotId")
    suspend fun deleteItems(slotId: String)

    @Insert
    suspend fun insertItems(items: List<MedSlotItemEntity>)

    @Query("DELETE FROM MED_SCHEDULE_SLOT WHERE id = :slotId")
    suspend fun deleteSlot(slotId: String)

    @Query("DELETE FROM MED_SCHEDULE_SLOT WHERE habitId = :habitId")
    suspend fun deleteSlotsByHabit(habitId: Long)
}

@Dao
interface HabitEntryLogDao {
    @Query("SELECT * FROM HABIT_ENTRY_LOG WHERE dateIso BETWEEN :startIso AND :endIso")
    suspend fun betweenDates(startIso: String, endIso: String): List<HabitEntryLogEntity>

    @Query("SELECT * FROM HABIT_ENTRY_LOG WHERE dateIso = :dateIso ORDER BY actualLoggedAtMs DESC, rowid DESC")
    fun observeByDate(dateIso: String): Flow<List<HabitEntryLogEntity>>

    @Query("SELECT * FROM HABIT_ENTRY_LOG WHERE habitId = :habitId ORDER BY actualLoggedAtMs DESC, rowid DESC")
    fun observeByHabit(habitId: Long): Flow<List<HabitEntryLogEntity>>

    @Query("SELECT * FROM HABIT_ENTRY_LOG WHERE dateIso = :dateIso AND habitId = :habitId ORDER BY actualLoggedAtMs DESC, rowid DESC")
    fun observeByDateAndHabit(dateIso: String, habitId: Long): Flow<List<HabitEntryLogEntity>>

    @Query("SELECT * FROM HABIT_ENTRY_LOG WHERE dateIso = :dateIso ORDER BY actualLoggedAtMs DESC, rowid DESC")
    suspend fun byDate(dateIso: String): List<HabitEntryLogEntity>

    @Query("SELECT * FROM HABIT_ENTRY_LOG WHERE dateIso = :dateIso AND habitId = :habitId ORDER BY actualLoggedAtMs DESC, rowid DESC")
    suspend fun byDateAndHabit(dateIso: String, habitId: Long): List<HabitEntryLogEntity>

    @Insert
    suspend fun insert(log: HabitEntryLogEntity)

    @Query("DELETE FROM HABIT_ENTRY_LOG WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM HABIT_ENTRY_LOG WHERE habitId = :habitId")
    suspend fun deleteByHabit(habitId: Long)

    @Query("DELETE FROM HABIT_ENTRY_LOG WHERE slotId = :slotId")
    suspend fun deleteBySlot(slotId: String)
}

@Dao
interface HabitWorkoutLinkDao {
    @Query("SELECT * FROM HABIT_WORKOUT_LINK")
    fun observeAll(): Flow<List<HabitWorkoutLinkEntity>>

    @Query("SELECT * FROM HABIT_WORKOUT_LINK")
    suspend fun all(): List<HabitWorkoutLinkEntity>

    @Upsert
    suspend fun upsert(link: HabitWorkoutLinkEntity)

    @Query("DELETE FROM HABIT_WORKOUT_LINK WHERE habitId = :habitId")
    suspend fun deleteByHabit(habitId: Long)
}

@Dao
interface HabitDailySyncDao {
    @Upsert
    suspend fun mark(sync: HabitDailySyncEntity)

    @Query("SELECT * FROM HABIT_DAILY_SYNC WHERE pending = 1")
    suspend fun pending(): List<HabitDailySyncEntity>

    @Query("DELETE FROM HABIT_DAILY_SYNC WHERE habitId = :habitId AND dateIso = :dateIso")
    suspend fun delete(habitId: Long, dateIso: String)

    @Query("UPDATE HABIT_DAILY_SYNC SET pending = 1")
    suspend fun markAllPending()
}

@Dao
interface HabitWriteRecoveryDao {
    @Insert
    suspend fun insertCreations(creations: List<PendingHabitCreationEntity>)

    @Query("SELECT * FROM HABIT_CREATION_PENDING")
    suspend fun creations(): List<PendingHabitCreationEntity>

    @Query("DELETE FROM HABIT_CREATION_PENDING WHERE uuid IN (:uuids)")
    suspend fun deleteCreations(uuids: List<String>)

    @Upsert
    suspend fun upsertConfig(config: PendingHabitConfigEntity)

    @Query("SELECT * FROM HABIT_CONFIG_PENDING")
    suspend fun configs(): List<PendingHabitConfigEntity>

    @Query("DELETE FROM HABIT_CONFIG_PENDING WHERE habitId = :habitId")
    suspend fun deleteConfig(habitId: Long)
}

@Dao
interface TrainingAndBodyDao {
    @Query("SELECT * FROM WORKOUT_TEMPLATE")
    suspend fun templates(): List<WorkoutTemplateEntity>

    @Query("SELECT * FROM WORKOUT_SESSION WHERE finishedAtMs IS NOT NULL")
    suspend fun completedSessions(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM EXERCISE ORDER BY isCustom, rowid")
    fun observeAllExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT COUNT(*) FROM EXERCISE")
    suspend fun countExercises(): Int

    @Query("SELECT * FROM EXERCISE WHERE id = :id")
    suspend fun findExercise(id: String): ExerciseEntity?

    @Upsert
    suspend fun upsertExercises(exercises: List<ExerciseEntity>)

    @Upsert
    suspend fun upsertExercise(exercise: ExerciseEntity)

    @Transaction
    @Query("SELECT * FROM WORKOUT_TEMPLATE ORDER BY rowid")
    fun observeAllTemplates(): Flow<List<TemplateWithExercises>>

    @Transaction
    @Query("SELECT * FROM WORKOUT_TEMPLATE WHERE id = :id")
    suspend fun findTemplate(id: String): TemplateWithExercises?

    @Query("DELETE FROM WORKOUT_TEMPLATE WHERE id = :templateId")
    suspend fun deleteTemplateRow(templateId: String)

    @Upsert
    suspend fun upsertTemplate(template: WorkoutTemplateEntity)

    @Transaction
    suspend fun replaceTemplateExercises(templateId: String, exercises: List<TemplateExerciseEntity>) {
        require(exercises.all { it.templateId == templateId })
        deleteTemplateExercises(templateId)
        insertTemplateExercises(exercises)
    }

    @Query("DELETE FROM TEMPLATE_EXERCISE WHERE templateId = :templateId")
    suspend fun deleteTemplateExercises(templateId: String)

    @Insert
    suspend fun insertTemplateExercises(exercises: List<TemplateExerciseEntity>)

    @Query("UPDATE WORKOUT_TEMPLATE SET lastUsedAtMs = :lastUsedAtMs WHERE id = :templateId")
    suspend fun updateLastUsedAt(templateId: String, lastUsedAtMs: Long)

    @Transaction
    @Query("SELECT * FROM WORKOUT_SESSION WHERE finishedAtMs IS NOT NULL ORDER BY finishedAtMs DESC, id")
    fun observeCompletedSessions(): Flow<List<SessionWithExercises>>

    @Transaction
    @Query("SELECT * FROM WORKOUT_SESSION WHERE finishedAtMs >= :startMs AND finishedAtMs < :endMs ORDER BY finishedAtMs DESC, id")
    fun observeCompletedSessionsBetween(startMs: Long, endMs: Long): Flow<List<SessionWithExercises>>

    @Transaction
    @Query("SELECT * FROM WORKOUT_SESSION WHERE finishedAtMs IS NOT NULL ORDER BY finishedAtMs DESC, id")
    suspend fun completedSessionDetails(): List<SessionWithExercises>

    @Transaction
    @Query("SELECT * FROM WORKOUT_SESSION WHERE finishedAtMs IS NULL ORDER BY startedAtMs DESC, id LIMIT 1")
    suspend fun findInProgressSession(): SessionWithExercises?

    @Transaction
    @Query("SELECT * FROM WORKOUT_SESSION WHERE finishedAtMs IS NULL ORDER BY startedAtMs DESC, id LIMIT 1")
    fun observeInProgressSession(): Flow<SessionWithExercises?>

    @Transaction
    @Query("SELECT * FROM WORKOUT_SESSION WHERE id = :sessionId")
    fun observeSession(sessionId: String): Flow<SessionWithExercises?>

    @Transaction
    @Query("SELECT * FROM WORKOUT_SESSION WHERE id = :sessionId")
    suspend fun findSession(sessionId: String): SessionWithExercises?

    @Query("SELECT * FROM WORKOUT_SESSION WHERE id = :sessionId")
    suspend fun findSessionRow(sessionId: String): WorkoutSessionEntity?

    @Transaction
    @Query("SELECT * FROM SESSION_EXERCISE WHERE id = :id")
    suspend fun findSessionExercise(id: String): SessionExerciseWithSets?

    @Query("SELECT * FROM WORKOUT_SET WHERE id = :id")
    suspend fun findSet(id: String): WorkoutSetEntity?

    @Upsert
    suspend fun upsertSession(session: WorkoutSessionEntity)

    @Upsert
    suspend fun upsertSessionExercise(exercise: SessionExerciseEntity)

    @Upsert
    suspend fun upsertSet(set: WorkoutSetEntity)

    @Query("DELETE FROM WORKOUT_SET WHERE id = :setId")
    suspend fun deleteSet(setId: String)

    @Query("DELETE FROM WORKOUT_SESSION WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: String)

    @Query("SELECT * FROM BODY_METRIC_LOG ORDER BY recordedAtMs DESC, rowid DESC")
    fun observeAllMetricsDesc(): Flow<List<BodyMetricEntity>>

    @Query("SELECT * FROM BODY_METRIC_LOG WHERE recordedAtMs >= :startMs AND recordedAtMs < :endMs ORDER BY recordedAtMs DESC, rowid DESC")
    fun observeMetricsBetween(startMs: Long, endMs: Long): Flow<List<BodyMetricEntity>>

    @Query("SELECT * FROM BODY_METRIC_LOG ORDER BY recordedAtMs DESC, rowid DESC")
    suspend fun allMetricsDesc(): List<BodyMetricEntity>

    @Upsert
    suspend fun upsertMetrics(metrics: List<BodyMetricEntity>)

    @Upsert
    suspend fun upsertMetric(metric: BodyMetricEntity)

    @Query("DELETE FROM BODY_METRIC_LOG WHERE id = :id")
    suspend fun deleteMetricById(id: String)

    @Query("SELECT * FROM BODY_CIRCUMFERENCE_LOG ORDER BY dateIso DESC, rowid DESC LIMIT 1")
    fun observeLatestCircumference(): Flow<BodyCircumferenceEntity?>

    @Query("SELECT * FROM BODY_CIRCUMFERENCE_LOG ORDER BY dateIso DESC, rowid DESC")
    fun observeAllCircumferencesDesc(): Flow<List<BodyCircumferenceEntity>>

    @Upsert
    suspend fun upsertCircumference(circumference: BodyCircumferenceEntity)
}
