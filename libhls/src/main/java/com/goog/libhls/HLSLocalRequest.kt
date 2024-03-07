package com.goog.libhls

import android.net.Uri
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.components.request.RequestType
import com.goog.libcache.components.sockets.Socket2
import com.goog.libcache.model.CloseRange

class HLSLocalRequest(
    socket: Socket2,
    uri: Uri,
    method: String,
    range: CloseRange,
    headers: Map<String, String>
) : HttpLocalRequest(socket, uri, RequestType.HLS,false, method, range,  headers)