package com.example.meterreader

import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.meterreader.utils.HistoryPeriod
import com.example.meterreader.utils.ReadingHistoryFilter
import com.example.meterreader.utils.ReadingHistoryItem
import com.example.meterreader.widget.WidgetUpdater
import java.time.LocalDate

class ReadingHistoryActivity : BaseActivity() {

    private lateinit var dbHelper: DatabaseHelper
    private lateinit var etSearch: EditText
    private lateinit var spinnerMeter: Spinner
    private lateinit var spinnerType: Spinner
    private lateinit var spinnerPeriod: Spinner
    private lateinit var tvCount: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var recyclerView: RecyclerView

    private var meters = listOf<Meter>()
    private var allItems = listOf<ReadingHistoryItem>()
    private var meterIds: List<Long?> = listOf(null)
    private var typeKeys: List<String?> = listOf(null)
    private var selectedMeterId: Long? = null
    private var selectedTypeKey: String? = null
    private var selectedPeriod = HistoryPeriod.ALL
    private var isUpdatingSpinners = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reading_history)

        dbHelper = DatabaseHelper(this)
        etSearch = findViewById(R.id.etHistorySearch)
        spinnerMeter = findViewById(R.id.spinnerHistoryMeter)
        spinnerType = findViewById(R.id.spinnerHistoryType)
        spinnerPeriod = findViewById(R.id.spinnerHistoryPeriod)
        tvCount = findViewById(R.id.tvHistoryCount)
        tvEmpty = findViewById(R.id.tvHistoryEmpty)
        recyclerView = findViewById(R.id.recyclerViewHistory)

        findViewById<TextView>(R.id.tvHistoryBack).setOnClickListener {
            finish()
        }

        recyclerView.layoutManager = LinearLayoutManager(this)

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                render()
            }
        })

        loadData()
        setupSpinners()
        render()
    }

    private fun loadData() {
        val currentObjectId = getSharedPreferences("settings", MODE_PRIVATE).getLong("current_object_id", -1L)
        meters = if (currentObjectId > 0L) dbHelper.getAllMeters(currentObjectId) else dbHelper.getAllMeters()
        val meterIds = meters.map { it.id }.toSet()
        val readings = dbHelper.getAllReadings().filter { it.meterId in meterIds }
        allItems = ReadingHistoryFilter.buildItems(readings, meters)
    }

    private fun setupSpinners() {
        isUpdatingSpinners = true

        val meterLabels = mutableListOf(getString(R.string.history_all_meters))
        val newMeterIds = mutableListOf<Long?>(null)
        meterIds = newMeterIds
        for (meter in meters) {
            meterLabels.add("${meter.name} (${typeDisplayName(meter.type)})")
            newMeterIds.add(meter.id)
        }
        setSpinnerItems(spinnerMeter, meterLabels)

        val typeLabels = mutableListOf(getString(R.string.history_all_types))
        val newTypeKeys = mutableListOf<String?>(null)
        typeKeys = newTypeKeys
        for (key in ReadingHistoryFilter.availableTypes(meters)) {
            typeLabels.add(typeDisplayNameForKey(key))
            newTypeKeys.add(key)
        }
        setSpinnerItems(spinnerType, typeLabels)

        val periods = listOf(
            HistoryPeriod.ALL,
            HistoryPeriod.LAST_30_DAYS,
            HistoryPeriod.LAST_90_DAYS,
            HistoryPeriod.THIS_YEAR
        )
        val periodLabels = listOf(
            getString(R.string.history_period_all),
            getString(R.string.history_period_30),
            getString(R.string.history_period_90),
            getString(R.string.history_period_year)
        )
        setSpinnerItems(spinnerPeriod, periodLabels)

        spinnerMeter.onItemSelectedListener = simpleListener {
            if (isUpdatingSpinners) return@simpleListener
            selectedMeterId = meterIds.getOrNull(spinnerMeter.selectedItemPosition)
            render()
        }
        spinnerType.onItemSelectedListener = simpleListener {
            if (isUpdatingSpinners) return@simpleListener
            selectedTypeKey = typeKeys.getOrNull(spinnerType.selectedItemPosition)
            render()
        }
        spinnerPeriod.onItemSelectedListener = simpleListener {
            if (isUpdatingSpinners) return@simpleListener
            selectedPeriod = periods.getOrNull(spinnerPeriod.selectedItemPosition) ?: HistoryPeriod.ALL
            render()
        }

        isUpdatingSpinners = false
    }

    private fun setSpinnerItems(spinner: Spinner, labels: List<String>) {
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
        spinner.setSelection(0)
    }

    private fun typeDisplayName(type: String): String {
        return type.trim().ifEmpty { getString(R.string.unknown_resource_type) }
    }

    private fun typeDisplayNameForKey(key: String): String {
        if (key.isEmpty()) return getString(R.string.unknown_resource_type)
        val original = meters.firstOrNull { ReadingHistoryFilter.normalizeType(it.type) == key }
            ?.type?.trim()
        return original?.takeIf { it.isNotEmpty() } ?: getString(R.string.unknown_resource_type)
    }

    private fun simpleListener(onSelected: () -> Unit): AdapterView.OnItemSelectedListener {
        return object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                onSelected()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun render() {
        val filtered = ReadingHistoryFilter.filter(
            items = allItems,
            query = etSearch.text?.toString().orEmpty(),
            meterId = selectedMeterId,
            typeKey = selectedTypeKey,
            period = selectedPeriod,
            today = LocalDate.now()
        )

        tvCount.text = getString(R.string.history_found_count, filtered.size)

        if (filtered.isEmpty()) {
            recyclerView.visibility = View.GONE
            tvEmpty.visibility = View.VISIBLE
            recyclerView.adapter = null
        } else {
            recyclerView.visibility = View.VISIBLE
            tvEmpty.visibility = View.GONE
            recyclerView.adapter = ReadingHistoryAdapter(filtered) { item ->
                confirmDelete(item)
            }
        }
    }

    private fun confirmDelete(item: ReadingHistoryItem) {
        val valueText = if (item.reading.value == item.reading.value.toLong().toFloat()) {
            item.reading.value.toLong().toString()
        } else {
            item.reading.value.toString()
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.history_delete_title)
            .setMessage(
                getString(
                    R.string.history_delete_message,
                    valueText,
                    item.reading.date
                )
            )
            .setPositiveButton(R.string.delete) { _, _ ->
                dbHelper.deleteReading(item.reading.id)
                WidgetUpdater.updateAll(this)
                val meterIds = meters.map { it.id }.toSet()
                allItems = ReadingHistoryFilter.buildItems(
                    dbHelper.getAllReadings().filter { it.meterId in meterIds },
                    meters
                )
                render()
                Toast.makeText(this, R.string.history_deleted, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
