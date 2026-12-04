/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import org.xmlpull.v1.XmlSerializer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class XmlAttributeCompressor {
    private final Map<String, String> compressedNameMap = new HashMap<>();
    private final ArrayList<String> attributeNames = new ArrayList<>();

    public String compress(String name) {
        String compressedName = compressedNameMap.get(name);
        if (compressedName != null) {
            return compressedName;
        }
        compressedName = XmlIdEncoder.encodeIdToXmlAttributeName(compressedNameMap.size());
        compressedNameMap.put(name, compressedName);
        attributeNames.add(name);
        return compressedName;
    }

    public void addAttributeNameMap(XmlSerializer serializer) throws IOException {
        serializer.startTag("", "attributeNameMap");
        for (String name : attributeNames) {
            serializer.attribute("", compressedNameMap.get(name), name);
        }
        serializer.endTag("", "attributeNameMap");
    }
}
