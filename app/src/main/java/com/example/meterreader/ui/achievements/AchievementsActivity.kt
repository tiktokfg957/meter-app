package com.example.meterreader.ui.achievements

import android.os.Bundle
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.meterreader.BaseActivity
import com.example.meterreader.DatabaseHelper
import com.example.meterreader.R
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

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Мои достижения"

        adapter = AchievementsAdapter()
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        loadAchievements()
    }

    private fun loadAchievements() {
        // Проверяем достижения при открытии экрана и сохраняем новые.
        AchievementManager.evaluate(this, dbHelper)
        val context = AchievementManager.buildContext(dbHelper)
        val unlocked = dbHelper.getUnlockedAchievementIds()
        adapter.submit(AchievementManager.allAchievements, context, unlocked)

        val unlockedCount = unlocked.count { id -> AchievementManager.allAchievements.any { it.id == id } }
        val total = AchievementManager.allAchievements.size
        binding.tvUserTitle.text = getString(R.string.achievements_user_title, AchievementManager.getTitle(unlockedCount))
        binding.tvOverallProgress.text = getString(R.string.achievements_overall_progress, unlockedCount, total)
        binding.progressOverall.max = total.coerceAtLeast(1)
        binding.progressOverall.progress = unlockedCount

        val next = AchievementManager.getNextTitle(unlockedCount)
        if (next == null) {
            binding.tvNextTitle.visibility = View.GONE
        } else {
            binding.tvNextTitle.visibility = View.VISIBLE
            binding.tvNextTitle.text = getString(
                R.string.achievements_next_title,
                next.first,
                (next.second - unlockedCount).coerceAtLeast(0)
            )
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}
