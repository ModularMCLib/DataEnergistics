package com.fish_dan_.data_energistics.integration.viewer.xei.recipe;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import appeng.api.storage.cells.IBasicCellItem;
import appeng.block.networking.EnergyCellBlockItem;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;

/** Vanilla anvil recipes shown for AE energy and storage cells in both viewers. */
public record ExpansionAnvilRecipeView(ResourceLocation id, Item item, Holder<Enchantment> enchantment, int level) {

    private static final TagKey<Item> AE_ENERGY_CELLS = TagKey.create(Registries.ITEM, Data_Energistics.id("enchantable/ae_energy_cells"));

    public static ObjectList<ExpansionAnvilRecipeView> fromRegistry(Registry<Enchantment> enchantments) {
        var expansion = enchantments.getHolder(ExpansionEnchantment.KEY).orElse(null);
        if (expansion == null) return ObjectImmutableList.of();

        var recipes = new ObjectArrayList<ExpansionAnvilRecipeView>();
        for (var item : BuiltInRegistries.ITEM) {
            if (!(item instanceof EnergyCellBlockItem || item instanceof IBasicCellItem || ExpansionEnchantment.isStorageMatrix(item))) continue;
            var stack = item.getDefaultInstance();
            if (!isExpansionCell(stack) || !stack.supportsEnchantment(expansion)) continue;

            var itemId = BuiltInRegistries.ITEM.getKey(item);
            String path = "anvil/expansion/" + itemId.getNamespace() + "/" + itemId.getPath() + "/";
            for (int level = expansion.value().getMinLevel(); level <= expansion.value().getMaxLevel(); level++) {
                recipes.add(new ExpansionAnvilRecipeView(Data_Energistics.id(path + level), item, expansion, level));
            }
        }
        return new ObjectImmutableList<>(recipes);
    }

    public static boolean isEnergyCell(ItemStack stack) {
        return stack.getItem() instanceof EnergyCellBlockItem && stack.is(AE_ENERGY_CELLS);
    }

    public static boolean isExpansionCell(ItemStack stack) {
        return isEnergyCell(stack) || ExpansionEnchantment.isBasicStorageCell(stack) || ExpansionEnchantment.isStorageMatrix(stack.getItem());
    }

    public static boolean isExpansionBook(ItemStack stack) {
        if (!stack.is(Items.ENCHANTED_BOOK)) return false;
        var enchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        return enchantments.size() == 1 && ExpansionEnchantment.level(enchantments) > 0;
    }

    public ItemStack baseInput() {
        return item.getDefaultInstance();
    }

    public ItemStack book() {
        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, level));
    }

    public ItemStack output() {
        var result = baseInput();
        result.enchant(enchantment, level);
        return result;
    }
}
