package com.goog.libhls

import android.net.Uri
import androidx.core.net.toUri
import com.goog.libcache.PLogger
import com.goog.libcache.ProxyContext
import com.goog.libcache.net.LocalRequest
import com.goog.libcache.protocols.ManifestProtocolHandler
import com.goog.libcache.utils.HttpUtil
import com.google.common.io.Files
import java.io.File
import java.nio.charset.StandardCharsets

class HLSProtocolHandler(
    uri: Uri,
    env: ProxyContext,
    val cacheManifest: Boolean = true,
    val expiredInterval: Long = -1,
    val prefetchCount: Int = 3
) : ManifestProtocolHandler(uri, env) {

    companion object {
        private const val HLS_MIME = "application/x-mpegURL"
    }

    override fun onProcessRequest(request: LocalRequest): Boolean {
        if (request !is HLSLocalRequest) {
            return false
        }

        val lines = loadManifest(request.uri)
        if (lines.isEmpty()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }

        val playlist = HLSParser.parse(lines, request.uri)
        PLogger.i("$tag playlist type=${playlist.type}, segments=${playlist.segments.size}")

        val content = HLSConvert(request.uri).convert(context.port, lines)
        if (content.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }

        val length = content.toByteArray().size
        val he = HttpUtil.buildResponseHeader(0, length.toLong() - 1, length.toLong(), HLS_MIME)
        val resContent = "$he$content"
        request.response(resContent.toByteArray(), true)

        // 对媒体播放列表预取分段
        if (playlist.type == PlaylistType.MEDIA || playlist.type == PlaylistType.VOD) {
            schedulePrefetch(request.uri, playlist)
        }

        return true
    }

    private fun schedulePrefetch(playlistUri: Uri, playlist: HLSPlaylist) {
        if (prefetchCount <= 0 || playlist.segments.isEmpty()) return
        if (playlist.targetDuration == null || playlist.targetDuration <= 0) return

        val prefetchSegments = playlist.segments.take(prefetchCount)
        for (segment in prefetchSegments) {
            context.submitTask {
                try {
                    prefetchSegment(playlistUri, segment)
                } catch (e: Exception) {
                    PLogger.w("$tag prefetch segment failed: ${segment.uri} ${e.message}")
                }
            }
        }
    }

    private fun prefetchSegment(playlistUri: Uri, segment: HLSSegment) {
        val segmentUri = resolveSegmentUri(playlistUri, segment.uri)
        val parsedUri = segmentUri.toUri()

        // 检查是否已经缓存
        val cacheFile = context.obtainCachedFile(parsedUri)
        if (cacheFile.exists() && cacheFile.length() > 0) {
            PLogger.i("$tag segment already cached: $segmentUri")
            return
        }

        val response = context.netClient.getRequest(parsedUri, null, null)
        if (!response.isSuccessful) {
            response.dispose()
            return
        }

        val ins = response.body.inputStream ?: run {
            response.dispose()
            return
        }

        val cache = context.obtainCache(parsedUri)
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

        PLogger.i("$tag prefetched segment: $segmentUri (${offset} bytes)")
        HLSSegmentTracker.recordSegment(playlistUri, segmentUri, cacheFile.absolutePath, offset)
    }

    /**
     * 解析分段URI为绝对地址
     */
    private fun resolveSegmentUri(playlistUri: Uri, segmentPath: String): String {
        if (segmentPath.startsWith("http")) {
            return segmentPath
        }
        val base = buildBaseUrl(playlistUri)
        return base.toUri().buildUpon()
            .appendEncodedPath(segmentPath)
            .build()
            .toString()
    }

    private fun buildBaseUrl(uri: Uri): String {
        val paths = uri.pathSegments
        val builder = Uri.Builder()
            .scheme(uri.scheme)
            .encodedAuthority(uri.encodedAuthority)
        for (i in 0 until paths.size - 1) {
            builder.appendEncodedPath(paths[i])
        }
        return builder.build().toString()
    }

    private fun loadManifest(uri: Uri): List<String> {
        if (!cacheManifest) {
            return loadManifestFromUri(uri, null)
        }

        val info = HLSCacheHelper.query(uri)
        if (info != null) {
            val file = File(info.cachePath)
            if (file.exists() && file.isFile) {
                val lastTime = file.lastModified()
                if (expiredInterval <= 0 || (lastTime > 0 && (System.currentTimeMillis() - lastTime) <= expiredInterval)) {
                    val lines = Files.readLines(file, StandardCharsets.UTF_8)
                    if (lines.isNotEmpty()) {
                        val first = lines.first()
                        if (first.startsWith("#EXTM3U")) {
                            PLogger.i("$tag use cache manifest data")
                            return lines
                        }
                    }
                }
                file.delete()
            }
            HLSCacheHelper.delete(uri)
        }

        val rawLines = loadManifestFromUri(uri, info)
        if (rawLines.isEmpty()) {
            return rawLines
        }

        // 缓存VOD清单或带有TARGETDURATION的直播清单
        val shouldCache = rawLines.any { it.trim().startsWith("#EXT-X-ENDLIST") }
                || rawLines.any { it.trim().startsWith("#EXT-X-TARGETDURATION") }

        if (shouldCache) {
            val file = context.obtainCachedFile(uri)
            com.goog.libcache.utils.IOUtil.linesToByteArray(rawLines).let {
                Files.write(it, file)
            }
            val newInfo = HLSCacheInfo(uri, "", file.absolutePath, System.currentTimeMillis())
            HLSCacheHelper.insert(newInfo)
        }
        return rawLines
    }

    private fun loadManifestFromUri(uri: Uri, cachedInfo: HLSCacheInfo?): List<String> {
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
            return loadCachedLines(cachedInfo!!)
        }
        if (response.code >= 400) {
            response.dispose()
            return listOf()
        }
        val lines = response.lines()
        response.dispose()
        return lines
    }

    private fun loadCachedLines(info: HLSCacheInfo): List<String> {
        val file = File(info.cachePath)
        if (file.exists() && file.isFile) {
            return Files.readLines(file, StandardCharsets.UTF_8)
        }
        return listOf()
    }
}
