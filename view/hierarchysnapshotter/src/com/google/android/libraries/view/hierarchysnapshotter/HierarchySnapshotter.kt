/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter

import android.content.pm.PackageManager
import android.graphics.Matrix
import android.graphics.Point
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.ViewOverlay
import androidx.core.view.ViewCompat
import androidx.core.view.children
import java.io.OutputStream
import java.lang.reflect.InvocationTargetException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeUnit.NANOSECONDS
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlin.math.roundToInt
import kotlin.system.measureNanoTime
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.android.HandlerDispatcher
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TAG = HierarchySnapshotter::class.java.simpleName

class HierarchySnapshotter(private val extensions: List<HierarchySnapshotterExtension>) {
    private val localToGlobalMatrix = Matrix()
    private val locationInScreen = IntArray(2)
    private val mappedBounds = RectF()
    private val nodeBoundsInScreen = Rect()

    private val getOverlayViewGroup: (ViewOverlay) -> ViewGroup? by
        lazy(LazyThreadSafetyMode.NONE) {
            val getOverlayView =
                try {
                    ViewOverlay::class.java.getDeclaredMethod("getOverlayView").apply {
                        isAccessible = true
                    }
                } catch (e: NoSuchMethodException) {
                    Log.w(
                        TAG,
                        "Can't access ViewOverlay, run \"adb shell settings put global " +
                            "hidden_api_policy 0\" to access more view properties, see " +
                            "https://developer.android.com/guide/app-compatibility/" +
                            "restrictions-non-sdk-interfaces#how_can_i_enable_access_to_non-sdk_interfaces",
                    )
                    null
                }
            { overlay: ViewOverlay ->
                try {
                    getOverlayView?.invoke(overlay) as? ViewGroup
                } catch (e: IllegalAccessException) {
                    Log.w(TAG, "Couldn't access view group overlay", e)
                    null
                } catch (e: InvocationTargetException) {
                    Log.w(TAG, "Couldn't access view group overlay", e)
                    null
                }
            }
        }

    fun resetCounters() {
        for (extension in extensions) {
            extension.resetCounters()
        }
    }

    suspend fun exportViewHierarchyToXml(root: View, outputStream: OutputStream) {
        exportViewHierarchyToXml(root, outputStream, mainDispatcher)
    }

    private suspend fun exportViewHierarchyToXml(
        root: View,
        outputStream: OutputStream,
        context: CoroutineContext,
    ) {
        var prepareNanos = 0L
        var walkNanos = 0L
        var serializeNanos = 0L
        val totalNanos = measureNanoTime {
            prepareNanos = measureNanoTime {
                withContext(backgroundCoroutineDispatcher) {
                    extensions.map { launch { it.onPrepareSnapshot() } }.joinAll()
                }
            }

            val hierarchyAttributes = mutableMapOf<String, String>()
            lateinit var rootNode: HierarchySnapshotterExtension.Node
            walkNanos = measureNanoTime {
                withContext(context) {
                    for (extension in extensions) {
                        extension.onStartSnapshot()
                    }
                    hierarchyAttributes["os_version"] = Build.VERSION.RELEASE
                    hierarchyAttributes["os_version_incremental"] = Build.VERSION.INCREMENTAL
                    hierarchyAttributes["api_level"] = Build.VERSION.SDK_INT.toString()
                    hierarchyAttributes["device"] = Build.DEVICE
                    hierarchyAttributes["model"] = Build.MODEL
                    hierarchyAttributes["product"] = Build.PRODUCT
                    ViewCompat.getDisplay(root)?.let { display ->
                        val size = Point()
                        display.getSize(size)
                        hierarchyAttributes["display_width"] = size.x.toString()
                        hierarchyAttributes["display_height"] = size.y.toString()
                        hierarchyAttributes["rotation"] = display.rotation.toString()
                    }
                    val packageName = root.context.applicationContext.packageName
                    hierarchyAttributes["package"] = packageName
                    try {
                        root.context.packageManager
                            .getPackageInfo(packageName, 0)
                            .versionName
                            ?.let { hierarchyAttributes["app_version"] = it }
                    } catch (e: PackageManager.NameNotFoundException) {}

                    val viewData = mutableMapOf<View, ViewData>()
                    prepareViewData(root, viewData)
                    rootNode = buildNodeForView(root, 0, 0, viewData)
                    for (extension in extensions) {
                        rootNode = extension.onFinishSnapshot(rootNode)
                    }
                }
            }

            serializeNanos = measureNanoTime {
                withContext(backgroundCoroutineDispatcher) {
                    HierarchyXmlSerializer.serialize(rootNode, hierarchyAttributes, outputStream)
                }
            }
        }
        Log.i(
            TAG,
            "export took (total, prepare, walk, serialize) ms: (" +
                "${NANOSECONDS.toMillis(totalNanos)}, ${NANOSECONDS.toMillis(prepareNanos)}, " +
                "${NANOSECONDS.toMillis(walkNanos)}, ${NANOSECONDS.toMillis(serializeNanos)})",
        )
    }

    private fun buildNodeForView(
        view: View,
        depth: Int,
        index: Int,
        viewData: MutableMap<View, ViewData>,
    ): HierarchySnapshotterExtension.Node {
        val builder = HierarchySnapshotterExtension.Node.builder()
        builder.addIntegerAttribute("hierarchy_depth", depth)
        builder.addIntegerAttribute("index", index)
        viewData.remove(view)?.let {
            builder.addIntegerAttribute("hierarchy_height", it.hierarchyHeight)
        }
        builder.addAttribute("class", view.javaClass.name)
        builder.addAttribute("package", view.context.packageName)
        builder.addIntegerAttribute("hashcode", view.hashCode())
        ResourcesUtil.getResourceNameOrNull(view.resources, view.id)?.let {
            builder.addAttribute("resource_id", it)
        }

        localToGlobalMatrix.reset()
        view.transformMatrixToGlobal(localToGlobalMatrix)
        mappedBounds.set(0f, 0f, view.width.toFloat(), view.height.toFloat())
        localToGlobalMatrix.mapRect(mappedBounds)
        nodeBoundsInScreen.set(
            mappedBounds.left.roundToInt(),
            mappedBounds.top.roundToInt(),
            mappedBounds.right.roundToInt(),
            mappedBounds.bottom.roundToInt(),
        )
        val bounds = nodeBoundsInScreen.toShortString()
        builder.addAttribute("bounds", bounds)

        for (extension in extensions) {
            extension.onView(builder, view, nodeBoundsInScreen)
        }
        maybeAddComposeExtensionPromo(view, builder, bounds)

        if (view is ViewGroup) {
            val childDepth = depth + 1
            view.children.forEachIndexed { childIndex, child ->
                builder.addNode(buildNodeForView(child, childDepth, childIndex, viewData))
            }
            // Views added to the overlay aren't children of the ViewGroup itself.
            val overlayViewGroup = getOverlayViewGroup(view.overlay)
            if (overlayViewGroup != null && overlayViewGroup.childCount != 0) {
                builder.addNode(buildNodeForView(overlayViewGroup, childDepth, -1, viewData))
            }
        }
        return builder.build()
    }

    private fun maybeAddComposeExtensionPromo(
        view: View,
        builder: HierarchySnapshotterExtension.Node.Builder,
        bounds: String,
    ) {
        if (
            view.javaClass.name == "androidx.compose.ui.platform.ComposeView" &&
                extensions.none {
                    it.javaClass.name ==
                        "com.google.android.libraries.view.hierarchysnapshotter.compose.ComposeExtension"
                }
        ) {
            val promo = HierarchySnapshotterExtension.Node.builder()
            promo.addAttribute("class", "🚀 🚀 🚀 See go/hsv-compose 🚀 🚀 🚀")
            promo.addAttribute("bounds", bounds)
            promo.addAttribute(
                "description",
                "HSV has support for Compose, but an extension needs to be installed to use it. " +
                    "See go/hsv-compose for more info.",
            )
            promo.addAttribute("go link", "go/hsv-compose")
            builder.addNode(promo.build())
        }
    }

    private fun prepareViewData(view: View, viewData: MutableMap<View, ViewData>): ViewData {
        val hierarchyHeight =
            (view as? ViewGroup)?.children?.fold(1) { height, child ->
                height.coerceAtLeast(prepareViewData(child, viewData).hierarchyHeight + 1)
            } ?: 1
        return ViewData(hierarchyHeight).also { viewData[view] = it }
    }

    private class ViewData(val hierarchyHeight: Int)

    companion object {
        internal val backgroundCoroutineDispatcher: CoroutineDispatcher =
            ThreadPoolExecutor(
                    0,
                    Int.MAX_VALUE,
                    2,
                    TimeUnit.SECONDS,
                    SynchronousQueue(),
                    object : ThreadFactory {
                        private val nextId = AtomicInteger(1)
                        private val threadGroup = ThreadGroup("HSV")

                        override fun newThread(runnable: Runnable): Thread {
                            val id = nextId.getAndIncrement()
                            return Thread(
                                threadGroup,
                                object : Runnable {
                                    override fun run() {
                                        Log.d(TAG, "starting background thread #$id")
                                        runnable.run()
                                        Log.d(TAG, "stopping background thread #$id")
                                    }
                                },
                                "HSV background #$id",
                            )
                        }
                    },
                )
                .asCoroutineDispatcher()
                .limitedParallelism(Runtime.getRuntime().availableProcessors())

        internal val mainDispatcher: HandlerDispatcher =
            Handler(Looper.getMainLooper()).asCoroutineDispatcher()
    }
}
