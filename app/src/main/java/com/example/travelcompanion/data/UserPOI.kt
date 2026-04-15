package com.example.travelcompanion.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_poi")
data class UserPOI(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val lat: Double,
    val lng: Double,
    val radius: Float
)