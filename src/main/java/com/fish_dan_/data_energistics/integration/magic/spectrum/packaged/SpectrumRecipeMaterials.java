package com.fish_dan_.data_energistics.integration.magic.spectrum.packaged;

import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedIngredientAssignment;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedIngredientAssignment.CountedSlot;
import com.fish_dan_.data_energistics.core.mixins.normal.de.dafuqs.spectrum.fusion.FusionShrineRecipeAccess;
import com.fish_dan_.data_energistics.core.mixins.normal.de.dafuqs.spectrum.recipe.SpectrumRecipeComponentsAccess;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;

import de.dafuqs.spectrum.api.recipe.IngredientStack;
import de.dafuqs.spectrum.blocks.pedestal.PedestalBlockEntity;
import de.dafuqs.spectrum.blocks.shooting_star.ShootingStarItem;
import de.dafuqs.spectrum.helpers.SpectrumEnchantmentHelper;
import de.dafuqs.spectrum.recipe.enchanter.EnchanterRecipe;
import de.dafuqs.spectrum.recipe.enchanter.EnchantmentUpgradeRecipe;
import de.dafuqs.spectrum.recipe.fusion_shrine.FusionShrineRecipe;
import de.dafuqs.spectrum.recipe.fusion_shrine.dynamic.ShootingStarHardeningRecipe;
import de.dafuqs.spectrum.recipe.pedestal.PedestalRecipe;
import de.dafuqs.spectrum.recipe.spirit_instiller.SpiritInstillerRecipe;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Resolves real ingredient slots and quantities without mutating the machine or assembling side-effectful recipes. */
@NullMarked
record SpectrumRecipeMaterials(IntList slots, ObjectList<ItemStack> items, ItemStack product, int experience, boolean overenchant) {

    static @Nullable SpectrumRecipeMaterials match(Recipe<?> recipe, KeyCounter inputs, HolderLookup.Provider registries) {
        if (recipe instanceof EnchantmentUpgradeRecipe upgrade) return matchUpgrade(upgrade, inputs);

        var positions = new IntArrayList();
        var ingredients = new ObjectArrayList<CountedSlot>();
        ItemStack product = recipe.getResultItem(registries).copy();
        if (product.isEmpty()) return null;
        int experience = 0;
        switch (recipe) {
            case PedestalRecipe pedestal -> {
                var declared = pedestal.getIngredientStacks();
                for (int index = 0; index < declared.size(); index++) {
                    int slot = pedestal.isShapeless() ? index : index % pedestal.getWidth() + 3 * (index / pedestal.getWidth());
                    add(positions, ingredients, slot, declared.get(index));
                }
                for (var powder : pedestal.getPowderInputs().entrySet()) {
                    if (powder.getValue() == 0) continue;
                    int slot = PedestalBlockEntity.getSlotForGemstonePowder(powder.getKey());
                    if (slot < 0) return null;
                    var item = PedestalBlockEntity.getGemstonePowderItemForSlot(slot);
                    positions.add(slot);
                    ingredients.add(new CountedSlot(stack -> stack.is(item), powder.getValue()));
                }
            }
            case FusionShrineRecipe fusion -> addAll(positions, ingredients, fusion.getIngredientStacks());
            case SpiritInstillerRecipe spirit -> addAll(positions, ingredients, spirit.getIngredientStacks());
            case EnchanterRecipe enchanter -> {
                experience = enchanter.getRequiredExperience();
                var declared = enchanter.getIngredients();
                for (int index = 0; index < declared.size(); index++) {
                    var ingredient = declared.get(index);
                    if (!ingredient.isEmpty()) {
                        positions.add(index);
                        ingredients.add(new CountedSlot(ingredient, 1));
                    }
                }
            }
            default -> throw new IllegalArgumentException("Unsupported Spectrum craft " + recipe.getType());
        }
        var items = PackagedIngredientAssignment.matchCounted(ingredients, inputs);
        if (items == null) return null;
        if (recipe instanceof ShootingStarHardeningRecipe) {
            for (var item : items) {
                if (item.getItem() instanceof ShootingStarItem) {
                    product = item.copyWithCount(1);
                    ShootingStarItem.setHardened(product);
                    break;
                }
            }
        } else if ((recipe instanceof FusionShrineRecipe fusion && ((FusionShrineRecipeAccess) fusion).dataEnergistics$copiesComponents()) || (recipe instanceof EnchanterRecipe enchanter && enchanter.copyComponents()) || (recipe instanceof SpiritInstillerRecipe spirit && spirit.copyComponents())) {
            product = SpectrumRecipeComponentsAccess.dataEnergistics$copyComponents(product, items.getFirst());
        }
        return new SpectrumRecipeMaterials(positions, items, product, experience, false);
    }

    private static @Nullable SpectrumRecipeMaterials matchUpgrade(EnchantmentUpgradeRecipe upgrade, KeyCounter inputs) {
        for (var entry : inputs) {
            if (!(entry.getKey() instanceof AEItemKey key)) continue;
            var book = key.toStack();
            int level = sourceLevel(upgrade, book);
            if (level <= 0 || level >= upgrade.getLevelCap()) continue;

            var positions = new IntArrayList(9);
            var requirements = new ObjectArrayList<CountedSlot>(9);
            positions.add(0);
            requirements.add(new CountedSlot(stack -> ItemStack.isSameItemSameComponents(book, stack), 1));
            var data = upgrade.getForSourceLevel(level);
            for (int slot = 1; slot <= 8; slot++) {
                positions.add(slot);
                requirements.add(new CountedSlot(data.ingredient(), data.countPerBowl()));
            }
            var items = PackagedIngredientAssignment.matchCounted(requirements, inputs);
            if (items != null) {
                var result = SpectrumEnchantmentHelper.addOrUpgradeEnchantment(book.copy(), upgrade.getEnchantment(), level + 1, false, true).getB();
                return new SpectrumRecipeMaterials(positions, items, result, data.experience(), !upgrade.isInNormalRange(level));
            }
        }
        return null;
    }

    static int sourceLevel(EnchantmentUpgradeRecipe recipe, ItemStack stack) {
        if (!stack.is(Items.ENCHANTED_BOOK)) return 0;
        var enchantments = stack.get(DataComponents.STORED_ENCHANTMENTS);
        return enchantments == null ? 0 : enchantments.getLevel(recipe.getEnchantment());
    }

    private static void addAll(IntList slots, ObjectList<CountedSlot> counted, List<IngredientStack> stacks) {
        for (int index = 0; index < stacks.size(); index++) add(slots, counted, index, stacks.get(index));
    }

    private static void add(IntList slots, ObjectList<CountedSlot> counted, int slot, IngredientStack ingredient) {
        if (!ingredient.isEmpty()) {
            slots.add(slot);
            counted.add(new CountedSlot(ingredient::test, ingredient.getCount()));
        }
    }
}
