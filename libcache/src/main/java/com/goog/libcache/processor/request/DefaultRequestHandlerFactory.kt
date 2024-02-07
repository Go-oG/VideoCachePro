package com.goog.libcache.processor.request

import com.goog.libcache.ProxyEnv
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.processor.http.HttpRequestHandler

class DefaultRequestHandlerFactory : RequestHandlerFactory {
    override fun obtainHandler(config: ProxyEnv, request: LocalRequest): RequestHandler {
        return HttpRequestHandler(request.url, config)
    }
}