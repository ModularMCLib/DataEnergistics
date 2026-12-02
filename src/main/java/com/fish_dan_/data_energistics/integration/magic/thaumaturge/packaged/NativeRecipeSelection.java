package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/** Limits the native recipe lookup and its research grant to a single synchronous packaged craft. */
@NullMarked
public final class NativeRecipeSelection {

    private static final ThreadLocal<@Nullable Selection> ACTIVE = new ThreadLocal<>();

    private NativeRecipeSelection() {}

    static <T> T run(RecipeHolder<?> recipe, ServerPlayer actor, Supplier<T> craft) {
        var previous = ACTIVE.get();
        ACTIVE.set(new Selection(recipe, actor));
        try {
            return craft.get();
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static @Nullable RecipeHolder<?> selected(Player actor) {
        var selection = ACTIVE.get();
        return selection != null && selection.actor() == actor ? selection.recipe() : null;
    }

    public static List<RecipeHolder<?>> exact(List<RecipeHolder<?>> candidates, Player actor) {
        var recipe = selected(actor);
        return recipe == null ? candidates : List.of(recipe);
    }

    public static boolean grants(Player actor, Recipe<?> recipe) {
        var selected = selected(actor);
        return selected != null && selected.value() == recipe;
    }

    private record Selection(RecipeHolder<?> recipe, ServerPlayer actor) {}
}
