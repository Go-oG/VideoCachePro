package com.goog.libcache.processor.request

import com.goog.libcache.ProxyEnv
import com.goog.libcache.http.LocalRequest

interface RequestHandlerFactory {


    fun obtainHandler(config: ProxyEnv,request:LocalRequest): RequestHandler?

}