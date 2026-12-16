package com.fish_dan_.data_energistics.core.mixins.normal.rearth.oritech.api.energy.containers;

import com.fish_dan_.data_energistics.common.enchantment.ExpansionEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.PortableEnergyExpansion;

import net.minecraft.world.item.ItemStack;

import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import rearth.oritech.api.energy.containers.SimpleEnergyItemStorage;

@Restriction(require = @Condition("oritech"))
@Mixin(value = SimpleEnergyItemStorage.class, remap = false)
public abstract class ExpansionSimpleEnergyItemStorageMixin {

    @ModifyArgs(method = "<init>",
                at = @At(value = "INVOKE",
                         target = "Lrearth/oritech/api/energy/containers/SimpleEnergyStorage;<init>(JJJ)V"))
    private static void dataEnergistics$expandLimits(Args args, long input, long output, long capacity, ItemStack stack) {
        int level = PortableEnergyExpansion.level(stack);
        if (level == 0) return;
        args.set(0, ExpansionEnchantment.feLimit(input, level));
        args.set(1, ExpansionEnchantment.feLimit(output, level));
        args.set(2, ExpansionEnchantment.feCapacity(capacity, level));
    }
}
