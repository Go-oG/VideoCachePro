package com.goog.libcache.components.source

import android.net.Uri
import com.goog.libcache.ProxyContext

class DefaultSourceFactory : SourceFactory {
    override fun createSource(uri: Uri, context: ProxyContext): Source {
        return DefaultSource(uri,context)
    }

}