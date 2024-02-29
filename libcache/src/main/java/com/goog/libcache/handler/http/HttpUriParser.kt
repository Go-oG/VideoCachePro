package com.goog.libcache.handler.http

import android.net.Uri
import com.goog.libcache.components.UriParser
import com.goog.libcache.model.CacheException
import java.net.URLEncoder
import kotlin.IllegalArgumentException

open class HttpUriParser : UriParser {

    private val supportSchemeSet = mutableSetOf("http", "https")

    override fun obtainProxyUrl(originUri: Uri, port: Int): Uri {
        val key = getAuthorityKey()
        if (key.isBlank()) {
            throw IllegalArgumentException("getAuthorityKey() return value isBlank")
        }
        if (originUri.queryParameterNames.contains(key)) {
            throw IllegalArgumentException("originUri include \"$key\" please replace getAuthorityKey() return value")
        }

        val authority = originUri.authority
        val builder = originUri.buildUpon()
            .authority("127.0.0.1:$port")
            .appendQueryParameter(key, URLEncoder.encode(authority, "utf-8"))
        return builder.build()
    }

    override fun parseProxyUrl(proxyRequestUrl: String): Uri {
        val proxyUri =
            try {
                Uri.parse(proxyRequestUrl)
            } catch (_: Exception) {
                throw CacheException("Parse proxy url fail,proxyUrl is $proxyRequestUrl ")
            }
        val key = getAuthorityKey()
        val authority = proxyUri.getQueryParameter(key)
        if (authority.isNullOrBlank()) {
            throw IllegalStateException("un not get authority from proxyRequestUrl")
        }

        val prMap = mutableMapOf<String, String?>()
        for (item in proxyUri.queryParameterNames) {
            if (item == key) {
                continue
            }
            prMap[item] = proxyUri.getQueryParameter(item)
        }

        val builder = proxyUri.buildUpon()
        builder.authority(authority)
        builder.clearQuery()

        for (item in prMap) {
            builder.appendQueryParameter(item.key, item.value)
        }
        return builder.build()
    }

    protected open fun getAuthorityKey(): String = "pxyAuthority"

}