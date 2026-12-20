package com.fish_dan_.data_energistics.client.input.weapon_platform;

import com.fish_dan_.data_energistics.client.weapon.platform.PlatformClientState;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunLockAction;
import com.fish_dan_.data_energistics.common.weapon.platform.network.PlatformRpc;
import com.fish_dan_.data_energistics.utils.input.SyncedKeyMapping;
import com.fish_dan_.data_energistics.utils.input.SyncedKeyMappings;

import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** A short release toggles one target; a held binding starts an additive server-side lock sweep. */
public final class PlatformLockInput {

    private static final int HOLD_TICKS = 4;
    private static int heldTicks;
    private static GunLockAction sweep = GunLockAction.STOP;

    private PlatformLockInput() {}

    public static void changed(Minecraft minecraft, SyncedKeyMapping key, boolean down) {
        if (down) {
            if (available(minecraft)) heldTicks = 1;
            return;
        }
        if (sweep == GunLockAction.STOP && heldTicks > 0 && available(minecraft)) request(GunLockAction.TOGGLE);
        release(minecraft);
    }

    private static void release(Minecraft minecraft) {
        if (sweep != GunLockAction.STOP && minecraft.getConnection() != null) request(GunLockAction.STOP);
        sweep = GunLockAction.STOP;
        heldTicks = 0;
    }

    private static boolean available(Minecraft minecraft) {
        boolean connected = minecraft.player != null && minecraft.level != null && minecraft.getConnection() != null;
        return connected && minecraft.screen == null && minecraft.isWindowActive() && !minecraft.isPaused() && minecraft.player.isAlive() && !minecraft.player.isSpectator() && PlatformClientState.snapshot.present();
    }

    public static void tick(Minecraft minecraft) {
        if (heldTicks == 0) return;
        if (!available(minecraft)) {
            release(minecraft);
            return;
        }
        if (!SyncedKeyMappings.TARGET_LOCK.isKeyDown()) return;
        if (sweep == GunLockAction.STOP && ++heldTicks < HOLD_TICKS) return;
        var action = Screen.hasControlDown() ? GunLockAction.REMOVE : GunLockAction.ADD;
        if (action != sweep) {
            sweep = action;
            request(action);
        }
    }

    private static void request(GunLockAction action) {
        RPCPacketDistributor.rpcToServer(PlatformRpc.LOCK, action);
    }
}
