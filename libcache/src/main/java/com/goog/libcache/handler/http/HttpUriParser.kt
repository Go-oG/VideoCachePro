package com.goog.libcache.handler.http

import android.net.Uri
import com.goog.libcache.components.UriParser
import com.goog.libcache.model.CacheException
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.IllegalArgumentException

open class HttpUriParser : UriParser {

    private val supportSchemeSet = mutableSetOf("http", "https")

    override fun obtainProxyUrl(originUri: Uri, port: Int): Uri {
        val key = getAuthorityKey()
        val schemeKey = getSchemeKey()
        require(key.isNotBlank()) { "getAuthorityKey() return value isBlank" }
        require(!originUri.queryParameterNames.contains(key)) { "originUri include \"$schemeKey\" please replace getAuthorityKey() return value" }
        require(schemeKey.isNotBlank()) { "getAuthorityKey() return value isBlank" }
        require(!originUri.queryParameterNames.contains(schemeKey)) { "originUri include \"$schemeKey\" please replace getSchemeKey() return value" }


        val builder = originUri.buildUpon()
            .encodedAuthority("127.0.0.1:$port")
            .appendQueryParameter(key, URLEncoder.encode(originUri.authority, "utf-8"))
            .appendQueryParameter(schemeKey, URLEncoder.encode(originUri.scheme, "utf-8"))
        return builder.build()
    }

    override fun parseProxyUrl(proxyRequestUrl: String): Uri {
        var tmpUrl = proxyRequestUrl
        if (!tmpUrl.startsWith("http")) {
            tmpUrl = if (tmpUrl.startsWith("/")) {
                "http://127.0.0.1:8080$tmpUrl"
            } else {
                "http://127.0.0.1:8080/$tmpUrl"
            }
        }
        val key = getAuthorityKey()
        val schemeKey = getSchemeKey()
        val proxyUri = Uri.parse(tmpUrl)

        val authority = URLDecoder.decode(proxyUri.getQueryParameter(key), "utf-8")
        if (authority.isNullOrBlank()) {
            throw IllegalStateException("un not get authority from proxyRequestUrl")
        }
        val scheme = URLDecoder.decode(proxyUri.getQueryParameter(schemeKey), "utf-8")
        if (scheme.isNullOrBlank()) {
            throw IllegalStateException("un not get scheme from proxyRequestUrl")
        }

        val prMap = mutableMapOf<String, String?>()
        for (item in proxyUri.queryParameterNames) {
            if (item == key || item == schemeKey) {
                continue
            }
            prMap[item] = proxyUri.getQueryParameter(item)
        }

        val builder = proxyUri
            .buildUpon()
            .scheme(scheme)
            .encodedAuthority(authority)
            .clearQuery()

        for (item in prMap) {
            builder.appendQueryParameter(item.key, item.value)
        }
        return builder.build()
    }

    protected open fun getAuthorityKey(): String = "pxyAuthority"

    protected open fun getSchemeKey(): String = "pxyScheme"

}