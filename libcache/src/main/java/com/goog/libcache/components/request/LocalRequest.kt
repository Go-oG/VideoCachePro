package com.goog.libcache.components.request

import android.net.Uri
import com.goog.libcache.components.sockets.Socket2


abstract class LocalRequest(val socket: Socket2, val uri: Uri, val type: RequestType, val preLoad:Boolean)