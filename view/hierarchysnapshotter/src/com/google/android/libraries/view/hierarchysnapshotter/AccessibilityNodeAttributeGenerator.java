/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import android.content.res.Resources;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.CollectionInfoCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.CollectionItemInfoCompat;

import com.google.common.collect.ImmutableMap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AccessibilityNodeAttributeGenerator implements AttributeGenerator {
    private static final ImmutableMap<AccessibilityActionCompat, String> ACTION_NAMES =
            buildActionNames();

    @Override
    public void generateAttributesFromView(XmlAttributeAdder xmlAttributeAdder, View view) {
        AccessibilityNodeInfo nodeInfo = view.createAccessibilityNodeInfo();
        if (nodeInfo != null) {
            addAccessibilityAttributes(xmlAttributeAdder, view, nodeInfo);
        }
    }

    private void addAccessibilityAttributes(
            XmlAttributeAdder xmlAttributeAdder, View view, AccessibilityNodeInfo nodeInfo) {
        AccessibilityNodeInfoCompat nodeInfoCompat = AccessibilityNodeInfoCompat.wrap(nodeInfo);
        xmlAttributeAdder.addBooleanAttribute(
                "accessibility_clickable", nodeInfoCompat.isClickable());
        xmlAttributeAdder.addBooleanAttribute("checkable", nodeInfoCompat.isCheckable());
        xmlAttributeAdder.addBooleanAttribute("scrollable", nodeInfoCompat.isScrollable());
        xmlAttributeAdder.addBooleanAttribute("password", nodeInfoCompat.isPassword());
        xmlAttributeAdder.addBooleanAttribute("long_clickable", nodeInfoCompat.isLongClickable());
        xmlAttributeAdder.addBooleanAttribute(
                "accessibility_screenReaderFocusable", nodeInfoCompat.isScreenReaderFocusable());
        xmlAttributeAdder.addAttribute("accessibility_className", nodeInfoCompat.getClassName());
        CollectionInfoCompat collectionInfo = nodeInfoCompat.getCollectionInfo();
        if (collectionInfo != null) {
            xmlAttributeAdder.addIntegerAttribute(
                    "accessibility_collectionInfo_rowCount", collectionInfo.getRowCount());
            xmlAttributeAdder.addIntegerAttribute(
                    "accessibility_collectionInfo_columnCount", collectionInfo.getColumnCount());
            xmlAttributeAdder.addIntegerAttribute(
                    "accessibility_collectionInfo_selectionMode",
                    collectionInfo.getSelectionMode());
        }
        CollectionItemInfoCompat collectionItemInfo = nodeInfoCompat.getCollectionItemInfo();
        if (collectionItemInfo != null) {
            xmlAttributeAdder.addIntegerAttribute(
                    "accessibility_collectionItemInfo_rowIndex", collectionItemInfo.getRowIndex());
            xmlAttributeAdder.addIntegerAttribute(
                    "accessibility_collectionItemInfo_rowSpan", collectionItemInfo.getRowSpan());
            xmlAttributeAdder.addIntegerAttribute(
                    "accessibility_collectionItemInfo_columnIndex",
                    collectionItemInfo.getColumnIndex());
            xmlAttributeAdder.addIntegerAttribute(
                    "accessibility_collectionItemInfo_columnSpan",
                    collectionItemInfo.getColumnSpan());
        }
        insertAccessibilityActionInfo(nodeInfoCompat, xmlAttributeAdder, view.getResources());
        nodeInfoCompat.recycle();
    }

    private static void insertAccessibilityActionInfo(
            AccessibilityNodeInfoCompat nodeInfoCompat,
            XmlAttributeAdder xmlAttributeAdder,
            Resources resources) {
        List<AccessibilityActionCompat> actions = nodeInfoCompat.getActionList();
        for (int i = 0; i < actions.size(); i++) {
            xmlAttributeAdder.addAttribute(
                    "accessibility_action_" + (i + 1),
                    accessibilityActionToString(actions.get(i), resources));
        }
    }

    private static String accessibilityActionToString(
            AccessibilityActionCompat action, Resources resources) {
        // Custom action IDs are resource IDs, which always carry a package ID.
        boolean isCustom = (action.getId() & 0xFF000000) != 0;
        String name = ACTION_NAMES.get(action);
        if (name == null && isCustom) {
            name = ResourcesUtil.getResourceNameOrNull(resources, action.getId());
        }
        if (name == null) {
            name = String.format("%s (%d)", isCustom ? "custom" : "unknown", action.getId());
        }
        CharSequence label = action.getLabel();
        return label == null ? name : String.format("%s: `%s`", name, label);
    }

    private static ImmutableMap<AccessibilityActionCompat, String> buildActionNames() {
        Map<AccessibilityActionCompat, String> actionNames = new HashMap<>();
        actionNames.put(
                AccessibilityActionCompat.ACTION_ACCESSIBILITY_FOCUS, "accessibility_focus");
        actionNames.put(
                AccessibilityActionCompat.ACTION_CLEAR_ACCESSIBILITY_FOCUS,
                "clear_accessibility_focus");
        actionNames.put(AccessibilityActionCompat.ACTION_CLEAR_FOCUS, "clear_focus");
        actionNames.put(AccessibilityActionCompat.ACTION_CLEAR_SELECTION, "clear_selection");
        actionNames.put(AccessibilityActionCompat.ACTION_CLICK, "click");
        actionNames.put(AccessibilityActionCompat.ACTION_COLLAPSE, "collapse");
        actionNames.put(AccessibilityActionCompat.ACTION_CONTEXT_CLICK, "context_click");
        actionNames.put(AccessibilityActionCompat.ACTION_COPY, "copy");
        actionNames.put(AccessibilityActionCompat.ACTION_CUT, "cut");
        actionNames.put(AccessibilityActionCompat.ACTION_DISMISS, "dismiss");
        actionNames.put(AccessibilityActionCompat.ACTION_EXPAND, "expand");
        actionNames.put(AccessibilityActionCompat.ACTION_FOCUS, "focus");
        actionNames.put(AccessibilityActionCompat.ACTION_HIDE_TOOLTIP, "hide_tooltip");
        actionNames.put(AccessibilityActionCompat.ACTION_LONG_CLICK, "long_click");
        actionNames.put(AccessibilityActionCompat.ACTION_MOVE_WINDOW, "move_window");
        actionNames.put(
                AccessibilityActionCompat.ACTION_NEXT_AT_MOVEMENT_GRANULARITY,
                "next_at_movement_granularity");
        actionNames.put(AccessibilityActionCompat.ACTION_NEXT_HTML_ELEMENT, "next_html_element");
        actionNames.put(AccessibilityActionCompat.ACTION_PAGE_DOWN, "page_down");
        actionNames.put(AccessibilityActionCompat.ACTION_PAGE_LEFT, "page_left");
        actionNames.put(AccessibilityActionCompat.ACTION_PAGE_RIGHT, "page_right");
        actionNames.put(AccessibilityActionCompat.ACTION_PAGE_UP, "page_up");
        actionNames.put(AccessibilityActionCompat.ACTION_PASTE, "paste");
        actionNames.put(AccessibilityActionCompat.ACTION_PRESS_AND_HOLD, "press_and_hold");
        actionNames.put(
                AccessibilityActionCompat.ACTION_PREVIOUS_AT_MOVEMENT_GRANULARITY,
                "previous_at_movement_granularity");
        actionNames.put(
                AccessibilityActionCompat.ACTION_PREVIOUS_HTML_ELEMENT, "previous_html_element");
        actionNames.put(AccessibilityActionCompat.ACTION_SCROLL_BACKWARD, "scroll_backward");
        actionNames.put(AccessibilityActionCompat.ACTION_SCROLL_DOWN, "scroll_down");
        actionNames.put(AccessibilityActionCompat.ACTION_SCROLL_FORWARD, "scroll_forward");
        actionNames.put(AccessibilityActionCompat.ACTION_SCROLL_LEFT, "scroll_left");
        actionNames.put(AccessibilityActionCompat.ACTION_SCROLL_RIGHT, "scroll_right");
        actionNames.put(AccessibilityActionCompat.ACTION_SCROLL_TO_POSITION, "scroll_to_position");
        actionNames.put(AccessibilityActionCompat.ACTION_SCROLL_UP, "scroll_up");
        actionNames.put(AccessibilityActionCompat.ACTION_SELECT, "select");
        actionNames.put(AccessibilityActionCompat.ACTION_SET_PROGRESS, "set_progress");
        actionNames.put(AccessibilityActionCompat.ACTION_SET_SELECTION, "set_selection");
        actionNames.put(AccessibilityActionCompat.ACTION_SET_TEXT, "set_text");
        actionNames.put(AccessibilityActionCompat.ACTION_SHOW_ON_SCREEN, "show_on_screen");
        actionNames.put(AccessibilityActionCompat.ACTION_SHOW_TOOLTIP, "show_tooltip");
        return ImmutableMap.copyOf(actionNames);
    }
}
