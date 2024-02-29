package com.goog.libcache.components.httpclient

import android.net.Uri
import com.goog.libcache.model.Response
import com.google.common.collect.Range

interface HttpClient {

    fun obtainHeaders(url: Uri): Map<String, String>?

    fun getRequest(url: Uri, range: Range<Long>?, headers: Map<String, String>?): Response

    fun headRequest(url: Uri, headers: Map<String, String>?): Response

    fun postRequest(url: Uri, forms: Map<String, String>?, headers: Map<String, String>?): Response

}