package com.goog.libcache.listeners

import android.net.Uri
import java.io.File

interface CacheListener {
    fun onCacheUpdate(cacheFile: File, uri: Uri, percentsAvailable: Int)

    fun onCacheComplete(cacheFile: File, uri: Uri){}
}
