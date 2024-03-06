package com.goog.libcache.components.cache

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.goog.libcache.components.db.SQLFactory
import com.goog.libcache.utils.lowerClose
import com.goog.libcache.utils.upperClose
import com.google.common.collect.Range

class ProxyCacheRangeHelper {

    companion object {
        private const val TABLE = "cacherange"
        private const val COLUMN_ID = "uid"
        private const val COLUMN_URL = "url"
        private const val COLUMN_START = "startPos"
        private const val COLUMN_END = "endPos"
        private val ALL_COLUMNS = arrayOf(COLUMN_ID, COLUMN_URL, COLUMN_START, COLUMN_END)

        private const val CREATE_SQL_RANGE = "CREATE TABLE IF NOT EXISTS $TABLE (" +
                "$COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                "$COLUMN_URL TEXT NOT NULL," +
                "$COLUMN_START INTEGER NOT NULL," +
                "$COLUMN_END INTEGER NOT NULL" +
                ");"

        init {
            SQLFactory.executeSQL(CREATE_SQL_RANGE)
        }
    }



    fun deleteAll(url: String) {
        SQLFactory.executeSQL("delete from $TABLE where $COLUMN_URL=\"$url\"")
    }

    fun insertAll(url: String, ranges: Iterable<Range<Long>>) {
        val values = ContentValues()
        for (item in ranges) {
            try {
                values.clear()
                values.put(COLUMN_URL, url)
                values.put(COLUMN_START, item.lowerClose())
                values.put(COLUMN_END, item.upperClose())
                SQLFactory.insert(TABLE, values)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun queryAll(url: String): List<Range<Long>> {
        val list = mutableListOf<Range<Long>>()
        val cursor =
            SQLFactory.query(TABLE, ALL_COLUMNS, "$COLUMN_URL=?", arrayOf(url), null, null, null) ?: return list
        while (cursor.moveToNext()) {
            val start = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_START))
            val end = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_END))
            list.add(Range.closed(start, end))
        }
        cursor.close()
        return list
    }


}