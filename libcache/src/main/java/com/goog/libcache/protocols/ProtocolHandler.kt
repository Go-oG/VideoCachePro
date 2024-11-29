package com.goog.libcache.protocols

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import androidx.annotation.CallSuper
import com.goog.libcache.ProxyContext
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.net.LocalRequest
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

abstract class ProtocolHandler(val uri: Uri, val context: ProxyContext) {
    protected val tag: String = this::class.java.simpleName

    private val listenerList = CopyOnWriteArrayList<CacheListener>()

    protected val uiCacheListener: CacheListener

    init {
        uiCacheListener = UiListenerHandler(uri, listenerList)
    }

    fun processRequest(request: LocalRequest): Boolean {
        val result = onProcessRequest(request)
        if (result) {
            onProcessRequestFinish(request)
        }
        return result
    }

    abstract fun onProcessRequest(request: LocalRequest): Boolean

    protected open fun onProcessRequestFinish(request: LocalRequest) {
        request.dispose()
    }


    ///当前处理对象是否为一次性对象(即不用缓存该对象)
    abstract fun isOnceProcessor(): Boolean

    abstract fun getClientsCount(): Int

    open fun addListener(listener: CacheListener) {
        listenerList.remove(listener)
        listenerList.add(listener)
    }

    open fun removeListener(listener: CacheListener) {
        listenerList.remove(listener)
    }

    open fun clearListener() {
        listenerList.clear()
    }

    @CallSuper
    open fun shutdown() {
        listenerList.clear()
    }

    private class UiListenerHandler(private val uri: Uri, listeners: List<CacheListener>) :
        Handler(Looper.getMainLooper()), CacheListener {
        private val listeners: List<CacheListener>

        init {
            this.listeners = listeners
        }

        override fun onCacheUpdate(cacheFile: File, uri: Uri, percent: Float) {
            val message = obtainMessage()
            message.arg1 = (percent * 10000).toInt()
            message.obj = cacheFile
            sendMessage(message)
        }

        override fun handleMessage(msg: Message) {
            for (cacheListener in listeners) {
                cacheListener.onCacheUpdate(msg.obj as File, uri, msg.arg1 / 10000f)
            }
        }
    }

}
