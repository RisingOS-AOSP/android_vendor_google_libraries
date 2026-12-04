/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import static com.google.common.base.Preconditions.checkArgument;

import android.util.Log;

import org.xmlpull.v1.XmlSerializer;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class XmlAttributeAdderImpl implements XmlAttributeAdder {
    private static final String TAG = XmlAttributeAdderImpl.class.getSimpleName();

    private final Map<String, String> attributes = new HashMap<>();

    @Override
    public void addAttribute(CharSequence name, CharSequence value) {
        safeAddAttribute(
                transposeInvalidXMLNameChars(name),
                value != null ? transposeInvalidXMLValueChars(value) : "");
    }

    @Override
    public void addBooleanAttribute(CharSequence name, boolean value) {
        safeAddAttribute(transposeInvalidXMLNameChars(name), Boolean.toString(value));
    }

    @Override
    public void addIntegerAttribute(CharSequence name, int value) {
        safeAddAttribute(transposeInvalidXMLNameChars(name), Integer.toString(value));
    }

    @Override
    public void addFloatAttribute(CharSequence name, float value) {
        safeAddAttribute(transposeInvalidXMLNameChars(name), Float.toString(value));
    }

    public boolean containsAttribute(String name) {
        return attributes.containsKey(name);
    }

    public void serialize(XmlSerializer serializer, XmlAttributeCompressor compressor)
            throws IOException {
        for (String name : attributes.keySet()) {
            serializer.attribute(
                    "",
                    compressor != null ? compressor.compress(name) : name,
                    attributes.get(name));
        }
    }

    private void safeAddAttribute(String name, String value) {
        String trimmedName = name.trim();
        checkArgument(!trimmedName.isEmpty(), "Cannot have an XML attribute with no name.");
        if (attributes.containsKey(trimmedName)) {
            Log.w(TAG, "Attribute has already been added for node: " + trimmedName);
            return;
        }
        attributes.put(trimmedName, value);
    }

    private static String transposeInvalidXMLValueChars(CharSequence value) {
        String string = value.toString();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < string.length(); ) {
            int codePoint = string.codePointAt(i);
            // XML 1.1 restricted and discouraged characters.
            if ((codePoint >= 0x1 && codePoint <= 0x8)
                    || (codePoint >= 0xB && codePoint <= 0xC)
                    || (codePoint >= 0xE && codePoint <= 0x1F)
                    || (codePoint >= 0x7F && codePoint <= 0x84)
                    || (codePoint >= 0x86 && codePoint <= 0x9F)
                    || (codePoint >= 0xFDD0 && codePoint <= 0xFDDF)
                    || (codePoint >= 0x1FFFE && codePoint <= 0x1FFFF)
                    || (codePoint >= 0x2FFFE && codePoint <= 0x2FFFF)
                    || (codePoint >= 0x3FFFE && codePoint <= 0x3FFFF)
                    || (codePoint >= 0x4FFFE && codePoint <= 0x4FFFF)
                    || (codePoint >= 0x5FFFE && codePoint <= 0x5FFFF)
                    || (codePoint >= 0x6FFFE && codePoint <= 0x6FFFF)
                    || (codePoint >= 0x7FFFE && codePoint <= 0x7FFFF)
                    || (codePoint >= 0x8FFFE && codePoint <= 0x8FFFF)
                    || (codePoint >= 0x9FFFE && codePoint <= 0x9FFFF)
                    || (codePoint >= 0xAFFFE && codePoint <= 0xAFFFF)
                    || (codePoint >= 0xBFFFE && codePoint <= 0xBFFFF)
                    || (codePoint >= 0xCFFFE && codePoint <= 0xCFFFF)
                    || (codePoint >= 0xDFFFE && codePoint <= 0xDFFFF)
                    || (codePoint >= 0xEFFFE && codePoint <= 0xEFFFF)
                    || (codePoint >= 0xFFFFE && codePoint <= 0xFFFFF)
                    || (codePoint >= 0x10FFFE && codePoint <= 0x10FFFF)) {
                sb.append("-");
            } else {
                sb.appendCodePoint(codePoint);
            }
            i += Character.charCount(codePoint);
        }
        return sb.toString();
    }

    private static boolean isNameLeadingCharacterCategory(byte category) {
        return category == Character.LOWERCASE_LETTER
                || category == Character.UPPERCASE_LETTER
                || category == Character.TITLECASE_LETTER
                || category == Character.OTHER_LETTER
                || category == Character.LETTER_NUMBER;
    }

    private static boolean isNonLoadingNameCharacterCategory(byte category) {
        return category == Character.NON_SPACING_MARK
                || category == Character.ENCLOSING_MARK
                || category == Character.COMBINING_SPACING_MARK
                || category == Character.MODIFIER_LETTER
                || category == Character.DECIMAL_DIGIT_NUMBER;
    }

    private static boolean isNameLeadingCodePoint(int codePoint) {
        return codePoint == '_';
    }

    private static boolean isNameCodePoint(int codePoint) {
        return codePoint == '-' || codePoint == '.';
    }

    private static boolean isValidLeadingNameCodePoint(int codePoint) {
        return isNameLeadingCodePoint(codePoint)
                || isNameLeadingCharacterCategory((byte) Character.getType(codePoint));
    }

    private static boolean isValidNameCodePoint(int codePoint) {
        if (isNameCodePoint(codePoint)) {
            return true;
        }
        byte category = (byte) Character.getType(codePoint);
        return isNameLeadingCharacterCategory(category)
                || isNonLoadingNameCharacterCategory(category);
    }

    private static String transposeInvalidXMLNameChars(CharSequence name) {
        String string = name.toString();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < string.length(); ) {
            int codePoint = string.codePointAt(i);
            if (i == 0) {
                if (isValidLeadingNameCodePoint(codePoint)) {
                    sb.appendCodePoint(codePoint);
                } else {
                    sb.append('_');
                    if (isValidNameCodePoint(codePoint)) {
                        sb.appendCodePoint(codePoint);
                    }
                }
            } else if (isValidNameCodePoint(codePoint)) {
                sb.appendCodePoint(codePoint);
            } else {
                sb.append('_');
            }
            i += Character.charCount(codePoint);
        }
        return sb.toString();
    }
}
