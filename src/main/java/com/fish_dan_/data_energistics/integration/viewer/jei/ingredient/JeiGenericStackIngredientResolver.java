package com.fish_dan_.data_energistics.integration.viewer.jei.ingredient;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.Data_Energistics.MOD;

import appeng.api.stacks.GenericStack;
import appeng.items.misc.WrappedGenericStack;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import org.jspecify.annotations.Nullable;

/**
 * Resolves one AE generic stack to the native JEI identity selected by the installed converter registry.
 */
public final class JeiGenericStackIngredientResolver {

    private JeiGenericStackIngredientResolver() {}

    /** Converts a recipe ingredient with its native units, using installed converters for addon key types. */
    public static @Nullable GenericStack toGenericStack(ITypedIngredient<?> ingredient) {
        return switch (ingredient.getIngredient()) {
            case ItemStack item -> {
                var wrapped = GenericStack.unwrapItemStack(item);
                yield wrapped == null ? GenericStack.fromItemStack(item) : wrapped;
            }
            case FluidStack fluid -> GenericStack.fromFluidStack(fluid);
            case GenericStack stack -> stack;
            default -> MOD.AE2_JEI_INTEGRATION.isLoaded() ? Ae2JeiGenericStackIngredientResolver.toGenericStack(ingredient) : null;
        };
    }

    /**
     * Uses AE2 JEI Integration converters first and retains one wrapped-key fallback for installations without it.
     */
    static ResolvedIngredient<?> resolve(GenericStack stack) {
        if (stack.amount() < 0L) {
            throw invalidAmount(stack.amount());
        }
        GenericStack normalized = stack.amount() == 0L ? new GenericStack(stack.what(), 1L) : stack;
        if (MOD.AE2_JEI_INTEGRATION.isLoaded()) {
            ResolvedIngredient<?> converted = Ae2JeiGenericStackIngredientResolver.resolve(normalized);
            if (converted != null) {
                return converted;
            }
        }

        return new ResolvedIngredient<>(VanillaTypes.ITEM_STACK, WrappedGenericStack.wrap(normalized));
    }

    private static IllegalArgumentException invalidAmount(long amount) {
        String message = "Cannot resolve a negative AE2 stack amount for JEI: " + amount;
        Data_Energistics.LOGGER.error(message);
        return new IllegalArgumentException(message);
    }

    /**
     * A type-safe JEI ingredient pair passed to each consumer without raw types.
     */
    record ResolvedIngredient<T>(IIngredientType<T> type, T ingredient) {}
}
