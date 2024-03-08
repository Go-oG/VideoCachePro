package com.goog.libcache.uriparser

import android.net.Uri

interface UriParser {

    fun obtainProxyUrl(originUri: Uri, port: Int): Uri

    fun parseProxyUrl(proxyRequestUrl: String): Uri

}