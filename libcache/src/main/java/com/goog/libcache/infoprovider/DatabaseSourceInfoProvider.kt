package com.goog.libcache.infoprovider

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.goog.libcache.model.SourceInfo
import com.goog.libcache.utils.CheckUtil.checkAllNotNull
import kotlin.jvm.internal.Intrinsics

class DatabaseSourceInfoProvider(context: Context?) : SQLiteOpenHelper(context, "AndroidVideoCache.db", null, 1),
    SourceInfoProvider {
    init {
        Intrinsics.checkNotNull(context)
    }

    override fun onCreate(db: SQLiteDatabase) {
        Intrinsics.checkNotNull(db)
        db.execSQL(CREATE_SQL)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw IllegalStateException("Should not be called. There is no any migration")
    }

    override fun getInfo(url: String): SourceInfo? {
        Intrinsics.checkNotNull(url)
        var cursor: Cursor? = null
        return try {
            cursor = readableDatabase.query(TABLE,
                    ALL_COLUMNS, COLUMN_URL + "=?",
                    arrayOf(url), null, null, null)
            if (cursor == null || !cursor.moveToFirst()) null else convert(cursor)
        } finally {
            cursor?.close()
        }
    }

    override fun putInfo(url: String, sourceInfo: SourceInfo) {
        checkAllNotNull(url, sourceInfo)
        val sourceInfoFromDb = getInfo(url)
        val exist = sourceInfoFromDb != null
        val contentValues = convert(sourceInfo)
        if (exist) {
            writableDatabase.update(TABLE, contentValues, COLUMN_URL + "=?", arrayOf(url))
        } else {
            writableDatabase.insert(TABLE, null, contentValues)
        }
    }

    override fun deleteInfo(url: String) {

    }

    override fun release() {
        close()
    }

    private fun convert(cursor: Cursor): SourceInfo {
        return SourceInfo(
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_URL)),
                cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_LENGTH)),
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MIME))
        )
    }

    private fun convert(sourceInfo: SourceInfo?): ContentValues {
        val values = ContentValues()
        values.put(COLUMN_URL, sourceInfo!!.url)
        values.put(COLUMN_LENGTH, sourceInfo.length)
        values.put(COLUMN_MIME, sourceInfo.mime)
        return values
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
