package com.goog.libhls

import android.net.Uri
import com.goog.libcache.PLogger
import com.goog.libcache.uriparser.HttpUriParser
import java.lang.IllegalArgumentException
import java.lang.NullPointerException
import java.lang.StringBuilder

class HLSConvert(private val rawUri: Uri, val lineSpec: String = "\r\n") {
    private val tag = "HLSConvert"

    private var uriPre: String

    private  var rawParameterMap: Map<String, String?>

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
            if (item.startsWith("##EXT-X-STREAM-INF") || item.startsWith("#EXTINF")) {
                if (preHasTag) {
                    PLogger.e("$tag current hls manifest error $rawUri")
                    return ""
                }
                preHasTag = true
                builder.append("$item$lineSpec")
                continue
            }
            if (preHasTag) {
                preHasTag = false
                builder.append(adjustUrl(localPort, item)).append(lineSpec)
            } else {
                builder.append(item).append(lineSpec)
            }
        }
        return builder.toString()
    }

    private fun adjustUrl(localPort: Int, itemUrl: String): String {
        var url = itemUrl
        if (!url.startsWith("http")) {
            val tmpUri = Uri.parse(uriPre).buildUpon()
            tmpUri.appendEncodedPath(url)
            for (q in rawParameterMap) {
                tmpUri.appendQueryParameter(q.key, q.value)
            }
            url = tmpUri.build().toString()
        }
        return HttpUriParser.DEFAULT.obtainProxyUrl(Uri.parse(url), localPort).toString()
    }

}