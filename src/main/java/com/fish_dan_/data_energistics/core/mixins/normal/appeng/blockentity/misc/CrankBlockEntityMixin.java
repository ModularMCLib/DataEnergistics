package com.fish_dan_.data_energistics.core.mixins.normal.appeng.blockentity.misc;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodAccess;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodGeometry;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.work.CrankCrew;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.work.CrankMotion;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.work.CrankWorkSnapshot;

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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import com.mojang.serialization.Codec;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = CrankBlockEntity.class, remap = false)
public abstract class CrankBlockEntityMixin extends AEBaseBlockEntity implements CrankRodAccess {

    @Unique
    private static final String DE_RODS = "DataEnergisticsRods";
    @Unique
    private static final Codec<Integer> DE_ROD_COUNT = Codec.intRange(0, MAX_RODS);
    @Unique
    private static final String DE_CRANK_WORK = "DataEnergisticsCrankWork";
    @Unique
    private int de$rodCount;
    @Unique
    private @Nullable CrankCrew de$crew;
    @Unique
    private CrankMotion.@Nullable ClientView de$clientWork;

    @Shadow
    @Final
    private int ticksPerRotation;

    @Shadow
    private int rotation;

    protected CrankBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public int rodCount() {
        return de$rodCount;
    }

    @Override
    public void setRodCount(int count) {
        de$rodCount = count;
        setChanged();
        markForUpdate();
    }

    @Override
    public boolean nativeTurning() {
        return rotation != 0;
    }

    @Override
    public float nativeAngle(float frame) {
        if (rotation == 0) return 0;
        int elapsed = (ticksPerRotation - rotation % ticksPerRotation) % ticksPerRotation;
        return (elapsed + frame) * Mth.TWO_PI / ticksPerRotation;
    }

    @Override
    public float workAngle(float frame) {
        if (de$clientWork != null) return de$clientWork.angle(frame);
        return de$crew == null ? 0 : de$crew.angle();
    }

    @Override
    public boolean occupiedByDolls() {
        return de$crew != null && de$crew.occupied();
    }

    @Override
    public boolean tryAssignWorker(DollEntity doll) {
        if (de$rodCount == 0 || nativeTurning() || isRemoved() || !(level instanceof ServerLevel server)) return false;
        var crank = (CrankBlockEntity) (Object) this;
        if (!CrankRodGeometry.horizontal(crank)) return false;
        if (de$crew == null) de$crew = new CrankCrew(CrankWorkSnapshot.EMPTY, de$rodCount);
        return de$crew.tryAssign(server, crank, de$rodCount, doll);
    }

    @Inject(method = "power", at = @At("HEAD"), cancellable = true)
    private void de$preventManualTurn(CallbackInfoReturnable<Boolean> cir) {
        if (occupiedByDolls()) cir.setReturnValue(false);
    }

    @Inject(method = "serverTick", at = @At("TAIL"))
    private void de$tickDolls(CallbackInfo ci) {
        if (de$rodCount == 0 || nativeTurning() || !(level instanceof ServerLevel server)) return;
        if (de$crew == null) de$crew = new CrankCrew(CrankWorkSnapshot.EMPTY, de$rodCount);
        de$crew.tick(server, (CrankBlockEntity) (Object) this, de$rodCount);
    }

    @Inject(method = "clientTick", at = @At("TAIL"))
    private void de$tickCrankMotion(CallbackInfo ci) {
        if (de$clientWork != null) de$clientWork.tick();
    }

    @Override
    public void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        if (tag.contains(DE_RODS)) {
            de$rodCount = DE_ROD_COUNT.parse(NbtOps.INSTANCE, tag.get(DE_RODS))
                    .resultOrPartial(error -> Data_Energistics.LOGGER.warn("Invalid crank rod count at {}: {}", getBlockPos(), error))
                    .orElse(0);
        } else {
            de$rodCount = 0;
        }
        if (de$crew != null) de$crew.release(getBlockPos());
        de$crew = null;
        if (tag.contains(DE_CRANK_WORK)) {
            CrankWorkSnapshot.CODEC.parse(NbtOps.INSTANCE, tag.get(DE_CRANK_WORK))
                    .resultOrPartial(error -> Data_Energistics.LOGGER.warn("Invalid crank work at {}: {}", getBlockPos(), error))
                    .ifPresent(state -> de$crew = new CrankCrew(state, de$rodCount));
        }
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (de$rodCount > 0) tag.put(DE_RODS, DE_ROD_COUNT.encodeStart(NbtOps.INSTANCE, de$rodCount).getOrThrow());
        if (de$crew != null && (de$crew.angle() != 0 || de$crew.occupied())) {
            tag.put(DE_CRANK_WORK, CrankWorkSnapshot.CODEC.encodeStart(NbtOps.INSTANCE, de$crew.snapshot()).getOrThrow());
        }
    }

    @Inject(method = "writeToStream", at = @At("TAIL"))
    private void de$writeRods(RegistryFriendlyByteBuf buffer, CallbackInfo ci) {
        buffer.writeByte(de$rodCount);
        if (de$crew != null) CrankMotion.STREAM_CODEC.encode(buffer, de$crew.motion());
    }

    @Inject(method = "readFromStream", at = @At("RETURN"))
    private void de$readRods(RegistryFriendlyByteBuf buffer, CallbackInfoReturnable<Boolean> cir) {
        if (!buffer.isReadable()) return;
        int count = buffer.readUnsignedByte();
        if (count > MAX_RODS) return;
        de$rodCount = count;
        if (!buffer.isReadable(2 * Float.BYTES)) {
            de$clientWork = null;
            return;
        }
        CrankMotion motion = CrankMotion.STREAM_CODEC.decode(buffer);
        if (!motion.valid()) return;
        if (de$clientWork == null) de$clientWork = new CrankMotion.ClientView();
        de$clientWork.update(motion);
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        if (de$rodCount > 0) drops.add(new ItemStack(DEItems.CRANK_ROD.get(), de$rodCount));
    }

    @Override
    public void clearContent() {
        super.clearContent();
        if (de$crew != null) de$crew.release(getBlockPos());
        de$crew = null;
        de$rodCount = 0;
    }

    @Override
    public void setRemoved() {
        if (de$crew != null) de$crew.release(getBlockPos());
        super.setRemoved();
    }
}
