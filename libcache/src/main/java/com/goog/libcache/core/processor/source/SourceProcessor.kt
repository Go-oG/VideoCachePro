package com.goog.libcache.core.processor.source

import com.goog.libcache.core.cache.Cache
import com.goog.libcache.core.source.Source
import com.goog.libcache.listeners.CacheListener

interface SourceProcessor {

    fun read(buffer: ByteArray, offset: Long, length: Int): Int

    fun getSource():Source

    fun getCache():Cache

    fun shutdown()

    fun setCacheListener(cacheListener: CacheListener)

    fun removeCacheListener()

}