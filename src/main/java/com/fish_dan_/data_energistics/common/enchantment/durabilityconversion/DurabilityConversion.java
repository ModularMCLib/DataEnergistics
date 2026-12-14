package com.fish_dan_.data_energistics.common.enchantment.durabilityconversion;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;

import appeng.api.implementations.items.IAEItemPowerStorage;

import net.minecraft.core.Holder;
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
        var item = stack.getItem();
        return stack.isDamageableItem() && stack.getMaxDamage() > 0 &&
                !(item instanceof ArmorItem || item instanceof ElytraItem || item instanceof IAEItemPowerStorage);
    }

    public static boolean isActive(ItemStack stack) {
        return conversionRate(stack) != 0;
    }

    static int conversionRate(ItemStack stack) {
        return canConvert(stack) ? conversionRate(stack.getTagEnchantments()) : 0;
    }

    private static int conversionRate(ItemEnchantments enchantments) {
        for (var entry : enchantments.entrySet()) {
            if (entry.getKey().is(KEY) && entry.getIntValue() > 0) return 5 * (entry.getIntValue() + 1);
        }
        return 0;
    }

    static double charge(ItemStack stack, int rate) {
        return charge(stack, rate, (double) stack.getMaxDamage() * rate);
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
        return rate == 0 ? 0 : (double) stack.getMaxDamage() * rate;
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
        double capacity = (double) stack.getMaxDamage() * rate;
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
        if (!canConvert(stack)) return;
        int oldRate = conversionRate(previous);
        int newRate = conversionRate(stack.getTagEnchantments());
        if (oldRate == newRate) return;
        if (oldRate == 0) {
            setCharge(stack, charge(stack, newRate));
            stack.setDamageValue(0);
        } else if (newRate == 0) {
            int remaining = (int) (charge(stack, oldRate) / oldRate);
            stack.remove(DEDataComponents.DURABILITY_CONVERSION_CHARGE.get());
            stack.setDamageValue(stack.getMaxDamage() - remaining);
        } else {
            setCharge(stack, charge(stack, oldRate) * newRate / oldRate);
        }
    }
}
