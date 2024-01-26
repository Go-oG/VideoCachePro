package com.goog.libcache.sourcestorage

import com.goog.libcache.model.SourceInfo

interface SourceInfoStorage {

    fun getInfo(url: String): SourceInfo?

    fun putInfo(url: String, sourceInfo: SourceInfo)

    fun deleteInfo(url: String)

    fun release()
}
