/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import android.content.Context;
import android.os.Process;
import android.text.TextUtils;

import java.util.Locale;

public final class HierarchySnapshotReceiverUtils {
    private HierarchySnapshotReceiverUtils() {}

    public static String getSnapshotterInfoAsCsv(Context context, int displayId) {
        return TextUtils.join(
                ",",
                new Object[] {
                    getSnapshotterId(context, displayId),
                    context.getPackageName(),
                    context.getClass().getSimpleName(),
                    displayId,
                    Process.myPid()
                });
    }

    public static String getSnapshotterId(Context context, int displayId) {
        return String.format(
                Locale.US,
                "%s+%d+%d",
                context.getClass().getSimpleName(),
                displayId,
                Process.myPid());
    }
}
