package com.goog.libcache.components.cache

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.goog.libcache.components.BaseSQLHelper
import com.goog.libcache.model.Range

class ProxyCacheRangeHelper(c: Context) : BaseSQLHelper(c) {

    companion object {
        private const val TABLE = "RangeInfo"
        private const val COLUMN_ID = "uid"
        private const val COLUMN_URL = "url"
        private const val COLUMN_START = "startPos"
        private const val COLUMN_END = "endPos"
        private val ALL_COLUMNS = arrayOf(COLUMN_ID, COLUMN_URL, COLUMN_START, COLUMN_END)

        private const val CREATE_SQL_RANGE = "CREATE TABLE $TABLE (" +
                "$COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                "$COLUMN_URL TEXT NOT NULL," +
                "$COLUMN_START INTEGER NOT NULL," +
                "$COLUMN_END INTEGER NOT NULL" +
                ");"
    }

    override fun onCreate(db: SQLiteDatabase?) {
        if (db == null) {
            throw NullPointerException()
        }
        db.execSQL(CREATE_SQL_RANGE)
    }

    override fun onUpgrade(db: SQLiteDatabase?, oldVersion: Int, newVersion: Int) {

    }

    fun deleteAll(url: String) {
        writableDatabase.execSQL("delete from $TABLE where $COLUMN_URL==\"$url\"")
    }

    fun insertAll(url: String, ranges: Set<Range>) {
        val values = ContentValues()
        for (item in ranges) {
            try {
                values.clear()
                values.put(COLUMN_URL, url)
                values.put(COLUMN_START, item.lowerClose())
                values.put(COLUMN_END, item.upperClose())
                writableDatabase.insert(TABLE,null,values)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun queryAll(url: String): List<Range> {
        val list = mutableListOf<Range>()
        val sql = "select * from $TABLE where $COLUMN_URL==\"$url\""
        val cursor = readableDatabase.rawQuery(sql, null)

        while (cursor.moveToNext()) {
            val start = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_START))
            val end = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_END))
            list.add(Range.closed(start, end))
        }
        cursor.close()
        return list
    }


}