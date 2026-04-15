package com.example.travelcompanion.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "locations")
data class LocationPoint(
        @PrimaryKey(autoGenerate = true) val id: Long = 0,
        val tripId: Long,
        val latitude: Double,
        val longitude: Double,
        val timestamp: Long = System.currentTimeMillis()
)