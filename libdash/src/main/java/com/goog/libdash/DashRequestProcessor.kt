package com.goog.libdash

import android.util.Base64
import com.goog.libcache.Config
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.model.ExtraInfo
import com.goog.libcache.processor.request.AbstractMediaIndexFileProcessor
import com.goog.libcache.processor.request.AbstractRequestProcessor
import com.goog.libcache.utils.HttpUtil
import com.goog.libcache.utils.LogUtil

class DashRequestProcessor(url: String, config: Config) : AbstractMediaIndexFileProcessor(url, config) {

    override fun process(request: LocalRequest, info: ExtraInfo) {
        val response = config.httpClient.getRequest(request.url, null, config.headerInjector.addHeaders(request.url))
        if (response.code >= 400) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return
        }

        val content = response.string()
        if (content.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return
        }
        val lastIndex = url.lastIndexOf("/")
        if (lastIndex == -1) {
            return
        }
        val parentPath = url.substring(0, lastIndex)

        val result = convertPlaylistUrl(content, parentPath, info.port)
        if (result.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return
        }
        val length = result.toByteArray().size
        val header = (request.buildResponseHeader(response.body.contentType, length.toLong()))
        request.response(header.byteInputStream(), false)
        request.response(result.byteInputStream(), true)
    }

    fun convertPlaylistUrl(content: String, originRequestDomain: String, localPort: Int): String {
        try {

        } catch (e: Exception) {
            e.printStackTrace()
        }
        return ""
    }

    private fun adjustUrl(url: String, originRequestDomain: String, localPort: Int): String {
        var domain = originRequestDomain
        if (!domain.startsWith("http")) {
            domain = if (domain.startsWith("/")) {
                "http:/$domain"
            } else {
                "http://$domain"
            }
        }
        if (!domain.endsWith("/")) {
            domain = "$domain/"
        }

        var uri = url
        if (!uri.startsWith("http")) {
            uri = if (uri.startsWith("/")) {
                "$domain${uri.substring(1)}"
            } else {
                "$domain$uri"
            }
        }
        uri = Base64.encodeToString(url.encodeToByteArray(), Base64.NO_PADDING)

        return "http://127.0.0.1:$localPort/proxy?originPath=$uri"

    }

}