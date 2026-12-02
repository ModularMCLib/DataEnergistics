package com.fish_dan_.data_energistics.core.mixins.normal.com.Polarice3.Goety.common.blocks.entities;

import com.Polarice3.Goety.common.blocks.entities.BrewCauldronBlockEntity;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes the native heat-source check on the server thread before packaged input delivery. */
@Restriction(require = @Condition("goety"))
@Mixin(value = BrewCauldronBlockEntity.class, remap = false)
public interface BrewCauldronBlockEntityAccess {

    /** Reads the block below this loaded cauldron using Goety's own heat-source rules. */
    @Invoker("checkFire")
    boolean dataEnergistics$hasHeatSource();
}
