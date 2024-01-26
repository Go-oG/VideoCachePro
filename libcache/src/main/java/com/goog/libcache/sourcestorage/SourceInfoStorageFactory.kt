package com.goog.libcache.sourcestorage

import android.content.Context

object SourceInfoStorageFactory {
    fun newSourceInfoStorage(context: Context?): SourceInfoStorage {
        return DatabaseSourceInfoStorage(context)
    }

    fun newEmptySourceInfoStorage(): SourceInfoStorage {
        return NoSourceInfoStorage()
    }
}
