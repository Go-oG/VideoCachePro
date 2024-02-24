package com.goog.libcache.components.logger

import android.util.Log

object ProxyLogger {
    var enable = true
    private val TAG = "ProxyCachePro"

    fun d(msg: String) {
        if (enable) {
            Log.d(TAG, msg)
        }
    }

    fun i(msg: String) {
        if (enable) {
            Log.i(TAG, msg)
        }
    }

    fun w(msg: String) {
        if (enable) {
            Log.w(TAG, msg)
        }
    }

    fun e(msg: String) {
        if (enable) {
            Log.e(TAG, msg)
        }
    }

    fun e(msg: String, error: Throwable?) {
        error?.printStackTrace()
        if (enable) {
            Log.e(TAG, msg)
        }
    }


}