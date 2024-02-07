package com.goog.libdash

import android.net.Uri
import com.goog.libcache.ProxyEnv
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.processor.request.RequestHandler
import com.goog.libcache.processor.request.RequestHandlerFactory

class DashRequestFactory : RequestHandlerFactory {

    override fun obtainHandler(config: ProxyEnv, request: LocalRequest): RequestHandler? {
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
            return DashRequestHandler(request.url, config)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

}