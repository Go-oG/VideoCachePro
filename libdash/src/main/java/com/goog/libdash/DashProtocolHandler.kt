package com.goog.libdash

import android.net.Uri
import com.goog.libcache.PLogger
import com.goog.libcache.ProxyContext
import com.goog.libcache.protocols.ManifestProtocolHandler
import com.goog.libcache.net.LocalRequest
import com.goog.libcache.utils.HttpUtil
import java.io.File
import java.nio.charset.StandardCharsets
import androidx.core.net.toUri

class DashProtocolHandler(
    uri: Uri,
    context: ProxyContext,
    val cacheManifest: Boolean = true,
    val expiredInterval: Long = -1,
    val prefetchCount: Int = 3
) : ManifestProtocolHandler(uri, context) {

    companion object {
        private const val DASH_MIME = "application/dash+xml"
    }

    override fun onProcessRequest(request: LocalRequest): Boolean {
        if (request !is DashLocalRequest) {
            return false
        }

        val manifest = loadManifest(request.uri)
        if (manifest.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }

        PLogger.i("$tag 请求响应:\n$manifest")
        val content = convertPlaylistUrl(manifest, request.uri, context.port)
        PLogger.i("$tag 转换结果:\n$content")

        if (content.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }

        val length = content.toByteArray().size
        val he = HttpUtil.buildResponseHeader(0, length.toLong() - 1, length.toLong(), DASH_MIME)
        val resContent = "$he$content"
        request.response(resContent.toByteArray(), true)

        schedulePrefetch(request.uri, manifest)

        return true
    }

    private fun schedulePrefetch(mpdUri: Uri, manifest: String) {
        if (prefetchCount <= 0) return

        context.submitTask {
            try {
                val templates = DashManifestParser.parseTemplates(manifest, mpdUri)
                var prefetched = 0
                for (template in templates) {
                    if (prefetched >= prefetchCount && template.initializationUrl == null) break
                    for (url in template.segmentUrls) {
                        if (prefetched >= prefetchCount) break
                        try {
                            if (prefetchSegment(mpdUri, url)) {
                                prefetched++
                            }
                        } catch (e: Exception) {
                            PLogger.w("$tag prefetch segment failed: $url ${e.message}")
                        }
                    }
                }
                PLogger.i("$tag prefetched $prefetched segments for $mpdUri")
            } catch (e: Exception) {
                PLogger.w("$tag schedulePrefetch failed: ${e.message}")
            }
        }
    }

    private fun prefetchSegment(mpdUri: Uri, segmentUrl: String): Boolean {
        val uri = segmentUrl.toUri()

        val cacheFile = context.obtainCachedFile(uri)
        if (cacheFile.exists() && cacheFile.length() > 0) {
            PLogger.i("$tag segment already cached: $segmentUrl")
            return false
        }

        val response = context.netClient.getRequest(uri, null, null)
        if (!response.isSuccessful) {
            response.dispose()
            return false
        }

        val ins = response.body.inputStream ?: run {
            response.dispose()
            return false
        }

        val cache = context.obtainCache(uri)
        val buffer = ByteArray(8192)
        var offset = 0L
        var readBytes: Int
        while (true) {
            readBytes = ins.read(buffer)
            if (readBytes == -1) break
            try {
                cache.write(offset, buffer, 0, readBytes)
            } catch (_: Exception) {
            }
            offset += readBytes
        }
        cache.flush()
        cache.tryComplete(response.contentLength)
        cache.close()
        response.dispose()

        PLogger.i("$tag prefetched segment: $segmentUrl (${offset} bytes)")
        DashSegmentTracker.recordSegment(mpdUri, segmentUrl, cacheFile.absolutePath, offset)
        return true
    }

    private fun loadManifest(uri: Uri): String {
        if (!cacheManifest) {
            val response = context.netClient.getRequest(uri, null, null)
            val content = response.string()
            response.dispose()
            return content
        }

        val info = DashCacheHelper.query(uri)
        if (info != null) {
            val file = File(info.cachePath)
            if (file.exists() && file.isFile) {
                val lastTime = file.lastModified()
                if (expiredInterval <= 0 || (lastTime > 0 && (System.currentTimeMillis() - lastTime) <= expiredInterval)) {
                    val content = file.readText(StandardCharsets.UTF_8)
                    if (content.isNotBlank() && isValidMpd(content)) {
                        PLogger.i("$tag use cache manifest data")
                        return content
                    }
                }
                file.delete()
            }
            DashCacheHelper.delete(uri)
        }

        val rawContent = loadManifestFromUri(uri, info)
        if (rawContent.isBlank()) {
            return rawContent
        }

        val file = context.obtainCachedFile(uri)
        file.writeText(rawContent, StandardCharsets.UTF_8)
        val newInfo = DashCacheInfo(uri, DASH_MIME, file.absolutePath, System.currentTimeMillis())
        DashCacheHelper.insert(newInfo)

        return rawContent
    }

    private fun loadManifestFromUri(uri: Uri, cachedInfo: DashCacheInfo?): String {
        val headers = mutableMapOf<String, String>()
        if (cachedInfo != null) {
            headers["If-Modified-Since"] = java.text.SimpleDateFormat(
                "EEE, dd MMM yyyy HH:mm:ss 'GMT'",
                java.util.Locale.US
            ).format(java.util.Date(cachedInfo.updateTime))
        }

        val response = context.netClient.getRequest(uri, null, headers)
        if (response.code == 304) {
            response.dispose()
            return loadCachedContent(cachedInfo!!)
        }
        if (response.code >= 400) {
            response.dispose()
            return ""
        }
        val content = response.string()
        response.dispose()
        return content
    }

    private fun loadCachedContent(info: DashCacheInfo): String {
        val file = File(info.cachePath)
        if (file.exists() && file.isFile) {
            return file.readText(StandardCharsets.UTF_8)
        }
        return ""
    }

    private fun isValidMpd(content: String): Boolean {
        return content.contains("<Period", ignoreCase = true)
    }

    private fun convertPlaylistUrl(content: String?, uri: Uri, localPort: Int): String {
        if (content.isNullOrBlank()) {
            return ""
        }
        try {
            return DashParser.convert(localPort, uri, content)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return ""
    }
}
