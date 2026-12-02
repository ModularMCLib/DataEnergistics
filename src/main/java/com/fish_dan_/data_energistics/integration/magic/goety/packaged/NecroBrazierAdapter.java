package com.fish_dan_.data_energistics.integration.magic.goety.packaged;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedIngredientAssignment;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.biome.Biomes;

import com.Polarice3.Goety.common.blocks.entities.NecroBrazierBlockEntity;
import com.Polarice3.Goety.common.crafting.BrazierRecipe;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Drives the native brazier and collects its operation-owned item entities. */
@NullMarked
public final class NecroBrazierAdapter implements PackagedMachineAdapter {

    private static final ResourceLocation TYPE = ResourceLocation.fromNamespaceAndPath("goety", "brazier");

    @Override
    public ResourceLocation id() {
        return Data_Energistics.id("goety_necro_brazier");
    }

    @Override
    public ObjectSet<ResourceLocation> recipeTypes() {
        return ObjectSet.of(TYPE);
    }

    @Override
    public ObjectSet<ResourceLocation> workstationItemIds() {
        return ObjectSet.of(ResourceLocation.fromNamespaceAndPath("goety", "necro_brazier"));
    }

    @Override
    public boolean recognizes(ServerLevel level, BlockPos position) {
        return level.isLoaded(position) && level.getBlockEntity(position) instanceof NecroBrazierBlockEntity;
    }

    @Override
    public @Nullable CompoundTag prepare(ServerLevel level, BlockPos position, Direction face, ResourceLocation recipeId,
                                         IPatternDetails pattern, KeyCounter[] inputs) {
        if (!recognizes(level, position) || !level.getBiome(position).is(Biomes.DEEP_DARK) ||
                !(level.getBlockEntity(position) instanceof NecroBrazierBlockEntity brazier) || !idle(brazier))
            return null;
        var holder = recipe(level, recipeId);
        if (holder == null || holder.value().getIngredients().size() > brazier.getContainer().getContainerSize()) return null;
        var materials = PackagedIngredientAssignment.match(new ObjectArrayList<>(holder.value().getIngredients()), inputs);
        if (materials == null) return null;
        var offered = CraftingInput.of(materials.size(), 1, materials);
        if (!holder.value().matches(offered, level)) return null;
        var result = holder.value().assemble(offered, level.registryAccess());
        if (result.isEmpty() || !PackagedOutputMatching.matches(pattern, ObjectList.of(result))) return null;
        var preparation = new CompoundTag();
        preparation.put("materials", GoetyPackagedJob.save(level.registryAccess(), materials));
        preparation.put("result", result.save(level.registryAccess()));
        return preparation;
    }

    @Override
    public boolean advance(PackagedMachineOperation operation) {
        var level = operation.level();
        var position = operation.position();
        if (!(level.getBlockEntity(position) instanceof NecroBrazierBlockEntity brazier)) return GoetyPackagedJob.reject(operation);
        if (brazier.isEmpty() && GoetyPackagedJob.brazierFinished(level, operation.id())) {
            var expected = ItemStack.parse(level.registryAccess(), operation.progress().getCompound("result")).orElseThrow();
            var drops = GoetyPackagedJob.drops(operation);
            long count = 0;
            for (var drop : drops) {
                if (!ItemStack.isSameItemSameComponents(expected, drop.getItem())) return GoetyPackagedJob.reject(operation);
                count += drop.getItem().getCount();
            }
            if (count != expected.getCount()) return GoetyPackagedJob.reject(operation);
            for (var drop : drops) GoetyPackagedJob.collectDrop(operation, drop);
            GoetyPackagedJob.release(brazier);
            operation.complete();
            return true;
        }
        var holder = recipe(level, operation.recipeId());
        if (holder == null) return GoetyPackagedJob.reject(operation);
        if (GoetyPackagedJob.owns(brazier, operation.id()) || !idle(brazier) || !level.getBiome(position).is(Biomes.DEEP_DARK)) return false;

        var materials = GoetyPackagedJob.load(operation, "materials");
        if (!holder.value().matches(CraftingInput.of(materials.size(), 1, materials), level) ||
                !GoetyPackagedJob.hasInputs(operation, materials))
            return GoetyPackagedJob.reject(operation);
        GoetyPackagedJob.install(brazier, operation);
        for (int slot = 0; slot < materials.size(); slot++) {
            var material = materials.get(slot);
            try {
                if (!brazier.addItem(null, material.copy())) return GoetyPackagedJob.reject(operation);
            } catch (RuntimeException exception) {
                // addItem sets its native slot before notifying the world of the inventory change.
                if (ItemStack.matches(material, brazier.getContainer().getItem(slot))) GoetyPackagedJob.delivered(operation, material);
                GoetyPackagedJob.reject(operation);
                throw exception;
            }
            GoetyPackagedJob.delivered(operation, material);
        }
        brazier.recipe = holder.value();
        brazier.markUpdated();
        operation.changed();
        return true;
    }

    @Override
    public boolean recoverRemoved(PackagedMachineOperation operation) {
        if (!operation.level().isLoaded(operation.position())) return false;
        if (operation.level().getBlockEntity(operation.position()) instanceof NecroBrazierBlockEntity brazier &&
                GoetyPackagedJob.owns(brazier, operation.id())) {
            for (var stack : brazier.getItems()) GoetyPackagedJob.returned(operation, stack);
            brazier.removeAllItems();
            brazier.recipe = null;
            brazier.recipeId = null;
            brazier.currentTime = 0;
            GoetyPackagedJob.release(brazier);
            brazier.markUpdated();
        }
        GoetyPackagedJob.recoverBrazierRemoval(operation);
        for (var drop : GoetyPackagedJob.drops(operation)) GoetyPackagedJob.collectDrop(operation, drop);
        return true;
    }

    private static boolean idle(NecroBrazierBlockEntity brazier) {
        return brazier.isEmpty() && brazier.currentTime == 0 && brazier.recipe == null && brazier.recipeId == null;
    }

    public static @Nullable RecipeHolder<BrazierRecipe> recipe(ServerLevel level, ResourceLocation id) {
        var holder = level.getRecipeManager().byKey(id).orElse(null);
        return holder != null && holder.value() instanceof BrazierRecipe recipe ? new RecipeHolder<>(holder.id(), recipe) : null;
    }
}
