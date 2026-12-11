package com.fish_dan_.data_energistics.common.terminal.player.transfer;

import com.fish_dan_.data_energistics.Data_Energistics;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Server datapacks can describe a recipe's complete input when its native API cannot expose it generically. */
@NullMarked
public final class TerminalCapabilityRecipes extends SimpleJsonResourceReloadListener {

    private static final Map<RecipeManager, Map<ResourceLocation, List<List<GenericStack>>>> BY_RECIPE_MANAGER = Collections.synchronizedMap(new WeakHashMap<>());

    private final RecipeManager recipes;
    private final DynamicOps<JsonElement> ops;

    private TerminalCapabilityRecipes(AddReloadListenerEvent event) {
        super(new Gson(), "terminal_recipe_inputs");
        this.recipes = event.getServerResources().getRecipeManager();
        this.ops = event.getRegistryAccess().createSerializationContext(JsonOps.INSTANCE);
    }

    public static void register(AddReloadListenerEvent event) {
        event.addListener(new TerminalCapabilityRecipes(event));
    }

    static boolean accepts(ServerLevel level, RecipeHolder<?> recipe, List<GenericStack> inputs) {
        var declarations = BY_RECIPE_MANAGER.get(level.getRecipeManager());
        var options = declarations == null ? null : declarations.get(recipe.id());
        if (options != null) return options.contains(inputs);
        if (inputs.size() != 1) return false;
        var input = inputs.getFirst();
        return input.what() instanceof AEItemKey item && TerminalMachineRecipe.acceptsSingleItem(recipe.value(), item, input.amount(), level);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        var result = new Object2ObjectOpenHashMap<ResourceLocation, List<List<GenericStack>>>();
        for (var entry : files.entrySet()) {
            var id = entry.getKey();
            var options = GenericStack.CODEC.listOf().listOf().parse(ops, entry.getValue()).ifError(error -> Data_Energistics.LOGGER.error("Invalid terminal input declaration for {}: {}", id, error.message())).result();
            if (options.isEmpty() || options.get().isEmpty() || options.get().stream().anyMatch(batch -> batch.isEmpty() || batch.size() > 256 || batch.stream().anyMatch(stack -> stack.amount() <= 0 || AEItems.MISSING_CONTENT.is(stack.what())))) {
                Data_Energistics.LOGGER.error("Terminal input declaration for {} requires complete, positive AE stacks", id);
                result.put(id, List.of());
            } else {
                result.put(id, List.copyOf(options.get()));
            }
        }
        BY_RECIPE_MANAGER.put(recipes, result);
    }
}
