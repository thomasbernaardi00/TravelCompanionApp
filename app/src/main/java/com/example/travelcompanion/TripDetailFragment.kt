package com.example.travelcompanion

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.travelcompanion.data.AppDatabase
import com.example.travelcompanion.data.Note
import com.example.travelcompanion.data.Foto
import com.example.travelcompanion.data.Trip
import com.example.travelcompanion.databinding.FragmentTripDetailBinding
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TripDetailFragment : Fragment() {

    private var _binding: FragmentTripDetailBinding? = null
    private val binding get() = _binding!!
    private val args: TripDetailFragmentArgs by navArgs()
    private var currentTrip: Trip? = null

    private lateinit var db: AppDatabase
    private lateinit var fotoAdapter: FotoAdapter
    private lateinit var noteAdapter: NoteAdapter

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            val trip = currentTrip ?: return@registerForActivityResult
            if (uri != null) {
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        val input = requireContext().contentResolver.openInputStream(uri)
                        val file = java.io.File.createTempFile("photo_", ".jpg", requireContext().cacheDir)
                        val output = file.outputStream()
                        input?.copyTo(output)
                        input?.close()
                        output.close()

                        val safeUri = Uri.fromFile(file)

                        db.fotoDao().insertPhoto(
                            Foto(
                                tripId = trip.id,
                                uri = safeUri.toString()
                            )
                        )
                        loadPhotos(trip.id)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }

    private val takeFotoLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            if (success) {
                val trip = currentTrip ?: return@registerForActivityResult
                lastFotoUri?.let { uri ->
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        db.fotoDao().insertPhoto(Foto(tripId = trip.id, uri = uri.toString()))
                        loadPhotos(trip.id)
                    }
                }
            }
        }

    private var lastFotoUri: Uri? = null

    private fun takeFoto() {
        val imageFile = java.io.File.createTempFile("Foto_", ".jpg", requireContext().cacheDir)
        val uri = androidx.core.content.FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            imageFile
        )
        lastFotoUri = uri
        takeFotoLauncher.launch(uri)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTripDetailBinding.inflate(inflater, container, false)
        return binding.root
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        db = AppDatabase.getDatabase(requireContext())

        fotoAdapter = FotoAdapter(
            onDeletePhoto = { foto ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    db.fotoDao().deletePhoto(foto)
                    loadPhotos(foto.tripId)
                }
            },
            onOpenGallery = { _ ->
                currentTrip?.let { trip ->
                    val action =
                        TripDetailFragmentDirections
                            .actionTripDetailFragmentToPhotoGalleryFragment(trip.id)
                    findNavController().navigate(action)
                }
            }
        )

        binding.recyclerPhotos.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = fotoAdapter
        }

        noteAdapter = NoteAdapter(
            onEdit = { note -> showEditNoteDialog(note) },
            onDelete = { note -> confirmDeleteNote(note) }
        )
        binding.recyclerNotes.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = noteAdapter
        }

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val trip = db.tripDao().getTripById(args.tripId)
            currentTrip = trip

            withContext(Dispatchers.Main) {
                trip?.let {
                    binding.textDestination.text = it.destination
                    val dateText =
                        if (it.type == "Multi" && !it.endDate.isNullOrBlank()) {
                            "Dal ${it.date} al ${it.endDate}"
                        } else {
                            it.date
                        }

                    binding.textDate.text =  dateText
                    binding.textType.text = it.type
                    binding.textNote.text = it.note ?: "Nessuna nota"
                    binding.textDistance.text =
                        "Distanza percorsa: %.2f km".format(it.distanceKm)
                    binding.textDuration.text =
                        "Durata: %.0f min".format(it.durationMs / 60000.0)

                    if (!it.photoUri.isNullOrEmpty()) {
                        try {
                            val uri = Uri.parse(it.photoUri)
                            binding.imageTrip.setImageURI(uri)
                            binding.imageTrip.visibility = View.VISIBLE
                        } catch (e: Exception) {
                            e.printStackTrace()
                            binding.imageTrip.visibility = View.GONE
                        }
                    } else {
                        binding.imageTrip.visibility = View.GONE
                    }

                    updateTrackingUI(it.isTracking)
                }
            }

            trip?.let {
                loadPhotos(it.id)
                loadNotes(it.id)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val tripDao = db.tripDao()
            while (true) {
                val updatedTrip = tripDao.getTripById(args.tripId)
                withContext(Dispatchers.Main) {
                    val b = _binding ?: return@withContext
                    updatedTrip?.let {
                        b.textDistance.text =
                            "Distanza percorsa: %.2f km".format(it.distanceKm)

                        val minutes = if (it.isTracking)
                            it.durationMs / 60000.0
                        else
                            it.pausedDurationMs / 60000.0

                        b.textDuration.text = "Durata: %.0f min".format(minutes)
                        updateTrackingUI(it.isTracking)
                    }
                }
                delay(2000)
            }
        }

        binding.btnDelete.setOnClickListener {
            currentTrip?.let { trip ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    db.tripDao().deleteTrip(trip)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(requireContext(), "Viaggio eliminato", Toast.LENGTH_SHORT)
                            .show()
                        findNavController().popBackStack()
                    }
                }
            }
        }

        binding.btnEdit.setOnClickListener {
            currentTrip?.let { trip ->
                val action =
                    TripDetailFragmentDirections.actionTripDetailFragmentToNewTripFragment(trip.id)
                findNavController().navigate(action)
            }
        }

        binding.btnStartTracking.setOnClickListener {
            currentTrip?.let { trip ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {

                    val activeTrip = db.tripDao().getActiveTrackingTrip()
                    val freshTrip = db.tripDao().getTripById(trip.id)

                    if (freshTrip == null) return@launch

                    if (activeTrip != null && activeTrip.id != freshTrip.id) {
                        withContext(Dispatchers.Main) {
                            AlertDialog.Builder(requireContext())
                                .setTitle("Tracking già attivo")
                                .setMessage(
                                    "È già attivo il tracking del viaggio \"${activeTrip.destination}\".\n" +
                                            "Vuoi fermarlo e iniziare questo?"
                                )
                                .setPositiveButton("Sì") { _, _ ->
                                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {

                                        db.tripDao().updateTrip(
                                            activeTrip.copy(
                                                isTracking = false,
                                                pausedDurationMs = activeTrip.durationMs
                                            )
                                        )

                                        db.tripDao().updateTrip(freshTrip.copy(isTracking = true))

                                        val intent = Intent(
                                            requireContext(),
                                            LocationTrackingService::class.java
                                        )
                                        intent.putExtra("tripId", freshTrip.id)
                                        requireContext().startService(intent)

                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(
                                                requireContext(),
                                                "Tracking avviato",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            updateTrackingUI(true)
                                        }
                                    }
                                }
                                .setNegativeButton("No", null)
                                .show()
                        }
                        return@launch
                    }

                    if (activeTrip == null) {
                        db.tripDao().updateTrip(freshTrip.copy(isTracking = true))

                        val intent = Intent(
                            requireContext(),
                            LocationTrackingService::class.java
                        )
                        intent.putExtra("tripId", freshTrip.id)
                        requireContext().startService(intent)

                        withContext(Dispatchers.Main) {
                            Toast.makeText(requireContext(), "Tracking avviato", Toast.LENGTH_SHORT).show()
                            updateTrackingUI(true)
                        }
                    }
                }
            }
        }

        binding.btnStopTracking.setOnClickListener {
            currentTrip?.let { trip ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {

                    val freshTrip = db.tripDao().getTripById(trip.id)

                    if (freshTrip != null) {
                        val totalSoFar = freshTrip.durationMs

                        db.tripDao().updateTrip(
                            freshTrip.copy(
                                isTracking = false,
                                pausedDurationMs = totalSoFar
                            )
                        )
                    }

                    requireContext().stopService(
                        Intent(requireContext(), LocationTrackingService::class.java)
                    )

                    withContext(Dispatchers.Main) {
                        Toast.makeText(requireContext(), "Tracking fermato", Toast.LENGTH_SHORT)
                            .show()
                        updateTrackingUI(false)
                    }
                }
            }
        }

        binding.btnShowMap.setOnClickListener {
            currentTrip?.let { trip ->
                val action =
                    TripDetailFragmentDirections.actionTripDetailFragmentToMapFragment(trip.id)
                findNavController().navigate(action)
            }
        }

        binding.btnAddPhoto.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Aggiungi foto")
                .setItems(arrayOf("Scatta una foto", "Scegli dalla galleria")) { _, which ->
                    when (which) {
                        0 -> takeFoto()
                        1 -> pickImageLauncher.launch("image/*")
                    }
                }
                .show()
        }

        binding.btnAddNote.setOnClickListener {
            showAddNoteDialog()
        }
    }

    private fun updateTrackingUI(isTracking: Boolean) {
        if (isTracking) {
            binding.textTrackingStatus.text = "🟢 Tracking attivo"
            binding.textTrackingStatus.visibility = View.VISIBLE
            binding.btnStartTracking.visibility = View.GONE
            binding.btnStopTracking.visibility = View.VISIBLE
        } else {
            binding.textTrackingStatus.text = "🔴 Tracking fermo"
            binding.textTrackingStatus.visibility = View.VISIBLE
            binding.btnStartTracking.visibility = View.VISIBLE
            binding.btnStopTracking.visibility = View.GONE
        }
    }

    private fun showAddNoteDialog() {
        val trip = currentTrip ?: return
        val editText = EditText(requireContext())
        editText.hint = "Scrivi una nota..."

        AlertDialog.Builder(requireContext())
            .setTitle("Aggiungi nota")
            .setView(editText)
            .setPositiveButton("Salva") { _, _ ->
                val text = editText.text.toString().trim()
                if (text.isNotEmpty()) {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        db.noteDao().insertNote(
                            Note(
                                tripId = trip.id,
                                text = text
                            )
                        )
                        loadNotes(trip.id)
                    }
                }
            }
            .setNegativeButton("Annulla", null)
            .show()
    }

    private fun loadPhotos(tripId: Long) {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val photos = db.fotoDao().getPhotosForTrip(tripId)
            withContext(Dispatchers.Main) {
                fotoAdapter.submitList(photos)
            }
        }
    }

    private fun loadNotes(tripId: Long) {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val notes = db.noteDao().getNotesForTrip(tripId)
            withContext(Dispatchers.Main) {
                noteAdapter.submitList(notes)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class FotoAdapter(
        private val onDeletePhoto: (Foto) -> Unit,
        private val onOpenGallery: (Foto) -> Unit
    ) : RecyclerView.Adapter<FotoAdapter.PhotoVH>() {

        private val items = mutableListOf<Foto>()

        fun submitList(list: List<Foto>) {
            items.clear()
            items.addAll(list)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PhotoVH {
            val iv = android.widget.ImageView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(200, 200)
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                setPadding(8, 8, 8, 8)
            }
            return PhotoVH(iv)
        }

        override fun onBindViewHolder(holder: PhotoVH, position: Int) {
            val photo = items[position]

             Glide.with(holder.imageView)
                .load(Uri.parse(photo.uri))
                .centerCrop()
                .into(holder.imageView)

            holder.imageView.setOnClickListener {
                onOpenGallery(photo)
            }

            holder.imageView.setOnLongClickListener {
                onDeletePhoto(photo)
                true
            }
        }

        override fun getItemCount(): Int = items.size

        class PhotoVH(val imageView: android.widget.ImageView) :
            RecyclerView.ViewHolder(imageView)
    }

    private class NoteAdapter(
        private val onEdit: (Note) -> Unit,
        private val onDelete: (Note) -> Unit
    ) : RecyclerView.Adapter<NoteAdapter.NoteVH>() {

        private val items = mutableListOf<Note>()

        fun submitList(list: List<Note>) {
            items.clear()
            items.addAll(list)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteVH {
            val tv = android.widget.TextView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )

                setPadding(24, 24, 24, 24)
                textSize = 16f
                setTextColor(android.graphics.Color.BLACK)

                val outValue = android.util.TypedValue()
                context.theme.resolveAttribute(
                    android.R.attr.selectableItemBackground,
                    outValue,
                    true
                )
                setBackgroundResource(outValue.resourceId)
            }
            return NoteVH(tv)
        }

        override fun onBindViewHolder(holder: NoteVH, position: Int) {
            val note = items[position]
            holder.textView.text = "• ${note.text}"

            holder.textView.setOnClickListener {
                onEdit(note)
            }

            holder.textView.setOnLongClickListener {
                onDelete(note)
                true
            }
        }

        override fun getItemCount(): Int = items.size

        class NoteVH(val textView: android.widget.TextView) :
            RecyclerView.ViewHolder(textView)
    }

    private fun showEditNoteDialog(note: Note) {
        val editText = EditText(requireContext())
        editText.setText(note.text)

        AlertDialog.Builder(requireContext())
            .setTitle("Modifica nota")
            .setView(editText)
            .setPositiveButton("Salva") { _, _ ->
                val newText = editText.text.toString().trim()
                if (newText.isNotBlank()) {
                    viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        db.noteDao().updateNote(note.copy(text = newText))
                        loadNotes(note.tripId)
                    }
                }
            }
            .setNeutralButton("Elimina") { _, _ ->
                confirmDeleteNote(note)
            }
            .setNegativeButton("Annulla", null)
            .show()
    }

    private fun confirmDeleteNote(note: Note) {
        AlertDialog.Builder(requireContext())
            .setTitle("Eliminare nota?")
            .setMessage("Questa operazione è irreversibile.")
            .setPositiveButton("Elimina") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    db.noteDao().deleteNote(note)
                    loadNotes(note.tripId)
                }
            }
            .setNegativeButton("Annulla", null)
            .show()
    }


}