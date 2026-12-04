/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter

/** Encodes non-negative IDs as short strings that are valid XML attribute names or text. */
object XmlIdEncoder {
    private val XML_ATTRIBUTE_NAME_LEADING_SYMBOL_TABLE = (('a'..'z') + ('A'..'Z')).toTypedArray()

    private val XML_ATTRIBUTE_NAME_SYMBOL_TABLE =
        (('a'..'z') + ('A'..'Z') + ('0'..'9')).toTypedArray()

    // Printable ASCII, minus the space separator and the characters XML text must escape.
    private val XML_TEXT_ID_SYMBOL_TABLE =
        (' '.code..'\u007F'.code)
            .filter { it != ' '.code && it != '&'.code && it != '<'.code && it != '\u007F'.code }
            .map { it.toChar() }
            .toTypedArray()

    @JvmStatic
    fun encodeIdToXmlAttributeName(id: Int): String =
        encodeId(id, XML_ATTRIBUTE_NAME_LEADING_SYMBOL_TABLE, XML_ATTRIBUTE_NAME_SYMBOL_TABLE)

    fun encodeIdToXmlText(id: Int): String =
        encodeId(id, XML_TEXT_ID_SYMBOL_TABLE, XML_TEXT_ID_SYMBOL_TABLE)

    private fun encodeId(
        id: Int,
        leadingSymbolTable: Array<Char>,
        symbolTable: Array<Char>,
    ): String {
        require(id >= 0)
        val sb = StringBuilder(3)
        var remaining = id
        while (remaining >= 0) {
            val table = if (sb.isEmpty()) leadingSymbolTable else symbolTable
            sb.append(table[remaining % table.size])
            remaining = remaining / table.size - 1
        }
        return sb.toString()
    }
}
