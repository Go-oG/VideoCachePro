package com.goog.libcache.utils

import android.text.TextUtils
import android.webkit.MimeTypeMap
import com.goog.libcache.utils.CheckUtil.checkArgument
import java.io.Closeable
import java.io.IOException
import java.io.UnsupportedEncodingException
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.util.Arrays

object ProxyCacheUtils {
    const val DEFAULT_BUFFER_SIZE = 8 * 1024

    const val MAX_ARRAY_PREVIEW = 16

    fun getSupportMime(url: String?): String? {
        val mimes = MimeTypeMap.getSingleton()
        val extension = MimeTypeMap.getFileExtensionFromUrl(url)
        return if (TextUtils.isEmpty(extension)) null else mimes.getMimeTypeFromExtension(extension)
    }

    fun assertBuffer(buffer: ByteArray?, offset: Long, length: Int) {
        checkNotNull(buffer) { "Buffer must be not null!" }
        checkArgument(offset >= 0, "Data offset must be positive!")
        checkArgument(length >= 0 && length <= buffer.size, "Length must be in range [0..buffer.length]")
    }

    fun preview(data: ByteArray, length: Int): String {
        val previewLength = MAX_ARRAY_PREVIEW.coerceAtMost(length.coerceAtLeast(0))
        val dataRange = data.copyOfRange(0, previewLength)
        var preview = dataRange.contentToString()
        if (previewLength < length) {
            preview = preview.substring(0, preview.length - 1) + ", ...]"
        }
        return preview
    }

    fun encode(url: String?): String {
        return try {
            URLEncoder.encode(url, "utf-8")
        } catch (e: UnsupportedEncodingException) {
            throw RuntimeException("Error encoding url", e)
        }
    }

    fun decode(url: String?): String {
        return try {
            URLDecoder.decode(url, "utf-8")
        } catch (e: UnsupportedEncodingException) {
            throw RuntimeException("Error decoding url", e)
        }
    }

    fun close(closeable: Closeable?) {
        if (closeable != null) {
            try {
                closeable.close()
            } catch (e: IOException) {
                LogUtil.e("Error closing resource", e)
            }
        }
    }

    @JvmStatic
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
