package com.goog.libhls

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.model.SourceInfo
import com.goog.libcache.handler.ManifestRequestHandler
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.handler.http.HttpUriParser
import com.goog.libcache.utils.HttpUtil
import com.goog.libcache.utils.IOUtil
import com.google.common.base.Splitter
import com.google.common.io.Files

import io.lindstrom.m3u8.model.MasterPlaylist
import io.lindstrom.m3u8.model.MediaPlaylist
import io.lindstrom.m3u8.model.MediaSegment
import io.lindstrom.m3u8.model.Variant
import io.lindstrom.m3u8.parser.MasterPlaylistParser
import io.lindstrom.m3u8.parser.MediaPlaylistParser
import io.lindstrom.m3u8.parser.ParsingMode
import java.io.File
import java.io.StringReader
import java.lang.StringBuilder
import java.nio.charset.StandardCharsets
import java.util.Locale

///只适用于处理HLS清单文件索引列表内容(不能处理TS片段)
class HLSRequestHandler(uri: Uri, env: ProxyContext,
    val cacheManifest: Boolean,
    val expiredInterval: Long
) : ManifestRequestHandler(uri, env) {
    companion object {
        private const val HLS_MIME = "application/x-mpegURL"

        private val HLS_TYPE_SET = setOf(
                "application/vnd.apple.mpegurl",
                "application/x-mpegURL",
                "application/x-mpegurl",
                "audio.mpegurl")
    }

    private val uriParser = HttpUriParser()

    override fun processRequest(request: LocalRequest): Boolean {
        val result = processRequestInner(request)
        finishProcessRequest(request)
        return result
    }

    private fun processRequestInner(request: LocalRequest): Boolean {
        if (request !is HLSLocalRequest) {
            return false
        }
        val manifest = loadManifest(request.uri)
        if (manifest.isEmpty()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }
        val pair = convertRawData(request.uri, context.port, manifest)
        val content = pair.second
        if (content.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }
        val length = content.toByteArray().size
        val he = HttpUtil.buildResponseHeader(0, length.toLong() - 1, length.toLong(), HLS_MIME)

        val resContent = "$he$content"
        request.response(resContent.toByteArray(), true)
        return true
    }

    private fun loadManifest(uri: Uri): List<String> {
        if (!cacheManifest) {
            return loadManifestFromUri(uri)
        }
        var info = HLSCacheHelper.query(uri)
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

        val rawManifest = loadManifestFromUri(uri)
        if (rawManifest.isEmpty()) {
            return rawManifest
        }

        val lastLine = rawManifest.last()
        if (lastLine.startsWith("#EXT-X-ENDLIST")) {
            val file = context.obtainCachedFile(uri)
            Files.write(IOUtil.linesToByteArray(rawManifest), file)
            info = HLSCacheInfo(uri, "", file.absolutePath, System.currentTimeMillis())
            HLSCacheHelper.insert(info)
        }
        return rawManifest
    }

    private fun loadManifestFromUri(uri: Uri): List<String> {
        val header = context.obtainHeader(uri)
        val response = context.httpClient.getRequest(uri, null, header)
        if (response.code >= 400) {
            return listOf()
        }
        return response.lines()
    }

    private fun convertRawData(rawRequestUrl: Uri,
        localPort: Int,
        lines: List<String>): Pair<Boolean, String> {
        var result = convertMediaPlayList(rawRequestUrl, localPort, lines)
        var mediaPlaylist = true
        if (result.isBlank()) {
            result = convertMasterPlaylist(rawRequestUrl, localPort, lines)
            mediaPlaylist = false
        }
        return Pair(mediaPlaylist, result)
    }

    private fun convertMasterPlaylist(
        rawRequestUrl: Uri,
        localPort: Int,
        lines: List<String>): String {
        try {
            val parser = MasterPlaylistParser(ParsingMode.LENIENT)
            val playList = parser.readPlaylist(lines.listIterator())
            val list = mutableListOf<Variant>()
            for (item in playList.variants()) {
                val url = appendUrl(item.uri(), rawRequestUrl, localPort)
                val r = Variant.builder().from(item).uri(url).build()
                list.add(r)
            }

            val result = MasterPlaylist.builder()
                .from(playList)
                .variants(list)
                .build()

            return parser.writePlaylistAsString(result)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return ""
    }

    private fun convertMediaPlayList(
        rawRequestUrl: Uri,
        localPort: Int,
        lines: List<String>): String {
        try {
            val parser = MediaPlaylistParser(ParsingMode.LENIENT)
            val playList = parser.readPlaylist(lines.listIterator())
            val list = mutableListOf<MediaSegment>()
            for (item in playList.mediaSegments()) {
                val url = appendUrl(item.uri(), rawRequestUrl, localPort)
                val r = MediaSegment.builder().from(item)
                    .uri(url).build()
                list.add(r)
            }
            val result = MediaPlaylist.builder()
                .from(playList)
                .mediaSegments(list)
                .build()
            return parser.writePlaylistAsString(result)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return ""
    }

    private fun appendUrl(url: String, originUri: Uri, localPort: Int): String {
        var rawUrl = url
        if (!rawUrl.startsWith("http")) {
            val paths = originUri.pathSegments
            val tmpUri = Uri.Builder()
                .scheme(originUri.scheme)
                .encodedAuthority(originUri.encodedAuthority)
            for (i in 0 until paths.size - 1) {
                val p = paths[i]
                tmpUri.appendPath(p)
            }
            tmpUri.appendEncodedPath(url)
            for (q in originUri.queryParameterNames) {
                tmpUri.appendQueryParameter(q, originUri.getQueryParameter(q))
            }
            rawUrl = tmpUri.build().toString()
        }
        return uriParser.obtainProxyUrl(Uri.parse(rawUrl), localPort).toString()
    }

    private fun isM3u8Request1(request: LocalRequest): Boolean {
        val url = request.uri.lastPathSegment
        if (url.isNullOrBlank()) {
            return false
        }
        return (url.endsWith(".m3u8", ignoreCase = true) || url.endsWith(".m3u", ignoreCase = true))
    }

    private fun isM3u8Request2(info: SourceInfo): Boolean {
        val contentType = info.mime
        return HLS_TYPE_SET.contains(contentType.lowercase(Locale.ROOT))
    }

}