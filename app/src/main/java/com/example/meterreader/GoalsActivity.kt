package com.example.meterreader

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.*

class GoalsActivity : BaseActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var btnAddGoal: Button
    private lateinit var dbHelper: DatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_goals)

        dbHelper = DatabaseHelper(this)

        recyclerView = findViewById(R.id.recyclerViewGoals)
        btnAddGoal = findViewById(R.id.btnAddGoal)

        recyclerView.layoutManager = LinearLayoutManager(this)

        btnAddGoal.setOnClickListener {
            startActivity(Intent(this, AddGoalActivity::class.java))
        }

        loadGoals()
    }

    override fun onResume() {
        super.onResume()
        loadGoals()
    }

    private fun loadGoals() {
        val dateFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val currentMonth = dateFormat.format(Date())
        val currentObjectId = getSharedPreferences("settings", MODE_PRIVATE).getLong("current_object_id", -1L)
        val goals = dbHelper.getGoalsForMonth(currentMonth, currentObjectId)
        val adapter = GoalAdapter(
            goals = goals,
            dbHelper = dbHelper,
            onDataChanged = { loadGoals() },
            onDeleteClick = { goal -> confirmDeleteGoal(goal) }
        )
        recyclerView.adapter = adapter
    }

    private fun confirmDeleteGoal(goal: Goal) {
        val meter = if (goal.meterId != 0L) dbHelper.getMeter(goal.meterId) else null
        val goalTitle = if (meter != null) {
            "${meter.name}: %.2f руб".format(goal.targetAmount)
        } else {
            "Общая цель: %.2f руб".format(goal.targetAmount)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.goal_delete_title)
            .setMessage(getString(R.string.goal_delete_message, goalTitle))
            .setPositiveButton(R.string.delete) { _, _ ->
                dbHelper.deleteGoal(goal.id)
                loadGoals()
                Toast.makeText(this, R.string.goal_deleted, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
