package com.goog.libcache.components.cache

import android.net.Uri
import com.goog.libcache.ProxyContext

class DefaultCacheFactory:CacheFactory {
    override fun createdCache(uri: Uri, context: ProxyContext): Cache {
        return DefaultCache(uri,context)
    }
}