package com.goog.libdash

import android.net.Uri
import androidx.core.net.toUri
import com.goog.libcache.PLogger
import java.io.File

object DashCacheManager {
    private val tag = "DashCacheManager"

    fun getCachedMpds(): List<Uri> {
        val segments = DashSegmentTracker.getCachedMpds()
        val manifests = getCachedManifests()
        val all = mutableListOf<Uri>()
        for (url in segments) {
            all.add(url.toUri())
        }
        for (url in manifests) {
            val uri = url.toUri()
            if (!all.contains(uri)) {
                all.add(uri)
            }
        }
        return all
    }

    fun getCacheSize(mpdUri: Uri): Long {
        val segmentSize = DashSegmentTracker.getCacheSizeForMpd(mpdUri)
        var manifestSize = 0L
        val info = DashCacheHelper.query(mpdUri)
        if (info != null) {
            val file = File(info.cachePath)
            if (file.exists()) {
                manifestSize = file.length()
            }
        }
        return segmentSize + manifestSize
    }

    fun getTotalCacheSize(): Long {
        return DashSegmentTracker.getTotalCacheSize()
    }

    fun clearCache(mpdUri: Uri) {
        val info = DashCacheHelper.query(mpdUri)
        if (info != null) {
            val file = File(info.cachePath)
            if (file.exists()) {
                file.delete()
            }
            DashCacheHelper.delete(mpdUri)
        }
        DashSegmentTracker.clearStream(mpdUri)
        PLogger.i("$tag cleared cache for $mpdUri")
    }

    fun clearAllCache() {
        val manifests = getCachedManifests()
        for (url in manifests) {
            val info = DashCacheHelper.query(url.toUri())
            if (info != null) {
                val file = File(info.cachePath)
                if (file.exists()) {
                    file.delete()
                }
            }
        }
        for (url in manifests) {
            DashCacheHelper.delete(url.toUri())
        }
        DashSegmentTracker.clearAll()
        PLogger.i("$tag cleared all DASH cache")
    }

    fun isStreamFullyCached(mpdUri: Uri, segmentUrls: List<String>): Boolean {
        if (segmentUrls.isEmpty()) return false
        for (url in segmentUrls) {
            if (!DashSegmentTracker.isSegmentCached(url)) {
                return false
            }
        }
        return true
    }

    fun getCachedSegmentCount(mpdUri: Uri): Int {
        return DashSegmentTracker.getCachedSegments(mpdUri).size
    }

    private fun getCachedManifests(): List<String> {
        val result = mutableListOf<String>()
        val cursor = com.goog.libcache.utils.SQLUtil.query(
            "vp_dash_manifest_cache",
            arrayOf("url"),
            null, null, null, null, null
        )
        while (cursor.moveToNext()) {
            result.add(cursor.getString(cursor.getColumnIndexOrThrow("url")))
        }
        cursor.close()
        return result
    }
}
