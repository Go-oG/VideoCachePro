package com.goog.libcache.source

import android.net.Uri
import com.goog.libcache.ProxyContext

interface SourceFactory {

    fun createSource(uri: Uri, context: ProxyContext): Source
}