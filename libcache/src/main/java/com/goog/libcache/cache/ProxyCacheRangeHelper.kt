package com.goog.libcache.cache

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.goog.libcache.utils.ContextUtil
import com.goog.libcache.utils.lowerClose
import com.goog.libcache.utils.upperClose
import com.google.common.collect.BoundType
import com.google.common.collect.Range

class ProxyCacheRangeHelper(c: Context) : SQLiteOpenHelper(c, "APCRange", null, 1) {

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

        private val db by lazy {
            ProxyCacheRangeHelper(ContextUtil.getApp()).writableDatabase
        }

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
        db.execSQL("delete from $TABLE where $COLUMN_URL==\"$url\"")
    }

    fun insertAll(url: String, ranges: Set<Range<Long>>) {
        val values = ContentValues()
        for (item in ranges) {
            try {
                values.clear()
                values.put(COLUMN_URL, url)
                values.put(COLUMN_START, item.lowerClose())
                values.put(COLUMN_END, item.upperClose())
                db.insert(TABLE, null, values)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun queryAll(url: String): List<Range<Long>> {
        val list = mutableListOf<Range<Long>>()
        val sql = "select * from $TABLE where $COLUMN_URL==\"$url\""
        val cursor = db.rawQuery(sql, null)
        while (cursor.moveToNext()) {
            val start = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_START))
            val end = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_END))
            list.add(Range.closed(start, end))
        }
        cursor.close()
        return list
    }


}