package com.goog.libsmoothstream

import com.goog.libcache.components.ProxyEnv
import com.goog.libcache.components.httpclient.LocalRequest
import com.goog.libcache.handler.RequestHandler

class SSRequestHandler(url: String, env: ProxyEnv) : RequestHandler(url, env) {
    override fun process(request: LocalRequest) {

    }

    override fun oneOffHandleProcessor() = true

    override fun getClientsCount() = 1
}