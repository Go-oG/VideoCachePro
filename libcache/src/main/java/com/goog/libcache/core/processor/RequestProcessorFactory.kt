package com.goog.libcache.core.processor

import com.goog.libcache.Config
import com.goog.libcache.core.processor.request.RequestProcessor
import com.goog.libcache.core.processor.source.SourceProcessor
import com.goog.libcache.http.LocalRequest

interface RequestProcessorFactory {

    fun obtainProcessor(config: Config,request:LocalRequest): RequestProcessor

}