package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;

import appeng.api.crafting.IPatternDetails;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.KeyCounter;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Common pattern contract for the two native crucible-recipe machines. */
@NullMarked
abstract class CrucibleRecipeAdapter extends ThaumaturgeRecipeAuthorization implements PackagedMachineAdapter {

    static final ResourceLocation TYPE = Data_Energistics.id("thaumaturge:crucible");

    @Override
    public final ObjectSet<ResourceLocation> recipeTypes() {
        return ObjectSet.of(TYPE);
    }

    @Override
    public final @Nullable ItemStack completeEncoding(ServerLevel level, ResourceLocation recipeId, ItemStack pattern) {
        var holder = level.getRecipeManager().byKey(recipeId).orElse(null);
        var processing = pattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (holder == null || !(holder.value() instanceof CrucibleRecipe) || processing == null) return null;
        var filtered = ThaumaturgePackagedStacks.withoutSupplyResources(processing);
        return filtered == null ? null : ThaumaturgePackagedStacks.withProcessing(pattern, filtered);
    }

    static @Nullable CompoundTag prepareRecipe(ServerLevel level, ResourceLocation recipeId, IPatternDetails pattern, KeyCounter[] inputs) {
        var holder = level.getRecipeManager().byKey(recipeId).orElse(null);
        if (holder == null || !(holder.value() instanceof CrucibleRecipe recipe)) return null;
        var items = ThaumaturgePackagedStacks.itemInputs(inputs);
        if (items == null) return null;
        var catalyst = ThaumaturgePackagedStacks.singleCatalyst(items, recipe.catalyst());
        var result = recipe.getResultItem(level.registryAccess());
        if (catalyst == null || !PackagedOutputMatching.matches(pattern, result, result.getCount())) return null;
        return ThaumaturgePackagedStacks.save(level, ObjectList.of(catalyst), result);
    }
}
