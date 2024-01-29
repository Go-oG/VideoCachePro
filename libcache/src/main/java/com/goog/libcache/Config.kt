package com.goog.libcache

import com.goog.libcache.processor.RequestProcessorFactory
import com.goog.libcache.diskusage.DiskUsage
import com.goog.libcache.file.FileNameGenerator
import com.goog.libcache.http.client.HttpClient
import com.goog.libcache.http.header.HeaderInjector
import com.goog.libcache.infoprovider.SourceInfoProvider
import com.goog.libcache.listeners.ErrorListener
import com.goog.libcache.model.ProxyError
import java.io.File

class Config(
    val cacheRoot: File,
    val fileNameGenerator: FileNameGenerator,
    val diskUsage: DiskUsage,
    val sourceInfoProvider: SourceInfoProvider,
    val headerInjector: HeaderInjector,
    val httpClient: HttpClient,
    val threadCount: Int,
    val socketMaxConnectCount: Int,
    val errorListener: ErrorListener?,
    val maxRedirectCount: Int,
    val requestProcessorFactory: RequestProcessorFactory) {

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
