package com.goog.libcache.http.header

interface HeaderInjector {

    fun addHeaders(url: String): Map<String, String>?

}
