package com.goog.libhls

import android.net.Uri
import androidx.core.net.toUri
import com.goog.libcache.PLogger
import java.io.File

object HLSCacheManager {
    private val tag = "HLSCacheManager"

    /**
     * 获取所有已缓存的HLS播放列表
     */
    fun getCachedPlaylists(): List<Uri> {
        val playlists = HLSSegmentTracker.getCachedPlaylists()
        val manifestPlaylists = getCachedManifests()
        val all = mutableListOf<Uri>()
        for (url in playlists) {
            all.add(url.toUri())
        }
        for (url in manifestPlaylists) {
            val uri = url.toUri()
            if (!all.contains(uri)) {
                all.add(uri)
            }
        }
        return all
    }

    /**
     * 获取指定HLS流的缓存大小(字节)
     */
    fun getCacheSize(playlistUri: Uri): Long {
        val segmentSize = HLSSegmentTracker.getCacheSizeForPlaylist(playlistUri)
        var manifestSize = 0L
        val info = HLSCacheHelper.query(playlistUri)
        if (info != null) {
            val file = File(info.cachePath)
            if (file.exists()) {
                manifestSize = file.length()
            }
        }
        return segmentSize + manifestSize
    }

    /**
     * 获取所有HLS缓存的总大小(字节)
     */
    fun getTotalCacheSize(): Long {
        return HLSSegmentTracker.getTotalCacheSize()
    }

    /**
     * 清除指定HLS流的所有缓存(manifest + segments)
     */
    fun clearCache(playlistUri: Uri) {
        val info = HLSCacheHelper.query(playlistUri)
        if (info != null) {
            val file = File(info.cachePath)
            if (file.exists()) {
                file.delete()
            }
            HLSCacheHelper.delete(playlistUri)
        }
        HLSSegmentTracker.clearStream(playlistUri)
        PLogger.i("$tag cleared cache for $playlistUri")
    }

    /**
     * 清除所有HLS缓存
     */
    fun clearAllCache() {
        val playlists = getCachedManifests()
        for (url in playlists) {
            val info = HLSCacheHelper.query(url.toUri())
            if (info != null) {
                val file = File(info.cachePath)
                if (file.exists()) {
                    file.delete()
                }
            }
        }
        for (url in playlists) {
            HLSCacheHelper.delete(url.toUri())
        }
        HLSSegmentTracker.clearAll()
        PLogger.i("$tag cleared all HLS cache")
    }

    /**
     * 检查VOD流是否已完整缓存
     */
    fun isStreamFullyCached(playlistUri: Uri, segments: List<HLSSegment>): Boolean {
        if (segments.isEmpty()) return false
        for (segment in segments) {
            if (!HLSSegmentTracker.isSegmentCached(segment.uri)) {
                return false
            }
        }
        return true
    }

    /**
     * 获取已缓存的分段数量
     */
    fun getCachedSegmentCount(playlistUri: Uri): Int {
        return HLSSegmentTracker.getCachedSegments(playlistUri).size
    }

    private fun getCachedManifests(): List<String> {
        val result = mutableListOf<String>()
        val cursor = com.goog.libcache.utils.SQLUtil.query(
                "hls_manifest_cache",
                arrayOf("url"),
                null, null, null, null, null)
        while (cursor.moveToNext()) {
            result.add(cursor.getString(cursor.getColumnIndexOrThrow("url")))
        }
        cursor.close()
        return result
    }
}
