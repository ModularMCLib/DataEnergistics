package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.client.gui;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.ExpansionLevel;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.client.gui.GuiEnergyCube;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = GuiEnergyCube.class, remap = false)
public abstract class GuiEnergyCubeMixin {

    @ModifyExpressionValue(
                           method = "lambda$addGuiElements$0()Ljava/util/List;",
                           at = @At(value = "INVOKE", target = "Lmekanism/common/tier/EnergyCubeTier;getOutput()J"))
    private long dataEnergistics$displayExpandedOutput(long output) {
        var cube = ((GuiEnergyCube) (Object) this).getTileEntity();
        int level = ((ExpansionLevel) cube.getEnergyContainer()).dataEnergistics$getExpansionLevel();
        return ExpansionEnchantment.feLimit(output, level);
    }
}
