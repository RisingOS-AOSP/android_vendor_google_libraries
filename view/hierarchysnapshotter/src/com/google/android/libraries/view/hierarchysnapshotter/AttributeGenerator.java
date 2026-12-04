/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import android.view.View;

public interface AttributeGenerator {
    void generateAttributesFromView(XmlAttributeAdder xmlAttributeAdder, View view);
}
