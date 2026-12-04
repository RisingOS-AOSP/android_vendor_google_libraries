/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter

import android.graphics.Rect
import android.view.View

interface HierarchySnapshotterExtension {
    suspend fun onPrepareSnapshot() {}

    fun onStartSnapshot() {}

    fun onView(builder: Node.Builder, view: View, bounds: Rect)

    fun onFinishSnapshot(node: Node): Node = node

    fun resetCounters() {}

    // ??? Stock's Node.attributes, Attribute.attributes and Builder.addAttribute(Attribute) are
    // non-final: they implemented an interface R8 removed, whose name is unknown.
    data class Node(val nodes: List<Node>, val attributes: List<Attribute>) {
        class Builder : XmlAttributeAdder {
            private val nodes = mutableListOf<Node>()
            private val attributes = mutableListOf<Attribute>()

            fun addAttribute(attribute: Attribute): Builder {
                attributes.add(attribute)
                return this
            }

            fun addNode(node: Node): Builder {
                nodes.add(node)
                return this
            }

            override fun addAttribute(name: CharSequence, value: CharSequence?) {
                addAttribute(
                    Attribute(
                        name.toString(),
                        value?.toString() ?: "",
                        fromXmlAttributeAdder = true,
                    )
                )
            }

            override fun addBooleanAttribute(name: CharSequence, value: Boolean) {
                addAttribute(
                    Attribute(name.toString(), value.toString(), fromXmlAttributeAdder = true)
                )
            }

            override fun addIntegerAttribute(name: CharSequence, value: Int) {
                addAttribute(
                    Attribute(name.toString(), value.toString(), fromXmlAttributeAdder = true)
                )
            }

            override fun addFloatAttribute(name: CharSequence, value: Float) {
                addAttribute(
                    Attribute(name.toString(), value.toString(), fromXmlAttributeAdder = true)
                )
            }

            fun build(): Node = Node(nodes, attributes)
        }

        companion object {
            fun builder(): Builder = Builder()
        }
    }

    data class Attribute(
        val name: String?,
        val value: String?,
        val attributes: List<Attribute> = emptyList(),
        val initiallyCollapsed: Boolean = false,
        val fromXmlAttributeAdder: Boolean = false,
    ) {
        companion object
    }
}
