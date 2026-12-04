package com.ctrexler.lifecalendarai.util

import com.ctrexler.lifecalendarai.model.ZoomGranularity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class TimeTick(
    val epochMillis: Long,
    val label: String,
    val subLabel: String? = null,
    val isMajor: Boolean = false,
)

object TimeScale {
    const val MILLIS_PER_DAY = 86_400_000.0
    const val MIN_PIXELS_PER_DAY = 0.08f
    const val MAX_PIXELS_PER_DAY = 28_800f

    private val zone: ZoneId get() = ZoneId.systemDefault()

    private val monthFmt = DateTimeFormatter.ofPattern("MMM")
    private val monthYearFmt = DateTimeFormatter.ofPattern("MMM yyyy")
    private val dayFmt = DateTimeFormatter.ofPattern("MMM d")
    private val dayFullFmt = DateTimeFormatter.ofPattern("MMM d, yyyy")
    private val hourFmt = DateTimeFormatter.ofPattern("h a")
    private val minuteFmt = DateTimeFormatter.ofPattern("h:mm a")
    private val fullDateTimeFmt = DateTimeFormatter.ofPattern("MMM d, yyyy • h:mm a")

    fun granularityFor(pixelsPerDay: Float): ZoomGranularity = when {
        pixelsPerDay < 1.5f -> ZoomGranularity.YEAR
        pixelsPerDay < 18f -> ZoomGranularity.MONTH
        pixelsPerDay < 180f -> ZoomGranularity.DAY
        pixelsPerDay < 1800f -> ZoomGranularity.HOUR
        else -> ZoomGranularity.MINUTE
    }

    fun epochToY(
        epochMillis: Long,
        centerEpochMillis: Long,
        pixelsPerDay: Float,
        viewportHeightPx: Float,
    ): Float {
        val pixelsPerMillis = pixelsPerDay / MILLIS_PER_DAY
        return ((viewportHeightPx / 2.0) + (epochMillis - centerEpochMillis) * pixelsPerMillis).toFloat()
    }

    fun yToEpoch(
        y: Float,
        centerEpochMillis: Long,
        pixelsPerDay: Float,
        viewportHeightPx: Float,
    ): Long {
        val pixelsPerMillis = pixelsPerDay / MILLIS_PER_DAY
        return centerEpochMillis + ((y - viewportHeightPx / 2.0) / pixelsPerMillis).toLong()
    }

    fun formatAge(
        atEpochMillis: Long,
        birthDateEpochMillis: Long?,
        granularity: ZoomGranularity,
    ): String? {
        if (birthDateEpochMillis == null || atEpochMillis < birthDateEpochMillis) return null
        val birthDate = Instant.ofEpochMilli(birthDateEpochMillis).atZone(zone).toLocalDate()
        val atDate = Instant.ofEpochMilli(atEpochMillis).atZone(zone).toLocalDate()
        if (atDate.isBefore(birthDate)) return null
        val period = Period.between(birthDate, atDate)
        return when (granularity) {
            ZoomGranularity.YEAR -> "Age ${period.years}"
            ZoomGranularity.MONTH -> "${period.years}y ${period.months}m"
            ZoomGranularity.DAY,
            ZoomGranularity.HOUR,
            ZoomGranularity.MINUTE -> "${period.years}y ${period.months}m ${period.days}d"
        }
    }

    fun formatEventDate(epochMillis: Long, granularity: ZoomGranularity): String {
        val dt = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDateTime()
        return when (granularity) {
            ZoomGranularity.YEAR,
            ZoomGranularity.MONTH,
            ZoomGranularity.DAY -> dt.format(dayFullFmt)
            ZoomGranularity.HOUR,
            ZoomGranularity.MINUTE -> dt.format(fullDateTimeFmt)
        }
    }

    fun formatDateRange(startMillis: Long, endMillis: Long?, granularity: ZoomGranularity): String {
        val start = formatEventDate(startMillis, granularity)
        if (endMillis == null) return start
        val end = formatEventDate(endMillis, granularity)
        return "$start → $end"
    }

    fun formatFullDateTime(epochMillis: Long): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDateTime().format(fullDateTimeFmt)
    }

    fun generateTicks(
        visibleStartMillis: Long,
        visibleEndMillis: Long,
        granularity: ZoomGranularity,
        pixelsPerDay: Float,
    ): List<TimeTick> {
        if (visibleEndMillis <= visibleStartMillis) return emptyList()
        val startDt = Instant.ofEpochMilli(visibleStartMillis).atZone(zone).toLocalDateTime()
        val endDt = Instant.ofEpochMilli(visibleEndMillis).atZone(zone).toLocalDateTime()
        val ticks = mutableListOf<TimeTick>()
        val maxTicks = 120

        when (granularity) {
            ZoomGranularity.YEAR -> {
                val stepYears = when {
                    pixelsPerDay < 0.14f -> 5L
                    pixelsPerDay < 0.25f -> 2L
                    else -> 1L
                }
                val startYear = (startDt.year / stepYears) * stepYears
                var cursor = LocalDate.of(startYear.toInt().coerceAtLeast(1900), 1, 1).atStartOfDay()
                while (!cursor.isAfter(endDt) && ticks.size < maxTicks) {
                    val millis = cursor.atZone(zone).toInstant().toEpochMilli()
                    if (millis >= visibleStartMillis - 366L * 86_400_000L) {
                        ticks.add(
                            TimeTick(
                                epochMillis = millis,
                                label = cursor.year.toString(),
                                isMajor = cursor.year % 5 == 0,
                            ),
                        )
                    }
                    cursor = cursor.plusYears(stepYears)
                }
            }

            ZoomGranularity.MONTH -> {
                val stepMonths = if (pixelsPerDay < 2.2f) 3L else 1L
                var cursor = LocalDate.of(startDt.year, startDt.monthValue, 1).atStartOfDay()
                while (!cursor.isAfter(endDt) && ticks.size < maxTicks) {
                    val millis = cursor.atZone(zone).toInstant().toEpochMilli()
                    val isJan = cursor.monthValue == 1
                    ticks.add(
                        TimeTick(
                            epochMillis = millis,
                            label = if (isJan) cursor.format(monthYearFmt) else cursor.format(monthFmt),
                            isMajor = isJan,
                        ),
                    )
                    cursor = cursor.plusMonths(stepMonths)
                }
            }

            ZoomGranularity.DAY -> {
                val stepDays = when {
                    pixelsPerDay < 28f -> 7L
                    pixelsPerDay < 44f -> 2L
                    else -> 1L
                }
                var cursor = startDt.toLocalDate().atStartOfDay()
                while (!cursor.isAfter(endDt) && ticks.size < maxTicks) {
                    val millis = cursor.atZone(zone).toInstant().toEpochMilli()
                    val isMonthStart = cursor.dayOfMonth == 1
                    ticks.add(
                        TimeTick(
                            epochMillis = millis,
                            label = if (isMonthStart) cursor.format(dayFullFmt) else cursor.format(dayFmt),
                            isMajor = isMonthStart,
                        ),
                    )
                    cursor = cursor.plusDays(stepDays)
                }
            }

            ZoomGranularity.HOUR -> {
                val stepHours = when {
                    pixelsPerDay < 300f -> 6L
                    pixelsPerDay < 600f -> 3L
                    else -> 1L
                }
                var cursor = startDt.truncatedTo(ChronoUnit.HOURS)
                val alignedHour = (cursor.hour / stepHours) * stepHours
                cursor = cursor.withHour(alignedHour.toInt())
                while (!cursor.isAfter(endDt) && ticks.size < maxTicks) {
                    val millis = cursor.atZone(zone).toInstant().toEpochMilli()
                    val isMidnight = cursor.hour == 0
                    ticks.add(
                        TimeTick(
                            epochMillis = millis,
                            label = cursor.format(hourFmt),
                            subLabel = if (isMidnight) cursor.format(dayFmt) else null,
                            isMajor = isMidnight,
                        ),
                    )
                    cursor = cursor.plusHours(stepHours)
                }
            }

            ZoomGranularity.MINUTE -> {
                val stepMinutes = when {
                    pixelsPerDay < 3600f -> 30L
                    pixelsPerDay < 7200f -> 15L
                    pixelsPerDay < 14400f -> 5L
                    else -> 1L
                }
                var cursor = startDt.truncatedTo(ChronoUnit.MINUTES)
                val alignedMin = (cursor.minute / stepMinutes) * stepMinutes
                cursor = cursor.withMinute(alignedMin.toInt())
                while (!cursor.isAfter(endDt) && ticks.size < maxTicks) {
                    val millis = cursor.atZone(zone).toInstant().toEpochMilli()
                    val isHour = cursor.minute == 0
                    ticks.add(
                        TimeTick(
                            epochMillis = millis,
                            label = cursor.format(minuteFmt),
                            subLabel = if (isHour && cursor.hour == 0) cursor.format(dayFmt) else null,
                            isMajor = isHour,
                        ),
                    )
                    cursor = cursor.plusMinutes(stepMinutes)
                }
            }
        }
        return ticks
    }
}
