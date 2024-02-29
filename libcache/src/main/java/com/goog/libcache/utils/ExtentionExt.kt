package com.goog.libcache.utils

import android.net.Uri
import com.goog.libcache.components.request.RequestType
import com.google.common.collect.BoundType
import com.google.common.collect.Range

const val KB = 1024L
const val MB = 1024 * 1024L
const val GB = 1024 * 1024 * 1024L

fun Range<Long>.lowerClose(): Long {
    val value = lowerEndpoint()
    if (lowerBoundType() == BoundType.CLOSED) {
        return value
    }
    return value + 1
}

fun Range<Long>.upperClose(): Long {
    val value = upperEndpoint()
    if (upperBoundType() == BoundType.CLOSED) {
        return value
    }
    return value - 1
}

fun Range<Long>.isClosed(): Boolean {
    return lowerBoundType() == BoundType.CLOSED && upperBoundType() == BoundType.CLOSED
}

fun Uri.toType(): RequestType {
    val path = lastPathSegment
    if (path.isNullOrBlank()) {
        return RequestType.UNKNOWN
    }

    val scheme = scheme?.lowercase()
    if (scheme.isNullOrBlank()) {
        return RequestType.UNKNOWN
    }
    if (scheme == "rtsp") {
        return RequestType.RTSP
    }
    if (scheme == "rtmp") {
        return RequestType.RTMP
    }
    val index = path.lastIndexOf(".")
    if (index == -1 || index == path.length - 1) {
        return RequestType.UNKNOWN
    }
    val end = path.substring(index + 1).lowercase()
    if (end == "m3u8") {
        return RequestType.HLS
    }
    if (end == "mpd") {
        return RequestType.DASH
    }

    if (scheme == "http" || scheme == "https") {
        return RequestType.NORMAL
    }
    return RequestType.UNKNOWN
}


