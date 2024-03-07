package com.goog.libcache.handler.http

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.handler.RequestHandlerFactory
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.components.sockets.Socket2
import com.goog.libcache.model.CloseRange
import com.goog.libcache.utils.toType
import com.google.common.collect.Range
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.lang.IllegalArgumentException
import java.lang.IllegalStateException
import java.net.Socket
import java.util.regex.Pattern

open class HttpRequestHandlerFactory : RequestHandlerFactory {
    protected val tag = this::class.java.simpleName
    private val rangePattern = Pattern.compile("bytes=(\\d+)-(\\d*)")

    protected val uriParser = HttpUriParser()

    override fun obtainProxyUrl(originUri: Uri, port: Int): Uri? {
        val scheme = originUri.scheme
        if (scheme.isNullOrBlank()) {
            return null
        }
        if ("http".equals(scheme, ignoreCase = true) || "https".equals(scheme, ignoreCase = true)) {
            return uriParser.obtainProxyUrl(originUri, port)
        }
        return null
    }

    override fun parseSocketRequest(socket: Socket,lines:List<String>,body:ByteArray): LocalRequest? {
        if(lines.isEmpty()){return null}
        val first=lines.first()
        if(!isHttpRequest(first)){
            return null
        }

        val headStr = lines.first()
        val method = parseRequestMethod(headStr)
        if (!(method == "GET" || method == "HEAD")) {
            throw IllegalStateException("Illegal Request")
        }
        val uri = uriParser.parseProxyUrl(parseRequestUrlPath(headStr))

        val headers = parseRequestHeader(lines)
        val rangeHeader = (headers["Range"] ?: headers["range"]) ?: ""
        val range = parseRange(rangeHeader)
        return HttpLocalRequest(Socket2(socket), uri, uri.toType(), false, method, range, headers)
    }

    override fun createRequestHandler(context: ProxyContext, request: LocalRequest): RequestHandler? {
        if (request !is HttpLocalRequest) {
            return null
        }
        if (request.isHead()) {
            return HeadRequestHandler(request.uri, context)
        }
        return HttpRequestHandler(request.uri, context)
    }

    protected open fun isHttpRequest(string: String): Boolean {
        val index = string.lastIndexOf(" ")
        if (index == -1) {
            return false
        }
        val subStr = string.substring(index).trim()
        return "HTTP/1.1".equals(subStr, ignoreCase = true) || "HTTP/1.0".equals(subStr, ignoreCase = true)
    }

    protected open fun parseRequestMethod(s: String): String {
        if (s.startsWith("get", ignoreCase = true)) {
            return "GET"
        }
        if (s.startsWith("head", ignoreCase = true)) {
            return "HEAD"
        }
        return ""
    }

    protected open fun parseRequestUrlPath(headLine: String): String {
        val firstIndex = headLine.indexOf(" ")
        val index = headLine.lastIndexOf(" ")
        if (firstIndex < 0 || index < 0 || index <= firstIndex) {
            throw IllegalArgumentException("Illegal request head: $headLine")
        }
        return headLine.substring(firstIndex + 1, index).trim()
    }

    protected open fun parseRequestHeader(lines: List<String>): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        if (lines.size <= 1) {
            return headers
        }
        for (i in 1 until lines.size) {
            val item = lines[i]
            val index = item.indexOf(":")
            if (index <= 0) {
                continue
            }
            val name = item.substring(0, index).trim()
            val value = item.substring(index + 1).trim()
            headers[name] = value
        }
        return headers
    }

    protected open fun parseRange(s: String): CloseRange {
        val matcher = rangePattern.matcher(s)
        if (matcher.find()) {
            val startValue = matcher.group(1)!!
            val endValue = matcher.group(2)
            val start = startValue.trim().toLong()
            var end = -1L
            if (!endValue.isNullOrBlank()) {
                end = try {
                    endValue.trim().toLong()
                } catch (e: Exception) {
                    e.printStackTrace()
                    -1L
                }
            }
            return CloseRange(start, end)
        }

        return CloseRange(0, -1)
    }


}