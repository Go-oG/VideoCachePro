package com.goog.libcache.processor

import com.goog.libcache.Config
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.model.SourceInfo
import com.goog.libcache.processor.source.SourceProcessor
import com.goog.libcache.processor.request.HttpRequestProcessor
import com.goog.libcache.processor.request.M3U8RequestProcessor
import com.goog.libcache.processor.request.RequestProcessor
import java.util.Locale

class DefaultRequestProcessorFactory : RequestProcessorFactory {
    private val m3u8TypeSet =
        setOf("application/vnd.apple.mpegurl", "application/x-mpegURL", "application/x-mpegurl", "audio.mpegurl")

    override fun obtainProcessor(config: Config, request: LocalRequest): RequestProcessor {
        if (isM3u8Request1(request)) {
            return M3U8RequestProcessor(request.url, config)
        }
        val info = request.relayResponse(config)
        if (isM3u8Request2(info)) {
            return M3U8RequestProcessor(request.url, config)
        }
        return HttpRequestProcessor(request.url, config)
    }

    private fun isM3u8Request1(request: LocalRequest): Boolean {
        val url = request.url
        return (url.endsWith(".m3u8", ignoreCase = true) || url.endsWith(".m3u", ignoreCase = true))
    }

    private fun isM3u8Request2(info: SourceInfo): Boolean {
        val contentType = info.mime
        return m3u8TypeSet.contains(contentType.lowercase(Locale.ROOT))
    }

}