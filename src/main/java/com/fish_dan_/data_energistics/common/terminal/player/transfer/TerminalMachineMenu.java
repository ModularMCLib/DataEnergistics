package com.fish_dan_.data_energistics.common.terminal.player.transfer;

import net.minecraft.world.level.block.entity.BlockEntity;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Keeps the block that opened a menu available during the server-side terminal session, including
 * while an AE crafting menu temporarily owns the screen. Client menus never receive a block entity.
 */
@NullMarked
public interface TerminalMachineMenu {

    /** Records the server's block-use origin once, immediately after opening the menu. */
    void dataEnergistics$bindMachine(BlockEntity blockEntity);

    /** Returns the original instance, which may have been removed since the menu opened. */
    @Nullable
    BlockEntity dataEnergistics$machine();
}
