package com.goog.libcache.handler

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import androidx.annotation.CallSuper
import com.goog.libcache.ProxyContext
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.components.request.LocalRequest
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

abstract class RequestHandler<R : LocalRequest>(val uri: Uri, val context: ProxyContext) {
    protected val tag: String = this::class.java.simpleName

    private val listenerList = CopyOnWriteArrayList<CacheListener>()

    protected val uiCacheListener: CacheListener

    init {
        uiCacheListener = UiListenerHandler(uri, listenerList)
    }

    fun process(request: LocalRequest): Boolean {
        return processRequest(request as R)
    }

    protected abstract fun processRequest(request: R): Boolean

    ///当前处理着是否为一次性处理着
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

        override fun onCacheUpdate(cacheFile: File, uri: Uri, percentsAvailable: Int) {
            val message = obtainMessage()
            message.arg1 = percentsAvailable
            message.obj = cacheFile
            sendMessage(message)
        }

        override fun handleMessage(msg: Message) {
            for (cacheListener in listeners) {
                cacheListener.onCacheUpdate(msg.obj as File, uri, msg.arg1)
            }
        }
    }

}
