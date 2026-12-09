package com.wtiaw.looplog.data.ext

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        HabitMetaExtEntity::class,
        MedScheduleSlotEntity::class,
        MedSlotItemEntity::class,
        HabitEntryLogEntity::class,
        HabitWorkoutLinkEntity::class,
        HabitDailySyncEntity::class,
        PendingHabitCreationEntity::class,
        PendingHabitConfigEntity::class,
        BodyMetricEntity::class,
        BodyCircumferenceEntity::class,
        ExerciseEntity::class,
        WorkoutTemplateEntity::class,
        TemplateExerciseEntity::class,
        WorkoutSessionEntity::class,
        SessionExerciseEntity::class,
        WorkoutSetEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class LoopLogExtDatabase : RoomDatabase() {
    abstract fun habitMeta(): HabitMetaExtDao
    abstract fun medication(): MedicationDao
    abstract fun entryLogs(): HabitEntryLogDao
    abstract fun workoutLinks(): HabitWorkoutLinkDao
    abstract fun dailySync(): HabitDailySyncDao
    abstract fun writeRecovery(): HabitWriteRecoveryDao
    abstract fun trainingAndBody(): TrainingAndBodyDao

    companion object {
        @Volatile
        private var instance: LoopLogExtDatabase? = null

        fun getInstance(context: Context): LoopLogExtDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                LoopLogExtDatabase::class.java,
                "looplog_ext.db",
            ).build().also { instance = it }
        }
    }
}
