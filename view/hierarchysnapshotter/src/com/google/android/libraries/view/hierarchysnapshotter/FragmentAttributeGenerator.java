/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import android.view.View;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

final class FragmentAttributeGenerator implements AttributeGenerator {
    @Override
    public void generateAttributesFromView(XmlAttributeAdder xmlAttributeAdder, View view) {
        Fragment fragment = findFragment(view);
        if (fragment == null || fragment.getView() != view) {
            return;
        }
        xmlAttributeAdder.addAttribute("fragment", fragment.getClass().getName());
        if (fragment.getTag() != null) {
            xmlAttributeAdder.addAttribute("fragment_tag", fragment.getTag());
        }
    }

    private static Fragment findFragment(View view) {
        try {
            return FragmentManager.findFragment(view);
        } catch (IllegalStateException e) {
            return null;
        }
    }
}
