/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter

import android.util.Xml
import com.google.android.libraries.view.hierarchysnapshotter.HierarchySnapshotterExtension.Attribute
import com.google.android.libraries.view.hierarchysnapshotter.HierarchySnapshotterExtension.Node
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.BitSet
import org.xmlpull.v1.XmlSerializer

object HierarchyXmlSerializer {
    private class SerializerScope(
        val attributeDictionary: AttributeDictionary,
        val serializer: XmlSerializer = Xml.newSerializer(),
        val compressor: XmlAttributeCompressor = XmlAttributeCompressor(),
    )

    fun serialize(
        root: Node,
        hierarchyAttributes: Map<String, String>,
        outputStream: OutputStream,
    ) {
        with(SerializerScope(AttributeDictionary.create(root))) {
            serializer.setOutput(outputStream, StandardCharsets.UTF_8.name())
            serializer.startDocument("UTF-8", true)
            serializer.startTag("", "hierarchy")
            XmlAttributeAdderImpl()
                .apply {
                    addAttribute("hsvVersion", "2")
                    for ((name, value) in hierarchyAttributes) {
                        addAttribute(name, value)
                    }
                }
                .serialize(serializer, null)
            serialize(root)
            addElementDictionary()
            compressor.addAttributeNameMap(serializer)
            serializer.endTag("", "hierarchy")
            serializer.endDocument()
        }
    }

    private fun SerializerScope.serialize(node: Node) {
        serializer.startTag("", "node")
        // Attributes that aren't shared and have no children are written inline on the element;
        // everything else becomes a child element or a dictionary reference.
        val inlineAttributes = XmlAttributeAdderImpl()
        val inlined = BitSet()
        val attributes = node.attributes
        attributes.forEachIndexed { index, attribute ->
            if (
                attributeDictionary.indices[attribute] == null &&
                    attribute.attributes.isEmpty() &&
                    !attribute.name.isNullOrBlank() &&
                    attribute.value != null &&
                    !inlineAttributes.containsAttribute(attribute.name)
            ) {
                inlined.set(index)
                inlineAttributes.addAttribute(attribute.name, attribute.value)
            }
        }
        inlineAttributes.serialize(serializer, compressor)
        addChildAttributes(attributes.filterIndexed { index, _ -> !inlined.get(index) })
        for (child in node.nodes) {
            serialize(child)
        }
        serializer.endTag("", "node")
    }

    private fun SerializerScope.serialize(attribute: Attribute) {
        serializer.startTag("", "a")
        val xmlAttributes = XmlAttributeAdderImpl()
        if (!attribute.name.isNullOrBlank()) {
            xmlAttributes.addAttribute("name", compressor.compress(attribute.name))
        }
        if (attribute.value != null) {
            xmlAttributes.addAttribute("value", attribute.value)
        }
        if (attribute.initiallyCollapsed) {
            xmlAttributes.addAttribute("collapsed", "true")
        }
        xmlAttributes.serialize(serializer, compressor)
        addChildAttributes(attribute.attributes)
        serializer.endTag("", "a")
    }

    private fun SerializerScope.addChildAttributes(attributes: List<Attribute>) {
        var afterReference = false
        for (attribute in attributes) {
            val index = attributeDictionary.indices[attribute]
            if (index != null) {
                if (afterReference) {
                    serializer.text(" ")
                }
                serializer.text(XmlIdEncoder.encodeIdToXmlText(index))
                afterReference = true
            } else {
                serialize(attribute)
                afterReference = false
            }
        }
    }

    private fun SerializerScope.addElementDictionary() {
        serializer.startTag("", "elementDictionary")
        for (attribute in attributeDictionary.entries) {
            serialize(attribute)
        }
        serializer.endTag("", "elementDictionary")
    }
}

/** Attributes that occur more than once in a hierarchy, most frequent first. */
private class AttributeDictionary
private constructor(val entries: List<Attribute>, val indices: Map<Attribute, Int>) {
    companion object {
        fun create(root: Node): AttributeDictionary {
            val counts = mutableMapOf<Attribute, Array<Int>>()

            fun walkAttribute(attribute: Attribute) {
                if (attribute.fromXmlAttributeAdder) {
                    return
                }
                counts.getOrPut(attribute) { arrayOf(0) }[0]++
                for (child in attribute.attributes) {
                    walkAttribute(child)
                }
            }

            fun walkNode(node: Node) {
                for (attribute in node.attributes) {
                    walkAttribute(attribute)
                }
                for (child in node.nodes) {
                    walkNode(child)
                }
            }

            walkNode(root)

            val entries = mutableListOf<Attribute>()
            val indices = mutableMapOf<Attribute, Int>()
            counts
                .asSequence()
                .filter { it.value[0] > 1 }
                .sortedByDescending { it.value[0] }
                .forEachIndexed { index, (attribute, _) ->
                    entries.add(attribute)
                    indices[attribute] = index
                }
            return AttributeDictionary(entries, indices)
        }
    }
}
