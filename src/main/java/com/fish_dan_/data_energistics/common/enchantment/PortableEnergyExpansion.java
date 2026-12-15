package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;

import appeng.api.implementations.items.IAEItemPowerStorage;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

@NullMarked
public final class PortableEnergyExpansion {

    private static final TagKey<Item> FE_STORAGE_BLOCKS = TagKey.create(Registries.ITEM, Data_Energistics.id("enchantable/fe_storage_blocks"));

    private PortableEnergyExpansion() {}

    private static boolean isPortable(ItemStack stack) {
        if (stack.isEmpty() || stack.getCount() != 1) return false;
        var item = stack.getItem();
        return !(item instanceof IAEItemPowerStorage) && (!(item instanceof BlockItem) || stack.is(FE_STORAGE_BLOCKS));
    }

    static @Nullable ExpansionToolCapacity findStorage(ItemStack stack) {
        if (isPortable(stack) && stack.getCapability(Capabilities.EnergyStorage.ITEM) instanceof ExpansionToolCapacity storage &&
                storage.dataEnergistics$supportsExpansion(stack))
            return storage;
        return null;
    }

    /** Native storage calls this without probing the capability that supplies it. */
    public static int level(ItemStack stack) {
        int level = ExpansionEnchantment.level(stack.getTagEnchantments());
        return level > 0 && isPortable(stack) ? level : 0;
    }

    private static @Nullable ExpansionToolCapacity expandedStorage(ItemStack stack) {
        return ExpansionEnchantment.level(stack.getTagEnchantments()) > 0 ? findStorage(stack) : null;
    }

    public static void updateTooltip(ItemStack stack, List<Component> lines) {
        var storage = expandedStorage(stack);
        if (storage != null) storage.dataEnergistics$updateTooltip(lines);
    }

    public static int barWidth(ItemStack stack, int original) {
        var storage = expandedStorage(stack);
        return storage == null ? original : storage.dataEnergistics$barWidth(stack, original);
    }
}
