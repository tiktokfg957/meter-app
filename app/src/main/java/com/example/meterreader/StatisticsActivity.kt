package com.example.meterreader

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.example.meterreader.utils.YearStatisticsCalculator
import java.util.Calendar
import java.util.Locale

class StatisticsActivity : BaseActivity() {

    private lateinit var dbHelper: DatabaseHelper
    private lateinit var tvPeak: TextView
    private lateinit var tvYearSummary: TextView
    private lateinit var tvTotalConsumption: TextView
    private lateinit var tvTotalCost: TextView
    private lateinit var tvYearComparison: TextView
    private lateinit var tvEmptyBar: TextView
    private lateinit var tvEmptyPie: TextView
    private lateinit var tvEmptyMeters: TextView
    private lateinit var barChart: BarChart
    private lateinit var pieChart: PieChart
    private lateinit var spinnerYear: Spinner
    private lateinit var spinnerObject: Spinner
    private lateinit var spinnerMetric: Spinner
    private lateinit var spinnerMonth: Spinner
    private lateinit var monthListContainer: android.widget.LinearLayout
    private lateinit var meterListContainer: android.widget.LinearLayout

    private val monthNames = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
    )

    private var objects = listOf<ObjectData>()
    private var selectedYear = Calendar.getInstance().get(Calendar.YEAR)
    private var selectedObjectId: Long? = null
    private var metricIsCost = false
    private var selectedMonth = Calendar.getInstance().get(Calendar.MONTH) + 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_statistics)

        dbHelper = DatabaseHelper(this)
        tvPeak = findViewById(R.id.tvPeak)
        tvYearSummary = findViewById(R.id.tvYearSummary)
        tvTotalConsumption = findViewById(R.id.tvTotalConsumption)
        tvTotalCost = findViewById(R.id.tvTotalCost)
        tvYearComparison = findViewById(R.id.tvYearComparison)
        tvEmptyBar = findViewById(R.id.tvEmptyBar)
        tvEmptyPie = findViewById(R.id.tvEmptyPie)
        tvEmptyMeters = findViewById(R.id.tvEmptyMeters)
        barChart = findViewById(R.id.barChart)
        pieChart = findViewById(R.id.pieChart)
        spinnerYear = findViewById(R.id.spinnerYear)
        spinnerObject = findViewById(R.id.spinnerObject)
        spinnerMetric = findViewById(R.id.spinnerMetric)
        spinnerMonth = findViewById(R.id.spinnerMonth)
        monthListContainer = findViewById(R.id.monthListContainer)
        meterListContainer = findViewById(R.id.meterListContainer)

        setupSpinners()
        loadStatistics()
    }

    private fun setupSpinners() {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val years = dbHelper.getAllReadings()
            .mapNotNull { it.date.take(4).toIntOrNull() }
            .plus(currentYear)
            .distinct()
            .sortedDescending()
        selectedYear = currentYear
        val yearAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, years.map { it.toString() })
        yearAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerYear.adapter = yearAdapter

        objects = dbHelper.getAllObjects()
        val objectNames = mutableListOf("Все объекты")
        objectNames.addAll(objects.map { it.name })
        val objectAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, objectNames)
        objectAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerObject.adapter = objectAdapter

        val metricAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            listOf(getString(R.string.metric_consumption), getString(R.string.metric_cost))
        )
        metricAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerMetric.adapter = metricAdapter

        val monthAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, monthNames)
        monthAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerMonth.adapter = monthAdapter
        spinnerMonth.setSelection(selectedMonth - 1)

        spinnerYear.onItemSelectedListener = simpleListener {
            val position = spinnerYear.selectedItemPosition
            if (position in years.indices) {
                selectedYear = years[position]
                loadStatistics()
            }
        }
        spinnerObject.onItemSelectedListener = simpleListener {
            val position = spinnerObject.selectedItemPosition
            selectedObjectId = if (position <= 0 || position > objects.size) null else objects[position - 1].id
            loadStatistics()
        }
        spinnerMetric.onItemSelectedListener = simpleListener {
            metricIsCost = spinnerMetric.selectedItemPosition == 1
            loadStatistics()
        }
        spinnerMonth.onItemSelectedListener = simpleListener {
            val position = spinnerMonth.selectedItemPosition
            if (position in monthNames.indices) {
                selectedMonth = position + 1
                renderMonthMeters()
            }
        }
    }

    private fun simpleListener(onSelected: () -> Unit): android.widget.AdapterView.OnItemSelectedListener {
        return object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                onSelected()
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }
    }

    private fun loadStatistics() {
        val meters = dbHelper.getAllMeters()
        val readings = dbHelper.getAllReadings()
        val objectNames = dbHelper.getAllObjects().associate { it.id to it.name }
        val meterInfos = meters.map {
            YearStatisticsCalculator.MeterInfo(
                id = it.id,
                name = it.name,
                type = it.type,
                objectId = it.objectId,
                objectName = objectNames[it.objectId] ?: "",
                initialReading = it.initialReading.toDouble(),
                tariff = it.tariff.toDouble()
            )
        }
        val readingInfos = readings.map {
            YearStatisticsCalculator.ReadingInfo(
                id = it.id,
                meterId = it.meterId,
                value = it.value.toDouble(),
                date = it.date
            )
        }
        val stat = YearStatisticsCalculator.calculate(selectedYear, meterInfos, readingInfos, selectedObjectId)
        renderSummary(stat)
        renderCharts(stat)
        renderMonths(stat)
        renderMonthMeters(stat)
    }

    private fun renderSummary(stat: YearStatisticsCalculator.YearStat) {
        tvYearSummary.text = getString(R.string.year_consumption_label, stat.year.toString())
        tvTotalConsumption.text = if (stat.hasData) formatNumber(stat.totalConsumption) else getString(R.string.no_data)
        tvTotalCost.text = if (stat.hasData) {
            getString(R.string.reference_cost_value, formatMoney(stat.totalCost))
        } else {
            getString(R.string.no_data)
        }
        val change = stat.changeVsPrevYearPercent
        tvYearComparison.text = when {
            change != null -> getString(R.string.year_comparison_value, formatPercent(change))
            stat.hasData -> getString(R.string.no_comparison_data)
            else -> getString(R.string.no_data_year)
        }
    }

    private fun renderCharts(stat: YearStatisticsCalculator.YearStat) {
        val accentColor = ContextCompat.getColor(this, R.color.accent)
        val warningColor = ContextCompat.getColor(this, R.color.warning)
        val textColor = ContextCompat.getColor(this, R.color.text_primary)

        barChart.description.isEnabled = false
        barChart.legend.textColor = textColor
        barChart.xAxis.textColor = textColor
        barChart.axisLeft.textColor = textColor
        barChart.axisRight.textColor = textColor
        barChart.axisRight.isEnabled = false
        barChart.axisLeft.axisMinimum = 0f
        barChart.xAxis.position = XAxis.XAxisPosition.BOTTOM
        barChart.xAxis.setDrawGridLines(false)
        barChart.xAxis.granularity = 1f
        barChart.xAxis.isGranularityEnabled = true

        val monthsWithData = stat.months.filter { it.hasData }
        if (monthsWithData.isEmpty()) {
            barChart.clear()
            barChart.visibility = View.GONE
            tvEmptyBar.visibility = View.VISIBLE
        } else {
            barChart.visibility = View.VISIBLE
            tvEmptyBar.visibility = View.GONE
            val labels = mutableListOf<String>()
            val entries = mutableListOf<BarEntry>()
            val colors = mutableListOf<Int>()
            monthsWithData.forEachIndexed { index, month ->
                val value = if (metricIsCost) month.cost else month.consumption
                entries.add(BarEntry(index.toFloat(), value.toFloat()))
                labels.add(monthNames[month.month - 1].take(3))
                colors.add(if (month.hasInvalidData) warningColor else accentColor)
            }
            val dataSet = BarDataSet(entries, if (metricIsCost) {
                getString(R.string.metric_cost)
            } else {
                getString(R.string.metric_consumption)
            })
            dataSet.setColors(colors)
            dataSet.valueTextColor = textColor
            dataSet.valueTextSize = 10f
            val barData = BarData(dataSet)
            barData.barWidth = 0.6f
            barChart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            barChart.xAxis.labelCount = labels.size
            barChart.data = barData
            barChart.invalidate()
        }

        val peak = monthsWithData.maxByOrNull { it.consumption }
        tvPeak.text = if (peak != null) {
            getString(R.string.peak_consumption, monthNames[peak.month - 1], formatNumber(peak.consumption))
        } else {
            getString(R.string.no_peak_data)
        }

        pieChart.description.isEnabled = false
        pieChart.legend.textColor = textColor
        pieChart.setEntryLabelColor(textColor)
        pieChart.setUsePercentValues(false)

        val byType = mutableMapOf<String, Double>()
        for (item in stat.meterMonths) {
            if (item.hasReadings && item.consumption > 0.0) {
                val type = item.type.ifBlank { getString(R.string.other_type) }
                byType[type] = byType.getOrDefault(type, 0.0) + item.consumption
            }
        }
        val pieTotal = byType.values.sum()
        if (pieTotal <= 0.0) {
            pieChart.clear()
            pieChart.visibility = View.GONE
            tvEmptyPie.visibility = View.VISIBLE
        } else {
            pieChart.visibility = View.VISIBLE
            tvEmptyPie.visibility = View.GONE
            val pieEntries = byType.map { (type, value) -> PieEntry(value.toFloat(), type) }
            val pieDataSet = PieDataSet(pieEntries, "")
            pieDataSet.setColors(
                listOf(accentColor, warningColor, ContextCompat.getColor(this, R.color.success), textColor)
            )
            pieDataSet.valueTextColor = textColor
            pieDataSet.valueTextSize = 11f
            pieChart.data = PieData(pieDataSet)
            pieChart.invalidate()
        }
    }

    private fun renderMonths(stat: YearStatisticsCalculator.YearStat) {
        monthListContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        for (month in stat.months) {
            val row = inflater.inflate(R.layout.item_year_month, monthListContainer, false)
            row.findViewById<TextView>(R.id.tvMonthName).text = monthNames[month.month - 1]
            val consumptionView = row.findViewById<TextView>(R.id.tvMonthConsumption)
            val costView = row.findViewById<TextView>(R.id.tvMonthCost)
            val comparisonView = row.findViewById<TextView>(R.id.tvMonthComparison)
            val statusView = row.findViewById<TextView>(R.id.tvMonthStatus)

            if (month.hasData) {
                consumptionView.text = formatNumber(month.consumption)
                costView.text = getString(R.string.reference_cost_value, formatMoney(month.cost))
                comparisonView.text = buildComparisonText(month)
            } else {
                consumptionView.text = getString(R.string.no_data)
                costView.text = ""
                comparisonView.text = getString(R.string.no_comparison_data)
            }

            if (month.hasInvalidData) {
                statusView.visibility = View.VISIBLE
                statusView.text = getString(R.string.check_data)
            } else {
                statusView.visibility = View.GONE
            }
            monthListContainer.addView(row)
        }
    }

    private fun buildComparisonText(month: YearStatisticsCalculator.MonthStat): String {
        val parts = mutableListOf<String>()
        month.changeVsPrevMonthPercent?.let {
            parts.add(getString(R.string.change_vs_prev_month, formatPercent(it)))
        }
        month.changeVsSameMonthLastYearPercent?.let {
            parts.add(getString(R.string.change_vs_same_month_last_year, formatPercent(it)))
        }
        return if (parts.isEmpty()) getString(R.string.no_comparison_data) else parts.joinToString("\n")
    }

    private fun renderMonthMeters(stat: YearStatisticsCalculator.YearStat? = null) {
        val currentStat = stat ?: buildCurrentStat()
        meterListContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        val rows = currentStat.meterMonths.filter { it.month == selectedMonth && it.hasReadings }
        if (rows.isEmpty()) {
            tvEmptyMeters.visibility = View.VISIBLE
            return
        }
        tvEmptyMeters.visibility = View.GONE
        for (item in rows) {
            val row = inflater.inflate(R.layout.item_meter_month, meterListContainer, false)
            row.findViewById<TextView>(R.id.tvMeterMonthName).text = item.meterName
            val objectLabel = if (item.objectName.isBlank()) "" else "${item.objectName} · "
            row.findViewById<TextView>(R.id.tvMeterMonthDetails).text =
                "${objectLabel}${item.type.ifBlank { getString(R.string.other_type) }}"
            val valueView = row.findViewById<TextView>(R.id.tvMeterMonthValue)
            val statusView = row.findViewById<TextView>(R.id.tvMeterMonthStatus)
            when {
                item.hasInvalidData && !item.hasValidConsumption -> {
                    valueView.text = getString(R.string.check_data)
                    statusView.visibility = View.GONE
                }
                item.hasInvalidData -> {
                    valueView.text = formatNumber(item.consumption)
                    statusView.visibility = View.VISIBLE
                    statusView.text = getString(R.string.check_data)
                }
                else -> {
                    valueView.text = formatNumber(item.consumption)
                    statusView.visibility = View.GONE
                }
            }
            row.findViewById<TextView>(R.id.tvMeterMonthCost).text =
                getString(R.string.reference_cost_value, formatMoney(item.cost))
            meterListContainer.addView(row)
        }
    }

    private fun buildCurrentStat(): YearStatisticsCalculator.YearStat {
        val meters = dbHelper.getAllMeters()
        val readings = dbHelper.getAllReadings()
        val objectNames = dbHelper.getAllObjects().associate { it.id to it.name }
        val meterInfos = meters.map {
            YearStatisticsCalculator.MeterInfo(
                id = it.id,
                name = it.name,
                type = it.type,
                objectId = it.objectId,
                objectName = objectNames[it.objectId] ?: "",
                initialReading = it.initialReading.toDouble(),
                tariff = it.tariff.toDouble()
            )
        }
        val readingInfos = readings.map {
            YearStatisticsCalculator.ReadingInfo(
                id = it.id,
                meterId = it.meterId,
                value = it.value.toDouble(),
                date = it.date
            )
        }
        return YearStatisticsCalculator.calculate(selectedYear, meterInfos, readingInfos, selectedObjectId)
    }

    private fun formatNumber(value: Double): String = String.format(Locale.getDefault(), "%.2f", value)

    private fun formatMoney(value: Double): String = String.format(Locale.getDefault(), "%.2f ₽", value)

    private fun formatPercent(value: Double): String = String.format(Locale.getDefault(), "%+.1f%%", value)
}
