package com.goog.libcache.components.httpclient

import com.goog.libcache.model.HttpResponse
import com.goog.libcache.model.HttpResponseBody
import com.goog.libcache.model.RequestRange
import com.goog.libcache.utils.HttpUtil
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.StringBufferInputStream
import java.util.concurrent.TimeUnit

class DefaultHttpClient(client: OkHttpClient? = null) : HttpClient {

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

    override fun obtainHeaders(url: String): Map<String, String>? {
        return null
    }

    override fun getRequest(url: String, range: RequestRange?, headers: Map<String, String>?): HttpResponse {
        val builder = Request.Builder()
            .url(url)
        headers?.forEach {
            builder.addHeader(it.key, it.value)
        }
        if (range != null) {
            builder.addHeader("Range", HttpUtil.buildRangeHeader(range.start, range.end))
        }
        val call = client.newCall(builder.get().build())
        val response = call.execute()
        return convert(response)
    }

    override fun headRequest(url: String, headers: Map<String, String>?): HttpResponse {
        val builder = Request.Builder()
            .url(url)
        headers?.forEach {
            builder.addHeader(it.key, it.value)
        }

        val call = client.newCall(builder.head().build())
        val response = call.execute()
        return convert(response)
    }

    override fun postRequest(url: String, forms: Map<String, String>?, headers: Map<String, String>?): HttpResponse {
        val builder = Request.Builder()
            .url(url)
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

    private fun convert(response: Response): HttpResponse {
        val body = response.body
        val mimeType = response.headers["Content-Type"] ?: ""
        val contentLength = (response.headers["Content-Length"] ?: "-1").toLongOrNull() ?: -1
        val resultBody: HttpResponseBody = if (body != null) {
            HttpResponseBody(mimeType, contentLength, body.byteStream())
        } else {
            HttpResponseBody(mimeType, contentLength, StringBufferInputStream(""))
        }
        return HttpResponse(response.code, response.headers.toMap(), resultBody)
    }

}
