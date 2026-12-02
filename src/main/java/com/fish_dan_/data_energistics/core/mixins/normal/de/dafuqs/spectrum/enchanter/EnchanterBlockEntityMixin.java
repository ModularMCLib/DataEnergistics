package com.fish_dan_.data_energistics.core.mixins.normal.de.dafuqs.spectrum.enchanter;

import com.fish_dan_.data_energistics.integration.magic.spectrum.packaged.SpectrumNativeCrafting;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.dafuqs.spectrum.blocks.enchanter.EnchanterBlock;
import de.dafuqs.spectrum.blocks.enchanter.EnchanterBlockEntity;
import de.dafuqs.spectrum.recipe.enchanter.EnchanterRecipe;
import de.dafuqs.spectrum.recipe.enchanter.EnchantmentUpgradeRecipe;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Restriction(require = @Condition("spectrum"))
@Mixin(value = EnchanterBlockEntity.class, remap = false)
abstract class EnchanterBlockEntityMixin {

    @Shadow
    private @Nullable RecipeHolder<?> currentRecipe;
    @Shadow
    protected boolean canOwnerOverenchant;
    @Shadow
    private boolean inventoryChanged;

    @WrapMethod(method = "serverTick")
    private static void dataEnergistics$packagedTick(Level level, BlockPos pos, BlockState state,
                                                     EnchanterBlockEntity enchanter, Operation<Void> original) {
        SpectrumNativeCrafting.tick(level, enchanter, () -> {
            if (!SpectrumNativeCrafting.active(enchanter)) {
                original.call(level, pos, state, enchanter);
                return;
            }
            var fields = (EnchanterBlockEntityMixin) (Object) enchanter;
            boolean overenchant = fields.canOwnerOverenchant;
            fields.canOwnerOverenchant = SpectrumNativeCrafting.overenchant(enchanter);
            if (!SpectrumNativeCrafting.ownsRecipe(enchanter, fields.currentRecipe) && !fields.inventoryChanged) {
                enchanter.inventoryChanged();
            }
            try {
                original.call(level, pos, state, enchanter);
            } finally {
                fields.canOwnerOverenchant = overenchant;
            }
        });
    }

    @WrapOperation(method = "calculateCurrentRecipe", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;"))
    private static <I extends RecipeInput, R extends Recipe<I>> Optional<RecipeHolder<R>> dataEnergistics$selectRecipe(
                                                                                                                       RecipeManager manager, RecipeType<R> type, I input, Level level, Operation<Optional<RecipeHolder<R>>> original,
                                                                                                                       Level world, EnchanterBlockEntity enchanter) {
        var selected = SpectrumNativeCrafting.recipe(enchanter, type, input, level);
        return selected != null ? selected : original.call(manager, type, input, level);
    }

    @Inject(method = "recipeMatches", at = @At("HEAD"), cancellable = true)
    private static void dataEnergistics$discardUnselectedRecipe(EnchanterBlockEntity enchanter, Level level,
                                                                CallbackInfoReturnable<Boolean> cir) {
        var fields = (EnchanterBlockEntityMixin) (Object) enchanter;
        if (SpectrumNativeCrafting.active(enchanter) && !SpectrumNativeCrafting.ownsRecipe(enchanter, fields.currentRecipe)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isValidCenterEnchantingSetup", at = @At("HEAD"), cancellable = true)
    private static void dataEnergistics$skipManualEnchanting(EnchanterBlockEntity enchanter, CallbackInfoReturnable<Boolean> cir) {
        if (SpectrumNativeCrafting.active(enchanter)) cir.setReturnValue(false);
    }

    @Inject(method = "checkRecipeRequirements", at = @At("HEAD"), cancellable = true)
    private static void dataEnergistics$authorized(Level level, BlockPos pos, EnchanterBlockEntity enchanter,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (SpectrumNativeCrafting.active(enchanter)) {
            var recipe = ((EnchanterBlockEntityMixin) (Object) enchanter).currentRecipe;
            cir.setReturnValue(SpectrumNativeCrafting.ownsRecipe(enchanter, recipe) && EnchanterBlock.verifyStructure(level, pos, null));
        }
    }

    @Inject(method = "craftEnchanterRecipe", at = @At("RETURN"))
    private static void dataEnergistics$finished(Level level, EnchanterBlockEntity enchanter,
                                                 EnchanterRecipe recipe, CallbackInfo ci) {
        SpectrumNativeCrafting.finish(enchanter);
    }

    @Inject(method = "craftEnchantmentUpgradeRecipe", at = @At("RETURN"))
    private void dataEnergistics$finishedUpgrade(Level level, EnchantmentUpgradeRecipe recipe, CallbackInfo ci) {
        SpectrumNativeCrafting.finish((EnchanterBlockEntity) (Object) this);
    }
}
