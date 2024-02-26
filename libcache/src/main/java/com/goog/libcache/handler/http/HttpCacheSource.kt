package com.goog.libcache.handler.http

import com.goog.libcache.ProxyContext
import com.goog.libcache.components.cache.Cache
import com.goog.libcache.components.source.Source
import com.goog.libcache.listeners.CacheListener

open class HttpCacheSource(config: ProxyContext, cacheImpl: Cache, sourceImpl: Source) :
    CacheSource(config, cacheImpl, sourceImpl) {

    private var mListener: CacheListener? = null

    fun registerCacheListener(cacheListener: CacheListener?) {
        mListener = cacheListener
    }

    override fun onCachePercentChanged(percent: Int) {
        mListener?.run {
            onCacheUpdate(cache.getCacheFile(), source.getSourceUrl(), percent)
        }
    }


    companion object {
        private const val NO_CACHE_BARRIER = .2f
    }

}
