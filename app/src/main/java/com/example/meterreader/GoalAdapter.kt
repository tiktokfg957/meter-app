package com.example.meterreader

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

class GoalAdapter(
    private val goals: List<Goal>,
    private val dbHelper: DatabaseHelper,
    private val onDataChanged: () -> Unit,
    private val onDeleteClick: (Goal) -> Unit
) : RecyclerView.Adapter<GoalAdapter.ViewHolder>() {

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvDescription: TextView = itemView.findViewById(R.id.tvGoalDescription)
        val progressBar: ProgressBar = itemView.findViewById(R.id.progressGoal)
        val tvProgress: TextView = itemView.findViewById(R.id.tvGoalProgress)
        val btnAddProgress: Button = itemView.findViewById(R.id.btnAddProgress)
        val btnDeleteGoal: Button = itemView.findViewById(R.id.btnDeleteGoal)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_goal, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val goal = goals[position]
        val context = holder.itemView.context
        val meter = if (goal.meterId != 0L) dbHelper.getMeter(goal.meterId) else null
        val goalTitle = if (meter != null) {
            "${meter.name}: цель %.2f руб".format(goal.targetAmount)
        } else {
            "Общая цель: %.2f руб".format(goal.targetAmount)
        }
        holder.tvDescription.text = goalTitle

        val progressPercent = if (goal.targetAmount > 0f) {
            (goal.currentAmount / goal.targetAmount * 100f).coerceIn(0f, 100f).toInt()
        } else {
            0
        }
        holder.progressBar.max = 100
        holder.progressBar.progress = progressPercent

        val progressText = "%.2f / %.2f руб".format(goal.currentAmount, goal.targetAmount)
        if (goal.achieved) {
            holder.tvProgress.text = "$progressText · ${context.getString(R.string.goal_achieved)}"
            holder.tvProgress.setTextColor(ContextCompat.getColor(context, R.color.success))
        } else {
            holder.tvProgress.text = progressText
            holder.tvProgress.setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
        }
        holder.btnAddProgress.isEnabled = !goal.achieved

        holder.btnAddProgress.setOnClickListener {
            if (goal.achieved) return@setOnClickListener
            goal.currentAmount += 10f
            if (goal.currentAmount >= goal.targetAmount) {
                goal.achieved = true
            }
            dbHelper.updateGoal(goal)
            onDataChanged()
        }

        holder.btnDeleteGoal.setOnClickListener {
            onDeleteClick(goal)
        }
    }

    override fun getItemCount() = goals.size
}
