package com.goog.libcache.net.client

import android.net.Uri
import com.goog.libcache.model.CloseRange
import com.goog.libcache.net.Response
import com.goog.libcache.net.ResponseBody
import com.goog.libcache.utils.HttpUtil
import java.net.HttpURLConnection
import java.net.URL

open class DefaultNetClient(protected val headerInjector: HeaderInjector? = null) : NetClient {

    companion object {
        private const val CONNECT_TIMEOUT = 15000
        private const val READ_TIMEOUT = 30000
    }

    override fun getRequest(uri: Uri, range: CloseRange?, headers: Map<String, String>?): Response {
        val url = URL(uri.toString())
        val con = url.openConnection() as HttpURLConnection
        con.doInput = true
        con.doOutput = true
        con.useCaches = false
        con.requestMethod = "GET"
        con.connectTimeout = CONNECT_TIMEOUT
        con.readTimeout = READ_TIMEOUT
        val tmpHeader = mergeHeaders(uri, headers)
        tmpHeader?.forEach {
            con.setRequestProperty(it.key, it.value)
        }
        if (range != null) {
            con.setRequestProperty("Range", HttpUtil.buildRangeHeader(range.start, range.end))
        }
        con.connect()
        return convert(con)
    }

    override fun headRequest(uri: Uri, headers: Map<String, String>?): Response {
        val url = URL(uri.toString())
        val con = url.openConnection() as HttpURLConnection
        con.doInput = true
        con.doOutput = true
        con.useCaches = false
        con.requestMethod = "HEAD"
        con.connectTimeout = CONNECT_TIMEOUT
        con.readTimeout = READ_TIMEOUT
        val tmpHeader = mergeHeaders(uri, headers)
        tmpHeader?.forEach {
            con.setRequestProperty(it.key, it.value)
        }
        con.connect()
        return convert(con)
    }

    override fun postRequest(uri: Uri, forms: Map<String, String>?, headers: Map<String, String>?): Response {
        val url = URL(uri.toString())
        val con = url.openConnection() as HttpURLConnection
        con.doInput = true
        con.doOutput = true
        con.useCaches = false
        con.requestMethod = "POST"
        con.connectTimeout = CONNECT_TIMEOUT
        con.readTimeout = READ_TIMEOUT
        val tmpHeader = mergeHeaders(uri, headers)
        tmpHeader?.forEach {
            con.setRequestProperty(it.key, it.value)
        }
        con.connect()
        if (!forms.isNullOrEmpty()) {
            val outs = con.outputStream
            for (item in forms) {
                outs.write("${item.key}:${item.value}\r\n".toByteArray())
            }
            outs.flush()
        }
        return convert(con)
    }

    private fun convert(con: HttpURLConnection): Response {
        val code = con.responseCode
        val responseHeader = getResponseHeader(con)
        val mimeType = responseHeader["Content-Type"] ?: ""
        val contentLength = (responseHeader["Content-Length"] ?: "-1").toLongOrNull() ?: -1
        val ins = con.inputStream
        return URLResponse(con, code, responseHeader, ResponseBody(mimeType, contentLength, ins))
    }

    protected open fun mergeHeaders(uri: Uri, headers: Map<String, String>?): Map<String, String>? {
        val tmpHeaders = headerInjector?.injector(uri)
        if (headers.isNullOrEmpty() && tmpHeaders.isNullOrEmpty()) {
            return null
        }

        if (tmpHeaders.isNullOrEmpty()) {
            return headers
        }
        if (headers.isNullOrEmpty()) {
            return tmpHeaders
        }
        val resultMap = mutableMapOf<String, String>()
        resultMap.putAll(headers)
        resultMap.putAll(tmpHeaders)

        return resultMap
    }

    private fun getResponseHeader(conn: HttpURLConnection): Map<String, String> {
        val responseHeaderMap = conn.headerFields
        val result = mutableMapOf<String, String>()
        for (item in responseHeaderMap) {
            val builder = StringBuilder()
            for (line in item.value) {
                builder.append(line).append(";")
            }
            result[item.key] = builder.toString()
        }
        return result
    }

    private class URLResponse(private val conn: HttpURLConnection, code: Int, headers: Map<String, String>,
        body: ResponseBody) : Response(code, headers, body) {

        override fun dispose() {
            super.dispose()
            conn.disconnect()
        }
    }
}