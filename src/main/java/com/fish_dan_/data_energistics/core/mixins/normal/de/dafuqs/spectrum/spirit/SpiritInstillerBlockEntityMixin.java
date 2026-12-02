package com.fish_dan_.data_energistics.core.mixins.normal.de.dafuqs.spectrum.spirit;

import com.fish_dan_.data_energistics.integration.magic.spectrum.packaged.SpectrumNativeCrafting;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.dafuqs.spectrum.blocks.spirit_instiller.SpiritInstillerBlockEntity;
import de.dafuqs.spectrum.recipe.spirit_instiller.SpiritInstillerRecipe;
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
@Mixin(value = SpiritInstillerBlockEntity.class, remap = false)
abstract class SpiritInstillerBlockEntityMixin {

    @Shadow
    private @Nullable RecipeHolder<SpiritInstillerRecipe> currentRecipe;

    @WrapMethod(method = "serverTick")
    private static void dataEnergistics$packagedTick(Level level, BlockPos pos, BlockState state,
                                                     SpiritInstillerBlockEntity instiller, Operation<Void> original) {
        SpectrumNativeCrafting.tick(level, instiller, () -> original.call(level, pos, state, instiller));
    }

    @WrapOperation(method = "calculateCurrentRecipe", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;"))
    private static Optional<RecipeHolder<SpiritInstillerRecipe>> dataEnergistics$selectRecipe(
                                                                                              RecipeManager manager, RecipeType<SpiritInstillerRecipe> type, RecipeInput input, Level level,
                                                                                              Operation<Optional<RecipeHolder<SpiritInstillerRecipe>>> original, Level world, SpiritInstillerBlockEntity instiller) {
        // The native invocation passes the Instiller's instance-based input.
        var selected = SpectrumNativeCrafting.recipe(instiller, type, instiller.getRecipeInput(), level);
        return selected != null ? selected : original.call(manager, type, input, level);
    }

    @Inject(method = "calculateCurrentRecipe", at = @At("HEAD"))
    private static void dataEnergistics$discardUnselectedRecipe(Level level, SpiritInstillerBlockEntity instiller, CallbackInfo ci) {
        if (SpectrumNativeCrafting.active(instiller)) {
            var state = (SpiritInstillerBlockEntityMixin) (Object) instiller;
            if (!SpectrumNativeCrafting.ownsRecipe(instiller, state.currentRecipe)) state.currentRecipe = null;
        }
    }

    @Inject(method = "checkRecipeRequirements", at = @At("HEAD"), cancellable = true)
    private static void dataEnergistics$authorized(Level level, BlockPos pos, SpiritInstillerBlockEntity instiller,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (SpectrumNativeCrafting.active(instiller)) {
            // This native check is called only from the current-recipe branch of the Instiller's tick.
            var recipe = ((SpiritInstillerBlockEntityMixin) (Object) instiller).currentRecipe.value();
            boolean valid = SpectrumNativeCrafting.validInstiller(level, pos, instiller.getMultiblockRotation());
            instiller.setValidStructure(valid);
            cir.setReturnValue(valid && SpectrumNativeCrafting.authorizes(instiller, recipe) && recipe.canCraftWithStacks(instiller.getRecipeInput()));
        }
    }

    @Inject(method = "craftSpiritInstillerRecipe", at = @At("RETURN"))
    private static void dataEnergistics$finished(Level level, SpiritInstillerBlockEntity instiller,
                                                 RecipeHolder<SpiritInstillerRecipe> recipe, CallbackInfo ci) {
        SpectrumNativeCrafting.finish(instiller);
    }
}
