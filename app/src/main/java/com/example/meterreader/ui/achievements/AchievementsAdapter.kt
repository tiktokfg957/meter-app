package com.example.meterreader.ui.achievements

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.meterreader.R
import com.example.meterreader.databinding.ItemAchievementBinding
import com.example.meterreader.utils.AchievementManager

class AchievementsAdapter : RecyclerView.Adapter<AchievementsAdapter.ViewHolder>() {

    private var achievements: List<AchievementManager.Achievement> = emptyList()
    private var context: AchievementManager.AchievementContext = AchievementManager.AchievementContext()
    private var unlocked: Set<String> = emptySet()

    fun submit(
        achievements: List<AchievementManager.Achievement>,
        context: AchievementManager.AchievementContext,
        unlocked: Set<String>
    ) {
        this.achievements = achievements
        this.context = context
        this.unlocked = unlocked
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAchievementBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(achievements[position])
    }

    override fun getItemCount() = achievements.size

    inner class ViewHolder(private val binding: ItemAchievementBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(achievement: AchievementManager.Achievement) {
            val itemContext = binding.root.context
            val achieved = achievement.id in unlocked
            binding.tvIcon.text = achievement.icon
            binding.tvTitle.text = achievement.name
            binding.tvDescription.text = achievement.description
            binding.tvStatus.text = itemContext.getString(
                if (achieved) R.string.achievement_achieved else R.string.achievement_not_achieved
            )
            binding.tvStatus.setTextColor(
                ContextCompat.getColor(
                    itemContext,
                    if (achieved) R.color.success else R.color.text_secondary
                )
            )

            val current = if (achieved) achievement.target else achievement.progressIn(context)
            binding.progressAchievement.max = achievement.target.coerceAtLeast(1)
            binding.progressAchievement.progress = current
            binding.tvProgress.text = itemContext.getString(
                R.string.achievement_progress_value,
                current,
                achievement.target
            )

            // Полученные достижения яркие, будущие — приглушённые.
            binding.card.alpha = if (achieved) 1f else 0.72f
            binding.tvIcon.backgroundTintList = ContextCompat.getColorStateList(
                itemContext,
                if (achieved) R.color.accent else R.color.accent_soft
            )
            binding.tvIcon.setTextColor(
                ContextCompat.getColor(
                    itemContext,
                    if (achieved) R.color.on_accent else R.color.text_secondary
                )
            )
            binding.badgeNew.visibility = if (achieved) View.VISIBLE else View.GONE
        }
    }
}
