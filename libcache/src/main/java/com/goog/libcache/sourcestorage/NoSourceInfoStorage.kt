package com.goog.libcache.sourcestorage

import com.goog.libcache.model.SourceInfo

class NoSourceInfoStorage : SourceInfoStorage {
    override fun getInfo(url: String): SourceInfo? {
        return null
    }

    override fun putInfo(url: String, sourceInfo: SourceInfo) {}
    override fun deleteInfo(url: String) {

    }

    override fun release() {}
}
