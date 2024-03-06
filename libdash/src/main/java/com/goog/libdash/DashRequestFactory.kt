package com.goog.libdash

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.handler.http.HttpRequestHandlerFactory
import java.net.Socket

class DashRequestFactory : HttpRequestHandlerFactory() {

    override fun obtainProxyUrl(originUri: Uri, port: Int): Uri? {
        if (isDashRequest(originUri)) {
            return super.obtainProxyUrl(originUri, port)
        }
        return null
    }


    override fun parseSocketRequest(socket: Socket, lines:List<String>,body:ByteArray): LocalRequest? {
        val result = super.parseSocketRequest(socket, lines, body)
        if (result !is HttpLocalRequest) {
            return null
        }
        return DashLocalRequest(result.socket, result.uri, result.method, result.range, result.contentType, result.headers);
    }

    override fun createRequestHandler(context: ProxyContext, request: LocalRequest): RequestHandler? {
        if (request !is DashLocalRequest) {
            return null
        }
        return DashRequestHandler(request.uri, context)
    }

    private fun isDashRequest(uri: Uri): Boolean {
        try {
            val path = uri.lastPathSegment
            return !(path.isNullOrBlank() || !path.endsWith(".mpd", ignoreCase = true))
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }

}