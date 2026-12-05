package com.prasoon.ledgerly.data.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

object DateParser {
    private val dateFormats = listOf(
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    )

    fun parseDate(dateStr: String): Long {
        for (formatter in dateFormats) {
            try {
                return LocalDate.parse(dateStr.trim(), formatter)
                    .atStartOfDay()
                    .atZone(java.time.ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            } catch (e: DateTimeParseException) {
                continue
            }
        }
        return System.currentTimeMillis() // Fallback
    }
}
