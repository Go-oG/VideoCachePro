package com.goog.libcache.components.source

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.model.Response
import com.goog.libcache.model.SourceInfo
import com.google.common.collect.Range
import java.lang.IllegalArgumentException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Future

///代表一个可供下载的http资源片段
open class DefaultSource(uri: Uri, env: ProxyContext) : Source(uri, env) {
    protected var stopFlag = false

    protected var sourceInfo: SourceInfo = env.sourceInfoProvider.getInfo(uri, env)

    private val segmentSet = Collections.newSetFromMap(ConcurrentHashMap<SourceSegment, Boolean>())

    override fun open(start: Long, end: Long): SourceSegment {
        val segment = SourceSegment(uri, context.httpClient, start, end)
        segmentSet.add(segment)
        segment.open()
        return segment
    }

    override fun close() {
        stopFlag = true
        for(item in segmentSet){
            item.close()
        }
        segmentSet.clear()
    }

    override fun getInfo(): SourceInfo = sourceInfo

    override fun toString(): String {
        return "{sourceInfo='$sourceInfo}"
    }

}