package com.goog.libcache.components.source

import com.goog.libcache.ProxyContext

class DefaultSourceFactory : SourceFactory {
    override fun createSource(url: String, context: ProxyContext): Source {
        return DefaultSource(url,context)
    }

}