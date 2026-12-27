package com.example.meterreader

import android.os.Bundle
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet

class ChartActivity : BaseActivity() {

    private lateinit var lineChart: LineChart
    private lateinit var tvTitle: TextView
    private lateinit var dbHelper: DatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chart)

        dbHelper = DatabaseHelper(this)

        val meterId = intent.getLongExtra("meter_id", 0)
        val meterName = intent.getStringExtra("meter_name") ?: "График"

        lineChart = findViewById(R.id.lineChart)
        tvTitle = findViewById(R.id.tvChartTitle)

        tvTitle.text = meterName

        val readings = dbHelper.getReadingsForMeter(meterId)
        val entries = ArrayList<Entry>()

        for (i in readings.indices) {
            entries.add(Entry(i.toFloat(), readings[i].value))
        }

        val accentColor = ContextCompat.getColor(this, R.color.accent)
        val textColor = ContextCompat.getColor(this, R.color.text_primary)
        lineChart.description.isEnabled = false
        lineChart.legend.textColor = textColor
        lineChart.xAxis.textColor = textColor
        lineChart.axisLeft.textColor = textColor
        lineChart.axisRight.textColor = textColor

        if (entries.isNotEmpty()) {
            val dataSet = LineDataSet(entries, "Показания")
            dataSet.color = accentColor
            dataSet.valueTextColor = textColor
            dataSet.lineWidth = 2f
            dataSet.circleRadius = 4f
            dataSet.setCircleColor(accentColor)

            val lineData = LineData(dataSet)
            lineChart.data = lineData
            lineChart.invalidate()
        }
    }
}
