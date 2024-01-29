package com.goog.libcache.infoprovider

import com.goog.libcache.utils.ContextUtil

object SourceInfoStorageFactory {
    fun newSourceInfoStorage(): SourceInfoProvider {
        return DatabaseSourceInfoProvider(ContextUtil.getApp())
    }

    fun newEmptySourceInfoStorage(): SourceInfoProvider {
        return NoSourceInfoProvider()
    }
}
