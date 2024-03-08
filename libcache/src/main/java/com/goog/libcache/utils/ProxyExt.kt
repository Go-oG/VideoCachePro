package com.goog.libcache.utils

import com.google.common.collect.BoundType
import com.google.common.collect.Range
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException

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

fun String.md5(): String {
    return try {
        val messageDigest = MessageDigest.getInstance("MD5")
        val digestBytes = messageDigest.digest(this.toByteArray())
        bytesToHexString(digestBytes)
    } catch (e: NoSuchAlgorithmException) {
        throw IllegalStateException(e)
    }
}

private fun bytesToHexString(bytes: ByteArray): String {
    val sb = StringBuffer()
    for (b in bytes) {
        sb.append(String.format("%02x", b))
    }
    return sb.toString()
}


