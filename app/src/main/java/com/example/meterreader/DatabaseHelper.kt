package com.example.meterreader

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Meter(
    var id: Long = 0,
    var name: String = "",
    var type: String = "",
    var initialReading: Float = 0f,
    var tariff: Float = 0f,
    var tag: String = "",
    var objectId: Long = 0
)

data class Reading(
    var id: Long = 0,
    var meterId: Long = 0,
    var value: Float = 0f,
    var date: String = ""
)

data class Goal(
    var id: Long = 0,
    var meterId: Long = 0,
    var targetAmount: Float = 0f,
    var currentAmount: Float = 0f,
    var month: String = "",
    var achieved: Boolean = false,
    var objectId: Long = 1
)

data class ObjectData(
    var id: Long = 0,
    var name: String = "",
    var reminderDay: Int = 1,
    var isDefault: Boolean = false
) {
    override fun toString(): String = name
}

data class ObjectLinkedData(
    val meters: Int = 0,
    val readings: Int = 0,
    val goals: Int = 0
) {
    val hasData: Boolean get() = meters > 0 || readings > 0 || goals > 0
}

class DatabaseHelper(context: Context) : SQLiteOpenHelper(context.applicationContext, "meter.db", null, 5) {
    internal val context: Context = context.applicationContext

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE objects (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                reminder_day INTEGER DEFAULT 1,
                is_default INTEGER DEFAULT 0
            )
        """)
        db.execSQL("INSERT INTO objects (name, is_default) VALUES ('Моя квартира', 1)")

        db.execSQL("""
            CREATE TABLE meters (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                type TEXT NOT NULL,
                initial_reading REAL DEFAULT 0,
                tariff REAL DEFAULT 0,
                tag TEXT DEFAULT '',
                object_id INTEGER NOT NULL,
                FOREIGN KEY(object_id) REFERENCES objects(id) ON DELETE CASCADE
            )
        """)

        db.execSQL("""
            CREATE TABLE readings (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                meter_id INTEGER NOT NULL,
                value REAL NOT NULL,
                date TEXT NOT NULL,
                FOREIGN KEY(meter_id) REFERENCES meters(id) ON DELETE CASCADE
            )
        """)

        db.execSQL("""
            CREATE TABLE goals (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                meter_id INTEGER,
                target_amount REAL NOT NULL,
                current_amount REAL DEFAULT 0,
                month TEXT NOT NULL,
                achieved INTEGER DEFAULT 0,
                object_id INTEGER NOT NULL DEFAULT 1,
                FOREIGN KEY(meter_id) REFERENCES meters(id) ON DELETE CASCADE
            )
        """)

        createAchievementsTable(db, false)
    }

    private fun createAchievementsTable(db: SQLiteDatabase, ifNotExists: Boolean) {
        val clause = if (ifNotExists) "IF NOT EXISTS " else ""
        db.execSQL("""
            CREATE TABLE ${clause}achievements (
                id TEXT PRIMARY KEY,
                unlocked_at INTEGER NOT NULL
            )
        """)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 4) {
            db.execSQL("""
                CREATE TABLE objects (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    reminder_day INTEGER DEFAULT 1,
                    is_default INTEGER DEFAULT 0
                )
            """)
            db.execSQL("INSERT INTO objects (name, is_default) VALUES ('Моя квартира', 1)")
            db.execSQL("ALTER TABLE meters ADD COLUMN object_id INTEGER DEFAULT 1")
        }
        if (oldVersion < 5) {
            // Safe additive migration: old goals stay linked to the default object,
            // existing rows are not modified or deleted.
            db.execSQL("ALTER TABLE goals ADD COLUMN object_id INTEGER DEFAULT 1")
            createAchievementsTable(db, true)
        }
    }

    // Objects
    fun getAllObjects(): List<ObjectData> {
        val list = mutableListOf<ObjectData>()
        val db = readableDatabase
        val cursor = db.query("objects", null, null, null, null, null, "name ASC")
        while (cursor.moveToNext()) {
            list.add(
                ObjectData(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                    reminderDay = cursor.getInt(cursor.getColumnIndexOrThrow("reminder_day")),
                    isDefault = cursor.getInt(cursor.getColumnIndexOrThrow("is_default")) == 1
                )
            )
        }
        cursor.close()
        return list
    }

    fun insertObject(obj: ObjectData): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("name", obj.name)
            put("reminder_day", obj.reminderDay)
            put("is_default", if (obj.isDefault) 1 else 0)
        }
        return db.insert("objects", null, values)
    }

    fun updateObject(obj: ObjectData) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("name", obj.name)
            put("reminder_day", obj.reminderDay)
            put("is_default", if (obj.isDefault) 1 else 0)
        }
        db.update("objects", values, "id = ?", arrayOf(obj.id.toString()))
    }

    fun deleteObject(id: Long) {
        val db = writableDatabase
        db.delete("objects", "id = ?", arrayOf(id.toString()))
    }

    fun setDefaultObject(objectId: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val clear = ContentValues().apply { put("is_default", 0) }
            db.update("objects", clear, null, null)
            val set = ContentValues().apply { put("is_default", 1) }
            db.update("objects", set, "id = ?", arrayOf(objectId.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getObjectLinkedData(objectId: Long): ObjectLinkedData {
        val db = readableDatabase
        val meters = countByQuery(db, "SELECT COUNT(*) FROM meters WHERE object_id = ?", arrayOf(objectId.toString()))
        val readings = countByQuery(
            db,
            "SELECT COUNT(*) FROM readings WHERE meter_id IN (SELECT id FROM meters WHERE object_id = ?)",
            arrayOf(objectId.toString())
        )
        val goals = countByQuery(
            db,
            "SELECT COUNT(*) FROM goals WHERE object_id = ? OR meter_id IN (SELECT id FROM meters WHERE object_id = ?)",
            arrayOf(objectId.toString(), objectId.toString())
        )
        return ObjectLinkedData(meters, readings, goals)
    }

    private fun countByQuery(db: SQLiteDatabase, sql: String, args: Array<String>): Int {
        db.rawQuery(sql, args).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    /**
     * Переносит все счётчики, показания и цели объекта [fromObjectId]
     * в объект [toObjectId] и удаляет пустой исходный объект.
     * Пользовательские данные не удаляются.
     */
    fun moveObjectData(fromObjectId: Long, toObjectId: Long) {
        if (fromObjectId == toObjectId) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL(
                "UPDATE meters SET object_id = ? WHERE object_id = ?",
                arrayOf(toObjectId, fromObjectId)
            )
            db.execSQL(
                "UPDATE goals SET object_id = ? WHERE object_id = ?",
                arrayOf(toObjectId, fromObjectId)
            )
            db.delete("objects", "id = ?", arrayOf(fromObjectId.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Удаляет объект и все его счётчики, показания и цели.
     * Вызывать только после явного подтверждения пользователя.
     */
    fun deleteObjectWithData(objectId: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.execSQL(
                "DELETE FROM readings WHERE meter_id IN (SELECT id FROM meters WHERE object_id = ?)",
                arrayOf(objectId)
            )
            db.execSQL(
                "DELETE FROM goals WHERE object_id = ? OR meter_id IN (SELECT id FROM meters WHERE object_id = ?)",
                arrayOf(objectId, objectId)
            )
            db.delete("meters", "object_id = ?", arrayOf(objectId.toString()))
            db.delete("objects", "id = ?", arrayOf(objectId.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // Meters
    fun insertMeter(meter: Meter): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("name", meter.name)
            put("type", meter.type)
            put("initial_reading", meter.initialReading)
            put("tariff", meter.tariff)
            put("tag", meter.tag)
            put("object_id", meter.objectId)
        }
        return db.insert("meters", null, values)
    }

    fun updateMeter(meter: Meter) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("name", meter.name)
            put("type", meter.type)
            put("initial_reading", meter.initialReading)
            put("tariff", meter.tariff)
            put("tag", meter.tag)
            put("object_id", meter.objectId)
        }
        db.update("meters", values, "id = ?", arrayOf(meter.id.toString()))
        // Цели счётчика переезжают вместе со счётчиком в другой объект.
        db.execSQL(
            "UPDATE goals SET object_id = ? WHERE meter_id = ?",
            arrayOf(meter.objectId, meter.id)
        )
    }

    fun getAllMeters(objectId: Long? = null): List<Meter> {
        val meters = mutableListOf<Meter>()
        val db = readableDatabase
        val selection = if (objectId != null) "object_id = ?" else null
        val args = if (objectId != null) arrayOf(objectId.toString()) else null
        val cursor = db.query("meters", null, selection, args, null, null, "name ASC")
        while (cursor.moveToNext()) {
            meters.add(
                Meter(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                    type = cursor.getString(cursor.getColumnIndexOrThrow("type")),
                    initialReading = cursor.getFloat(cursor.getColumnIndexOrThrow("initial_reading")),
                    tariff = cursor.getFloat(cursor.getColumnIndexOrThrow("tariff")),
                    tag = cursor.getString(cursor.getColumnIndexOrThrow("tag")) ?: "",
                    objectId = cursor.getLong(cursor.getColumnIndexOrThrow("object_id"))
                )
            )
        }
        cursor.close()
        return meters
    }

    fun getMeter(id: Long): Meter? {
        val db = readableDatabase
        val cursor = db.query("meters", null, "id = ?", arrayOf(id.toString()), null, null, null)
        return if (cursor.moveToFirst()) {
            Meter(
                id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                type = cursor.getString(cursor.getColumnIndexOrThrow("type")),
                initialReading = cursor.getFloat(cursor.getColumnIndexOrThrow("initial_reading")),
                tariff = cursor.getFloat(cursor.getColumnIndexOrThrow("tariff")),
                tag = cursor.getString(cursor.getColumnIndexOrThrow("tag")) ?: "",
                objectId = cursor.getLong(cursor.getColumnIndexOrThrow("object_id"))
            )
        } else {
            null
        }.also { cursor.close() }
    }

    fun deleteMeter(id: Long) {
        val db = writableDatabase
        db.delete("meters", "id = ?", arrayOf(id.toString()))
    }

    // Readings
    fun insertReading(reading: Reading): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("meter_id", reading.meterId)
            put("value", reading.value)
            put("date", reading.date)
        }
        return db.insert("readings", null, values)
    }

    fun updateReading(reading: Reading) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("meter_id", reading.meterId)
            put("value", reading.value)
            put("date", reading.date)
        }
        db.update("readings", values, "id = ?", arrayOf(reading.id.toString()))
    }

    fun getReadingsForMeter(meterId: Long): List<Reading> {
        val readings = mutableListOf<Reading>()
        val db = readableDatabase
        val cursor = db.query(
            "readings", null, "meter_id = ?", arrayOf(meterId.toString()), null, null, "date ASC"
        )
        while (cursor.moveToNext()) {
            readings.add(
                Reading(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    meterId = cursor.getLong(cursor.getColumnIndexOrThrow("meter_id")),
                    value = cursor.getFloat(cursor.getColumnIndexOrThrow("value")),
                    date = cursor.getString(cursor.getColumnIndexOrThrow("date"))
                )
            )
        }
        cursor.close()
        return readings
    }

    fun getAllReadings(): List<Reading> {
        val readings = mutableListOf<Reading>()
        val db = readableDatabase
        val cursor = db.query("readings", null, null, null, null, null, "meter_id, date ASC")
        while (cursor.moveToNext()) {
            readings.add(
                Reading(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    meterId = cursor.getLong(cursor.getColumnIndexOrThrow("meter_id")),
                    value = cursor.getFloat(cursor.getColumnIndexOrThrow("value")),
                    date = cursor.getString(cursor.getColumnIndexOrThrow("date"))
                )
            )
        }
        cursor.close()
        return readings
    }

    fun deleteReading(id: Long) {
        val db = writableDatabase
        db.delete("readings", "id = ?", arrayOf(id.toString()))
    }

    // Goals
    fun insertGoal(goal: Goal): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("meter_id", goal.meterId)
            put("target_amount", goal.targetAmount)
            put("current_amount", goal.currentAmount)
            put("month", goal.month)
            put("achieved", if (goal.achieved) 1 else 0)
            put("object_id", goal.objectId)
        }
        return db.insert("goals", null, values)
    }

    fun updateGoal(goal: Goal) {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("meter_id", goal.meterId)
            put("target_amount", goal.targetAmount)
            put("current_amount", goal.currentAmount)
            put("month", goal.month)
            put("achieved", if (goal.achieved) 1 else 0)
            put("object_id", goal.objectId)
        }
        db.update("goals", values, "id = ?", arrayOf(goal.id.toString()))
    }

    fun getGoalsForMonth(month: String, objectId: Long? = null): List<Goal> {
        val goals = mutableListOf<Goal>()
        val db = readableDatabase
        val selection = if (objectId == null) "month = ?" else "month = ? AND object_id = ?"
        val args = if (objectId == null) arrayOf(month) else arrayOf(month, objectId.toString())
        val cursor = db.query("goals", null, selection, args, null, null, null)
        while (cursor.moveToNext()) {
            goals.add(
                Goal(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    meterId = cursor.getLong(cursor.getColumnIndexOrThrow("meter_id")),
                    targetAmount = cursor.getFloat(cursor.getColumnIndexOrThrow("target_amount")),
                    currentAmount = cursor.getFloat(cursor.getColumnIndexOrThrow("current_amount")),
                    month = cursor.getString(cursor.getColumnIndexOrThrow("month")),
                    achieved = cursor.getInt(cursor.getColumnIndexOrThrow("achieved")) == 1,
                    objectId = cursor.getLong(cursor.getColumnIndexOrThrow("object_id"))
                )
            )
        }
        cursor.close()
        return goals
    }

    fun getGoalsCount(): Int {
        return countByQuery(readableDatabase, "SELECT COUNT(*) FROM goals", emptyArray())
    }

    // Achievements
    fun getUnlockedAchievementIds(): Set<String> {
        val result = mutableSetOf<String>()
        val cursor = readableDatabase.rawQuery("SELECT id FROM achievements", null)
        while (cursor.moveToNext()) {
            result.add(cursor.getString(0))
        }
        cursor.close()
        return result
    }

    /**
     * Сохраняет достижение один раз. Возвращает true, если оно было получено сейчас.
     */
    fun unlockAchievement(id: String, unlockedAt: Long = System.currentTimeMillis()): Boolean {
        val values = ContentValues().apply {
            put("id", id)
            put("unlocked_at", unlockedAt)
        }
        val rowId = writableDatabase.insertWithOnConflict(
            "achievements", null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
        return rowId != -1L
    }

    fun deleteGoal(id: Long) {
        val db = writableDatabase
        db.delete("goals", "id = ?", arrayOf(id.toString()))
    }
}
