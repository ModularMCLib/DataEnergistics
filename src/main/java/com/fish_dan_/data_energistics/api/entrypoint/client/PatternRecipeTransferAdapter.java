package com.fish_dan_.data_energistics.api.entrypoint.client;

import appeng.api.stacks.GenericStack;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

/**
 * Describes native recipe data that JEI and EMI cannot transfer on their own. Each callback runs on the client
 * thread and returns {@code null} for other recipes. Slot lists must be read-only and use native quantities.
 */
public interface PatternRecipeTransferAdapter {

    /** Returns a stable recipe ID for a custom viewer entry, optionally using the current level's registries. */
    default @Nullable ResourceLocation recipeId(Object recipe, @Nullable RegistryAccess registries) {
        return null;
    }

    /** Returns real slot inputs in order, or null to use the viewer's inputs. */
    default @Nullable ObjectList<ObjectList<GenericStack>> itemInputs(Object recipe) {
        return null;
    }

    /** Supplies a native output sample when the viewer displays a different one. */
    default @Nullable GenericStack output(Object recipe, RegistryAccess registries) {
        return null;
    }

    /** Supplies one craft's exact processing slots when ingredient order or distinct repeated inputs matter. */
    default @Nullable OrderedRecipe orderedRecipe(Object recipe) {
        return null;
    }

    /** The slots of one logical craft, in transfer order. Each list contains non-null stacks. */
    record OrderedRecipe(ObjectList<GenericStack> inputs, ObjectList<GenericStack> outputs) {}
}
