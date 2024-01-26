package com.goog.libcache.utils

import android.util.Log

object LogUtil {
    private var mEnable = true
    const val TAG = "ProxyCachePro"

    fun setEnable(enable: Boolean) {
        mEnable = enable
    }

    fun d(msg: String, tag: String = TAG) {
        if (mEnable) {
            Log.d(tag, msg)
        }
    }

    fun i(msg: String, tag: String = TAG) {
        if (mEnable) {
            Log.i(tag, msg)
        }
    }

    fun w(msg: String, tag: String = TAG) {
        if (mEnable) {
            Log.w(tag, msg)
        }
    }

    fun e(msg: String, tag: String = TAG) {
        if (mEnable) {
            Log.e(tag, msg)
        }
    }

    fun e(msg: String, error: Throwable?, tag: String = TAG) {
        error?.printStackTrace()
        if (mEnable) {
            Log.e(tag, msg)
        }
    }

}