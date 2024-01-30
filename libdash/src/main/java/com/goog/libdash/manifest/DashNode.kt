package com.goog.libdash.manifest

import org.xmlpull.v1.XmlSerializer
import java.lang.IllegalStateException
import java.util.UUID

class DashNode {
    val id = UUID.randomUUID().toString().replace("-", "")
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

    override fun equals(other: Any?): Boolean {
        return other is DashNode && other.id == id
    }

    override fun hashCode(): Int {
        return id.hashCode()
    }

    override fun toString(): String {
        val builder = StringBuilder()
        builder.append("<$name>")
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