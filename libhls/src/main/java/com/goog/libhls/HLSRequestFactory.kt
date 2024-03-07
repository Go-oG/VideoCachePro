package com.goog.libhls

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.handler.http.HttpRequestHandlerFactory
import java.net.Socket

class HLSRequestFactory(val cacheManifest: Boolean = true,
    val expireInterval: Long = -1) : HttpRequestHandlerFactory() {

    override fun obtainProxyUrl(originUri: Uri, port: Int): Uri? {
        if (isM3u8Request(originUri)) {
            return super.obtainProxyUrl(originUri, port)
        }
        return null
    }

    override fun parseSocketRequest(socket: Socket, lines:List<String>,body:ByteArray): LocalRequest? {
        val result = super.parseSocketRequest(socket, lines, body)
        if (result !is HttpLocalRequest) {
            return null
        }
        if (!isM3u8Request(result.uri)) {
            return null
        }

        return HLSLocalRequest(result.socket, result.uri, result.method, result.range, result.headers)
    }

    override fun createRequestHandler(context: ProxyContext, request: LocalRequest): RequestHandler? {
        if (request !is HLSLocalRequest) {
            return null
        }
        return HLSRequestHandler(request.uri, context, cacheManifest, expireInterval)
    }

    private fun isM3u8Request(uri: Uri): Boolean {
        try {
            val path = uri.lastPathSegment
            if (path.isNullOrBlank()) {
                return false
            }
            return (path.endsWith(".m3u8", ignoreCase = true) || path.endsWith(".m3u", ignoreCase = true))
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }

}