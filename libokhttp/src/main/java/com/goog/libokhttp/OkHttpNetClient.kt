package com.goog.libokhttp

import android.net.Uri
import com.goog.libcache.model.CloseRange
import com.goog.libcache.net.Response
import com.goog.libcache.net.ResponseBody
import com.goog.libcache.net.client.DefaultNetClient
import com.goog.libcache.net.client.HeaderInjector
import com.goog.libcache.utils.HttpUtil
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

open class OkHttpNetClient(client: OkHttpClient? = null, headerInjector: HeaderInjector? = null) :
    DefaultNetClient(headerInjector) {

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

    override fun getRequest(uri: Uri, range: CloseRange?, headers: Map<String, String>?): Response {
        val builder = Request.Builder()
            .url(uri.toString())
        mergeHeaders(uri, headers)?.forEach {
            builder.addHeader(it.key, it.value)
        }
        if (range != null) {
            builder.addHeader("Range", HttpUtil.buildRangeHeader(range.start, range.end))
        }
        val call = client.newCall(builder.get().build())
        val response = call.execute()
        return convert(response)
    }

    override fun headRequest(uri: Uri, headers: Map<String, String>?): Response {
        val builder = Request.Builder()
            .url(uri.toString())
        mergeHeaders(uri, headers)?.forEach {
            builder.addHeader(it.key, it.value)
        }

        val call = client.newCall(builder.head().build())
        val response = call.execute()
        return convert(response)
    }

    override fun postRequest(uri: Uri, forms: Map<String, String>?, headers: Map<String, String>?): Response {
        val builder = Request.Builder()
            .url(uri.toString())
        mergeHeaders(uri, headers)?.forEach {
            builder.addHeader(it.key, it.value)
        }
        if (forms != null) {
            val bodyBuilder = MultipartBody.Builder()
            forms.forEach {
                bodyBuilder.addFormDataPart(it.key, it.value)
            }
            builder.post(bodyBuilder.build())
        }
        val call = client.newCall(builder.build())
        val response = call.execute()
        return convert(response)
    }

    private fun convert(response: okhttp3.Response): Response {
        val body = response.body
        val mimeType = response.headers["Content-Type"] ?: ""
        val contentLength = (response.headers["Content-Length"] ?: "-1").toLongOrNull() ?: -1
        val resultBody = ResponseBody(mimeType, contentLength, body.byteStream())
        return OkHttpResponse(response, response.code, response.headers.toMap(), resultBody)
    }

    private class OkHttpResponse(
        private val rawResponse: okhttp3.Response,
        code: Int,
        headers: Map<String, String>,
        body: ResponseBody
    ) : Response(code, headers, body) {

        override fun dispose() {
            super.dispose()
            rawResponse.close()
        }
    }
}
