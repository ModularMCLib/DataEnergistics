package com.fish_dan_.data_energistics.integration.viewer.xei;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.crafting.tree.viewer.CraftingPlanIngredientViewer;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import appeng.api.stacks.GenericStack;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.Supplier;

/** Client viewer preference order. Optional mod classes stay in their respective plugins. */
public enum RecipeViewer {

    EMI,
    JEI;

    private static final RecipeViewer[] ORDER = values();
    private static final AtomicLong REVISION = new AtomicLong();
    private volatile @Nullable Binding binding;

    /** Publish all callbacks from one plugin reload together. Readers never hold a lock while calling a viewer. */
    public void register(CraftingPlanIngredientViewer ingredients, Function<ResourceLocation, List<Component>> names,
                         Function<ResourceLocation, List<ResourceLocation>> workstations) {
        binding = new Binding(ingredients, names, workstations);
        REVISION.incrementAndGet();
    }

    /** Drop references to a departing client runtime and invalidate open upload panels. */
    public void unregister() {
        binding = null;
        REVISION.incrementAndGet();
    }

    /** Read before resolving search data so an overlapping reload invalidates the result. */
    public static long revision() {
        return REVISION.get();
    }

    /** Attach hover lookup to a newly created client canvas. */
    public static void bind(UIElement canvas, Supplier<@Nullable GenericStack> hovered) {
        for (var viewer : ORDER) {
            var current = viewer.binding;
            if (current != null) current.ingredients.bind(canvas, hovered);
        }
    }

    /** Open recipes or uses on the client, stopping when a viewer handles the request. */
    public static boolean show(GenericStack stack, boolean recipes) {
        for (var viewer : ORDER) {
            var current = viewer.binding;
            if (current != null && current.ingredients.show(stack, recipes)) return true;
        }
        return false;
    }

    /** Add a client favorite through the first viewer that accepts the stack. */
    public static boolean favorite(GenericStack stack) {
        for (var viewer : ORDER) {
            var current = viewer.binding;
            if (current != null && current.ingredients.favorite(stack)) return true;
        }
        return false;
    }

    /** Distinct localized category titles in viewer preference order. */
    public static ObjectList<String> names(ResourceLocation type) {
        var names = new ObjectLinkedOpenHashSet<String>();
        for (var viewer : ORDER) {
            var current = viewer.binding;
            if (current == null) continue;
            try {
                for (Component title : current.names.apply(type)) {
                    String name = title.getString();
                    if (!name.isBlank()) names.add(name);
                }
            } catch (RuntimeException failure) {
                Data_Energistics.LOGGER.error("Failed to resolve {} recipe names for {}", viewer, type, failure);
            }
        }
        return new ObjectImmutableList<>(names);
    }

    /** Client label for a category, using its ID when neither viewer knows it. */
    public static Component displayName(ResourceLocation type) {
        var names = names(type);
        return Component.literal(names.isEmpty() ? type.toString() : names.getFirst());
    }

    /** Distinct workstation IDs in the canonical order used by pattern search. */
    public static ObjectList<ResourceLocation> workstations(ResourceLocation type) {
        var ids = new ObjectLinkedOpenHashSet<ResourceLocation>();
        for (var viewer : ORDER) {
            var current = viewer.binding;
            if (current == null) continue;
            try {
                ids.addAll(current.workstations.apply(type));
            } catch (RuntimeException failure) {
                Data_Energistics.LOGGER.error("Failed to resolve {} workstations for {}", viewer, type, failure);
            }
        }
        var ordered = new ObjectArrayList<>(ids);
        ordered.sort(Comparator.comparing(ResourceLocation::toString));
        return ObjectLists.unmodifiable(ordered);
    }

    private record Binding(CraftingPlanIngredientViewer ingredients, Function<ResourceLocation, List<Component>> names,
                           Function<ResourceLocation, List<ResourceLocation>> workstations) {}
}
