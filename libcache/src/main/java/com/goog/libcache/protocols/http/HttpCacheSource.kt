package com.goog.libcache.protocols.http

import com.goog.libcache.ProxyContext
import com.goog.libcache.cache.Cache
import com.goog.libcache.source.Source
import com.goog.libcache.listeners.CacheListener

open class HttpCacheSource(config: ProxyContext, cacheImpl: Cache, source: Source) :
    CacheSource(config, cacheImpl, source) {

    private var mListener: CacheListener? = null

    fun registerCacheListener(cacheListener: CacheListener?) {
        mListener = cacheListener
    }

    override fun onCachePercentChanged(percent: Float) {
        mListener?.run {
            onCacheUpdate(cache.getCacheFile(), source.uri, percent)
        }
    }

    companion object {
        private const val NO_CACHE_BARRIER = .2f
    }

}
