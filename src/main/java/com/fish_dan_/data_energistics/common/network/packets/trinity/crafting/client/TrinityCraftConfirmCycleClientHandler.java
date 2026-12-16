package com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.client;

import com.fish_dan_.data_energistics.common.menu.crafting.TrinityCraftConfirmMenuState;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.assembly.TrinityCraftConfirmCycleAssembler;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.protocol.TrinityCraftConfirmCyclePayload;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;

/** Client-side container/revision boundary for complete Trinity confirmation summaries. */
public final class TrinityCraftConfirmCycleClientHandler {

    private static final TrinityCraftConfirmCycleAssembler ASSEMBLER = new TrinityCraftConfirmCycleAssembler();
    private static WeakReference<@Nullable TrinityCraftConfirmMenuState> activeState = new WeakReference<>(null);

    private TrinityCraftConfirmCycleClientHandler() {}

    /** The payload enqueues delivery on the client thread, which owns both the menu and assembler. */
    public static void receive(TrinityCraftConfirmCyclePayload payload, Player player) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu.containerId != payload.containerId() || !(menu instanceof TrinityCraftConfirmMenuState state) || state.data_energistics$planRevision() != payload.revision()) {
            return;
        }

        if (activeState.get() != state) {
            ASSEMBLER.clear();
            activeState = new WeakReference<>(state);
        }
        ASSEMBLER.accept(payload).ifPresent(completed -> state.data_energistics$receiveCycleSummary(completed.revision(), completed.summary()));
    }
}
