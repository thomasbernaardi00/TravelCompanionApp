package com.example.travelcompanion.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Delete


@Dao
interface FotoDao {

    @Insert
    suspend fun insertPhoto(foto: Foto)

    @Query("SELECT * FROM photos WHERE tripId = :tripId")
    suspend fun getPhotosForTrip(tripId: Long): List<Foto>

    @Delete
    suspend fun deletePhoto(foto: Foto)
}