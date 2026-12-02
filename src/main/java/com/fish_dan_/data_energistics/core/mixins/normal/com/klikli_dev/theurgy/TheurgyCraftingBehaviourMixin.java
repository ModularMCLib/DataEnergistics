package com.fish_dan_.data_energistics.core.mixins.normal.com.klikli_dev.theurgy;

import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedBlockJob;
import com.fish_dan_.data_energistics.integration.magic.theurgy.packaged.TheurgyMachineFamily;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.block.entity.BlockEntity;

import com.klikli_dev.theurgy.content.behaviour.crafting.CraftingBehaviour;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;
import java.util.function.Supplier;

@Restriction(require = @Condition("theurgy"))
@Mixin(value = CraftingBehaviour.class, remap = false)
abstract class TheurgyCraftingBehaviourMixin<W extends RecipeInput, R extends Recipe<W>> {

    @Shadow
    protected BlockEntity blockEntity;
    @Shadow
    protected Supplier<W> recipeInputSupplier;
    @Shadow
    protected int progress;
    @Shadow
    protected int totalTime;

    @Shadow
    protected abstract int getCraftingTime(RecipeHolder<R> recipe);

    @Inject(method = "getRecipe", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$packagedRecipe(CallbackInfoReturnable<Optional<RecipeHolder<R>>> cir) {
        if (!(this.blockEntity.getLevel() instanceof ServerLevel level)) return;
        var job = PackagedBlockJob.active(this.blockEntity, level);
        if (job == null) return;
        if (PackagedBlockJob.ready(level, job)) {
            var recipe = level.getRecipeManager().byKey(PackagedBlockJob.recipe(job)).orElse(null);
            if (recipe != null && TheurgyMachineFamily.accepts(this.blockEntity, recipe.value())) {
                // The controller family establishes the recipe and input types together.
                @SuppressWarnings("unchecked")
                var selected = (RecipeHolder<R>) recipe;
                var input = this.recipeInputSupplier.get();
                if (input != null && selected.value().matches(input, level)) {
                    if (this.progress == 0) this.totalTime = this.getCraftingTime(selected);
                    cir.setReturnValue(Optional.of(selected));
                    return;
                }
            }
        }
        cir.setReturnValue(Optional.empty());
    }

    @WrapOperation(method = "tryFinishProcessing", at = @At(value = "INVOKE", target = "Lcom/klikli_dev/theurgy/content/behaviour/crafting/CraftingBehaviour;craft(Lnet/minecraft/world/item/crafting/RecipeHolder;)Z"))
    private boolean dataEnergistics$finishPackagedRecipe(CraftingBehaviour<W, R, ?> behaviour, RecipeHolder<R> recipe,
                                                         Operation<Boolean> original) {
        boolean crafted = original.call(behaviour, recipe);
        if (crafted && this.blockEntity.getLevel() instanceof ServerLevel level) {
            var job = PackagedBlockJob.active(this.blockEntity, level);
            if (job != null) {
                job.putBoolean("finished", true);
                this.blockEntity.setChanged();
            }
        }
        return crafted;
    }
}
