package com.wtiaw.looplog.data.uhabits

import com.wtiaw.looplog.data.HabitCellStatus
import java.time.LocalDate
import org.isoron.platform.time.LocalDate as LoopLocalDate
import org.isoron.uhabits.core.models.Entry

fun toLoopLocalDate(date: LocalDate): LoopLocalDate =
    LoopLocalDate(date.year, date.monthValue, date.dayOfMonth)

fun mapEntryToCellStatus(entry: Entry, isToday: Boolean): HabitCellStatus = when (entry.value) {
    Entry.YES_MANUAL -> HabitCellStatus.DONE
    Entry.YES_AUTO, Entry.SKIP -> HabitCellStatus.REST
    else -> if (isToday) HabitCellStatus.TODAY_TODO else HabitCellStatus.MISSED
}
