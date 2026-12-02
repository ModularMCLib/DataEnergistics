package com.fish_dan_.data_energistics.core.mixins.normal.com.beiwu.thaumicenergistics_ce.integration.jei;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.leclowndu93150.thaumaturge.content.spell.item.SpellPartIngredient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Transfers Thaumaturge's consumable items through CE's JEI encoder. */
@Restriction(require = { @Condition("thaumicenergistics_ce"), @Condition("jei") })
@Mixin(targets = "com.beiwu.thaumicenergistics_ce.integration.jei.ThaumaturgeProcessingPatternTransfer", remap = false)
@NullMarked
abstract class ThaumaturgeProcessingPatternTransferMixin {

    @Unique
    private static final String TRANSFER_RECIPE = "transferRecipe(Lappeng/menu/me/items/PatternEncodingTermMenu;Lnet/minecraft/world/item/crafting/RecipeHolder;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/world/entity/player/Player;ZZ)Lmezz/jei/api/recipe/transfer/IRecipeTransferError;";

    @WrapOperation(method = TRANSFER_RECIPE,
                   at = @At(value = "INVOKE", target = "Lcom/leclowndu93150/thaumaturge/api/aspect/AspectList;entries()Ljava/util/List;"))
    private List<AspectInstance> dataEnergistics$omitSuppliedAspects(AspectList aspects, Operation<List<AspectInstance>> original) {
        return List.of();
    }

    @WrapOperation(method = TRANSFER_RECIPE,
                   at = @At(
                            value = "INVOKE",
                            target = "Lcom/leclowndu93150/thaumaturge/content/infusion/InfusionRecipe;getResultItem(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack dataEnergistics$infusionResult(InfusionRecipe recipe, HolderLookup.Provider registries,
                                                     Operation<ItemStack> original) {
        var result = original.call(recipe, registries);
        return result.isEmpty() ? recipe.resultItem() : result;
    }

    @WrapOperation(method = TRANSFER_RECIPE,
                   at = @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/item/crafting/Ingredient;getItems()[Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack[] dataEnergistics$ingredientExamples(Ingredient ingredient, Operation<ItemStack[]> original) {
        return ingredient.getCustomIngredient() instanceof SpellPartIngredient spell ?
                spell.displayStacks().toArray(ItemStack[]::new) : original.call(ingredient);
    }
}
