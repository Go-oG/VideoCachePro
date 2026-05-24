package com.goog.libdash.manifest

import org.xmlpull.v1.XmlSerializer

class DashNode {
    var name: String = ""
    var nameSpace: String? = null
    var value: String? = null

    val attributes = mutableListOf<Attribute>()
    var parent: DashNode? = null
    var children: MutableList<DashNode> = mutableListOf()

    fun getChildByTag(tag: String, ignoreCase: Boolean = true): DashNode? {
        for (item in children) {
            if (item.name.equals(tag, ignoreCase = ignoreCase)) {
                return item
            }
        }
        return null
    }

    fun getAttribute(name: String): Attribute? {
        for (item in attributes) {
            if (item.name.equals(name, ignoreCase = true)) {
                return item
            }
        }
        return null
    }


    fun removeBaseUrlChild() {
        val iterator = children.iterator()
        while (iterator.hasNext()) {
            val next = iterator.next()
            if (next.name.equals("BaseURL", ignoreCase = true)) {
                iterator.remove()
            }
        }
    }

    override fun toString(): String {
        val builder = StringBuilder()
        builder.append("<$name")
        for (attr in attributes) {
            builder.append(" ${attr.name}=\"${attr.value}\"")
        }
        if (children.isEmpty() && value.isNullOrBlank()) {
            builder.append("/>")
            return builder.toString()
        }
        builder.append(">")
        if (!value.isNullOrBlank()) {
            builder.append(value)
        }
        for (item in children) {
            builder.append("\n$item")
        }
        builder.append("</$name>")
        return builder.toString()
    }

    fun fill(serializer: XmlSerializer) {
        serializer.startTag(nameSpace, name)
        for (item in attributes) {
            serializer.attribute(item.nameSpace, item.name, item.value)
        }

        if (!value.isNullOrBlank()) {
            serializer.text(value)
        }

        for (item in children) {
            item.fill(serializer)
        }

        serializer.endTag(nameSpace, name)

    }

}