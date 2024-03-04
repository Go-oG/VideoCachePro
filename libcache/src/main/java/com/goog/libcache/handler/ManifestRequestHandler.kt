package com.goog.libcache.handler

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.components.logger.ProxyLogger
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.handler.http.HttpRequestHandler

/**
 * 专门用于处理类似DASH、HLS等文本清单的Handler
 */
abstract class ManifestRequestHandler(url: Uri, env: ProxyContext) : HttpRequestHandler(url, env) {

    override fun isOnceProcessor() = true

    override fun getClientsCount() = 1

    override fun addListener(listener: CacheListener) {
        ProxyLogger.w("${this::class.java.simpleName} not support AddListener")
    }

    override fun removeListener(listener: CacheListener) {
        ProxyLogger.w("${this::class.java.simpleName} not support removeListener")
    }

    override fun clearListener() {
        ProxyLogger.w("${this::class.java.simpleName} not support clearListener")
    }

}