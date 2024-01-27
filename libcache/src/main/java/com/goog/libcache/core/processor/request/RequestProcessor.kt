package com.goog.libcache.core.processor.request

import com.goog.libcache.http.LocalRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.model.ExtraInfo

interface RequestProcessor {

    fun process(request: LocalRequest,info: ExtraInfo)

    fun shutdown()

    ///当前处理着是否为一次性处理着
    fun oneOffHandleProcessor(): Boolean

    fun getClientsCount(): Int

    fun addListener(listener: CacheListener)

    fun removeListener(listener: CacheListener)

    fun clearListener()
}