package com.fish_dan_.data_energistics.core.mixins.normal.de.dafuqs.spectrum.pedestal;

import com.fish_dan_.data_energistics.integration.magic.spectrum.packaged.SpectrumNativeCrafting;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import de.dafuqs.spectrum.blocks.pedestal.PedestalBlockEntity;
import de.dafuqs.spectrum.recipe.pedestal.PedestalRecipe;
import de.dafuqs.spectrum.registries.SpectrumRecipeTypes;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("spectrum"))
@Mixin(value = PedestalBlockEntity.class, remap = false)
abstract class PedestalBlockEntityMixin {

    @WrapMethod(method = "serverTick")
    private static void dataEnergistics$packagedTick(Level level, BlockPos pos, BlockState state, PedestalBlockEntity pedestal,
                                                     Operation<Void> original) {
        SpectrumNativeCrafting.tick(level, pedestal, () -> original.call(level, pos,
                SpectrumNativeCrafting.active(pedestal) ? state.setValue(BlockStateProperties.POWERED, true) : state,
                pedestal));
    }

    @Inject(method = "calculateRecipe", at = @At("HEAD"), cancellable = true)
    private static void dataEnergistics$selectedRecipe(Level level, PedestalBlockEntity pedestal,
                                                       CallbackInfoReturnable<RecipeHolder<?>> cir) {
        if (!SpectrumNativeCrafting.active(pedestal)) return;
        var selected = SpectrumNativeCrafting.recipe(pedestal, SpectrumRecipeTypes.PEDESTAL, pedestal.createRecipeInput(), level);
        if (selected != null) cir.setReturnValue(selected.filter(holder -> holder.value().canCraft(pedestal)).orElse(null));
    }

    @Inject(method = "craftPedestalRecipe", at = @At("RETURN"))
    private static void dataEnergistics$finished(PedestalBlockEntity pedestal, PedestalRecipe recipe, Container inventory,
                                                 int limit, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) SpectrumNativeCrafting.finish(pedestal);
    }

    @Inject(method = "tryPutIntoInventory", at = @At("HEAD"), cancellable = true)
    private static void dataEnergistics$retainProduct(PedestalBlockEntity pedestal, Container target, ItemStack output,
                                                      CallbackInfoReturnable<Boolean> cir) {
        if (SpectrumNativeCrafting.active(pedestal)) cir.setReturnValue(false);
    }
}
