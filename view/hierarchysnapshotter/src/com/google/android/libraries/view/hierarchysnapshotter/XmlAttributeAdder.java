/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

public interface XmlAttributeAdder {
    void addAttribute(CharSequence name, CharSequence value);

    void addBooleanAttribute(CharSequence name, boolean value);

    void addFloatAttribute(CharSequence name, float value);

    void addIntegerAttribute(CharSequence name, int value);
}
