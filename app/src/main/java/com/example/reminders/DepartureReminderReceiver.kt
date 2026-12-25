package com.example.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.RouteMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DepartureReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DepartureReminderScheduler.ACTION_DEPARTURE_ALERT) return

        val stopId = intent.getLongExtra(DepartureReminderScheduler.EXTRA_STOP_ID, -1L)
        val title = intent.getStringExtra(DepartureReminderScheduler.EXTRA_TITLE) ?: return
        val address = intent.getStringExtra(DepartureReminderScheduler.EXTRA_ADDRESS).orEmpty()
        val lat = intent.getDoubleExtra(DepartureReminderScheduler.EXTRA_LAT, 0.0)
        val lng = intent.getDoubleExtra(DepartureReminderScheduler.EXTRA_LNG, 0.0)
        val arriveBy = intent.getLongExtra(DepartureReminderScheduler.EXTRA_ARRIVE_BY, 0L)
        val modeName = intent.getStringExtra(DepartureReminderScheduler.EXTRA_MODE)
        val mode = if (modeName == RouteMode.WALK.name) RouteMode.WALK else RouteMode.DRIVE
        val durationMin = intent.getIntExtra(DepartureReminderScheduler.EXTRA_DURATION_MIN, 10)

        ensureChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val timeFormatter = SimpleDateFormat("h:mm a", Locale.getDefault())
        val arriveText = if (arriveBy > 0L) " to arrive by ${timeFormatter.format(Date(arriveBy))}" else ""
        val modeVerb = if (mode == RouteMode.WALK) "walk" else "drive"

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DepartureReminderScheduler.EXTRA_STOP_ID, stopId)
        }
        val contentPending = PendingIntent.getActivity(
            context,
            stopId.toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val navUri = Uri.parse("google.navigation:q=$lat,$lng&mode=${mode.mapsQueryMode}")
        val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val navPending = PendingIntent.getActivity(
            context,
            (stopId + 10_000L).toInt(),
            navIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("Time to $modeVerb to $title")
            .setContentText("~$durationMin min $modeVerb$arriveText${if (address.isNotBlank()) " • $address" else ""}")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Suggested route: ${mode.label} (~$durationMin min)$arriveText." +
                        if (address.isNotBlank()) "\nDestination: $address" else ""
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(
                android.R.drawable.ic_menu_directions,
                "Start ${mode.label}",
                navPending
            )
            .build()

        NotificationManagerCompat.from(context).notify(stopId.toInt(), notification)
    }

    companion object {
        const val CHANNEL_ID = "dayroute_departure_alerts"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.channel_departure_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.channel_departure_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }
}
