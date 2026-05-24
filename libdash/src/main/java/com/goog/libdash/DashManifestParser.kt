package com.goog.libdash

import android.net.Uri
import androidx.core.net.toUri
import com.goog.libdash.manifest.DashNode
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream

data class DashTemplateInfo(
    val representationId: String,
    val bandwidth: Long,
    val initializationUrl: String?,
    val mediaTemplate: String?,
    val startNumber: Long,
    val timescale: Long,
    val segmentUrls: List<String>
)

object DashManifestParser {
    private var xmlParserFactory: XmlPullParserFactory = try {
        XmlPullParserFactory.newInstance()
    } catch (e: XmlPullParserException) {
        throw RuntimeException("Couldn't create XmlPullParserFactory instance", e)
    }

    fun parseTemplates(mpdContent: String, mpdUri: Uri): List<DashTemplateInfo> {
        val root = parseXml(mpdContent) ?: return emptyList()
        val baseUrl = resolveMpdBaseUrl(root, mpdUri)
        val result = mutableListOf<DashTemplateInfo>()

        val periods = findChildren(root, "Period")
        for (period in periods) {
            val periodBase = resolveBaseUrl(period, baseUrl)
            val adaptationSets = findChildren(period, "AdaptationSet")

            for (adaptSet in adaptationSets) {
                val adaptBase = resolveBaseUrl(adaptSet, periodBase)
                val segmentTemplate = findChild(adaptSet, "SegmentTemplate")
                val segmentList = findChild(adaptSet, "SegmentList")

                val representations = findChildren(adaptSet, "Representation")
                if (representations.isEmpty()) {
                    // SegmentTemplate may have inline Representation info
                    val repId = adaptSet.getAttribute("id")?.value ?: "0"
                    val bw = adaptSet.getAttribute("bandwidth")?.value?.toLongOrNull() ?: 0L
                    val info = buildTemplateInfo(repId, bw, adaptBase,
                            segmentTemplate, segmentList, adaptSet)
                    if (info != null) result.add(info)
                } else {
                    for (rep in representations) {
                        val repId = rep.getAttribute("id")?.value ?: "0"
                        val bw = rep.getAttribute("bandwidth")?.value?.toLongOrNull() ?: 0L
                        val repBase = resolveBaseUrl(rep, adaptBase)
                        val repTemplate = findChild(rep, "SegmentTemplate") ?: segmentTemplate
                        val repSegList = findChild(rep, "SegmentList") ?: segmentList
                        val info = buildTemplateInfo(repId, bw, repBase,
                                repTemplate, repSegList, rep)
                        if (info != null) result.add(info)
                    }
                }
            }
        }
        return result
    }

    private fun buildTemplateInfo(
        repId: String,
        bandwidth: Long,
        baseUrl: String,
        segmentTemplate: DashNode?,
        segmentList: DashNode?,
        repNode: DashNode
    ): DashTemplateInfo? {
        if (segmentTemplate != null) {
            val initUrl = segmentTemplate.getAttribute("initialization")?.value
            val mediaTemplate = segmentTemplate.getAttribute("media")?.value
            val startNumber = segmentTemplate.getAttribute("startNumber")?.value?.toLongOrNull() ?: 1L
            val timescale = segmentTemplate.getAttribute("timescale")?.value?.toLongOrNull() ?: 1L

            val resolvedInit = if (!initUrl.isNullOrBlank()) resolveUrl(baseUrl, initUrl) else null
            val resolvedMedia = if (!mediaTemplate.isNullOrBlank()) resolveUrl(baseUrl, mediaTemplate) else null

            val segmentUrls = generateSegmentUrls(
                    resolvedMedia, resolvedInit, repId, bandwidth,
                    startNumber, timescale, segmentTemplate
            )

            return DashTemplateInfo(
                    representationId = repId,
                    bandwidth = bandwidth,
                    initializationUrl = resolvedInit,
                    mediaTemplate = resolvedMedia,
                    startNumber = startNumber,
                    timescale = timescale,
                    segmentUrls = segmentUrls
            )
        }

        if (segmentList != null) {
            val segUrls = mutableListOf<String>()
            val initNode = findChild(segmentList, "Initialization")
            val initSrc = initNode?.getAttribute("sourceURL")?.value
            val resolvedInit = if (!initSrc.isNullOrBlank()) resolveUrl(baseUrl, initSrc) else null
            if (resolvedInit != null) segUrls.add(resolvedInit)

            val segUrlNodes = findChildren(segmentList, "SegmentURL")
            for (seg in segUrlNodes) {
                val media = seg.getAttribute("media")?.value ?: continue
                segUrls.add(resolveUrl(baseUrl, media))
            }

            return DashTemplateInfo(
                    representationId = repId,
                    bandwidth = bandwidth,
                    initializationUrl = resolvedInit,
                    mediaTemplate = null,
                    startNumber = 1,
                    timescale = 1,
                    segmentUrls = segUrls
            )
        }

        return null
    }

    private fun generateSegmentUrls(
        mediaTemplate: String?,
        initUrl: String?,
        repId: String,
        bandwidth: Long,
        startNumber: Long,
        timescale: Long,
        segmentTemplate: DashNode
    ): List<String> {
        val urls = mutableListOf<String>()
        if (initUrl != null) urls.add(initUrl)

        if (mediaTemplate.isNullOrBlank()) return urls

        val timeline = findChild(segmentTemplate, "SegmentTimeline")
        val timelineSegments = if (timeline != null) {
            parseTimeline(timeline)
        } else {
            listOf(TimelineSegment(t = 0, d = 0, r = 0))
        }

        var number = startNumber
        for (ts in timelineSegments) {
            val count = ts.r + 1
            for (i in 0 until count) {
                val time = ts.t + i * ts.d
                val url = mediaTemplate
                    .replace("\$RepresentationID\$", repId)
                    .replace("\$Bandwidth\$", bandwidth.toString())
                    .replace("\$Number\$", number.toString())
                    .replace("\$Time\$", time.toString())
                urls.add(url)
                number++
            }
        }
        return urls
    }

    private fun parseTimeline(timelineNode: DashNode): List<TimelineSegment> {
        val result = mutableListOf<TimelineSegment>()
        for (sNode in findChildren(timelineNode, "S")) {
            val t = sNode.getAttribute("t")?.value?.toLongOrNull() ?: 0L
            val d = sNode.getAttribute("d")?.value?.toLongOrNull() ?: 0L
            val r = sNode.getAttribute("r")?.value?.toIntOrNull() ?: 0
            result.add(TimelineSegment(t, d, r))
        }
        return result
    }

    private fun resolveMpdBaseUrl(root: DashNode, mpdUri: Uri): String {
        val mpdBaseUrl = findChild(root, "BaseURL")
        val url = mpdBaseUrl?.value
        if (!url.isNullOrBlank() && url.startsWith("http")) {
            return url.trimEnd('/')
        }
        val paths = mpdUri.pathSegments
        val builder = Uri.Builder()
            .scheme(mpdUri.scheme)
            .encodedAuthority(mpdUri.encodedAuthority)
        for (i in 0 until paths.size - 1) {
            builder.appendEncodedPath(paths[i])
        }
        return builder.build().toString().trimEnd('/')
    }

    private fun resolveBaseUrl(node: DashNode, fallback: String): String {
        val base = findChild(node, "BaseURL")
        val url = base?.value
        if (!url.isNullOrBlank()) {
            return if (url.startsWith("http")) url.trimEnd('/')
            else resolveUrl(fallback, url)
        }
        return fallback
    }

    private fun resolveUrl(base: String, path: String): String {
        if (path.startsWith("http")) return path
        if (path.startsWith("/")) {
            val uri = base.toUri()
            return Uri.Builder()
                .scheme(uri.scheme)
                .encodedAuthority(uri.encodedAuthority)
                .appendEncodedPath(path.trimStart('/'))
                .build().toString()
        }
        return "$base/$path"
    }

    private fun parseXml(content: String): DashNode? {
        if (content.isBlank()) return null
        val xpp = xmlParserFactory.newPullParser()
        return ByteArrayInputStream(content.toByteArray()).use { ins ->
            xpp.setInput(ins, null)
            val parentList = mutableListOf<DashNode>()
            var root: DashNode? = null
            var eventType = xpp.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val parent = parentList.lastOrNull()
                        val node = DashNode()
                        parent?.children?.add(node)
                        parentList.add(node)
                        if (root == null) root = node
                        node.parent = parent
                        node.name = xpp.name
                        node.nameSpace = xpp.namespace
                        val c = xpp.attributeCount
                        for (i in 0 until c) {
                            node.attributes.add(
                                    com.goog.libdash.manifest.Attribute(
                                            xpp.getAttributeNamespace(i),
                                            xpp.getAttributeName(i),
                                            xpp.getAttributeValue(i)
                                    )
                            )
                        }
                    }
                    XmlPullParser.TEXT -> {
                        val text = xpp.text
                        val last = parentList.lastOrNull()
                        if (last != null && last.value == null) {
                            last.value = text
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        parentList.removeLastOrNull()
                    }
                }
                xpp.next()
                eventType = xpp.eventType
            }
            root
        }
    }

    private fun findChild(parent: DashNode, name: String): DashNode? {
        for (child in parent.children) {
            if (child.name.equals(name, ignoreCase = true)) return child
        }
        return null
    }

    private fun findChildren(parent: DashNode, name: String): List<DashNode> {
        val result = mutableListOf<DashNode>()
        for (child in parent.children) {
            if (child.name.equals(name, ignoreCase = true)) result.add(child)
        }
        return result
    }

    private data class TimelineSegment(val t: Long, val d: Long, val r: Int)
}
