package com.example.meterreader.ui.achievements

import android.os.Bundle
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.meterreader.BaseActivity
import com.example.meterreader.DatabaseHelper
import com.example.meterreader.databinding.ActivityAchievementsBinding
import com.example.meterreader.utils.AchievementManager

class AchievementsActivity : BaseActivity() {

    private lateinit var binding: ActivityAchievementsBinding
    private lateinit var adapter: AchievementsAdapter
    private lateinit var dbHelper: DatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAchievementsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = DatabaseHelper(this)

        val settings = getSharedPreferences("settings", MODE_PRIVATE)
        val savedObjectId = settings.getLong("current_object_id", -1L)
        val objects = dbHelper.getAllObjects()
        val objectId = objects.firstOrNull { it.id == savedObjectId }?.id
            ?: objects.firstOrNull { it.isDefault }?.id
            ?: objects.firstOrNull()?.id
            ?: 0L

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Достижения"

        adapter = AchievementsAdapter(
            AchievementManager.allAchievements,
            isAchieved = { achievement -> achievement.condition(dbHelper, objectId) }
        ) { achievement ->
            Toast.makeText(this, "Награда: ${achievement.rewardText}", Toast.LENGTH_SHORT).show()
        }
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}
