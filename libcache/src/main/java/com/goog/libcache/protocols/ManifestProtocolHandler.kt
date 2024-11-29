package com.goog.libcache.protocols

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.PLogger
import com.goog.libcache.protocols.http.HttpProtocolHandler

/**
 * 专门用于处理类似DASH、HLS等文本清单的Handler
 */
abstract  class ManifestProtocolHandler(url: Uri, env: ProxyContext) : HttpProtocolHandler(url, env) {

    override fun isOnceProcessor() = true

    override fun getClientsCount() = 1

    override fun addListener(listener: CacheListener) {
        PLogger.w("${this::class.java.simpleName} not support AddListener")
    }

    override fun removeListener(listener: CacheListener) {
        PLogger.w("${this::class.java.simpleName} not support removeListener")
    }

    override fun clearListener() {
        PLogger.w("${this::class.java.simpleName} not support clearListener")
    }

}