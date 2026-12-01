package com.fish_dan_.data_energistics.core.mixins.normal.appeng.integration.modules.emi;

import com.fish_dan_.data_energistics.integration.magic.thaumaturge.key.ThaumaturgeEssentiaKeys;

import appeng.api.stacks.GenericStack;
import appeng.integration.modules.emi.EmiEncodePatternHandler;

import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionJobRecipe;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.leclowndu93150.thaumaturge.content.recipe.crucible.CrucibleRecipe;
import com.leclowndu93150.thaumaturge.content.spell.item.SpellPartIngredient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.jemi.JemiRecipe;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** JEMI includes JEI's hidden lookup phials and crystals in its input list. Use the native recipe's inputs. */
@Restriction(require = { @Condition("emi"), @Condition("jei"), @Condition("thaumaturge") })
@Mixin(value = EmiEncodePatternHandler.class, remap = false)
@NullMarked
abstract class ThaumaturgeEmiEncodePatternHandlerMixin {

    @WrapOperation(
                   method = "transferRecipe(Lappeng/menu/me/items/PatternEncodingTermMenu;Lnet/minecraft/world/item/crafting/RecipeHolder;Ldev/emi/emi/api/recipe/EmiRecipe;Z)Lappeng/integration/modules/emi/AbstractRecipeHandler$Result;",
                   at = @At(value = "INVOKE", target = "Lappeng/integration/modules/emi/EmiStackHelper;ofInputs(Ldev/emi/emi/api/recipe/EmiRecipe;)Ljava/util/List;"))
    private List<List<GenericStack>> dataEnergistics$transferNativeInputs(EmiRecipe recipe,
                                                                          Operation<List<List<GenericStack>>> original) {
        if (!(recipe instanceof JemiRecipe<?> jemi) || !(jemi.recipe instanceof RecipeHolder<?> holder)) {
            return original.call(recipe);
        }
        return switch (holder.value()) {
            case CrucibleRecipe crucible -> dataEnergistics$nativeInputs(crucible.catalyst(), List.of(), crucible.aspects());
            // Encoding computes the catalyst-dependent cost of enchantments and runic augments.
            case InfusionJobRecipe infusion -> dataEnergistics$nativeInputs(infusion.catalyst(), infusion.components(),
                    infusion instanceof InfusionRecipe ? infusion.aspects() : AspectList.EMPTY);
            default -> original.call(recipe);
        };
    }

    @Unique
    private static List<List<GenericStack>> dataEnergistics$nativeInputs(Ingredient catalyst, List<Ingredient> components,
                                                                         AspectList aspects) {
        var inputs = new ObjectArrayList<List<GenericStack>>(1 + components.size() + aspects.size());
        inputs.add(dataEnergistics$itemAlternatives(catalyst));
        for (var ingredient : components) {
            inputs.add(dataEnergistics$itemAlternatives(ingredient));
        }
        for (var aspect : aspects.entries()) {
            var key = ThaumaturgeEssentiaKeys.of(aspect.aspect().unwrapKey().orElseThrow());
            inputs.add(List.of(new GenericStack(key, aspect.amount())));
        }
        return inputs;
    }

    @Unique
    private static List<GenericStack> dataEnergistics$itemAlternatives(Ingredient ingredient) {
        var examples = ingredient.getCustomIngredient() instanceof SpellPartIngredient spell ?
                spell.displayStacks() : ObjectArrayList.wrap(ingredient.getItems());
        var alternatives = new ObjectArrayList<GenericStack>(examples.size());
        for (var example : examples) {
            var stack = GenericStack.fromItemStack(example);
            if (stack != null) alternatives.add(stack);
        }
        return alternatives;
    }
}
