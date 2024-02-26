package com.goog.libcache.components.infoprovider

import com.goog.libcache.ProxyContext
import com.goog.libcache.model.SourceInfo

interface SourceInfoProvider {

    fun getInfo(url: String,env: ProxyContext): SourceInfo

    fun saveInfo(url: String, sourceInfo: SourceInfo)

    fun deleteInfo(url: String)

    fun release()

}
