package com.wtiaw.looplog.data

import android.content.Context
import androidx.room.withTransaction
import com.wtiaw.looplog.data.ext.HabitDailySyncEntity
import com.wtiaw.looplog.data.ext.HabitEntryLogEntity
import com.wtiaw.looplog.data.ext.HabitMetaExtEntity
import com.wtiaw.looplog.data.ext.HabitWorkoutLinkEntity
import com.wtiaw.looplog.data.ext.LoopLogExtDatabase
import com.wtiaw.looplog.data.ext.MedScheduleSlotEntity
import com.wtiaw.looplog.data.ext.MedSlotItemEntity
import com.wtiaw.looplog.data.ext.PendingHabitConfigEntity
import com.wtiaw.looplog.data.ext.PendingHabitCreationEntity
import com.wtiaw.looplog.data.uhabits.UHabitsStore
import com.wtiaw.looplog.data.uhabits.toStoredValue
import com.wtiaw.looplog.workoutcore.bridge.HabitPresetType
import com.wtiaw.looplog.workoutcore.bridge.HabitTargetDirection
import com.wtiaw.looplog.workoutcore.bridge.MedSceneTag
import com.wtiaw.looplog.workoutcore.bridge.MedicationMapper
import com.wtiaw.looplog.workoutcore.bridge.WorkoutTriggerScope
import com.wtiaw.looplog.workoutcore.workout.WorkoutSession
import java.io.File
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.UUID
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.isoron.uhabits.core.models.NumericalHabitType

class HabitSystemRepository internal constructor(
    internal val loop: UHabitsStore,
    private val db: LoopLogExtDatabase,
    private val clock: Clock,
    private val onDataMutated: (() -> Unit)? = null,
) {
    private val meta = db.habitMeta()
    private val meds = db.medication()
    private val logs = db.entryLogs()
    private val links = db.workoutLinks()
    private val sync = db.dailySync()
    private val recovery = db.writeRecovery()
    private val training = db.trainingAndBody()
    private val mutex = Mutex()
    private val refreshTick = MutableStateFlow(0L)
    internal val habitChanges: Flow<Long> get() = refreshTick

    internal suspend fun <T> withHabitReadLock(read: suspend () -> T): T = mutex.withLock { read() }

    internal suspend fun <T> withHabitWriteRecovery(action: suspend () -> T): T = mutate(action)

    /** The matrix spans the five calendar days through [windowEndDate], inclusive. */
    fun observeHabitsSnapshot(today: LocalDate, windowEndDate: LocalDate): Flow<HabitsDataSnapshot> =
        combine(
            refreshTick,
            db.invalidationTracker.createFlow(
                "HABIT_META_EXT",
                "MED_SCHEDULE_SLOT",
                "MED_SLOT_ITEM",
                "HABIT_ENTRY_LOG",
                "HABIT_WORKOUT_LINK",
                "WORKOUT_TEMPLATE",
                "WORKOUT_SESSION",
            ),
            minuteClock(),
        ) { _, _, now -> now }.map { now ->
            mutex.withLock {
                recoverWrites()
                archiveExpiredMedication(now.toLocalDate())
                val extensions = readExtensions(today)
                loop.readActiveHabits(today) { habits ->
                    buildHabitsSnapshot(habits, extensions, today, windowEndDate, now)
                }
            }
        }.distinctUntilChanged()

    /** One-shot snapshot for desktop AppWidgets and background actions. */
    suspend fun getTodaySnapshotOnce(today: LocalDate = LocalDate.now(clock)): HabitsDataSnapshot =
        mutex.withLock {
            val now = ZonedDateTime.now(clock)
            recoverWrites()
            archiveExpiredMedication(today)
            val extensions = readExtensions(today)
            loop.readActiveHabits(today) { habits ->
                buildHabitsSnapshot(habits, extensions, today, today, now)
            }
        }

    /** Seed the same 2000 ml goal for every profile. The profile weight remains a UI input. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun ensureSeedDataIfEmpty(defaultWeightKg: Double? = null) = mutate {
        if (!loop.isEmpty() || meta.count() != 0) return@mutate
        createWithMetadata(5) { uuids ->
            val water = loop.createNumericalHabit("每日喝水", "ml", 2000.0, colorIndex = 10, uuid = uuids.next())
            meta.upsert(waterMeta(water, defaultWaterSteps))

            val med = createMedicationHabit(uuids.next())
            meta.upsert(HabitMetaExtEntity(med, HabitPresetType.MEDICATION))
            writeMedicationSlot(med, 7, 30, MedSceneTag.BEFORE_MEAL, parseMedItemsText("护胃药 2粒"))
            writeMedicationSlot(med, 12, 30, MedSceneTag.AFTER_MEAL, parseMedItemsText("维D3 2粒"))
            writeMedicationSlot(med, 19, 0, MedSceneTag.AFTER_MEAL, parseMedItemsText("鱼油 2粒 + 镁 1片"))

            val workout = createWorkoutHabit(3, uuids.next())
            meta.upsert(HabitMetaExtEntity(workout, HabitPresetType.WORKOUT_LINK))
            links.upsert(workoutLink(workout, 3, WorkoutTriggerScope.ANY_WORKOUT, null, defaultWorkoutRotation))

            val reading = loop.createBooleanHabit("睡前阅读", uuid = uuids.next())
            meta.upsert(HabitMetaExtEntity(reading, HabitPresetType.STANDARD_BOOL))

            val sugar = loop.createNumericalHabit("控糖", "杯", 1.0, NumericalHabitType.AT_MOST, uuid = uuids.next())
            meta.upsert(
                HabitMetaExtEntity(
                    habitId = sugar,
                    presetType = HabitPresetType.STANDARD_NUM,
                    targetDirection = HabitTargetDirection.AT_MOST,
                    pinHomeCard = false,
                    quickStepsCsv = formatQuickStepsCsv(listOf(1)),
                ),
            )
        }
    }

    suspend fun createBooleanHabit(
        name: String,
        freqNum: Int = 1,
        freqDen: Int = 1,
        colorIndex: Int = 8,
        question: String = "",
        reminderHour: Int? = null,
        reminderMin: Int? = null,
        reminderDays: Int = 127,
        customReminderCopy: String? = null,
    ): Long = mutate {
        createWithMetadata(1) { uuids ->
            val habitId = loop.createBooleanHabit(
                name, freqNum, freqDen, colorIndex, question, reminderHour, reminderMin, reminderDays,
                uuid = uuids.next(),
            )
            meta.upsert(
                HabitMetaExtEntity(habitId, HabitPresetType.STANDARD_BOOL, customReminderCopy = customReminderCopy),
            )
            habitId
        }
    }

    suspend fun createNumericalHabit(
        name: String,
        unit: String,
        targetValue: Double,
        targetType: HabitTargetDirection = HabitTargetDirection.AT_LEAST,
        colorIndex: Int = 8,
        freqNum: Int = 1,
        freqDen: Int = 1,
        pinHomeCard: Boolean = false,
        quickStep: Double = 1.0,
    ): Long = mutate {
        require(toStoredValue(quickStep) > 0) { "Quick step must be at least one thousandth" }
        createWithMetadata(1) { uuids ->
            val id = loop.createNumericalHabit(
                name, unit, targetValue, targetType.toLoopTarget(), colorIndex, freqNum, freqDen,
                uuid = uuids.next(),
            )
            meta.upsert(
                HabitMetaExtEntity(
                    habitId = id,
                    presetType = HabitPresetType.STANDARD_NUM,
                    targetDirection = targetType,
                    pinHomeCard = pinHomeCard,
                    quickStepsCsv = formatQuickStepsCsv(listOf(quickStep)),
                ),
            )
            id
        }
    }

    suspend fun saveOrUpdateWaterWidget(targetMl: Int, steps: List<Int>): Long = mutate {
        require(targetMl > 0 && steps.isNotEmpty() && steps.all { it > 0 })
        toStoredValue(targetMl.toDouble())
        steps.forEach { toStoredValue(it.toDouble()) }
        val previous = meta.findPreset(HabitPresetType.HYDRATION)
        createWithMetadata(if (previous == null) 1 else 0) { uuids ->
            val id = previous?.habitId ?: loop.createNumericalHabit(
                "每日喝水", "ml", targetMl.toDouble(), colorIndex = 10, uuid = uuids.next(),
            )
            meta.upsert(previous?.copy(quickStepsCsv = formatQuickStepsCsv(steps)) ?: waterMeta(id, steps))
            if (previous != null) {
                recovery.upsertConfig(PendingHabitConfigEntity(id, targetValue = targetMl.toDouble(), archived = false))
            }
            id
        }
    }

    suspend fun addOrUpdateMedSlot(
        hour: Int,
        minute: Int,
        sceneTag: MedSceneTag,
        items: List<Pair<String, String>>,
        courseEndDateIso: String? = null,
        slotId: String? = null,
    ): String = mutate {
        val cleaned = items.mapNotNull { (n, d) ->
            val name = n.trim()
            if (name.isEmpty()) null else MedItemInput(name, d.trim())
        }
        require(cleaned.isNotEmpty()) { "Enter at least one medication" }
        LocalTime.of(hour, minute)
        val end = courseEndDateIso?.trim()?.takeIf(String::isNotEmpty)?.let(LocalDate::parse)
        val today = LocalDate.now(clock)
        val previous = meta.findPreset(HabitPresetType.MEDICATION)
        createWithMetadata(if (previous == null) 1 else 0) { uuids ->
            val id = previous?.habitId ?: createMedicationHabit(uuids.next())
            meta.upsert(
                (previous ?: HabitMetaExtEntity(id, HabitPresetType.MEDICATION)).copy(courseEndDateIso = end?.toString()),
            )
            val savedSlot = writeMedicationSlot(id, hour, minute, sceneTag, cleaned, slotId)
            val todayLogs = logs.byDateAndHabit(today.toString(), id)
            if (todayLogs.isNotEmpty()) markMedicationSync(id, today.toString(), todayLogs)
            val expired = end != null && end < today
            recovery.upsertConfig(PendingHabitConfigEntity(id, archived = expired))
            savedSlot
        }
    }

    suspend fun addOrUpdateMedSlot(
        hour: Int,
        minute: Int,
        sceneTag: MedSceneTag,
        itemsText: String,
        courseEndDateIso: String? = null,
        slotId: String? = null,
    ): String = addOrUpdateMedSlot(
        hour = hour,
        minute = minute,
        sceneTag = sceneTag,
        items = parseMedItemsText(itemsText).map { it.medName to it.doseText },
        courseEndDateIso = courseEndDateIso,
        slotId = slotId,
    )

    suspend fun saveOrUpdateWorkoutLink(
        weeklyTarget: Int,
        triggerScope: WorkoutTriggerScope,
        templateId: String?,
        rotate: Boolean,
    ): Long = saveOrUpdateWorkoutLink(
        weeklyTarget, triggerScope, templateId, if (rotate) defaultWorkoutRotation else emptyList(),
    )

    suspend fun saveOrUpdateWorkoutLink(
        weeklyTarget: Int,
        triggerScope: WorkoutTriggerScope,
        templateId: String?,
        rotate: List<String>,
    ): Long = mutate {
        require(weeklyTarget in 1..7)
        require(triggerScope != WorkoutTriggerScope.SPECIFIC_TEMPLATE || !templateId.isNullOrBlank())
        require(rotate.all { it.isNotBlank() && ',' !in it })
        val previous = meta.findPreset(HabitPresetType.WORKOUT_LINK)
        createWithMetadata(if (previous == null) 1 else 0) { uuids ->
            val id = previous?.habitId ?: createWorkoutHabit(weeklyTarget, uuids.next())
            if (previous == null) meta.upsert(HabitMetaExtEntity(id, HabitPresetType.WORKOUT_LINK))
            links.upsert(workoutLink(id, weeklyTarget, triggerScope, templateId, rotate))
            if (previous != null) {
                recovery.upsertConfig(PendingHabitConfigEntity(id, weeklyFrequency = weeklyTarget, archived = false))
            }
            id
        }
    }

    suspend fun addWater(ml: Int, date: LocalDate) = mutate {
        require(ml > 0)
        val id = requireNotNull(meta.findPreset(HabitPresetType.HYDRATION)) { "Water widget is missing" }.habitId
        val dateIso = date.toString()
        db.withTransaction {
            logs.insert(HabitEntryLogEntity(newId(), id, null, dateIso, clock.millis(), ml.toDouble(), "$ml ml"))
            markWaterSync(id, dateIso)
        }
    }

    suspend fun undoLastWater(date: LocalDate) = removeWaterLog(date) { it.firstOrNull() }

    suspend fun deleteWaterLog(logId: String, date: LocalDate) = removeWaterLog(date) { today ->
        today.firstOrNull { it.id == logId }
    }

    private suspend fun removeWaterLog(
        date: LocalDate,
        select: (List<HabitEntryLogEntity>) -> HabitEntryLogEntity?,
    ) = mutate {
        val id = meta.findPreset(HabitPresetType.HYDRATION)?.habitId ?: return@mutate
        val dateIso = date.toString()
        db.withTransaction {
            val removed = select(logs.byDateAndHabit(dateIso, id)) ?: return@withTransaction
            logs.delete(removed.id)
            markWaterSync(id, dateIso)
        }
    }

    suspend fun toggleMedSlot(slotId: String, date: LocalDate) = mutate {
        val med = requireNotNull(meta.findPreset(HabitPresetType.MEDICATION)) { "Medication widget is missing" }
        val id = med.habitId
        val dateIso = date.toString()
        val end = med.courseEndDateIso?.let(LocalDate::parse)
        require(end == null || date <= end) { "Medication course ended on $end" }
        db.withTransaction {
            val slot = meds.slotsWithItems(id).firstOrNull { it.slot.id == slotId && it.slot.enabled }
            requireNotNull(slot) { "Unknown or disabled medication slot $slotId" }
            val existing = logs.byDateAndHabit(dateIso, id).firstOrNull { it.slotId == slotId }
            if (existing == null) {
                val log = HabitEntryLogEntity(newId(), id, slotId, dateIso, clock.millis(), 1.0, slot.toDomain().items.summary())
                logs.insert(log)
            } else {
                logs.delete(existing.id)
            }
            markMedicationSync(id, dateIso, logs.byDateAndHabit(dateIso, id))
        }
    }

    suspend fun toggleMatrixDay(habitId: Long, date: LocalDate) = mutate {
        val isNumerical = loop.readActiveHabits { habits -> habits.firstOrNull { it.id == habitId }?.isNumerical }
        requireNotNull(isNumerical) { "Unknown active habit $habitId" }
        val metadata = meta.find(habitId)
        require(metadata?.presetType != HabitPresetType.HYDRATION && metadata?.presetType != HabitPresetType.MEDICATION)
        if (isNumerical) {
            val step = parseQuickStepsCsv(metadata?.quickStepsCsv).firstOrNull() ?: 1.0
            loop.bumpNumericalValue(habitId, date, step)
        } else {
            loop.toggleBooleanEntry(habitId, date)
        }
    }

    suspend fun bumpPinnedNumerical(habitId: Long, delta: Double, date: LocalDate) = mutate {
        val metadata = meta.find(habitId)
        require(metadata?.presetType == HabitPresetType.STANDARD_NUM && metadata.pinHomeCard)
        loop.bumpNumericalValue(habitId, date, delta)
    }

    suspend fun updateBasicHabit(
        habitId: Long,
        name: String,
        freqNum: Int? = null,
        freqDen: Int? = null,
        reminderCopy: String? = null,
        targetValue: Double? = null,
        unit: String? = null,
        targetType: HabitTargetDirection? = null,
        pinHomeCard: Boolean? = null,
        quickStep: Double? = null,
    ) = mutate {
        require(name.isNotBlank())
        loop.updateBasicHabit(
            habitId = habitId,
            name = name,
            freqNum = freqNum,
            freqDen = freqDen,
            question = reminderCopy,
            unit = unit,
            targetValue = targetValue,
            targetType = targetType?.toLoopTarget(),
        )
        val existing = meta.find(habitId)
        if (existing != null && (targetType != null || pinHomeCard != null || quickStep != null)) {
            meta.upsert(
                existing.copy(
                    targetDirection = targetType ?: existing.targetDirection,
                    pinHomeCard = pinHomeCard ?: existing.pinHomeCard,
                    quickStepsCsv = quickStep?.takeIf { it > 0.0 }?.let { formatQuickStepsCsv(listOf(it)) }
                        ?: existing.quickStepsCsv,
                ),
            )
        }
    }

    suspend fun deleteHabit(habitId: Long) = mutate {
        db.withTransaction {
            val slots = meds.slotsWithItems(habitId)
            for (s in slots) meds.deleteItems(s.slot.id)
            meds.deleteSlotsByHabit(habitId)
            logs.deleteByHabit(habitId)
            links.deleteByHabit(habitId)
            meta.deleteByHabitId(habitId)
            recovery.deleteConfig(habitId)
        }
        loop.deleteHabit(habitId)
    }

    suspend fun deleteMedSlot(slotId: String, date: LocalDate) = mutate {
        val med = meta.findPreset(HabitPresetType.MEDICATION) ?: return@mutate
        val id = med.habitId
        val dateIso = date.toString()
        db.withTransaction {
            meds.deleteItems(slotId)
            meds.deleteSlot(slotId)
            logs.deleteBySlot(slotId)
            markMedicationSync(id, dateIso, logs.byDateAndHabit(dateIso, id))
        }
    }

    suspend fun updateMedSlot(
        slotId: String,
        hour: Int,
        minute: Int,
        sceneTag: MedSceneTag,
        items: List<Pair<String, String>>,
    ) = mutate {
        require(hour in 0..23 && minute in 0..59)
        val cleaned = items.mapNotNull { (n, d) ->
            val name = n.trim()
            if (name.isEmpty()) null else name to d.trim()
        }
        require(cleaned.isNotEmpty()) { "Medication items cannot be empty" }
        val med = requireNotNull(meta.findPreset(HabitPresetType.MEDICATION)) { "Medication widget is missing" }
        db.withTransaction {
            val existing = meds.slotsWithItems(med.habitId).firstOrNull { it.slot.id == slotId }
                ?: error("Unknown medication slot $slotId")
            meds.upsertSlot(existing.slot.copy(hour = hour, minute = minute, sceneTag = sceneTag))
            meds.deleteItems(slotId)
            meds.insertItems(cleaned.map { (name, dose) -> MedSlotItemEntity(newId(), slotId, name, dose) })
        }
    }

    suspend fun updateMedSlot(
        slotId: String,
        hour: Int,
        minute: Int,
        sceneTag: MedSceneTag,
        itemsText: String,
    ) = updateMedSlot(
        slotId = slotId,
        hour = hour,
        minute = minute,
        sceneTag = sceneTag,
        items = parseMedItemsText(itemsText).map { it.medName to it.doseText },
    )

    suspend fun importLoopDatabase(sourceFile: File) = mutate {
        sync.markAllPending()
        loop.importLoopDb(sourceFile)
    }

    suspend fun exportLoopDatabase(destFile: File) = mutate { loop.exportLoopDb(destFile) }

    private suspend fun readExtensions(today: LocalDate): HabitExtensions = db.withTransaction {
        HabitExtensions(
            meta = meta.all().associateBy(HabitMetaExtEntity::habitId),
            medSlots = meds.allSlotsWithItems(),
            todayLogs = logs.byDate(today.toString()).groupBy(HabitEntryLogEntity::habitId),
            workoutLinks = links.all().associateBy(HabitWorkoutLinkEntity::habitId),
            templateNames = training.templates().associate { it.id to it.name },
            completedSessions = training.completedSessions().map {
                WorkoutSession(it.id, it.title, it.startedAtMs, it.templateId, it.splitShort, it.finishedAtMs)
            },
        )
    }

    private suspend fun writeMedicationSlot(
        habitId: Long,
        hour: Int,
        minute: Int,
        sceneTag: MedSceneTag,
        items: List<MedItemInput>,
        slotId: String? = null,
    ): String {
        val slots = meds.slotsWithItems(habitId)
        val atTime = slots.firstOrNull { it.slot.hour == hour && it.slot.minute == minute }
        val current = if (slotId == null) atTime else {
            require(atTime == null || atTime.slot.id == slotId) { "Another medication slot uses that time" }
            requireNotNull(slots.firstOrNull { it.slot.id == slotId }) { "Unknown medication slot $slotId" }
        }
        val id = current?.slot?.id ?: newId()
        val merged = if (slotId == null && current != null) {
            val existing = current.items.sortedBy { it.sortOrder }.map { MedItemInput(it.medName, it.doseText) }
            (existing + items).distinct()
        } else {
            items.distinct()
        }
        meds.upsertSlot(MedScheduleSlotEntity(id, habitId, hour, minute, sceneTag, current?.slot?.enabled ?: true))
        meds.deleteItems(id)
        meds.insertItems(merged.mapIndexed { index, item -> MedSlotItemEntity(newId(), id, item.medName, item.doseText, index) })
        return id
    }

    private suspend fun markWaterSync(habitId: Long, dateIso: String) {
        val value = logs.byDateAndHabit(dateIso, habitId).sumOf(HabitEntryLogEntity::amount)
        toStoredValue(value)
        sync.mark(HabitDailySyncEntity(habitId, dateIso, value))
    }

    private suspend fun markMedicationSync(habitId: Long, dateIso: String, entries: List<HabitEntryLogEntity>) {
        val slots = meds.slotsWithItems(habitId).map { it.toDomain() }
        val rate = MedicationMapper.dailyCompletionRate(slots, entries.mapNotNull(HabitEntryLogEntity::slotId))
        val value = MedicationMapper.toLoopNumericalValue(rate) / 1000.0
        sync.mark(HabitDailySyncEntity(habitId, dateIso, value))
    }

    private suspend fun recoverWrites() {
        discardIncompleteCreations(recovery.creations().map { it.uuid })
        for (config in recovery.configs()) {
            config.targetValue?.let { loop.updateNumericalTarget(config.habitId, it) }
            config.weeklyFrequency?.let { loop.updateWeeklyFrequency(config.habitId, it) }
            config.archived?.let { loop.setArchived(config.habitId, it) }
            recovery.deleteConfig(config.habitId)
        }
        val pendingWorkoutChecks = mutableListOf<HabitDailySyncEntity>()
        for (entry in sync.pending()) {
            if (meta.find(entry.habitId)?.presetType == HabitPresetType.WORKOUT_LINK) {
                pendingWorkoutChecks.add(entry)
                continue
            }
            loop.setNumericalValue(entry.habitId, LocalDate.parse(entry.dateIso), entry.value)
            sync.mark(entry.copy(pending = false))
        }
        for ((dateIso, entries) in pendingWorkoutChecks.groupBy(HabitDailySyncEntity::dateIso)) {
            loop.markBooleanEntriesComplete(entries.mapTo(mutableSetOf(), HabitDailySyncEntity::habitId), LocalDate.parse(dateIso))
            for (entry in entries) sync.delete(entry.habitId, dateIso)
        }
    }

    private suspend fun archiveExpiredMedication(today: LocalDate) {
        val medication = meta.findPreset(HabitPresetType.MEDICATION) ?: return
        val end = medication.courseEndDateIso?.let(LocalDate::parse) ?: return
        if (end < today && !loop.isArchived(medication.habitId)) {
            loop.setArchived(medication.habitId, true)
            refreshTick.update { it + 1 }
        }
    }

    private suspend fun <T> mutate(action: suspend () -> T): T = mutex.withLock {
        // Complete paired writes even when the caller's screen leaves composition.
        withContext(NonCancellable) {
            recoverWrites()
            archiveExpiredMedication(LocalDate.now(clock))
            val result = action()
            recoverWrites()
            archiveExpiredMedication(LocalDate.now(clock))
            refreshTick.update { it + 1 }
            onDataMutated?.invoke()
            result
        }
    }

    private suspend fun <T> createWithMetadata(newHabits: Int, action: suspend (Iterator<String>) -> T): T {
        val uuids = List(newHabits) { newId().replace("-", "") }
        if (uuids.isNotEmpty()) recovery.insertCreations(uuids.map(::PendingHabitCreationEntity))
        try {
            return db.withTransaction {
                val result = action(uuids.iterator())
                if (uuids.isNotEmpty()) recovery.deleteCreations(uuids)
                result
            }
        } catch (error: Throwable) {
            runCatching { discardIncompleteCreations(uuids) }.exceptionOrNull()?.let(error::addSuppressed)
            throw error
        }
    }

    private suspend fun discardIncompleteCreations(uuids: List<String>) {
        if (uuids.isEmpty()) return
        for (uuid in uuids) {
            val id = loop.getHabitIdByUuid(uuid) ?: continue
            if (meta.find(id) == null) loop.deleteHabit(id)
        }
        recovery.deleteCreations(uuids)
    }

    private suspend fun createMedicationHabit(uuid: String): Long =
        loop.createNumericalHabit("定时用药", "%", 100.0, colorIndex = 14, uuid = uuid)

    private suspend fun createWorkoutHabit(weeklyTarget: Int, uuid: String): Long =
        loop.createBooleanHabit("力量训练", weeklyTarget, 7, colorIndex = 3, uuid = uuid)

    private fun waterMeta(id: Long, steps: List<Int>) =
        HabitMetaExtEntity(id, HabitPresetType.HYDRATION, quickStepsCsv = formatQuickStepsCsv(steps))

    private fun workoutLink(
        id: Long,
        weeklyTarget: Int,
        scope: WorkoutTriggerScope,
        templateId: String?,
        rotation: List<String>,
    ) = HabitWorkoutLinkEntity(id, weeklyTarget, scope, templateId, rotation.distinct().joinToString(","))

    private fun minuteClock(): Flow<ZonedDateTime> = flow {
        while (true) {
            emit(ZonedDateTime.now(clock))
            delay(60_000 - Math.floorMod(clock.millis(), 60_000L))
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()

    companion object {
        @Volatile
        private var instance: HabitSystemRepository? = null

        fun getInstance(context: Context): HabitSystemRepository = instance ?: synchronized(this) {
            val appContext = context.applicationContext
            instance ?: HabitSystemRepository(
                UHabitsStore(appContext),
                LoopLogExtDatabase.getInstance(appContext),
                Clock.systemDefaultZone(),
                onDataMutated = { com.wtiaw.looplog.widget.LoopLogWidgetRefresher.refreshAll(appContext) },
            ).also { instance = it }
        }
    }
}
