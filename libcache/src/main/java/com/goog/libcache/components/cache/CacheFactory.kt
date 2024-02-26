package com.goog.libcache.components.cache

import com.goog.libcache.ProxyContext

interface CacheFactory {

    fun createdCache(url:String,context: ProxyContext):Cache

}