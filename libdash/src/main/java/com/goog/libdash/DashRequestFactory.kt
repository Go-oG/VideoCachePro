package com.goog.libdash

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.net.HttpLocalRequest
import com.goog.libcache.protocols.ProtocolHandler
import com.goog.libcache.net.LocalRequest
import com.goog.libcache.protocols.http.HttpRequestHandlerFactory
import java.net.Socket

class DashRequestFactory(
    val cacheManifest: Boolean = true,
    val expireInterval: Long = -1,
    val prefetchCount: Int = 3
) : HttpRequestHandlerFactory() {

    override fun obtainProxyUrl(context: ProxyContext, rawUri: Uri, port: Int, allowUseCache: Boolean): Uri? {
        if (isDashRequest(rawUri)) {
            return super.obtainProxyUrl(context, rawUri, port, allowUseCache)
        }
        return null
    }

    override fun parseSocketRequest(socket: Socket, lines: List<String>, body: ByteArray): LocalRequest? {
        val result = super.parseSocketRequest(socket, lines, body)
        if (result !is HttpLocalRequest) {
            return null
        }
        if (!isDashRequest(result.uri)) {
            return null
        }
        return DashLocalRequest(result.socket, result.uri, result.method, result.range, result.headers)
    }

    override fun obtainHandler(context: ProxyContext, request: LocalRequest): ProtocolHandler? {
        if (request !is DashLocalRequest) {
            return null
        }
        return DashProtocolHandler(request.uri, context, cacheManifest, expireInterval, prefetchCount)
    }

    private fun isDashRequest(uri: Uri): Boolean {
        try {
            val scheme = uri.scheme
            if (scheme.isNullOrBlank()) {
                return false
            }
            if (!(scheme.startsWith("http") || scheme.startsWith("https"))) {
                return false
            }
            val path = uri.lastPathSegment
            if (path.isNullOrBlank()) {
                return false
            }
            return path.endsWith(".mpd", ignoreCase = true)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }

    override fun allowUseLocalUriWhenBuildProxyUri(rawUri: Uri): Boolean {
        return false
    }
}
