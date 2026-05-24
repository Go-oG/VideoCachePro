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
        val root = convertToDashNode(content) ?: return ""
        PLogger.i("[DashParser] parseTree: root=${root.name}, childrenCount=${root.children.size}")
        for (child in root.children) {
            PLogger.i("[DashParser]   child: ${child.name}, children=${child.children.size}")
        }
        val rawPreUrl = findPre(rawUri)

        val representationList = findNodesByTag(root, "Representation")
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
        val templateList = findNodesByTag(root, "SegmentTemplate")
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
        serializer.startDocument("UTF-8", null)
        root.fill(serializer)
        serializer.endDocument()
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

        val tmpUri = if (url.startsWith("../")) {
            Uri.parse("http://127.0.0.1:8080/${url.removePrefix("../")}")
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

    private fun findNodesByTag(root: DashNode, tagName: String): MutableList<DashNode> {
        val list = mutableListOf<DashNode>()
        var currentLevel = mutableListOf(root)
        var nextLevel = mutableListOf<DashNode>()
        while (currentLevel.isNotEmpty()) {
            for (item in currentLevel) {
                for (child in item.children) {
                    if (child.name.equals(tagName, ignoreCase = true)) {
                        list.add(child)
                    } else {
                        nextLevel.add(child)
                    }
                }
            }
            currentLevel = nextLevel
            nextLevel = mutableListOf()
        }
        return list
    }

    private fun convertToDashNode(content: String): DashNode? {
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
            root
        }
    }

}