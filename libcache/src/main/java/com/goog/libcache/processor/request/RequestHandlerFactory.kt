package com.goog.libcache.processor.request

import com.goog.libcache.Config
import com.goog.libcache.http.LocalRequest

interface RequestHandlerFactory {


    fun obtainHandler(config: Config,request:LocalRequest): RequestHandler?

}