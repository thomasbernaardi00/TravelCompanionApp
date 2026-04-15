package com.example.travelcompanion.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database( entities = [Trip::class, LocationPoint::class, GeofenceEvent::class, Foto::class, Note::class, UserPOI::class], version = 13, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun tripDao(): TripDao
    abstract fun locationDao(): LocationDao
    abstract fun fotoDao(): FotoDao
    abstract fun noteDao(): NoteDao
    abstract fun geofenceEventDao(): GeofenceEventDao
    abstract fun userPoiDao(): UserPoiDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "travel_db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}