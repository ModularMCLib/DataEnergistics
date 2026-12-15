package com.fish_dan_.data_energistics.common.enchantment.durabilityconversion;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;

import appeng.api.implementations.items.IAEItemPowerStorage;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import org.jspecify.annotations.Nullable;

import java.util.function.IntSupplier;

public final class DurabilityConversion {

    private static final int AE_PER_WEAR = 10;
    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("durability_conversion"));
    public static final TagKey<Item> SUPPORTED_ITEMS = TagKey.create(Registries.ITEM, Data_Energistics.id("enchantable/durability_conversion"));

    private DurabilityConversion() {}

    public static boolean isIncompatible(Holder<Enchantment> first, Holder<Enchantment> second) {
        return first.is(KEY) && second.is(Enchantments.UNBREAKING) || second.is(KEY) && first.is(Enchantments.UNBREAKING);
    }

    public static boolean canConvert(ItemStack stack) {
        return supportsConversion(stack.getItem()) && stack.isDamageableItem() && stack.getMaxDamage() > 0;
    }

    private static boolean supportsConversion(Item item) {
        return !(item instanceof ArmorItem || item instanceof ElytraItem || item instanceof IAEItemPowerStorage);
    }

    /** Called inside getMaxDamage. Never query the stack's maximum or capabilities from here. */
    public static int expandedDurability(ItemStack stack, int maximum) {
        if (maximum <= 0) return maximum;
        var enchantments = stack.getTagEnchantments();
        int level = ExpansionEnchantment.level(enchantments);
        // getMaxDamage is called during mod initialization, before other mods' durability components are bound.
        if (level == 0 || !stack.isDamageableItem()) return maximum;
        if (supportsConversion(stack.getItem()) && conversionRate(enchantments) != 0) return maximum;
        return durability(maximum, level);
    }

    private static int durability(int maximum, int level) {
        return (int) Math.min(Integer.MAX_VALUE, maximum * (1L + level));
    }

    public static boolean isActive(ItemStack stack) {
        return conversionRate(stack) != 0;
    }

    static int conversionRate(ItemStack stack) {
        int rate = conversionRate(stack.getTagEnchantments());
        return rate != 0 && canConvert(stack) ? rate : 0;
    }

    private static int conversionRate(ItemEnchantments enchantments) {
        for (var entry : enchantments.entrySet()) {
            if (entry.getKey().is(KEY) && entry.getIntValue() > 0) return 5 * (entry.getIntValue() + 1);
        }
        return 0;
    }

    static double charge(ItemStack stack, int rate) {
        return charge(stack, rate, chargeCapacity(stack, rate));
    }

    static double charge(ItemStack stack, int rate, double maximum) {
        Double stored = stack.get(DEDataComponents.DURABILITY_CONVERSION_CHARGE.get());
        if (stored == null) {
            return Math.clamp(maximum - (double) stack.getDamageValue() * rate, 0, maximum);
        }
        return Double.isFinite(stored) ? Math.clamp(stored, 0, maximum) : 0;
    }

    static void setCharge(ItemStack stack, double charge) {
        stack.set(DEDataComponents.DURABILITY_CONVERSION_CHARGE.get(), charge);
    }

    /** Current usable charge, including stacks that predate the explicit charge component. */
    public static double storedCharge(ItemStack stack) {
        int rate = conversionRate(stack);
        return rate == 0 ? 0 : charge(stack, rate);
    }

    /** Capacity of the physical stack at its current enchantment level. */
    public static double chargeCapacity(ItemStack stack) {
        int rate = conversionRate(stack);
        return rate == 0 ? 0 : chargeCapacity(stack, rate);
    }

    static double chargeCapacity(ItemStack stack, int rate) {
        return ExpansionEnchantment.aeCapacity((double) stack.getMaxDamage() * rate, ExpansionEnchantment.level(stack.getTagEnchantments()));
    }

    /** Energy cost of the declared durability loss, in AE. */
    public static double chargeCost(long wear) {
        return (double) wear * AE_PER_WEAR;
    }

    public static boolean preventsUse(ItemStack stack, @Nullable LivingEntity user, int durability) {
        int rate = requiredChargeRate(stack, user);
        return rate != 0 && charge(stack, rate) < chargeCost(durability);
    }

    public static boolean preventsUse(ItemStack stack, @Nullable LivingEntity user, IntSupplier durability) {
        int rate = requiredChargeRate(stack, user);
        return rate != 0 && charge(stack, rate) < chargeCost(durability.getAsInt());
    }

    private static int requiredChargeRate(ItemStack stack, @Nullable LivingEntity user) {
        return user != null && user.hasInfiniteMaterials() ? 0 : conversionRate(stack);
    }

    public static int energyBarWidth(ItemStack stack) {
        int rate = conversionRate(stack);
        if (rate == 0) return -1;
        double capacity = chargeCapacity(stack, rate);
        return (int) Math.round(13 * charge(stack, rate, capacity) / capacity);
    }

    /** Called after NeoForge's item damage hook and vanilla's durability enchantments. */
    public static int replaceWear(ItemStack stack, int wear) {
        int rate = conversionRate(stack);
        if (rate == 0) return wear;
        if (wear > 0) setCharge(stack, Math.max(0, charge(stack, rate) - chargeCost(wear)));
        return 0;
    }

    public static void onEnchantmentsChanged(ItemStack stack, ItemEnchantments previous) {
        var current = stack.getTagEnchantments();
        boolean convertible = supportsConversion(stack.getItem());
        int oldRate = convertible ? conversionRate(previous) : 0;
        int newRate = convertible ? conversionRate(current) : 0;
        int oldLevel = ExpansionEnchantment.level(previous);
        int newLevel = ExpansionEnchantment.level(current);
        if (oldRate == newRate && oldLevel == newLevel) return;
        if (!stack.isDamageableItem()) return;

        // The new enchantments are already installed. Read the item's native maximum and the unclipped old damage.
        int base = stack.getItem().getMaxDamage(stack);
        if (base <= 0) return;
        if (oldRate == 0) {
            int oldMax = durability(base, oldLevel);
            int damage = Math.clamp(stack.getOrDefault(DataComponents.DAMAGE, 0), 0, oldMax);
            if (newRate == 0) {
                int newMax = durability(base, newLevel);
                // Round toward more wear to prevent repeated upgrades from repairing.
                stack.setDamageValue((int) Math.ceilDiv((long) damage * newMax, oldMax));
                return;
            }
            double maximum = chargeCapacity(stack, newRate);
            setCharge(stack, maximum * (oldMax - damage) / oldMax);
            stack.setDamageValue(0);
            return;
        }

        double oldCapacity = ExpansionEnchantment.aeCapacity((double) base * oldRate, oldLevel);
        double stored = charge(stack, oldRate, oldCapacity);
        if (newRate == 0) {
            int newMax = stack.getMaxDamage();
            int remaining = (int) (stored * newMax / oldCapacity);
            stack.remove(DEDataComponents.DURABILITY_CONVERSION_CHARGE.get());
            stack.setDamageValue(newMax - remaining);
        } else {
            // Changing expansion alone adds headroom, never free charge.
            setCharge(stack, Math.min(chargeCapacity(stack, newRate), stored * newRate / oldRate));
        }
    }
}
