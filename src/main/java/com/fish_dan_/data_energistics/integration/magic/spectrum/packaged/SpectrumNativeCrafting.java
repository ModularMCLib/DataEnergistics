package com.fish_dan_.data_energistics.integration.magic.spectrum.packaged;

import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedBlockJob;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedEntityCapture;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;

import de.dafuqs.spectrum.api.item.ExperienceStorageItem;
import de.dafuqs.spectrum.blocks.enchanter.EnchanterBlockEntity;
import de.dafuqs.spectrum.helpers.Support;
import de.dafuqs.spectrum.registries.SpectrumMultiblocks;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/** Limits native recipe selection, completion and drop capture to a claimed Spectrum machine tick. */
@NullMarked
public final class SpectrumNativeCrafting {

    private static final ThreadLocal<@Nullable Tick> ACTIVE = new ThreadLocal<>();

    private SpectrumNativeCrafting() {}

    public static void tick(Level level, BlockEntity machine, Runnable tick) {
        if (!(level instanceof ServerLevel server)) {
            tick.run();
            return;
        }
        var job = PackagedBlockJob.active(machine, server);
        if (job == null) {
            tick.run();
            return;
        }
        if (!PackagedBlockJob.ready(server, job) || !SpectrumPackagedAdapter.validationAreaLoaded(server, machine.getBlockPos())) return;
        int experience = job.getInt("experience");
        if (experience > 0 && machine instanceof EnchanterBlockEntity enchanter) {
            var carrier = enchanter.getItem(1);
            if (!(carrier.getItem() instanceof ExperienceStorageItem) || ExperienceStorageItem.getStoredExperience(carrier) < experience) return;
        }

        var id = PackagedBlockJob.recipe(job);
        var holder = server.getRecipeManager().byKey(id).orElse(null);
        if (holder == null) return;

        var previous = ACTIVE.get();
        ACTIVE.set(new Tick(machine, holder, job));
        try {
            PackagedEntityCapture.run(server, job.getUUID("operation"), tick);
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static boolean active(BlockEntity controller) {
        var scope = ACTIVE.get();
        return scope != null && scope.machine() == controller;
    }

    public static boolean ownsRecipe(BlockEntity controller, @Nullable RecipeHolder<?> recipe) {
        var scope = ACTIVE.get();
        return scope != null && scope.machine() == controller && scope.recipe() == recipe;
    }

    public static boolean authorizes(BlockEntity controller, Recipe<?> recipe) {
        var scope = ACTIVE.get();
        return scope != null && scope.machine() == controller && scope.recipe().value() == recipe;
    }

    public static boolean overenchant(BlockEntity controller) {
        var scope = ACTIVE.get();
        return scope != null && scope.machine() == controller && scope.state().getBoolean("overenchant");
    }

    public static boolean validInstiller(Level level, BlockPos position, Rotation rotation) {
        var origin = position.below().relative(Support.directionFromRotation(rotation), -4);
        return SpectrumMultiblocks.get(SpectrumMultiblocks.SPIRIT_INSTILLER).validate(level, origin, rotation);
    }

    public static void finish(BlockEntity controller) {
        var scope = ACTIVE.get();
        if (scope != null && scope.machine() == controller) {
            scope.state().putBoolean("finished", true);
            controller.setChanged();
        }
    }

    public static <I extends RecipeInput, R extends Recipe<I>> @Nullable Optional<RecipeHolder<R>> recipe(
                                                                                                          BlockEntity controller, RecipeType<R> type,
                                                                                                          I input, Level level) {
        var scope = ACTIVE.get();
        if (scope == null || scope.machine() != controller) return null;
        var holder = scope.recipe();
        if (holder.value().getType() != type) return Optional.empty();
        // RecipeType equality establishes the native recipe input type.
        @SuppressWarnings("unchecked")
        var selected = (RecipeHolder<R>) holder;
        return selected.value().matches(input, level) ? Optional.of(selected) : Optional.empty();
    }

    private record Tick(BlockEntity machine, RecipeHolder<?> recipe, CompoundTag state) {}
}
