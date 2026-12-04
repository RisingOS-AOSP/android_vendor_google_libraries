/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import android.graphics.Outline;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewOutlineProvider;

final class ViewOutlineAttributeGenerator implements AttributeGenerator {
    enum OutlineMode {
        EMPTY,
        NOT_EMPTY,
        ROUNDED_RECT,
        PATH
    }

    @Override
    public void generateAttributesFromView(XmlAttributeAdder xmlAttributeAdder, View view) {
        ViewOutlineProvider outlineProvider = view.getOutlineProvider();
        Outline outline = new Outline();
        if (outlineProvider != null) {
            outlineProvider.getOutline(view, outline);
        }
        OutlineMode outlineMode = getOutlineMode(outline);
        xmlAttributeAdder.addBooleanAttribute("clipToOutline", view.getClipToOutline());
        xmlAttributeAdder.addAttribute("outlineProvider", outlineProviderToString(outlineProvider));
        xmlAttributeAdder.addAttribute("outline_mode", outlineMode.toString());
        xmlAttributeAdder.addFloatAttribute("outline_alpha", outline.getAlpha());
        if (outlineMode == OutlineMode.ROUNDED_RECT) {
            Rect rect = new Rect();
            outline.getRect(rect);
            xmlAttributeAdder.addFloatAttribute("outline_radius", outline.getRadius());
            xmlAttributeAdder.addAttribute("outline_rect", rect.toShortString());
        }
    }

    private String outlineProviderToString(ViewOutlineProvider outlineProvider) {
        if (outlineProvider == ViewOutlineProvider.BACKGROUND) {
            return "BACKGROUND";
        }
        if (outlineProvider == ViewOutlineProvider.BOUNDS) {
            return "BOUNDS";
        }
        if (outlineProvider == ViewOutlineProvider.PADDED_BOUNDS) {
            return "PADDED_BOUNDS";
        }
        return String.valueOf(outlineProvider);
    }

    private OutlineMode getOutlineMode(Outline outline) {
        if (outline.isEmpty()) {
            return OutlineMode.EMPTY;
        }
        if (outline.getRadius() >= 0) {
            return OutlineMode.ROUNDED_RECT;
        }
        return OutlineMode.PATH;
    }
}
