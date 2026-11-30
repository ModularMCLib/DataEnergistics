package com.fish_dan_.data_energistics.integration.magic.thaumaturge.packaged;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedCraftingGrid;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedPatternEncoding;

import appeng.api.crafting.IPatternDetails;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import com.leclowndu93150.thaumaturge.api.recipe.ArcaneCraftingTransaction;
import com.leclowndu93150.thaumaturge.api.transaction.Transaction;
import com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingInput;
import com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingRecipe;
import com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneShapedCraftingRecipe;
import com.leclowndu93150.thaumaturge.content.taint.item.EssentiaCrystalFactory;
import com.leclowndu93150.thaumaturge.content.workbench.BlockEntityArcaneWorkbench;
import com.leclowndu93150.thaumaturge.content.workbench.InventoryArcaneWorkbench;
import com.leclowndu93150.thaumaturge.content.workbench.WorkbenchCraftingStore;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Runs the placed workbench's native craft transaction with the packaged grid as the input store. */
@NullMarked
public final class ArcaneWorkbenchAdapter extends ThaumaturgeRecipeAuthorization implements PackagedMachineAdapter {

    private static final ResourceLocation TYPE = Data_Energistics.id("thaumaturge:arcane_workbench");
    private static final int GRID_SIZE = 3;

    @Override
    public ResourceLocation id() {
        return Data_Energistics.id("thaumaturge_arcane_workbench");
    }

    @Override
    public ObjectSet<ResourceLocation> recipeTypes() {
        return ObjectSet.of(TYPE);
    }

    @Override
    public ObjectSet<ResourceLocation> workstationItemIds() {
        return ObjectSet.of(TYPE);
    }

    @Override
    public boolean recognizes(ServerLevel level, BlockPos position) {
        return level.isLoaded(position) && level.getBlockEntity(position) instanceof BlockEntityArcaneWorkbench;
    }

    @Override
    public @Nullable ItemStack completeEncoding(ServerLevel level, ResourceLocation recipeId, ItemStack pattern) {
        var holder = level.getRecipeManager().byKey(recipeId).orElse(null);
        var processing = pattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (holder == null || !(holder.value() instanceof ArcaneCraftingRecipe recipe) || processing == null) return null;
        var supplied = PackagedPatternEncoding.suppliedInputs(processing)[0];
        var additions = new KeyCounter();
        if (grid(recipe, supplied) == null) {
            // Some viewers transfer the crafting grid while omitting the separate crystal slots.
            long gridSize = recipe.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).count();
            long suppliedCount = 0;
            for (var entry : supplied) suppliedCount += entry.getLongValue();
            for (var crystal : recipe.crystalCost().entries()) {
                var key = AEItemKey.of(EssentiaCrystalFactory.of(crystal.aspect()));
                long missing = suppliedCount == gridSize ? crystal.amount() : Math.max(0, crystal.amount() - supplied.get(key));
                if (missing > 0) additions.add(key, missing);
            }
            supplied.addAll(additions);
        }
        var items = grid(recipe, supplied);
        if (items == null) return null;
        var amended = ThaumaturgePackagedStacks.withInputs(pattern, processing, additions);
        if (amended == null) return null;
        var input = ArcaneCraftingInput.of(GRID_SIZE, GRID_SIZE, items);
        var output = recipe.assemble(input, level.registryAccess());
        return PackagedPatternEncoding.withReturns(amended, amended.get(AEComponents.ENCODED_PROCESSING_PATTERN), output.getCount(),
                PackagedPatternEncoding.returnedItems(recipe.getRemainingItems(input), 1));
    }

    @Override
    public @Nullable CompoundTag prepare(ServerLevel level, BlockPos pos, Direction side, ResourceLocation recipeId,
                                         IPatternDetails pattern, KeyCounter[] inputs) {
        if (!(level.getBlockEntity(pos) instanceof BlockEntityArcaneWorkbench workbench) || !workbench.getInventory().isEmpty()) return null;
        var holder = level.getRecipeManager().byKey(recipeId).orElse(null);
        if (holder == null || !(holder.value() instanceof ArcaneCraftingRecipe recipe)) return null;
        var supplied = new KeyCounter();
        for (var input : inputs) supplied.addAll(input);
        var items = grid(recipe, supplied);
        if (items == null) return null;
        var input = ArcaneCraftingInput.of(GRID_SIZE, GRID_SIZE, items);
        if (!recipe.matches(input, level)) return null;
        var output = recipe.assemble(input, level.registryAccess());
        var returns = PackagedPatternEncoding.returnedItems(recipe.getRemainingItems(input), 1);
        return PackagedOutputMatching.matchesWithAdditionalReturns(pattern, output, output.getCount(), returns) ? ThaumaturgePackagedStacks.save(level, items, new KeyCounter(), output) : null;
    }

    @Override
    public boolean advance(PackagedMachineOperation operation) {
        var level = operation.level();
        if (!(level.getBlockEntity(operation.position()) instanceof BlockEntityArcaneWorkbench workbench) || !workbench.getInventory().isEmpty()) return false;
        var holder = level.getRecipeManager().byKey(operation.recipeId()).orElse(null);
        if (holder == null || !(holder.value() instanceof ArcaneCraftingRecipe)) return false;
        var player = actor(operation, holder);
        if (player == null) return false;

        var items = ThaumaturgePackagedStacks.items(operation);
        if (items.size() != InventoryArcaneWorkbench.SIZE) throw new IllegalArgumentException("Invalid packaged arcane workbench grid");
        var inventory = new InventoryArcaneWorkbench();
        for (int slot = 0; slot < items.size(); slot++) inventory.setItem(slot, items.get(slot));
        var positioned = inventory.asPositionedArcaneCraftInput();
        var input = positioned.input().withPlayer(player);
        var store = new WorkbenchCraftingStore(inventory, player, positioned.left(), positioned.top(), input.width(), input.height());
        var context = workbench.craftingContext(player);
        var expected = ThaumaturgePackagedStacks.expected(operation);
        ItemStack output;
        try (var transaction = Transaction.openRoot()) {
            var result = NativeRecipeSelection.run(holder, player, () -> ArcaneCraftingTransaction.craft(context, player, input, store, transaction));
            output = result.output();
            if (!result.successful() || !PackagedOutputMatching.matches(operation, expected, output)) return false;
            transaction.commit();
        }
        for (var item : items) {
            if (!item.isEmpty()) operation.delivered(AEItemKey.of(item), item.getCount());
        }
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ThaumaturgePackagedStacks.returned(operation, inventory.getItem(slot));
        }
        ThaumaturgePackagedStacks.returned(operation, output);
        operation.complete();
        return true;
    }

    private static @Nullable ObjectList<ItemStack> grid(ArcaneCraftingRecipe recipe, KeyCounter supplied) {
        var remaining = new KeyCounter();
        remaining.addAll(supplied);
        var crystals = new ObjectArrayList<ItemStack>(InventoryArcaneWorkbench.CRYSTAL_SLOTS);
        for (var cost : recipe.crystalCost().entries()) {
            var crystal = EssentiaCrystalFactory.of(cost.aspect(), cost.amount());
            var key = AEItemKey.of(crystal);
            if (crystal.isEmpty() || crystals.size() == InventoryArcaneWorkbench.CRYSTAL_SLOTS || remaining.get(key) < cost.amount()) return null;
            remaining.remove(key, cost.amount());
            crystals.add(crystal);
        }
        remaining.removeZeros();
        int width = recipe instanceof ArcaneShapedCraftingRecipe shaped ? shaped.getWidth() : GRID_SIZE;
        var grid = PackagedCraftingGrid.assign(new ObjectArrayList<>(recipe.getIngredients()), width, GRID_SIZE, new KeyCounter[] { remaining });
        if (grid == null) return null;
        grid.addAll(crystals);
        while (grid.size() < InventoryArcaneWorkbench.SIZE) grid.add(ItemStack.EMPTY);
        return grid;
    }
}
