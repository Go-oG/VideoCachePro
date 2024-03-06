package com.goog.libcache.listeners

import android.net.Uri
import java.io.File

interface CacheListener {
    fun onCacheUpdate(cacheFile: File, uri: Uri, percent: Float)

    fun onCacheComplete(cacheFile: File, uri: Uri){}
}
