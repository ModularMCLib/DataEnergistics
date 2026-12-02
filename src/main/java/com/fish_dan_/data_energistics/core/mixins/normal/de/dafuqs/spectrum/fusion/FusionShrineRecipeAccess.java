package com.fish_dan_.data_energistics.core.mixins.normal.de.dafuqs.spectrum.fusion;

import de.dafuqs.spectrum.recipe.fusion_shrine.FusionShrineRecipe;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Restriction(require = @Condition("spectrum"))
@Mixin(value = FusionShrineRecipe.class, remap = false)
public interface FusionShrineRecipeAccess {

    /** Indicates that the Shrine transfers the first ingredient's data to the product. */
    @Accessor("copyComponents")
    boolean dataEnergistics$copiesComponents();
}
