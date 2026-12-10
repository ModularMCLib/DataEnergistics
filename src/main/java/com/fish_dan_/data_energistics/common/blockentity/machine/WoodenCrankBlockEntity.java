package com.fish_dan_.data_energistics.common.blockentity.machine;

import com.fish_dan_.data_energistics.common.block.machine.WoodenCrankBlock;
import com.fish_dan_.data_energistics.common.data.DEBlockEntities;

import appeng.api.implementations.blockentities.ICrankable;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.misc.CrankBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

public final class WoodenCrankBlockEntity extends AEBaseBlockEntity {

    public static final int POWER_PER_TURN = 320;
    private static final int TURN_TICKS = 18;
    private int remainingTicks;

    public WoodenCrankBlockEntity(BlockPos pos, BlockState state) {
        super(DEBlockEntities.WOODEN_CRANK.get(), pos, state);
    }

    public @Nullable ICrankable crankable() {
        var state = getBlockState();
        return ((WoodenCrankBlock) state.getBlock()).crankable(state, getLevel(), getBlockPos());
    }

    public void startTurn() {
        if (remainingTicks > 0) return;
        var receiver = crankable();
        if (receiver == null || !receiver.canTurn()) return;
        remainingTicks = TURN_TICKS;
        markForUpdate();
    }

    public void serverTick() {
        if (remainingTicks > 0 && --remainingTicks == 0) {
            var receiver = crankable();
            if (receiver != null) applyTurn(receiver);
            markForUpdate();
        }
    }

    public static void applyTurn(ICrankable receiver) {
        // ICrankable delivers one native AE2 pulse per call.
        for (int delivered = 0; delivered < POWER_PER_TURN && receiver.canTurn(); delivered += CrankBlockEntity.POWER_PER_CRANK_TURN) {
            receiver.applyTurn();
        }
    }

    public void clientTick() {
        if (remainingTicks > 0) remainingTicks--;
    }

    public float angle(float frame) {
        return remainingTicks == 0 ? 0 : (TURN_TICKS - remainingTicks + frame) * Mth.TWO_PI / TURN_TICKS;
    }

    @Override
    protected void writeToStream(RegistryFriendlyByteBuf buffer) {
        super.writeToStream(buffer);
        buffer.writeByte(remainingTicks);
    }

    @Override
    protected boolean readFromStream(RegistryFriendlyByteBuf buffer) {
        boolean redraw = super.readFromStream(buffer);
        remainingTicks = Mth.clamp(buffer.readUnsignedByte(), 0, TURN_TICKS);
        return redraw;
    }
}
