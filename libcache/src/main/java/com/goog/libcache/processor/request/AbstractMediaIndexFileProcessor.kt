package com.goog.libcache.processor.request

import com.goog.libcache.Config
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.model.ExtraInfo
import com.goog.libcache.utils.LogUtil

abstract class AbstractMediaIndexFileProcessor(url: String, config: Config) : AbstractRequestProcessor(url, config) {
    override fun process(request: LocalRequest, info: ExtraInfo) {

    }

    override fun oneOffHandleProcessor() = true

    override fun getClientsCount() = 1

    override fun addListener(listener: CacheListener) {
        LogUtil.w("${this::class.java.simpleName} not support AddListener")
    }

    override fun removeListener(listener: CacheListener) {
        LogUtil.w("${this::class.java.simpleName} not support removeListener")
    }

    override fun clearListener() {
        LogUtil.w("${this::class.java.simpleName} not support clearListener")
    }

}