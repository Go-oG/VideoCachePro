package com.goog.libdash

import com.goog.libdash.manifest.Attribute
import com.goog.libdash.manifest.DashNode
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileWriter
import java.io.StringWriter
import java.lang.IllegalStateException

object DashParser {
    private var xmlParserFactory: XmlPullParserFactory = try {
        XmlPullParserFactory.newInstance()
    } catch (e: XmlPullParserException) {
        throw RuntimeException("Couldn't create XmlPullParserFactory instance", e)
    }

    fun convert(port: Int, baseUrl: String, content: String): String {
        val root = convertToDashNode(content)
        val representationList = findAllRepresentation(root)
        if (representationList.isEmpty()) {
            throw NullPointerException("Not found representation Node")
        }
        for (node in representationList) {
            val baseUrlNode = node.getChildByTag("BaseURL")
            val url = baseUrlNode?.value
            if (url.isNullOrBlank() || url.startsWith("http")) {
                continue
            }
            val urlList = findParentUrlList(node)
            baseUrlNode.value = mergeUrl(baseUrl, urlList, url)
        }

        val writer = FileWriter(File("/Users/wzp/Desktop/testdash.xml"))
        val serializer = xmlParserFactory.newSerializer()
        serializer.setOutput(writer)
        root.fill(serializer)
        serializer.flush()
        writer.flush()
        return writer.toString()
    }


    private fun mergeUrl(baseUrl: String, urlList: List<String>, subUrl: String): String {
        val tmpList = urlList.toMutableList()
        val first = tmpList.firstOrNull()
        val domainUrl =
            if (first == null || !first.startsWith("http")) {
                baseUrl
            } else {
                tmpList.removeFirst()
                first
            }
        val pathList = mutableListOf<String>()
        for (item in tmpList) {
            pathList.addAll(item.split("/"))
        }
        pathList.addAll(subUrl.split("/"))

        val resultList = mutableListOf<String>()
        for (item in pathList) {
            if (item.startsWith("../")) {
                if (resultList.isEmpty()) {
                    throw IllegalStateException("无法解析相关结果")
                }
                resultList.removeLast()
                continue
            }
            if (item.startsWith("/")) {
                continue
            }
            resultList.add(item)
        }
        val builder = StringBuilder(domainUrl)
        for (item in resultList) {
            val e1 = builder.endsWith("/")
            val e2 = item.startsWith("/")
            if (e1 && e2) {
                builder.append(item.substring(1))
            } else if (!e1 && !e2) {
                builder.append("/").append(item)
            } else {
                builder.append(item)
            }
        }
        return builder.toString()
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