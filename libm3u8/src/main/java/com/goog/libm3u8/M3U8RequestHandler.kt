package com.goog.libm3u8

import android.net.Uri
import android.util.Base64
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.model.SourceInfo
import com.goog.libcache.handler.ManifestRequestHandler
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.components.request.RequestType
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
class M3U8RequestHandler(uri: Uri, env: ProxyContext) : ManifestRequestHandler<HttpLocalRequest>(uri, env) {
    private val m3u8TypeSet =
        setOf("application/vnd.apple.mpegurl",
                "application/x-mpegURL",
                "application/x-mpegurl",
                "audio.mpegurl")

    override fun processRequest(request: HttpLocalRequest): Boolean {
        if (request.type != RequestType.HLS) {
            return false
        }
        val header = context.obtainHeader(request.uri)
        val response = context.httpClient.getRequest(request.uri, null, header)

        if (response.code >= 400) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }

        val content = response.string()
        if (content.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }
        val lastIndex = uri.toString().lastIndexOf("/")
        if (lastIndex == -1) {
            return true
        }
        val parentPath = uri.toString().substring(0, lastIndex)

        var result = convertMediaPlayListContentUrl(content, parentPath, context.port)
        if (result.isBlank()) {
            result = convertMasterPlaylistContentUrl(content, parentPath, context.port)
        }
        if (result.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }
        val length = result.toByteArray().size
        val he=HttpUtil.buildResponseHeader(0,length.toLong(),length.toLong(),response.mime)
        request.response(he.byteInputStream(), false)
        request.response(result.byteInputStream(), true)
        return true
    }

    fun convertMasterPlaylistContentUrl(
        content: String,
        originRequestDomain: String,
        localPort: Int
    ): String {
        try {
            val parser = MasterPlaylistParser(ParsingMode.LENIENT)
            val playList = parser.readPlaylist(content)
            val list = mutableListOf<Variant>()
            for (item in playList.variants()) {
                val url = adjustUrl(item.uri(), originRequestDomain, localPort)
                val r = Variant.builder().from(item)
                    .uri(url).build()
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
        content: String,
        originRequestDomain: String,
        localPort: Int
    ): String {
        try {
            val parser = MediaPlaylistParser(ParsingMode.LENIENT)
            val playList = parser.readPlaylist(content)
            val list = mutableListOf<MediaSegment>()
            for (item in playList.mediaSegments()) {
                val url = adjustUrl(item.uri(), originRequestDomain, localPort)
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

    private fun adjustUrl(url: String, originRequestDomain: String, localPort: Int): String {
        var domain = originRequestDomain
        if (!domain.startsWith("http")) {
            domain = if (domain.startsWith("/")) {
                "http:/$domain"
            } else {
                "http://$domain"
            }
        }
        if (!domain.endsWith("/")) {
            domain = "$domain/"
        }

        var uri = url
        if (!uri.startsWith("http")) {
            uri = if (uri.startsWith("/")) {
                "$domain${uri.substring(1)}"
            } else {
                "$domain$uri"
            }
        }
        uri = Base64.encodeToString(url.encodeToByteArray(), Base64.NO_PADDING)

        return "http://127.0.0.1:$localPort/proxy?originPath=$uri"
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