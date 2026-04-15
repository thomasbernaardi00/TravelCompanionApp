package com.example.travelcompanion

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.travelcompanion.geofence.GeofenceHelper
import com.example.travelcompanion.data.POI_LIST
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.example.travelcompanion.data.AppDatabase



class MainActivity : AppCompatActivity() {

    private lateinit var geofenceHelper: GeofenceHelper

    companion object {
        private const val REQ_LOCATION_PERMISSIONS = 1001
        private const val REQ_NOTIFICATIONS = 2001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Navigazione
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_nav)
        bottomNav.setupWithNavController(navController)

        bottomNav.setOnItemSelectedListener { item ->
            val currentDest = navController.currentDestination?.id

            when (item.itemId) {

                R.id.homeFragment -> {
                    if (currentDest != R.id.homeFragment)
                        navController.navigate(R.id.homeFragment)
                    true
                }

                R.id.tripListFragment -> {
                    if (currentDest != R.id.tripListFragment)
                        navController.navigate(R.id.tripListFragment)
                    true
                }

                R.id.newTripFragment -> {
                    if (currentDest != R.id.newTripFragment)
                        navController.navigate(R.id.newTripFragment)
                    true
                }

                R.id.mapFragment -> {
                    if (currentDest != R.id.mapFragment)
                        navController.navigate(R.id.mapFragment)
                    true
                }

                R.id.statisticheFragment -> {
                    navController.navigate(R.id.statisticheFragment)
                    true
                }
                else -> false
            }
        }

        // notifica periodica
        val workRequest = PeriodicWorkRequestBuilder<JourneyReminderWorker>(
            24, java.util.concurrent.TimeUnit.HOURS
        ).build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "journey_reminder_work",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )

        // TEST: esegue il JourneyReminderWorker (per vedere se funziona)
      //  val testRequest = OneTimeWorkRequestBuilder<JourneyReminderWorker>().build()
       // WorkManager.getInstance(this).enqueue(testRequest)


        // Geofencing
        geofenceHelper = GeofenceHelper(this)
        checkLocationPermissionsAndAddGeofences()
        checkNotificationPermission()
        requestIgnoreBatteryOptimizations()
    }

    private fun checkNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    REQ_NOTIFICATIONS
                )
            }
        }
    }

    private fun requestIgnoreBatteryOptimizations() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            val pm = getSystemService(PowerManager::class.java)
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            }
        }
    }

    fun refreshGeofences() {
        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@MainActivity)

            val staticPois = POI_LIST

            val userPois = db.userPoiDao().getAll()


            val userPoiAsPoi = userPois.map { u ->
                com.example.travelcompanion.data.POI(
                    id = "user_${u.id}",
                    lat = u.lat,
                    lng = u.lng,
                    radius = u.radius,
                    title = u.name
                )
            }

            val allPois = staticPois + userPoiAsPoi

            val geofences = geofenceHelper.createGeofenceList(allPois)

            geofenceHelper.registerAllGeofences(geofences)
        }
    }

    private fun checkLocationPermissionsAndAddGeofences() {
        val fineGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val backgroundGranted =
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    this, Manifest.permission.ACCESS_BACKGROUND_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            } else true

        if (fineGranted && backgroundGranted) {
            addAllGeofences()
        } else {
            val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q)
                perms.add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)

            ActivityCompat.requestPermissions(
                this, perms.toTypedArray(), REQ_LOCATION_PERMISSIONS
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == REQ_LOCATION_PERMISSIONS &&
            grantResults.isNotEmpty() &&
            grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        ) {

            addAllGeofences()
        }
    }

    private fun addAllGeofences() {
        if (ActivityCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(this@MainActivity)

            val userPois = db.userPoiDao().getAll()

            val userPoiAsPoi = userPois.map { u ->
                com.example.travelcompanion.data.POI(
                    id = "user_${u.id}",
                    lat = u.lat,
                    lng = u.lng,
                    radius = u.radius,
                    title = u.name
                )
            }

            val allGeofences = geofenceHelper.createGeofenceList(POI_LIST) +
                    geofenceHelper.createGeofenceList(userPoiAsPoi)

            geofenceHelper.registerAllGeofences(allGeofences)
        }
    }
}