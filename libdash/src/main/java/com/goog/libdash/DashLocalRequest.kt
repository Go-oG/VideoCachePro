package com.goog.libdash

import android.net.Uri
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.components.request.RequestType
import com.goog.libcache.components.sockets.Socket2
import com.google.common.collect.Range

class DashLocalRequest(socket: Socket2,
    uri: Uri,
    method: String,
    range: Range<Long>,
    contentType: String,
    headers: Map<String, String>) : HttpLocalRequest(socket,
        uri,
        RequestType.DASH,
        method, range,
        contentType,
        headers)