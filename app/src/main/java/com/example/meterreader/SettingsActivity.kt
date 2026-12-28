package com.example.meterreader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.meterreader.databinding.ActivitySettingsBinding
import com.example.meterreader.utils.ReminderManager
import com.example.meterreader.utils.ThemeManager
import com.example.meterreader.ui.achievements.AchievementsActivity

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            saveReminder(enabled = true)
        } else {
            binding.switchReminderEnabled.isChecked = false
            saveReminder(enabled = false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Настройки"

        setupThemeSelector()
        setupReminderSelector()

        binding.btnObjects.setOnClickListener {
            startActivity(Intent(this, ObjectsActivity::class.java))
        }

        binding.btnAchievements.setOnClickListener {
            startActivity(Intent(this, AchievementsActivity::class.java))
        }
    }

    private fun setupReminderSelector() {
        ReminderManager.migrateLegacyPrefs(this)

        val days = (1..31).map { it.toString() }.toTypedArray()
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, days)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerReminderDay.adapter = adapter

        val savedDay = ReminderManager.getReminderDay(this)
        binding.spinnerReminderDay.setSelection(savedDay - 1)

        val enabled = ReminderManager.isReminderEnabled(this)
        binding.switchReminderEnabled.isChecked = enabled
        binding.spinnerReminderDay.isEnabled = enabled

        binding.switchReminderEnabled.setOnCheckedChangeListener { _, isChecked ->
            binding.spinnerReminderDay.isEnabled = isChecked
        }

        binding.btnSaveReminder.setOnClickListener {
            val enabledNow = binding.switchReminderEnabled.isChecked
            if (enabledNow && needsNotificationPermission()) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                saveReminder(enabledNow)
            }
        }
    }

    private fun needsNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED
    }

    private fun saveReminder(enabled: Boolean) {
        val selectedDay = binding.spinnerReminderDay.selectedItemPosition + 1
        ReminderManager.setReminder(this, selectedDay, enabled)
        if (enabled) {
            Toast.makeText(
                this,
                getString(R.string.reminder_saved_day, selectedDay),
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(this, R.string.reminder_disabled, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupThemeSelector() {
        val currentTheme = ThemeManager.getSavedTheme(this)
        when (currentTheme) {
            ThemeManager.THEME_LIGHT -> binding.radioLight.isChecked = true
            ThemeManager.THEME_DARK -> binding.radioDark.isChecked = true
            else -> binding.radioSystem.isChecked = true
        }

        binding.radioGroupTheme.setOnCheckedChangeListener { _, checkedId ->
            val selectedTheme = when (checkedId) {
                R.id.radioLight -> ThemeManager.THEME_LIGHT
                R.id.radioDark -> ThemeManager.THEME_DARK
                R.id.radioSystem -> ThemeManager.THEME_SYSTEM
                else -> return@setOnCheckedChangeListener
            }
            if (selectedTheme != ThemeManager.getSavedTheme(this)) {
                ThemeManager.saveTheme(this, selectedTheme)
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}
