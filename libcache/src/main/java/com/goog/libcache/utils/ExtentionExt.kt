package com.goog.libcache.utils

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


