package com.goog.libcache.components.source

import com.goog.libcache.ProxyContext

interface SourceFactory {

    fun createSource(url: String, context: ProxyContext): Source
}