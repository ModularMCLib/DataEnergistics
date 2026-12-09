package com.fish_dan_.data_energistics.core.mixins.normal.appeng.blockentity.misc;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodAccess;

import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.misc.CrankBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import com.mojang.serialization.Codec;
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
    private int de$rodCount;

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
    public void loadTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadTag(tag, registries);
        if (tag.contains(DE_RODS)) {
            de$rodCount = DE_ROD_COUNT.parse(NbtOps.INSTANCE, tag.get(DE_RODS))
                    .resultOrPartial(error -> Data_Energistics.LOGGER.warn("Invalid crank rod count at {}: {}", getBlockPos(), error))
                    .orElse(0);
        } else {
            de$rodCount = 0;
        }
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (de$rodCount > 0) tag.put(DE_RODS, DE_ROD_COUNT.encodeStart(NbtOps.INSTANCE, de$rodCount).getOrThrow());
    }

    @Inject(method = "writeToStream", at = @At("TAIL"))
    private void de$writeRods(RegistryFriendlyByteBuf buffer, CallbackInfo ci) {
        buffer.writeByte(de$rodCount);
    }

    @Inject(method = "readFromStream", at = @At("RETURN"))
    private void de$readRods(RegistryFriendlyByteBuf buffer, CallbackInfoReturnable<Boolean> cir) {
        if (!buffer.isReadable()) return;
        int count = buffer.readUnsignedByte();
        if (count <= MAX_RODS) de$rodCount = count;
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        if (de$rodCount > 0) drops.add(new ItemStack(DEItems.CRANK_ROD.get(), de$rodCount));
    }

    @Override
    public void clearContent() {
        super.clearContent();
        de$rodCount = 0;
    }
}
