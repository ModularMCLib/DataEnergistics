package com.fish_dan_.data_energistics.common.crafting.tree.projection;

import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Cycle;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Edge;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Header;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Kind;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Material;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Node;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Role;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.CraftingQuantityMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.schedule.TrinityVariantFiring;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.gateway.TrinityDiagnosedCraftingPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityCraftingPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityCycleRepeatBlock;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityPlanPatternFiring;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityPlanStage;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntLists;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.math.BigInteger;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Projects only retained planning facts; native AE2 pattern/input binding remains explicitly estimated. */
public final class CraftingPlanGraphProjection {

    private CraftingPlanGraphProjection() {}

    public static CraftingPlanGraph create(ICraftingPlan plan, CraftingQuantityMode quantityMode,
                                           BigInteger requestedAmount, KeyCounter available, long planningNanos) {
        return prepare(plan, quantityMode, requestedAmount, available, planningNanos).get();
    }

    /** Captures live AE2 bindings on the server. The returned computation owns the detached inventory snapshot. */
    public static Supplier<CraftingPlanGraph> prepare(ICraftingPlan plan, CraftingQuantityMode quantityMode,
                                                      BigInteger requestedAmount, KeyCounter available, long planningNanos) {
        Kind kind = plan instanceof TrinityCraftingPlan ? Kind.EXACT : Kind.ESTIMATE;
        Component diagnostic = Component.empty();
        if (plan instanceof TrinityDiagnosedCraftingPlan diagnosed) {
            kind = diagnosed.ae2FallbackEstimate() ? Kind.ESTIMATE : Kind.DIAGNOSTIC;
            diagnostic = diagnosed.diagnostic().message();
        } else if (plan instanceof TrinityCraftingPlan exact) {
            MutableComponent messages = Component.empty();
            for (TrinityPlanningDiagnostic detail : exact.diagnostics()) {
                if (!messages.getSiblings().isEmpty()) messages.append("\n");
                messages.append(detail.message());
            }
            diagnostic = messages;
        }
        BigInteger exactRequestedAmount = plan instanceof TrinityCraftingPlan exact ?
                exact.exactFinalOutputAmount() :
                plan instanceof TrinityDiagnosedCraftingPlan diagnosed ?
                        diagnosed.exactFinalOutputAmount() : requestedAmount;
        Header header = new Header(plan.finalOutput().what(), exactRequestedAmount,
                plan instanceof TrinityCraftingPlan exact ? exact.exactBytes() : BigInteger.valueOf(plan.bytes()),
                kind, quantityMode, planningNanos, diagnostic);
        Consumer<Projection> populate;
        if (plan instanceof TrinityCraftingPlan exact) {
            populate = projection -> projection.exact(exact);
        } else if (plan instanceof TrinityDiagnosedCraftingPlan diagnosed && !diagnosed.ae2FallbackEstimate()) {
            var detail = diagnosed.diagnostic();
            populate = projection -> projection.diagnostic(detail);
        } else {
            populate = captureEstimate(plan);
        }
        return () -> {
            var projection = new Projection(header, exactRequestedAmount, available);
            populate.accept(projection);
            return projection.build();
        };
    }

    private record EstimateInput(long multiplier, GenericStack[] candidates) {}

    private record EstimatePattern(AEKey primary, long count, ObjectList<EstimateInput> inputs, ObjectList<GenericStack> outputs) {}

    private static Consumer<Projection> captureEstimate(ICraftingPlan plan) {
        var used = new KeyCounter();
        var missing = new KeyCounter();
        var emitted = new KeyCounter();
        used.addAll(plan.usedItems());
        missing.addAll(plan.missingItems());
        emitted.addAll(plan.emittedItems());
        var patterns = new ObjectArrayList<EstimatePattern>();
        plan.patternTimes().forEach((pattern, count) -> {
            var inputs = new ObjectArrayList<EstimateInput>();
            for (var input : pattern.getInputs()) {
                inputs.add(new EstimateInput(input.getMultiplier(), input.getPossibleInputs().clone()));
            }
            patterns.add(new EstimatePattern(pattern.getPrimaryOutput().what(), count, inputs, new ObjectArrayList<>(pattern.getOutputs())));
        });
        return projection -> projection.estimate(used, missing, emitted, patterns);
    }

    private static final class Projection {

        private final Header header;
        private final BigInteger requestedAmount;
        private final KeyCounter available;
        private final Object2ObjectMap<AEKey, Amounts> materials = new Object2ObjectLinkedOpenHashMap<>();
        private final ObjectList<Process> processes = new ObjectArrayList<>();
        private final ObjectList<Edge> edges = new ObjectArrayList<>();
        private final ObjectList<Cycle> cycles = new ObjectArrayList<>();
        private final Int2ObjectMap<IntArrayList> cycleProcesses = new Int2ObjectOpenHashMap<>();
        private final Int2ObjectMap<IntSet> cycleMaterials = new Int2ObjectOpenHashMap<>();
        private int nextId;

        private Projection(Header header, BigInteger requestedAmount, KeyCounter available) {
            this.header = header;
            this.requestedAmount = requestedAmount;
            this.available = available;
            material(header.target()).required = requestedAmount;
        }

        private Amounts material(AEKey key) {
            return this.materials.computeIfAbsent(key, ignored -> new Amounts(this.nextId++));
        }

        private void exact(TrinityCraftingPlan plan) {
            plan.initialExpectedInputs().forEach((key, amount) -> material(key).stored = amount);
            Int2ObjectMap<TrinityCycleRepeatBlock> blocks = new Int2ObjectOpenHashMap<>();
            plan.cycleRepeatBlocks().forEach(block -> block.stageOrder().forEach(stage -> blocks.put(stage, block)));
            for (TrinityPlanStage stage : plan.stages()) {
                TrinityCycleRepeatBlock block = blocks.get(stage.index());
                BigInteger repetitions = block == null ? BigInteger.ONE : block.repetitions();
                IntList memberships = block == null ? IntList.of() : IntList.of(block.index());
                for (TrinityPlanPatternFiring firing : stage.firings()) {
                    firing(stage.index(), firing.patternIdentity().publicationEncoding(), firing.variantOrdinal(),
                            firing.primaryOutput(), firing.count().multiply(repetitions), false, memberships,
                            firing.inputs(), firing.outputs(), firing.remainingOutputs());
                }
            }
            for (TrinityCycleRepeatBlock block : plan.cycleRepeatBlocks()) {
                cycle(block.index(), this.cycles.size() + 1, block.stageOrder(), block.repetitions(),
                        block.minimumSeed(), block.netChange());
            }
        }

        private void firing(int stage, String identity, int variant, AEKey primary, BigInteger count,
                            boolean estimated, IntList memberships, Object2ObjectMap<AEKey, BigInteger> inputs,
                            Object2ObjectMap<AEKey, BigInteger> outputs, Object2ObjectMap<AEKey, BigInteger> remainders) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException("Plan tree projection cancelled");
            int processId = this.nextId++;
            int firstEdge = this.edges.size();
            this.processes.add(new Process(processId, stage, identity, variant, primary, count, estimated, memberships));
            inputs.forEach((key, value) -> {
                BigInteger amount = value.multiply(count);
                Amounts material = material(key);
                material.input = material.input.add(amount);
                this.edges.add(new Edge(this.edges.size(), processId, material.id, Role.INPUT, amount));
            });
            outputEdges(processId, count, outputs, Role.OUTPUT);
            outputEdges(processId, count, remainders, Role.REMAINDER);
            // Preserve firing and edge order without rescanning the whole graph for each cycle.
            for (int i = 0; i < memberships.size(); i++) {
                int id = memberships.getInt(i);
                this.cycleProcesses.computeIfAbsent(id, ignored -> new IntArrayList()).add(processId);
                IntSet members = this.cycleMaterials.computeIfAbsent(id, ignored -> new IntLinkedOpenHashSet());
                for (int edgeIndex = firstEdge; edgeIndex < this.edges.size(); edgeIndex++) {
                    Edge edge = this.edges.get(edgeIndex);
                    members.add(edge.source() == processId ? edge.target() : edge.source());
                }
            }
        }

        private void outputEdges(int process, BigInteger count, Object2ObjectMap<AEKey, BigInteger> outputs, Role role) {
            outputs.forEach((key, value) -> {
                BigInteger amount = value.multiply(count);
                Amounts material = material(key);
                material.crafting = material.crafting.add(amount);
                this.edges.add(new Edge(this.edges.size(), material.id, process, role, amount));
            });
        }

        private void cycle(int id, int ordinal, IntList stages, BigInteger repetitions,
                           Object2ObjectMap<AEKey, BigInteger> seed, Object2ObjectMap<AEKey, BigInteger> net) {
            IntSet ids = new IntLinkedOpenHashSet();
            var processes = this.cycleProcesses.remove(id);
            if (processes != null) {
                ids.addAll(processes);
                ids.addAll(this.cycleMaterials.remove(id));
            }
            seed.keySet().forEach(key -> ids.add(material(key).id));
            net.keySet().forEach(key -> ids.add(material(key).id));
            this.cycles.add(new Cycle(id, ordinal, IntList.of(ids.toIntArray()), stages, repetitions, seed, net));
        }

        private void diagnostic(TrinityPlanningDiagnostic diagnostic) {
            diagnostic.inputShortage().ifPresent(shortage -> {
                Amounts material = material(shortage.key());
                material.required = shortage.required();
                material.stored = shortage.available();
                material.missing = shortage.missing();
            });
            diagnostic.partialPlan().ifPresent(partial -> {
                partial.usedItems().forEach((key, amount) -> material(key).stored = amount);
                partial.missingItems().forEach((key, amount) -> material(key).unresolved = amount);
                partial.inputRequirements().forEach((key, requirement) -> {
                    Amounts material = material(key);
                    material.required = requirement.required();
                    material.stored = requirement.available();
                    material.missing = requirement.missing();
                    material.unresolved = BigInteger.ZERO;
                });
            });
            int stage = 0;
            for (TrinityVariantFiring firing : diagnostic.partialPlan()
                    .map(TrinityPlanningDiagnostic.PartialPlan::selectedFirings).orElse(ObjectList.of())) {
                evidenceFiring(stage++, firing, BigInteger.ONE, IntList.of());
            }
            // Proven local cycle schedules may be displayed as evidence, never as an executable complete route.
            for (var evidence : diagnostic.cycleEvidence()) {
                for (TrinityVariantFiring firing : evidence.prefixOrder()) {
                    evidenceFiring(stage++, firing, BigInteger.ONE, IntList.of());
                }
                IntList stages = new IntArrayList();
                for (TrinityVariantFiring firing : evidence.localOrder()) {
                    int index = stage++;
                    stages.add(index);
                    evidenceFiring(index, firing, evidence.repetitions(), IntList.of(evidence.componentIndex()));
                }
                for (TrinityVariantFiring firing : evidence.suffixOrder()) {
                    evidenceFiring(stage++, firing, BigInteger.ONE, IntList.of());
                }
                cycle(evidence.componentIndex(), this.cycles.size() + 1, stages, evidence.repetitions(),
                        evidence.minimumSeed(), evidence.netChange());
            }
            diagnostic.partialPlan().ifPresent(partial -> partial.emittedItems().forEach((key, amount) -> {
                Amounts material = material(key);
                material.crafting = material.crafting.max(amount);
            }));
            if (diagnostic.inputShortage().isEmpty() && diagnostic.partialPlan().isEmpty()) {
                material(this.header.target()).unresolved = this.requestedAmount;
            }
            evidenceEdges();
        }

        private void evidenceFiring(int stage, TrinityVariantFiring firing, BigInteger repetitions, IntList memberships) {
            var variant = firing.variant();
            Object2ObjectMap<AEKey, BigInteger> remainders = new Object2ObjectLinkedOpenHashMap<>(variant.outputs());
            variant.declaredOutputs().forEach((key, amount) -> remainders.merge(key, amount.negate(), BigInteger::add));
            remainders.values().removeIf(amount -> amount.signum() == 0);
            firing(stage, variant.patternIdentity().publicationEncoding(), variant.ordinal(), variant.primaryOutput(),
                    firing.count().multiply(repetitions), false, memberships,
                    variant.inputs(), variant.declaredOutputs(), remainders);
        }

        private void estimate(KeyCounter used, KeyCounter missing, KeyCounter emitted, ObjectList<EstimatePattern> patterns) {
            used.forEach(entry -> material(entry.getKey()).stored = BigInteger.valueOf(entry.getLongValue()));
            missing.forEach(entry -> material(entry.getKey()).missing = BigInteger.valueOf(entry.getLongValue()));
            int stage = 0;
            for (var pattern : patterns) {
                BigInteger count = BigInteger.valueOf(pattern.count());
                Object2ObjectMap<AEKey, BigInteger> outputs = new Object2ObjectLinkedOpenHashMap<>();
                pattern.outputs().forEach(output -> outputs.merge(output.what(), BigInteger.valueOf(output.amount()), BigInteger::add));
                Object2ObjectMap<AEKey, BigInteger> inputs = new Object2ObjectLinkedOpenHashMap<>();
                for (var input : pattern.inputs()) {
                    GenericStack[] candidates = input.candidates();
                    if (candidates.length == 1) {
                        inputs.merge(candidates[0].what(), BigInteger.valueOf(candidates[0].amount())
                                .multiply(BigInteger.valueOf(input.multiplier())), BigInteger::add);
                    } else {
                        // Native summary does not retain which substitute was selected. Do not fabricate an input edge.
                        for (GenericStack candidate : candidates) {
                            Amounts material = material(candidate.what());
                            material.unresolved = material.unresolved.add(BigInteger.valueOf(candidate.amount())
                                    .multiply(BigInteger.valueOf(input.multiplier())).multiply(count));
                        }
                    }
                }
                firing(stage, "ae2-estimate:" + stage, 0, pattern.primary(), count,
                        true, IntList.of(), inputs, outputs, FastUtilCollections.mapOf());
                stage++;
            }
            emitted.forEach(entry -> {
                Amounts material = material(entry.getKey());
                material.crafting = material.crafting.max(BigInteger.valueOf(entry.getLongValue()));
            });
            evidenceEdges();
        }

        private void evidenceEdges() {
            int root = material(this.header.target()).id;
            Int2ObjectMap<IntList> children = new Int2ObjectOpenHashMap<>();
            IntSet consumed = new IntOpenHashSet();
            for (Edge edge : this.edges) {
                children.computeIfAbsent(edge.source(), unused -> new IntArrayList()).add(edge.target());
                if (edge.role() == Role.INPUT) consumed.add(edge.target());
                if (edge.role() == Role.OUTPUT || edge.role() == Role.REMAINDER) {
                    // A selected process also displays its co-products and returns, not just the demanded output.
                    children.computeIfAbsent(edge.target(), unused -> new IntArrayList()).add(edge.source());
                }
            }
            IntSet reachable = new IntOpenHashSet();
            IntArrayFIFOQueue queue = new IntArrayFIFOQueue();
            includeEvidence(root, children, reachable, queue);
            // Prefer detached final outputs before their inputs, then attach any isolated cycle/material evidence.
            // Never add root shortcuts to materials already connected by the retained recipe topology.
            for (int pass = 0; pass < 2; pass++) {
                for (Amounts material : this.materials.values()) {
                    if (reachable.contains(material.id) || pass == 0 && consumed.contains(material.id)) continue;
                    BigInteger evidence = material.required.max(material.input)
                            .max(material.stored.add(material.missing).add(material.unresolved)).max(material.crafting);
                    if (evidence.signum() > 0) {
                        this.edges.add(new Edge(this.edges.size(), root, material.id, Role.DIAGNOSTIC, evidence));
                        includeEvidence(material.id, children, reachable, queue);
                    }
                }
            }
        }

        private static void includeEvidence(int start, Int2ObjectMap<IntList> children,
                                            IntSet reachable, IntArrayFIFOQueue queue) {
            reachable.add(start);
            queue.enqueue(start);
            while (!queue.isEmpty()) {
                for (int child : children.getOrDefault(queue.dequeueInt(), IntLists.emptyList())) {
                    if (reachable.add(child)) queue.enqueue(child);
                }
            }
        }

        private CraftingPlanGraph build() {
            ObjectList<Node> nodes = new ObjectArrayList<>();
            this.materials.forEach((key, amounts) -> {
                BigInteger required = amounts.required.max(amounts.input).max(amounts.stored.add(amounts.missing).add(amounts.unresolved));
                long stock = this.available.get(key);
                int basis = stock <= 0 ? 0 : amounts.stored.multiply(BigInteger.valueOf(10000))
                        .divide(BigInteger.valueOf(stock)).min(BigInteger.valueOf(10000)).intValueExact();
                nodes.add(new Material(amounts.id, key, required, amounts.stored, amounts.crafting,
                        amounts.missing, amounts.unresolved, basis));
            });
            nodes.addAll(this.processes);
            return new CraftingPlanGraph(this.header, material(this.header.target()).id, nodes, this.edges, this.cycles);
        }
    }

    private static final class Amounts {

        private final int id;
        private BigInteger required = BigInteger.ZERO;
        private BigInteger input = BigInteger.ZERO;
        private BigInteger stored = BigInteger.ZERO;
        private BigInteger crafting = BigInteger.ZERO;
        private BigInteger missing = BigInteger.ZERO;
        private BigInteger unresolved = BigInteger.ZERO;

        private Amounts(int id) {
            this.id = id;
        }
    }
}
