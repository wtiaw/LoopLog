package com.wtiaw.looplog.data.ext

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType
import com.wtiaw.looplog.workoutcore.bridge.HabitTargetDirection
import com.wtiaw.looplog.workoutcore.bridge.MedSceneTag
import com.wtiaw.looplog.workoutcore.bridge.WorkoutTriggerScope

@Entity(tableName = "HABIT_META_EXT", indices = [Index("presetType")])
data class HabitMetaExtEntity(
    @PrimaryKey val habitId: Long,
    val presetType: HabitPresetType,
    val targetDirection: HabitTargetDirection = HabitTargetDirection.AT_LEAST,
    val pinHomeCard: Boolean = false,
    val quickStepsCsv: String = "",
    val customReminderCopy: String? = null,
    val courseEndDateIso: String? = null,
)

@Entity(
    tableName = "MED_SCHEDULE_SLOT",
    foreignKeys = [
        ForeignKey(HabitMetaExtEntity::class, ["habitId"], ["habitId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["habitId", "hour", "minute"], unique = false)],
)
data class MedScheduleSlotEntity(
    @PrimaryKey val id: String,
    val habitId: Long,
    val hour: Int,
    val minute: Int,
    val sceneTag: MedSceneTag,
    val enabled: Boolean = true,
)

@Entity(
    tableName = "MED_SLOT_ITEM",
    foreignKeys = [
        ForeignKey(MedScheduleSlotEntity::class, ["id"], ["slotId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("slotId")],
)
data class MedSlotItemEntity(
    @PrimaryKey val id: String,
    val slotId: String,
    val medName: String,
    val doseText: String,
    val sortOrder: Int = 0,
)

data class MedSlotWithItems(
    @Embedded val slot: MedScheduleSlotEntity,
    @Relation(parentColumn = "id", entityColumn = "slotId")
    val items: List<MedSlotItemEntity>,
)

@Entity(
    tableName = "HABIT_ENTRY_LOG",
    foreignKeys = [
        ForeignKey(HabitMetaExtEntity::class, ["habitId"], ["habitId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [
        Index(value = ["habitId", "dateIso", "slotId"], unique = true),
        Index(value = ["dateIso", "actualLoggedAtMs"]),
    ],
)
data class HabitEntryLogEntity(
    @PrimaryKey val id: String,
    val habitId: Long,
    val slotId: String?,
    val dateIso: String,
    val actualLoggedAtMs: Long,
    val amount: Double,
    val snapshotText: String = "",
)

@Entity(
    tableName = "HABIT_WORKOUT_LINK",
    foreignKeys = [
        ForeignKey(HabitMetaExtEntity::class, ["habitId"], ["habitId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class HabitWorkoutLinkEntity(
    @PrimaryKey val habitId: Long,
    val weeklyTarget: Int,
    val triggerScope: WorkoutTriggerScope,
    val templateId: String? = null,
    val rotationTemplateIdsCsv: String = "",
)

/** Keeps each locally managed date, including dates whose last detail log was removed. */
@Entity(
    tableName = "HABIT_DAILY_SYNC",
    primaryKeys = ["habitId", "dateIso"],
    foreignKeys = [
        ForeignKey(HabitMetaExtEntity::class, ["habitId"], ["habitId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class HabitDailySyncEntity(
    val habitId: Long,
    val dateIso: String,
    val value: Double,
    val pending: Boolean = true,
)

/** Identifies Loop habits to remove if their companion Room transaction was interrupted. */
@Entity(tableName = "HABIT_CREATION_PENDING")
data class PendingHabitCreationEntity(@PrimaryKey val uuid: String)

@Entity(
    tableName = "HABIT_CONFIG_PENDING",
    foreignKeys = [
        ForeignKey(HabitMetaExtEntity::class, ["habitId"], ["habitId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class PendingHabitConfigEntity(
    @PrimaryKey val habitId: Long,
    val targetValue: Double? = null,
    val weeklyFrequency: Int? = null,
    val archived: Boolean? = null,
)
