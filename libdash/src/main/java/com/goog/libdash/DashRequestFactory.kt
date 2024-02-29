package com.goog.libdash

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.handler.RequestHandlerFactory
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.components.request.RequestType
import com.goog.libcache.handler.http.HttpRequestHandlerFactory
import java.io.ByteArrayInputStream
import java.net.Socket

class DashRequestFactory : HttpRequestHandlerFactory() {

    override fun obtainProxyUrl(originUri: Uri, port: Int): Uri? {
        if (isDashRequest(originUri)) {
            return super.obtainProxyUrl(originUri, port)
        }
        return null
    }

    override fun createRequestHandler(context: ProxyContext, request: LocalRequest): RequestHandler<*>? {
        if(request.type!=RequestType.DASH){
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