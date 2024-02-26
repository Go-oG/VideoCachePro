package com.goog.libcache.handler

import com.goog.libcache.ProxyEnv
import com.goog.libcache.handler.http.HttpRequestHandler
import com.goog.libcache.model.LocalRequest

class HttpRequestHandlerFactory : RequestHandlerFactory {
    override fun obtainHandler(config: ProxyEnv, request: LocalRequest): RequestHandler {
        if (request.isHead()) {
            return HeadRequestHandler(request.url, config)
        }
        return HttpRequestHandler(request.url, config)
    }
}