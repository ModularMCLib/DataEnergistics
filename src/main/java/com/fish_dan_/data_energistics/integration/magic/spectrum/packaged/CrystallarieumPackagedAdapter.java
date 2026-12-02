package com.fish_dan_.data_energistics.integration.magic.spectrum.packaged;

import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedRecipeAuthorization;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedBlockJob;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedDispatchState;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedPatternEncoding;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;

import appeng.api.crafting.IPatternDetails;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.EncodedProcessingPattern;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import de.dafuqs.spectrum.blocks.gemstone.SpectrumClusterBlock;
import de.dafuqs.spectrum.blocks.ink.sink.CrystallarieumBlockEntity;
import de.dafuqs.spectrum.recipe.crystallarieum.CrystallarieumAdditive;
import de.dafuqs.spectrum.recipe.crystallarieum.CrystallarieumRecipe;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Plants an ordered seed in the real machine and harvests its native mature block loot. */
@NullMarked
public final class CrystallarieumPackagedAdapter implements PackagedMachineAdapter, PackagedRecipeAuthorization {

    private static final ResourceLocation ID = SpectrumWorkshop.id("crystallarieum");
    private static final ObjectSet<ResourceLocation> WORKSTATIONS = ObjectSet.of(ID);
    private static final ObjectSet<ResourceLocation> CATEGORIES = ObjectSet.of(ID, SpectrumWorkshop.id("crystallarieum_growing"));
    private static final int PRODUCT_MINIMUM = 3;
    private static final int TICKS_PER_SECOND = 20;

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public ObjectSet<ResourceLocation> recipeTypes() {
        return CATEGORIES;
    }

    @Override
    public ObjectSet<ResourceLocation> workstationItemIds() {
        return WORKSTATIONS;
    }

    @Override
    public boolean recognizes(ServerLevel level, BlockPos position) {
        return level.isLoaded(position) && level.getBlockEntity(position) instanceof CrystallarieumBlockEntity;
    }

    @Override
    public @Nullable CompoundTag authorize(ServerPlayer player, ResourceLocation recipeId) {
        return SpectrumRecipeAuthorization.authorize(player, recipeId);
    }

    @Override
    public boolean authorized(ServerLevel level, ResourceLocation recipeId, @Nullable CompoundTag proof) {
        return SpectrumRecipeAuthorization.authorized(level, recipeId, proof);
    }

    private static @Nullable RecipeHolder<CrystallarieumRecipe> load(ServerLevel level, ResourceLocation id) {
        var holder = level.getRecipeManager().byKey(id).orElse(null);
        if (holder == null || !(holder.value() instanceof CrystallarieumRecipe)) return null;
        // The value type establishes the holder's recipe type.
        @SuppressWarnings("unchecked")
        var recipe = (RecipeHolder<CrystallarieumRecipe>) holder;
        return recipe;
    }

    @Override
    public @Nullable ItemStack completeEncoding(ServerLevel level, ResourceLocation recipeId, ItemStack pattern) {
        var holder = load(level, recipeId);
        var encoded = pattern.get(AEComponents.ENCODED_PROCESSING_PATTERN);
        if (holder == null || encoded == null) return null;
        var recipe = holder.value();
        var product = product(recipe);
        if (product.isEmpty()) return null;
        var inputs = PackagedPatternEncoding.suppliedInputs(encoded)[0];
        var matched = match(recipe, inputs);
        if (matched == null) matched = viewerInputs(recipe, encoded.sparseInputs());
        if (matched == null) return null;
        var use = new ObjectArrayList<GenericStack>(2);
        use.add(new GenericStack(matched.seed(), 1));
        if (matched.additive() != null) {
            var additive = (AEItemKey) matched.additive().what();
            long required = additiveAmount(recipe, additive.toStack());
            if (required == 0) return null;
            long amount = Math.max(required, matched.additive().amount());
            if (matched.seed().equals(additive)) {
                if (amount == Long.MAX_VALUE) return null;
                use.set(0, new GenericStack(additive, amount + 1));
            } else {
                use.add(new GenericStack(additive, amount));
            }
        }
        var copy = pattern.copy();
        copy.set(AEComponents.ENCODED_PROCESSING_PATTERN,
                new EncodedProcessingPattern(use, ObjectList.of(new GenericStack(AEItemKey.of(product), PRODUCT_MINIMUM))));
        return copy;
    }

    @Override
    public @Nullable CompoundTag prepare(ServerLevel level, BlockPos position, Direction face, ResourceLocation recipeId,
                                         IPatternDetails pattern, KeyCounter[] inputs) {
        if (!(level.getBlockEntity(position) instanceof CrystallarieumBlockEntity crystal) || !crystal.getItem(0).isEmpty() || !level.getBlockState(position.above()).isAir()) return null;
        var holder = load(level, recipeId);
        if (holder == null) return null;
        var recipe = holder.value();
        if (!recipe.getFluid().test(crystal.getFluidTank().getFluid())) return null;
        var counts = new KeyCounter();
        for (var group : inputs) counts.addAll(group);
        var chosen = match(recipe, counts);
        var product = product(recipe);
        if (chosen == null || !PackagedOutputMatching.matches(pattern, product, PRODUCT_MINIMUM)) return null;
        var plan = new CompoundTag();
        plan.put("seed", chosen.seed().toTag(level.registryAccess()));
        var additive = chosen.additive();
        if (additive != null) {
            long required = additiveAmount(recipe, ((AEItemKey) additive.what()).toStack());
            if (required == 0 || additive.amount() < required) return null;
            plan.put("additive", GenericStack.writeTag(level.registryAccess(), additive));
        }
        return plan;
    }

    @Override
    public LongList occupiedPositions(ServerLevel level, BlockPos position, CompoundTag preparation) {
        return LongList.of(position.asLong(), position.above().asLong());
    }

    @Override
    public boolean advance(PackagedMachineOperation operation) {
        var level = operation.level();
        var position = operation.position();
        if (!(level.getBlockEntity(position) instanceof CrystallarieumBlockEntity crystal)) return false;
        var holder = load(level, operation.recipeId());
        if (holder == null) return false;
        var above = position.above();
        var plan = operation.progress();
        if (!plan.getBoolean("started")) {
            var recipe = holder.value();
            if (!level.getBlockState(above).isAir() || !crystal.getItem(0).isEmpty() || !recipe.getFluid().test(crystal.getFluidTank().getFluid()) || !this.authorized(level, operation.recipeId(), plan.getCompound(PackagedDispatchState.RECIPE_AUTHORIZATION))) return false;
            var seed = AEItemKey.fromTag(level.registryAccess(), plan.getCompound("seed"));
            if (seed == null) throw new IllegalArgumentException("Invalid Crystallarieum seed in saved job " + operation.id());
            var first = recipe.getGrowthStages().getFirst();
            PackagedMachineClaims.get(level).nativeChange(operation.id(), () -> level.setBlockAndUpdate(above, first));
            if (level.getBlockState(above) != first) return false;
            var job = PackagedBlockJob.markController(crystal, operation, occupiedPositions(level, position, plan));
            operation.delivered(seed, 1);
            plan.putBoolean("started", true);
            operation.changed();
            crystal.onTopBlockChange(first, holder);
            refillAdditive(operation, crystal);
            job.putBoolean("ready", true);
            return true;
        }

        if (!PackagedBlockJob.owns(crystal, operation.id())) return false;
        if (level.getBlockState(above) != holder.value().getGrowthStages().getLast()) return refillAdditive(operation, crystal);

        harvest(operation, above);
        returnAdditive(operation, crystal);
        var additive = additiveKey(operation);
        if (additive != null) {
            // Release unused additive stock from the provider's input escrow into its ME returns.
            long unused = operation.available(additive).longValueExact();
            if (unused > 0) {
                operation.delivered(additive, unused);
                operation.returned(additive, unused);
            }
        }
        operation.complete();
        return true;
    }

    public static void tick(Level level, CrystallarieumBlockEntity crystal, Runnable tick) {
        if (level instanceof ServerLevel server) {
            var job = PackagedBlockJob.active(crystal, server);
            if (job != null) {
                if (PackagedBlockJob.ready(server, job)) {
                    PackagedMachineClaims.get(server).nativeChange(job.getUUID("operation"), tick);
                }
                return;
            }
        }
        tick.run();
    }

    private static void harvest(PackagedMachineOperation operation, BlockPos position) {
        var level = operation.level();
        var state = level.getBlockState(position);
        var loot = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(position))
                .withParameter(LootContextParams.TOOL, ItemStack.EMPTY);
        var drops = state.getDrops(loot);
        PackagedMachineClaims.get(level).nativeChange(operation.id(), () -> {
            if (!level.setBlockAndUpdate(position, Blocks.AIR.defaultBlockState())) {
                throw new IllegalStateException("Could not harvest the Crystallarieum at " + position);
            }
        });
        for (var drop : drops) PackagedBlockJob.collect(operation, drop);
    }

    private static @Nullable AEItemKey additiveKey(PackagedMachineOperation operation) {
        var plan = operation.progress();
        if (!plan.contains("additive")) return null;
        var stack = GenericStack.readTag(operation.level().registryAccess(), plan.getCompound("additive"));
        if (stack == null || !(stack.what() instanceof AEItemKey key)) {
            throw new IllegalArgumentException("Invalid Crystallarieum additive in saved job " + operation.id());
        }
        return key;
    }

    private static boolean refillAdditive(PackagedMachineOperation operation, CrystallarieumBlockEntity crystal) {
        if (!crystal.getItem(0).isEmpty()) return false;
        var key = additiveKey(operation);
        if (key == null) return false;
        long available = operation.available(key).longValueExact();
        if (available == 0) return false;
        var stack = key.toStack();
        stack.setCount((int) Math.min(available, crystal.getMaxStackSize(stack)));
        crystal.setItem(0, stack);
        crystal.inventoryChanged();
        PackagedBlockJob.deliver(operation, stack);
        return true;
    }

    private static void returnAdditive(PackagedMachineOperation operation, CrystallarieumBlockEntity crystal) {
        var supplied = additiveKey(operation);
        var remaining = crystal.getItem(0);
        if (!remaining.isEmpty() && supplied != null && supplied.equals(AEItemKey.of(remaining))) {
            PackagedBlockJob.collect(operation, crystal.removeItemNoUpdate(0));
            crystal.inventoryChanged();
        }
        PackagedBlockJob.clear(crystal);
    }

    @Override
    public boolean recoverRemoved(PackagedMachineOperation operation) {
        var level = operation.level();
        var pos = operation.position();
        if (!level.isLoaded(pos)) return false;
        if (operation.progress().getBoolean("started") && level.getBlockEntity(pos) instanceof CrystallarieumBlockEntity crystal && PackagedBlockJob.owns(crystal, operation.id())) {
            var recipe = load(level, operation.recipeId());
            if (recipe != null && recipe.value().getGrowthStages().contains(level.getBlockState(pos.above()))) {
                harvest(operation, pos.above());
            }
            returnAdditive(operation, crystal);
        }
        return true;
    }

    private static ItemStack product(CrystallarieumRecipe recipe) {
        if (recipe.getGrowthStages().isEmpty() || recipe.getAdditionalResults().isEmpty() || !(recipe.getGrowthStages().getLast().getBlock() instanceof SpectrumClusterBlock cluster) || cluster.getGrowthStage() != SpectrumClusterBlock.GrowthStage.CLUSTER) return ItemStack.EMPTY;
        return recipe.getAdditionalResults().getFirst();
    }

    private static @Nullable Inputs match(CrystallarieumRecipe recipe, KeyCounter inputs) {
        if (inputs.size() > 2) return null;
        for (var seedEntry : inputs) {
            if (!(seedEntry.getKey() instanceof AEItemKey seedKey)) continue;
            if (!recipe.getIngredientStack().test(seedKey.toStack())) continue;
            GenericStack additive = null;
            boolean valid = true;
            for (var entry : inputs) {
                long count = entry.getLongValue() - (entry.getKey().equals(seedKey) ? 1 : 0);
                if (count == 0) continue;
                if (count < 0 || additive != null || !(entry.getKey() instanceof AEItemKey key) || recipe.getAdditive(key.toStack()) == CrystallarieumAdditive.EMPTY) {
                    valid = false;
                    break;
                }
                additive = new GenericStack(key, count);
            }
            if (valid && (additive != null || recipe.growsWithoutAdditive())) return new Inputs(seedKey, additive);
        }
        return null;
    }

    private static @Nullable Inputs viewerInputs(CrystallarieumRecipe recipe, Iterable<@Nullable GenericStack> inputs) {
        // The viewer also lists the first bud and alternatives for every additive.
        AEItemKey seed = null;
        for (var stack : inputs) {
            if (stack != null && stack.what() instanceof AEItemKey key && recipe.getIngredientStack().test(key.toStack())) {
                seed = key;
                break;
            }
        }
        if (seed == null) return null;
        if (recipe.growsWithoutAdditive()) return new Inputs(seed, null);
        for (var stack : inputs) {
            if (stack != null && stack.what() instanceof AEItemKey key) {
                long amount = stack.amount() - (key.equals(seed) ? 1 : 0);
                if (amount > 0 && additiveAmount(recipe, key.toStack()) > 0) {
                    return new Inputs(seed, new GenericStack(key, amount));
                }
            }
        }
        return null;
    }

    private static long additiveAmount(CrystallarieumRecipe recipe, ItemStack stack) {
        var additive = recipe.getAdditive(stack);
        int growth = (int) (TICKS_PER_SECOND * additive.growthAccelerationMod());
        if (growth <= 0) return 0;
        if (additive.consumeChancePerSecond() <= 0 || recipe.growsWithoutAdditive()) return 1;
        long stageTicks = (long) TICKS_PER_SECOND * recipe.getSecondsPerGrowthStage();
        long stages = recipe.getGrowthStages().size() - 1L;
        return Math.max(1L, Math.multiplyExact(Math.ceilDiv(stageTicks, growth), stages));
    }

    private record Inputs(AEItemKey seed, @Nullable GenericStack additive) {}
}
