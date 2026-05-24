package com.goog.libhls

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.net.HttpLocalRequest
import com.goog.libcache.protocols.ProtocolHandler
import com.goog.libcache.net.LocalRequest
import com.goog.libcache.protocols.http.HttpRequestHandlerFactory
import java.net.Socket

class HLSRequestFactory(
    val cacheManifest: Boolean = true,
    val expireInterval: Long = -1,
    val prefetchCount: Int = 3
) : HttpRequestHandlerFactory() {

    override fun obtainProxyUrl(context: ProxyContext,rawUri: Uri, port: Int,allowUseCache:Boolean): Uri? {
        if (isM3u8Request(rawUri)) {
            return super.obtainProxyUrl(context,rawUri, port,allowUseCache)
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

    override fun obtainHandler(context: ProxyContext, request: LocalRequest): ProtocolHandler? {
        if (request !is HLSLocalRequest) {
            return null
        }
        return HLSProtocolHandler(request.uri, context, cacheManifest, expireInterval, prefetchCount)
    }

    private fun isM3u8Request(uri: Uri): Boolean {
        try {
            val path = uri.lastPathSegment
            if (path.isNullOrBlank()) {
                return false
            }
            return (path.endsWith(".m3u8", ignoreCase = true) || path.endsWith(".m3u", ignoreCase = true))
        } catch (_: Exception) {
        }
        return false
    }

    override fun allowUseLocalUriWhenBuildProxyUri(rawUri: Uri)=false
}