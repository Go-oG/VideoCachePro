package com.goog.libcache.core.processor

import com.goog.libcache.Config
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.core.processor.source.SourceProcessor
import com.goog.libcache.core.processor.request.HttpRequestProcessor
import com.goog.libcache.core.processor.request.M3U8RequestProcessor
import com.goog.libcache.core.processor.request.RequestProcessor


class DefaultRequestProcessorFactory : RequestProcessorFactory {

    override fun obtainProcessor(config: Config, request: LocalRequest): RequestProcessor {
        if (isM3u8Request(request)) {
            return M3U8RequestProcessor(request.url, config)
        }
        return HttpRequestProcessor(request.url, config)
    }

    private fun isM3u8Request(request: LocalRequest): Boolean {
        val url = request.url
        if (url.endsWith(".m3u8", ignoreCase = true) ||
            url.endsWith(".m3u", ignoreCase = true)
        ) {
            return true
        }
        val contentType = request.contentType?.trim()
        if ("application/vnd.apple.mpegurl".equals(contentType, ignoreCase = true)) {
            return true
        }
        return "audio.mpegurl".equals(contentType, ignoreCase = true)
    }


}