package com.example.meterreader

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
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
    private lateinit var spinnerResourceType: Spinner
    private lateinit var spinnerMetric: Spinner
    private lateinit var spinnerMonth: Spinner
    private lateinit var monthListContainer: LinearLayout
    private lateinit var meterListContainer: LinearLayout
    private lateinit var typeListContainer: LinearLayout

    private val monthNames = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
    )

    private var objects = listOf<ObjectData>()
    private var selectedYear = Calendar.getInstance().get(Calendar.YEAR)
    private var selectedObjectId: Long? = null
    private var selectedTypeKey: String? = null
    private var metricIsCost = false
    private var selectedMonth = Calendar.getInstance().get(Calendar.MONTH) + 1
    private var isUpdatingTypeSpinner = false
    private var typeAdapterLabels = listOf<String>()
    private var typeKeys = listOf<String>()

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
        spinnerResourceType = findViewById(R.id.spinnerResourceType)
        spinnerMetric = findViewById(R.id.spinnerMetric)
        spinnerMonth = findViewById(R.id.spinnerMonth)
        monthListContainer = findViewById(R.id.monthListContainer)
        meterListContainer = findViewById(R.id.meterListContainer)
        typeListContainer = findViewById(R.id.typeListContainer)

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
        val savedObjectId = getSharedPreferences("settings", MODE_PRIVATE).getLong("current_object_id", -1L)
        val savedIndex = objects.indexOfFirst { it.id == savedObjectId }
        if (savedIndex >= 0) {
            selectedObjectId = savedObjectId
            spinnerObject.setSelection(savedIndex + 1)
        }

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
        spinnerResourceType.onItemSelectedListener = simpleListener {
            if (isUpdatingTypeSpinner) return@simpleListener
            val position = spinnerResourceType.selectedItemPosition
            if (position in typeKeys.indices) {
                selectedTypeKey = typeKeys[position]
                loadStatistics()
            }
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

    private fun simpleListener(onSelected: () -> Unit): AdapterView.OnItemSelectedListener {
        return object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                onSelected()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun loadStatistics() {
        val stat = buildCurrentStat()
        updateResourceTypeSpinner(stat)
        val selectedType = stat.types.firstOrNull { it.resourceTypeKey == selectedTypeKey }
        renderTypeList(stat)
        renderSummary(stat, selectedType)
        renderCharts(selectedType)
        renderMonths(selectedType)
        renderMonthMeters(stat, selectedType)
    }

    private fun updateResourceTypeSpinner(stat: YearStatisticsCalculator.YearStat) {
        val labels = stat.types.map { displayTypeName(it) }
        if (labels == typeAdapterLabels && stat.types.map { it.resourceTypeKey } == typeKeys) return
        typeAdapterLabels = labels
        typeKeys = stat.types.map { it.resourceTypeKey }
        isUpdatingTypeSpinner = true
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerResourceType.adapter = adapter
        val selectedPosition = typeKeys.indexOf(selectedTypeKey)
        if (selectedPosition >= 0) {
            spinnerResourceType.setSelection(selectedPosition)
        } else {
            selectedTypeKey = typeKeys.firstOrNull()
            if (typeKeys.isNotEmpty()) spinnerResourceType.setSelection(0)
        }
        isUpdatingTypeSpinner = false
    }

    private fun displayTypeName(type: YearStatisticsCalculator.ResourceTypeStat): String {
        return type.resourceType.ifBlank { getString(R.string.unknown_resource_type) }
    }

    private fun renderTypeList(stat: YearStatisticsCalculator.YearStat) {
        typeListContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        for (type in stat.types) {
            val row = inflater.inflate(R.layout.item_resource_type, typeListContainer, false)
            row.findViewById<TextView>(R.id.tvResourceTypeName).text = displayTypeName(type)
            val consumptionView = row.findViewById<TextView>(R.id.tvResourceTypeConsumption)
            val costView = row.findViewById<TextView>(R.id.tvResourceTypeCost)
            val comparisonView = row.findViewById<TextView>(R.id.tvResourceTypeComparison)
            val statusView = row.findViewById<TextView>(R.id.tvResourceTypeStatus)

            if (type.hasData) {
                consumptionView.text = formatNumber(type.totalConsumption)
                costView.text = getString(R.string.reference_cost_value, formatMoney(type.totalCost))
                comparisonView.text = type.changeVsPrevYearPercent?.let {
                    getString(R.string.year_comparison_value, formatPercent(it))
                } ?: getString(R.string.no_comparison_data)
            } else {
                consumptionView.text = getString(R.string.no_data)
                costView.text = ""
                comparisonView.text = getString(R.string.no_comparison_data)
            }
            if (type.hasInvalidData) {
                statusView.visibility = View.VISIBLE
                statusView.text = getString(R.string.check_data)
            } else {
                statusView.visibility = View.GONE
            }
            typeListContainer.addView(row)
        }
    }

    private fun renderSummary(
        stat: YearStatisticsCalculator.YearStat,
        selectedType: YearStatisticsCalculator.ResourceTypeStat?
    ) {
        if (selectedType == null) {
            tvYearSummary.text = getString(R.string.year_consumption_label, stat.year.toString())
            tvTotalConsumption.text = getString(R.string.no_data)
            tvTotalCost.text = getString(R.string.no_data)
            tvYearComparison.text = getString(R.string.no_data_year)
            return
        }
        tvYearSummary.text = getString(
            R.string.year_consumption_type_label,
            stat.year.toString(),
            displayTypeName(selectedType)
        )
        tvTotalConsumption.text = if (selectedType.hasData) {
            formatNumber(selectedType.totalConsumption)
        } else {
            getString(R.string.no_data)
        }
        tvTotalCost.text = if (selectedType.hasData) {
            getString(R.string.reference_cost_value, formatMoney(selectedType.totalCost))
        } else {
            getString(R.string.no_data)
        }
        val change = selectedType.changeVsPrevYearPercent
        tvYearComparison.text = when {
            change != null -> getString(R.string.year_comparison_value, formatPercent(change))
            selectedType.hasData -> getString(R.string.no_comparison_data)
            else -> getString(R.string.no_data_year)
        }
    }

    private fun renderCharts(selectedType: YearStatisticsCalculator.ResourceTypeStat?) {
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

        val monthsWithData = selectedType?.months?.filter { it.hasData }.orEmpty()
        if (selectedType == null || monthsWithData.isEmpty()) {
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
            val dataSet = BarDataSet(entries, displayTypeName(selectedType))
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

        // Pie shows the share of meters of one selected resource type only.
        val byMeter = mutableMapOf<String, Double>()
        for (item in selectedType?.meterMonths.orEmpty()) {
            if (item.hasReadings && item.consumption > 0.0) {
                byMeter[item.meterName] = byMeter.getOrDefault(item.meterName, 0.0) + item.consumption
            }
        }
        val pieTotal = byMeter.values.sum()
        if (selectedType == null || pieTotal <= 0.0) {
            pieChart.clear()
            pieChart.visibility = View.GONE
            tvEmptyPie.visibility = View.VISIBLE
        } else {
            pieChart.visibility = View.VISIBLE
            tvEmptyPie.visibility = View.GONE
            val pieEntries = byMeter.map { (name, value) -> PieEntry(value.toFloat(), name) }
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

    private fun renderMonths(selectedType: YearStatisticsCalculator.ResourceTypeStat?) {
        monthListContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        val months = selectedType?.months.orEmpty()
        for (monthNumber in 1..12) {
            val month = months.firstOrNull { it.month == monthNumber }
            val row = inflater.inflate(R.layout.item_year_month, monthListContainer, false)
            row.findViewById<TextView>(R.id.tvMonthName).text = monthNames[monthNumber - 1]
            val consumptionView = row.findViewById<TextView>(R.id.tvMonthConsumption)
            val costView = row.findViewById<TextView>(R.id.tvMonthCost)
            val comparisonView = row.findViewById<TextView>(R.id.tvMonthComparison)
            val statusView = row.findViewById<TextView>(R.id.tvMonthStatus)

            if (month != null && month.hasData) {
                consumptionView.text = formatNumber(month.consumption)
                costView.text = getString(R.string.reference_cost_value, formatMoney(month.cost))
                comparisonView.text = buildComparisonText(month)
            } else {
                consumptionView.text = getString(R.string.no_data)
                costView.text = ""
                comparisonView.text = getString(R.string.no_comparison_data)
            }

            if (month != null && month.hasInvalidData) {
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

    private fun renderMonthMeters() {
        val stat = buildCurrentStat()
        val selectedType = stat.types.firstOrNull { it.resourceTypeKey == selectedTypeKey }
        renderMonthMeters(stat, selectedType)
    }

    private fun renderMonthMeters(
        stat: YearStatisticsCalculator.YearStat,
        selectedType: YearStatisticsCalculator.ResourceTypeStat?
    ) {
        meterListContainer.removeAllViews()
        if (selectedType == null) {
            tvEmptyMeters.visibility = View.VISIBLE
            return
        }
        val inflater = LayoutInflater.from(this)
        val typeLabel = displayTypeName(selectedType)
        val rows = selectedType.meterMonths
            .filter { it.month == selectedMonth && it.hasReadings }
        if (rows.isEmpty()) {
            tvEmptyMeters.visibility = View.VISIBLE
            return
        }
        tvEmptyMeters.visibility = View.GONE
        for (item in rows) {
            val row = inflater.inflate(R.layout.item_meter_month, meterListContainer, false)
            row.findViewById<TextView>(R.id.tvMeterMonthName).text = item.meterName
            val objectLabel = if (item.objectName.isBlank()) "" else "${item.objectName} · "
            row.findViewById<TextView>(R.id.tvMeterMonthDetails).text = objectLabel + typeLabel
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
