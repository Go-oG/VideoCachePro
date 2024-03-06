package com.goog.libm3u8

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.model.SourceInfo
import com.goog.libcache.handler.ManifestRequestHandler
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.handler.http.HttpUriParser
import com.goog.libcache.utils.HttpUtil

import io.lindstrom.m3u8.model.MasterPlaylist
import io.lindstrom.m3u8.model.MediaPlaylist
import io.lindstrom.m3u8.model.MediaSegment
import io.lindstrom.m3u8.model.Variant
import io.lindstrom.m3u8.parser.MasterPlaylistParser
import io.lindstrom.m3u8.parser.MediaPlaylistParser
import io.lindstrom.m3u8.parser.ParsingMode
import java.util.Locale

///用于处理m3u8索引列表内容(不能处理TS片段)
class M3U8RequestHandler(uri: Uri, env: ProxyContext) : ManifestRequestHandler(uri, env) {
    private val m3u8TypeSet =
        setOf(
            "application/vnd.apple.mpegurl",
            "application/x-mpegURL",
            "application/x-mpegurl",
            "audio.mpegurl"
        )

    override fun processRequest(request: LocalRequest): Boolean {
        if (request !is M3U8LocalRequest) {
            return false
        }
        PLogger.i("$tag processRequest() 开始处理HLS清单文件")
        val header = context.obtainHeader(request.uri)
        val response = context.httpClient.getRequest(request.uri, null, header)
        if (response.code >= 400) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }
        val content = response.lines()
        if (content.isEmpty()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }
        var result = convertMediaPlayListContentUrl(request.uri, context.port, content)
        if (result.isBlank()) {
            result = convertMasterPlaylistContentUrl(request.uri, context.port, content)
        }
        if (result.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }

        val length = result.toByteArray().size
        val he = HttpUtil.buildResponseHeader(0, length.toLong() - 1, length.toLong(), response.mime)
        val tt="$he$result\n"
        request.response(tt.toByteArray(), true)

        return true
    }

    fun convertMasterPlaylistContentUrl(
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

    fun convertMediaPlayListContentUrl(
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

    private val uriParser = HttpUriParser()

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
        return m3u8TypeSet.contains(contentType.lowercase(Locale.ROOT))
    }

}