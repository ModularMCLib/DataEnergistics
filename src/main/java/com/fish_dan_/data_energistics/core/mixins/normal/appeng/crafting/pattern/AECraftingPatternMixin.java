package com.fish_dan_.data_energistics.core.mixins.normal.appeng.crafting.pattern;

import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.CraftingToolWear;

import appeng.api.stacks.AEItemKey;
import appeng.crafting.pattern.AECraftingPattern;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeInput;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps component-sensitive ingredient validation out of AE2's cache indexed only by the registered item. */
@Mixin(AECraftingPattern.class)
@NullMarked
public abstract class AECraftingPatternMixin {

    @ModifyReturnValue(method = "assemble", at = @At("RETURN"))
    private ItemStack dataEnergistics$requireToolCharge(ItemStack output, CraftingInput input) {
        var pattern = (AECraftingPattern) (Object) this;
        return output.isEmpty() || CraftingToolWear.canCraft(input, pattern::getRemainingItems) ? output : ItemStack.EMPTY;
    }

    @WrapOperation(method = { "getRemainingItems", "getRecipeRemainder" },
                   at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/crafting/CraftingRecipe;getRemainingItems(Lnet/minecraft/world/item/crafting/RecipeInput;)Lnet/minecraft/core/NonNullList;"))
    private NonNullList<ItemStack> dataEnergistics$convertToolWear(CraftingRecipe recipe, RecipeInput input,
                                                                   Operation<NonNullList<ItemStack>> original) {
        return CraftingToolWear.remainders((CraftingInput) input, copy -> original.call(recipe, copy));
    }

    @Inject(method = "getTestResult", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$validateComponentVariant(int slot, @Nullable AEItemKey key,
                                                          CallbackInfoReturnable<Boolean> cir) {
        // Component variants cannot share validation cached by the registered item alone.
        if (key != null && !key.getReadOnlyStack().getComponentsPatch().isEmpty()) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "setTestResult", at = @At("HEAD"), cancellable = true)
    private void dataEnergistics$avoidCachingComponentVariant(int slot, @Nullable AEItemKey key, boolean result,
                                                              CallbackInfo ci) {
        if (key != null && !key.getReadOnlyStack().getComponentsPatch().isEmpty()) {
            ci.cancel();
        }
    }
}
