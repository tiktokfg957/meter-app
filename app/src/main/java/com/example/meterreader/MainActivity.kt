package com.example.meterreader

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.*
import androidx.core.view.doOnLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.yandex.mobile.ads.banner.BannerAdEventListener
import com.yandex.mobile.ads.banner.BannerAdSize
import com.yandex.mobile.ads.banner.BannerAdView
import com.yandex.mobile.ads.common.AdRequest
import com.yandex.mobile.ads.common.AdRequestError
import com.yandex.mobile.ads.common.ImpressionData
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*
import org.apache.poi.ss.usermodel.*
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import com.opencsv.CSVWriter
import com.example.meterreader.widget.WidgetUpdater
import kotlin.math.roundToInt

class MainActivity : BaseActivity() {

    private var bannerAdView: BannerAdView? = null
    private lateinit var bannerContainer: FrameLayout
    private var isBannerSizePending = false
    private var isBannerSizeSet = false
    private var isBannerLoading = false
    private var hasBannerLoaded = false
    private var retryBannerWhenRequestCompletes = false
    private var isActivityStarted = false
    private var isActivityDestroyed = false

    private lateinit var recyclerView: RecyclerView
    private lateinit var fabAdd: FloatingActionButton
    private lateinit var btnStats: Button
    private lateinit var btnHistory: Button
    private lateinit var btnGoals: Button
    private lateinit var btnExportCSV: Button
    private lateinit var btnExportExcel: Button
    private lateinit var btnSettings: Button
    private lateinit var btnSupport: Button
    private lateinit var btnObjects: Button
    private lateinit var btnAchievements: Button
    private lateinit var tvTotalMonth: TextView
    private lateinit var spinnerObjects: Spinner
    private lateinit var cardTip: View
    private lateinit var tvTipTitle: TextView
    private lateinit var tvTipText: TextView
    private lateinit var dbHelper: DatabaseHelper

    private var currentObjectId = 0L
    private var objectsList = listOf<ObjectData>()
    private var objectAdapter: ArrayAdapter<ObjectData>? = null
    private var isRefreshingObjects = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dbHelper = DatabaseHelper(this)

        recyclerView = findViewById(R.id.recyclerView)
        fabAdd = findViewById(R.id.fabAdd)
        btnStats = findViewById(R.id.btnStats)
        btnHistory = findViewById(R.id.btnHistory)
        btnGoals = findViewById(R.id.btnGoals)
        btnExportCSV = findViewById(R.id.btnExportCSV)
        btnExportExcel = findViewById(R.id.btnExportExcel)
        btnSettings = findViewById(R.id.btnSettings)
        btnSupport = findViewById(R.id.btnSupport)
        btnObjects = findViewById(R.id.btnObjects)
        btnAchievements = findViewById(R.id.btnAchievements)
        tvTotalMonth = findViewById(R.id.tvTotalMonth)
        spinnerObjects = findViewById(R.id.spinnerObjects)
        cardTip = findViewById(R.id.cardTip)
        tvTipTitle = findViewById(R.id.tvTipTitle)
        tvTipText = findViewById(R.id.tvTipText)

        // Кнопка поддержки
        btnSupport.setOnClickListener {
            startActivity(Intent(this, SupportChatActivity::class.java))
        }

        recyclerView.layoutManager = LinearLayoutManager(this)

        spinnerObjects.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                if (isRefreshingObjects) return
                val selected = objectsList.getOrNull(position) ?: return
                if (selected.id == currentObjectId) return
                currentObjectId = selected.id
                saveCurrentObjectId(currentObjectId)
                WidgetUpdater.updateAll(this@MainActivity)
                loadMeters()
                loadTip()
            }
            override fun onNothingSelected(parent: AdapterView<*>) {}
        }
        refreshObjects()

        fabAdd.setOnClickListener {
            startActivity(Intent(this, AddMeterActivity::class.java))
        }

        btnStats.setOnClickListener {
            startActivity(Intent(this, StatisticsActivity::class.java))
        }

        btnHistory.setOnClickListener {
            startActivity(Intent(this, ReadingHistoryActivity::class.java))
        }

        btnGoals.setOnClickListener {
            startActivity(Intent(this, GoalsActivity::class.java))
        }

        btnExportCSV.setOnClickListener {
            exportToCSV()
        }

        btnExportExcel.setOnClickListener {
            if (isProActive()) {
                exportToExcel()
            } else {
                Toast.makeText(this, "Функция доступна в PRO версии. Активируйте в настройках", Toast.LENGTH_LONG).show()
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        }

        btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        btnObjects.setOnClickListener {
            startActivity(Intent(this, ObjectsActivity::class.java))
        }

        btnAchievements.setOnClickListener {
            startActivity(Intent(this, com.example.meterreader.ui.achievements.AchievementsActivity::class.java))
        }

        val btnVK = findViewById<Button>(R.id.btnVK)
        btnVK.setOnClickListener {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://vk.com/club236967018"))
            startActivity(intent)
        }

        val tvProBadge = findViewById<TextView>(R.id.tvProBadge)
        tvProBadge.setOnClickListener {
            val dialog = ProDialogFragment()
            dialog.show(supportFragmentManager, "pro_dialog")
        }

        // ========== БАННЕР ЯНДЕКС (ИСПРАВЛЕННЫЙ) ==========
        bannerContainer = findViewById(R.id.bannerContainer)
        initializeBanner()
        // =================================================

        checkOnboarding()
        loadMeters()
    }

    private fun initializeBanner() {
        if (isActivityDestroyed) return
        val existingBanner = bannerAdView
        if (existingBanner != null) {
            configureBannerSize(existingBanner)
            return
        }

        bannerContainer.visibility = View.VISIBLE
        val bannerView = BannerAdView(this)
        bannerView.setBannerAdEventListener(object : BannerAdEventListener {
            override fun onAdLoaded() {
                if (bannerAdView !== bannerView || isActivityDestroyed) return
                isBannerLoading = false
                hasBannerLoaded = true
                retryBannerWhenRequestCompletes = false
                bannerContainer.visibility = View.VISIBLE
            }
            override fun onAdFailedToLoad(error: AdRequestError) {
                if (bannerAdView !== bannerView || isActivityDestroyed) return
                isBannerLoading = false
                hasBannerLoaded = false
                val retryAfterReturn = retryBannerWhenRequestCompletes && isActivityStarted
                retryBannerWhenRequestCompletes = false
                Log.e("MainActivity", "Yandex banner failed to load: ${error.description}; error=$error")
                bannerContainer.visibility = View.GONE
                if (retryAfterReturn) {
                    bannerContainer.post { loadBannerIfNeeded() }
                }
            }
            override fun onAdClicked() {}
            override fun onImpression(impressionData: ImpressionData?) {}
        })
        bannerContainer.addView(bannerView)
        bannerAdView = bannerView
        configureBannerSize(bannerView)
    }

    private fun configureBannerSize(banner: BannerAdView) {
        if (isBannerSizeSet || isBannerSizePending || isActivityDestroyed) return
        bannerContainer.visibility = View.VISIBLE
        isBannerSizePending = true
        bannerContainer.doOnLayout {
            isBannerSizePending = false
            if (bannerAdView !== banner || isActivityDestroyed) return@doOnLayout
            val widthPx = bannerContainer.width - bannerContainer.paddingLeft - bannerContainer.paddingRight
            if (widthPx <= 0) {
                Log.w("MainActivity", "Yandex banner container has no measured width; will retry on next start")
                return@doOnLayout
            }
            val bannerWidthDp = (widthPx / resources.displayMetrics.density).roundToInt()
            banner.setAdSize(BannerAdSize.sticky(this, bannerWidthDp))
            isBannerSizeSet = true
            loadBannerIfNeeded()
        }
    }

    private fun loadBannerIfNeeded() {
        if (!isActivityStarted || isActivityDestroyed || !isBannerSizeSet || isBannerLoading || hasBannerLoaded) return
        val banner = bannerAdView ?: return
        bannerContainer.visibility = View.VISIBLE
        isBannerLoading = true
        banner.loadAd(AdRequest.Builder("R-M-18995591-1").build())
    }

    override fun onStart() {
        super.onStart()
        isActivityStarted = true
        initializeBanner()
        if (isBannerLoading) {
            retryBannerWhenRequestCompletes = true
        } else {
            loadBannerIfNeeded()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshObjects()
        loadMeters()
        loadTip()
        WidgetUpdater.updateAll(this)
    }

    private fun refreshObjects() {
        val freshObjects = dbHelper.getAllObjects()
        val savedObjectId = getSharedPreferences("settings", MODE_PRIVATE).getLong("current_object_id", -1L)
        val targetObject = freshObjects.find { it.id == savedObjectId }
            ?: freshObjects.find { it.id == currentObjectId && currentObjectId != 0L }
            ?: freshObjects.find { it.isDefault }
            ?: freshObjects.firstOrNull()
        isRefreshingObjects = true
        objectsList = freshObjects
        objectAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, objectsList)
        objectAdapter!!.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerObjects.adapter = objectAdapter
        if (targetObject != null) {
            currentObjectId = targetObject.id
            saveCurrentObjectId(currentObjectId)
            spinnerObjects.setSelection(objectsList.indexOf(targetObject))
        } else {
            currentObjectId = 0L
        }
        isRefreshingObjects = false
    }

    private fun saveCurrentObjectId(objectId: Long) {
        getSharedPreferences("settings", MODE_PRIVATE)
            .edit()
            .putLong("current_object_id", objectId)
            .apply()
    }

    override fun onStop() {
        isActivityStarted = false
        retryBannerWhenRequestCompletes = false
        super.onStop()
    }

    override fun onDestroy() {
        isActivityDestroyed = true
        isActivityStarted = false
        isBannerSizePending = false
        isBannerSizeSet = false
        isBannerLoading = false
        hasBannerLoaded = false
        val banner = bannerAdView
        bannerAdView = null
        banner?.destroy()
        super.onDestroy()
    }

    private fun loadMeters() {
        val meters = dbHelper.getAllMeters(currentObjectId)
        val adapter = MeterAdapter(
            meters = meters,
            onItemClick = { meter ->
                val intent = Intent(this, AddReadingActivity::class.java)
                intent.putExtra("meter_id", meter.id)
                startActivity(intent)
            },
            onItemLongClick = { meter ->
                val intent = Intent(this, AddMeterActivity::class.java)
                intent.putExtra("meter_id", meter.id)
                startActivity(intent)
            },
            onDeleteClick = { meter -> confirmDeleteMeter(meter) }
        )
        recyclerView.adapter = adapter
        updateTotalForCurrentMonth()
    }

    private fun confirmDeleteMeter(meter: Meter) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.meter_delete_title)
            .setMessage(getString(R.string.meter_delete_message, meter.name))
            .setPositiveButton(R.string.delete) { _, _ ->
                dbHelper.deleteMeter(meter.id)
                WidgetUpdater.updateAll(this)
                loadMeters()
                loadTip()
                Toast.makeText(this, R.string.meter_deleted, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun updateTotalForCurrentMonth() {
        val meters = dbHelper.getAllMeters(currentObjectId)
        val readings = dbHelper.getAllReadings()
        val currentMonth = SimpleDateFormat("yyyy-MM", Locale.ROOT).format(Date())
        val monthCost = com.example.meterreader.utils.MonthlyCostCalculator.calculate(
            meters = meters,
            readings = readings,
            monthKey = currentMonth
        )
        tvTotalMonth.text = String.format(Locale.ROOT, "%.2f ₽", monthCost.totalCost)
    }

    private fun loadTip() {
        val meters = dbHelper.getAllMeters(currentObjectId)
        val readings = dbHelper.getAllReadings()
        val calendar = Calendar.getInstance()
        val currentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(calendar.time)
        calendar.add(Calendar.MONTH, -1)
        val prevMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(calendar.time)

        var tipMessage: String? = null
        for (meter in meters) {
            val monthReadings = readings.filter { it.meterId == meter.id && it.date.startsWith(currentMonth) }.sortedBy { it.date }
            val prevMonthReadings = readings.filter { it.meterId == meter.id && it.date.startsWith(prevMonth) }.sortedBy { it.date }
            if (monthReadings.isNotEmpty() && prevMonthReadings.isNotEmpty()) {
                val currentDiff = monthReadings.last().value - (monthReadings.getOrNull(monthReadings.size - 2)?.value ?: meter.initialReading)
                val prevDiff = prevMonthReadings.last().value - (prevMonthReadings.getOrNull(prevMonthReadings.size - 2)?.value ?: meter.initialReading)
                if (prevDiff > 0) {
                    val change = (currentDiff - prevDiff) / prevDiff * 100
                    if (change > 20) {
                        tipMessage = when (meter.type) {
                            "Вода" -> "Расход воды вырос на ${"%.0f".format(change)}% по сравнению с прошлым месяцем. Проверьте краны и сантехнику!"
                            "Свет" -> "Расход электроэнергии вырос на ${"%.0f".format(change)}%. Возможно, оставлены включёнными приборы в режиме ожидания."
                            "Газ" -> "Расход газа вырос на ${"%.0f".format(change)}%. Проверьте, нет ли утечек."
                            else -> "Расход по счётчику ${meter.name} вырос на ${"%.0f".format(change)}%."
                        }
                        break
                    }
                }
            }
        }

        if (tipMessage != null) {
            tvTipText.text = tipMessage
            cardTip.visibility = View.VISIBLE
        } else {
            cardTip.visibility = View.GONE
        }
    }

    private fun checkOnboarding() {
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val lastVersion = prefs.getInt("last_version_code", 0)
        val currentVersion = packageManager.getPackageInfo(packageName, 0).versionCode
        if (currentVersion > lastVersion) {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.changelog_1_1_0_title))
                .setMessage(getString(R.string.changelog_1_1_0_text))
                .setPositiveButton(getString(R.string.changelog_ok), null)
                .show()
            prefs.edit().putInt("last_version_code", currentVersion).apply()
        }
    }

    private fun formatDecimal(value: Float): String {
        return String.format(Locale.ROOT, "%.2f", value)
    }

    private fun exportToCSV() {
        try {
            val objects = dbHelper.getAllObjects()
            val meters = dbHelper.getAllMeters()
            val readings = dbHelper.getAllReadings()
            val downloadsDir = getExternalFilesDir(null)?.absolutePath ?: filesDir.absolutePath
            val file = File(downloadsDir, "meter_readings_${System.currentTimeMillis()}.csv")

            java.io.OutputStreamWriter(java.io.FileOutputStream(file), Charsets.UTF_8).use { writer ->
                // BOM помогает Excel открыть русский CSV в правильной кодировке.
                writer.write("\uFEFF")
                CSVWriter(writer).use { csvWriter ->
                    csvWriter.writeNext(arrayOf(
                        "Объект", "ID счётчика", "Название", "Тип", "Дата", "Показания", "Разница", "Стоимость"
                    ))
                    for (obj in objects) {
                        val objectMeters = meters.filter { it.objectId == obj.id }
                        for (meter in objectMeters) {
                            val meterReadings = readings
                                .filter { it.meterId == meter.id }
                                .sortedWith(compareBy<Reading> { it.date }.thenBy { it.id })
                            for (i in meterReadings.indices) {
                                val reading = meterReadings[i]
                                val diff = if (i > 0) {
                                    reading.value - meterReadings[i - 1].value
                                } else {
                                    reading.value - meter.initialReading
                                }
                                val cost = diff * meter.tariff
                                csvWriter.writeNext(arrayOf(
                                    obj.name,
                                    meter.id.toString(),
                                    meter.name,
                                    meter.type,
                                    reading.date,
                                    formatDecimal(reading.value),
                                    formatDecimal(diff),
                                    formatDecimal(cost)
                                ))
                            }
                        }
                    }
                }
            }
            Toast.makeText(this, "CSV сохранён: ${file.absolutePath}", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun exportToExcel() {
        try {
            val objects = dbHelper.getAllObjects()
            val meters = dbHelper.getAllMeters()
            val readings = dbHelper.getAllReadings()
            val workbook: Workbook = XSSFWorkbook()
            val sheet = workbook.createSheet("Показания")
            val headerRow = sheet.createRow(0)
            val headers = listOf("Объект", "ID счётчика", "Название", "Тип", "Дата", "Показания", "Разница", "Стоимость")
            headers.forEachIndexed { index, title -> headerRow.createCell(index).setCellValue(title) }
            var rowNum = 1
            for (obj in objects) {
                val objectMeters = meters.filter { it.objectId == obj.id }
                for (meter in objectMeters) {
                    val meterReadings = readings
                        .filter { it.meterId == meter.id }
                        .sortedWith(compareBy<Reading> { it.date }.thenBy { it.id })
                    for (i in meterReadings.indices) {
                        val reading = meterReadings[i]
                        val diff = if (i > 0) {
                            reading.value - meterReadings[i - 1].value
                        } else {
                            reading.value - meter.initialReading
                        }
                        val cost = diff * meter.tariff
                        val row = sheet.createRow(rowNum++)
                        row.createCell(0).setCellValue(obj.name)
                        row.createCell(1).setCellValue(meter.id.toDouble())
                        row.createCell(2).setCellValue(meter.name)
                        row.createCell(3).setCellValue(meter.type)
                        row.createCell(4).setCellValue(reading.date)
                        row.createCell(5).setCellValue(reading.value.toDouble())
                        row.createCell(6).setCellValue(diff.toDouble())
                        row.createCell(7).setCellValue(cost.toDouble())
                    }
                }
            }
            val downloadsDir = getExternalFilesDir(null)?.absolutePath ?: filesDir.absolutePath
            val file = File(downloadsDir, "meter_readings_${System.currentTimeMillis()}.xlsx")
            file.outputStream().use { outputStream -> workbook.write(outputStream) }
            workbook.close()
            Toast.makeText(this, "Excel сохранён: ${file.absolutePath}", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun isProActive(): Boolean {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val isPro = prefs.getBoolean("isPro", false)
        val expiry = prefs.getLong("proExpiryDate", 0)
        return isPro || expiry > System.currentTimeMillis()
    }
}
