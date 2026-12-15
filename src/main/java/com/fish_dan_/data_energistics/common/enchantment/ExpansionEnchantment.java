package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.item.carrier.RadixContainmentSphereItem;
import com.fish_dan_.data_energistics.common.item.powered.MatterConvergingCrossbowItem;
import com.fish_dan_.data_energistics.common.item.powered.PoweredEnergyItem;
import com.fish_dan_.data_energistics.integration.ae.neoecoae.storage.MatrixExpansion;

import appeng.api.ids.AEComponents;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.storage.cells.IBasicCellItem;
import appeng.items.tools.powered.powersink.AEBasePoweredItem;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ExpansionEnchantment {

    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("expansion"));
    public static final TagKey<Item> SUPPORTED_ITEMS = TagKey.create(Registries.ITEM, Data_Energistics.id("enchantable/expansion"));
    public static final String LEVEL_TAG = "data_energistics:expansion_level";

    private ExpansionEnchantment() {}

    public static boolean isIncompatible(Holder<Enchantment> first, Holder<Enchantment> second) {
        return first.is(KEY) && second.is(Enchantments.UNBREAKING) || second.is(KEY) && first.is(Enchantments.UNBREAKING);
    }

    public static int level(ItemStack stack) {
        int level = level(stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        return level > 0 && supports(stack) ? level : 0;
    }

    public static int level(ItemEnchantments enchantments) {
        for (var entry : enchantments.entrySet()) {
            if (entry.getKey().is(KEY)) return Math.max(0, Math.min(entry.getIntValue(), Enchantment.MAX_LEVEL));
        }
        return 0;
    }

    public static boolean supports(ItemStack stack) {
        var item = stack.getItem();
        return stack.is(SUPPORTED_ITEMS) || isAeTool(item) || item instanceof ExpansionToolCapacity ||
                isBasicStorageCell(stack) || isStorageMatrix(item) || stack.isDamageableItem() && stack.getMaxDamage() > 0 ||
                isComponentTool(stack) && stack.getCapability(Capabilities.EnergyStorage.ITEM) instanceof ComponentEnergyStorage;
    }

    /** Avoid querying the capability from inside the storage itself, especially on AE-to-FE bridges. */
    public static boolean isComponentTool(ItemStack stack) {
        return !stack.isEmpty() && stack.getMaxStackSize() == 1 && !(stack.getItem() instanceof BlockItem ||
                stack.getItem() instanceof IAEItemPowerStorage || stack.getItem() instanceof ExpansionToolCapacity);
    }

    private static boolean isAeTool(Item item) {
        return item instanceof AEBasePoweredItem || item instanceof PoweredEnergyItem ||
                item instanceof RadixContainmentSphereItem || item instanceof MatterConvergingCrossbowItem;
    }

    /** Called after replacing enchantments, when the new capacity can already be queried. */
    public static void onEnchantmentsChanged(ItemStack stack, ItemEnchantments previous) {
        if (level(previous) <= level(stack.getTagEnchantments())) return;
        if (isAeTool(stack.getItem()) && stack.getItem() instanceof IAEItemPowerStorage storage) {
            double capacity = storage.getAEMaxPower(stack);
            if (stack.getOrDefault(AEComponents.STORED_ENERGY, 0.0) > capacity) stack.set(AEComponents.STORED_ENERGY, capacity);
        } else if (stack.getItem() instanceof ExpansionToolCapacity tool) {
            tool.dataEnergistics$clampEnergy(stack);
        } else if (isComponentTool(stack) && stack.getCapability(Capabilities.EnergyStorage.ITEM) instanceof ExpansionToolCapacity component) {
            component.dataEnergistics$clampEnergy(stack);
        }
    }

    public static boolean isStorageMatrix(Item item) {
        return Data_Energistics.MOD.NEO_ECO_AE.isLoaded() && MatrixExpansion.hasFiniteCapacity(item);
    }

    public static boolean isBasicStorageCell(ItemStack stack) {
        return stack.getItem() instanceof IBasicCellItem cell && cell.isStorageCell(stack) && cell.getBytes(stack) > 0;
    }

    public static double aeCapacity(double capacity, int level) {
        return capacity * (1.0D + 1.2D * level);
    }

    /** Scales AE storage bytes by 120% per level and rounds to the nearest valid eight-byte capacity. */
    public static long aeStorageBytes(long bytes, int level) {
        if (bytes <= 0 || level <= 0) return bytes;
        // One group of five bytes becomes (5 + 6 * level) bytes. Split before scaling large addon inventories.
        long numerator = 5L + 6L * level;
        long groups = bytes / 40;
        long remainder = (bytes % 40 * numerator + 20) / 40;
        long maximum = Long.MAX_VALUE / 8;
        if (groups > (maximum - remainder) / numerator) return maximum * 8;
        return Math.max(bytes, (groups * numerator + remainder) * 8);
    }

    /** Only the standard type budget grows. Smaller, specialized limits stay fixed. */
    public static int aeStorageTypes(int types, int level) {
        return types >= 63 && level > 0 ? 63 * (5 + 6 * level) / 5 : types;
    }

    /** Both tank families gain 200% per level, limited by their native integer range. */
    public static int fluidCapacity(int capacity, int level) {
        return (int) Math.min(Integer.MAX_VALUE, tankCapacity(capacity, level));
    }

    public static long tankCapacity(long capacity, int level) {
        if (capacity <= 0 || level <= 0) return capacity;
        long multiplier = 1L + 2L * level;
        return capacity > Long.MAX_VALUE / multiplier ? Long.MAX_VALUE : capacity * multiplier;
    }

    /** Uses integer arithmetic and saturates at the native long limit. */
    public static long feCapacity(long capacity, int level) {
        return expandedFeAmount(capacity, level);
    }

    /** Scales an FE insertion or extraction rate by the expansion level. */
    public static long feTransferRate(long rate, int level) {
        return expandedFeAmount(rate, level);
    }

    private static long expandedFeAmount(long amount, int level) {
        int numerator = 10 + 24 * level;
        long whole = amount / 10;
        long remainder = amount % 10 * numerator / 10;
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
