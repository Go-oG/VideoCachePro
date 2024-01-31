package com.goog.libcache

import com.goog.libcache.processor.request.RequestHandlerFactory
import com.goog.libcache.diskusage.DiskUsage
import com.goog.libcache.file.FileNameGenerator
import com.goog.libcache.http.client.HttpClient
import com.goog.libcache.http.header.HeaderInjector
import com.goog.libcache.infoprovider.SourceInfoProvider
import com.goog.libcache.listeners.ErrorListener
import com.goog.libcache.model.ProxyError
import java.io.File

class Config(
    val maxReadErrorCount:Int,
    val threadCount: Int,
    val socketMaxConnectCount: Int,
    val maxRedirectCount: Int,
    val cacheRoot: File,
    val fileNameGenerator: FileNameGenerator,
    val diskUsage: DiskUsage,
    val sourceInfoProvider: SourceInfoProvider,
    val headerInjector: HeaderInjector,
    val httpClient: HttpClient,
    val requestHandlerFactoryList: List<RequestHandlerFactory>,
    val errorListener: ErrorListener?) {

    fun generateCacheFile(url: String): File {
        return File(cacheRoot, fileNameGenerator.generate(url))
    }

    fun generateHeader(url: String): Map<String, String>? {
        return headerInjector.addHeaders(url)
    }

    fun notifyError(error: ProxyError) {
        errorListener?.onError(error)
    }

}
