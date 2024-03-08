package com.goog.libcache.net.client

import android.net.Uri

interface HeaderInjector {

    fun injector(uri: Uri):Map<String,String>?
}