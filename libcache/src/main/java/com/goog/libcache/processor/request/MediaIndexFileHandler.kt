package com.goog.libcache.processor.request

import com.goog.libcache.ProxyEnv
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.utils.LogUtil

abstract class MediaIndexFileHandler(url: String, env: ProxyEnv) : RequestHandler(url, env) {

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