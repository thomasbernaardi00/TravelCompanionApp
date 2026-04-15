package com.example.travelcompanion.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface LocationDao {
    @Insert
    suspend fun insertLocation(point: LocationPoint)
    @Query("SELECT * FROM locations WHERE tripId = :tripId ORDER BY timestamp ASC")
    suspend fun getLocationsForTrip(tripId: Long): List<LocationPoint>
    @Query("DELETE FROM locations WHERE tripId = :tripId")
    suspend fun deleteLocationsForTrip(tripId: Long)
}