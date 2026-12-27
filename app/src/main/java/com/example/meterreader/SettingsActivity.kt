package com.example.meterreader

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.meterreader.databinding.ActivitySettingsBinding
import com.example.meterreader.utils.ReminderManager
import com.example.meterreader.utils.ThemeManager

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Настройки"

        setupThemeSelector()

        // === Настройка напоминаний ===
        val days = (1..31).map { it.toString() }.toTypedArray()
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, days)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerReminderDay.adapter = adapter

        val prefs = getSharedPreferences("reminder_prefs", MODE_PRIVATE)
        val savedDay = prefs.getInt("reminder_day", -1)
        if (savedDay != -1) {
            binding.spinnerReminderDay.setSelection(savedDay - 1)
        }

        binding.btnSaveReminder.setOnClickListener {
            val selectedDay = binding.spinnerReminderDay.selectedItemPosition + 1
            prefs.edit().putInt("reminder_day", selectedDay).apply()
            ReminderManager.scheduleReminder(this)
            Toast.makeText(this, "Напоминание установлено на $selectedDay число", Toast.LENGTH_SHORT).show()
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
