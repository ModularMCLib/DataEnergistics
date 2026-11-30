package com.fish_dan_.data_energistics.common.crafting.packaged.execution;

import com.fish_dan_.data_energistics.api.crafting.dispatch.CountedCraftingAdmission;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedRecipeAuthorization;
import com.fish_dan_.data_energistics.api.registry.connector.ConnectorLink;
import com.fish_dan_.data_energistics.api.registry.connector.ConnectorPolicy;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedBatchPattern;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedRecipeCatalog;
import com.fish_dan_.data_energistics.common.crafting.packaged.reusable.PackagedReusableState;
import com.fish_dan_.data_energistics.common.crafting.pattern.EncodedPatternRecipeReference;
import com.fish_dan_.data_energistics.common.crafting.trinity.dispatch.capacity.AdaptiveLinkAllocationPlanner;
import com.fish_dan_.data_energistics.common.entrypoint.DataEnergisticsEntrypointLoader;
import com.fish_dan_.data_energistics.common.item.patternprovider.PackagedRecoveryItem;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedRecoveryStore;

import appeng.api.crafting.IPatternDetails;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.helpers.patternprovider.PatternProviderReturnInventory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Per-provider operations and independent machine-family policies. World objects are resolved afresh each tick. */
public final class PackagedDispatchState {

    public static final String RECIPE_AUTHORIZATION = "recipe_authorization";
    private static final int TICK_OPERATIONS = 32;
    private final ObjectList<PackagedOperationState> operations = new ObjectArrayList<>();
    private final Object2IntOpenHashMap<ResourceLocation> cursors = new Object2IntOpenHashMap<>();
    private final Object2ObjectLinkedOpenHashMap<ResourceLocation, ConnectorPolicy> policies = new Object2ObjectLinkedOpenHashMap<>();
    private CompoundTag recipeAuthorizations = new CompoundTag();
    private int tickCursor;
    private @Nullable UUID recoveryReceipt;
    @Getter
    private PackagedReusableState reusable = new PackagedReusableState();

    public int pendingOperations() {
        return this.operations.size() + this.reusable.pendingOperations();
    }

    public boolean hasWork() {
        return this.recoveryReceipt == null && (!this.operations.isEmpty() || this.reusable.hasWork());
    }

    /** Freezes the source and escrows its exact assets before vanilla drop conversion can truncate long counts. */
    public ItemStack prepareRecoveryDrop(ServerLevel level, BlockPos origin, String kind, PatternProviderReturnInventory returns) {
        if (this.recoveryReceipt == null) {
            if (this.operations.isEmpty() && returns.isEmpty() && !this.reusable.hasState()) return ItemStack.EMPTY;
            var state = new CompoundTag();
            save(state, level.registryAccess());
            var receipt = UUID.randomUUID();
            PackagedRecoveryStore.get(level).deposit(receipt, origin, kind, state, returns.writeToTag(level.registryAccess()));
            this.recoveryReceipt = receipt;
            this.reusable.freeze();
            returns.clear();
        }
        return PackagedRecoveryItem.create(level, origin, this.recoveryReceipt);
    }

    /** Restores once into an empty same-kind host at the original position. Failed checks never consume the receipt. */
    public boolean restoreRecovery(ServerLevel level, BlockPos origin, String kind, ItemStack receipt, PatternProviderReturnInventory returns) {
        UUID id = PackagedRecoveryItem.receipt(level, origin, receipt);
        if (id == null || !returns.isEmpty() || (!this.operations.isEmpty() || this.reusable.hasState()) && !id.equals(this.recoveryReceipt)) return false;
        var store = PackagedRecoveryStore.get(level);
        var payload = store.inspect(id, origin, kind);
        if (payload == null) return false;
        var restored = load(payload.getCompound("state"), level.registryAccess());
        var encodedReturns = payload.getList("returns", Tag.TAG_COMPOUND);
        if (restored.recoveryReceipt != null || encodedReturns.size() > returns.size()) throw new IllegalArgumentException("Invalid recovery destination state");
        for (int slot = 0; slot < encodedReturns.size(); slot++) {
            var entry = encodedReturns.getCompound(slot);
            if (!entry.isEmpty()) {
                var stack = GenericStack.readTag(level.registryAccess(), entry);
                if (stack == null || stack.amount() <= 0) throw new IllegalArgumentException("Invalid packaged recovery return amount");
            }
        }
        this.operations.clear();
        this.operations.addAll(restored.operations);
        this.policies.clear();
        this.policies.putAll(restored.policies);
        this.cursors.clear();
        this.cursors.putAll(restored.cursors);
        this.recipeAuthorizations = restored.recipeAuthorizations.copy();
        this.tickCursor = 0;
        this.recoveryReceipt = null;
        this.reusable = restored.reusable;
        returns.readFromTag(encodedReturns, level.registryAccess());
        store.redeem(id);
        return true;
    }

    public void ensureCanClear() {
        if ((!this.operations.isEmpty() || this.reusable.hasState()) && this.recoveryReceipt == null) throw new IllegalStateException("Cannot erase packaged tasks before recovery handoff");
    }

    public ConnectorPolicy policy(ResourceLocation group) {
        return this.policies.getOrDefault(group, ConnectorPolicy.ROUND_ROBIN);
    }

    public void policy(ResourceLocation group, ConnectorPolicy policy) {
        this.policies.put(group, policy);
    }

    public boolean authorizePatterns(ServerPlayer player, InternalInventory patterns) {
        boolean changed = false;
        for (var pattern : patterns) changed |= authorizePattern(player, pattern);
        return changed;
    }

    public boolean authorizePattern(ServerPlayer player, ItemStack pattern) {
        if (player instanceof FakePlayer) return false;
        var reference = EncodedPatternRecipeReference.get(pattern);
        if (reference == null) return false;
        var recipe = EncodedPatternRecipeReference.getProcessingRecipeId(pattern);
        if (recipe == null) return false;

        var catalog = DataEnergisticsEntrypointLoader.snapshot().packagedCrafting();
        for (var adapter : catalog.forType(reference.recipeTypeId())) {
            if (!(adapter instanceof PackagedRecipeAuthorization research)) continue;
            String id = recipe.toString();
            if (authorized(player.serverLevel(), adapter, recipe)) continue;
            var proof = research.authorize(player, recipe);
            if (proof == null) continue;
            this.recipeAuthorizations.put(id, proof);
            for (var operation : this.operations) {
                if (recipe.equals(operation.recipeId()) && catalog.adapter(operation.adapterId()) instanceof PackagedRecipeAuthorization && !operation.machineReleased()) {
                    operation.progress().put(RECIPE_AUTHORIZATION, proof.copy());
                }
            }
            return true;
        }
        return false;
    }

    private boolean authorized(ServerLevel level, PackagedMachineAdapter adapter, ResourceLocation recipe) {
        return !(adapter instanceof PackagedRecipeAuthorization research) || research.authorized(level, recipe, this.recipeAuthorizations.get(recipe.toString()) instanceof CompoundTag proof ? proof : null);
    }

    private void saveAuthorization(PackagedMachineAdapter adapter, ResourceLocation recipe, CompoundTag progress) {
        if (adapter instanceof PackagedRecipeAuthorization && this.recipeAuthorizations.get(recipe.toString()) instanceof CompoundTag proof) {
            progress.put(RECIPE_AUTHORIZATION, proof.copy());
        }
    }

    /**
     * Read-only capacity preparation; commit revalidates every selected machine and owns the complete scaled envelope.
     */
    public @Nullable CountedCraftingAdmission prepareBatch(ServerLevel level, PackagedRecipeCatalog catalog,
                                                           IPatternDetails pattern, KeyCounter[] prototype, long requestedCount,
                                                           ObjectList<ConnectorLink> remote, ObjectList<ConnectorLink> adjacent,
                                                           @Nullable ConnectorPolicy routePolicy, BooleanSupplier available, Runnable success) {
        if (requestedCount <= 0) throw new IllegalArgumentException("Packaged batch count must be positive");
        if (this.recoveryReceipt != null || !available.getAsBoolean()) return null;
        var stack = pattern.getDefinition().getReadOnlyStack();
        var reference = EncodedPatternRecipeReference.get(stack);
        var recipe = EncodedPatternRecipeReference.getProcessingRecipeId(stack);
        if (reference == null || recipe == null) return null;
        long bounded = requestedCount;
        for (var input : prototype) for (var entry : input) {
            if (entry.getLongValue() <= 0) throw new IllegalArgumentException("Invalid packaged input prototype");
            bounded = Math.min(bounded, Long.MAX_VALUE / entry.getLongValue());
        }
        for (var output : pattern.getOutputs()) bounded = Math.min(bounded, Long.MAX_VALUE / output.amount());
        var claims = PackagedMachineClaims.get(level);
        for (var links : ObjectList.of(remote, adjacent)) {
            for (var adapter : catalog.forType(reference.recipeTypeId())) {
                if (!authorized(level, adapter, recipe)) continue;
                var routing = routePolicy == null ? policy(adapter.id()) : routePolicy;
                var admission = prepareSplitBatch(level, adapter, reference.recipeTypeId(), recipe, pattern, prototype, bounded, links,
                        routing, claims, available, success);
                if (admission != null) return admission;
            }
        }
        return null;
    }

    /** Builds one admission that spreads a counted request over every available remote machine. */
    private @Nullable CountedCraftingAdmission prepareSplitBatch(ServerLevel level, PackagedMachineAdapter adapter,
                                                                 ResourceLocation recipeTypeId, ResourceLocation recipe,
                                                                 IPatternDetails pattern,
                                                                 KeyCounter[] prototype, long requestedCount,
                                                                 ObjectList<ConnectorLink> links, ConnectorPolicy routing,
                                                                 PackagedMachineClaims claims, BooleanSupplier available,
                                                                 Runnable success) {
        var candidates = candidates(links);
        if (candidates.isEmpty()) return null;
        int start = routing == ConnectorPolicy.ROUND_ROBIN ?
                Math.floorMod(this.cursors.getInt(adapter.id()), candidates.size()) : 0;
        long[] capacities = new long[candidates.size()];
        for (int offset = 0; offset < candidates.size(); offset++) {
            int index = (start + offset) % candidates.size();
            var link = candidates.get(index);
            if (!level.isLoaded(link.position()) || !adapter.supportsRecipe(level, link.position(),
                    recipeTypeId, recipe) ||
                    !claims.available(link.position()))
                continue;
            long capacity = adapter.batchCapacity(level, link.position(), link.side(), recipe, pattern, prototype, requestedCount);
            if (capacity < 0 || capacity > requestedCount) throw new IllegalStateException("Invalid packaged machine batch capacity");
            capacities[index] = capacity;
        }
        while (true) {
            var allocationPlan = AdaptiveLinkAllocationPlanner.plan(
                    capacities,
                    requestedCount,
                    start,
                    routing);
            long[] allocation = allocationPlan.counts();
            long admitted = 0;
            for (long count : allocation) admitted = Math.addExact(admitted, count);
            if (admitted == 0) return null;
            var prepared = new ObjectArrayList<PreparedTarget>();
            boolean retry = false;
            for (int offset = 0; offset < candidates.size(); offset++) {
                int index = (start + offset) % candidates.size();
                long count = allocation[index];
                if (count == 0) continue;
                var link = candidates.get(index);
                IPatternDetails batch = count == 1 ? pattern : new PackagedBatchPattern(pattern, count);
                var inputs = scaledInputs(prototype, count);
                var preparation = adapter.prepare(level, link.position(), link.side(), recipe, batch, inputs);
                if (preparation == null) {
                    capacities[index] = 0;
                    retry = true;
                    break;
                }
                var occupied = adapter.occupiedPositions(level, link.position(), preparation);
                boolean unavailable = false;
                for (long occupiedPosition : occupied) {
                    if (!level.isLoaded(BlockPos.of(occupiedPosition)) || !claims.available(BlockPos.of(occupiedPosition))) {
                        unavailable = true;
                        break;
                    }
                }
                if (unavailable) {
                    capacities[index] = 0;
                    retry = true;
                    break;
                }
                prepared.add(new PreparedTarget(index, link, count, batch, inputs));
            }
            if (retry) continue;
            return new SplitAdmission(level, adapter, recipeTypeId, recipe, pattern, prototype, prepared,
                    allocationPlan.nextCursor(),
                    claims, available, success);
        }
    }

    private record PreparedTarget(int candidateIndex, ConnectorLink link, long count, IPatternDetails pattern,
                                  KeyCounter[] inputs) {}

    private final class SplitAdmission implements CountedCraftingAdmission {

        private final ServerLevel level;
        private final PackagedMachineAdapter adapter;
        private final ResourceLocation recipeTypeId;
        private final ResourceLocation recipe;
        private final IPatternDetails originalPattern;
        private final KeyCounter[] prototype;
        private final long count;
        private final ObjectList<PreparedTarget> prepared;
        private final int nextCursor;
        private final PackagedMachineClaims claims;
        private final BooleanSupplier available;
        private final Runnable success;
        private boolean attempted;
        private boolean transferred;

        private SplitAdmission(ServerLevel level, PackagedMachineAdapter adapter, ResourceLocation recipeTypeId,
                               ResourceLocation recipe,
                               IPatternDetails originalPattern, KeyCounter[] prototype,
                               ObjectList<PreparedTarget> prepared, int nextCursor,
                               PackagedMachineClaims claims, BooleanSupplier available, Runnable success) {
            this.level = level;
            this.adapter = adapter;
            this.recipeTypeId = recipeTypeId;
            this.recipe = recipe;
            this.originalPattern = originalPattern;
            this.prototype = prototype;
            this.count = prepared.stream().mapToLong(PreparedTarget::count).sum();
            this.prepared = prepared;
            this.nextCursor = nextCursor;
            this.claims = claims;
            this.available = available;
            this.success = success;
        }

        @Override
        public long count() {
            return this.count;
        }

        @Override
        public boolean hasTransferredInputOwnership() {
            return this.transferred;
        }

        @Override
        public boolean commit(KeyCounter[] supplied) {
            if (this.attempted || supplied != this.prototype)
                throw new IllegalStateException("Packaged admission must commit its original prototype once");
            this.attempted = true;
            if (PackagedDispatchState.this.recoveryReceipt != null || !this.available.getAsBoolean() || !authorized(this.level, this.adapter, this.recipe)) return false;
            var committed = new ObjectArrayList<PackagedOperationState>();
            try {
                for (var target : this.prepared) {
                    var link = target.link();
                    if (!this.level.isLoaded(link.position()) || !this.adapter.supportsRecipe(this.level,
                            link.position(), this.recipeTypeId, this.recipe) ||
                            !this.claims.available(link.position())) {
                        releaseClaims(committed);
                        return false;
                    }
                    var actualInputs = scaledInputs(supplied, target.count());
                    if (!sameInputs(target.inputs(), actualInputs)) {
                        releaseClaims(committed);
                        return false;
                    }
                    long currentCapacity = this.adapter.batchCapacity(this.level, link.position(), link.side(),
                            this.recipe, this.originalPattern, supplied, target.count());
                    if (currentCapacity != target.count()) {
                        releaseClaims(committed);
                        return false;
                    }
                    var current = this.adapter.prepare(this.level, link.position(), link.side(), this.recipe,
                            target.pattern(), actualInputs);
                    if (current == null) {
                        releaseClaims(committed);
                        return false;
                    }
                    var positions = this.adapter.occupiedPositions(this.level, link.position(), current);
                    boolean unavailable = false;
                    for (long occupiedPosition : positions) {
                        if (!this.level.isLoaded(BlockPos.of(occupiedPosition)) || !this.claims.available(BlockPos.of(occupiedPosition))) {
                            unavailable = true;
                            break;
                        }
                    }
                    if (unavailable) {
                        releaseClaims(committed);
                        return false;
                    }
                    PackagedOutputMatching.save(target.pattern(), current, this.level.registryAccess());
                    saveAuthorization(this.adapter, this.recipe, current);
                    var operation = new PackagedOperationState(this.adapter.id(), this.recipe, link.position(), link.side(),
                            current, actualInputs, positions);
                    if (!this.claims.acquireAll(positions, operation.id(), operation.progress().getLongArray("changing_positions"))) {
                        releaseClaims(committed);
                        return false;
                    }
                    committed.add(operation);
                }
                PackagedDispatchState.this.operations.addAll(committed);
                this.transferred = true;
                for (var input : supplied) input.clear();
                PackagedDispatchState.this.cursors.put(this.adapter.id(), this.nextCursor);
                this.success.run();
                return true;
            } catch (RuntimeException exception) {
                releaseClaims(committed);
                throw exception;
            }
        }

        private void releaseClaims(ObjectList<PackagedOperationState> committed) {
            for (var operation : committed) this.claims.releaseAll(operation.occupiedPositions(), operation.id());
        }
    }

    private static KeyCounter[] scaledInputs(KeyCounter[] prototype, long count) {
        var inputs = new KeyCounter[prototype.length];
        for (int i = 0; i < inputs.length; i++) {
            inputs[i] = new KeyCounter();
            for (var entry : prototype[i]) inputs[i].add(entry.getKey(), Math.multiplyExact(entry.getLongValue(), count));
        }
        return inputs;
    }

    private static boolean sameInputs(KeyCounter[] expected, KeyCounter[] actual) {
        for (int i = 0; i < expected.length; i++) {
            for (var entry : expected[i]) if (actual[i].get(entry.getKey()) != entry.getLongValue()) return false;
            for (var entry : actual[i]) if (expected[i].get(entry.getKey()) != entry.getLongValue()) return false;
        }
        return true;
    }

    private static ObjectList<ConnectorLink> candidates(ObjectList<ConnectorLink> links) {
        var candidates = new ObjectArrayList<ConnectorLink>();
        var seen = new LongOpenHashSet();
        for (var link : links) {
            if (link.mode().supportsInput() && seen.add(link.position().asLong())) candidates.add(link);
        }
        return candidates;
    }

    public boolean dispatch(ServerLevel level, PackagedRecipeCatalog catalog, IPatternDetails pattern,
                            KeyCounter[] inputs, ObjectList<ConnectorLink> remote, ObjectList<ConnectorLink> adjacent) {
        if (this.recoveryReceipt != null) return false;
        var stack = pattern.getDefinition().getReadOnlyStack();
        var reference = EncodedPatternRecipeReference.get(stack);
        var recipe = EncodedPatternRecipeReference.getProcessingRecipeId(stack);
        if (reference == null || recipe == null) return false;
        var claims = PackagedMachineClaims.get(level);
        for (var adapter : catalog.forType(reference.recipeTypeId())) {
            if (dispatchGroup(level, adapter, reference.recipeTypeId(), claims, recipe, pattern, inputs, remote))
                return true;
        }
        for (var adapter : catalog.forType(reference.recipeTypeId())) {
            if (dispatchGroup(level, adapter, reference.recipeTypeId(), claims, recipe, pattern, inputs, adjacent))
                return true;
        }
        return false;
    }

    private boolean dispatchGroup(ServerLevel level, PackagedMachineAdapter adapter, ResourceLocation recipeTypeId,
                                  PackagedMachineClaims claims,
                                  ResourceLocation recipe, IPatternDetails pattern, KeyCounter[] inputs,
                                  ObjectList<ConnectorLink> links) {
        if (!authorized(level, adapter, recipe)) return false;
        // Keep unloaded links in the ordering so loading a chunk cannot move the round-robin cursor.
        var candidates = candidates(links);
        if (candidates.isEmpty()) return false;
        int start = policy(adapter.id()) == ConnectorPolicy.ROUND_ROBIN ? Math.floorMod(this.cursors.getInt(adapter.id()), candidates.size()) : 0;
        for (int offset = 0; offset < candidates.size(); offset++) {
            int index = (start + offset) % candidates.size();
            var link = candidates.get(index);
            if (!level.isLoaded(link.position()) || !adapter.supportsRecipe(level, link.position(),
                    recipeTypeId, recipe))
                continue;
            if (!claims.available(link.position())) continue;
            var preparation = adapter.prepare(level, link.position(), link.side(), recipe, pattern, inputs);
            if (preparation == null) continue;
            var occupied = adapter.occupiedPositions(level, link.position(), preparation);
            boolean unloaded = false;
            for (long occupiedPosition : occupied) {
                if (!level.isLoaded(BlockPos.of(occupiedPosition))) {
                    unloaded = true;
                    break;
                }
            }
            if (unloaded) continue;
            PackagedOutputMatching.save(pattern, preparation, level.registryAccess());
            saveAuthorization(adapter, recipe, preparation);
            var operation = new PackagedOperationState(adapter.id(), recipe, link.position(), link.side(), preparation, inputs, occupied);
            if (!claims.acquireAll(operation.occupiedPositions(), operation.id(), operation.progress().getLongArray("changing_positions"))) continue;
            this.operations.add(operation);
            for (var input : inputs) input.clear();
            this.cursors.put(adapter.id(), (index + 1) % candidates.size());
            return true;
        }
        return false;
    }

    public boolean tick(ServerLevel level, PackagedRecipeCatalog catalog, MEStorage returns, IActionSource source) {
        if (this.recoveryReceipt != null) return false;
        int work = Math.min(TICK_OPERATIONS, this.operations.size());
        boolean changed = this.reusable.tick(level, returns, source);
        while (work-- > 0 && !this.operations.isEmpty()) {
            this.tickCursor = Math.floorMod(this.tickCursor, this.operations.size());
            var operation = this.operations.get(this.tickCursor);
            var adapter = catalog.adapter(operation.adapterId());
            var claims = PackagedMachineClaims.get(level);
            if (!operation.machineReleased()) {
                if (claims.structureRemoved(operation.id())) {
                    changed |= adapter == null ? operation.retireRemovedStructure() : operation.recoverRemoved(level, adapter);
                } else if (adapter != null && claims.acquireAll(operation.occupiedPositions(), operation.id(), operation.progress().getLongArray("changing_positions"))) {
                    changed |= operation.advance(level, adapter);
                }
            }
            changed |= operation.flush(returns, source);
            if (operation.settled()) {
                operation.releaseMachine(level);
                this.operations.remove(this.tickCursor);
                changed = true;
            } else {
                this.tickCursor++;
            }
        }
        return changed;
    }

    /** Recovers physical assets for escrow without requiring a player to redeem its voucher. */
    public boolean recoverDetached(ServerLevel level, PackagedRecipeCatalog catalog) {
        boolean changed = this.reusable.recoverDetached(level);
        for (var operation : this.operations) {
            var adapter = catalog.adapter(operation.adapterId());
            if (adapter != null) changed |= operation.recoverDetached(level, adapter);
        }
        return changed;
    }

    public boolean hasReservedMachines() {
        return this.operations.stream().anyMatch(operation -> !operation.machineReleased()) || this.reusable.hasReservedMachines();
    }

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("reusable", this.reusable.save(registries));
        if (!this.recipeAuthorizations.isEmpty()) tag.put("recipe_authorizations", this.recipeAuthorizations.copy());
        if (this.recoveryReceipt != null) tag.putUUID("recovery_receipt", this.recoveryReceipt);
        var tasks = new ListTag();
        for (var operation : this.operations) tasks.add(operation.save(registries));
        tag.put("operations", tasks);
        var groups = new ListTag();
        var ids = new ObjectArrayList<>(this.cursors.keySet());
        for (var id : this.policies.keySet()) if (!ids.contains(id)) ids.add(id);
        for (var id : ids) {
            var group = new CompoundTag();
            group.putString("id", id.toString());
            group.putString("policy", policy(id).name());
            group.putInt("cursor", this.cursors.getInt(id));
            groups.add(group);
        }
        tag.put("groups", groups);
    }

    public static PackagedDispatchState load(CompoundTag tag, HolderLookup.Provider registries) {
        var state = new PackagedDispatchState();
        if (tag.isEmpty()) return state;
        if (!tag.contains("reusable", Tag.TAG_COMPOUND)) throw new IllegalArgumentException("Missing packaged reusable state");
        state.reusable = PackagedReusableState.load(tag.getCompound("reusable"), registries);
        state.recipeAuthorizations = tag.getCompound("recipe_authorizations").copy();
        if (tag.contains("recovery_receipt")) {
            if (!tag.hasUUID("recovery_receipt")) throw new IllegalArgumentException("Invalid packaged recovery receipt");
            state.recoveryReceipt = tag.getUUID("recovery_receipt");
            state.reusable.freeze();
        }
        var positions = new LongOpenHashSet();
        var tasks = tag.getList("operations", Tag.TAG_COMPOUND);
        for (int index = 0; index < tasks.size(); index++) {
            var operation = PackagedOperationState.load(tasks.getCompound(index), registries);
            for (long occupied : operation.occupiedPositions()) {
                if (!positions.add(occupied)) throw new IllegalArgumentException("Overlapping packaged operation targets");
            }
            state.operations.add(operation);
        }
        var groups = tag.getList("groups", Tag.TAG_COMPOUND);
        for (int index = 0; index < groups.size(); index++) {
            var group = groups.getCompound(index);
            var id = ResourceLocation.parse(group.getString("id"));
            int cursor = group.getInt("cursor");
            if (cursor < 0 || state.cursors.containsKey(id)) throw new IllegalArgumentException("Invalid packaged group cursor");
            state.cursors.put(id, cursor);
            state.policies.put(id, ConnectorPolicy.valueOf(group.getString("policy")));
        }
        return state;
    }
}
