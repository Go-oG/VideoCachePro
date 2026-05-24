package com.goog.libhls

import android.net.Uri
import com.goog.libcache.PLogger
import com.goog.libcache.uriparser.HttpUriParser
import java.lang.IllegalArgumentException
import java.lang.NullPointerException
import java.lang.StringBuilder
import androidx.core.net.toUri

class HLSConvert(private val rawUri: Uri, val lineSpec: String = "\r\n") {
    private val tag = "HLSConvert"

    private var uriPre: String
    private var rawParameterMap: Map<String, String?>

    init {
        val scheme = rawUri.scheme
        if (scheme.isNullOrBlank()) {
            throw NullPointerException()
        }
        if (!scheme.startsWith("http")) {
            throw IllegalArgumentException()
        }

        val paths = rawUri.pathSegments
        val tmpUri = Uri.Builder()
            .scheme(scheme)
            .encodedAuthority(rawUri.encodedAuthority)
        for (i in 0 until paths.size - 1) {
            val p = paths[i]
            tmpUri.appendPath(p)
        }
        uriPre = tmpUri.build().toString()

        val map = mutableMapOf<String, String?>()
        for (q in rawUri.queryParameterNames) {
            map[q] = rawUri.getQueryParameter(q)
        }
        rawParameterMap = map
    }

    /**
     * 将给定的HLS清单数据转换成具有代理地址的数据
     */
    fun convert(localPort: Int, rawLines: List<String>): String {
        if (rawLines.isEmpty()) {
            return ""
        }
        val first = rawLines.first()
        if (!first.startsWith("#EXTM3U")) {
            PLogger.i("$tag convert() current file is not hls manifest ")
            return ""
        }

        val builder = StringBuilder()
        var preHasTag = false
        for (item in rawLines) {
            val trimmed = item.trim()

            // 处理需要下一行URL的标签
            if (trimmed.startsWith("#EXT-X-STREAM-INF") || trimmed.startsWith("#EXTINF")) {
                if (preHasTag) {
                    PLogger.e("$tag current hls manifest error $rawUri")
                    return ""
                }
                preHasTag = true
                builder.append("$item$lineSpec")
                continue
            }

            // 上一行的标签需要URL重写
            if (preHasTag) {
                preHasTag = false
                builder.append(adjustUrl(localPort, trimmed)).append(lineSpec)
                continue
            }

            // 处理属性中包含URI的标签
            if (trimmed.startsWith("#EXT-X-KEY")) {
                builder.append(rewriteAttributeUri(trimmed, "URI", localPort)).append(lineSpec)
                continue
            }
            if (trimmed.startsWith("#EXT-X-MAP")) {
                builder.append(rewriteAttributeUri(trimmed, "URI", localPort)).append(lineSpec)
                continue
            }
            if (trimmed.startsWith("#EXT-X-MEDIA")) {
                builder.append(rewriteAttributeUri(trimmed, "URI", localPort)).append(lineSpec)
                continue
            }
            if (trimmed.startsWith("#EXT-X-I-FRAME-STREAM-INF")) {
                builder.append(rewriteAttributeUri(trimmed, "URI", localPort)).append(lineSpec)
                continue
            }
            if (trimmed.startsWith("#EXT-X-SESSION-KEY")) {
                builder.append(rewriteAttributeUri(trimmed, "URI", localPort)).append(lineSpec)
                continue
            }

            // 其他标签和注释原样保留
            builder.append(item).append(lineSpec)
        }
        return builder.toString()
    }

    /**
     * 重写标签属性中的URI为代理地址
     * 支持格式: URI="https://example.com/key" 或 URI=https://example.com/key
     */
    private fun rewriteAttributeUri(line: String, attrName: String, localPort: Int): String {
        val quotedKey = "$attrName=\""
        val unquotedKey = "$attrName="

        val quotedIndex = line.indexOf(quotedKey)
        val unquotedIndex = line.indexOf(unquotedKey)

        if (quotedIndex >= 0) {
            val valueStart = quotedIndex + quotedKey.length
            val valueEnd = line.indexOf("\"", valueStart)
            if (valueEnd < 0) {
                PLogger.w("$tag cannot parse quoted URI from: $line")
                return line
            }
            val rawUriStr = line.substring(valueStart, valueEnd)
            val newUri = adjustUrl(localPort, rawUriStr)
            return line.substring(0, valueStart) + newUri + line.substring(valueEnd)
        }

        if (unquotedIndex >= 0) {
            val valueStart = unquotedIndex + unquotedKey.length
            val commaIndex = line.indexOf(",", valueStart)
            val valueEnd = if (commaIndex >= 0) commaIndex else line.length
            val rawUriStr = line.substring(valueStart, valueEnd).trim()
            if (rawUriStr.isEmpty()) {
                return line
            }
            val newUri = adjustUrl(localPort, rawUriStr)
            return line.substring(0, valueStart) + newUri + line.substring(valueEnd)
        }

        return line
    }

    private fun adjustUrl(localPort: Int, itemUrl: String): String {
        var url = itemUrl
        if (!url.startsWith("http")) {
            val tmpUri = uriPre.toUri().buildUpon()
            tmpUri.appendEncodedPath(url)
            for (q in rawParameterMap) {
                tmpUri.appendQueryParameter(q.key, q.value)
            }
            url = tmpUri.build().toString()
        }
        return HttpUriParser.DEFAULT.obtainProxyUrl(url.toUri(), localPort).toString()
    }
}
