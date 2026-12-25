package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.PlaceCategory
import com.example.data.model.PrepChecklistItem
import com.example.data.model.SavedPlace
import com.example.data.model.ScheduledStop
import com.example.data.model.TravelModePreference

@Entity(tableName = "scheduled_stops")
data class ScheduledStopEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val arriveByMillis: Long,
    val durationMinutes: Int,
    val travelModePreference: String,
    val bufferMinutes: Int,
    val category: String,
    val workspaceNotes: String,
    val meetingUrl: String,
    val documentUrl: String,
    val attendeeEmail: String,
    val calendarEventId: Long?,
    val isCompleted: Boolean,
    val reminderEnabled: Boolean,
    val createdAtMillis: Long
) {
    fun toDomain(): ScheduledStop = ScheduledStop(
        id = id,
        title = title,
        address = address,
        latitude = latitude,
        longitude = longitude,
        arriveByMillis = arriveByMillis,
        durationMinutes = durationMinutes,
        travelModePreference = TravelModePreference.fromName(travelModePreference),
        bufferMinutes = bufferMinutes,
        category = PlaceCategory.fromName(category),
        workspaceNotes = workspaceNotes,
        meetingUrl = meetingUrl,
        documentUrl = documentUrl,
        attendeeEmail = attendeeEmail,
        calendarEventId = calendarEventId,
        isCompleted = isCompleted,
        reminderEnabled = reminderEnabled,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(stop: ScheduledStop): ScheduledStopEntity = ScheduledStopEntity(
            id = stop.id,
            title = stop.title,
            address = stop.address,
            latitude = stop.latitude,
            longitude = stop.longitude,
            arriveByMillis = stop.arriveByMillis,
            durationMinutes = stop.durationMinutes,
            travelModePreference = stop.travelModePreference.name,
            bufferMinutes = stop.bufferMinutes,
            category = stop.category.name,
            workspaceNotes = stop.workspaceNotes,
            meetingUrl = stop.meetingUrl,
            documentUrl = stop.documentUrl,
            attendeeEmail = stop.attendeeEmail,
            calendarEventId = stop.calendarEventId,
            isCompleted = stop.isCompleted,
            reminderEnabled = stop.reminderEnabled,
            createdAtMillis = stop.createdAtMillis
        )
    }
}

@Entity(
    tableName = "prep_checklist_items",
    foreignKeys = [
        ForeignKey(
            entity = ScheduledStopEntity::class,
            parentColumns = ["id"],
            childColumns = ["stopId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("stopId")]
)
data class PrepChecklistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val stopId: Long,
    val text: String,
    val isChecked: Boolean
) {
    fun toDomain(): PrepChecklistItem = PrepChecklistItem(
        id = id,
        stopId = stopId,
        text = text,
        isChecked = isChecked
    )
}

@Entity(tableName = "saved_places")
data class SavedPlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val category: String
) {
    fun toDomain(): SavedPlace = SavedPlace(
        id = id,
        name = name,
        address = address,
        latitude = latitude,
        longitude = longitude,
        category = PlaceCategory.fromName(category)
    )

    companion object {
        fun fromDomain(place: SavedPlace): SavedPlaceEntity = SavedPlaceEntity(
            id = place.id,
            name = place.name,
            address = place.address,
            latitude = place.latitude,
            longitude = place.longitude,
            category = place.category.name
        )
    }
}
