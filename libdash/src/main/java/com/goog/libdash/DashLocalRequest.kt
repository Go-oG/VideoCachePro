package com.goog.libdash

import android.net.Uri
import com.goog.libcache.net.HttpLocalRequest
import com.goog.libcache.net.sockets.Socket2
import com.goog.libcache.model.CloseRange

class DashLocalRequest(
    socket: Socket2,
    uri: Uri,
    method: String,
    range: CloseRange,
    headers: Map<String, String>) : HttpLocalRequest(
    socket,
    uri, false, method, range, headers)