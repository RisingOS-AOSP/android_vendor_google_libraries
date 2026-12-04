/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import static com.google.common.base.Preconditions.checkState;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.view.View;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class HierarchySnapshotterBuilder {
    private final Context context;
    private final Set<AttributeGenerator> attributeGenerators = new HashSet<>();
    private final Set<HierarchySnapshotterExtension> extensions = new HashSet<>();
    private View viewToExport = null;
    private int priority = 0;

    private HierarchySnapshotterBuilder(Context context) {
        this.context = context;
    }

    public static HierarchySnapshotterBuilder forContext(Context context) {
        return new HierarchySnapshotterBuilder(context);
    }

    public HierarchySnapshotterBuilder withCommonAttributeGenerators() {
        attributeGenerators.add(new AccessibilityNodeAttributeGenerator());
        attributeGenerators.add(new FragmentAttributeGenerator());
        attributeGenerators.add(new MoreViewPropertiesAttributeGenerator());
        attributeGenerators.add(new RecyclerViewAttributeGenerator());
        attributeGenerators.add(new ViewDebugAttributeGenerator());
        attributeGenerators.add(new ViewOutlineAttributeGenerator());
        attributeGenerators.add(new WindowAttributeGenerator());
        return this;
    }

    HierarchySnapshotter build() {
        checkState(
                !attributeGenerators.isEmpty(),
                "No AttributeGenerators were registered. Try calling"
                        + " withCommonAttributeGenerators().");
        List<HierarchySnapshotterExtension> allExtensions = new ArrayList<>();
        for (AttributeGenerator attributeGenerator : attributeGenerators) {
            allExtensions.add((builder, view, bounds) ->
                    attributeGenerator.generateAttributesFromView(builder, view));
        }
        allExtensions.addAll(extensions);
        return new HierarchySnapshotter(allExtensions);
    }

    public BroadcastReceiver buildAndInstall() {
        HierarchySnapshotReceiver receiver =
                new HierarchySnapshotReceiver(build(), viewToExport, priority);
        receiver.registerForDefaultSnapshotIntent(context);
        return receiver;
    }
}
