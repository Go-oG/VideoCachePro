package com.goog.libdash

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.handler.ManifestRequestHandler
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.utils.HttpUtil

class DashRequestHandler(uri: Uri, context: ProxyContext) : ManifestRequestHandler(uri, context) {

    override fun processRequest(request: LocalRequest): Boolean {
        if (request !is DashLocalRequest) {
            return false
        }
        val header = context.httpClient.obtainHeaders(request.uri)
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
        val result = convertPlaylistUrl(content, request.uri, context.port)
        if (result.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }
        val length = result.toByteArray().size.toLong()
        val hed = HttpUtil.buildResponseHeader(0, length, length, response.mime)

        request.response(hed.byteInputStream(), false)
        request.response(result.byteInputStream(), true)
        return true
    }

    fun convertPlaylistUrl(content: String, uri: Uri, localPort: Int): String {
        try {
            return DashParser.convert(localPort, uri, content)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return ""
    }

}