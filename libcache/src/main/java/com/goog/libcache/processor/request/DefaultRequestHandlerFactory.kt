package com.goog.libcache.processor.request

import com.goog.libcache.Config
import com.goog.libcache.http.LocalRequest

class DefaultRequestHandlerFactory : RequestHandlerFactory {
    override fun obtainHandler(config: Config, request: LocalRequest): RequestHandler {
        return HttpRequestHandler(request.url, config)
    }
}