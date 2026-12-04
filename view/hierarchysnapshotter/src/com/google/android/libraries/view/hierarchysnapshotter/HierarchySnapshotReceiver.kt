/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Base64
import android.util.Log
import android.view.Display
import android.view.View
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit.NANOSECONDS
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HierarchySnapshotReceiver(
    val snapshotter: HierarchySnapshotter,
    private val viewToExport: View?,
    private val priority: Int,
) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        try {
            val viewToExport = getViewToExport()
            when (intent.action) {
                ACTION_CAPTURE_SNAPSHOT ->
                    handleCaptureSnapshotAction(viewToExport, context, intent)
                ACTION_GET_SNAPSHOTTER_INFO -> handleGetSnapshotterInfoAction(viewToExport, context)
                ACTION_RESET_COUNTERS -> snapshotter.resetCounters()
                else -> Log.e(TAG, "Receiver does not know how to handle action: ${intent.action}")
            }
        } catch (e: NoWindowsFoundException) {
            Log.e(TAG, "Failed to snapshot hierarchy. Could not find any window to capture.")
        }
    }

    private fun handleGetSnapshotterInfoAction(view: View, context: Context) {
        try {
            val display = getDisplay(context, view)
            if (display == null) {
                Log.d(TAG, "Receiver not attached to a display. Cannot get snapshotter info.")
                return
            }
            val snapshotterInfo =
                HierarchySnapshotReceiverUtils.getSnapshotterInfoAsCsv(context, display.displayId)
            // Every receiving process appends its own line.
            val previousResult = resultData?.let { "$it\n" } ?: ""
            resultData = previousResult + snapshotterInfo
            resultCode = Activity.RESULT_OK
        } catch (e: RuntimeException) {
            Log.e(TAG, "Failed to get snapshotter info", e)
        }
    }

    private fun handleCaptureSnapshotAction(viewToExport: View, context: Context, intent: Intent) {
        val extras = intent.extras
        val snapshotterId = extras?.getString(EXTRA_SNAPSHOTTER_ID)
        Log.d(TAG, "HSV_CLIENT_UIX_VERSION: ${extras?.getString(EXTRA_HSV_CLIENT_UIX_VERSION)}")
        if (snapshotterId != null) {
            val display = getDisplay(context, viewToExport)
            if (
                display == null ||
                    HierarchySnapshotReceiverUtils.getSnapshotterId(context, display.displayId) !=
                        snapshotterId
            ) {
                Log.d(
                    TAG,
                    "Receiver is not capturing snapshot as it doesn't match id: $snapshotterId",
                )
                return
            }
        }

        val pendingResult = goAsync()
        val startTime = System.nanoTime()
        CoroutineScope(HierarchySnapshotter.backgroundCoroutineDispatcher).launch {
            try {
                val byteArrayOutputStream = ByteArrayOutputStream()
                val gzipCountingOutputStream = CountingOutputStream(byteArrayOutputStream)
                val xmlBytesCount =
                    GZIPOutputStream(gzipCountingOutputStream).use { gzipOutputStream ->
                        val xmlCountingOutputStream = CountingOutputStream(gzipOutputStream)
                        snapshotter.exportViewHierarchyToXml(viewToExport, xmlCountingOutputStream)
                        xmlCountingOutputStream.count
                    }
                val result =
                    Base64.encodeToString(byteArrayOutputStream.toByteArray(), Base64.DEFAULT)
                withContext(HierarchySnapshotter.mainDispatcher) {
                    pendingResult.resultData = result
                    pendingResult.resultCode = Activity.RESULT_OK
                    finishHandling(pendingResult)
                    Log.d(
                        TAG,
                        "Snapshot took ${NANOSECONDS.toMillis(System.nanoTime() - startTime)}ms",
                    )
                    Log.d(
                        TAG,
                        "Snapshot size (xml): $xmlBytesCount (gzip): " +
                            "${gzipCountingOutputStream.count} (gzip+base64): ${result.length} ",
                    )
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to snapshot hierarchy", e)
                withContext(HierarchySnapshotter.mainDispatcher) { finishHandling(pendingResult) }
            }
        }
    }

    private fun finishHandling(pendingResult: PendingResult) {
        pendingResult.abortBroadcast()
        pendingResult.finish()
    }

    @Throws(NoWindowsFoundException::class)
    fun getViewToExport(): View =
        viewToExport ?: WindowManagerUtil.getRootViewForFocusedWindowForDebugPurposes()

    fun registerForDefaultSnapshotIntent(context: Context) {
        val intentFilter = IntentFilter()
        intentFilter.addAction(ACTION_CAPTURE_SNAPSHOT)
        intentFilter.addAction(ACTION_GET_SNAPSHOTTER_INFO)
        intentFilter.addAction(ACTION_RESET_COUNTERS)
        intentFilter.priority = priority
        // Snapshots are requested from outside the app, e.g. over adb.
        context.registerReceiver(this, intentFilter, Context.RECEIVER_EXPORTED)
    }

    @Suppress("UNUSED_PARAMETER")
    private fun getDisplay(context: Context, view: View): Display? = view.display

    companion object {
        private val TAG = HierarchySnapshotReceiver::class.java.simpleName

        // ??? Constant names are unknown: R8 inlined the values.
        private const val ACTION_CAPTURE_SNAPSHOT =
            "com.google.android.libraries.snapshot.action.CAPTURE_SNAPSHOT"
        private const val ACTION_GET_SNAPSHOTTER_INFO =
            "com.google.android.libraries.snapshot.action.GET_SNAPSHOTTER_INFO"
        private const val ACTION_RESET_COUNTERS =
            "com.google.android.libraries.snapshot.action.RESET_COUNTERS"
        private const val EXTRA_SNAPSHOTTER_ID = "snapshotter_id"
        private const val EXTRA_HSV_CLIENT_UIX_VERSION = "hsv_client_uix_version"
    }
}

private class CountingOutputStream(private val delegate: OutputStream) : OutputStream() {
    var count = 0L
        private set

    override fun write(b: Int) {
        count++
        delegate.write(b)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        count += len
        delegate.write(b, off, len)
    }

    override fun flush() {
        delegate.flush()
    }

    override fun close() {
        delegate.close()
    }
}
