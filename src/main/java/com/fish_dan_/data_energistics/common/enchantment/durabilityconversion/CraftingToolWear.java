package com.fish_dan_.data_energistics.common.enchantment.durabilityconversion;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.function.Function;
import java.util.function.IntPredicate;

/** Evaluates recipe remainders on copies so preview and execution use the same tool wear. */
@NullMarked
public final class CraftingToolWear {

    private static final ThreadLocal<Reference2ObjectOpenHashMap<ItemStack, WearTrace>> READING_WEAR = new ThreadLocal<>();

    private CraftingToolWear() {}

    public record Remainders(NonNullList<ItemStack> items, boolean affordable) {}

    /** The ordinary durability hook leaves damage observable on the recipe's private tool copies. */
    public static boolean isReadingWear(ItemStack stack) {
        var tracked = READING_WEAR.get();
        return tracked != null && tracked.containsKey(stack);
    }

    public static void copyToolTrace(ItemStack stack, ItemStack copy) {
        var tracked = READING_WEAR.get();
        if (tracked == null || copy.isEmpty()) return;
        var trace = tracked.get(stack);
        if (trace != null) tracked.put(copy, trace);
    }

    public static void recordDamage(ItemStack stack, int damage) {
        var tracked = READING_WEAR.get();
        if (tracked == null) return;
        var trace = tracked.get(stack);
        if (trace != null) trace.requestedDamage = Math.max(trace.requestedDamage, damage);
    }

    public static boolean canCraft(CraftingInput input, Function<CraftingInput, NonNullList<ItemStack>> nativeRemainders) {
        return input.items().stream().noneMatch(DurabilityConversion::isActive) ||
                evaluate(input, nativeRemainders, slot -> true).affordable();
    }

    public static NonNullList<ItemStack> remainders(CraftingInput input, Function<CraftingInput, NonNullList<ItemStack>> nativeRemainders) {
        return evaluate(input, nativeRemainders, slot -> true).items();
    }

    /** The predicate selects slots whose frozen execution contract allows conversion. */
    public static Remainders evaluate(CraftingInput input, Function<CraftingInput, NonNullList<ItemStack>> nativeRemainders,
                                      IntPredicate converts) {
        if (READING_WEAR.get() != null || input.items().stream().noneMatch(DurabilityConversion::isActive)) {
            return new Remainders(nativeRemainders.apply(input), true);
        }
        var copies = new ArrayList<ItemStack>(input.size());
        input.items().forEach(stack -> copies.add(stack.copy()));
        var copiedInput = CraftingInput.of(input.width(), input.height(), copies);
        var tracked = new Reference2ObjectOpenHashMap<ItemStack, WearTrace>();
        for (ItemStack copy : copies) {
            if (DurabilityConversion.isActive(copy)) tracked.put(copy, new WearTrace());
        }
        NonNullList<ItemStack> remaining;
        READING_WEAR.set(tracked);
        try {
            remaining = nativeRemainders.apply(copiedInput);
        } finally {
            READING_WEAR.remove();
        }
        boolean affordable = true;
        for (int slot = 0; slot < Math.min(input.size(), remaining.size()); slot++) {
            if (!converts.test(slot)) continue;
            var used = copies.get(slot);
            var trace = tracked.get(used);
            if (trace == null) continue;
            var converted = convert(input.getItem(slot), used, remaining.get(slot), trace);
            remaining.set(slot, converted.remainder());
            affordable &= converted.affordable();
        }
        return new Remainders(remaining, affordable);
    }

    /** Also covers callers that ask NeoForge for a single item's crafting remainder. */
    public static ItemStack itemRemainder(ItemStack tool, Function<ItemStack, ItemStack> nativeRemainder) {
        if (READING_WEAR.get() != null || !DurabilityConversion.isActive(tool)) return nativeRemainder.apply(tool);
        var copy = tool.copy();
        var tracked = new Reference2ObjectOpenHashMap<ItemStack, WearTrace>();
        var trace = new WearTrace();
        tracked.put(copy, trace);
        ItemStack remainder;
        READING_WEAR.set(tracked);
        try {
            remainder = nativeRemainder.apply(copy);
        } finally {
            READING_WEAR.remove();
        }
        return convert(tool, copy, remainder, trace).remainder();
    }

    private static Conversion convert(ItemStack tool, ItemStack used, ItemStack remainder, WearTrace trace) {
        int damage = tool.getDamageValue();
        int breakDamage = tool.getMaxDamage();
        ItemStack result;
        int wear;
        if (remainder.is(tool.getItem()) && remainder.getCount() == 1 && DurabilityConversion.isActive(remainder)) {
            int remainingDamage = remainder.getDamageValue();
            wear = (remainingDamage >= breakDamage ? Math.max(remainingDamage, trace.requestedDamage) : remainingDamage) - damage;
            result = remainder;
        } else if (remainder.isEmpty() && Math.max(used.getDamageValue(), trace.requestedDamage) >= breakDamage) {
            // Direct damage changes can clamp at max durability or discard the damaged remainder.
            wear = Math.max(used.getDamageValue(), trace.requestedDamage) - damage;
            result = tool.copyWithCount(1);
        } else {
            return new Conversion(remainder, true);
        }
        if (wear <= 0) return new Conversion(remainder, true);
        double charge = DurabilityConversion.storedCharge(tool);
        double cost = DurabilityConversion.chargeCost(wear);
        if (charge < cost) return new Conversion(remainder, false);
        result.setDamageValue(damage);
        DurabilityConversion.setCharge(result, charge - cost);
        return new Conversion(result, true);
    }

    private record Conversion(ItemStack remainder, boolean affordable) {}

    private static final class WearTrace {

        private int requestedDamage;
    }
}
