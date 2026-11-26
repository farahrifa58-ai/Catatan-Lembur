package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object OvertimeTimeUtils {
    private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val indoLocale = Locale.forLanguageTag("id-ID")
    private val dayNamesId = arrayOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
    private val monthNamesShortId = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )
    private val monthNamesFullId = arrayOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val WEB_PORTAL_BASE =
        "https://ais-pre-gcfvkqlpaabccsloz3xbro-79309788941.asia-northeast1.run.app"

    data class DurationResult(
        val durationMinutes: Int,
        val overnight: Boolean
    )

    /**
     * Accurately calculates overtime duration between startTime (HH:mm) and endTime (HH:mm).
     * Automatically handles cross-midnight shifts (e.g. 22:00 -> 02:00 = 240 min, overnight = true).
     */
    fun calculateDuration(startTime: String, endTime: String): DurationResult {
        val startMin = parseTimeToMinutes(startTime) ?: return DurationResult(0, false)
        val endMin = parseTimeToMinutes(endTime) ?: return DurationResult(0, false)
        return if (endMin > startMin) {
            DurationResult(durationMinutes = endMin - startMin, overnight = false)
        } else {
            // Crosses midnight (including exact 24h if equal)
            val diff = (24 * 60 - startMin) + endMin
            DurationResult(durationMinutes = diff.coerceIn(1, 1440), overnight = true)
        }
    }

    fun parseTimeToMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun formatTime(hour: Int, minute: Int): String {
        return String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    }

    fun formatDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "$hours jam $mins mnt"
            hours > 0 -> "$hours jam"
            mins > 0 -> "$mins mnt"
            else -> "0 jam"
        }
    }

    fun formatDurationCompact(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val hours = safe / 60
        val mins = safe % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}j ${mins}m"
            hours > 0 -> "${hours} jam"
            mins > 0 -> "${mins} mnt"
            else -> "0 jam"
        }
    }

    fun formatDecimalHours(minutes: Int): String {
        val hrs = minutes.coerceAtLeast(0) / 60.0
        return String.format(Locale.US, "%.2f", hrs)
    }

    /**
     * Proportionally calculates overtime pay for hours and minutes (e.g. 30 min = 0.5 * hourlyRate).
     */
    fun calculateOvertimePay(durationMinutes: Int, hourlyRate: Long): Long {
        if (durationMinutes <= 0 || hourlyRate <= 0L) return 0L
        return Math.round((durationMinutes / 60.0) * hourlyRate)
    }

    /**
     * Formats integer Rupiah amount with Indonesian dot thousands separator (e.g., "Rp 180.000").
     */
    fun formatRupiah(amount: Long): String {
        val safe = amount.coerceAtLeast(0L)
        val digits = safe.toString()
        val sb = StringBuilder()
        val len = digits.length
        for (i in 0 until len) {
            sb.append(digits[i])
            val remaining = len - 1 - i
            if (remaining > 0 && remaining % 3 == 0) {
                sb.append('.')
            }
        }
        return "Rp $sb"
    }

    fun todayIso(): String = formatCalendarIso(Calendar.getInstance())

    fun daysAgoIso(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return formatCalendarIso(cal)
    }

    fun currentYearMonth(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun recentYearMonths(count: Int = 12): List<String> {
        val result = mutableListOf<String>()
        val cal = Calendar.getInstance()
        repeat(count) {
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            result.add(String.format(Locale.US, "%04d-%02d", year, month))
            cal.add(Calendar.MONTH, -1)
        }
        return result
    }

    fun formatYearMonthIndonesian(yearMonth: String): String {
        val parts = yearMonth.split("-")
        if (parts.size != 2) return yearMonth
        val year = parts[0].toIntOrNull() ?: return yearMonth
        val month = parts[1].toIntOrNull() ?: return yearMonth
        if (month !in 1..12) return yearMonth
        return "${monthNamesFullId[month - 1]} $year"
    }

    fun formatDateIndonesian(dateIso: String): String {
        val cal = parseIsoToCalendar(dateIso) ?: return dateIso
        val dayOfWeek = dayNamesId[(cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = monthNamesShortId[cal.get(Calendar.MONTH).coerceIn(0, 11)]
        val year = cal.get(Calendar.YEAR)
        return "$dayOfWeek, $day $month $year"
    }

    fun formatDateMillisToIso(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return formatCalendarIso(cal)
    }

    fun parseIsoToMillis(dateIso: String): Long {
        return parseIsoToCalendar(dateIso)?.timeInMillis ?: System.currentTimeMillis()
    }

    fun isDateInCurrentWeek(dateIso: String, now: Calendar = Calendar.getInstance()): Boolean {
        val target = parseIsoToCalendar(dateIso) ?: return false
        val weekStart = (now.clone() as Calendar).apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val dow = get(Calendar.DAY_OF_WEEK)
            val diffToMonday = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
            add(Calendar.DAY_OF_MONTH, diffToMonday)
        }
        val weekEnd = (weekStart.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 7)
        }
        return !target.before(weekStart) && target.before(weekEnd)
    }

    fun isDateInCurrentMonth(dateIso: String, now: Calendar = Calendar.getInstance()): Boolean {
        val target = parseIsoToCalendar(dateIso) ?: return false
        return target.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            target.get(Calendar.MONTH) == now.get(Calendar.MONTH)
    }

    fun isDateInCurrentYear(dateIso: String, now: Calendar = Calendar.getInstance()): Boolean {
        val target = parseIsoToCalendar(dateIso) ?: return false
        return target.get(Calendar.YEAR) == now.get(Calendar.YEAR)
    }

    fun isDateInYearMonth(dateIso: String, yearMonth: String): Boolean {
        return dateIso.startsWith("$yearMonth-")
    }

    fun generateJoinCode(): String {
        val random = SecureRandom()
        val suffix = buildString {
            repeat(6) {
                append(CODE_CHARS[random.nextInt(CODE_CHARS.length)])
            }
        }
        return "LMB-$suffix"
    }

    fun generateId(prefix: String): String {
        val random = SecureRandom()
        val suffix = buildString {
            repeat(10) {
                append(CODE_CHARS[random.nextInt(CODE_CHARS.length)].lowercaseChar())
            }
        }
        return "${prefix}_$suffix"
    }

    fun buildWebPortalUrl(joinCode: String): String {
        return "$WEB_PORTAL_BASE/?code=${joinCode.trim().uppercase(Locale.US)}"
    }

    fun sha256Hex(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(trimmed.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun formatCalendarIso(cal: Calendar): String {
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    private fun parseIsoToCalendar(dateIso: String): Calendar? {
        val parts = dateIso.trim().split("-")
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun currentTimestampReadable(): String {
        val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", indoLocale)
        return fmt.format(Date())
    }
}
