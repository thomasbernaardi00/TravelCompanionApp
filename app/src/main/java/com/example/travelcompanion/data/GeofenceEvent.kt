package com.example.travelcompanion.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "geofence_events")
data class GeofenceEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val poiId: String,
    val eventType: String,
    val timestamp: Long
)