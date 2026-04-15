package com.example.travelcompanion.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.example.travelcompanion.NotificationHelper
import com.example.travelcompanion.data.AppDatabase
import com.example.travelcompanion.data.GeofenceEvent
import com.example.travelcompanion.data.POI_LIST
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GeofenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {

        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return

        val transition = event.geofenceTransition
        if (
            transition != Geofence.GEOFENCE_TRANSITION_ENTER &&
            transition != Geofence.GEOFENCE_TRANSITION_EXIT
        ) return

        val requestId = event.triggeringGeofences
            ?.firstOrNull()
            ?.requestId ?: return

        CoroutineScope(Dispatchers.IO).launch {

            val db = AppDatabase.getDatabase(context)


            val staticPoi = POI_LIST.find { it.id == requestId }


            val userPoi = if (staticPoi == null && requestId.startsWith("user_")) {
                val userPoiId = requestId.removePrefix("user_").toLongOrNull()
                if (userPoiId != null) {
                    db.userPoiDao().getAll().firstOrNull { it.id == userPoiId }
                } else null
            } else null

            val lastEvent = db.geofenceEventDao()
                .getLastEventForPoi(requestId)

            if (
                transition == Geofence.GEOFENCE_TRANSITION_EXIT &&
                lastEvent?.eventType != "ENTER"
            ) {

                return@launch
            }

            val poiName = when {
                staticPoi != null -> staticPoi.title
                userPoi != null -> userPoi.name
                else -> "un luogo"
            }

            val message = when (transition) {
                Geofence.GEOFENCE_TRANSITION_ENTER ->
                    "Hai raggiunto $poiName"
                Geofence.GEOFENCE_TRANSITION_EXIT ->
                    "Hai lasciato $poiName"
                else -> return@launch
            }

            db.geofenceEventDao().insert(
                GeofenceEvent(
                    poiId = requestId,
                    eventType = if (transition == Geofence.GEOFENCE_TRANSITION_ENTER) "ENTER" else "EXIT",
                    timestamp = System.currentTimeMillis()
                )
            )

            withContext(Dispatchers.Main) {
                NotificationHelper(context).showNotification(
                    title = "Luogo rilevato",
                    message = message
                )
            }


            db.geofenceEventDao().insert(
                GeofenceEvent(
                    poiId = requestId,
                    eventType = if (transition == Geofence.GEOFENCE_TRANSITION_ENTER) "ENTER" else "EXIT",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }
}