package com.goog.libcache.components.infoprovider

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.BaseSQLHelper
import com.goog.libcache.model.SourceInfo
import com.goog.libcache.utils.NormalUtil
import kotlin.jvm.internal.Intrinsics

open class DefaultSourceInfoProvider(context: Context) : BaseSQLHelper(context,1,"SIDB"), SourceInfoProvider {

    override fun onCreate(db: SQLiteDatabase) {
        Intrinsics.checkNotNull(db)
        db.execSQL(CREATE_SQL)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw IllegalStateException("Should not be called. There is no any migration")
    }

    override fun getInfo(url: Uri, env: ProxyContext): SourceInfo {
        var cursor: Cursor? = null
        var info: SourceInfo? = try {
            cursor = readableDatabase.query(
                    TABLE,
                    ALL_COLUMNS, "$COLUMN_URL=?",
                    arrayOf(url.toString()), null, null, null
            )
            if (cursor == null || !cursor.moveToFirst()) null else convert(cursor)
        } finally {
            cursor?.close()
        }
        if (info != null) {
            return info
        }

        val header = env.httpClient.obtainHeaders(url)
        val response = env.httpClient.headRequest(url, header)
        info = SourceInfo(url, response.body.contentLength, response.body.contentType)
        saveInfo(url, info)
        return info
    }

    override fun saveInfo(url: Uri, sourceInfo: SourceInfo) {
        deleteInfo(url)
        val values = ContentValues()
        values.put(COLUMN_URL, sourceInfo.uri.toString())
        values.put(COLUMN_LENGTH, sourceInfo.length)
        values.put(COLUMN_MIME, sourceInfo.mime)
        writableDatabase.insert(TABLE, null, values)
    }

    override fun deleteInfo(url: Uri) {
        writableDatabase.delete(TABLE, "$COLUMN_URL=?", arrayOf(url.toString()))
    }

    override fun release() {
        close()
    }

    private fun convert(cursor: Cursor): SourceInfo {
        return SourceInfo(
                Uri.parse(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_URL))),
                cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_LENGTH)),
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MIME))
        )
    }

    companion object {
        private const val TABLE = "SourceInfo"
        private const val COLUMN_ID = "_id"
        private const val COLUMN_URL = "url"
        private const val COLUMN_LENGTH = "length"
        private const val COLUMN_MIME = "mime"
        private val ALL_COLUMNS = arrayOf(COLUMN_ID, COLUMN_URL, COLUMN_LENGTH, COLUMN_MIME)
        private const val CREATE_SQL = "CREATE TABLE " + TABLE + " (" +
                COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                COLUMN_URL + " TEXT NOT NULL," +
                COLUMN_MIME + " TEXT," +
                COLUMN_LENGTH + " INTEGER" +
                ");"
    }
}
