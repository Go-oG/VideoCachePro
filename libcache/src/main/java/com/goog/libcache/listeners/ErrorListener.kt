package com.goog.libcache.listeners

import com.goog.libcache.model.ProxyError

interface ErrorListener {
    fun onError(error: ProxyError)
}