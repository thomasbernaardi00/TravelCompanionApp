package com.example.travelcompanion.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "photos")
data class Foto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val uri: String
)