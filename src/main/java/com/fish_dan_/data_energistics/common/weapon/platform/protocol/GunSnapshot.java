package com.fish_dan_.data_energistics.common.weapon.platform.protocol;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunAmmunition;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunState;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.WeaponPlatformInventory;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record GunSnapshot(int slot, ItemStack item, GunForm form, GunConfiguration settings, double heat, boolean overheated,
                          GunAmmunition actualAmmunition, int target, GunState state, int flight, Vec3 origin, Vec3 destination) {

    public static final Codec<GunSnapshot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, WeaponPlatformInventory.CHIP_SLOT - 1).fieldOf("slot").forGetter(GunSnapshot::slot),
            ItemStack.CODEC.fieldOf("item").forGetter(GunSnapshot::item),
            Codec.doubleRange(0, 100).fieldOf("heat").forGetter(GunSnapshot::heat),
            Codec.BOOL.fieldOf("overheated").forGetter(GunSnapshot::overheated),
            GunAmmunition.CODEC.fieldOf("actual").forGetter(GunSnapshot::actualAmmunition),
            Codec.INT.fieldOf("target").forGetter(GunSnapshot::target),
            GunState.CODEC.fieldOf("state").forGetter(GunSnapshot::state),
            Codec.INT.fieldOf("flight").forGetter(GunSnapshot::flight),
            Vec3.CODEC.fieldOf("origin").forGetter(GunSnapshot::origin),
            Vec3.CODEC.fieldOf("destination").forGetter(GunSnapshot::destination)).apply(instance, GunSnapshot::capture));

    /** Resolve the current item's components once for all HUD and menu consumers, including after a slot swap. */
    static GunSnapshot capture(int slot, ItemStack item, double heat, boolean overheated, GunAmmunition actual,
                               int target, GunState state, int flight, Vec3 origin, Vec3 destination) {
        return new GunSnapshot(slot, item, GunForm.of(item), item.getOrDefault(DEDataComponents.GUN_SETTINGS, GunConfiguration.DEFAULT),
                heat, overheated, actual, target, state, flight, origin, destination);
    }
}
