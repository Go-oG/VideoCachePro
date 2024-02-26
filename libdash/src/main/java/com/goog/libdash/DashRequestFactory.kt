package com.goog.libdash

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.handler.RequestHandlerFactory
import com.goog.libcache.model.LocalRequest

class DashRequestFactory : RequestHandlerFactory {

    override fun obtainHandler(context: ProxyContext, request: LocalRequest): RequestHandler? {
        val url = request.url
        if (url.isBlank()) {
            return null
        }
        try {
            val uri = Uri.parse(url)
            val path = uri.path
            if (path.isNullOrBlank() || !path.endsWith(".mpd", ignoreCase = true)) {
                return null
            }
            return DashRequestHandler(request.url, context)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

}