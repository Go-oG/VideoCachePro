package com.goog.libcache.handler.http

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.handler.HeadRequestHandler
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.handler.RequestHandlerFactory
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.components.request.RequestType
import com.goog.libcache.components.sockets.Socket2
import com.goog.libcache.utils.toType
import com.google.common.collect.Range
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.lang.IllegalArgumentException
import java.lang.IllegalStateException
import java.net.Socket
import java.util.regex.Pattern

open class HttpRequestHandlerFactory : RequestHandlerFactory {
    private val rangePattern = Pattern.compile("bytes=(\\d+)-(\\d*)")

    protected val uriParser = HttpUriParser()

    override fun obtainProxyUrl(originUri: Uri, port: Int): Uri? {
        val type = originUri.toType()
        if (type == RequestType.NORMAL || type == RequestType.UNKNOWN) {
            return uriParser.obtainProxyUrl(originUri, port)
        }
        return null
    }

    override fun parseSocketRequest(socket: Socket, inputStream: ByteArrayInputStream): LocalRequest? {
        val lines = mutableListOf<String>()
        val render = BufferedReader(InputStreamReader(inputStream))
        var line: String?
        while (true) {
            line = render.readLine()
            if (line != null) {
                if (line.isNotBlank()) {
                    lines.add(line)
                }
                continue
            }
            break

        }

        val headStr = lines.first()
        val method = getRequestMethod(headStr)
        if (!(method == "GET" || method == "HEAD")) {
            throw IllegalStateException("Illegal Request")
        }
        //TODO 这里有问题
        val uri = Uri.parse(getRequestUrl(headStr))

        val headers = getRequestHeader(lines.subList(0, lines.size))
        val contentType = (headers["Content-Type"] ?: headers["content-type"]) ?: ""
        val rangeHeader = (headers["Range"] ?: headers["range"]) ?: ""
        val range = parseRange(rangeHeader)
        return HttpLocalRequest(Socket2(socket), uri, uri.toType(), method, range, contentType, headers)
    }

    override fun createRequestHandler(context: ProxyContext, request: LocalRequest): RequestHandler<*>? {
        if (request !is HttpLocalRequest) {
            throw IllegalStateException()
        }
        if (request.isHead()) {
            return HeadRequestHandler(request.uri, context)
        }
        return HttpRequestHandler<HttpLocalRequest>(request.uri, context)
    }

    private fun getRequestMethod(s: String): String {
        if (s.startsWith("get", ignoreCase = true)) {
            return "GET"
        }
        if (s.startsWith("head", ignoreCase = true)) {
            return "HEAD"
        }
        return ""
    }

    private fun getRequestUrl(s: String): String {
        val firstIndex = s.indexOf(" ")
        val index = s.lastIndexOf(" ")
        if (firstIndex < 0 || index < 0 || index <= firstIndex) {
            throw IllegalArgumentException("Illegal request head: $s")
        }

        return s.substring(firstIndex + 1, index).trim()
    }

    private fun getRequestHeader(lines: List<String>): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        for (item in lines) {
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

    private fun parseRange(s: String): Range<Long> {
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
            return Range.closed(start, end)
        }

        return Range.closed(0, -1)
    }


}