package com.goog.libm3u8

import android.net.Uri
import com.goog.libcache.ProxyEnv
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.processor.request.RequestHandler
import com.goog.libcache.processor.request.RequestHandlerFactory

class M3U8RequestFactory : RequestHandlerFactory {
    override fun obtainHandler(config: ProxyEnv, request: LocalRequest): RequestHandler? {
        if (!isM3u8Request(request)) {
            return null
        }
        return M3U8RequestHandler(request.url, config)
    }

    private fun isM3u8Request(request: LocalRequest): Boolean {
        val url = request.url
        try {
            val uri = Uri.parse(url)
            val path = uri.path!!
            return (path.endsWith(".m3u8", ignoreCase = true) || path.endsWith(".m3u", ignoreCase = true))
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }

}