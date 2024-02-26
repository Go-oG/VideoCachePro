package com.goog.libcache.handler

import com.goog.libcache.ProxyContext
import com.goog.libcache.handler.http.HttpRequestHandler
import com.goog.libcache.model.LocalRequest

class HttpRequestHandlerFactory : RequestHandlerFactory {
    override fun obtainHandler(context: ProxyContext, request: LocalRequest): RequestHandler {
        if (request.isHead()) {
            return HeadRequestHandler(request.url, context)
        }
        return HttpRequestHandler(request.url, context)
    }
}