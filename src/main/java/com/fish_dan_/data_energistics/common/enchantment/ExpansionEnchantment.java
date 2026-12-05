package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.anvil.enchantment.DigitalAnvilCalculation;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ExpansionEnchantment {

    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("expansion"));
    public static final TagKey<Item> SUPPORTED_ITEMS = TagKey.create(Registries.ITEM, Data_Energistics.id("enchantable/expansion"));
    public static final String LEVEL_TAG = "data_energistics:expansion_level";

    private ExpansionEnchantment() {}

    /** Bounds levels from block data to the range supported by the digital anvil and item enchantments. */
    public static int normalizeLevel(int level) {
        return Math.clamp(level, 0, DigitalAnvilCalculation.MAX_LEVEL);
    }

    public static int level(ItemStack stack) {
        return stack.is(SUPPORTED_ITEMS) ? level(stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)) : 0;
    }

    public static int level(ItemEnchantments enchantments) {
        for (var entry : enchantments.entrySet()) {
            if (entry.getKey().is(KEY)) return entry.getIntValue();
        }
        return 0;
    }

    public static double aeCapacity(double capacity, int level) {
        return capacity * (1.0D + 0.15D * level);
    }

    /** Uses integer arithmetic and saturates at the native long limit. */
    public static long feCapacity(long capacity, int level) {
        int numerator = 10 + 3 * level;
        long whole = capacity / 10;
        long remainder = capacity % 10 * numerator / 10;
        if (whole > (Long.MAX_VALUE - remainder) / numerator) return Long.MAX_VALUE;
        return whole * numerator + remainder;
    }

    public static ItemEnchantments withLevel(ItemEnchantments existing, HolderLookup.Provider registries, int level) {
        var enchantments = new ItemEnchantments.Mutable(existing);
        registries.lookupOrThrow(Registries.ENCHANTMENT).get(KEY)
                .ifPresent(expansion -> enchantments.set(expansion, level));
        return enchantments.toImmutable();
    }
}
