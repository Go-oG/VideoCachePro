package com.goog.libdash

import android.net.Uri
import com.goog.libcache.PLogger
import com.goog.libcache.uriparser.HttpUriParser
import com.goog.libdash.manifest.Attribute
import com.goog.libdash.manifest.DashNode
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.StringWriter
import java.lang.IllegalArgumentException

object DashParser {
    private var xmlParserFactory: XmlPullParserFactory = try {
        XmlPullParserFactory.newInstance()
    } catch (e: XmlPullParserException) {
        throw RuntimeException("Couldn't create XmlPullParserFactory instance", e)
    }

    private val uriParser = HttpUriParser.DEFAULT

    fun convert(port: Int, rawUri: Uri, content: String): String {
        val root = convertToDashNode(content)
        val rawPreUrl = findPre(rawUri)

        val representationList = findAllRepresentation(root)
        ///将所有representation节点下的所有BaseUrl节点值都先替换为绝对地址
        for (node in representationList) {
            val baseUrlNode = node.getChildByTag("BaseURL")
            val url = baseUrlNode?.value
            if (url.isNullOrBlank() || url.startsWith("http")) {
                continue
            }
            val urlPreList = findParentUrlList(node)
            baseUrlNode.value = mergeUrl(rawPreUrl, urlPreList, url)
        }
        ///将所有SegmentTemplate节点都先替换为绝对地址
        val templateList = findAllSegmentTemplate(root)
        for (node in templateList) {
            val preList = findParentUrlList(node)
            val initNode = node.getAttribute("initialization")
            val initUrl = initNode?.value
            if (initNode != null && !initUrl.isNullOrBlank()) {
                initNode.value = mergeUrl(rawPreUrl, preList, initUrl)
            }

            val mediaNode = node.getAttribute("media")
            val mediaUrl = mediaNode?.value
            if (mediaNode != null && !mediaUrl.isNullOrBlank()) {
                mediaNode.value = mergeUrl(rawPreUrl, preList, mediaUrl)
            }
        }

        //=============
        ///移除所有的BaseURL节点
        val removeSet = mutableSetOf<DashNode>()
        for (item in representationList) {
            var parent = item.parent
            if (!removeSet.contains(parent)) {
                while (parent != null) {
                    parent.removeBaseUrlChild()
                    removeSet.add(parent)
                    parent = parent.parent
                }
            }
        }

        ///转换节点URL到代理地址
        for (node in representationList) {
            val baseUrlNode = node.getChildByTag("BaseURL")
            val url = baseUrlNode?.value
            if (url.isNullOrBlank() || !url.startsWith("http")) {
                continue
            }
            baseUrlNode.value = convertToProxyUrl(url, port)
        }

        for (node in templateList) {
            val initNode = node.getAttribute("initialization")
            val initUrl = initNode?.value?:""
            if (initNode != null && initUrl.startsWith("http")) {
                initNode.value = convertToProxyUrl(initUrl, port)
            }

            val mediaNode = node.getAttribute("media")
            val mediaUrl = mediaNode?.value?:""
            if (mediaNode != null && mediaUrl.startsWith("http")) {
                mediaNode.value = convertToProxyUrl(mediaUrl, port)
            }
        }


        val mpdNode = if (root.name.equals("MPD", ignoreCase = true)) {
            root
        } else {
            root.children.first()
        }
        val proxyBaseURLNode = DashNode()
        proxyBaseURLNode.value = "http://127.0.0.1:$port/"
        proxyBaseURLNode.name = "BaseURL"
        proxyBaseURLNode.parent = mpdNode
        mpdNode.children.add(0, proxyBaseURLNode)

        val writer = StringWriter()
        val serializer = xmlParserFactory.newSerializer()
        serializer.setOutput(writer)
        root.fill(serializer)
        serializer.flush()
        writer.flush()
        return writer.toString()
    }

    private fun findPre(rawUri: Uri): String {
        val tmp = Uri.Builder()
            .scheme(rawUri.scheme)
            .encodedAuthority(rawUri.encodedAuthority)

        val paths = rawUri.pathSegments
        for (i in 0 until paths.size - 1) {
            tmp.appendEncodedPath(paths[i])
        }
        return tmp.build().toString()
    }

    /**
     * 合并所有的路径支持按相对路径合并
     */
    private fun mergeUrl(rawPreUrl: String, preUrlList: List<String>, url: String): String {
        if (url.startsWith("http")) {
            return url
        }

        val parameterMap = mutableMapOf<String, String?>()

        val tmpUri = if (url.startsWith("..")) {
            Uri.parse("http://127.0.0.1:8080/${url.substring(2)}")
        } else {
            if (url.startsWith("/")) {
                Uri.parse("http://127.0.0.1:8080$url")
            } else {
                Uri.parse("http://127.0.0.1:8080/$url")
            }
        }
        for (key in tmpUri.queryParameterNames) {
            parameterMap[key] = tmpUri.getQueryParameter(key)
        }

        val pathList = mutableListOf<String>()
        val scheme: String?
        val authority: String?
        val first = preUrlList.firstOrNull()
        if (first != null && first.startsWith("http")) {
            val tmp = Uri.parse(first)
            scheme = tmp.scheme
            authority = tmp.encodedAuthority
            val paths = tmp.pathSegments
            if (paths != null) {
                pathList.addAll(paths)
            }

            for ((i, item) in preUrlList.withIndex()) {
                if (i != 0) {
                    pathList.addAll(item.split("/"))
                }
            }
        } else {
            val tmp = Uri.parse(rawPreUrl)
            scheme = tmp.scheme
            authority = tmp.encodedAuthority
            val paths = tmp.pathSegments
            if (paths != null) {
                pathList.addAll(paths)
            }
            for (item in preUrlList) {
                pathList.addAll(item.split("/"))
            }
        }

        pathList.addAll(url.split("/"))

        val relList = mutableListOf<String>()

        for (item in pathList) {
            if (item.isBlank()) {
                continue
            }
            if (item == "..") {
                relList.removeLast()
                continue
            }
            relList.add(item)
        }
        val builder = Uri.Builder()
        builder.scheme(scheme)
            .encodedAuthority(authority)

        for (item in relList) {
            builder.appendEncodedPath(item)
        }
        for (item in parameterMap) {
            builder.appendQueryParameter(item.key, item.value)
        }
        return builder.build().toString()
    }


    private fun convertToProxyUrl(url: String, port: Int): String {
        if (!url.startsWith("http")) {
            throw IllegalArgumentException()
        }
        val result = uriParser.obtainProxyUrl(Uri.parse(url), port)
        return result.toString()
    }

    private fun findParentUrlList(node: DashNode): List<String> {
        val urlList = mutableListOf<String>()
        var parent = node.parent
        while (parent != null) {
            val urlNode = parent.getChildByTag("BaseURL")
            parent = parent.parent
            val url = urlNode?.value
            if (url.isNullOrBlank()) {
                continue
            }
            urlList.add(url)
            if (url.startsWith("http")) {
                break
            }
        }
        return urlList.reversed()
    }

    private fun findAllRepresentation(root: DashNode): MutableList<DashNode> {
        val list = mutableListOf<DashNode>()
        var tmpList = mutableListOf(root)
        var nextList = mutableListOf<DashNode>()
        while (tmpList.isNotEmpty()) {
            for (item in tmpList) {
                for (item2 in item.children) {
                    if (item2.name.equals("Representation", ignoreCase = true)) {
                        list.add(item2)
                    } else {
                        nextList.add(item2)
                    }
                }
            }
            tmpList = nextList
            nextList = mutableListOf()
        }
        return list
    }

    private fun findAllSegmentTemplate(root: DashNode): MutableList<DashNode> {
        val list = mutableListOf<DashNode>()
        var tmpList = mutableListOf(root)

        var nextList = mutableListOf<DashNode>()

        while (tmpList.isNotEmpty()) {
            for (item in tmpList) {
                for (item2 in item.children) {
                    if (item2.name.equals("SegmentTemplate", ignoreCase = true)) {
                        list.add(item2)
                    } else {
                        nextList.add(item2)
                    }
                }
            }
            tmpList = nextList
            nextList = mutableListOf()
        }

        return list
    }

    private fun convertToDashNode(content: String): DashNode {
        val xpp = xmlParserFactory.newPullParser()
        val ins = ByteArrayInputStream(content.toByteArray())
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
                    if (root == null) {
                        root = node
                    }
                    node.parent = parent
                    node.name = xpp.name
                    node.nameSpace = xpp.namespace
                    val c = xpp.attributeCount
                    for (i in 0 until c) {
                        val name = xpp.getAttributeName(i)
                        val value = xpp.getAttributeValue(i)
                        val ns = xpp.getAttributeNamespace(i)
                        node.attributes.add(Attribute(ns, name, value))
                    }
                }

                XmlPullParser.TEXT -> {
                    val node: String? = xpp.text
                    val last = parentList.lastOrNull()
                    if (last != null && last.value == null) {
                        last.value = node
                    }
                }

                XmlPullParser.END_TAG -> {
                    parentList.removeLastOrNull()
                }
            }
            xpp.next()
            eventType = xpp.eventType
        }
        return root!!
    }

    private fun isStartTag(xpp: XmlPullParser): Boolean {
        return xpp.eventType == XmlPullParser.START_TAG
    }

    private fun isEndTag(xpp: XmlPullParser): Boolean {
        return xpp.eventType == XmlPullParser.END_TAG
    }

    private fun isEndMPDTag(xpp: XmlPullParser): Boolean {
        return xpp.eventType == XmlPullParser.END_TAG && xpp.name.equals("MPD", ignoreCase = true)
    }


}