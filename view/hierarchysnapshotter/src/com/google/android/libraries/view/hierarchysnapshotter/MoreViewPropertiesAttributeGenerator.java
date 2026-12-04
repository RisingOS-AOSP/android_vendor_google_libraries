/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.util.SparseArray;
import android.view.View;

import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.view.ViewCompat;

import java.util.ArrayList;
import java.util.List;

final class MoreViewPropertiesAttributeGenerator implements AttributeGenerator {
    private static final SparseArray<String> SYSTEM_UI_FLAGS = createSystemUiFlags();

    @Override
    public void generateAttributesFromView(XmlAttributeAdder xmlAttributeAdder, View view) {
        if (view.getSystemUiVisibility() != 0) {
            xmlAttributeAdder.addAttribute(
                    "systemUiVisibility", flagsToString(view.getSystemUiVisibility()));
        }
        xmlAttributeAdder.addAttribute("isLaidOut", String.valueOf(ViewCompat.isLaidOut(view)));
        xmlAttributeAdder.addAttribute(
                "isLayoutRequested", String.valueOf(view.isLayoutRequested()));
        if (view.getParent() instanceof CoordinatorLayout) {
            xmlAttributeAdder.addAttribute(
                    "coordinatorLayout_behavior",
                    String.valueOf(
                            ((CoordinatorLayout.LayoutParams) view.getLayoutParams())
                                    .getBehavior()));
        }
        if (view.getBackground() instanceof ColorDrawable) {
            xmlAttributeAdder.addAttribute(
                    "backgroundColor",
                    String.format("#%08X", ((ColorDrawable) view.getBackground()).getColor()));
        } else if (view.getBackground() != null) {
            xmlAttributeAdder.addAttribute("background", view.getBackground().toString());
        }
        xmlAttributeAdder.addAttribute("layerType", String.valueOf(view.getLayerType()));
    }

    private static String flagsToString(int flags) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < SYSTEM_UI_FLAGS.size(); i++) {
            int flag = SYSTEM_UI_FLAGS.keyAt(i);
            if ((flags & flag) == flag) {
                names.add(SYSTEM_UI_FLAGS.valueAt(i));
            }
        }
        return TextUtils.join(" | ", names);
    }

    private static SparseArray<String> createSystemUiFlags() {
        SparseArray<String> flags = new SparseArray<>();
        flags.put(View.SYSTEM_UI_FLAG_FULLSCREEN, "SYSTEM_UI_FLAG_FULLSCREEN");
        flags.put(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION, "SYSTEM_UI_FLAG_HIDE_NAVIGATION");
        flags.put(View.SYSTEM_UI_FLAG_IMMERSIVE, "SYSTEM_UI_FLAG_IMMERSIVE");
        flags.put(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY, "SYSTEM_UI_FLAG_IMMERSIVE_STICKY");
        flags.put(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN, "SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN");
        flags.put(
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION,
                "SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION");
        flags.put(View.SYSTEM_UI_FLAG_LAYOUT_STABLE, "SYSTEM_UI_FLAG_LAYOUT_STABLE");
        flags.put(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR, "SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR");
        flags.put(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR, "SYSTEM_UI_FLAG_LIGHT_STATUS_BAR");
        flags.put(View.SYSTEM_UI_FLAG_LOW_PROFILE, "SYSTEM_UI_FLAG_LOW_PROFILE");
        return flags;
    }
}
