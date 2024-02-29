package com.goog.libcache.components.cache

import android.net.Uri
import com.goog.libcache.ProxyContext

interface CacheFactory {

    fun createdCache(uri: Uri, context: ProxyContext): Cache

}