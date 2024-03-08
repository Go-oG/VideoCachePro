package com.goog.libcache.net.client

import android.net.Uri
import com.goog.libcache.model.CloseRange
import com.goog.libcache.net.Response

interface NetClient {

    fun getRequest(uri: Uri, range: CloseRange?, headers: Map<String, String>?): Response

    fun headRequest(uri: Uri, headers: Map<String, String>?): Response

    fun postRequest(uri: Uri, forms: Map<String, String>?, headers: Map<String, String>?): Response

}