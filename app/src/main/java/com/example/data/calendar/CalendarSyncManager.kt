package com.example.data.calendar

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.example.data.model.CalendarEventItem
import com.example.data.model.RouteMode
import com.example.data.model.ScheduledStop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.regex.Pattern

class CalendarSyncManager(private val context: Context) {

    fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun loadUpcomingEvents(daysAhead: Int = 7): List<CalendarEventItem> {
        val startCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startMillis = startCal.timeInMillis
        val endMillis = startMillis + daysAhead * 24L * 60L * 60L * 1000L
        return loadEventsInRange(startMillis, endMillis)
    }

    suspend fun loadEventsForMonth(year: Int, monthZeroIndexed: Int): List<CalendarEventItem> {
        val startCal = Calendar.getInstance().apply {
            set(year, monthZeroIndexed, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, -7)
        }
        val endCal = Calendar.getInstance().apply {
            set(year, monthZeroIndexed, 1, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
            add(Calendar.MONTH, 1)
            add(Calendar.DAY_OF_MONTH, 7)
        }
        return loadEventsInRange(startCal.timeInMillis, endCal.timeInMillis)
    }

    suspend fun loadEventsInRange(startMillis: Long, endMillis: Long): List<CalendarEventItem> {
        if (!hasCalendarPermission()) return emptyList()

        return withContext(Dispatchers.IO) {
            val events = mutableListOf<CalendarEventItem>()

            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, startMillis)
            ContentUris.appendId(builder, endMillis)

            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.DESCRIPTION,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
                CalendarContract.Instances.DISPLAY_COLOR,
                CalendarContract.Instances.ALL_DAY
            )

            try {
                context.contentResolver.query(
                    builder.build(),
                    projection,
                    null,
                    null,
                    "${CalendarContract.Instances.BEGIN} ASC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                    val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                    val locIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
                    val descIdx = cursor.getColumnIndex(CalendarContract.Instances.DESCRIPTION)
                    val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                    val endIdx = cursor.getColumnIndex(CalendarContract.Instances.END)
                    val calNameIdx = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)
                    val colorIdx = cursor.getColumnIndex(CalendarContract.Instances.DISPLAY_COLOR)
                    val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)

                    while (cursor.moveToNext()) {
                        val title = cursor.getString(titleIdx)?.trim().orEmpty()
                        if (title.isEmpty()) continue
                        val description = cursor.getString(descIdx).orEmpty()
                        events.add(
                            CalendarEventItem(
                                eventId = cursor.getLong(idIdx),
                                title = title,
                                location = cursor.getString(locIdx).orEmpty(),
                                description = description,
                                startMillis = cursor.getLong(beginIdx),
                                endMillis = cursor.getLong(endIdx),
                                calendarName = cursor.getString(calNameIdx) ?: "Calendar",
                                calendarColor = if (colorIdx >= 0) cursor.getInt(colorIdx) else 0xFF1A56DB.toInt(),
                                meetingUrl = extractUrl(description),
                                isAllDay = allDayIdx >= 0 && cursor.getInt(allDayIdx) == 1
                            )
                        )
                    }
                }
            } catch (_: SecurityException) {
                return@withContext emptyList()
            } catch (_: Exception) {
                return@withContext emptyList()
            }

            events
        }
    }

    private fun extractUrl(text: String): String {
        val matcher = URL_PATTERN.matcher(text)
        return if (matcher.find()) matcher.group().orEmpty() else ""
    }

    companion object {
        private val URL_PATTERN: Pattern = Pattern.compile("https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+")

        fun openAddToCalendar(context: Context, stop: ScheduledStop) {
            val endMillis = stop.arriveByMillis + stop.durationMinutes * 60_000L
            val description = buildString {
                if (stop.workspaceNotes.isNotBlank()) appendLine(stop.workspaceNotes)
                if (stop.meetingUrl.isNotBlank()) appendLine("Meet: ${stop.meetingUrl}")
                if (stop.documentUrl.isNotBlank()) appendLine("Doc: ${stop.documentUrl}")
            }.trim()

            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, stop.title)
                putExtra(CalendarContract.Events.EVENT_LOCATION, stop.address)
                putExtra(CalendarContract.Events.DESCRIPTION, description)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, stop.arriveByMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
                if (stop.attendeeEmail.isNotBlank()) {
                    putExtra(Intent.EXTRA_EMAIL, stop.attendeeEmail)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safeStart(context, intent, "No calendar app found")
        }

        fun openGoogleMapsNavigation(
            context: Context,
            latitude: Double,
            longitude: Double,
            label: String,
            mode: RouteMode
        ) {
            val navUri = Uri.parse("google.navigation:q=$latitude,$longitude&mode=${mode.mapsQueryMode}")
            val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(navIntent)
            } catch (_: ActivityNotFoundException) {
                val webMode = if (mode == RouteMode.WALK) "walking" else "driving"
                val webUri = Uri.parse(
                    "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude&travelmode=$webMode"
                )
                val fallback = Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                safeStart(context, fallback, "Could not open maps for $label")
            }
        }

        fun openInGoogleMaps(
            context: Context,
            latitude: Double,
            longitude: Double,
            label: String
        ) {
            val encodedLabel = Uri.encode(label)
            val geoUri = Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
            val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safeStart(context, intent, "No maps app found")
        }

        fun openUrl(context: Context, url: String) {
            val normalized = if (url.startsWith("http://") || url.startsWith("https://")) {
                url
            } else {
                "https://$url"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safeStart(context, intent, "Could not open link")
        }

        fun openEmail(context: Context, email: String, subject: String) {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:${Uri.encode(email)}")
                putExtra(Intent.EXTRA_SUBJECT, subject)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safeStart(context, intent, "No email app found")
        }

        fun shareText(context: Context, title: String, text: String) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(sendIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safeStart(context, chooser, "Could not open share menu")
        }

        private fun safeStart(context: Context, intent: Intent, fallbackMsg: String) {
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(context, fallbackMsg, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
