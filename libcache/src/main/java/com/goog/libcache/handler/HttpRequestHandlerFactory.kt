package com.goog.libcache.handler

import com.goog.libcache.ProxyEnv
import com.goog.libcache.model.LocalRequest
import com.goog.libcache.handler.http.HttpRequestHandler

class HttpRequestHandlerFactory : RequestHandlerFactory {
    override fun obtainHandler(config: ProxyEnv, request: LocalRequest): RequestHandler {
        return HttpRequestHandler(request.url, config)
    }
}