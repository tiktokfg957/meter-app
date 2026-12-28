package com.example.meterreader

import android.os.Bundle
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.meterreader.databinding.ActivityObjectsBinding
import com.example.meterreader.utils.AchievementManager
import com.example.meterreader.widget.WidgetUpdater

class ObjectsActivity : BaseActivity() {

    private lateinit var binding: ActivityObjectsBinding
    private lateinit var dbHelper: DatabaseHelper
    private var objects = listOf<ObjectData>()
    private var currentObjectId = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityObjectsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dbHelper = DatabaseHelper(this)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.objects_title)

        currentObjectId = getSharedPreferences(KEY_SETTINGS, MODE_PRIVATE)
            .getLong(KEY_CURRENT_OBJECT_ID, -1L)

        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.btnAddObject.setOnClickListener { showNameDialog(null) }
    }

    override fun onResume() {
        super.onResume()
        loadObjects()
    }

    private fun loadObjects() {
        objects = dbHelper.getAllObjects()
        if (objects.none { it.id == currentObjectId }) {
            val fallback = objects.firstOrNull { it.isDefault } ?: objects.firstOrNull()
            if (fallback != null) {
                currentObjectId = fallback.id
                saveCurrentObject(fallback.id)
            }
        }
        binding.recyclerView.adapter = ObjectAdapter(
            objects = objects,
            currentObjectId = currentObjectId,
            metersCount = { obj -> dbHelper.getAllMeters(obj.id).size },
            onSelect = { obj -> selectObject(obj) },
            onEdit = { obj -> showNameDialog(obj) },
            onDelete = { obj -> confirmDeleteObject(obj) }
        )
        binding.tvObjectsHint.text = getString(R.string.objects_hint, objects.size)
    }

    private fun saveCurrentObject(objectId: Long) {
        getSharedPreferences(KEY_SETTINGS, MODE_PRIVATE)
            .edit()
            .putLong(KEY_CURRENT_OBJECT_ID, objectId)
            .apply()
    }

    private fun selectObject(obj: ObjectData) {
        currentObjectId = obj.id
        saveCurrentObject(obj.id)
        WidgetUpdater.updateAll(this)
        loadObjects()
        Toast.makeText(this, getString(R.string.object_selected, obj.name), Toast.LENGTH_SHORT).show()
    }

    private fun showNameDialog(existing: ObjectData?) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            hint = getString(R.string.object_name_hint)
            setText(existing?.name.orEmpty())
            setSelection(text.length)
        }
        val horizontal = 24
        val container = android.widget.FrameLayout(this).apply {
            setPadding(horizontal, 16, horizontal, 0)
            addView(input)
        }
        val builder = AlertDialog.Builder(this)
            .setTitle(if (existing == null) R.string.object_add_title else R.string.object_edit_title)
            .setView(container)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
        val dialog = builder.create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = input.text.toString().trim()
                if (name.isEmpty()) {
                    input.error = getString(R.string.object_name_empty)
                    return@setOnClickListener
                }
                val duplicate = objects.any {
                    it.id != existing?.id && it.name.trim().equals(name, ignoreCase = true)
                }
                if (duplicate) {
                    input.error = getString(R.string.object_name_duplicate)
                    return@setOnClickListener
                }
                if (existing == null) {
                    dbHelper.insertObject(ObjectData(name = name, reminderDay = 1, isDefault = false))
                    AchievementManager.evaluate(this, dbHelper)
                    Toast.makeText(this, R.string.object_added, Toast.LENGTH_SHORT).show()
                } else {
                    dbHelper.updateObject(existing.copy(name = name))
                    Toast.makeText(this, R.string.object_updated, Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
                loadObjects()
            }
        }
        dialog.show()
    }

    private fun confirmDeleteObject(obj: ObjectData) {
        if (objects.size <= 1) {
            Toast.makeText(this, R.string.object_delete_last_error, Toast.LENGTH_SHORT).show()
            return
        }
        val linked = dbHelper.getObjectLinkedData(obj.id)
        if (!linked.hasData) {
            AlertDialog.Builder(this)
                .setTitle(R.string.object_delete_title)
                .setMessage(getString(R.string.object_delete_empty_message, obj.name))
                .setPositiveButton(R.string.delete) { _, _ -> deleteObjectAndRefresh(obj, deleteData = false) }
                .setNegativeButton(R.string.cancel, null)
                .show()
            return
        }

        val summary = getString(
            R.string.object_delete_data_summary,
            linked.meters,
            linked.readings,
            linked.goals
        )
        val builder = AlertDialog.Builder(this)
            .setTitle(getString(R.string.object_delete_title_name, obj.name))
            .setMessage(summary)
            .setPositiveButton(R.string.object_delete_with_data) { _, _ ->
                confirmDeleteWithData(obj, linked)
            }
            .setNegativeButton(R.string.cancel, null)
        if (objects.count { it.id != obj.id } > 0) {
            builder.setNeutralButton(R.string.object_move_data) { _, _ ->
                chooseTargetObject(obj)
            }
        }
        builder.show()
    }

    private fun chooseTargetObject(obj: ObjectData) {
        val targets = objects.filter { it.id != obj.id }
        if (targets.isEmpty()) return
        val names = targets.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.object_move_choose_title)
            .setItems(names) { _, which ->
                val target = targets[which]
                dbHelper.moveObjectData(obj.id, target.id)
                if (obj.isDefault) {
                    dbHelper.setDefaultObject(target.id)
                }
                if (currentObjectId == obj.id) {
                    currentObjectId = target.id
                    saveCurrentObject(target.id)
                }
                WidgetUpdater.updateAll(this)
                Toast.makeText(
                    this,
                    getString(R.string.object_moved_to, target.name),
                    Toast.LENGTH_LONG
                ).show()
                loadObjects()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmDeleteWithData(obj: ObjectData, linked: ObjectLinkedData) {
        AlertDialog.Builder(this)
            .setTitle(R.string.object_delete_final_title)
            .setMessage(
                getString(
                    R.string.object_delete_final_message,
                    obj.name,
                    linked.meters,
                    linked.readings,
                    linked.goals
                )
            )
            .setPositiveButton(R.string.object_delete_confirm_button) { _, _ ->
                deleteObjectAndRefresh(obj, deleteData = true)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun deleteObjectAndRefresh(obj: ObjectData, deleteData: Boolean) {
        val wasDefault = obj.isDefault
        val wasCurrent = currentObjectId == obj.id
        if (deleteData) {
            dbHelper.deleteObjectWithData(obj.id)
        } else {
            dbHelper.deleteObject(obj.id)
        }
        val remaining = dbHelper.getAllObjects()
        if (wasDefault && remaining.isNotEmpty()) {
            dbHelper.setDefaultObject(remaining.first().id)
        }
        if (wasCurrent) {
            val fallback = remaining.firstOrNull { it.isDefault } ?: remaining.firstOrNull()
            if (fallback != null) {
                currentObjectId = fallback.id
                saveCurrentObject(fallback.id)
            }
        }
        WidgetUpdater.updateAll(this)
        Toast.makeText(this, R.string.object_deleted, Toast.LENGTH_SHORT).show()
        loadObjects()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }

    companion object {
        const val KEY_SETTINGS = "settings"
        const val KEY_CURRENT_OBJECT_ID = "current_object_id"
    }
}
