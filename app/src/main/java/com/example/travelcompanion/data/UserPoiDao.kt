package com.example.travelcompanion.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Delete
import androidx.room.Query

@Dao
interface UserPoiDao {

    @Insert
    suspend fun insert(poi: UserPOI)

    @Delete
    suspend fun delete(poi: UserPOI)

    @Query("SELECT * FROM user_poi")
    suspend fun getAll(): List<UserPOI>
}
