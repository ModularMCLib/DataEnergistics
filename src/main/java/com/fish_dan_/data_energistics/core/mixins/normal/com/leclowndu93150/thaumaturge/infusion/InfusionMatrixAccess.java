package com.fish_dan_.data_energistics.core.mixins.normal.com.leclowndu93150.thaumaturge.infusion;

import net.minecraft.server.level.ServerLevel;

import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Invokes the native failure transition while recovering a claimed job on the server thread. */
@Restriction(require = @Condition("thaumaturge"))
@Mixin(value = BlockEntityInfusionMatrix.class, remap = false)
public interface InfusionMatrixAccess {

    /** Clears the active job and synchronizes the matrix before any owned pedestals are emptied. */
    @Invoker("failCraft")
    void dataEnergistics$failCraft(ServerLevel level);
}
