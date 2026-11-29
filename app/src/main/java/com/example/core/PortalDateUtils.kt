package com.example.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object PortalDateUtils {
    private val ecuadorTimeZone: TimeZone = TimeZone.getTimeZone("GMT-05:00")

    private val spanishMonths = mapOf(
        "ene" to Calendar.JANUARY,
        "feb" to Calendar.FEBRUARY,
        "mar" to Calendar.MARCH,
        "abr" to Calendar.APRIL,
        "may" to Calendar.MAY,
        "jun" to Calendar.JUNE,
        "jul" to Calendar.JULY,
        "ago" to Calendar.AUGUST,
        "sep" to Calendar.SEPTEMBER,
        "set" to Calendar.SEPTEMBER,
        "oct" to Calendar.OCTOBER,
        "nov" to Calendar.NOVEMBER,
        "dic" to Calendar.DECEMBER
    )

    /**
     * Parses Spanish portal dates in `dd-mmm-yyyy` (or `dd/mm/yyyy`, `yyyy-mm-dd`)
     * and treats the offer as valid until 23:59:59 UTC-5 of that date.
     */
    fun isOfferExpired(endDateStr: String?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (endDateStr.isNullOrBlank()) return false
        val cleaned = endDateStr.trim().lowercase(Locale.ROOT)
        val endOfDayMillis = parseEndOfDayEcuador(cleaned) ?: return false
        return nowMillis > endOfDayMillis
    }

    fun parseEndOfDayEcuador(rawDate: String): Long? {
        val text = rawDate.trim().lowercase(Locale.ROOT)
        // Pattern dd-mmm-yyyy (e.g., 25-nov-2026)
        val ddMmmYyyy = Regex("""(\d{1,2})[-/\s]([a-z]{3})[-/\s](\d{4})""").find(text)
        if (ddMmmYyyy != null) {
            val day = ddMmmYyyy.groupValues[1].toIntOrNull() ?: return null
            val monthKey = ddMmmYyyy.groupValues[2]
            val month = spanishMonths[monthKey] ?: return null
            val year = ddMmmYyyy.groupValues[3].toIntOrNull() ?: return null
            return Calendar.getInstance(ecuadorTimeZone).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
        }

        // Pattern dd/MM/yyyy or dd-MM-yyyy
        val ddMmYyyy = Regex("""(\d{1,2})[-/](\d{1,2})[-/](\d{4})""").find(text)
        if (ddMmYyyy != null) {
            val day = ddMmYyyy.groupValues[1].toIntOrNull() ?: return null
            val month = (ddMmYyyy.groupValues[2].toIntOrNull() ?: return null) - 1
            val year = ddMmYyyy.groupValues[3].toIntOrNull() ?: return null
            return Calendar.getInstance(ecuadorTimeZone).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
        }

        // Pattern yyyy-MM-dd
        val iso = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""").find(text)
        if (iso != null) {
            val year = iso.groupValues[1].toIntOrNull() ?: return null
            val month = (iso.groupValues[2].toIntOrNull() ?: return null) - 1
            val day = iso.groupValues[3].toIntOrNull() ?: return null
            return Calendar.getInstance(ecuadorTimeZone).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
        }

        return null
    }

    fun formatTimestamp(epochMillis: Long?): String {
        if (epochMillis == null || epochMillis <= 0L) return "Sin revisar"
        val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("es-EC")).apply {
            timeZone = ecuadorTimeZone
        }
        return sdf.format(epochMillis)
    }
}
