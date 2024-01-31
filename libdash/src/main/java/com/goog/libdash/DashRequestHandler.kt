package com.goog.libdash

import com.goog.libcache.Config
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.model.ExtraInfo
import com.goog.libcache.processor.request.MediaIndexFileHandler
import com.goog.libcache.utils.HttpUtil

class DashRequestHandler(url: String, config: Config) : MediaIndexFileHandler(url, config) {

    override fun process(request: LocalRequest, info: ExtraInfo) {
        val response = config.httpClient.getRequest(request.url, null, config.headerInjector.addHeaders(request.url))
        if (response.code >= 400) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return
        }
        val content = response.string()
        if (content.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return
        }
        val result = convertPlaylistUrl(content, request.url, info.port)
        if (result.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return
        }
        val length = result.toByteArray().size
        val header = (request.buildResponseHeader(response.body.contentType, length.toLong()))
        request.response(header.byteInputStream(), false)
        request.response(result.byteInputStream(), true)
    }

    fun convertPlaylistUrl(content: String, originUrl: String, localPort: Int): String {
        try {
            return DashParser.convert(localPort, originUrl, content)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return ""
    }

}