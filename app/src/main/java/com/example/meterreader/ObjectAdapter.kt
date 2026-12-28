package com.example.meterreader

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ObjectAdapter(
    private val objects: List<ObjectData>,
    private val currentObjectId: Long,
    private val metersCount: (ObjectData) -> Int,
    private val onSelect: (ObjectData) -> Unit,
    private val onEdit: (ObjectData) -> Unit,
    private val onDelete: (ObjectData) -> Unit
) : RecyclerView.Adapter<ObjectAdapter.ViewHolder>() {

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvName: TextView = itemView.findViewById(R.id.tvObjectName)
        val tvCurrent: TextView = itemView.findViewById(R.id.tvObjectCurrent)
        val tvStats: TextView = itemView.findViewById(R.id.tvObjectStats)
        val btnEdit: Button = itemView.findViewById(R.id.btnEditObject)
        val btnDelete: Button = itemView.findViewById(R.id.btnDeleteObject)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_object, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val obj = objects[position]
        val context = holder.itemView.context
        holder.tvName.text = obj.name
        holder.tvCurrent.visibility = if (obj.id == currentObjectId) View.VISIBLE else View.GONE
        holder.tvStats.text = context.getString(R.string.objects_meter_count, metersCount(obj))

        holder.itemView.setOnClickListener { onSelect(obj) }
        holder.btnEdit.setOnClickListener { onEdit(obj) }
        holder.btnDelete.setOnClickListener { onDelete(obj) }
    }

    override fun getItemCount() = objects.size
}
