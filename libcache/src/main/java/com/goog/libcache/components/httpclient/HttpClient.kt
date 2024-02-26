package com.goog.libcache.components.httpclient

import com.goog.libcache.model.Range
import com.goog.libcache.model.Response

interface HttpClient {

    fun obtainHeaders(url: String): Map<String, String>?

    fun getRequest(url: String, range: Range?, headers: Map<String, String>?): Response

    fun headRequest(url: String, headers: Map<String, String>?): Response

    fun postRequest(url: String, forms: Map<String, String>?, headers: Map<String, String>?): Response

}