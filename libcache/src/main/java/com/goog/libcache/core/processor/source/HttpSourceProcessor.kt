package com.goog.libcache.core.processor.source

import com.goog.libcache.Config
import com.goog.libcache.core.cache.Cache
import com.goog.libcache.core.source.HttpUrlSource
import com.goog.libcache.core.source.Source
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.listeners.CacheListener
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.util.Locale

 class HttpSourceProcessor(config: Config, cache: Cache, source: Source) :
    AbstractProcessor(config, cache, source) {

    private var listener: CacheListener? = null

    fun registerCacheListener(cacheListener: CacheListener?) {
        listener = cacheListener
    }

    override fun onCachePercentChanged(percent: Int) {
        listener?.run {
            onCacheUpdate(cache.getFile(), source.getUrl(), percent)
        }
    }


     companion object {
        private const val NO_CACHE_BARRIER = .2f
    }

}
