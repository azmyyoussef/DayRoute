package com.example.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.model.RouteMode
import com.example.data.model.ScheduledStop

class DepartureReminderScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleReminder(
        stop: ScheduledStop,
        leaveByMillis: Long,
        recommendedMode: RouteMode,
        durationMinutes: Int
    ) {
        if (!stop.reminderEnabled || stop.isCompleted) {
            cancelReminder(stop.id)
            return
        }
        val now = System.currentTimeMillis()
        if (leaveByMillis <= now - 5 * 60_000L) {
            cancelReminder(stop.id)
            return
        }

        val triggerAt = leaveByMillis.coerceAtLeast(now + 2_000L)
        val intent = Intent(context, DepartureReminderReceiver::class.java).apply {
            action = ACTION_DEPARTURE_ALERT
            putExtra(EXTRA_STOP_ID, stop.id)
            putExtra(EXTRA_TITLE, stop.title)
            putExtra(EXTRA_ADDRESS, stop.address)
            putExtra(EXTRA_LAT, stop.latitude)
            putExtra(EXTRA_LNG, stop.longitude)
            putExtra(EXTRA_ARRIVE_BY, stop.arriveByMillis)
            putExtra(EXTRA_MODE, recommendedMode.name)
            putExtra(EXTRA_DURATION_MIN, durationMinutes)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            stop.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pending
            )
        } catch (_: SecurityException) {
            // Safe fallback if system restricts alarm scheduling
        }
    }

    fun cancelReminder(stopId: Long) {
        val intent = Intent(context, DepartureReminderReceiver::class.java).apply {
            action = ACTION_DEPARTURE_ALERT
        }
        val pending = PendingIntent.getBroadcast(
            context,
            stopId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }

    companion object {
        const val ACTION_DEPARTURE_ALERT = "com.example.dayroute.ACTION_DEPARTURE_ALERT"
        const val EXTRA_STOP_ID = "extra_stop_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_LAT = "extra_lat"
        const val EXTRA_LNG = "extra_lng"
        const val EXTRA_ARRIVE_BY = "extra_arrive_by"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_DURATION_MIN = "extra_duration_min"
    }
}
