package com.goog.libcache.components.source

import android.net.Uri
import com.goog.libcache.ProxyContext

interface SourceFactory {

    fun createSource(uri: Uri, context: ProxyContext): Source
}