package com.goog.libcache.components.httpclient

import com.goog.libcache.model.HttpResponse
import com.goog.libcache.model.RequestRange

interface HttpClient {

    fun obtainHeaders(url: String): Map<String, String>?

    fun getRequest(url: String, range: RequestRange?, headers: Map<String, String>?): HttpResponse

    fun headRequest(url: String, headers: Map<String, String>?): HttpResponse

    fun postRequest(url: String, forms: Map<String, String>?, headers: Map<String, String>?): HttpResponse

}