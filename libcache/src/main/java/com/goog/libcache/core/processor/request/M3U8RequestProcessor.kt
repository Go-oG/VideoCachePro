package com.goog.libcache.core.processor.request

import android.util.Base64
import com.goog.libcache.Config
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.model.ExtraInfo
import com.goog.libcache.utils.LogUtil

import io.lindstrom.m3u8.model.MasterPlaylist
import io.lindstrom.m3u8.model.MediaPlaylist
import io.lindstrom.m3u8.model.MediaSegment
import io.lindstrom.m3u8.model.Variant
import io.lindstrom.m3u8.parser.MasterPlaylistParser
import io.lindstrom.m3u8.parser.MediaPlaylistParser
import io.lindstrom.m3u8.parser.ParsingMode

///用于处理m3u8文本文件内容(不能处理TS片段)
class M3U8RequestProcessor(url: String, config: Config) : AbstractRequestProcessor(url, config) {

    override fun process(request: LocalRequest, info: ExtraInfo) {
        val response = config.httpClient.getRequest(
            request.url,
            null,
            config.headerInjector.addHeaders(request.url)
        )
        val content = response.string()
        if (content.isBlank()) {
            return
        }
        val lastIndex = url.lastIndexOf("/")
        if (lastIndex == -1) {
            return
        }
        val parentPath = url.substring(0, lastIndex)

        var result = convertMediaPlayListContentUrl(content, parentPath, info.port)
        if (result.isBlank()) {
            result = convertMasterPlaylistContentUrl(content, parentPath, info.port)
        }

        if (result.isBlank()) {
            return
        }

        val length = result.toByteArray().size
        val header = (request.buildResponseHeader(response.body.contentType ?: "", length.toLong()))
        request.response(header.byteInputStream(), false)
        request.response(result.byteInputStream(), true)

    }

    override fun addListener(listener: CacheListener) {
        LogUtil.w("${this::class.java.simpleName} not support AddListener")
    }

    override fun removeListener(listener: CacheListener) {
        LogUtil.w("${this::class.java.simpleName} not support removeListener")
    }

    override fun clearListener() {
        LogUtil.w("${this::class.java.simpleName} not support clearListener")
    }

    override fun oneOffHandleProcessor() = true

    override fun getClientsCount() = 1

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


}