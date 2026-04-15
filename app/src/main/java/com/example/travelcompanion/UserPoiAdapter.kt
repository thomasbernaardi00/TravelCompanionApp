package com.example.travelcompanion.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.travelcompanion.R
import com.example.travelcompanion.data.UserPOI

class UserPoiAdapter(
    private var poiList: List<UserPOI>,
    private val onDelete: (UserPOI) -> Unit
) : RecyclerView.Adapter<UserPoiAdapter.PoiViewHolder>() {

    class PoiViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtName: TextView = view.findViewById(R.id.poiName)
        val txtCoords: TextView = view.findViewById(R.id.poiCoords)
        val btnDelete: ImageButton = view.findViewById(R.id.btnDeletePoi)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PoiViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_user_poi, parent, false)
        return PoiViewHolder(view)
    }

    override fun onBindViewHolder(holder: PoiViewHolder, position: Int) {
        val poi = poiList[position]
        holder.txtName.text = poi.name
        holder.txtCoords.text = "${poi.lat}, ${poi.lng}"

        holder.btnDelete.setOnClickListener {
            onDelete(poi)
        }
    }

    override fun getItemCount(): Int = poiList.size

    fun updateData(newList: List<UserPOI>) {
        poiList = newList
        notifyDataSetChanged()
    }
}
