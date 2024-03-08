package com.goog.libdash

import android.net.Uri
import com.goog.libcache.PLogger
import com.goog.libcache.ProxyContext
import com.goog.libcache.handler.ManifestRequestHandler
import com.goog.libcache.net.LocalRequest
import com.goog.libcache.utils.HttpUtil

class DashRequestHandler(uri: Uri, context: ProxyContext) : ManifestRequestHandler(uri, context) {
    companion object {
        private val DASH_MIME = "application/dash+xml"
    }

    override fun processRequest(request: LocalRequest): Boolean {
        if (request !is DashLocalRequest) {
            return false
        }
        val response = context.netClient.getRequest(request.uri, null, null)
        if (response.code >= 400) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }
        val manifest = response.string()
        PLogger.i("$tag 请求响应:\n$manifest")
        if (manifest.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }
        val content = convertPlaylistUrl(manifest, request.uri, context.port)

        PLogger.i("$tag 转换结果:\n${content}")

        if (content.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }

        val length = content.toByteArray().size
        val he = HttpUtil.buildResponseHeader(0, length.toLong() - 1, length.toLong(), DASH_MIME)
        val resContent = "$he$content"
        request.response(resContent.toByteArray(), true)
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