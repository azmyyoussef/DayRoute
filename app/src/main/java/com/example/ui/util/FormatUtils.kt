package com.example.ui.util

import android.text.format.DateUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
    private val shortDateFormat = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    private val dayNameFormat = SimpleDateFormat("EEE", Locale.getDefault())
    private val dayNumFormat = SimpleDateFormat("d", Locale.getDefault())

    fun formatTime(millis: Long): String = timeFormat.format(Date(millis))

    fun formatShortDate(millis: Long): String = shortDateFormat.format(Date(millis))

    fun formatDayLabel(dayOffset: Int, millis: Long): String = when (dayOffset) {
        0 -> "Today"
        1 -> "Tmrw"
        else -> dayNameFormat.format(Date(millis))
    }

    fun formatDayNumber(millis: Long): String = dayNumFormat.format(Date(millis))

    fun formatDistance(meters: Double, useMetric: Boolean): String {
        return if (useMetric) {
            if (meters < 1000) "${meters.toInt()} m"
            else String.format(Locale.getDefault(), "%.1f km", meters / 1000.0)
        } else {
            val miles = meters / 1609.344
            if (miles < 0.2) "${(meters * 3.28084).toInt()} ft"
            else String.format(Locale.getDefault(), "%.1f mi", miles)
        }
    }

    fun formatDuration(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} hr"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }

    fun formatLeaveCountdown(minutesUntilLeave: Long): String = when {
        minutesUntilLeave < -1L -> "${-minutesUntilLeave} min past"
        minutesUntilLeave <= 0L -> "Leave now"
        minutesUntilLeave < 60L -> "Leave in $minutesUntilLeave min"
        else -> {
            val hrs = minutesUntilLeave / 60
            val mins = minutesUntilLeave % 60
            if (mins == 0L) "Leave in ${hrs}h" else "Leave in ${hrs}h ${mins}m"
        }
    }

    fun isSameDay(aMillis: Long, bMillis: Long): Boolean {
        val ca = Calendar.getInstance().apply { timeInMillis = aMillis }
        val cb = Calendar.getInstance().apply { timeInMillis = bMillis }
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
    }

    fun startOfDayMillis(dayOffset: Int): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, dayOffset)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun relativeDayHeader(millis: Long): String = when {
        DateUtils.isToday(millis) -> "Today"
        DateUtils.isToday(millis - DateUtils.DAY_IN_MILLIS) -> "Tomorrow"
        else -> shortDateFormat.format(Date(millis))
    }
}
