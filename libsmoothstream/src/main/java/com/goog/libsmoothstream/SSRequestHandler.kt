package com.goog.libsmoothstream

import com.goog.libcache.ProxyEnv
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.model.LocalRequest

class SSRequestHandler(url: String, env: ProxyEnv) : RequestHandler(url, env) {
    override fun process(request: LocalRequest) {

    }

    override fun oneOffHandleProcessor() = true

    override fun getClientsCount() = 1
}