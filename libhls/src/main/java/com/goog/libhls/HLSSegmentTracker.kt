package com.goog.libhls

import android.content.ContentValues
import android.net.Uri
import com.goog.libcache.utils.SQLUtil

object HLSSegmentTracker {
    private const val TABLE = "hls_segment_cache"
    private const val COLUMN_PLAYLIST_URL = "playlist_url"
    private const val COLUMN_SEGMENT_URL = "segment_url"
    private const val COLUMN_CACHE_PATH = "cache_path"
    private const val COLUMN_SIZE = "size"
    private const val COLUMN_UPDATE_TIME = "update_time"

    private val ALL_COLUMNS = arrayOf(
            COLUMN_PLAYLIST_URL, COLUMN_SEGMENT_URL,
            COLUMN_CACHE_PATH, COLUMN_SIZE, COLUMN_UPDATE_TIME
    )

    private const val CREATE_SQL = "CREATE TABLE IF NOT EXISTS $TABLE (" +
            "$COLUMN_PLAYLIST_URL TEXT NOT NULL," +
            "$COLUMN_SEGMENT_URL TEXT NOT NULL," +
            "$COLUMN_CACHE_PATH TEXT NOT NULL," +
            "$COLUMN_SIZE INTEGER NOT NULL DEFAULT 0," +
            "$COLUMN_UPDATE_TIME TIMESTAMP NOT NULL," +
            "PRIMARY KEY ($COLUMN_PLAYLIST_URL, $COLUMN_SEGMENT_URL)" +
            ");"

    init {
        SQLUtil.executeSQL(CREATE_SQL)
    }

    fun recordSegment(playlistUri: Uri, segmentUri: String, cachePath: String, size: Long) {
        SQLUtil.delete(TABLE, "$COLUMN_PLAYLIST_URL=? AND $COLUMN_SEGMENT_URL=?",
            arrayOf(playlistUri.toString(), segmentUri))
        val values = ContentValues()
        values.put(COLUMN_PLAYLIST_URL, playlistUri.toString())
        values.put(COLUMN_SEGMENT_URL, segmentUri)
        values.put(COLUMN_CACHE_PATH, cachePath)
        values.put(COLUMN_SIZE, size)
        values.put(COLUMN_UPDATE_TIME, System.currentTimeMillis())
        SQLUtil.insert(TABLE, values)
    }

    fun getCachedSegments(playlistUri: Uri): List<String> {
        val result = mutableListOf<String>()
        val cursor = SQLUtil.query(
                TABLE,
                arrayOf(COLUMN_SEGMENT_URL),
                "$COLUMN_PLAYLIST_URL=?",
                arrayOf(playlistUri.toString()),
                null, null, null
        ) ?: return result
        while (cursor.moveToNext()) {
            result.add(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_SEGMENT_URL)))
        }
        cursor.close()
        return result
    }

    fun isSegmentCached(segmentUri: String): Boolean {
        val cursor = SQLUtil.query(
                TABLE,
                arrayOf(COLUMN_SEGMENT_URL),
                "$COLUMN_SEGMENT_URL=?",
                arrayOf(segmentUri),
                null, null, null
        ) ?: return false
        val exists = cursor.count > 0
        cursor.close()
        return exists
    }

    fun getCacheSizeForPlaylist(playlistUri: Uri): Long {
        var total = 0L
        val cursor = SQLUtil.query(
                TABLE,
                arrayOf("SUM($COLUMN_SIZE) as total"),
                "$COLUMN_PLAYLIST_URL=?",
                arrayOf(playlistUri.toString()),
                null, null, null
        ) ?: return 0
        if (cursor.moveToFirst()) {
            total = cursor.getLong(0)
        }
        cursor.close()
        return total
    }

    fun getTotalCacheSize(): Long {
        var total = 0L
        val cursor = SQLUtil.query(
                TABLE,
                arrayOf("SUM($COLUMN_SIZE) as total"),
                null, null, null, null, null
        )
        if (cursor.moveToFirst()) {
            total = cursor.getLong(0)
        }
        cursor.close()
        return total
    }

    fun clearStream(playlistUri: Uri) {
        SQLUtil.delete(TABLE, "$COLUMN_PLAYLIST_URL=?", arrayOf(playlistUri.toString()))
    }

    fun clearAll() {
        SQLUtil.delete(TABLE, null, null)
    }

    fun getCachedPlaylists(): List<String> {
        val result = mutableListOf<String>()
        val cursor = SQLUtil.query(
                TABLE,
                arrayOf(COLUMN_PLAYLIST_URL),
                null, null,
                COLUMN_PLAYLIST_URL,
                null, null
        )
        while (cursor.moveToNext()) {
            val url = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_PLAYLIST_URL))
            if (!result.contains(url)) {
                result.add(url)
            }
        }
        cursor.close()
        return result
    }

}
