package com.goog.libcache.handler

import com.goog.libcache.components.ProxyEnv
import com.goog.libcache.components.httpclient.LocalRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.utils.LogUtil

/**
 * 专门用于处理类似DASH、HLS等文本清单的CacheClient
 */
abstract class ManifestRequestHandler(url: String, env: ProxyEnv) : RequestHandler(url, env) {

    override fun process(request: LocalRequest) {

    }

    override fun oneOffHandleProcessor() = true

    override fun getClientsCount() = 1

    override fun addListener(listener: CacheListener) {
        LogUtil.w("${this::class.java.simpleName} not support AddListener",TAG)
    }

    override fun removeListener(listener: CacheListener) {
        LogUtil.w("${this::class.java.simpleName} not support removeListener",TAG)
    }

    override fun clearListener() {
        LogUtil.w("${this::class.java.simpleName} not support clearListener",TAG)
    }

}