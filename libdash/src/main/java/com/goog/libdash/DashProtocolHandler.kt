package com.goog.libdash

import android.net.Uri
import com.goog.libcache.PLogger
import com.goog.libcache.ProxyContext
import com.goog.libcache.protocols.ManifestProtocolHandler
import com.goog.libcache.net.LocalRequest
import com.goog.libcache.utils.HttpUtil

class DashProtocolHandler(uri: Uri, context: ProxyContext) : ManifestProtocolHandler(uri, context) {
    companion object {
        private const val DASH_MIME = "application/dash+xml"
    }

    override fun onProcessRequest(request: LocalRequest): Boolean {
        if (request !is DashLocalRequest) {
            return false
        }

        val response = context.netClient.getRequest(request.uri, null, null)
        val manifest = response.string()
        response.dispose()

        PLogger.i("$tag 请求响应:\n$manifest")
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

    fun convertPlaylistUrl(content: String?, uri: Uri, localPort: Int): String {
        if (content.isNullOrBlank()) {
            return ""
        }
        try {
            return DashParser.convert(localPort, uri, content)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return ""
    }

}