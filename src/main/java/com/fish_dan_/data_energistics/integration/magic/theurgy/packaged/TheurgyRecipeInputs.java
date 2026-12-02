package com.fish_dan_.data_energistics.integration.magic.theurgy.packaged;

import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedIngredientAssignment;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedIngredientAssignment.CountedSlot;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import com.klikli_dev.theurgy.content.recipe.AccumulationRecipe;
import com.klikli_dev.theurgy.content.recipe.CalcinationRecipe;
import com.klikli_dev.theurgy.content.recipe.DigestionRecipe;
import com.klikli_dev.theurgy.content.recipe.DistillationRecipe;
import com.klikli_dev.theurgy.content.recipe.FermentationRecipe;
import com.klikli_dev.theurgy.content.recipe.IncubationRecipe;
import com.klikli_dev.theurgy.content.recipe.LiquefactionRecipe;
import com.klikli_dev.theurgy.content.recipe.ReformationRecipe;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
record TheurgyRecipeInputs(ObjectList<ItemStack> items, FluidStack fluid, GenericStack product) {

    static ObjectList<CountedSlot> slots(Recipe<?> recipe, boolean includeTemplate) {
        var slots = new ObjectArrayList<CountedSlot>();
        switch (recipe) {
            case CalcinationRecipe calcination -> slots.add(counted(calcination.sizedIngredient()));
            case DistillationRecipe distillation -> slots.add(counted(distillation.getIngredient()));
            case LiquefactionRecipe liquefaction -> slots.add(single(liquefaction.getIngredient()));
            case FermentationRecipe fermentation -> {
                for (var ingredient : fermentation.getIngredients()) slots.add(single(ingredient));
            }
            case DigestionRecipe digestion -> {
                for (var ingredient : digestion.getSizedIngredients()) slots.add(counted(ingredient));
            }
            case IncubationRecipe incubation -> {
                slots.add(single(incubation.getMercury()));
                slots.add(single(incubation.getSalt()));
                slots.add(single(incubation.getSulfur()));
            }
            case AccumulationRecipe accumulation -> {
                var solute = accumulation.getSolute();
                if (solute != null) slots.add(single(solute));
            }
            case ReformationRecipe reformation -> {
                for (var source : reformation.getSources()) slots.add(counted(source));
                if (includeTemplate) slots.add(single(reformation.getTarget()));
            }
            default -> throw new IllegalArgumentException("Unsupported Theurgy recipe " + recipe.getType());
        }
        return slots;
    }

    static @Nullable TheurgyRecipeInputs match(Recipe<?> recipe, KeyCounter[] inputs, HolderLookup.Provider registries) {
        var itemCounts = new KeyCounter();
        var fluid = FluidStack.EMPTY;
        var required = fluidIngredient(recipe);
        for (var group : inputs) {
            for (var entry : group) {
                var key = entry.getKey();
                long count = entry.getLongValue();
                if (count <= 0 || count > Integer.MAX_VALUE) return null;
                if (key instanceof AEItemKey) {
                    itemCounts.add(key, count);
                } else if (key instanceof AEFluidKey fluidKey && required != null) {
                    if (!fluid.isEmpty() && !fluidKey.equals(AEFluidKey.of(fluid))) return null;
                    long combined = count + fluid.getAmount();
                    if (combined > required.amount()) return null;
                    fluid = fluidKey.toStack((int) combined);
                } else {
                    return null;
                }
            }
        }
        if (required != null && (fluid.getAmount() != required.amount() || !required.test(fluid))) return null;

        var items = PackagedIngredientAssignment.matchCounted(slots(recipe, true), itemCounts);
        if (items == null) return null;
        if (recipe instanceof AccumulationRecipe accumulation) {
            var output = accumulation.getResult();
            return output.isEmpty() ? null : new TheurgyRecipeInputs(items, fluid,
                    new GenericStack(AEFluidKey.of(output), output.getAmount()));
        }

        var result = recipe.getResultItem(registries).copy();
        if (result.isEmpty()) return null;
        if (recipe instanceof ReformationRecipe) result.applyComponents(items.getLast().getComponents());
        return new TheurgyRecipeInputs(items, fluid, new GenericStack(AEItemKey.of(result), result.getCount()));
    }

    private static @Nullable SizedFluidIngredient fluidIngredient(Recipe<?> recipe) {
        return switch (recipe) {
            case LiquefactionRecipe liquefaction -> liquefaction.getSolvent();
            case FermentationRecipe fermentation -> fermentation.getFluid();
            case DigestionRecipe digestion -> digestion.getFluid();
            case AccumulationRecipe accumulation -> accumulation.getEvaporant();
            default -> null;
        };
    }

    private static CountedSlot single(Ingredient ingredient) {
        return new CountedSlot(ingredient, 1);
    }

    private static CountedSlot counted(SizedIngredient ingredient) {
        return new CountedSlot(ingredient::test, ingredient.count());
    }
}
