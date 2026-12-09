package com.wtiaw.looplog.data

import java.math.BigDecimal

fun parseQuickStepsCsv(csv: String?): List<Double> =
    csv.orEmpty().split(',').mapNotNull { it.trim().toDoubleOrNull() }
        .filter { it.isFinite() && it > 0 }

fun formatQuickStepsCsv(steps: Iterable<Number>): String = steps.joinToString(",") { step ->
    val value = step.toDouble()
    require(value.isFinite() && value > 0)
    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
}

data class MedItemInput(val medName: String, val doseText: String)

private val medItemSeparator = Regex("[+＋\r\n]+")
private val medNameAndDose = Regex("""^(.+?)\s+([0-9０-９¼½¾一二三四五六七八九十半].*)$""")

fun parseMedItemsText(text: String): List<MedItemInput> =
    text.split(medItemSeparator).map(String::trim).filter(String::isNotEmpty).map { item ->
        val parts = medNameAndDose.matchEntire(item)?.groupValues
        if (parts == null) MedItemInput(item, "") else MedItemInput(parts[1], parts[2])
    }
