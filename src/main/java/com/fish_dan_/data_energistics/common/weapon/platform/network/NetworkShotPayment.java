package com.fish_dan_.data_energistics.common.weapon.platform.network;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.terminal.player.connection.TerminalConnection;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunAmmunition;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.ShotRefund;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;

import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * One server-thread shot transaction; rejected transfers remain on the platform until their original network accepts
 * them.
 */
public final class NetworkShotPayment {

    private static final double ENERGY_EPSILON = 1e-7;

    private NetworkShotPayment() {}

    public static @Nullable GunAmmunition pay(ItemStack platform, TerminalConnection connection, int energyCost,
                                              GunAmmunition selected, boolean medical, Consumer<GunAmmunition> fire) {
        return pay(platform, connection, energyCost, selected, selected.amount, medical, fire);
    }

    /**
     * The caller supplies one trusted fixed resource cost; failed partial withdrawals retain the same refund journal.
     */
    public static @Nullable GunAmmunition pay(ItemStack platform, TerminalConnection connection, int energyCost,
                                              GunAmmunition selected, long resourceCost, boolean medical, Consumer<GunAmmunition> fire) {
        var result = tryPay(platform, connection, energyCost, selected, resourceCost, medical, ammo -> {
            fire.accept(ammo);
            return true;
        });
        return result == null ? null : result.ammunition();
    }

    /** A missing payment returns null. A declined action rolls back its withdrawals through the refund journal. */
    public static @Nullable Result tryPay(ItemStack platform, TerminalConnection connection, int energyCost,
                                          GunAmmunition selected, long resourceCost, boolean medical, Predicate<GunAmmunition> fire) {
        if (!refund(platform, connection)) return null;
        var energy = connection.grid().getEnergyService();
        if (energy.extractAEPower(energyCost, Actionable.SIMULATE, PowerMultiplier.ONE) + ENERGY_EPSILON < energyCost) return null;
        var storage = connection.storage();
        GunAmmunition actual = selected;
        if (selected.key != null && storage.extract(selected.key, resourceCost, Actionable.SIMULATE, connection.source()) != resourceCost) {
            if (medical) return null;
            actual = GunAmmunition.AE;
        }
        double takenEnergy = energy.extractAEPower(energyCost, Actionable.MODULATE, PowerMultiplier.ONE);
        long amount = 0;
        boolean committed = false;
        try {
            if (takenEnergy + ENERGY_EPSILON < energyCost) return null;
            if (actual.key != null) {
                amount = storage.extract(actual.key, resourceCost, Actionable.MODULATE, connection.source());
                if (amount != resourceCost) return null;
            }
            committed = fire.test(actual);
            return new Result(actual, committed);
        } finally {
            // Successful shots never dirty the platform's components or expose a refund during impact callbacks.
            if (!committed && (takenEnergy > 0 || amount > 0)) {
                platform.set(DEDataComponents.PLATFORM_REFUNDS, new ShotRefund(connection.frequency(), actual, takenEnergy, amount));
                refund(platform, connection);
            }
        }
    }

    public record Result(GunAmmunition ammunition, boolean accepted) {}

    public static boolean refund(ItemStack platform, TerminalConnection connection) {
        ShotRefund persisted = platform.get(DEDataComponents.PLATFORM_REFUNDS);
        if (persisted == null) return true;
        if (persisted.frequency() != connection.frequency()) return false;
        double energy = persisted.energy();
        long amount = persisted.amount();
        GunAmmunition ammo = persisted.ammunition();
        try {
            if (amount > 0) amount -= connection.storage().insert(ammo.key, amount, Actionable.MODULATE, connection.source());
            if (energy > 0) energy = connection.grid().getEnergyService().injectPower(energy, Actionable.MODULATE);
        } finally {
            // A storage refund can succeed even when the following energy transfer fails.
            if (amount == 0 && energy < ENERGY_EPSILON) platform.remove(DEDataComponents.PLATFORM_REFUNDS);
            else if (amount != persisted.amount() || energy != persisted.energy()) {
                platform.set(DEDataComponents.PLATFORM_REFUNDS, new ShotRefund(persisted.frequency(), ammo, energy, amount));
            }
        }
        return !platform.has(DEDataComponents.PLATFORM_REFUNDS);
    }
}
