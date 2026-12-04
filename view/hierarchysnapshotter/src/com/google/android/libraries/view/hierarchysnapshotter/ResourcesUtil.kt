/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter

import android.content.res.Resources

object ResourcesUtil {
    /** Returns the resource name for [id], or null if it can't be a resource ID or isn't found. */
    @JvmStatic
    fun getResourceNameOrNull(resources: Resources?, id: Int): String? {
        // Resource IDs are 0xPPTTEEEE: both the package and the type byte must be set.
        if (
            resources == null ||
                id == Resources.ID_NULL ||
                id and 0x00ff0000 == 0 ||
                id and 0xff000000.toInt() == 0
        ) {
            return null
        }
        return try {
            resources.getResourceName(id)
        } catch (e: Resources.NotFoundException) {
            null
        }
    }
}
