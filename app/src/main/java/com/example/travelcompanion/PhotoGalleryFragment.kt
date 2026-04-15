package com.example.travelcompanion

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import androidx.recyclerview.widget.RecyclerView
import com.example.travelcompanion.data.AppDatabase
import com.example.travelcompanion.data.Foto
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PhotoGalleryFragment : Fragment() {

    private lateinit var viewPager: ViewPager2
    private var tripId: Long = 0L
    private lateinit var db: AppDatabase
    private lateinit var photos: MutableList<Foto>

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_photo_gallery, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        db = AppDatabase.getDatabase(requireContext())
        viewPager = view.findViewById(R.id.viewPagerPhotos)
        tripId = requireArguments().getLong("tripId")

        val btnClose = view.findViewById<ImageView>(R.id.btnClose)
        val btnDelete = view.findViewById<ImageView>(R.id.btnDelete)

        // Chiudi galleria
        btnClose.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        // Caricare una foto
        lifecycleScope.launch(Dispatchers.IO) {
            photos = db.fotoDao().getPhotosForTrip(tripId).toMutableList()

            withContext(Dispatchers.Main) {
                viewPager.adapter = object : RecyclerView.Adapter<PhotoVH>() {

                    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PhotoVH {
                        val iv = ImageView(parent.context).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            scaleType = ImageView.ScaleType.FIT_CENTER
                        }
                        return PhotoVH(iv)
                    }

                    override fun onBindViewHolder(holder: PhotoVH, position: Int) {
                        val foto = photos[position]
                        Glide.with(holder.imageView)
                            .load(Uri.parse(foto.uri))
                            .into(holder.imageView)
                    }

                    override fun getItemCount() = photos.size
                }

                // Elimnare una foto
                btnDelete.setOnClickListener {
                    val index = viewPager.currentItem
                    val foto = photos[index]

                    lifecycleScope.launch(Dispatchers.IO) {
                        db.fotoDao().deletePhoto(foto)

                        withContext(Dispatchers.Main) {
                            photos.removeAt(index)
                            viewPager.adapter?.notifyItemRemoved(index)

                            if (photos.isEmpty()) {
                                requireActivity().onBackPressedDispatcher.onBackPressed()
                            }
                        }
                    }
                }
            }
        }
    }

    private class PhotoVH(val imageView: ImageView) :
        RecyclerView.ViewHolder(imageView)
}