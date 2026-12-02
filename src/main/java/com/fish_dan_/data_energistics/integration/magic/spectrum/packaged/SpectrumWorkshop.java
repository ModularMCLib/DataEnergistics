package com.fish_dan_.data_energistics.integration.magic.spectrum.packaged;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;

import de.dafuqs.spectrum.blocks.enchanter.EnchanterBlockEntity;
import de.dafuqs.spectrum.blocks.fusion_shrine.FusionShrineBlockEntity;
import de.dafuqs.spectrum.blocks.pedestal.PedestalBlockEntity;
import de.dafuqs.spectrum.blocks.spirit_instiller.SpiritInstillerBlockEntity;
import de.dafuqs.spectrum.recipe.enchanter.EnchanterRecipe;
import de.dafuqs.spectrum.recipe.enchanter.EnchantmentUpgradeRecipe;
import de.dafuqs.spectrum.recipe.fusion_shrine.FusionShrineRecipe;
import de.dafuqs.spectrum.recipe.pedestal.PedestalRecipe;
import de.dafuqs.spectrum.recipe.spirit_instiller.SpiritInstillerRecipe;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public enum SpectrumWorkshop {

    PEDESTAL("pedestal", PedestalBlockEntity.class, ObjectSet.of(id("pedestal_crafting"), id("pedestal")),
            ids("pedestal_basic_topaz", "pedestal_basic_amethyst", "pedestal_basic_citrine", "pedestal_all_basic", "pedestal_onyx", "pedestal_moonstone")),
    FUSION_SHRINE("fusion_shrine", FusionShrineBlockEntity.class, ids("fusion_shrine"), ids("fusion_shrine_basalt", "fusion_shrine_calcite")),
    ENCHANTER("enchanter", EnchanterBlockEntity.class, ids("enchanter", "enchantment_upgrade"), ids("enchanter")),
    SPIRIT_INSTILLER("spirit_instiller", SpiritInstillerBlockEntity.class, ids("spirit_instiller"), ids("spirit_instiller"));

    final ResourceLocation id;
    final ObjectSet<ResourceLocation> categories;
    final ObjectSet<ResourceLocation> workstations;
    private final Class<? extends BlockEntity> controller;

    SpectrumWorkshop(String id, Class<? extends BlockEntity> controller, ObjectSet<ResourceLocation> categories,
                     ObjectSet<ResourceLocation> workstations) {
        this.id = id(id);
        this.controller = controller;
        this.categories = categories;
        this.workstations = workstations;
    }

    boolean owns(@Nullable BlockEntity entity) {
        return this.controller.isInstance(entity);
    }

    boolean accepts(Recipe<?> recipe) {
        return switch (this) {
            case PEDESTAL -> recipe instanceof PedestalRecipe;
            case FUSION_SHRINE -> recipe instanceof FusionShrineRecipe;
            case ENCHANTER -> recipe instanceof EnchanterRecipe || recipe instanceof EnchantmentUpgradeRecipe;
            case SPIRIT_INSTILLER -> recipe instanceof SpiritInstillerRecipe;
        };
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("spectrum", path);
    }

    private static ObjectSet<ResourceLocation> ids(String... paths) {
        var ids = new ResourceLocation[paths.length];
        for (int i = 0; i < paths.length; i++) ids[i] = id(paths[i]);
        return ObjectSet.of(ids);
    }
}
