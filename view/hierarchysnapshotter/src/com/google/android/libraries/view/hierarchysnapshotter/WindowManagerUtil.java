/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import android.os.Process;
import android.util.Log;
import android.view.View;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

public final class WindowManagerUtil {
    private static final String TAG = WindowManagerUtil.class.getSimpleName();

    private WindowManagerUtil() {}

    private static class ViewsAndLock {
        Object lock;
        List<View> views;

        private ViewsAndLock() {}
    }

    public static View getRootViewForFocusedWindowForDebugPurposes()
            throws NoWindowsFoundException {
        ViewsAndLock viewsAndLock = getViewsAndLockFieldsFromWindowManager();
        View topMostVisibleView = null;
        View topMostNonVisibleView = null;
        if (viewsAndLock.views != null) {
            synchronized (viewsAndLock.lock) {
                for (View view : viewsAndLock.views) {
                    if (view.getWindowVisibility() == View.VISIBLE) {
                        topMostVisibleView = view;
                        if (view.hasWindowFocus()) {
                            break;
                        }
                    } else {
                        topMostNonVisibleView = view;
                    }
                }
                if (topMostVisibleView != null && !topMostVisibleView.hasWindowFocus()) {
                    Log.w(
                            TAG,
                            "Could not find a focused window, using top-most visible window"
                                    + " instead.");
                }
                if (topMostVisibleView == null && topMostNonVisibleView != null) {
                    Log.w(
                            TAG,
                            "Could not find a visible window, using top-most non-visible window"
                                    + " instead.");
                }
            }
        }
        if (topMostVisibleView == null && topMostNonVisibleView == null) {
            throw new NoWindowsFoundException(
                    "Window manager does not contain any windows for process: "
                            + Process.myPid()
                            + ". This means that there is no Activity in the process and that the"
                            + " process is likely just running a Service or BroadcastReceiver");
        }
        return topMostVisibleView != null ? topMostVisibleView : topMostNonVisibleView;
    }

    private static ViewsAndLock getViewsAndLockFieldsFromWindowManager() {
        try {
            return getViewsAndLockFieldsFromWindowManagerGlobal();
        } catch (ReflectiveOperationException globalException) {
            try {
                return getViewsAndLockFieldsFromWindowManagerImpl();
            } catch (ReflectiveOperationException implException) {
                Log.e(TAG, "Failed to get views from WindowManagerGlobal.", globalException);
                Log.e(TAG, "Failed to get views from WindowManagerImpl.", implException);
                throw new AssertionError(
                        "Failed to get views from window manager. This is probably because the"
                                + " device is newer than Android 5.0, or the device's window"
                                + " manager implementation deviates from stock Android.");
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static ViewsAndLock getViewsAndLockFieldsFromWindowManagerGlobal()
            throws ReflectiveOperationException {
        ViewsAndLock viewsAndLock = new ViewsAndLock();
        Class<?> windowManagerGlobal = Class.forName("android.view.WindowManagerGlobal");
        Object instance = windowManagerGlobal.getMethod("getInstance").invoke(null);
        Field viewsField = windowManagerGlobal.getDeclaredField("mViews");
        viewsField.setAccessible(true);
        Object views = viewsField.get(instance);
        if (views != null) {
            if (views instanceof List) {
                viewsAndLock.views = (List<View>) views;
            } else {
                viewsAndLock.views = Arrays.asList((View[]) views);
            }
            Field lockField = windowManagerGlobal.getDeclaredField("mLock");
            lockField.setAccessible(true);
            viewsAndLock.lock = lockField.get(instance);
            if (viewsAndLock.lock == null) {
                throw new AssertionError(
                        "Lock field cannot be null as it is needed to synchronize access to views"
                                + " field.");
            }
        }
        return viewsAndLock;
    }

    private static ViewsAndLock getViewsAndLockFieldsFromWindowManagerImpl()
            throws ReflectiveOperationException {
        ViewsAndLock viewsAndLock = new ViewsAndLock();
        Class<?> windowManagerImpl = Class.forName("android.view.WindowManagerImpl");
        Object instance = windowManagerImpl.getMethod("getDefault").invoke(null);
        viewsAndLock.lock = instance;
        Field viewsField = windowManagerImpl.getDeclaredField("mViews");
        viewsField.setAccessible(true);
        Object views = viewsField.get(instance);
        if (views != null) {
            viewsAndLock.views = Arrays.asList((View[]) views);
        }
        return viewsAndLock;
    }
}
