package com.fish_dan_.data_energistics.core.mixins.normal.com.blakebr0.extendedcrafting.block;

import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedRecoveryJournal;
import com.fish_dan_.data_energistics.integration.technology.extendedcrafting.packaged.QuantumCompressionBuffer;

import appeng.api.stacks.GenericStack;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.blakebr0.extendedcrafting.block.CompressorBlock;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moves the real buffered assets into the operation before the native block discards its buffer. */
@Restriction(require = @Condition("extendedcrafting"))
@Mixin(CompressorBlock.class)
abstract class PackagedCompressorRemovalMixin {

    @Inject(method = "onRemove", at = @At("HEAD"))
    private void captureBatch(BlockState state, Level level, BlockPos position, BlockState replacement,
                              boolean moving, CallbackInfo callback) {
        if (state.is(replacement.getBlock()) || !(level instanceof ServerLevel server) ||
                !(level.getBlockEntity(position) instanceof QuantumCompressionBuffer buffer))
            return;
        var owner = PackagedMachineClaims.get(server).owner(position);
        if (owner == null) return;
        var journal = PackagedRecoveryJournal.get(server);
        var evidence = journal.read(owner);
        if (!evidence.getBoolean("compressor_batch")) return;
        var assets = new ListTag();
        for (var stack : buffer.dataEnergistics$drainOperation()) {
            assets.add(GenericStack.writeTag(server.registryAccess(), stack));
        }
        evidence.put("compressor_assets", assets);
        journal.write(owner, evidence);
    }
}
