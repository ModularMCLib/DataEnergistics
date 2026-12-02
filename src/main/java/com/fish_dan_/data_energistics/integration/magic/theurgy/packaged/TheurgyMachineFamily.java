package com.fish_dan_.data_energistics.integration.magic.theurgy.packaged;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;

import com.klikli_dev.theurgy.content.apparatus.calcinationoven.CalcinationOvenBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.digestionvat.DigestionVatBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.distiller.DistillerBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.fermentationvat.FermentationVatBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.incubator.IncubatorBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.liquefactioncauldron.LiquefactionCauldronBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.reformationarray.SulfuricFluxEmitterBlockEntity;
import com.klikli_dev.theurgy.content.apparatus.salammoniacaccumulator.SalAmmoniacAccumulatorBlockEntity;
import com.klikli_dev.theurgy.content.recipe.AccumulationRecipe;
import com.klikli_dev.theurgy.content.recipe.CalcinationRecipe;
import com.klikli_dev.theurgy.content.recipe.DigestionRecipe;
import com.klikli_dev.theurgy.content.recipe.DistillationRecipe;
import com.klikli_dev.theurgy.content.recipe.FermentationRecipe;
import com.klikli_dev.theurgy.content.recipe.IncubationRecipe;
import com.klikli_dev.theurgy.content.recipe.LiquefactionRecipe;
import com.klikli_dev.theurgy.content.recipe.ReformationRecipe;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public enum TheurgyMachineFamily {

    CALCINATION("calcination", "calcination_oven", CalcinationOvenBlockEntity.class, CalcinationRecipe.class),
    DISTILLATION("distillation", "distiller", DistillerBlockEntity.class, DistillationRecipe.class),
    LIQUEFACTION("liquefaction", "liquefaction_cauldron", LiquefactionCauldronBlockEntity.class, LiquefactionRecipe.class),
    DIGESTION("digestion", "digestion_vat", DigestionVatBlockEntity.class, DigestionRecipe.class),
    FERMENTATION("fermentation", "fermentation_vat", FermentationVatBlockEntity.class, FermentationRecipe.class),
    INCUBATION("incubation", "incubator", IncubatorBlockEntity.class, IncubationRecipe.class),
    ACCUMULATION("accumulation", "sal_ammoniac_accumulator", SalAmmoniacAccumulatorBlockEntity.class, AccumulationRecipe.class),
    REFORMATION("reformation", "sulfuric_flux_emitter", SulfuricFluxEmitterBlockEntity.class, ReformationRecipe.class);

    private static final TheurgyMachineFamily[] FAMILIES = values();

    final ResourceLocation category;
    final ResourceLocation workstation;
    private final Class<? extends BlockEntity> controller;
    private final Class<? extends Recipe<?>> recipeClass;

    TheurgyMachineFamily(String category, String workstation, Class<? extends BlockEntity> controller,
                         Class<? extends Recipe<?>> recipeClass) {
        this.category = ResourceLocation.fromNamespaceAndPath("theurgy", category);
        this.workstation = ResourceLocation.fromNamespaceAndPath("theurgy", workstation);
        this.controller = controller;
        this.recipeClass = recipeClass;
    }

    boolean owns(@Nullable BlockEntity entity) {
        return this.controller.isInstance(entity);
    }

    boolean accepts(Recipe<?> recipe) {
        return this.recipeClass.isInstance(recipe);
    }

    public static boolean accepts(BlockEntity entity, Recipe<?> recipe) {
        for (var family : FAMILIES) {
            if (family.owns(entity)) return family.accepts(recipe);
        }
        return false;
    }
}
