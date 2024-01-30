package com.goog.libcache.processor.source

import com.goog.libcache.Config
import com.goog.libcache.cache.Cache
import com.goog.libcache.source.Source
import com.goog.libcache.listeners.CacheListener

class HttpSourceProcessor(config: Config, cacheImpl: Cache, sourceImpl: Source) :
    AbstractProcessor(config, cacheImpl, sourceImpl) {

    private var mListener: CacheListener? = null

    fun registerCacheListener(cacheListener: CacheListener?) {
        mListener = cacheListener
    }

    override fun onCachePercentChanged(percent: Int) {
        mListener?.run {
            onCacheUpdate(cacheImpl.getCacheFile(), sourceImpl.getSourceUrl(), percent)
        }
    }


     companion object {
        private const val NO_CACHE_BARRIER = .2f
    }

}
