package com.goog.libcache.infoprovider

import android.content.Context

object SourceInfoStorageFactory {
    fun newSourceInfoStorage(context: Context?): SourceInfoProvider {
        return DatabaseSourceInfoProvider(context)
    }

    fun newEmptySourceInfoStorage(): SourceInfoProvider {
        return NoSourceInfoProvider()
    }
}
