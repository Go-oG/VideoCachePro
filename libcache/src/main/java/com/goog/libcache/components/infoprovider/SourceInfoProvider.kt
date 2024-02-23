package com.goog.libcache.components.infoprovider

import com.goog.libcache.components.ProxyEnv
import com.goog.libcache.model.SourceInfo

interface SourceInfoProvider {

    fun getInfo(url: String,env: ProxyEnv): SourceInfo

    fun putInfo(url: String, sourceInfo: SourceInfo)

    fun deleteInfo(url: String)

    fun release()

}
