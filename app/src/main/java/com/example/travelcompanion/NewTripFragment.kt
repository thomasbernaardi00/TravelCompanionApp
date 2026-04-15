package com.example.travelcompanion

import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.widget.AdapterView
import android.widget.EditText
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.appcompat.app.AlertDialog
import com.example.travelcompanion.data.AppDatabase
import com.example.travelcompanion.data.Trip
import com.example.travelcompanion.databinding.FragmentNewTripBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date

private const val REQUEST_IMAGE_CAPTURE = 101
private const val REQUEST_CAMERA_PERMISSION = 300

class NewTripFragment : Fragment() {

    private var _binding: FragmentNewTripBinding? = null
    private val binding get() = _binding!!
    private val args: NewTripFragmentArgs by navArgs()
    private var existingTrip: Trip? = null
    private var selectedImageUri: Uri? = null
    private var startDateMillis: Long? = null


    companion object {
        private const val REQUEST_IMAGE_PICK = 100
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNewTripBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val db = AppDatabase.getDatabase(requireContext())

        // Spinner tipologia
        val types = resources.getStringArray(R.array.trip_types_create)
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            types
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerTripType.adapter = adapter

        // Cambio tipologia
        binding.spinnerTripType.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {

                override fun onItemSelected(
                    parent: AdapterView<*>,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    val isMulti = parent.getItemAtPosition(position).toString() == "Multi"

                    if (isMulti) {
                        binding.inputEndDate.visibility = View.VISIBLE
                    } else {
                        binding.inputEndDate.visibility = View.GONE
                        binding.inputEndDate.setText("")
                    }
                }

                override fun onNothingSelected(parent: AdapterView<*>) {}
            }

        // Date picker
        binding.inputStartDate.setOnClickListener {
            showStartDatePicker(binding.inputStartDate)
        }

        binding.inputEndDate.setOnClickListener {
            showEndDatePicker(binding.inputEndDate)
        }

        // Modifca viaggio
        if (args.tripId != 0L) {
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                val trip = db.tripDao().getTripById(args.tripId)
                withContext(Dispatchers.Main) {
                    trip?.let {
                        existingTrip = it

                        binding.inputDestination.setText(it.destination)
                        binding.inputStartDate.setText(it.date)
                        binding.inputNote.setText(it.note ?: "")

                        val index = types.indexOf(it.type).takeIf { i -> i >= 0 } ?: 0
                        binding.spinnerTripType.setSelection(index)

                        if (it.type == "Multi" && it.endDate != null) {
                            binding.inputEndDate.visibility = View.VISIBLE
                            binding.inputEndDate.setText(it.endDate)
                        }

                        selectedImageUri = it.photoUri?.let(Uri::parse)
                        selectedImageUri?.let { uri ->
                            binding.imagePreview.setImageURI(uri)
                            binding.imagePreview.visibility = View.VISIBLE
                        }
                    }
                }
            }
        }

        // Salva
        binding.btnSaveTrip.setOnClickListener {
            val destination = binding.inputDestination.text.toString().trim()
            val startDate = binding.inputStartDate.text.toString().trim()
            val note = binding.inputNote.text.toString().trim()
            val type = binding.spinnerTripType.selectedItem.toString()
            val endDate =
                if (type == "Multi") binding.inputEndDate.text.toString().trim() else null

            if (destination.isBlank() || startDate.isBlank()) {
                Toast.makeText(requireContext(), "Compila tutti i campi obbligatori", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (type == "Multi" && endDate.isNullOrBlank()) {
                Toast.makeText(requireContext(), "Inserisci la data di ritorno", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                if (existingTrip != null) {
                    db.tripDao().updateTrip(
                        existingTrip!!.copy(
                            destination = destination,
                            date = startDate,
                            endDate = endDate,
                            note = note.ifBlank { null },
                            type = type,
                            photoUri = selectedImageUri?.toString()
                        )
                    )
                } else {
                    db.tripDao().insertTrip(
                        Trip(
                            destination = destination,
                            date = startDate,
                            endDate = endDate,
                            note = note.ifBlank { null },
                            type = type,
                            photoUri = selectedImageUri?.toString()
                        )
                    )
                }

                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Viaggio salvato!", Toast.LENGTH_SHORT).show()
                    findNavController().navigate(R.id.tripListFragment)
                }
            }
        }

        binding.btnSelectPhoto.setOnClickListener {
            showPhotoOptionsDialog()
        }
    }

    private fun showPhotoOptionsDialog() {
        val options = arrayOf("Scatta una foto", "Scegli dalla galleria")

        AlertDialog.Builder(requireContext())
            .setTitle("Aggiungi immagine")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openCamera()
                    1 -> openGallery()
                }
            }
            .show()
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(Intent.createChooser(intent, "Seleziona immagine"), REQUEST_IMAGE_PICK)
    }

    private fun openCamera() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                requireActivity(),
                arrayOf(Manifest.permission.CAMERA),
                REQUEST_CAMERA_PERMISSION
            )
            Log.d("PHOTO_DEBUG", "Permesso CAMERA non concesso — lo richiedo ora")
            return
        }


        val photoFile = File(requireContext().cacheDir, "photo_${System.currentTimeMillis()}.jpg")
        val photoURI = androidx.core.content.FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            photoFile
        )

        selectedImageUri = photoURI

        val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        cameraIntent.putExtra(MediaStore.EXTRA_OUTPUT, photoURI)
        cameraIntent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        cameraIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        try {
            startActivityForResult(cameraIntent, REQUEST_IMAGE_CAPTURE)
            Log.d("PHOTO_DEBUG", "Fotocamera avviata con successo")
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(requireContext(), "Errore nell'aprire la fotocamera", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showStartDatePicker(editText: EditText) {
        val calendar = Calendar.getInstance()

        val picker = DatePickerDialog(
            requireContext(),
            { _, y, m, d ->
                calendar.set(y, m, d)
                startDateMillis = calendar.timeInMillis
                editText.setText(formatDate(calendar.time))
                binding.inputEndDate.setText("")
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )

        picker.datePicker.minDate = System.currentTimeMillis()
        picker.show()
    }

    private fun showEndDatePicker(editText: EditText) {
        if (startDateMillis == null) {
            Toast.makeText(requireContext(), "Seleziona prima la data di partenza", Toast.LENGTH_SHORT).show()
            return
        }

        val calendar = Calendar.getInstance().apply {
            timeInMillis = startDateMillis!!
        }

        val picker = DatePickerDialog(
            requireContext(),
            { _, y, m, d ->
                calendar.set(y, m, d)
                editText.setText(formatDate(calendar.time))
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )

        picker.datePicker.minDate = startDateMillis!!
        picker.show()
    }

    private fun formatDate(date: Date): String {
        return SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(date)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode != Activity.RESULT_OK) return

        try {
            when (requestCode) {
                REQUEST_IMAGE_PICK -> {
                    val sourceUri = data?.data ?: return
                    val inputStream = requireContext().contentResolver.openInputStream(sourceUri)
                    val file = File(requireContext().filesDir, "trip_photo_${System.currentTimeMillis()}.jpg")
                    inputStream?.use { input ->
                        file.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    selectedImageUri = Uri.fromFile(file)
                }

                REQUEST_IMAGE_CAPTURE -> {

                    Log.d("PHOTO_DEBUG", "Foto scattata e salvata: $selectedImageUri")
                }
            }

            selectedImageUri?.let { uri ->
                binding.imagePreview.setImageURI(uri)
                binding.imagePreview.visibility = View.VISIBLE
            }

        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(requireContext(), "Errore nel caricamento immagine", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == REQUEST_CAMERA_PERMISSION) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("PHOTO_DEBUG", "Permesso CAMERA concesso — apro fotocamera")
                openCamera()
            } else {
                Toast.makeText(requireContext(), "Permesso fotocamera negato", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}