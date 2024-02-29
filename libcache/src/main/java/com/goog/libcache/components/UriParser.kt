package com.goog.libcache.components

import android.net.Uri

interface UriParser {

    fun obtainProxyUrl(originUri: Uri, port: Int): Uri

    fun parseProxyUrl(proxyRequestUrl: String): Uri

}