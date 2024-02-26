package com.goog.libsmoothstream

import com.goog.libcache.ProxyContext
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.model.LocalRequest

class SSRequestHandler(url: String, env: ProxyContext) : RequestHandler(url, env) {
    override fun process(request: LocalRequest) {

    }

    override fun isOnceProcessor() = true

    override fun getClientsCount() = 1
}