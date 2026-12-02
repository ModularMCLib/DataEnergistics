package com.fish_dan_.data_energistics.core.mixins.normal.de.dafuqs.spectrum.pedestal;

import com.fish_dan_.data_energistics.integration.magic.spectrum.packaged.SpectrumNativeCrafting;

import net.minecraft.world.item.ItemStack;

import de.dafuqs.spectrum.blocks.pedestal.PedestalBlockEntity;
import de.dafuqs.spectrum.recipe.pedestal.PedestalRecipe;
import de.dafuqs.spectrum.recipe.pedestal.PedestalRecipeTier;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("spectrum"))
@Mixin(value = PedestalRecipe.class, remap = false)
abstract class PedestalRecipeMixin {

    @Shadow
    protected ItemStack output;

    @Shadow
    public abstract PedestalRecipeTier getTier();

    @Inject(method = "canCraft", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$authorizedPedestal(PedestalBlockEntity pedestal, CallbackInfoReturnable<Boolean> cir) {
        if (!SpectrumNativeCrafting.authorizes(pedestal, (PedestalRecipe) (Object) this)) return;
        var upgrade = PedestalRecipe.getUpgradedPedestalVariantForOutput(this.output);
        boolean tierMatches = upgrade == null ? pedestal.getHighestAvailableRecipeTier().ordinal() >= this.getTier().ordinal() : upgrade.getRecipeTier().ordinal() == pedestal.getVariant().getRecipeTier().ordinal() + 1;
        cir.setReturnValue(tierMatches);
    }
}
