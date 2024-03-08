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

object DashParser {
    private var xmlParserFactory: XmlPullParserFactory = try {
        XmlPullParserFactory.newInstance()
    } catch (e: XmlPullParserException) {
        throw RuntimeException("Couldn't create XmlPullParserFactory instance", e)
    }

    fun convert(port: Int, rawUri: Uri, content: String): String {
        val root = convertToDashNode(content)
        val rawPreUrl = findPre(rawUri)

        val representationList = findAllRepresentation(root)
        if (representationList.isEmpty()) {
            throw NullPointerException("Not found representation Node")
        }

        ///处理representation节点的数据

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

        ///对于Dash清单 由于文件格式的多样性我们无法通过直接写死URL来实现代理
        ///因此我们采取变通方法
        // 对位于representation之上的父节点移除所有的BaseURL
        ///同时将原始域名地址编码后作为参数追加到URL后面
        //=============
        ///移除父节点的BaseURL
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

        for (item in representationList) {
            for (child in item.children) {
                if (child.isBaseUrlNode()) {
                    val url = child.value
                    if (url.isNullOrBlank()) {
                        continue
                    }
                    //TODO 暂时先不处理
                    continue
                }
                if (!child.isSegmentTemplateNode()) {
                    continue
                }
                //segmentTemplate 节点
                val initNode = child.getAttribute("initialization")
                val initUrl = initNode?.value
                if (initNode != null && !initUrl.isNullOrBlank()) {
                    initNode.value = adjustUrl(initUrl)
                }
                val mediaNode = child.getAttribute("media")
                val mediaUrl = mediaNode?.value
                if (mediaNode != null && !mediaUrl.isNullOrBlank()) {
                    mediaNode.value = adjustUrl(mediaUrl)
                }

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

    private fun mergeUrl(rawPreUrl: String, preUrlList: List<String>, url: String): String {
        val first = preUrlList.firstOrNull()
        val uriBuilder: Uri.Builder
        if (first != null && first.startsWith("http")) {
            uriBuilder = Uri.parse(first).buildUpon()
            for (i in 1 until preUrlList.size) {
                uriBuilder.appendEncodedPath(preUrlList[i])
            }
        } else {
            uriBuilder = Uri.parse(rawPreUrl).buildUpon()
            for (item in preUrlList) {
                uriBuilder.appendEncodedPath(item)
            }
        }
        uriBuilder.appendEncodedPath(url)

        return uriBuilder.build().toString()
    }


    private fun adjustUrl(url: String): String {
        PLogger.i("rawURL:$url")
        val proxyUrl= HttpUriParser().obtainProxyUrl(Uri.parse(url),4040)
        val uri = Uri.parse(proxyUrl.toString())
        val scheme = uri.scheme
        val authority = uri.authority
        val ss="$scheme://$authority"
        return proxyUrl.toString().substring(ss.length)
    }

    private fun findParentUrlList(representationNode: DashNode): List<String> {
        val urlList = mutableListOf<String>()
        var parent = representationNode.parent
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
        var nextList = mutableListOf(root)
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