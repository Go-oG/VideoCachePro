package com.goog.libm3u8

import android.net.Uri
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.components.request.RequestType
import com.goog.libcache.components.sockets.Socket2
import com.goog.libcache.model.CloseRange
import com.google.common.collect.Range

class M3U8LocalRequest(
    socket: Socket2,
    uri: Uri,
    method: String,
    range: CloseRange,
    contentType: String,
    headers: Map<String, String>
) : HttpLocalRequest(socket, uri, RequestType.HLS, method, range, contentType, headers)