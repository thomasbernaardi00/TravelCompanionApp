package com.example.travelcompanion

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.example.travelcompanion.data.AppDatabase
import com.example.travelcompanion.data.LocationPoint
import com.example.travelcompanion.data.POI_LIST
import kotlinx.coroutines.*
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.*





class LocationTrackingService : Service() {

    companion object {
        @Volatile
        var isTrackingActive: Boolean = false
    }

    private val job = Job()
    private val scope = CoroutineScope(Dispatchers.IO + job)
    private var tripId: Long = 0L
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var timerJob: Job? = null

    private var sessionStartMs: Long = 0L

    private lateinit var locationRequest: LocationRequest
    private var locationCallback: LocationCallback? = null
    private var lastPoint: LocationPoint? = null
    private val lastPoiNotificationTimes = mutableMapOf<String, Long>()
    private val poiNotificationCooldownMs = 10 * 60 * 1000L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        tripId = intent?.getLongExtra("tripId", 0L) ?: 0L
        android.util.Log.d("LOCATION_DEBUG", "onStartCommand chiamato con tripId=$tripId")

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()

        val notification: Notification = NotificationCompat.Builder(this, "tracking_channel")
            .setContentTitle("Registrazione viaggio in corso")
            .setContentText("Sto tracciando il tuo percorso...")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .build()

        startForeground(1, notification)


        isTrackingActive = true

        if (sessionStartMs == 0L) {
            sessionStartMs = System.currentTimeMillis()
        }
        startTimer()

        startTracking()
        return START_STICKY
    }

    private fun startTracking() {
        val db = AppDatabase.getDatabase(this)

        locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            5000L
        )
            .setMinUpdateDistanceMeters(10f)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation ?: return

                scope.launch {
                    val trip = db.tripDao().getTripById(tripId)
                    if (trip == null || !isTrackingActive) {
                        stopSelf()
                        return@launch
                    }

                    val point = LocationPoint(
                        tripId = tripId,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        timestamp = System.currentTimeMillis()
                    )

                    db.locationDao().insertLocation(point)


                    var newDistanceKm = trip.distanceKm
                    lastPoint?.let { prev ->
                        val res = FloatArray(1)
                        Location.distanceBetween(
                            prev.latitude, prev.longitude,
                            point.latitude, point.longitude,
                            res
                        )
                        newDistanceKm += res[0] / 1000f
                    }
                    lastPoint = point

                    val now = System.currentTimeMillis()
                    val totalDuration = trip.pausedDurationMs + (now - sessionStartMs)

                    db.tripDao().updateTrip(
                        trip.copy(
                            distanceKm = newDistanceKm,
                            durationMs = totalDuration
                        )
                    )

                    checkPOIProximity(location)
                }
            }
        }

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            stopSelf()
            return
        }

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback!!,
            mainLooper
        )
    }


    private fun checkPOIProximity(location: Location) {
        val now = System.currentTimeMillis()

        for (poi in POI_LIST) {
            val results = FloatArray(1)

            Location.distanceBetween(
                location.latitude, location.longitude,
                poi.lat, poi.lng,
                results
            )

            val distanceMeters = results[0]

            if (distanceMeters <= poi.radius) {
                val lastTime = lastPoiNotificationTimes[poi.id] ?: 0L


                if (now - lastTime > poiNotificationCooldownMs) {
                    lastPoiNotificationTimes[poi.id] = now

                    android.util.Log.d(
                        "LOCATION_DEBUG",
                        "Sei vicino al POI: ${poi.title} (distanza ~ ${distanceMeters.toInt()}m)"
                    )

                    NotificationHelper(this).showNotification(
                        title = "Punto di interesse vicino",
                        message = "Sei vicino a ${poi.title}"
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        isTrackingActive = false

        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
        }
        timerJob?.cancel()
        job.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "tracking_channel",
                "Tracking",
                NotificationManager.IMPORTANCE_HIGH
            )
            channel.enableVibration(true)

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
    private fun startTimer() {
        val db = AppDatabase.getDatabase(this)

        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                val trip = db.tripDao().getTripById(tripId)
                if (trip == null || !isTrackingActive) break

                val now = System.currentTimeMillis()
                val totalDuration = trip.pausedDurationMs + (now - sessionStartMs)

                db.tripDao().updateTrip(
                    trip.copy(durationMs = totalDuration)
                )

                delay(1000)
            }
        }
    }

}