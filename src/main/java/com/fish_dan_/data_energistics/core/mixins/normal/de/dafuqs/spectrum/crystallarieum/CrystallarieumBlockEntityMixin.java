package com.fish_dan_.data_energistics.core.mixins.normal.de.dafuqs.spectrum.crystallarieum;

import com.fish_dan_.data_energistics.integration.magic.spectrum.packaged.CrystallarieumPackagedAdapter;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import de.dafuqs.spectrum.blocks.ink.sink.CrystallarieumBlockEntity;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;

@Restriction(require = @Condition("spectrum"))
@Mixin(value = CrystallarieumBlockEntity.class, remap = false)
abstract class CrystallarieumBlockEntityMixin {

    @WrapMethod(method = "serverTick")
    private static void dataEnergistics$packagedGrowth(Level level, BlockPos pos, BlockState state,
                                                       CrystallarieumBlockEntity crystal, Operation<Void> original) {
        CrystallarieumPackagedAdapter.tick(level, crystal, () -> original.call(level, pos, state, crystal));
    }
}
