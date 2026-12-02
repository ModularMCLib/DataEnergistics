package com.fish_dan_.data_energistics.core.mixins.normal.de.dafuqs.spectrum.recipe;

import net.minecraft.world.item.ItemStack;

import de.dafuqs.spectrum.recipe.GatedSpectrumRecipe;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Restriction(require = @Condition("spectrum"))
@Mixin(value = GatedSpectrumRecipe.class, remap = false)
public interface SpectrumRecipeComponentsAccess {

    /** Computes Spectrum's component and enchantment transfer from the selected ingredient. */
    @Invoker("copyComponents")
    static ItemStack dataEnergistics$copyComponents(ItemStack product, ItemStack ingredient) {
        throw new AssertionError();
    }
}
