package com.goog.libcache.headers

interface HeaderInjector {

    fun addHeaders(url: String): Map<String, String>?

}
