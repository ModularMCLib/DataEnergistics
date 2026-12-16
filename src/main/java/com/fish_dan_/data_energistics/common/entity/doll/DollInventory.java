package com.fish_dan_.data_energistics.common.entity.doll;

import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost.Behavior;
import com.fish_dan_.data_energistics.common.item.carrier.BiologyDataCarrierData;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;

public final class DollInventory extends SimpleContainer {

    public static final int CARRIER = 6;
    public static final int SIZE = 7;
    private static final EquipmentSlot[] EQUIPMENT = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.OFFHAND, EquipmentSlot.MAINHAND
    };

    public DollInventory() {
        super(SIZE);
    }

    public static EquipmentSlot equipment(int slot) {
        return EQUIPMENT[slot];
    }

    public static int displaySlot(EquipmentSlot equipment) {
        return switch (equipment) {
            case HEAD -> 0;
            case CHEST -> 1;
            case LEGS -> 2;
            case FEET -> 3;
            case OFFHAND -> 4;
            case MAINHAND -> 5;
            default -> -1;
        };
    }

    public static boolean accepts(int slot, ItemStack stack, LivingEntity viewer) {
        if (slot == CARRIER) return stack.is(DEItems.MOB_DATA_CARRIER.get());
        return slot >= 4 || stack.canEquip(equipment(slot), viewer);
    }

    public static boolean canActivate(ItemStack carrier) {
        return carrier.is(DEItems.MOB_DATA_CARRIER.get()) && BiologyDataCarrierData.isComplete(carrier);
    }

    public DollContents createContents(DollAppearance appearance, float health, Behavior behavior) {
        ItemStack[] copies = new ItemStack[SIZE];
        for (int slot = 0; slot < SIZE; slot++) copies[slot] = getItem(slot).copy();
        return new DollContents(appearance, health, new ObjectImmutableList<>(copies), behavior);
    }

    public void restore(ObjectList<ItemStack> slots) {
        for (int slot = 0; slot < SIZE; slot++) setItem(slot, slots.get(slot).copy());
    }
}
