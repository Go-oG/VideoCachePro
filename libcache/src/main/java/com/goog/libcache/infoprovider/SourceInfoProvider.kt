package com.goog.libcache.infoprovider

import com.goog.libcache.model.SourceInfo

interface SourceInfoProvider {

    fun getInfo(url: String): SourceInfo?

    fun putInfo(url: String, sourceInfo: SourceInfo)

    fun deleteInfo(url: String)

    fun release()

}
