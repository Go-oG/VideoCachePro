package com.goog.libcache.core.processor.request

import android.os.Handler
import android.os.Looper
import android.os.Message
import androidx.annotation.CallSuper
import com.goog.libcache.Config
import com.goog.libcache.listeners.CacheListener
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

abstract class AbstractRequestProcessor(val url: String, val config: Config) : RequestProcessor {

    private val listenerList = CopyOnWriteArrayList<CacheListener>()
    protected val uiCacheListener: CacheListener

    init {
        uiCacheListener = UiListenerHandler(url, listenerList)
    }

    override fun addListener(listener: CacheListener) {
        listenerList.remove(listener)
        listenerList.add(listener)
    }

    override fun removeListener(listener: CacheListener) {
        listenerList.remove(listener)
    }

    override fun clearListener() {
        listenerList.clear()
    }

    @CallSuper
    override fun shutdown() {
        listenerList.clear()

    }

    private class UiListenerHandler(private val url: String, listeners: List<CacheListener>) :
        Handler(Looper.getMainLooper()), CacheListener {
        private val listeners: List<CacheListener>

        init {
            this.listeners = listeners
        }

        override fun onCacheUpdate(cacheFile: File, url: String, percentsAvailable: Int) {
            val message = obtainMessage()
            message.arg1 = percentsAvailable
            message.obj = cacheFile
            sendMessage(message)
        }

        override fun handleMessage(msg: Message) {
            for (cacheListener in listeners) {
                cacheListener.onCacheUpdate(msg.obj as File, url, msg.arg1)
            }
        }
    }

}
