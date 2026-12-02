package com.fish_dan_.data_energistics.api.entrypoint.jei;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

import mezz.jei.api.recipe.RecipeType;

/**
 * Registration-stage JEI surface exposed to Data Energistics integration plugins.
 */
public interface DataEnergisticsJeiRegistry {

    /**
     * Registers one category-specific JEI recipe-transfer handler.
     *
     * <p>
     * The factory uses the current JEI transfer helper. JEI receives the handler immediately and uses the handler's
     * own menu and recipe types.
     * </p>
     *
     * @param registrationId stable plugin-owned identifier
     * @param menuClass      exact open-menu class handled by the transfer
     * @param menuType       menu registration matching {@code menuClass}
     * @param recipeType     JEI category handled by the transfer
     * @param factory        creates the typed transfer handler for JEI's active registration cycle
     * @param <T>            concrete menu type handled by the transfer
     * @param <R>            JEI recipe-view type handled by the transfer
     */
    <T extends AbstractContainerMenu, R> void registerRecipeTransferHandler(
                                                                            ResourceLocation registrationId,
                                                                            Class<T> menuClass,
                                                                            MenuType<T> menuType,
                                                                            RecipeType<R> recipeType,
                                                                            JeiRecipeTransferHandlerFactory<T, R> factory);
}
