package com.goog.libcache.handler

import com.goog.libcache.ProxyContext
import com.goog.libcache.model.LocalRequest

/**
 * CacheClient 工厂类,负责创建处理对应请求的CacheClient
 */

interface RequestHandlerFactory {

    fun obtainHandler(context: ProxyContext, request: LocalRequest): RequestHandler?

}