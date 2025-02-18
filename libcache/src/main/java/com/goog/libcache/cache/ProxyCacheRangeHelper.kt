package com.goog.libcache.cache

import android.content.ContentValues
import com.goog.libcache.model.CloseRange
import com.goog.libcache.utils.SQLUtil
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
            SQLUtil.executeSQL(CREATE_SQL_RANGE)
        }
    }

    fun deleteAll(url: String) {
        SQLUtil.executeSQL("delete from $TABLE where $COLUMN_URL=\"$url\"")
    }

    fun insertAll(url: String, ranges: Iterable<CloseRange>) {
        val values = ContentValues()
        for (item in ranges) {
            try {
                values.clear()
                values.put(COLUMN_URL, url)
                values.put(COLUMN_START, item.start)
                values.put(COLUMN_END, item.end)
                SQLUtil.insert(TABLE, values)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun queryAll(url: String): List<CloseRange> {
        val list = mutableListOf<CloseRange>()
        val cursor =
            SQLUtil.query(TABLE, ALL_COLUMNS, "$COLUMN_URL=?", arrayOf(url), null, null, null) ?: return list
        while (cursor.moveToNext()) {
            val start = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_START))
            val end = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_END))
            list.add(CloseRange(start, end))
        }
        cursor.close()
        return list
    }


}