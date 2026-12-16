package com.fish_dan_.data_energistics.common.blockentity.machine;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.block.machine.WoodenCrankBlock;
import com.fish_dan_.data_energistics.common.data.DEBlockEntities;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodGeometry;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.work.CrankCrew;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.work.CrankMotion;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.work.CrankWorkState;

import appeng.api.implementations.blockentities.ICrankable;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.misc.CrankBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.mojang.serialization.Codec;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.List;

public final class WoodenCrankBlockEntity extends AEBaseBlockEntity {

    public static final int POWER_PER_TURN = 320;
    private static final int TURN_TICKS = 18;
    private static final String RODS_KEY = "RodMask";
    private static final String WORK_KEY = "CrankWork";
    private static final Codec<Integer> ROD_MASK_CODEC = Codec.intRange(0, CrankRodGeometry.ARM_MASK);

    private int remainingTicks;
    @Getter
    private int rodMask;
    private @Nullable CrankCrew crew;
    private CrankMotion.@Nullable ClientView clientWork;

    public WoodenCrankBlockEntity(BlockPos pos, BlockState state) {
        super(DEBlockEntities.WOODEN_CRANK.get(), pos, state);
    }

    public @Nullable ICrankable getCrankable() {
        var state = getBlockState();
        return ((WoodenCrankBlock) state.getBlock()).crankable(state, getLevel(), getBlockPos());
    }

    public void startTurn() {
        if (isTurningManually() || isOccupiedByDolls()) return;
        var receiver = getCrankable();
        if (receiver == null || !receiver.canTurn()) return;
        remainingTicks = TURN_TICKS;
        markForUpdate();
    }

    public void serverTick() {
        if (isTurningManually()) {
            if (--remainingTicks == 0) {
                var receiver = getCrankable();
                if (receiver != null) applyTurn(receiver);
                markForUpdate();
            }
        } else if (crew != null && crew.isOccupied() && level instanceof ServerLevel server) {
            if (CrankRodGeometry.horizontal(this)) {
                crew.tick(server, this);
            } else {
                crew.release(getBlockPos());
                crew = new CrankCrew(new CrankWorkState(crew.getAngle(), CrankWorkState.EMPTY.workers()), rodMask);
                setChanged();
                markForUpdate();
            }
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
        if (clientWork != null) clientWork.tick();
    }

    public float getAngle(float frame) {
        float manual = isTurningManually() ? (TURN_TICKS - remainingTicks + frame) * Mth.TWO_PI / TURN_TICKS : 0;
        if (clientWork != null) return manual + clientWork.getAngle(frame);
        return manual + (crew == null ? 0 : crew.getAngle());
    }

    public boolean isTurningManually() {
        return remainingTicks > 0;
    }

    public boolean hasRod(int arm) {
        return (rodMask & (1 << arm)) != 0;
    }

    public void setRod(int arm, boolean attached) {
        int bit = 1 << arm;
        rodMask = attached ? rodMask | bit : rodMask & ~bit;
        setChanged();
        markForUpdate();
    }

    public boolean isOccupiedByDolls() {
        return crew != null && crew.isOccupied();
    }

    public boolean tryAssignWorker(DollEntity doll) {
        if (rodMask == 0 || isTurningManually() || isRemoved() || !(level instanceof ServerLevel server) || !CrankRodGeometry.horizontal(this)) return false;
        if (crew == null) crew = new CrankCrew(CrankWorkState.EMPTY, rodMask);
        return crew.tryAssign(server, this, rodMask, doll);
    }

    @Override
    public void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        if (crew != null) crew.release(getBlockPos());
        crew = null;
        rodMask = tag.contains(RODS_KEY) ? ROD_MASK_CODEC.parse(NbtOps.INSTANCE, tag.get(RODS_KEY))
                .resultOrPartial(error -> Data_Energistics.LOGGER.warn("Invalid crank rods at {}: {}", getBlockPos(), error))
                .orElse(0) : 0;
        if (tag.contains(WORK_KEY)) {
            CrankWorkState.CODEC.parse(NbtOps.INSTANCE, tag.get(WORK_KEY))
                    .resultOrPartial(error -> Data_Energistics.LOGGER.warn("Invalid crank work at {}: {}", getBlockPos(), error))
                    .ifPresent(state -> crew = new CrankCrew(state, rodMask));
        }
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (rodMask != 0) tag.put(RODS_KEY, ROD_MASK_CODEC.encodeStart(NbtOps.INSTANCE, rodMask).getOrThrow());
        if (crew != null && (crew.getAngle() != 0 || crew.isOccupied())) {
            tag.put(WORK_KEY, CrankWorkState.CODEC.encodeStart(NbtOps.INSTANCE, crew.getWorkState()).getOrThrow());
        }
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        if (rodMask != 0) drops.add(new ItemStack(DEItems.CRANK_ROD.get(), Integer.bitCount(rodMask)));
    }

    @Override
    public void clearContent() {
        super.clearContent();
        if (crew != null) crew.release(getBlockPos());
        crew = null;
        rodMask = 0;
    }

    @Override
    public void setRemoved() {
        if (crew != null) crew.release(getBlockPos());
        super.setRemoved();
    }

    @Override
    protected void writeToStream(RegistryFriendlyByteBuf buffer) {
        super.writeToStream(buffer);
        buffer.writeByte(remainingTicks);
        buffer.writeByte(rodMask);
        CrankMotion.STREAM_CODEC.encode(buffer, crew == null ? CrankMotion.REST : crew.getMotion());
    }

    @Override
    protected boolean readFromStream(RegistryFriendlyByteBuf buffer) {
        boolean redraw = super.readFromStream(buffer);
        remainingTicks = Math.min(buffer.readUnsignedByte(), TURN_TICKS);
        if (buffer.isReadable(1 + 2 * Float.BYTES)) {
            rodMask = buffer.readUnsignedByte() & CrankRodGeometry.ARM_MASK;
            var motion = CrankMotion.STREAM_CODEC.decode(buffer);
            if (motion.valid() && (!motion.equals(CrankMotion.REST) || clientWork != null)) {
                if (clientWork == null) clientWork = new CrankMotion.ClientView();
                clientWork.update(motion);
            }
        }
        return redraw;
    }
}
