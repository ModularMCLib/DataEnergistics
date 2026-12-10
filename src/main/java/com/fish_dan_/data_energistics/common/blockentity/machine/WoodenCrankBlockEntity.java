package com.fish_dan_.data_energistics.common.blockentity.machine;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.block.machine.WoodenCrankBlock;
import com.fish_dan_.data_energistics.common.data.DEBlockEntities;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodGeometry;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.work.CrankCrew;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.work.CrankMotion;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.work.CrankWorkSnapshot;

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
import org.jspecify.annotations.Nullable;

import java.util.List;

public final class WoodenCrankBlockEntity extends AEBaseBlockEntity {

    public static final int POWER_PER_TURN = 320;
    private static final int TURN_TICKS = 18;
    private static final String RODS_KEY = "RodMask";
    private static final String WORK_KEY = "CrankWork";
    private static final Codec<Integer> ROD_MASK_CODEC = Codec.intRange(0, CrankRodGeometry.ARM_MASK);

    private int remainingTicks;
    private int rodMask;
    private @Nullable CrankCrew crew;
    private CrankMotion.@Nullable ClientView clientWork;

    public WoodenCrankBlockEntity(BlockPos pos, BlockState state) {
        super(DEBlockEntities.WOODEN_CRANK.get(), pos, state);
    }

    public @Nullable ICrankable crankable() {
        var state = getBlockState();
        return ((WoodenCrankBlock) state.getBlock()).crankable(state, getLevel(), getBlockPos());
    }

    public void startTurn() {
        if (turningManually() || occupiedByDolls()) return;
        var receiver = crankable();
        if (receiver == null || !receiver.canTurn()) return;
        remainingTicks = TURN_TICKS;
        markForUpdate();
    }

    public void serverTick() {
        if (turningManually()) {
            if (--remainingTicks == 0) {
                var receiver = crankable();
                if (receiver != null) applyTurn(receiver);
                markForUpdate();
            }
        } else if (crew != null && crew.occupied() && level instanceof ServerLevel server) {
            if (CrankRodGeometry.horizontal(this)) {
                crew.tick(server, this);
            } else {
                crew.release(getBlockPos());
                crew = new CrankCrew(new CrankWorkSnapshot(crew.angle(), CrankWorkSnapshot.EMPTY.workers()), rodMask);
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

    public float angle(float frame) {
        float manual = turningManually() ? (TURN_TICKS - remainingTicks + frame) * Mth.TWO_PI / TURN_TICKS : 0;
        if (clientWork != null) return manual + clientWork.angle(frame);
        return manual + (crew == null ? 0 : crew.angle());
    }

    public boolean turningManually() {
        return remainingTicks > 0;
    }

    public int rodMask() {
        return rodMask;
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

    public boolean occupiedByDolls() {
        return crew != null && crew.occupied();
    }

    public boolean tryAssignWorker(DollEntity doll) {
        if (rodMask == 0 || turningManually() || isRemoved() || !(level instanceof ServerLevel server) || !CrankRodGeometry.horizontal(this)) return false;
        if (crew == null) crew = new CrankCrew(CrankWorkSnapshot.EMPTY, rodMask);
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
            CrankWorkSnapshot.CODEC.parse(NbtOps.INSTANCE, tag.get(WORK_KEY))
                    .resultOrPartial(error -> Data_Energistics.LOGGER.warn("Invalid crank work at {}: {}", getBlockPos(), error))
                    .ifPresent(state -> crew = new CrankCrew(state, rodMask));
        }
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (rodMask != 0) tag.put(RODS_KEY, ROD_MASK_CODEC.encodeStart(NbtOps.INSTANCE, rodMask).getOrThrow());
        if (crew != null && (crew.angle() != 0 || crew.occupied())) {
            tag.put(WORK_KEY, CrankWorkSnapshot.CODEC.encodeStart(NbtOps.INSTANCE, crew.snapshot()).getOrThrow());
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
        CrankMotion.STREAM_CODEC.encode(buffer, crew == null ? CrankMotion.REST : crew.motion());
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
