package com.example.travelcompanion.ui

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.travelcompanion.R
import com.example.travelcompanion.data.AppDatabase
import com.example.travelcompanion.data.UserPOI
import com.example.travelcompanion.MainActivity
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class UserPoiFragment : Fragment() {

    private lateinit var db: AppDatabase
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var adapter: UserPoiAdapter

    private val ioScope = CoroutineScope(Dispatchers.IO + Job())

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_user_poi, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        db = AppDatabase.getDatabase(requireContext())

        recyclerView = view.findViewById(R.id.poiList)
        emptyView = view.findViewById(R.id.txtEmptyPoi)

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        adapter = UserPoiAdapter(emptyList(), ::onDeletePoi)
        recyclerView.adapter = adapter

        val fabAdd = view.findViewById<FloatingActionButton>(R.id.btnAddPoi)
        fabAdd.setOnClickListener {
            showAddPoiDialog()
        }

        loadPoi()
    }

    private fun loadPoi() {
        ioScope.launch {
            val pois = db.userPoiDao().getAll()

            withContext(Dispatchers.Main) {
                adapter.updateData(pois)
                // Mostra il messaggio "nessun luogo" se la lista è vuota
                if (pois.isEmpty()) {
                    emptyView.visibility = View.VISIBLE
                    recyclerView.visibility = View.GONE
                } else {
                    emptyView.visibility = View.GONE
                    recyclerView.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun onDeletePoi(poi: UserPOI) {
        ioScope.launch {
            db.userPoiDao().delete(poi)
            loadPoi()

            withContext(Dispatchers.Main) {
                (requireActivity() as MainActivity).refreshGeofences()
            }
        }
    }

    private fun showAddPoiDialog() {
        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_add_poi, null)

        val edtName = dialogView.findViewById<EditText>(R.id.edtPoiName)
        val edtLat = dialogView.findViewById<EditText>(R.id.edtLat)
        val edtLng = dialogView.findViewById<EditText>(R.id.edtLng)

        AlertDialog.Builder(requireContext())
            .setTitle("Aggiungi luogo")
            .setView(dialogView)
            .setPositiveButton("Aggiungi") { _, _ ->
                val name = edtName.text.toString().trim()
                val lat = edtLat.text.toString().toDoubleOrNull()
                val lng = edtLng.text.toString().toDoubleOrNull()

                if (name.isEmpty() || lat == null || lng == null) {
                    Toast.makeText(
                        requireContext(),
                        "Inserisci un nome e coordinate valide",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }

                ioScope.launch {
                    try {
                        db.userPoiDao().insert(
                            UserPOI(
                                id = 0,
                                name = name,
                                lat = lat,
                                lng = lng,
                                radius = 200f
                            )
                        )
                        loadPoi()
                        withContext(Dispatchers.Main) {
                            (requireActivity() as MainActivity).refreshGeofences()
                        }

                    } catch (e: Exception) {
                        e.printStackTrace()
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                requireContext(),
                                "Errore nel salvataggio del luogo",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
            .setNegativeButton("Annulla", null)
            .show()
    }
}