package com.goog.libcache.components.cache

import com.goog.libcache.ProxyContext

class DefaultCacheFactory:CacheFactory {
    override fun createdCache(url: String, context: ProxyContext): Cache {
        return DefaultCache(url,context)
    }
}