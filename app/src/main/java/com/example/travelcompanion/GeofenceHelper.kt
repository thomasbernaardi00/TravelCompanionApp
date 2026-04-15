package com.example.travelcompanion.geofence

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.LocationServices


class GeofenceHelper(private val context: Context) {

    private val geofencingClient: GeofencingClient =
        LocationServices.getGeofencingClient(context)

    private val pendingIntent: PendingIntent by lazy {
        val intent = Intent(context, GeofenceReceiver::class.java)
        PendingIntent.getBroadcast(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }

    fun createGeofenceList(
        poiList: List<com.example.travelcompanion.data.POI>
    ): List<Geofence> {
        return poiList.map { poi ->
            Geofence.Builder()
                .setRequestId(poi.id)
                .setCircularRegion(poi.lat, poi.lng, poi.radius)
                .setTransitionTypes(
                    Geofence.GEOFENCE_TRANSITION_ENTER or
                            Geofence.GEOFENCE_TRANSITION_EXIT
                )
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .build()
        }
    }

    private fun createGeofencingRequest(geofences: List<Geofence>): GeofencingRequest {
        return GeofencingRequest.Builder()
            .setInitialTrigger(
                GeofencingRequest.INITIAL_TRIGGER_ENTER
            )
            .addGeofences(geofences)
            .build()
    }

    @SuppressLint("MissingPermission")
    fun registerAllGeofences(geofences: List<Geofence>) {
        geofencingClient.removeGeofences(pendingIntent)
            .addOnCompleteListener {
                geofencingClient.addGeofences(
                    createGeofencingRequest(geofences),
                    pendingIntent
                )
                    .addOnSuccessListener {
                        Log.d("GEOFENCE_DEBUG", "Geofence registrati correttamente.")
                    }
                    .addOnFailureListener {
                        Log.e("GEOFENCE_DEBUG", "Errore geofence: ${it.message}")
                    }
            }
    }
}