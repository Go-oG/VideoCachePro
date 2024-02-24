package com.goog.libcache.components.httpclient

import com.goog.libcache.model.Response
import com.goog.libcache.model.RequestRange

interface HttpClient {

    fun obtainHeaders(url: String): Map<String, String>?

    fun getRequest(url: String, range: RequestRange?, headers: Map<String, String>?): Response

    fun headRequest(url: String, headers: Map<String, String>?): Response

    fun postRequest(url: String, forms: Map<String, String>?, headers: Map<String, String>?): Response

}