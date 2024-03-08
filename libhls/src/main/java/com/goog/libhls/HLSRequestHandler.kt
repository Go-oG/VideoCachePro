package com.goog.libhls

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.PLogger
import com.goog.libcache.handler.ManifestRequestHandler
import com.goog.libcache.net.LocalRequest
import com.goog.libcache.uriparser.HttpUriParser
import com.goog.libcache.utils.HttpUtil
import com.goog.libcache.utils.IOUtil
import com.google.common.io.Files

import java.io.File
import java.nio.charset.StandardCharsets

///只适用于处理HLS清单文件索引列表内容(不能处理TS片段)
class HLSRequestHandler(uri: Uri, env: ProxyContext, val cacheManifest: Boolean, val expiredInterval: Long) :
    ManifestRequestHandler(uri, env) {

    companion object {
        private const val HLS_MIME = "application/x-mpegURL"
    }

    private val uriParser = HttpUriParser()

    override fun processRequest(request: LocalRequest): Boolean {
        val result = processRequestInner(request)
        finishProcessRequest(request)
        return result
    }

    private fun processRequestInner(request: LocalRequest): Boolean {
        if (request !is HLSLocalRequest) {
            return false
        }
        val manifest = loadManifest(request.uri)
        if (manifest.isEmpty()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }

        val content = HLSConvert(request.uri).convert(context.port, manifest)
        if (content.isBlank()) {
            request.response(HttpUtil.build404Response().toByteArray(), true)
            return true
        }

        val length = content.toByteArray().size
        val he = HttpUtil.buildResponseHeader(0, length.toLong() - 1, length.toLong(), HLS_MIME)
        val resContent = "$he$content"
        request.response(resContent.toByteArray(), true)
        return true
    }

    private fun loadManifest(uri: Uri): List<String> {
        if (!cacheManifest) {
            return loadManifestFromUri(uri)
        }
        var info = HLSCacheHelper.query(uri)
        if (info != null) {
            val file = File(info.cachePath)
            if (file.exists() && file.isFile) {
                val lastTime = file.lastModified()
                if (expiredInterval <= 0 || (lastTime > 0 && (System.currentTimeMillis() - lastTime) <= expiredInterval)) {
                    val lines = Files.readLines(file, StandardCharsets.UTF_8)
                    if (lines.isNotEmpty()) {
                        val first = lines.first()
                        if (first.startsWith("#EXTM3U")) {
                            PLogger.i("$tag use cache manifest data")
                            return lines
                        }
                    }
                }
                file.delete()
            }
            HLSCacheHelper.delete(uri)
        }

        val rawManifest = loadManifestFromUri(uri)
        if (rawManifest.isEmpty()) {
            return rawManifest
        }

        val lastLine = rawManifest.last()
        if (lastLine.startsWith("#EXT-X-ENDLIST")) {
            val file = context.obtainCachedFile(uri)
            Files.write(IOUtil.linesToByteArray(rawManifest), file)
            info = HLSCacheInfo(uri, "", file.absolutePath, System.currentTimeMillis())
            HLSCacheHelper.insert(info)
        }
        return rawManifest
    }

    private fun loadManifestFromUri(uri: Uri): List<String> {
        val response = context.netClient.getRequest(uri, null, null)
        if (response.code >= 400) {
            return listOf()
        }
        return response.lines()
    }

}