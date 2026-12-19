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
        if (energy.extractAEPower(energyCost, Actionable.SIMULATE, PowerMultiplier.ONE) + 1e-7 < energyCost) return null;
        var storage = connection.storage();
        GunAmmunition actual = selected;
        if (selected.key != null && storage.extract(selected.key, resourceCost, Actionable.SIMULATE, connection.source()) != resourceCost) {
            if (medical) return null;
            actual = GunAmmunition.AE;
        }
        boolean committed = false;
        try {
            double takenEnergy = energy.extractAEPower(energyCost, Actionable.MODULATE, PowerMultiplier.ONE);
            if (!Double.isFinite(takenEnergy) || takenEnergy < 0 || takenEnergy > energyCost + 1e-7)
                throw new IllegalStateException("Invalid platform energy extraction: " + takenEnergy);
            platform.set(DEDataComponents.PLATFORM_REFUNDS, new ShotRefund(connection.frequency(), actual, takenEnergy, 0));
            if (takenEnergy + 1e-7 < energyCost) return null;
            if (actual.key != null) {
                long amount = storage.extract(actual.key, resourceCost, Actionable.MODULATE, connection.source());
                if (amount < 0 || amount > resourceCost) throw new IllegalStateException("Invalid platform resource extraction: " + amount);
                platform.set(DEDataComponents.PLATFORM_REFUNDS, new ShotRefund(connection.frequency(), actual, takenEnergy, amount));
                if (amount != resourceCost) return null;
            }
            if (!fire.test(actual)) return new Result(actual, false);
            platform.remove(DEDataComponents.PLATFORM_REFUNDS);
            committed = true;
            return new Result(actual, true);
        } finally {
            if (!committed) refund(platform, connection);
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
        if (amount > 0) {
            long accepted = connection.storage().insert(ammo.key, amount, Actionable.MODULATE, connection.source());
            if (accepted < 0 || accepted > amount) throw new IllegalStateException("Invalid platform resource refund");
            amount -= accepted;
            platform.set(DEDataComponents.PLATFORM_REFUNDS, new ShotRefund(persisted.frequency(), ammo, energy, amount));
        }
        if (energy > 0) {
            energy = connection.grid().getEnergyService().injectPower(energy, Actionable.MODULATE);
            if (!Double.isFinite(energy) || energy < 0 || energy > persisted.energy())
                throw new IllegalStateException("Invalid platform energy refund");
        }
        if (amount == 0 && energy < 1e-7) platform.remove(DEDataComponents.PLATFORM_REFUNDS);
        else platform.set(DEDataComponents.PLATFORM_REFUNDS, new ShotRefund(persisted.frequency(), ammo, energy, amount));
        return !platform.has(DEDataComponents.PLATFORM_REFUNDS);
    }
}
