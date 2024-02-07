package com.goog.libcache.utils

import android.util.Log

object LogUtil {
    private var mEnable = true
    const val TAG = "ProxyCachePro"

    fun setEnable(enable: Boolean) {
        mEnable = enable
    }

    fun d(msg: String, tag: String) {
        if (mEnable) {
            Log.d(TAG, "$tag\n$msg")
        }
    }

    fun i(msg: String, tag: String ) {
        if (mEnable) {
            Log.i(TAG, "$tag\n$msg")
        }
    }

    fun w(msg: String, tag: String ) {
        if (mEnable) {
            Log.w(TAG, "$tag\n$msg")
        }
    }

    fun e(msg: String, tag: String) {
        if (mEnable) {
            Log.e(TAG, "$tag\n$msg")
        }
    }

    fun e(msg: String, error: Throwable?, tag: String ) {
        error?.printStackTrace()
        if (mEnable) {
            Log.e(TAG, "$tag\n$msg")
        }
    }

}