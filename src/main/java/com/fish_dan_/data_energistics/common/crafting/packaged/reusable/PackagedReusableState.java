package com.fish_dan_.data_energistics.common.crafting.packaged.reusable;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.crafting.dispatch.CountedCraftingAdmission;
import com.fish_dan_.data_energistics.api.crafting.dispatch.CountedCraftingTarget;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineAdapter;
import com.fish_dan_.data_energistics.api.crafting.packaged.PackagedMachineOperation;
import com.fish_dan_.data_energistics.api.crafting.reusable.ReusableInputRule;
import com.fish_dan_.data_energistics.api.crafting.reusable.dispatch.ReusableCraftingAdmission;
import com.fish_dan_.data_energistics.api.crafting.reusable.dispatch.ReusableCraftingCustodyCensus;
import com.fish_dan_.data_energistics.api.crafting.reusable.dispatch.ReusableCraftingProviderAdapter;
import com.fish_dan_.data_energistics.api.crafting.reusable.dispatch.ReusableCraftingRequest;
import com.fish_dan_.data_energistics.api.crafting.reusable.dispatch.ReusableCraftingRequest.Target;
import com.fish_dan_.data_energistics.api.crafting.reusable.dispatch.ReusableCraftingSessionView;
import com.fish_dan_.data_energistics.api.crafting.reusable.dispatch.ReusableCraftingSessionView.AppendReceipt;
import com.fish_dan_.data_energistics.api.crafting.reusable.dispatch.ReusableCraftingSessionView.Settlement;
import com.fish_dan_.data_energistics.api.registry.connector.ConnectorLink;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedOperationState;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedBatchPattern;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedOutputMatching;
import com.fish_dan_.data_energistics.common.crafting.pattern.EncodedPatternRecipeReference;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternIdentity;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.custody.ReusableCustodyAggregation;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.endpoint.PersistentReusableCraftingEndpoint;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.endpoint.PersistentReusableCraftingEndpoint.Binding;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.endpoint.PersistentReusableCraftingEndpoint.Host;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.endpoint.PersistentReusableCraftingEndpoint.NativeResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.endpoint.ReusableCraftingEndpointNbtCodec;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.session.ReusableInputSession.Identity;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.session.ReusableInputSession.Operation;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.session.ReusableInputSession.ToolOutcome;
import com.fish_dan_.data_energistics.common.entrypoint.DataEnergisticsEntrypointLoader;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternPublicationSignature;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedMachineClaims;
import com.fish_dan_.data_energistics.common.world.packaged.PackagedRecoveryJournal;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.Nullable;

import java.math.BigInteger;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Persistent custody for asynchronous native machines. Live query adapters are never saved or retained. */
public final class PackagedReusableState {

    public static final ResourceLocation MODE = Data_Energistics.id("packaged_reusable");
    private final UUID providerId;
    private final Object2ObjectLinkedOpenHashMap<String, Entry> entries = new Object2ObjectLinkedOpenHashMap<>();
    private final Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> outputs = new Object2ObjectLinkedOpenHashMap<>();
    private final ReusableCustodyAggregation custody = new ReusableCustodyAggregation();
    private boolean frozen;

    public PackagedReusableState() {
        this(UUID.randomUUID());
    }

    private PackagedReusableState(UUID providerId) {
        this.providerId = providerId;
    }

    public boolean hasWork() {
        return !frozen && (!outputs.isEmpty() || entries.values().stream().anyMatch(entry -> entry.endpoint.hasResidentSession()));
    }

    public int pendingOperations() {
        int count = 0;
        for (Entry entry : entries.values()) if (entry.endpoint.hasResidentSession()) count++;
        return count;
    }

    /** Includes settled custody history, which must survive dismantling and later CPU receipt reconciliation. */
    public boolean hasState() {
        return !entries.isEmpty() || !outputs.isEmpty();
    }

    public void freeze() {
        frozen = true;
    }

    /** Detached sessions retain their accounting, but cannot keep recovered world machines reserved. */
    public boolean recoverDetached(ServerLevel level) {
        boolean changed = false;
        for (Entry entry : entries.values()) {
            NativeWork work = entry.work;
            if (work == null || work.released) continue;
            var adapter = machine(entry);
            if (adapter == null) continue;
            if (!work.machine.completed()) work.machine.progress().putBoolean("removed_structure", true);
            changed |= work.machine.recoverDetached(level, adapter);
            if (work.machine.machineReleased()) {
                work.released = true;
                changed = true;
            }
        }
        return changed;
    }

    public boolean hasReservedMachines() {
        return entries.values().stream().anyMatch(entry -> entry.work != null && !entry.work.released);
    }

    public ReusableCraftingProviderAdapter adapter(ServerLevel level, ObjectList<ConnectorLink> links,
                                                   Predicate<IPatternDetails> published, BooleanSupplier acceptingWork,
                                                   Runnable changed, Consumer<IPatternDetails> success) {
        return new Access(level, links, published, acceptingWork, changed, success);
    }

    public boolean tick(ServerLevel level, MEStorage returns, IActionSource source) {
        if (frozen) return false;
        boolean[] dirty = { false };
        var access = new Access(level, ObjectList.of(), pattern -> true, () -> true, () -> dirty[0] = true, pattern -> dirty[0] = true);
        for (Entry entry : entries.values()) {
            entry.endpoint.tick(level.getGameTime(), 1, access.host(entry));
            var pendingDetached = entry.pendingDetachedSessions.iterator();
            while (pendingDetached.hasNext()) {
                UUID sessionId = pendingDetached.next();
                if (entry.endpoint.settle(sessionId, this::acceptDetachedSettlement, access.host(entry))) {
                    pendingDetached.remove();
                    dirty[0] = true;
                }
            }
        }
        var iterator = outputs.object2ObjectEntrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            long offered = entry.getValue().min(BigInteger.valueOf(Long.MAX_VALUE)).longValueExact();
            long accepted = returns.insert(entry.getKey(), offered, Actionable.MODULATE, source);
            if (accepted < 0 || accepted > offered) throw new IllegalStateException("Invalid packaged reusable return insertion");
            if (accepted == 0) continue;
            var remaining = entry.getValue().subtract(BigInteger.valueOf(accepted));
            if (remaining.signum() == 0) iterator.remove();
            else entry.setValue(remaining);
            dirty[0] = true;
        }
        return dirty[0];
    }

    /**
     * Provider-owned cancellation sink: returned tools and undelivered inputs re-enter this provider's output queue.
     */
    private boolean acceptDetachedSettlement(Settlement settlement) {
        for (GenericStack returned : settlement.returnedAssetsFast()) {
            outputs.merge(returned.what(), BigInteger.valueOf(returned.amount()), BigInteger::add);
        }
        for (var released : settlement.releasedMachineToolsFast()) {
            GenericStack stack = released.stack();
            outputs.merge(stack.what(), BigInteger.valueOf(stack.amount()), BigInteger::add);
        }
        return true;
    }

    private String target(BlockPos position) {
        return "packaged:" + providerId + "/machine:" + position.asLong();
    }

    private @Nullable Entry locate(UUID session) {
        if (frozen) return null;
        for (Entry entry : entries.values()) if (entry.endpoint.query(session).isPresent()) return entry;
        return null;
    }

    private @Nullable Entry findTarget(String identity) {
        return entries.getOrDefault(identity, null);
    }

    private final class Access implements ReusableCraftingProviderAdapter {

        private final ServerLevel level;
        private final ObjectList<ConnectorLink> links;
        private final Predicate<IPatternDetails> published;
        private final BooleanSupplier acceptingWork;
        private final Runnable changed;
        private final Consumer<IPatternDetails> success;

        private Access(ServerLevel level, ObjectList<ConnectorLink> links, Predicate<IPatternDetails> published,
                       BooleanSupplier acceptingWork, Runnable changed, Consumer<IPatternDetails> success) {
            this.level = level;
            this.links = links;
            this.published = published;
            this.acceptingWork = acceptingWork;
            this.changed = changed;
            this.success = success;
        }

        @Override
        public @Nullable CountedCraftingAdmission prepareBatch(IPatternDetails pattern, KeyCounter[] prototype, long count) {
            return null; // This view only extends reusable dispatch; ordinary dispatch remains with its provider.
        }

        @Override
        public @Nullable CountedCraftingAdmission prepareBatchForTarget(IPatternDetails pattern, KeyCounter[] prototype,
                                                                        long count, CountedCraftingTarget target) {
            return null;
        }

        @Override
        public ObjectList<Target> reusableTargetsFast(IPatternDetails pattern, IActionSource source, ServerLevel queryLevel) {
            if (frozen || queryLevel != level || !published.test(pattern)) return ObjectList.of();
            var definition = pattern.getDefinition().getReadOnlyStack();
            var recipeId = EncodedPatternRecipeReference.getProcessingRecipeId(definition);
            var reference = EncodedPatternRecipeReference.get(definition);
            if (reference == null || recipeId == null) return ObjectList.of();
            var result = new ObjectArrayList<Target>();
            for (ConnectorLink link : links) {
                if (!link.mode().supportsInput() || !level.isLoaded(link.position())) continue;
                for (var machine : DataEnergisticsEntrypointLoader.snapshot().packagedCrafting().forType(reference.recipeTypeId())) {
                    if (!machine.supportsReusableRecipe(level, link.position(), recipeId)) continue;
                    String identity = target(link.position());
                    var candidate = new Target(identity, CountedCraftingTarget.route(identity), Optional.of(MODE));
                    if (!result.contains(candidate)) result.add(candidate);
                }
            }
            return FastUtilCollections.immutableList(result);
        }

        @Override
        public @Nullable ReusableCraftingAdmission prepareReusable(ReusableCraftingRequest request) {
            if (frozen || request.level() != level || !request.target().mode().equals(Optional.of(MODE)) ||
                    !available(request.pattern()))
                return null;
            boolean variableWear = false;
            for (var input : request.inputsFast()) {
                var tool = input.tool().orElse(null);
                if (tool == null) continue;
                if (tool.rule().kind() == ReusableInputRule.Kind.TRANSITIONS) return null;
                if (tool.rule().kind() == ReusableInputRule.Kind.BOUNDED_DAMAGE) {
                    if (variableWear || tool.heldAmount() != 1 || tool.operationState().isPresent()) return null;
                    variableWear = true;
                }
            }
            String identity = request.target().persistentIdentity();
            if (links.stream().noneMatch(link -> link.mode().supportsInput() && target(link.position()).equals(identity))) return null;
            Entry existing = findTarget(identity);
            Entry candidate = existing;
            if (candidate == null) {
                var reference = EncodedPatternRecipeReference.get(request.pattern().getDefinition().getReadOnlyStack());
                var recipeId = request.recipeId().orElse(null);
                if (reference == null || recipeId == null) return null;
                for (ConnectorLink link : links) {
                    if (!link.mode().supportsInput() || !target(link.position()).equals(identity)) continue;
                    for (var machine : DataEnergisticsEntrypointLoader.snapshot().packagedCrafting().forType(reference.recipeTypeId())) {
                        if (machine.supportsReusableRecipe(level, link.position(), recipeId)) {
                            candidate = new Entry(link.position(), link.side(), machine.id(), new PersistentReusableCraftingEndpoint(identity));
                            break;
                        }
                    }
                    if (candidate != null) break;
                }
            }
            if (candidate == null) return null;
            Entry selected = candidate;
            var prepared = selected.endpoint.prepare(request, level.getGameTime(), host(selected));
            if (prepared == null) return null;
            return new ReusableCraftingAdmission() {

                @Override
                public long count() {
                    return prepared.count();
                }

                @Override
                public ObjectList<ReusableCraftingRequest.SlotStack> physicalInputsFast() {
                    return prepared.physicalInputsFast();
                }

                @Override
                public boolean replay() {
                    return prepared.replay();
                }

                @Override
                public boolean hasTransferredInputOwnership() {
                    return prepared.hasTransferredInputOwnership();
                }

                @Override
                public boolean commit(KeyCounter[] delivery) {
                    if (frozen || entries.get(identity) != existing) return false;
                    try {
                        boolean accepted = prepared.commit(delivery);
                        if (accepted && !prepared.replay()) success.accept(request.pattern());
                        return accepted;
                    } finally {
                        if (prepared.hasTransferredInputOwnership()) {
                            entries.put(identity, selected);
                            changed.run();
                        }
                    }
                }
            };
        }

        @Override
        public Optional<ReusableCraftingSessionView> reusableSession(UUID sessionId) {
            Entry entry = locate(sessionId);
            return entry == null ? Optional.empty() : entry.endpoint.query(sessionId);
        }

        @Override
        public ReusableCraftingCustodyCensus reusableCustody(String cpuOwner) {
            var sources = new ObjectArrayList<ReusableCraftingCustodyCensus>();
            if (!frozen) for (Entry entry : entries.values()) sources.add(entry.endpoint.reusableCustody(cpuOwner));
            var census = custody.census(cpuOwner, !frozen, sources);
            if (census.sessionsFast().isEmpty()) return census;
            // Detached sessions belong to this provider after the CPU handoff. Keep their historical endpoint
            // evidence private to the provider so the former CPU does not quarantine an intentional handoff.
            var detached = new ObjectOpenHashSet<UUID>();
            for (Entry entry : entries.values()) detached.addAll(entry.detachedSessions);
            if (detached.isEmpty()) return census;
            var visible = new ObjectArrayList<ReusableCraftingCustodyCensus.Entry>();
            for (var session : census.sessionsFast()) {
                if (!detached.contains(session.sessionId())) visible.add(session);
            }
            return visible.size() == census.sessionsFast().size() ? census :
                    new ReusableCraftingCustodyCensus(census.loadedEpoch(), census.revision(), census.complete(), visible);
        }

        @Override
        public Optional<AppendReceipt> reusableReceipt(UUID sessionId, long sequence) {
            Entry entry = locate(sessionId);
            return entry == null ? Optional.empty() : entry.endpoint.receipt(sessionId, sequence);
        }

        @Override
        public void closeReusableSession(UUID sessionId) {
            Entry entry = locate(sessionId);
            if (entry != null) entry.endpoint.close(sessionId, host(entry));
        }

        @Override
        public boolean detachReusableSession(UUID sessionId) {
            Entry entry = locate(sessionId);
            if (entry == null) return false;
            if (entry.detachedSessions.contains(sessionId)) return true;
            entry.endpoint.close(sessionId, host(entry));
            entry.detachedSessions.add(sessionId);
            entry.pendingDetachedSessions.add(sessionId);
            changed.run();
            return true;
        }

        @Override
        public boolean requestReusableYield(ReusableCraftingRequest contender) {
            Entry entry = findTarget(contender.target().persistentIdentity());
            return !frozen && entry != null && contender.level() == level &&
                    available(contender.pattern()) && entry.endpoint.requestYield(contender, level.getGameTime(), host(entry));
        }

        @Override
        public boolean settleReusableSession(UUID sessionId, ReturnReceiver receiver) {
            Entry entry = locate(sessionId);
            return entry != null && entry.endpoint.settle(sessionId, receiver, host(entry));
        }

        private boolean available(IPatternDetails pattern) {
            return acceptingWork.getAsBoolean() && published.test(pattern);
        }

        private Host host(Entry entry) {
            return new Host() {

                @Override
                public boolean isAvailable(Binding binding) {
                    if (frozen || !level.isLoaded(entry.position) || !binding.identity().target().equals(entry.endpoint.targetIdentity())) return false;
                    var machine = machine(entry);
                    IPatternDetails pattern = PatternDetailsHelper.decodePattern(binding.identity().pattern(), level);
                    if (machine == null || pattern == null || !available(pattern) || binding.recipeId().isEmpty()) return false;
                    var recipeId = ResourceLocation.parse(binding.recipeId().orElseThrow());
                    if (!machine.supportsReusableRecipe(level, entry.position, recipeId)) return false;
                    if (!binding.publicationIdentity().equals(TrinityPatternIdentity.capture(
                            TrinityPatternPublicationSignature.capture(pattern), level.registryAccess())))
                        return false;
                    if (!PackagedMachineClaims.get(level).available(entry.position)) return false;
                    return machine.prepare(level, entry.position, entry.face, recipeId, pattern, prototype(binding)) != null;
                }

                @Override
                public long maximumBatch(Binding binding) {
                    var machine = machine(entry);
                    var pattern = PatternDetailsHelper.decodePattern(binding.identity().pattern(), level);
                    if (machine == null || pattern == null || binding.recipeId().isEmpty()) return 0;
                    var recipeId = ResourceLocation.parse(binding.recipeId().orElseThrow());
                    return machine.reusableBatchCapacity(level, entry.position, entry.face, recipeId, pattern, prototype(binding));
                }

                @Override
                public boolean asynchronous() {
                    return true;
                }

                @Override
                public NativeResult execute(Binding binding, Operation operation) {
                    return poll(binding, operation);
                }

                @Override
                public NativeResult poll(Binding binding, Operation operation) {
                    if (frozen || !level.isLoaded(entry.position)) return NativeResult.inFlight();
                    PackagedMachineAdapter machine = machine(entry);
                    if (machine == null) return NativeResult.inFlight();
                    NativeWork active = entry.work;
                    boolean sameOperation = active != null && binding.identity().sessionId().equals(active.session) && operation.id() == active.operation;
                    if (!sameOperation) {
                        if (active != null && !active.machine.completed()) throw new IllegalStateException("Unfinished packaged reusable operation replaced");
                        var pattern = PatternDetailsHelper.decodePattern(binding.identity().pattern(), level);
                        if (pattern == null) return NativeResult.inFlight();
                        var recipeId = ResourceLocation.parse(binding.recipeId().orElseThrow());
                        var inputs = new KeyCounter[binding.inputSlots()];
                        for (int i = 0; i < inputs.length; i++) inputs[i] = new KeyCounter();
                        for (var material : operation.consumed()) inputs[material.slot()].add(material.stack().what(), material.stack().amount());
                        for (var tool : operation.tools()) inputs[tool.slot()].add(tool.stack().what(), tool.stack().amount());
                        var claims = PackagedMachineClaims.get(level);
                        if (!claims.available(entry.position) || !machine.supportsReusableRecipe(level, entry.position, recipeId))
                            return NativeResult.inFlight();
                        IPatternDetails batch = operation.count() == 1 ? pattern : new PackagedBatchPattern(pattern, operation.count());
                        var preparation = machine.prepare(level, entry.position, entry.face, recipeId, batch, inputs);
                        if (preparation == null) return NativeResult.inFlight();
                        var occupied = machine.occupiedPositions(level, entry.position, preparation);
                        for (long occupiedPosition : occupied) {
                            if (!level.isLoaded(BlockPos.of(occupiedPosition))) return NativeResult.inFlight();
                        }
                        PackagedOutputMatching.save(batch, preparation, level.registryAccess());
                        var work = new PackagedOperationState(entry.adapter, recipeId, entry.position, entry.face, preparation, inputs, occupied);
                        if (!claims.acquireAll(occupied, work.id(), work.progress().getLongArray("changing_positions"))) return NativeResult.inFlight();
                        active = new NativeWork(binding.identity().sessionId(), operation.id(), operation.appendSequence(), work, false);
                        entry.work = active;
                        changed.run();
                    }
                    if (active.sequence != operation.appendSequence()) throw new IllegalStateException("Native reusable append identity changed");
                    var work = active.machine;
                    var claims = PackagedMachineClaims.get(level);
                    if (!work.completed()) {
                        if (claims.structureRemoved(work.id())) {
                            work.progress().putBoolean("removed_structure", true);
                            if (work.recoverRemoved(level, machine)) changed.run();
                        } else if ((!sameOperation || !work.canAbortBeforeDelivery() ||
                                machine.supportsReusableRecipe(level, entry.position, work.recipeId())) &&
                                claims.acquireAll(work.occupiedPositions(), work.id(), work.progress().getLongArray("changing_positions"))) {
                                    if (work.advance(level, machine)) changed.run();
                                }
                        if (!work.completed()) return NativeResult.inFlight();
                    }
                    NativeResult result = completedResult(active, binding, operation, level.registryAccess());
                    if (!active.released) {
                        if (claims.structureRemoved(work.id())) claims.acknowledgeRemoval(work.id());
                        else claims.releaseAll(work.occupiedPositions(), work.id());
                        PackagedRecoveryJournal.get(level).release(work.id());
                        active.released = true;
                        changed.run();
                    }
                    return result;
                }

                @Override
                public Optional<NativeResult> cancel(Binding binding, Operation operation) {
                    NativeWork active = entry.work;
                    boolean sameOperation = active != null && binding.identity().sessionId().equals(active.session) && operation.id() == active.operation;
                    if (!sameOperation) {
                        if (active != null && !active.machine.completed()) return Optional.empty();
                        return Optional.of(NativeResult.paused());
                    }
                    if (!active.machine.canAbortBeforeDelivery()) return Optional.empty();
                    var claims = PackagedMachineClaims.get(level);
                    if (claims.structureRemoved(active.machine.id())) claims.acknowledgeRemoval(active.machine.id());
                    else claims.releaseAll(active.machine.occupiedPositions(), active.machine.id());
                    PackagedRecoveryJournal.get(level).release(active.machine.id());
                    entry.work = null;
                    changed.run();
                    return Optional.of(NativeResult.paused());
                }

                @Override
                public Optional<NativeResult> completedCheckpoint(Binding binding, Operation operation) {
                    NativeWork work = entry.work;
                    if (work == null || !work.released || !work.machine.completed() ||
                            !work.session.equals(binding.identity().sessionId()) || work.operation != operation.id() ||
                            work.sequence != operation.appendSequence())
                        return Optional.empty();
                    return Optional.of(completedResult(work, binding, operation, level.registryAccess()));
                }

                @Override
                public void acceptOutputs(Identity identity, ObjectList<GenericStack> produced) {
                    for (GenericStack stack : produced) outputs.merge(stack.what(), BigInteger.valueOf(stack.amount()), BigInteger::add);
                }

                @Override
                public void persistChanges() {
                    changed.run();
                }
            };
        }
    }

    private static @Nullable PackagedMachineAdapter machine(Entry entry) {
        return DataEnergisticsEntrypointLoader.snapshot().packagedCrafting().adapter(entry.adapter);
    }

    private static KeyCounter[] prototype(Binding binding) {
        var inputs = new KeyCounter[binding.inputSlots()];
        for (int i = 0; i < inputs.length; i++) inputs[i] = new KeyCounter();
        for (var material : binding.consumed()) inputs[material.slot()].add(material.stack().what(), material.stack().amount());
        for (var tool : binding.tools()) inputs[tool.slot()].add(tool.rule().initialKey(), tool.heldAmount());
        return inputs;
    }

    private static NativeResult completedResult(NativeWork work, Binding binding, Operation operation, HolderLookup.Provider registries) {
        if (work.machine.progress().getBoolean("removed_structure")) return recoveredResult(work, binding, operation);
        var actual = new KeyCounter();
        for (var stack : work.machine.collectedOutputs()) actual.add(stack.what(), stack.amount());
        var tools = new ObjectArrayList<ToolOutcome>();
        for (var tool : operation.tools()) {
            GenericStack stack = tool.stack();
            var contract = binding.tools().stream().filter(candidate -> candidate.slot() == tool.slot()).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Native reusable result has an unknown tool slot"));
            if (contract.rule().kind() == ReusableInputRule.Kind.BOUNDED_DAMAGE) {
                var progress = work.machine.progress();
                var successors = new ObjectArrayList<GenericStack>(1);
                if (progress.contains(PackagedMachineOperation.RETAINED_TOOL_TAG)) {
                    var retained = GenericStack.readTag(registries, progress.getCompound(PackagedMachineOperation.RETAINED_TOOL_TAG));
                    if (retained == null || !(retained.what() instanceof AEItemKey) || retained.amount() != 1 || actual.get(retained.what()) < 1)
                        throw new IllegalStateException("Native machine recorded an invalid retained tool");
                    actual.remove(retained.what(), 1);
                    successors.add(retained);
                }
                tools.add(new ToolOutcome(tool.slot(), successors, ObjectList.of()));
                continue;
            }
            var expected = contract.rule().advance((AEItemKey) stack.what(), operation.count());
            var successors = new ObjectArrayList<GenericStack>();
            if (expected.successor() != null) {
                if (actual.get(expected.successor()) < stack.amount())
                    throw new IllegalStateException("Native machine did not return the expected reusable successor");
                actual.add(expected.successor(), -stack.amount());
                successors.add(new GenericStack(expected.successor(), stack.amount()));
            }
            var byproducts = new ObjectArrayList<GenericStack>();
            for (var byproduct : expected.byproductsFast()) {
                long amount = Math.multiplyExact(byproduct.amount(), stack.amount());
                if (actual.get(byproduct.what()) < amount)
                    throw new IllegalStateException("Native machine did not return the expected reusable byproduct");
                actual.add(byproduct.what(), -amount);
                byproducts.add(new GenericStack(byproduct.what(), amount));
            }
            tools.add(new ToolOutcome(tool.slot(), successors, byproducts));
        }
        var produced = new ObjectArrayList<GenericStack>();
        for (var stack : actual) if (stack.getLongValue() > 0) produced.add(new GenericStack(stack.getKey(), stack.getLongValue()));
        return new NativeResult(true, tools, produced, Optional.empty());
    }

    private static NativeResult recoveredResult(NativeWork work, Binding binding, Operation operation) {
        var actual = new KeyCounter();
        for (var stack : work.machine.collectedOutputs()) actual.add(stack.what(), stack.amount());
        var tools = new ObjectArrayList<ToolOutcome>();
        for (var tool : operation.tools()) {
            var contract = binding.tools().stream().filter(candidate -> candidate.slot() == tool.slot()).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Recovered reusable input has an unknown tool slot"));
            var successors = new ObjectArrayList<GenericStack>();
            AEItemKey initial = (AEItemKey) tool.stack().what();
            long remaining = tool.stack().amount();
            long recovered = Math.min(remaining, actual.get(initial));
            if (recovered > 0) {
                actual.add(initial, -recovered);
                successors.add(new GenericStack(initial, recovered));
                remaining -= recovered;
            }
            AEItemKey successor = contract.rule().kind() == ReusableInputRule.Kind.BOUNDED_DAMAGE ? null :
                    contract.rule().advance(initial, operation.count()).successor();
            if (remaining > 0 && successor != null && !successor.equals(initial)) {
                recovered = Math.min(remaining, actual.get(successor));
                if (recovered > 0) {
                    actual.add(successor, -recovered);
                    successors.add(new GenericStack(successor, recovered));
                }
            }
            tools.add(new ToolOutcome(tool.slot(), successors, ObjectList.of()));
        }
        var returned = new ObjectArrayList<GenericStack>();
        for (var stack : actual) if (stack.getLongValue() > 0) returned.add(new GenericStack(stack.getKey(), stack.getLongValue()));
        return new NativeResult(true, tools, returned, Optional.of("Native packaged structure was removed; recovered physical assets retained"));
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.putUUID("provider", providerId);
        var machines = new ListTag();
        for (Entry entry : entries.values()) {
            var saved = new CompoundTag();
            saved.putLong("position", entry.position.asLong());
            saved.putString("face", entry.face.getName());
            saved.putString("adapter", entry.adapter.toString());
            saved.put("endpoint", ReusableCraftingEndpointNbtCodec.encode(entry.endpoint, registries));
            saved.put("detached", encodeSessionIds(entry.detachedSessions));
            saved.put("detached_pending", encodeSessionIds(entry.pendingDetachedSessions));
            if (entry.work != null) {
                saved.putUUID("session", entry.work.session);
                saved.putLong("operation", entry.work.operation);
                saved.putLong("sequence", entry.work.sequence);
                saved.putBoolean("released", entry.work.released);
                saved.put("machine", entry.work.machine.save(registries));
            }
            machines.add(saved);
        }
        tag.put("machines", machines);
        var pending = new ListTag();
        outputs.forEach((key, amount) -> {
            var saved = new CompoundTag();
            saved.put("key", key.toTagGeneric(registries));
            saved.putString("amount", amount.toString());
            pending.add(saved);
        });
        tag.put("outputs", pending);
        return tag;
    }

    public static PackagedReusableState load(CompoundTag tag, HolderLookup.Provider registries) {
        var state = new PackagedReusableState(tag.getUUID("provider"));
        var machines = tag.getList("machines", Tag.TAG_COMPOUND);
        for (int i = 0; i < machines.size(); i++) {
            var saved = machines.getCompound(i);
            var face = Direction.byName(saved.getString("face"));
            if (face == null) throw new IllegalArgumentException("Invalid reusable machine face");
            var endpoint = ReusableCraftingEndpointNbtCodec.decode(saved.getCompound("endpoint"), registries);
            var entry = new Entry(BlockPos.of(saved.getLong("position")), face, ResourceLocation.parse(saved.getString("adapter")), endpoint);
            if (!endpoint.targetIdentity().equals(state.target(entry.position)) || state.entries.putIfAbsent(endpoint.targetIdentity(), entry) != null)
                throw new IllegalArgumentException("Invalid reusable machine target identity");
            var detached = saved.getList("detached", Tag.TAG_COMPOUND);
            for (int detachedIndex = 0; detachedIndex < detached.size(); detachedIndex++) {
                var marker = detached.getCompound(detachedIndex);
                if (!marker.hasUUID("session") || endpoint.query(marker.getUUID("session")).isEmpty() ||
                        !entry.detachedSessions.add(marker.getUUID("session")))
                    throw new IllegalArgumentException("Invalid detached reusable session evidence");
            }
            var pendingDetached = saved.contains("detached_pending", Tag.TAG_LIST) ?
                    saved.getList("detached_pending", Tag.TAG_COMPOUND) : detached;
            for (int pendingIndex = 0; pendingIndex < pendingDetached.size(); pendingIndex++) {
                var marker = pendingDetached.getCompound(pendingIndex);
                if (!marker.hasUUID("session") || !entry.detachedSessions.contains(marker.getUUID("session")) ||
                        endpoint.query(marker.getUUID("session")).isEmpty() ||
                        !entry.pendingDetachedSessions.add(marker.getUUID("session")))
                    throw new IllegalArgumentException("Invalid pending detached reusable session evidence");
            }
            if (saved.contains("machine", Tag.TAG_COMPOUND)) {
                var work = new NativeWork(saved.getUUID("session"), saved.getLong("operation"), saved.getLong("sequence"),
                        PackagedOperationState.load(saved.getCompound("machine"), registries), saved.getBoolean("released"));
                if (work.operation < 0 || work.sequence < 0 || endpoint.query(work.session).isEmpty() ||
                        endpoint.receipt(work.session, work.sequence).isEmpty() || !work.machine.position().equals(entry.position) ||
                        !work.machine.adapterId().equals(entry.adapter) || work.released && !work.machine.completed())
                    throw new IllegalArgumentException("Invalid reusable native operation evidence");
                entry.work = work;
            }
        }
        var pending = tag.getList("outputs", Tag.TAG_COMPOUND);
        for (int i = 0; i < pending.size(); i++) {
            var saved = pending.getCompound(i);
            var key = AEKey.fromTagGeneric(registries, saved.getCompound("key"));
            var amount = new BigInteger(saved.getString("amount"));
            if (key == null || amount.signum() <= 0 || state.outputs.putIfAbsent(key, amount) != null)
                throw new IllegalArgumentException("Invalid reusable pending output");
        }
        return state;
    }

    private static final class Entry {

        final BlockPos position;
        final Direction face;
        final ResourceLocation adapter;
        final PersistentReusableCraftingEndpoint endpoint;
        final ObjectSet<UUID> detachedSessions = new ObjectOpenHashSet<>();
        final ObjectSet<UUID> pendingDetachedSessions = new ObjectOpenHashSet<>();
        @Nullable
        NativeWork work;

        Entry(BlockPos position, Direction face, ResourceLocation adapter, PersistentReusableCraftingEndpoint endpoint) {
            this.position = position.immutable();
            this.face = face;
            this.adapter = adapter;
            this.endpoint = endpoint;
        }
    }

    private static ListTag encodeSessionIds(ObjectSet<UUID> sessions) {
        var encoded = new ListTag();
        for (UUID session : sessions) {
            var marker = new CompoundTag();
            marker.putUUID("session", session);
            encoded.add(marker);
        }
        return encoded;
    }

    /** Identity and physical evidence are constructed together, including across provider recovery. */
    private static final class NativeWork {

        final UUID session;
        final long operation;
        final long sequence;
        final PackagedOperationState machine;
        boolean released;

        NativeWork(UUID session, long operation, long sequence, PackagedOperationState machine, boolean released) {
            this.session = session;
            this.operation = operation;
            this.sequence = sequence;
            this.machine = machine;
            this.released = released;
        }
    }
}
