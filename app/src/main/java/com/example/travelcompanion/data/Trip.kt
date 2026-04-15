package com.example.travelcompanion.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class Trip (
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val destination: String,
    val date: String,
    val endDate: String? = null,
    @ColumnInfo(name = "type", defaultValue = "'Locale'")
    val type: String = "Locale",
    val note: String? = null,
    val photoUri: String? = null,

    @ColumnInfo(defaultValue = "0.0")
    val distanceKm: Float = 0f,
    @ColumnInfo(defaultValue = "0")
    val durationMs: Long = 0L,
    @ColumnInfo(defaultValue = "0")
    val isTracking: Boolean = false,
    val pausedDurationMs: Long = 0L
)