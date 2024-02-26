package com.goog.libdash

import com.goog.libcache.ProxyContext
import com.goog.libcache.handler.ManifestRequestHandler
import com.goog.libcache.model.LocalRequest
import com.goog.libcache.utils.HttpUtil

class DashRequestHandler(url: String, context: ProxyContext) : ManifestRequestHandler(url, context) {

    override fun process(request: LocalRequest) {
        val header = context.httpClient.obtainHeaders(request.url)
        val response = context.httpClient.getRequest(request.url, null, header)
        if (response.code >= 400) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return
        }
        val content = response.string()
        if (content.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return
        }
        val result = convertPlaylistUrl(content, request.url, context.port)
        if (result.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return
        }
        val length = result.toByteArray().size.toLong()
        val hed = HttpUtil.buildResponseHeader(0, length, length, response.mime)

        request.response(hed.byteInputStream(), false)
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