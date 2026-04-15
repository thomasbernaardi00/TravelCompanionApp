package com.example.travelcompanion.data
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Delete
import androidx.room.Update

@Dao
interface TripDao {
    @Insert
    suspend fun  insertTrip(trip: Trip)
    @Query("SELECT * FROM trips ORDER BY id DESC")
    suspend fun  getAllTrips() : List<Trip>
    @Query("SELECT * FROM trips WHERE id = :tripId")
    fun getTripById(tripId: Long): Trip?
    @Query("SELECT * FROM trips WHERE isTracking = 1 LIMIT 1")
    suspend fun getActiveTrackingTrip(): Trip?
    @Query("SELECT * FROM trips WHERE type = :type ORDER BY id DESC")
    suspend fun getTripsByType(type: String): List<Trip>
    @Update
    suspend fun updateTrip(trip: Trip)
    @Delete
    suspend fun  deleteTrip(trip: Trip)

}