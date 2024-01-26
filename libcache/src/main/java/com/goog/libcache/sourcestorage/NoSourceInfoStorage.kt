package com.goog.libcache.sourcestorage

import com.goog.libcache.model.SourceInfo

class NoSourceInfoStorage : SourceInfoStorage {
    override fun get(url: String?): SourceInfo? {
        return null
    }

    override fun put(url: String?, sourceInfo: SourceInfo?) {}
    override fun release() {}
}
