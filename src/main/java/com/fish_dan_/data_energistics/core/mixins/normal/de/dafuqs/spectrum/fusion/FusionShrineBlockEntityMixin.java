package com.fish_dan_.data_energistics.core.mixins.normal.de.dafuqs.spectrum.fusion;

import com.fish_dan_.data_energistics.integration.magic.spectrum.packaged.SpectrumNativeCrafting;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.dafuqs.spectrum.blocks.fusion_shrine.FusionShrineBlockEntity;
import de.dafuqs.spectrum.recipe.fusion_shrine.FusionShrineRecipe;
import de.dafuqs.spectrum.registries.SpectrumRecipeTypes;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("spectrum"))
@Mixin(value = FusionShrineBlockEntity.class, remap = false)
abstract class FusionShrineBlockEntityMixin {

    @WrapMethod(method = "serverTick")
    private static void dataEnergistics$packagedTick(Level level, BlockPos pos, BlockState state,
                                                     FusionShrineBlockEntity shrine, Operation<Void> original) {
        SpectrumNativeCrafting.tick(level, shrine, () -> original.call(level, pos, state, shrine));
    }

    @Inject(method = "calculateRecipe", at = @At("HEAD"), cancellable = true)
    private static void dataEnergistics$selectedRecipe(Level level, FusionShrineBlockEntity shrine,
                                                       CallbackInfoReturnable<RecipeHolder<FusionShrineRecipe>> cir) {
        if (!SpectrumNativeCrafting.active(shrine)) return;
        var selected = SpectrumNativeCrafting.recipe(shrine, SpectrumRecipeTypes.FUSION_SHRINE, shrine.getRecipeInput(), level);
        if (selected != null) cir.setReturnValue(selected.orElse(null));
    }

    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE", target = "Lde/dafuqs/spectrum/recipe/fusion_shrine/FusionShrineRecipe;canPlayerCraft(Lnet/minecraft/world/entity/player/Player;)Z"))
    private static boolean dataEnergistics$authorized(FusionShrineRecipe recipe, Player player, Operation<Boolean> original,
                                                      Level level, BlockPos pos, BlockState state, FusionShrineBlockEntity shrine) {
        return SpectrumNativeCrafting.authorizes(shrine, recipe) || original.call(recipe, player);
    }

    @Inject(method = "craft", at = @At("RETURN"))
    private static void dataEnergistics$finished(Level level, BlockPos pos, FusionShrineBlockEntity shrine,
                                                 RecipeHolder<FusionShrineRecipe> recipe, CallbackInfo ci) {
        SpectrumNativeCrafting.finish(shrine);
    }
}
