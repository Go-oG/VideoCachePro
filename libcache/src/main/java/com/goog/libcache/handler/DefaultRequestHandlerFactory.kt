package com.goog.libcache.handler

import com.goog.libcache.components.ProxyEnv
import com.goog.libcache.components.httpclient.LocalRequest
import com.goog.libcache.handler.http.HttpRequestHandler

class DefaultRequestHandlerFactory : RequestHandlerFactory {
    override fun obtainHandler(config: ProxyEnv, request: LocalRequest): RequestHandler {
        return HttpRequestHandler(request.url, config)
    }
}