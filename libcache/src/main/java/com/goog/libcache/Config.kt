package com.goog.libcache

import com.goog.libcache.core.processor.DefaultRequestProcessorFactory
import com.goog.libcache.core.processor.RequestProcessorFactory
import com.goog.libcache.core.server.AbstractProxyCacheServer
import com.goog.libcache.core.server.ProxyCacheServer
import com.goog.libcache.diskusage.DiskUsage
import com.goog.libcache.file.DefaultFileNameGenerator
import com.goog.libcache.diskusage.UnlimitedDiskUsage
import com.goog.libcache.file.FileNameGenerator
import com.goog.libcache.http.client.DefaultHttpClient
import com.goog.libcache.http.client.HttpClient
import com.goog.libcache.http.header.DefaultHeadersInjector
import com.goog.libcache.http.header.HeaderInjector
import com.goog.libcache.infoprovider.DatabaseSourceInfoProvider
import com.goog.libcache.infoprovider.SourceInfoProvider
import com.goog.libcache.listeners.ErrorListener
import com.goog.libcache.model.ProxyError
import com.goog.libcache.utils.ContextUtil
import java.io.File
import java.util.regex.Pattern

class Config(
    cacheRoot: File? = null,
    fileNameGenerator: FileNameGenerator? = null,
    diskUsage: DiskUsage? = null,
    sourceInfoProvider: SourceInfoProvider? = null,
    headerInjector: HeaderInjector? = null,
    httpClient: HttpClient? = null,
    threadCount: Int? = null,
    socketMaxConnectCount: Int? = null,
    errorListener: ErrorListener? = null,
    maxRedirectCount: Int? = null,
    requestProcessorFactory: RequestProcessorFactory? = null
) {
    val cacheRoot: File
    val fileNameGenerator: FileNameGenerator
    val diskUsage: DiskUsage
    val sourceInfoProvider: SourceInfoProvider
    val headerInjector: HeaderInjector
    val httpClient: HttpClient
    val threadCount: Int
    val socketMaxConnectCount: Int
    val errorListener: ErrorListener?
    val maxRedirectCount: Int
    val requestProcessorFactory: RequestProcessorFactory

    init {
        this.httpClient = httpClient ?: DefaultHttpClient()
        this.cacheRoot = cacheRoot ?: obtainCacheRoot()
        this.fileNameGenerator = fileNameGenerator ?: DefaultFileNameGenerator()
        this.diskUsage = diskUsage ?: UnlimitedDiskUsage()
        this.sourceInfoProvider =
            sourceInfoProvider ?: DatabaseSourceInfoProvider(ContextUtil.getApp())
        this.headerInjector = headerInjector ?: DefaultHeadersInjector()
        this.requestProcessorFactory = requestProcessorFactory ?: DefaultRequestProcessorFactory()
        this.errorListener = errorListener


        if (threadCount != null && threadCount > 3) {
            this.threadCount = threadCount
        } else {
            this.threadCount = 8
        }
        if (socketMaxConnectCount != null && socketMaxConnectCount > 3) {
            this.socketMaxConnectCount = socketMaxConnectCount
        } else {
            this.socketMaxConnectCount = 8
        }
        if (maxRedirectCount != null && maxRedirectCount > 0 && maxRedirectCount < 20) {
            this.maxRedirectCount = maxRedirectCount
        } else {
            this.maxRedirectCount = 5
        }
    }

    private fun obtainCacheRoot(): File {
        val context = ContextUtil.getApp()
        var file = context.externalCacheDir
        if (file != null && file.exists()) {
            return file
        }
        if (file != null) {
            try {
                if (file.mkdirs()) {
                    return file
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        file = context.cacheDir
        if (file == null) {
            throw NullPointerException("Create cache root Dir Fail")
        }
        file.mkdirs()
        return file
    }

    fun generateCacheFile(url: String): File {
        return File(cacheRoot, fileNameGenerator.generate(url))
    }

    fun generateHeader(url: String): Map<String, String>? {
        return headerInjector.addHeaders(url)
    }

    fun notifyError(error: ProxyError) {
        errorListener?.onError(error)
    }

    companion object {
        private const val DEFAULT_MAX_SIZE = (512 * 1024 * 1024).toLong()
        const val PROXY_URL_ORIGIN_PATH = "originPath"



    }

}
