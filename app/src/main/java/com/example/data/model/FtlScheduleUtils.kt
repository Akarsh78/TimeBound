package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Validated, timezone-aware pickup/delivery schedule result.
 */
data class ValidatedFtlSchedule(
    val pickupDate: String,
    val pickupTime: String,
    val pickupDateTimeIso: String,
    val pickupEpochMs: Long,
    val deliveryDate: String,
    val deliveryTime: String,
    val deliveryDateTimeIso: String,
    val deliveryEpochMs: Long,
    val timeZoneId: String
)

/**
 * Strict, API-24-safe date/time formatting and validation helper for FTL bookings.
 * Stores dates and times separately from booking creation time in a consistent
 * timezone-aware ISO-8601 format (e.g., 2027-01-15T09:30:00+05:30).
 */
object FtlScheduleUtils {

    private const val DATE_PATTERN = "yyyy-MM-dd"
    private const val TIME_PATTERN = "HH:mm"

    fun defaultTimeZone(): TimeZone = TimeZone.getDefault()

    fun formatDate(epochMs: Long, tz: TimeZone = defaultTimeZone()): String {
        val sdf = SimpleDateFormat(DATE_PATTERN, Locale.US).apply {
            timeZone = tz
            isLenient = false
        }
        return sdf.format(Date(epochMs))
    }

    fun formatTime(hourOfDay: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hourOfDay.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun formatIsoWithOffset(epochMs: Long, tz: TimeZone = defaultTimeZone()): String {
        val base = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = tz
        }.format(Date(epochMs))
        val offsetMillis = tz.getOffset(epochMs)
        if (offsetMillis == 0) return "${base}Z"
        val sign = if (offsetMillis >= 0) "+" else "-"
        val absMinutes = Math.abs(offsetMillis) / 60_000
        val hrs = absMinutes / 60
        val mins = absMinutes % 60
        return String.format(Locale.US, "%s%s%02d:%02d", base, sign, hrs, mins)
    }

    fun parseLocalDateTimeEpochMs(
        dateStr: String,
        timeStr: String,
        tz: TimeZone = defaultTimeZone()
    ): Long? {
        val cleanDate = dateStr.trim()
        val cleanTime = timeStr.trim()
        if (!cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return null
        if (!cleanTime.matches(Regex("^\\d{2}:\\d{2}$"))) return null
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                timeZone = tz
                isLenient = false
            }
            sdf.parse("$cleanDate $cleanTime")?.time
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Validates pickup & delivery date/time against strict FTL business rules:
     * 1. Both pickup date and pickup time are mandatory.
     * 2. Both delivery/unloading date and time are mandatory.
     * 3. Pickup date/time cannot be in the past (5-minute clock grace buffer).
     * 4. Delivery/unloading date/time must be strictly after pickup date/time.
     */
    fun validatePickupAndDelivery(
        pickupDate: String,
        pickupTime: String,
        deliveryDate: String,
        deliveryTime: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        tz: TimeZone = defaultTimeZone(),
        minLeadBufferMs: Long = -5 * 60_000L
    ): Result<ValidatedFtlSchedule> {
        val pDate = pickupDate.trim()
        val pTime = pickupTime.trim()
        val dDate = deliveryDate.trim()
        val dTime = deliveryTime.trim()

        if (pDate.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pickup / loading date is mandatory."))
        }
        if (pTime.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pickup / loading time is mandatory."))
        }
        if (dDate.isEmpty()) {
            return Result.failure(IllegalArgumentException("Unloading / delivery date is mandatory."))
        }
        if (dTime.isEmpty()) {
            return Result.failure(IllegalArgumentException("Unloading / delivery time is mandatory."))
        }

        val pickupMs = parseLocalDateTimeEpochMs(pDate, pTime, tz)
            ?: return Result.failure(IllegalArgumentException("Invalid pickup date or time format. Use date & time pickers."))
        val deliveryMs = parseLocalDateTimeEpochMs(dDate, dTime, tz)
            ?: return Result.failure(IllegalArgumentException("Invalid delivery date or time format. Use date & time pickers."))

        if (pickupMs < nowEpochMs + minLeadBufferMs) {
            return Result.failure(IllegalArgumentException("Pickup date and time cannot be in the past."))
        }
        if (deliveryMs <= pickupMs) {
            return Result.failure(IllegalArgumentException("Delivery date and time must be after pickup date and time."))
        }

        return Result.success(
            ValidatedFtlSchedule(
                pickupDate = pDate,
                pickupTime = pTime,
                pickupDateTimeIso = formatIsoWithOffset(pickupMs, tz),
                pickupEpochMs = pickupMs,
                deliveryDate = dDate,
                deliveryTime = dTime,
                deliveryDateTimeIso = formatIsoWithOffset(deliveryMs, tz),
                deliveryEpochMs = deliveryMs,
                timeZoneId = tz.id
            )
        )
    }

    /**
     * Converts YYYY-MM-DD + HH:mm into a readable string like "15 Jan 2027, 09:30 AM".
     */
    fun formatDisplayDateTime(
        dateStr: String,
        timeStr: String,
        tz: TimeZone = defaultTimeZone()
    ): String {
        val ms = parseLocalDateTimeEpochMs(dateStr, timeStr, tz)
        if (ms != null) {
            return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).apply {
                timeZone = tz
            }.format(Date(ms))
        }
        return listOf(dateStr.trim(), timeStr.trim()).filter { it.isNotEmpty() }.joinToString(" • ")
    }

    fun isSameLocalDay(epochMs: Long, referenceEpochMs: Long, tz: TimeZone = defaultTimeZone()): Boolean {
        val c1 = Calendar.getInstance(tz).apply { timeInMillis = epochMs }
        val c2 = Calendar.getInstance(tz).apply { timeInMillis = referenceEpochMs }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }

    /**
     * Maps a UTC-midnight date millis returned by Material 3 DatePickerState into local YYYY-MM-DD.
     */
    fun formatDateFromPickerUtcMillis(utcMillis: Long): String {
        val sdf = SimpleDateFormat(DATE_PATTERN, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(utcMillis))
    }

    fun todayUtcMidnightMillis(tz: TimeZone = defaultTimeZone()): Long {
        val cal = Calendar.getInstance(tz)
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
        }
        return utc.timeInMillis
    }
}
