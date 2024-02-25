package com.goog.libcache

import android.content.Context
import com.goog.libcache.components.CacheStrategy
import com.goog.libcache.components.TaskPool
import com.goog.libcache.handler.RequestHandlerFactory
import com.goog.libcache.components.httpclient.HttpClient
import com.goog.libcache.components.infoprovider.SourceInfoProvider
import com.goog.libcache.listeners.ErrorListener
import com.goog.libcache.model.ProxyError
import kotlin.properties.Delegates

//代理配置环境相关
class ProxyEnv(
    val context: Context,
    val maxReadErrorCount: Int,
    val socketMaxConnectCount: Int,
    val preCacheSize: Long,
    val cacheStrategy: CacheStrategy,
    val taskPool: TaskPool,
    val httpClient: HttpClient,
    val sourceInfoProvider: SourceInfoProvider,
    val handlerFactoryList: List<RequestHandlerFactory>,
    val errorListener: ErrorListener?
) {

    //记录当前的本地端口
    var port by Delegates.notNull<Int>()

    fun notifyError(error: ProxyError) {
        error.printStackTrace()
        errorListener?.onError(error)
    }

    fun shutdown() {}

}
