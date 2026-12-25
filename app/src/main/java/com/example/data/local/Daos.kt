package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduledStopDao {
    @Query("SELECT * FROM scheduled_stops ORDER BY arriveByMillis ASC")
    fun observeAllStops(): Flow<List<ScheduledStopEntity>>

    @Query("SELECT * FROM scheduled_stops WHERE id = :id LIMIT 1")
    suspend fun getStopById(id: Long): ScheduledStopEntity?

    @Query("SELECT * FROM scheduled_stops WHERE calendarEventId = :eventId LIMIT 1")
    suspend fun getStopByCalendarEventId(eventId: Long): ScheduledStopEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStop(stop: ScheduledStopEntity): Long

    @Update
    suspend fun updateStop(stop: ScheduledStopEntity)

    @Query("UPDATE scheduled_stops SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: Long, completed: Boolean)

    @Query("UPDATE scheduled_stops SET travelModePreference = :mode WHERE id = :id")
    suspend fun updateTravelMode(id: Long, mode: String)

    @Query("DELETE FROM scheduled_stops WHERE id = :id")
    suspend fun deleteStopById(id: Long)
}

@Dao
interface PrepChecklistDao {
    @Query("SELECT * FROM prep_checklist_items ORDER BY id ASC")
    fun observeAllItems(): Flow<List<PrepChecklistItemEntity>>

    @Query("SELECT * FROM prep_checklist_items WHERE stopId = :stopId ORDER BY id ASC")
    suspend fun getItemsForStop(stopId: Long): List<PrepChecklistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<PrepChecklistItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: PrepChecklistItemEntity): Long

    @Query("UPDATE prep_checklist_items SET isChecked = :checked WHERE id = :itemId")
    suspend fun setChecked(itemId: Long, checked: Boolean)

    @Query("DELETE FROM prep_checklist_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("DELETE FROM prep_checklist_items WHERE stopId = :stopId")
    suspend fun deleteItemsForStop(stopId: Long)
}

@Dao
interface SavedPlaceDao {
    @Query("SELECT * FROM saved_places ORDER BY name ASC")
    fun observeSavedPlaces(): Flow<List<SavedPlaceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlace(place: SavedPlaceEntity): Long

    @Query("DELETE FROM saved_places WHERE id = :id")
    suspend fun deletePlaceById(id: Long)
}
