package com.example.travelcompanion

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.travelcompanion.data.AppDatabase
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive


class MapFragment : Fragment(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap
    private var livePolyline: com.google.android.gms.maps.model.Polyline? = null
    private var userMarker: com.google.android.gms.maps.model.Marker? = null
    private var liveJob: Job? = null
    private var hasCenteredCamera = false
    private var isMapReady = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_map, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val mapFragment = childFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        val zoomButton = view.findViewById<com.google.android.material.floatingactionbutton.FloatingActionButton>(R.id.btnZoomToTrip)
        zoomButton.setOnClickListener {
            CoroutineScope(Dispatchers.IO).launch {
                val db = AppDatabase.getDatabase(requireContext())

                val args = arguments?.let { MapFragmentArgs.fromBundle(it) }
                val selectedTripId = args?.tripId ?: 0L

                val trips = if (selectedTripId > 0)
                    listOfNotNull(db.tripDao().getTripById(selectedTripId))
                else
                    db.tripDao().getAllTrips()

                val points = trips.flatMap { db.locationDao().getLocationsForTrip(it.id) }

                if (points.isNotEmpty()) {
                    val boundsBuilder = LatLngBounds.Builder()
                    points.forEach { boundsBuilder.include(LatLng(it.latitude, it.longitude)) }
                    val bounds = boundsBuilder.build()

                    withContext(Dispatchers.Main) {
                        mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 100))
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(requireContext(), "Nessun percorso da mostrare", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        liveJob?.cancel()
        liveJob = null
        mMap = googleMap
        isMapReady = true
        mMap.uiSettings.isZoomControlsEnabled = false
        mMap.setOnPolylineClickListener { polyline ->
            val trip = polyline.tag as? com.example.travelcompanion.data.Trip
                ?: return@setOnPolylineClickListener

            Toast.makeText(
                requireContext(),
                "Viaggio: ${trip.destination}",
                Toast.LENGTH_SHORT
            ).show()
        }

        val args = arguments?.let { MapFragmentArgs.fromBundle(it) }
        val selectedTripId = args?.tripId ?: 0L

        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(requireContext())
            val trips = if (selectedTripId > 0)
                listOfNotNull(db.tripDao().getTripById(selectedTripId))
            else
                db.tripDao().getAllTrips()

            val tripsWithPoints = mutableListOf<Pair<com.example.travelcompanion.data.Trip, List<LatLng>>>()

            for (trip in trips) {
                val points = db.locationDao().getLocationsForTrip(trip.id)
                if (points.isNotEmpty()) {
                    val latLngs = points.map {
                        LatLng(it.latitude, it.longitude)
                    }
                    tripsWithPoints.add(trip to latLngs)
                }
            }


            withContext(Dispatchers.Main) {

                if (!LocationTrackingService.isTrackingActive) {
                    mMap.clear()
                }

                val boundsBuilder = LatLngBounds.Builder()

                for ((trip, polylinePoints) in tripsWithPoints) {

                    val polyline = mMap.addPolyline(
                        com.google.android.gms.maps.model.PolylineOptions()
                            .addAll(polylinePoints)
                            .color(android.graphics.Color.BLUE)
                            .width(8f)
                    )
                    polyline.isClickable = true
                    polyline.tag = trip

                    mMap.addMarker(
                        MarkerOptions()
                            .position(polylinePoints.first())
                            .title("Inizio viaggio")
                            .icon(
                                com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(
                                    com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_GREEN
                                )
                            )
                    )

                    mMap.addMarker(
                        MarkerOptions()
                            .position(polylinePoints.last())
                            .title("Fine viaggio")
                            .icon(
                                com.google.android.gms.maps.model.BitmapDescriptorFactory.defaultMarker(
                                    com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_RED
                                )
                            )
                    )

                    boundsBuilder.include(polylinePoints.first())
                    boundsBuilder.include(polylinePoints.last())
                }

                if (LocationTrackingService.isTrackingActive && selectedTripId > 0) {
                    startLiveTracking()
                }

                if (tripsWithPoints.isNotEmpty()) {
                    mMap.animateCamera(
                        CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 120)
                    )
                } else {
                    mMap.moveCamera(CameraUpdateFactory.zoomTo(3f))
                }
            }

        }
    }


    private fun startLiveTracking() {
        val args = arguments?.let { MapFragmentArgs.fromBundle(it) }
        val tripId = args?.tripId ?: return

        liveJob?.cancel()
        liveJob = CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(requireContext())


            while (isActive) {
                val trip = db.tripDao().getTripById(tripId)
                if (trip == null || !LocationTrackingService.isTrackingActive){
                    break
                }

                val points = db.locationDao().getLocationsForTrip(tripId)
                if (points.isNotEmpty()) {
                    val latLngs = points.map { LatLng(it.latitude, it.longitude) }
                    val last = latLngs.last()

                    android.util.Log.d(
                        "MAP_LIVE",
                        "Ultimo punto ricevuto: lat=${last.latitude}, lng=${last.longitude}"
                    )

                    withContext(Dispatchers.Main) {

                        // Polyline
                        if (livePolyline == null) {
                            livePolyline = mMap.addPolyline(
                                com.google.android.gms.maps.model.PolylineOptions()
                                    .addAll(latLngs)
                                    .color(android.graphics.Color.BLUE)
                                    .width(8f)
                            )
                        } else {
                            livePolyline?.points = latLngs
                        }

                        // Marker utente
                        if (userMarker == null) {
                            userMarker = mMap.addMarker(
                                MarkerOptions()
                                    .position(last)
                                    .title("Tu")
                                    .icon(
                                        com.google.android.gms.maps.model.BitmapDescriptorFactory
                                            .defaultMarker(
                                                com.google.android.gms.maps.model.BitmapDescriptorFactory.HUE_AZURE
                                            )
                                    )
                            )
                        } else {
                            userMarker?.position = last
                        }

                        if (!hasCenteredCamera) {
                            mMap.moveCamera(
                                CameraUpdateFactory.newLatLngZoom(last, 17f)
                            )
                            hasCenteredCamera = true
                        }
                    }
                }

                delay(2000)
            }
        }
    }

    override fun onResume() {
        super.onResume()

        if (!isMapReady) return

        val args = arguments?.let { MapFragmentArgs.fromBundle(it) }
        val selectedTripId = args?.tripId ?: 0L

        if (selectedTripId > 0) {
            startLiveTracking()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        liveJob?.cancel()
        liveJob = null

        userMarker = null
        livePolyline = null
        hasCenteredCamera = false
        isMapReady = false
    }

}

