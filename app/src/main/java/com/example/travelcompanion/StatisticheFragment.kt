package com.example.travelcompanion

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import com.example.travelcompanion.data.AppDatabase
import com.example.travelcompanion.databinding.FragmentStatisticheBinding
import com.github.mikephil.charting.components.Description
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import android.widget.Toast
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import com.github.mikephil.charting.highlight.Highlight
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*


class StatisticheFragment : Fragment(){
    private var _binding: FragmentStatisticheBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentStatisticheBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        //val db = AppDatabase.getDatabase(requireContext())


        val spinner = binding.spinnerFiltro
        val options = listOf("Tutti i mesi", "Ultimo mese")
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, options)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val filtro = options[position]
                caricaStatistiche(filtro)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun caricaStatistiche(filtro: String) {
        val db = AppDatabase.getDatabase(requireContext())

        CoroutineScope(Dispatchers.IO).launch {
            val trips = db.tripDao().getAllTrips()

            val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
            val monthFormat = SimpleDateFormat("MM-yyyy", Locale.getDefault())

            val filteredTrips = if (filtro == "Ultimo mese") {
                val now = Calendar.getInstance()
                val currentMonth = now.get(Calendar.MONTH)
                val currentYear = now.get(Calendar.YEAR)
                trips.filter {
                    try {
                        val d = dateFormat.parse(it.date)
                        val cal = Calendar.getInstance()
                        cal.time = d!!
                        cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
                    } catch (e: Exception) {
                        false
                    }
                }
            } else trips


            val tripsPerMonth = filteredTrips.groupingBy { trip ->
                try {
                    val parsed = dateFormat.parse(trip.date)
                    monthFormat.format(parsed ?: Date())
                } catch (e: Exception) {
                    "Sconosciuto"
                }
            }.eachCount()

            val barMonthLabels = tripsPerMonth.toSortedMap().keys.toList()
            val entries = tripsPerMonth.toSortedMap().values.mapIndexed { index, count ->
                BarEntry(index.toFloat(), count.toFloat())
            }

            val barDataSet = BarDataSet(entries, "Viaggi per mese").apply {
                color = Color.parseColor("#6200EE")
                valueTextColor = Color.BLACK
                valueTextSize = 12f
            }

            val barData = BarData(barDataSet)

            val distancesByMonth = mutableMapOf<String, Float>()
            for (trip in filteredTrips) {
                val points = db.locationDao().getLocationsForTrip(trip.id)
                if (points.size > 1) {
                    for (i in 0 until points.size - 1) {
                        val p1 = points[i]
                        val p2 = points[i + 1]
                        val results = FloatArray(1)
                        android.location.Location.distanceBetween(
                            p1.latitude, p1.longitude,
                            p2.latitude, p2.longitude,
                            results
                        )
                        val distanceKm = results[0] / 1000f
                        val month = monthFormat.format(Date(p1.timestamp))
                        distancesByMonth[month] =
                            (distancesByMonth[month] ?: 0f) + distanceKm
                    }
                }
            }

            val lineMonthLabels = distancesByMonth.entries.sortedBy { it.key }.map { it.key }
            val lineValues = distancesByMonth.entries.sortedBy { it.key }.map { it.value }

            val entries2 = lineValues.mapIndexed { index, distance ->
                Entry(index.toFloat(), distance)
            }

            val lineDataSet = LineDataSet(entries2, "Distanza (km)").apply {
                color = Color.CYAN
                lineWidth = 3f

                setCircleColor(Color.CYAN)
                circleRadius = 5f

                valueTextColor = Color.WHITE
                valueTextSize = 12f

                setDrawFilled(false)
            }

            val lineData = LineData(lineDataSet)

            withContext(Dispatchers.Main) {
                binding.barChart.data = barData
                binding.barChart.xAxis.apply {
                    valueFormatter = IndexAxisValueFormatter(barMonthLabels)
                    granularity = 1f
                    setLabelCount(barMonthLabels.size, false)
                    position = com.github.mikephil.charting.components.XAxis.XAxisPosition.BOTTOM
                }

                binding.barChart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                    override fun onValueSelected(e: Entry?, h: Highlight?) {
                        val idx = (e?.x ?: return).toInt()
                        if (idx in barMonthLabels.indices) {
                            val month = barMonthLabels[idx]
                            val count = (e as? BarEntry)?.y?.toInt() ?: e.y.toInt()
                            Toast.makeText(requireContext(), "$month: $count viaggi", Toast.LENGTH_SHORT).show()
                        }
                    }
                    override fun onNothingSelected() {}
                })
                binding.barChart.description = Description().apply { text = "" }
                binding.barChart.legend.textColor = Color.WHITE
                binding.barChart.xAxis.textColor = Color.WHITE
                binding.barChart.axisLeft.textColor = Color.WHITE
                binding.barChart.axisRight.isEnabled = false
                binding.barChart.invalidate()


                binding.lineChart.data = lineData
                binding.lineChart.xAxis.apply {
                    valueFormatter = IndexAxisValueFormatter(lineMonthLabels)
                    granularity = 1f
                    setLabelCount(lineMonthLabels.size, false)
                    position = com.github.mikephil.charting.components.XAxis.XAxisPosition.BOTTOM
                }


                val maxY = entries2.maxOfOrNull { it.y } ?: 0f
                binding.lineChart.axisLeft.axisMaximum = kotlin.math.max(1f, maxY * 1.2f)

                binding.lineChart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                    override fun onValueSelected(e: Entry?, h: Highlight?) {
                        val idx = (e?.x ?: return).toInt()
                        if (idx in lineMonthLabels.indices) {
                            val month = lineMonthLabels[idx]
                            val km = e.y
                            Toast.makeText(requireContext(), "$month: %.2f km".format(km), Toast.LENGTH_SHORT).show()
                        }
                    }
                    override fun onNothingSelected() {}
                })
                binding.lineChart.description = Description().apply { text = "" }

                binding.lineChart.xAxis.textColor = Color.WHITE
                binding.lineChart.axisLeft.textColor = Color.WHITE
                binding.lineChart.axisRight.isEnabled = false
                binding.lineChart.legend.textColor = Color.WHITE
                binding.lineChart.axisLeft.axisMinimum = 0f

                binding.lineChart.invalidate()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
