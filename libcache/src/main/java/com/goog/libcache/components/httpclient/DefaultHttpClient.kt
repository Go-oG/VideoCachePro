package com.goog.libcache.components.httpclient

import android.net.Uri
import com.goog.libcache.model.Response
import com.goog.libcache.model.ResponseBody
import com.goog.libcache.utils.HttpUtil
import com.goog.libcache.utils.lowerClose
import com.goog.libcache.utils.upperClose
import com.google.common.collect.Range
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

open class DefaultHttpClient(client: OkHttpClient? = null) : HttpClient {

    private var client: OkHttpClient

    init {
        if (client == null) {
            this.client = OkHttpClient().newBuilder()
                .readTimeout(8, TimeUnit.SECONDS)
                .connectTimeout(10, TimeUnit.SECONDS)
                .build()
        } else {
            this.client = client
        }

    }

    override fun obtainHeaders(url: Uri): Map<String, String>? {
        return null
    }

    override fun getRequest(url: Uri, range: Range<Long>?, headers: Map<String, String>?): Response {
        val builder = Request.Builder()
            .url(url.toString())
        headers?.forEach {
            builder.addHeader(it.key, it.value)
        }
        if (range != null) {
            builder.addHeader("Range", HttpUtil.buildRangeHeader(range.lowerClose(), range.upperClose()))
        }
        val call = client.newCall(builder.get().build())
        val response = call.execute()
        return convert(response)
    }

    override fun headRequest(url: Uri, headers: Map<String, String>?): Response {
        val builder = Request.Builder()
            .url(url.toString())
        headers?.forEach {
            builder.addHeader(it.key, it.value)
        }

        val call = client.newCall(builder.head().build())
        val response = call.execute()
        return convert(response)
    }

    override fun postRequest(url: Uri, forms: Map<String, String>?, headers: Map<String, String>?): Response {
        val builder = Request.Builder()
            .url(url.toString())
        headers?.forEach {
            builder.addHeader(it.key, it.value)
        }
        if (forms != null) {
            val bodyBuilder = MultipartBody.Builder()
            forms.forEach {
                bodyBuilder.addFormDataPart(it.key, it.value)
            }
            builder.post(bodyBuilder.build())
        }
        val call = client.newCall(builder.get().build())
        val response = call.execute()
        return convert(response)
    }

    private fun convert(response: okhttp3.Response): Response {
        val body = response.body
        val mimeType = response.headers["Content-Type"] ?: ""
        val contentLength = (response.headers["Content-Length"] ?: "-1").toLongOrNull() ?: -1
        val resultBody: ResponseBody = if (body != null) {
            ResponseBody(mimeType, contentLength, body.byteStream())
        } else {
            ResponseBody(mimeType, contentLength, null)
        }
        return Response(response.code, response.headers.toMap(), resultBody)
    }

}
