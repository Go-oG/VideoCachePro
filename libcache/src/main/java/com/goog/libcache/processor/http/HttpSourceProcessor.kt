package com.goog.libcache.processor.http

import com.goog.libcache.ProxyEnv
import com.goog.libcache.cache.Cache
import com.goog.libcache.source.Source
import com.goog.libcache.listeners.CacheListener

class HttpSourceProcessor(config: ProxyEnv, cacheImpl: Cache, sourceImpl: Source) :
    SourceProcessor(config, cacheImpl, sourceImpl) {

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
