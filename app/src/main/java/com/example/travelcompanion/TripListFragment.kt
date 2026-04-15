package com.example.travelcompanion

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.Spinner
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.travelcompanion.data.AppDatabase
import com.example.travelcompanion.data.Trip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import java.text.SimpleDateFormat
import java.util.Locale

class TripListFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyText: TextView
    private val trips = mutableListOf<Trip>()
    private lateinit var adapter: TripAdapter
    private lateinit var filterSpinner: Spinner
    private lateinit var sortSpinner: Spinner

    private var currentFilter = "Tutti"
    private var currentSort = "Data"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_trip_list, container, false)

        recyclerView = view.findViewById(R.id.recyclerViewTrips)
        emptyText = view.findViewById(R.id.textEmpty)
        filterSpinner = view.findViewById(R.id.spinnerFilterType)
        sortSpinner = view.findViewById(R.id.spinnerSortType)

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        adapter = TripAdapter(
            trips,
            onTripClick = { tripId ->

                val action = TripListFragmentDirections
                    .actionTripListFragmentToTripDetailFragment(tripId)
                findNavController().navigate(action)
            },
            onTripMenuClick = { view, trip ->
                showTripMenu(view, trip)
            }
        )
        recyclerView.adapter = adapter

        val filters = resources.getStringArray(R.array.trip_types_filter)
        val spinnerAdapter =
            ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, filters)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        filterSpinner.adapter = spinnerAdapter

        val sortOptions = listOf("Data", "Distanza", "Durata")
        val sortAdapter =
            ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, sortOptions)
        sortAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        sortSpinner.adapter = sortAdapter

        filterSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                currentFilter = filters[position]
                loadTrips()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        sortSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                currentSort = sortOptions[position]
                loadTrips()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        loadTrips()

        return view
    }

    private fun loadTrips() {
        viewLifecycleOwner.lifecycleScope.launch {
            val db = AppDatabase.getDatabase(requireContext())

            val tripList = if (currentFilter == "Tutti") {
                db.tripDao().getAllTrips()
            } else {
                db.tripDao().getTripsByType(currentFilter)
            }

            val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())

            val sortedList = when (currentSort) {
                "Data" -> tripList.sortedBy {
                    try {
                        dateFormat.parse(it.date)
                    } catch (e: Exception) {
                        null
                    }
                }
                "Distanza" -> tripList.sortedByDescending { it.distanceKm }
                "Durata" -> tripList.sortedByDescending { it.durationMs }
                else -> tripList
            }

            trips.clear()
            trips.addAll(sortedList)
            adapter.notifyDataSetChanged()

            emptyText.visibility = if (trips.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun showTripMenu(anchor: View, trip: Trip) {
        val popup = PopupMenu(requireContext(), anchor)
        popup.menuInflater.inflate(R.menu.menu_trip_options, popup.menu)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.menu_edit -> {
                    val action =
                        TripListFragmentDirections.actionTripListFragmentToNewTripFragment(trip.id)
                    findNavController().navigate(action)
                    true
                }

                R.id.menu_delete -> {
                    deleteTrip(trip)
                    true
                }

                else -> false
            }
        }
        popup.show()
    }

    private fun deleteTrip(trip: Trip) {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val db = AppDatabase.getDatabase(requireContext())
            db.tripDao().deleteTrip(trip)
            withContext(Dispatchers.Main) {
                Toast.makeText(requireContext(), "Viaggio eliminato", Toast.LENGTH_SHORT).show()
                loadTrips()
            }
        }
    }
    class TripAdapter(
        private val trips: List<Trip>,
        private val onTripClick: (Long) -> Unit,
        private val onTripMenuClick: (View, Trip) -> Unit
    ) : RecyclerView.Adapter<TripAdapter.TripViewHolder>() {

        class TripViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val destination: TextView = view.findViewById(R.id.textDestination)
            val date: TextView = view.findViewById(R.id.textDate)
            val type: TextView = view.findViewById(R.id.textType)
            val stats: TextView = view.findViewById(R.id.textTripStats)
            val options: ImageView = view.findViewById(R.id.buttonOptions)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TripViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_trip, parent, false)
            return TripViewHolder(view)
        }

        override fun onBindViewHolder(holder: TripViewHolder, position: Int) {
            val trip = trips[position]
            holder.destination.text = trip.destination
            holder.date.text = trip.date
            holder.type.text = trip.type

            if (trip.distanceKm > 0 || trip.durationMs > 0) {
                val minuti = (trip.durationMs / 60000.0).roundToInt()
                holder.stats.visibility = View.VISIBLE
                holder.stats.text =
                    "Distanza: %.1f km – Durata: %d min".format(trip.distanceKm, minuti)
            } else {
                holder.stats.visibility = View.GONE
            }


            holder.itemView.setOnClickListener {
                onTripClick(trip.id)
            }


            holder.options.setOnClickListener { v ->
                onTripMenuClick(v, trip)
            }
        }

        override fun getItemCount(): Int = trips.size
    }
}