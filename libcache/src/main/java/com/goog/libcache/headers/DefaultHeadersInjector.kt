package com.goog.libcache.headers

class DefaultHeadersInjector : HeaderInjector {
    override fun addHeaders(url: String?): Map<String?, String?>? {
        return HashMap()
    }
}
