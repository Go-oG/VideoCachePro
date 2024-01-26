package com.goog.libcache.listeners

import java.io.File

interface CacheListener {
    fun onCacheUpdate(cacheFile: File, url: String, percentsAvailable: Int)
}
