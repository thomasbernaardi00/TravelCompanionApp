package com.example.travelcompanion.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface GeofenceEventDao {

    @Insert
    suspend fun insert(event: GeofenceEvent)

    @Query("SELECT * FROM geofence_events ORDER BY timestamp DESC")
    suspend fun getAllEvents(): List<GeofenceEvent>

    @Query(""" SELECT * FROM geofence_events WHERE poiId = :poiId ORDER BY timestamp DESC LIMIT 1 """)
    suspend fun getLastEventForPoi(poiId: String): GeofenceEvent?
}