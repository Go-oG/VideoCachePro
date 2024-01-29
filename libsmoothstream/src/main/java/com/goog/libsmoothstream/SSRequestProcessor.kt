package com.goog.libsmoothstream

import com.goog.libcache.Config
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.model.ExtraInfo
import com.goog.libcache.processor.request.AbstractRequestProcessor

class SSRequestProcessor(url: String, config: Config) : AbstractRequestProcessor(url, config) {
    override fun process(request: LocalRequest, info: ExtraInfo) {

    }

    override fun oneOffHandleProcessor() = true

    override fun getClientsCount() = 1
}