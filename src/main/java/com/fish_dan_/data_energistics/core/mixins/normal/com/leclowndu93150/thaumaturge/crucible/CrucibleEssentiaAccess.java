package com.fish_dan_.data_energistics.core.mixins.normal.com.leclowndu93150.thaumaturge.crucible;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Allows the supply interface to replace the native read-only balance in one server-thread operation. */
@Restriction(require = @Condition("thaumaturge"))
@Mixin(value = BlockEntityCrucible.class, remap = false)
public interface CrucibleEssentiaAccess {

    /** Replaces the balance. The caller marks the native block entity dirty and syncs it. */
    @Accessor("aspects")
    void dataEnergistics$setEssentia(AspectList aspects);
}
