package com.goog.libcache.handler.http

import com.goog.libcache.components.ProxyEnv
import com.goog.libcache.cache.Cache
import com.goog.libcache.source.Source
import com.goog.libcache.listeners.CacheListener

class HttpCacheSource(config: ProxyEnv, cacheImpl: Cache, sourceImpl: Source) :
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
