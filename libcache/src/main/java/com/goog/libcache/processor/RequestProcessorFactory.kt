package com.goog.libcache.processor

import com.goog.libcache.Config
import com.goog.libcache.processor.request.RequestProcessor
import com.goog.libcache.processor.source.SourceProcessor
import com.goog.libcache.http.LocalRequest

interface RequestProcessorFactory {

    fun obtainProcessor(config: Config,request:LocalRequest): RequestProcessor

}