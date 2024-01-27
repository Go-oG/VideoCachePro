package com.goog.libcache.core.source

import android.text.TextUtils
import com.goog.libcache.Config
import com.goog.libcache.core.source.Source
import com.goog.libcache.model.CacheException
import com.goog.libcache.model.SourceInfo
import com.goog.libcache.model.ByteRange
import com.goog.libcache.model.HttpResponse
import com.goog.libcache.utils.HttpUtil.HTTP_OK
import com.goog.libcache.utils.HttpUtil.HTTP_PARTIAL
import com.goog.libcache.utils.LogUtil
import com.goog.libcache.utils.NormalUtil
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.lang.Exception

class HttpUrlSource(val url: String, val config: Config) : Source {
    private var sourceInfo: SourceInfo

    private var inputStream: InputStream? = null

    private var response: HttpResponse? = null

    init {
        val info = config.sourceInfoProvider.getInfo(url)
        this.sourceInfo =
            info ?: SourceInfo(url, Int.MIN_VALUE.toLong(), NormalUtil.getSupportMime(url))
    }

    override fun open(start: Long, end: Long) {
        try {
            val response = openConnection(ByteRange(start, end, -1))
            this.response = response
            val mime = response.body.contentType ?: ""
            inputStream = BufferedInputStream(response.body.inputStream, DEFAULT_BUFFER_SIZE)
            val length = getSourceAvailableTotalLength(response, start, response.code)
            sourceInfo = SourceInfo(sourceInfo.url, length, mime)
            config.sourceInfoProvider.putInfo(sourceInfo.url, sourceInfo)
        } catch (e: IOException) {
            throw CacheException(
                "Error opening connection for " + sourceInfo.url + " with offset " + start,
                e
            )
        }
    }

    private fun getSourceAvailableTotalLength(
        response: HttpResponse,
        offset: Long,
        responseCode: Int
    ): Long {
        val contentLength = getContentLength(response)

        if (responseCode == HTTP_OK) {
            return contentLength
        }

        if (responseCode == HTTP_PARTIAL) {
            return contentLength + offset
        }
        return sourceInfo.length
    }

    override fun close() {
        try {
            response?.dispose()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun getUrl() = url

    override fun read(buffer: ByteArray): Int {
        if (inputStream == null) {
            throw CacheException("Error reading data from " + sourceInfo.url + ": connection is absent!")
        }
        return try {
            inputStream!!.read(buffer, 0, buffer.size)
        } catch (e: InterruptedIOException) {
            throw CacheException("Reading source " + sourceInfo.url + " is interrupted", e)
        } catch (e: IOException) {
            throw CacheException("Error reading data from " + sourceInfo.url, e)
        }
    }

    @Synchronized
    override fun length(): Long {
        if (sourceInfo.length == Integer.MIN_VALUE.toLong()) {
            fetchSourceInfo()
        }
        return sourceInfo.length
    }

    override fun mime(): String {
        if (TextUtils.isEmpty(sourceInfo.mime)) {
            fetchSourceInfo()
        }
        return sourceInfo.mime
    }

    private fun getContentLength(connection: HttpResponse?): Long {
        return connection?.body?.contentLength ?: -1
    }

    private fun fetchSourceInfo() {
        var urlResponse: HttpResponse? = null
        try {
            urlResponse = openConnection(ByteRange(0, -1, -1))
            val length = urlResponse.body.contentLength
            val mime = urlResponse.body.contentType ?: "none"
            sourceInfo = SourceInfo(sourceInfo.url, length, mime)
            config.sourceInfoProvider.putInfo(sourceInfo.url, sourceInfo)
        } catch (e: IOException) {
            LogUtil.e("Error fetching info from " + sourceInfo.url, e)
        } finally {
            urlResponse?.dispose()
        }
    }

    private fun openConnection(byteRange: ByteRange?): HttpResponse {
        var response: HttpResponse
        var redirected: Boolean
        var redirectCount = 0
        var url = sourceInfo.url
        do {
            response = config.httpClient.getRequest(url, byteRange, config.generateHeader(url))
            redirected = response.isRedirect
            if (redirected) {
                url = response.headers["Location"]!!
                redirectCount++
                response.dispose()
            }
            if (redirectCount > config.maxRedirectCount) {
                throw CacheException("Too many redirects: $redirectCount")
            }
        } while (redirected)
        return response
    }

    override fun toString(): String {
        return "HttpUrlSource{sourceInfo='$sourceInfo}"
    }

}
