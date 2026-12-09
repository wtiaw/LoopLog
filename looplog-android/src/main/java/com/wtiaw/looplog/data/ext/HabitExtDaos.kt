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
}

@Dao
interface HabitEntryLogDao {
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
}

@Dao
interface HabitWorkoutLinkDao {
    @Query("SELECT * FROM HABIT_WORKOUT_LINK")
    fun observeAll(): Flow<List<HabitWorkoutLinkEntity>>

    @Query("SELECT * FROM HABIT_WORKOUT_LINK")
    suspend fun all(): List<HabitWorkoutLinkEntity>

    @Upsert
    suspend fun upsert(link: HabitWorkoutLinkEntity)
}

@Dao
interface HabitDailySyncDao {
    @Upsert
    suspend fun mark(sync: HabitDailySyncEntity)

    @Query("SELECT * FROM HABIT_DAILY_SYNC WHERE pending = 1")
    suspend fun pending(): List<HabitDailySyncEntity>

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
}
