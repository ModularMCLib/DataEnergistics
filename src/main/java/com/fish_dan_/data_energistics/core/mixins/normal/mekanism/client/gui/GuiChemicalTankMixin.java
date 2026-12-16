package com.fish_dan_.data_energistics.core.mixins.normal.mekanism.client.gui;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import mekanism.client.gui.GuiChemicalTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("mekanism"))
@Mixin(value = GuiChemicalTank.class, remap = false)
public abstract class GuiChemicalTankMixin {

    // Mekanism normally reads the tier directly only while the tank is empty.
    @ModifyExpressionValue(method = "lambda$addGuiElements$0()Ljava/util/List;",
                           at = @At(value = "INVOKE", target = "Lmekanism/common/tier/ChemicalTankTier;getStorage()J"))
    private long dataEnergistics$displayEmptyCapacity(long capacity) {
        return ((GuiChemicalTank) (Object) this).getTileEntity().getChemicalTank().getCapacity();
    }
}
