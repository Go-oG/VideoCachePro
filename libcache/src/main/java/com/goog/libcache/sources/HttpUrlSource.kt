package com.goog.libcache.sources

import android.text.TextUtils
import com.goog.libcache.http.header.DefaultHeadersInjector
import com.goog.libcache.http.header.HeaderInjector
import com.goog.libcache.model.CacheException
import com.goog.libcache.model.SourceInfo
import com.goog.libcache.infoprovider.SourceInfoProvider
import com.goog.libcache.infoprovider.SourceInfoStorageFactory
import com.goog.libcache.utils.LogUtil
import com.goog.libcache.utils.NormalUtil
import com.goog.libcache.utils.NormalUtil.close
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.HttpURLConnection
import java.net.URL

class HttpUrlSource : Source {
    private val sourceInfoProvider: SourceInfoProvider
    private val headerInjector: HeaderInjector

    private var sourceInfo: SourceInfo

    private var inputStream: InputStream? = null

    private var connection: HttpURLConnection? = null


    @JvmOverloads
    constructor(url: String,
                sourceInfoProvider: SourceInfoProvider = SourceInfoStorageFactory.newEmptySourceInfoStorage()) :
            this(url, sourceInfoProvider, DefaultHeadersInjector())

    constructor(url: String, sourceInfoProvider: SourceInfoProvider, headerInjector: HeaderInjector?) {
        this.sourceInfoProvider = sourceInfoProvider
        this.headerInjector = checkNotNull(headerInjector)
        val sourceInfo = sourceInfoProvider.getInfo(url)
        this.sourceInfo = sourceInfo ?: SourceInfo(url, Int.MIN_VALUE.toLong(), NormalUtil.getSupportMime(url))
    }

    constructor(source: HttpUrlSource) {
        sourceInfo = source.sourceInfo
        sourceInfoProvider = source.sourceInfoProvider
        headerInjector = source.headerInjector
    }

    @Synchronized
    override fun length(): Long {
        if (sourceInfo.length.compareTo(Int.MIN_VALUE) == 0) {
            fetchContentInfo()
        }
        return sourceInfo.length
    }

    override fun open(offset: Long) {
        try {
            connection = openConnection(offset, -1)
            val mime = connection!!.contentType
            inputStream = BufferedInputStream(connection!!.inputStream, DEFAULT_BUFFER_SIZE)
            val length = readSourceAvailableBytes(connection, offset, connection!!.responseCode)
            sourceInfo = SourceInfo(sourceInfo.url, length, mime)
            sourceInfoProvider.putInfo(sourceInfo.url, sourceInfo)
        } catch (e: IOException) {
            throw CacheException("Error opening connection for " + sourceInfo.url + " with offset " + offset, e)
        }
    }

    private fun readSourceAvailableBytes(connection: HttpURLConnection?, offset: Long, responseCode: Int): Long {
        val contentLength = getContentLength(connection)
        return if (responseCode == HttpURLConnection.HTTP_OK) contentLength else if (responseCode == HttpURLConnection.HTTP_PARTIAL) contentLength + offset else sourceInfo.length
    }

    private fun getContentLength(connection: HttpURLConnection?): Long {
        val contentLengthValue = connection!!.getHeaderField("Content-Length")
        return contentLengthValue?.toLong() ?: -1
    }

    override fun close() {
        if (connection != null) {
            try {
                connection!!.disconnect()
            } catch (e: NullPointerException) {
                val message = "Wait... but why? WTF!? " +
                        "Really shouldn't happen any more after fixing https://github.com/danikula/AndroidVideoCache/issues/43. " +
                        "If you read it on your device log, please, notify me danikula@gmail.com or create issue here " +
                        "https://github.com/danikula/AndroidVideoCache/issues."
                throw RuntimeException(message, e)
            } catch (e: IllegalArgumentException) {
                val message = "Wait... but why? WTF!? " +
                        "Really shouldn't happen any more after fixing https://github.com/danikula/AndroidVideoCache/issues/43. " +
                        "If you read it on your device log, please, notify me danikula@gmail.com or create issue here " +
                        "https://github.com/danikula/AndroidVideoCache/issues."
                throw RuntimeException(message, e)
            } catch (e: ArrayIndexOutOfBoundsException) {
                LogUtil.e("Error closing connection correctly. Should happen only on Android L. " +
                        "If anybody know how to fix it, please visit https://github.com/danikula/AndroidVideoCache/issues/88. " +
                        "Until good solution is not know, just ignore this issue :(", e)
            }
        }
    }

    @Throws(CacheException::class)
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

    private fun fetchContentInfo() {
        LogUtil.d("Read content info from " + sourceInfo.url)
        var urlConnection: HttpURLConnection? = null
        var inputStream: InputStream? = null
        try {
            urlConnection = openConnection(0, 10000)
            val length = getContentLength(urlConnection)
            val mime = urlConnection.contentType
            inputStream = urlConnection.inputStream
            sourceInfo = SourceInfo(sourceInfo.url, length, mime)
            sourceInfoProvider.putInfo(sourceInfo.url, sourceInfo)
            LogUtil.d("Source info fetched: $sourceInfo")
        } catch (e: IOException) {
            LogUtil.e("Error fetching info from " + sourceInfo.url, e)
        } finally {
            close(inputStream)
            urlConnection?.disconnect()
        }
    }

    private fun openConnection(offset: Long, timeout: Int): HttpURLConnection {
        var connection: HttpURLConnection
        var redirected: Boolean
        var redirectCount = 0
        var url = sourceInfo.url
        do {
            LogUtil.d("Open connection " + (if (offset > 0) " with offset $offset" else "") + " to " + url)
            connection = URL(url).openConnection() as HttpURLConnection
            injectCustomHeaders(connection, url)
            if (offset > 0) {
                connection.setRequestProperty("Range", "bytes=$offset-")
            }
            if (timeout > 0) {
                connection.connectTimeout = timeout
                connection.readTimeout = timeout
            }
            val code = connection.responseCode
            redirected =
                code == HttpURLConnection.HTTP_MOVED_PERM || code == HttpURLConnection.HTTP_MOVED_TEMP || code == HttpURLConnection.HTTP_SEE_OTHER
            if (redirected) {
                url = connection.getHeaderField("Location")
                redirectCount++
                connection.disconnect()
            }
            if (redirectCount > MAX_REDIRECTS) {
                throw CacheException("Too many redirects: $redirectCount")
            }
        } while (redirected)
        return connection
    }

    private fun injectCustomHeaders(connection: HttpURLConnection, url: String) {
        val extraHeaders = headerInjector.addHeaders(url)
        extraHeaders?.let {
            for ((key, value) in it) {
                connection.setRequestProperty(key, value)
            }
        }
    }

    @get:Throws(CacheException::class)
    @get:Synchronized
    val mime: String
        get() {
            if (TextUtils.isEmpty(sourceInfo.mime)) {
                fetchContentInfo()
            }
            return sourceInfo.mime
        }
    val url: String
        get() = sourceInfo.url

    override fun toString(): String {
        return "HttpUrlSource{sourceInfo='$sourceInfo}"
    }

    companion object {
        private const val MAX_REDIRECTS = 5
    }
}
