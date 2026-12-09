package com.wtiaw.looplog.data

import com.wtiaw.looplog.data.uhabits.mapEntryToCellStatus
import com.wtiaw.looplog.data.uhabits.toLoopLocalDate
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TimeZone
import org.isoron.uhabits.core.models.Entry
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitDataMappersTest {
    private val date = LocalDate.of(2024, 2, 29)

    @Test
    fun manualCheckIsDoneForTodayAndPast() {
        assertStatus(Entry.YES_MANUAL, HabitCellStatus.DONE, HabitCellStatus.DONE)
    }

    @Test
    fun autoChecksAndSkipsAreRestDays() {
        assertStatus(Entry.YES_AUTO, HabitCellStatus.REST, HabitCellStatus.REST)
        assertStatus(Entry.SKIP, HabitCellStatus.REST, HabitCellStatus.REST)
    }

    @Test
    fun missingOrNegativeChecksAreTodoTodayAndMissedInThePast() {
        assertStatus(Entry.NO, HabitCellStatus.TODAY_TODO, HabitCellStatus.MISSED)
        assertStatus(Entry.UNKNOWN, HabitCellStatus.TODAY_TODO, HabitCellStatus.MISSED)
    }

    @Test
    fun quickStepsRoundTripWholeAndFractionalValues() {
        val csv = formatQuickStepsCsv(listOf(200, 300, 500, 0.25))
        assertEquals("200,300,500,0.25", csv)
        assertEquals(listOf(200.0, 300.0, 500.0, 0.25), parseQuickStepsCsv(csv))
    }

    @Test
    fun quickStepParserSkipsInvalidAndNonpositiveValues() {
        assertEquals(listOf(200.0, 0.5), parseQuickStepsCsv(" 200, invalid,, -1, NaN, Infinity, 0, 0.5 "))
        assertEquals(emptyList<Double>(), parseQuickStepsCsv(null))
    }

    @Test
    fun medicationTextKeepsMultipleMedicinesTogetherForOneSlot() {
        assertEquals(
            listOf(MedItemInput("鱼油", "2粒"), MedItemInput("镁", "1片")),
            parseMedItemsText(" 鱼油 2粒 + 镁 1片 "),
        )
    }

    @Test
    fun medicationTextPreservesSpacesInNamesAndOptionalDoseUnits() {
        assertEquals(
            listOf(MedItemInput("Vitamin D3", "2 capsules"), MedItemInput("维C", "")),
            parseMedItemsText("Vitamin D3 2 capsules ＋\n维C"),
        )
    }

    @Test
    fun conversionPreservesCalendarDateAcrossLeapDaysDstAndTheLoopEpoch() {
        val dates = listOf(
            LocalDate.of(1999, 12, 31),
            LocalDate.of(2000, 1, 1),
            date,
            LocalDate.of(2026, 3, 8),
            LocalDate.of(2026, 11, 1),
        )
        val previousZone = TimeZone.getDefault()
        try {
            for (zone in listOf("Pacific/Kiritimati", "America/Los_Angeles")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                dates.forEach { expected ->
                    val loopDate = toLoopLocalDate(expected)
                    assertEquals(expected, LocalDate.of(loopDate.year, loopDate.month, loopDate.day))
                    assertEquals(expected.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), loopDate.unixTime)
                }
            }
        } finally {
            TimeZone.setDefault(previousZone)
        }
    }

    private fun assertStatus(value: Int, today: HabitCellStatus, past: HabitCellStatus) {
        val entry = Entry(toLoopLocalDate(date), value)
        assertEquals(today, mapEntryToCellStatus(entry, isToday = true))
        assertEquals(past, mapEntryToCellStatus(entry, isToday = false))
    }
}
