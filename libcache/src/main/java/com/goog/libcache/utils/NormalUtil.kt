package com.goog.libcache.utils

import java.io.UnsupportedEncodingException
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException

object NormalUtil {
    private const val TAG = "NormalUtil"
    const val DEFAULT_BUFFER_SIZE = 8 * 1024


    fun encode(url: String): String {
        return try {
            URLEncoder.encode(url, "utf-8")
        } catch (e: UnsupportedEncodingException) {
            throw RuntimeException("Error encoding url", e)
        }
    }

    fun decode(url: String): String {
        return try {
            URLDecoder.decode(url, "utf-8")
        } catch (e: UnsupportedEncodingException) {
            throw RuntimeException("Error decoding url", e)
        }
    }

    fun computeMD5(string: String): String {
        return try {
            val messageDigest = MessageDigest.getInstance("MD5")
            val digestBytes = messageDigest.digest(string.toByteArray())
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

}
