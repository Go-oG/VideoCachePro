package com.goog.libcache.http.client

import com.goog.libcache.model.HttpResponse
import com.goog.libcache.model.HttpResponseBody
import com.goog.libcache.model.ByteRange
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.InputStream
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

    override fun getRequest(url: String, range: ByteRange?, headers: Map<String, String>?): HttpResponse {
        val builder = Request.Builder()
            .url(url)
        headers?.forEach {
            builder.addHeader(it.key, it.value)
        }
        if (range != null) {
            val rh = range.buildRequestHeader()
            builder.addHeader(rh.first, rh.second)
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
        val resultBody: HttpResponseBody = if (body != null) {
            val contentType = body.contentType()?.toString() ?: ""
            HttpResponseBody(contentType, body.contentLength(), body.byteStream())
        } else {
            HttpResponseBody("", 0, StringBufferInputStream(""))
        }
        return HttpResponse(response.code, response.headers.toMap(), resultBody)
    }

}
