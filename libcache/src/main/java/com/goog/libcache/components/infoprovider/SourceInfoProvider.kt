package com.goog.libcache.components.infoprovider

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.model.SourceInfo

interface SourceInfoProvider {

    fun getInfo(url: Uri,env: ProxyContext): SourceInfo

    fun saveInfo(url: Uri, sourceInfo: SourceInfo)

    fun deleteInfo(url: Uri)

    fun release()

}
