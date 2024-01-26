package com.goog.libcache.http.client

import com.goog.libcache.model.HttpResponse
import com.goog.libcache.model.ByteRange


interface HttpClient {

    fun getRequest(url: String, range: ByteRange?, headers: Map<String, String>?): HttpResponse

    fun headRequest(url: String, headers: Map<String, String>?): Map<String, String>

    fun postRequest(url: String, forms: Map<String, String>?, headers: Map<String, String>?): HttpResponse

}