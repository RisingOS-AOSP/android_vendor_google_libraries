/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.libraries.view.hierarchysnapshotter;

import android.view.View;

import androidx.recyclerview.widget.RecyclerView;

import com.google.common.base.Optional;

import java.lang.reflect.Field;

final class RecyclerViewAttributeGenerator implements AttributeGenerator {
    @Override
    public void generateAttributesFromView(XmlAttributeAdder xmlAttributeAdder, View view) {
        if (view instanceof RecyclerView) {
            RecyclerView recyclerView = (RecyclerView) view;
            xmlAttributeAdder.addBooleanAttribute(
                    "recyclerView_hasFixedSize", recyclerView.hasFixedSize());
            RecyclerView.Adapter<?> adapter = recyclerView.getAdapter();
            if (adapter != null) {
                xmlAttributeAdder.addIntegerAttribute(
                        "recyclerView_adapter_itemCount", adapter.getItemCount());
                xmlAttributeAdder.addBooleanAttribute(
                        "recyclerView_adapter_hasStableIds", adapter.hasStableIds());
            }
            RecyclerView.ItemAnimator itemAnimator = recyclerView.getItemAnimator();
            if (itemAnimator != null) {
                xmlAttributeAdder.addBooleanAttribute(
                        "recyclerView_itemAnimator_isRunning", itemAnimator.isRunning());
            }
            try {
                Field field = RecyclerView.class.getDeclaredField("mLayoutWasDefered");
                field.setAccessible(true);
                xmlAttributeAdder.addBooleanAttribute(
                        "recyclerView_mLayoutWasDefered", field.getBoolean(view));
            } catch (ReflectiveOperationException e) {
            }
            try {
                Field field = RecyclerView.class.getDeclaredField("mInterceptRequestLayoutDepth");
                field.setAccessible(true);
                xmlAttributeAdder.addIntegerAttribute(
                        "recyclerView_mInterceptRequestLayoutDepth", field.getInt(view));
            } catch (ReflectiveOperationException e) {
            }
            try {
                Field field = RecyclerView.class.getDeclaredField("mLayoutSuppressed");
                field.setAccessible(true);
                xmlAttributeAdder.addBooleanAttribute(
                        "recyclerView_mLayoutSuppressed", field.getBoolean(view));
            } catch (ReflectiveOperationException e) {
            }
        }
        if (view.getParent() instanceof RecyclerView) {
            RecyclerView.ViewHolder viewHolder =
                    ((RecyclerView) view.getParent()).getChildViewHolder(view);
            xmlAttributeAdder.addIntegerAttribute(
                    "recyclerView_viewHolder_adapterPosition", viewHolder.getAdapterPosition());
            xmlAttributeAdder.addIntegerAttribute(
                    "recyclerView_viewHolder_layoutPosition", viewHolder.getLayoutPosition());
            xmlAttributeAdder.addAttribute(
                    "recyclerView_viewHolder_itemId", Long.toString(viewHolder.getItemId()));
            xmlAttributeAdder.addBooleanAttribute(
                    "recyclerView_viewHolder_isRecyclable", viewHolder.isRecyclable());
            xmlAttributeAdder.addAttribute(
                    "recyclerView_viewHolder_viewType",
                    Optional.fromNullable(
                                    ResourcesUtil.getResourceNameOrNull(
                                            view.getContext().getResources(),
                                            viewHolder.getItemViewType()))
                            .or(Integer.toString(viewHolder.getItemViewType())));
        }
    }
}
