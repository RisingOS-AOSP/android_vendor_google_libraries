/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.text.TextUtils;
import android.util.SparseArray;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.core.view.ViewCompat;

import java.util.ArrayList;
import java.util.List;

final class WindowAttributeGenerator implements AttributeGenerator {
    private static final SparseArray<String> WINDOW_FEATURES = createWindowFeatures();
    private static final SparseArray<String> WINDOW_FLAGS = createWindowFlagsArray();
    private static final SparseArray<String> SYSTEM_UI_FLAGS = createSystemUiFlags();

    @Override
    public void generateAttributesFromView(XmlAttributeAdder xmlAttributeAdder, View view) {
        if (!ViewCompat.isAttachedToWindow(view) || view.getParent() instanceof ViewGroup) {
            return;
        }
        Activity activity = findActivity(view);
        if (activity == null) {
            return;
        }
        Window window = activity.getWindow();
        WindowManager.LayoutParams attributes = window.getAttributes();
        xmlAttributeAdder.addAttribute("window_features", windowFeaturesToString(window));
        xmlAttributeAdder.addAttribute(
                "window_layoutParams_flags", windowFlagsToString(attributes.flags));
        xmlAttributeAdder.addAttribute(
                "window_layoutParams_systemUiVisibility",
                systemUiFlagsToString(attributes.systemUiVisibility));
        xmlAttributeAdder.addAttribute("rootWindowInsets", view.getRootWindowInsets().toString());
        xmlAttributeAdder.addIntegerAttribute("window_statusBarColor", window.getStatusBarColor());
        xmlAttributeAdder.addIntegerAttribute(
                "window_navigationBarColor", window.getNavigationBarColor());
        ViewDebugAttributeGenerator.dumpViewProperties(
                activity, activity, xmlAttributeAdder, "activity_");
    }

    private static Activity findActivity(View view) {
        View content = view.findViewById(android.R.id.content);
        if (content != null) {
            view = content;
        }
        return findActivity(view.getContext());
    }

    private static Activity findActivity(Context context) {
        if (context == null) {
            return null;
        }
        if (context instanceof Activity) {
            return (Activity) context;
        }
        if (context instanceof ContextWrapper) {
            return findActivity(((ContextWrapper) context).getBaseContext());
        }
        return null;
    }

    private static String flagsToString(SparseArray<String> flagNames, int flags) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < flagNames.size(); i++) {
            int flag = flagNames.keyAt(i);
            if ((flags & flag) == flag) {
                names.add(flagNames.valueAt(i));
            }
        }
        return TextUtils.join(" | ", names);
    }

    private static String windowFeaturesToString(Window window) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < WINDOW_FEATURES.size(); i++) {
            if (window.hasFeature(WINDOW_FEATURES.keyAt(i))) {
                names.add(WINDOW_FEATURES.valueAt(i));
            }
        }
        return TextUtils.join(" | ", names);
    }

    private static String windowFlagsToString(int flags) {
        return flagsToString(WINDOW_FLAGS, flags);
    }

    private static String systemUiFlagsToString(int flags) {
        if (flags == View.SYSTEM_UI_FLAG_VISIBLE) {
            return "SYSTEM_UI_FLAG_VISIBLE";
        }
        return flagsToString(SYSTEM_UI_FLAGS, flags);
    }

    private static SparseArray<String> createWindowFeatures() {
        SparseArray<String> features = new SparseArray<>();
        features.put(Window.FEATURE_ACTION_BAR, "FEATURE_ACTION_BAR");
        features.put(Window.FEATURE_ACTION_BAR_OVERLAY, "FEATURE_ACTION_BAR_OVERLAY");
        features.put(Window.FEATURE_ACTION_MODE_OVERLAY, "FEATURE_ACTION_MODE_OVERLAY");
        features.put(Window.FEATURE_ACTIVITY_TRANSITIONS, "FEATURE_ACTIVITY_TRANSITIONS");
        features.put(Window.FEATURE_CONTENT_TRANSITIONS, "FEATURE_CONTENT_TRANSITIONS");
        features.put(Window.FEATURE_CONTEXT_MENU, "FEATURE_CONTEXT_MENU");
        features.put(Window.FEATURE_CUSTOM_TITLE, "FEATURE_CUSTOM_TITLE");
        features.put(Window.FEATURE_LEFT_ICON, "FEATURE_LEFT_ICON");
        features.put(Window.FEATURE_NO_TITLE, "FEATURE_NO_TITLE");
        features.put(Window.FEATURE_OPTIONS_PANEL, "FEATURE_OPTIONS_PANEL");
        features.put(Window.FEATURE_RIGHT_ICON, "FEATURE_RIGHT_ICON");
        features.put(Window.FEATURE_SWIPE_TO_DISMISS, "FEATURE_SWIPE_TO_DISMISS");
        return features;
    }

    private static SparseArray<String> createWindowFlagsArray() {
        SparseArray<String> flags = new SparseArray<>();
        flags.put(
                WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON,
                "FLAG_ALLOW_LOCK_WHILE_SCREEN_ON");
        flags.put(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM, "FLAG_ALT_FOCUSABLE_IM");
        flags.put(WindowManager.LayoutParams.FLAG_DIM_BEHIND, "FLAG_DIM_BEHIND");
        flags.put(WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD, "FLAG_DISMISS_KEYGUARD");
        flags.put(
                WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
                "FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS");
        flags.put(
                WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN, "FLAG_FORCE_NOT_FULLSCREEN");
        flags.put(WindowManager.LayoutParams.FLAG_FULLSCREEN, "FLAG_FULLSCREEN");
        flags.put(
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, "FLAG_HARDWARE_ACCELERATED");
        flags.put(
                WindowManager.LayoutParams.FLAG_IGNORE_CHEEK_PRESSES, "FLAG_IGNORE_CHEEK_PRESSES");
        flags.put(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, "FLAG_KEEP_SCREEN_ON");
        flags.put(
                WindowManager.LayoutParams.FLAG_LAYOUT_ATTACHED_IN_DECOR,
                "FLAG_LAYOUT_ATTACHED_IN_DECOR");
        flags.put(WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR, "FLAG_LAYOUT_INSET_DECOR");
        flags.put(WindowManager.LayoutParams.FLAG_LAYOUT_IN_OVERSCAN, "FLAG_LAYOUT_IN_OVERSCAN");
        flags.put(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, "FLAG_LAYOUT_IN_SCREEN");
        flags.put(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, "FLAG_LAYOUT_NO_LIMITS");
        flags.put(WindowManager.LayoutParams.FLAG_LOCAL_FOCUS_MODE, "FLAG_LOCAL_FOCUS_MODE");
        flags.put(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, "FLAG_NOT_FOCUSABLE");
        flags.put(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, "FLAG_NOT_TOUCH_MODAL");
        flags.put(WindowManager.LayoutParams.FLAG_SCALED, "FLAG_SCALED");
        flags.put(WindowManager.LayoutParams.FLAG_SECURE, "FLAG_SECURE");
        flags.put(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER, "FLAG_SHOW_WALLPAPER");
        flags.put(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED, "FLAG_SHOW_WHEN_LOCKED");
        flags.put(WindowManager.LayoutParams.FLAG_SPLIT_TOUCH, "FLAG_SPLIT_TOUCH");
        flags.put(
                WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION,
                "FLAG_TRANSLUCENT_NAVIGATION");
        flags.put(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS, "FLAG_TRANSLUCENT_STATUS");
        flags.put(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON, "FLAG_TURN_SCREEN_ON");
        flags.put(WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH, "FLAG_WATCH_OUTSIDE_TOUCH");
        return flags;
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
