package com.wtiaw.looplog.data.ext

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    version = 2,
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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP INDEX IF EXISTS `index_MED_SCHEDULE_SLOT_habitId_hour_minute`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_MED_SCHEDULE_SLOT_habitId_hour_minute` " +
                        "ON `MED_SCHEDULE_SLOT` (`habitId`, `hour`, `minute`)",
                )
            }
        }

        fun getInstance(context: Context): LoopLogExtDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                LoopLogExtDatabase::class.java,
                "looplog_ext.db",
            )
                .addMigrations(MIGRATION_1_2)
                .build()
                .also { instance = it }
        }
    }
}
