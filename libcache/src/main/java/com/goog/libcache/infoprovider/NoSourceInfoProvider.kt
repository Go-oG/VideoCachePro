package com.goog.libcache.infoprovider

import com.goog.libcache.model.SourceInfo

class NoSourceInfoProvider : SourceInfoProvider {
    override fun getInfo(url: String): SourceInfo? {
        return null
    }

    override fun putInfo(url: String, sourceInfo: SourceInfo) {}
    override fun deleteInfo(url: String) {

    }

    override fun release() {}
}
