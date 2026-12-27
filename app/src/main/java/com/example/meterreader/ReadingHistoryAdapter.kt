package com.example.meterreader

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.meterreader.utils.ReadingHistoryItem
import java.util.Locale

class ReadingHistoryAdapter(
    private val items: List<ReadingHistoryItem>,
    private val onItemLongClick: (ReadingHistoryItem) -> Unit
) : RecyclerView.Adapter<ReadingHistoryAdapter.HistoryViewHolder>() {

    class HistoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvDate: TextView = itemView.findViewById(R.id.tvHistoryDate)
        val tvValue: TextView = itemView.findViewById(R.id.tvHistoryValue)
        val tvMeter: TextView = itemView.findViewById(R.id.tvHistoryMeter)
        val tvDiff: TextView = itemView.findViewById(R.id.tvHistoryDiff)
        val tvCost: TextView = itemView.findViewById(R.id.tvHistoryCost)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_reading_history, parent, false)
        return HistoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        val item = items[position]
        val context = holder.itemView.context

        holder.tvDate.text = item.reading.date
        holder.tvValue.text = context.getString(
            R.string.history_value_format,
            formatNumber(item.reading.value)
        )

        val typeLabel = item.meter.type.trim().ifEmpty {
            context.getString(R.string.unknown_resource_type)
        }
        holder.tvMeter.text = context.getString(
            R.string.history_meter_format,
            item.meter.name,
            typeLabel
        )

        if (item.isNegativeDifference) {
            holder.tvDiff.text = context.getString(
                R.string.history_diff_negative,
                formatNumber(item.difference)
            )
            holder.tvDiff.setTextColor(ContextCompat.getColor(context, R.color.danger))
            holder.tvCost.text = context.getString(R.string.history_cost_check_data)
            holder.tvCost.setTextColor(ContextCompat.getColor(context, R.color.warning))
        } else {
            holder.tvDiff.text = context.getString(
                R.string.history_diff_format,
                formatNumber(item.difference)
            )
            holder.tvDiff.setTextColor(
                if (item.difference > 0f) {
                    ContextCompat.getColor(context, R.color.success)
                } else {
                    ContextCompat.getColor(context, R.color.text_secondary)
                }
            )
            holder.tvCost.text = context.getString(
                R.string.history_cost_format,
                String.format(Locale.getDefault(), "%.2f", item.cost)
            )
            holder.tvCost.setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
        }

        holder.itemView.setOnLongClickListener {
            onItemLongClick(item)
            true
        }
    }

    override fun getItemCount() = items.size

    private fun formatNumber(value: Float): String {
        val whole = value.toLong().toFloat()
        return if (value == whole) {
            value.toLong().toString()
        } else {
            String.format(Locale.getDefault(), "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }
}
