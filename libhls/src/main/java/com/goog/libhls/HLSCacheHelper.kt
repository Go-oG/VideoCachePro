package com.goog.libhls

import android.content.ContentValues
import android.net.Uri
import androidx.core.database.getStringOrNull
import com.goog.libcache.components.db.SQLFactory

object HLSCacheHelper {
    private const val TABLE = "hls_manifest_cache"
    private const val COLUMN_ID = "_id"
    private const val COLUMN_URL = "url"
    private const val COLUMN_MIME = "mime"
    private const val COLUMN_PATH = "file_path"
    private const val COLUMN_UPDATE_TIME = "data_update_time"

    private val ALL_COLUMNS = arrayOf(COLUMN_ID, COLUMN_URL, COLUMN_MIME, COLUMN_PATH, COLUMN_UPDATE_TIME)

    private const val CREATE_SQL = "CREATE TABLE IF NOT EXISTS " + TABLE + " (" +
            COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
            COLUMN_URL + " TEXT NOT NULL," +
            COLUMN_MIME + " TEXT," +
            COLUMN_PATH + " TEXT NOT NULL," +
            COLUMN_UPDATE_TIME + " TIMESTAMP NOT NULL" +
            ");"

    init {
        SQLFactory.executeSQL(CREATE_SQL)
    }

    fun delete(uri: Uri) {
        SQLFactory.executeSQL("delete from $TABLE where ${COLUMN_URL}=\"${uri.toString()}\"")
    }

    fun insert(info: HLSCacheInfo) {
        val values = ContentValues()
        values.put(COLUMN_URL, info.uri.toString())
        values.put(COLUMN_MIME, info.mime)
        values.put(COLUMN_PATH, info.cachePath)
        values.put(COLUMN_UPDATE_TIME, info.updateTime)
        SQLFactory.insert(TABLE, values)
    }

    fun query(uri: Uri): HLSCacheInfo? {
        val cursor =
            SQLFactory.query(TABLE, ALL_COLUMNS, "${COLUMN_URL}=?", arrayOf(uri.toString()), null,
                    null, null) ?: return null
        var info: HLSCacheInfo? = null
        while (cursor.moveToNext()) {
            val url = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_URL))
            val mime = cursor.getStringOrNull(cursor.getColumnIndexOrThrow(COLUMN_MIME))
            val path = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_PATH))
            val time = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_UPDATE_TIME))
            info = HLSCacheInfo(Uri.parse(url), mime, path, time)
            break
        }
        cursor.close()
        return info
    }


}