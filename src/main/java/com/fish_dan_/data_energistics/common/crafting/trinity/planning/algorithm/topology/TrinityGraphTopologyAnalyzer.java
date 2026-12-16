package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnosticCode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityAlgorithmResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningControl;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticField;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticPhase;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraph;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.AEKey;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.ints.IntHeapPriorityQueue;
import it.unimi.dsi.fastutil.ints.IntImmutableList;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntPriorityQueue;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;

import java.util.Arrays;
import java.util.Comparator;

/**
 * Partitions the immutable AE key hypergraph with Tarjan and builds its condensation DAG.
 * <p>
 * Stable Tarjan implementation over input-to-output edges induced by every bound hypertransition.
 */
public final class TrinityGraphTopologyAnalyzer {

    /**
     * @return stateless deterministic analyzer
     */
    public static TrinityGraphTopologyAnalyzer create() {
        return new TrinityGraphTopologyAnalyzer();
    }

    /**
     * Analyzes topology while observing the request-wide cancellation and deadline boundary.
     */
    public TrinityAlgorithmResult<TrinityCraftingTopology> analyze(
                                                                   TrinityCraftingGraph catalog,
                                                                   ObjectList<TrinityPatternVariant> variants,
                                                                   int maxSccKeys,
                                                                   TrinityPlanningControl control) {
        return analyze(catalog.keys(), variants, ObjectSet.of(), maxSccKeys, control);
    }

    /** Treats the supplied stock keys as sources in a request-local subset of bound variants. */
    public TrinityAlgorithmResult<TrinityCraftingTopology> analyzeVariants(
                                                                           ObjectList<TrinityPatternVariant> variants,
                                                                           ObjectSet<AEKey> stockedInputs,
                                                                           int maxSccKeys,
                                                                           TrinityPlanningControl control) {
        return analyze(ObjectList.of(), variants, stockedInputs, maxSccKeys, control);
    }

    private TrinityAlgorithmResult<TrinityCraftingTopology> analyze(
                                                                    ObjectList<AEKey> keys,
                                                                    ObjectList<TrinityPatternVariant> variants,
                                                                    ObjectSet<AEKey> stockedInputs,
                                                                    int maxSccKeys,
                                                                    TrinityPlanningControl control) {
        if (maxSccKeys <= 0) {
            throw new IllegalArgumentException(
                    "A Trinity topology analysis requires complete inputs and a positive SCC key limit");
        }

        StopState initialState = stopState(control);
        if (initialState != StopState.RUNNING) {
            return stopped(initialState);
        }

        Graph graph = Graph.create(keys, variants, stockedInputs);
        if (graph.keys().isEmpty()) {
            throw new IllegalArgumentException("A Trinity topology requires at least one graph key");
        }
        TarjanState tarjan = new TarjanState(graph.adjacency());
        StopState traversalState = tarjan.traverse(control);
        if (traversalState != StopState.RUNNING) {
            return stopped(traversalState);
        }
        ObjectList<IntList> rawComponents = tarjan.orderedComponents();
        for (IntList component : rawComponents) {
            if (component.size() > maxSccKeys) {
                return TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                        TrinityPlanningDiagnosticCode.SCC_KEY_LIMIT,
                        Component.translatable("gui.data_energistics.trinity_planning.diagnostic.scc_key_limit"),
                        FastUtilCollections.mapOf(
                                TrinityDiagnosticField.LIMIT, maxSccKeys,
                                TrinityDiagnosticField.REQUIRED, component.size())));
            }
        }
        return TrinityAlgorithmResult.success(buildTopology(graph, variants, rawComponents, tarjan.componentByNode));
    }

    private static TrinityCraftingTopology buildTopology(
                                                         Graph graph,
                                                         ObjectList<TrinityPatternVariant> variants,
                                                         ObjectList<IntList> rawComponents,
                                                         int[] componentByNode) {
        ObjectArrayList<IntSet> predecessors = new ObjectArrayList<>(rawComponents.size());
        ObjectArrayList<IntSet> successors = new ObjectArrayList<>(rawComponents.size());
        for (int index = 0; index < rawComponents.size(); index++) {
            predecessors.add(new IntLinkedOpenHashSet(2));
            successors.add(new IntLinkedOpenHashSet(2));
        }
        boolean[] selfEdges = new boolean[rawComponents.size()];
        for (int input = 0; input < graph.adjacency().length; input++) {
            int inputComponent = componentByNode[input];
            for (int output : graph.adjacency()[input]) {
                int outputComponent = componentByNode[output];
                if (inputComponent == outputComponent) {
                    if (input == output) {
                        selfEdges[inputComponent] = true;
                    }
                } else {
                    successors.get(inputComponent).add(outputComponent);
                    predecessors.get(outputComponent).add(inputComponent);
                }
            }
        }

        ObjectArrayList<ObjectList<TrinityPatternVariant>> cycleVariants = new ObjectArrayList<>(rawComponents.size());
        ObjectArrayList<ObjectList<TrinityPatternVariant>> outputVariants = new ObjectArrayList<>(rawComponents.size());
        for (int index = 0; index < rawComponents.size(); index++) {
            cycleVariants.add(new ObjectArrayList<>());
            outputVariants.add(new ObjectArrayList<>());
        }
        var producerLists = new ObjectArrayList<ObjectArrayList<TrinityPatternVariant>>(graph.keys().size());
        for (int node = 0; node < graph.keys().size(); node++) {
            producerLists.add(new ObjectArrayList<>());
        }
        // Component indexes are dense. A one-based stamp deduplicates each side without two sets per variant.
        int[] inputStamp = new int[rawComponents.size()];
        int[] outputStamp = new int[rawComponents.size()];
        for (int index = 0; index < variants.size(); index++) {
            int stamp = index + 1;
            TrinityPatternVariant variant = variants.get(index);
            for (int inputNode : graph.inputs()[index]) {
                inputStamp[componentByNode[inputNode]] = stamp;
            }
            for (int outputNode : graph.outputs()[index]) {
                producerLists.get(outputNode).add(variant);
                int outputComponent = componentByNode[outputNode];
                if (outputStamp[outputComponent] == stamp) continue;
                outputStamp[outputComponent] = stamp;
                outputVariants.get(outputComponent).add(variant);
                if (inputStamp[outputComponent] == stamp) {
                    cycleVariants.get(outputComponent).add(variant);
                }
            }
        }

        ObjectArrayList<TrinityStronglyConnectedComponent> components = new ObjectArrayList<>(rawComponents.size());
        Object2IntLinkedOpenHashMap<AEKey> mapping = new Object2IntLinkedOpenHashMap<>(graph.keys().size());
        for (int componentIndex = 0; componentIndex < rawComponents.size(); componentIndex++) {
            IntList nodes = rawComponents.get(componentIndex);
            ObjectList<AEKey> keys = new ObjectArrayList<>(nodes.size());
            for (int i = 0; i < nodes.size(); i++) {
                AEKey key = graph.keys().get(nodes.getInt(i));
                keys.add(key);
                mapping.put(key, componentIndex);
            }
            if (cycleVariants.get(componentIndex).size() > 1) cycleVariants.get(componentIndex).sort(Comparator.naturalOrder());
            if (outputVariants.get(componentIndex).size() > 1) outputVariants.get(componentIndex).sort(Comparator.naturalOrder());
            components.add(new TrinityStronglyConnectedComponent(
                    componentIndex,
                    keys,
                    nodes.size() > 1 || selfEdges[componentIndex],
                    cycleVariants.get(componentIndex),
                    sortedComponentIndexes(predecessors.get(componentIndex)),
                    sortedComponentIndexes(successors.get(componentIndex))));
        }
        var variantsByOutputComponent = new Int2ObjectLinkedOpenHashMap<ObjectList<TrinityPatternVariant>>(outputVariants.size());
        for (int componentIndex = 0; componentIndex < outputVariants.size(); componentIndex++) {
            variantsByOutputComponent.put(componentIndex, FastUtilCollections.immutableList(outputVariants.get(componentIndex)));
        }
        var variantsByOutputKey = new Object2ObjectLinkedOpenHashMap<AEKey, ObjectList<TrinityPatternVariant>>(producerLists.size());
        for (int node = 0; node < producerLists.size(); node++) {
            var producers = producerLists.get(node);
            if (!producers.isEmpty()) {
                if (producers.size() > 1) producers.sort(Comparator.naturalOrder());
                variantsByOutputKey.put(graph.keys().get(node), FastUtilCollections.immutableList(producers));
            }
        }
        Object2IntLinkedOpenHashMap<TrinityPatternVariant> cyclicOwnerByVariant = new Object2IntLinkedOpenHashMap<>();
        for (TrinityStronglyConnectedComponent component : components) {
            if (!component.cyclic()) {
                continue;
            }
            for (TrinityPatternVariant variant : component.cycleVariants()) {
                if (cyclicOwnerByVariant.containsKey(variant) &&
                        cyclicOwnerByVariant.getInt(variant) != component.index()) {
                    throw new IllegalStateException("A Trinity feedback transition cannot belong to multiple SCCs");
                }
                cyclicOwnerByVariant.put(variant, component.index());
            }
        }
        var order = topologicalOrder(predecessors, successors);
        var positions = new int[order.size()];
        for (int i = 0; i < order.size(); i++) positions[order.getInt(i)] = i;
        return new TrinityCraftingTopology(
                components,
                mapping,
                order, new IntImmutableList(positions),
                variantsByOutputComponent,
                variantsByOutputKey,
                cyclicOwnerByVariant);
    }

    /** Condensation edges must be numerically ordered independently of graph traversal and insertion order. */
    private static IntList sortedComponentIndexes(IntSet indexes) {
        if (indexes.isEmpty()) return IntImmutableList.of();
        int[] sorted = indexes.toIntArray();
        if (sorted.length > 1) IntArrays.quickSort(sorted);
        return new IntImmutableList(sorted);
    }

    private static IntList topologicalOrder(
                                            ObjectList<? extends IntSet> predecessors,
                                            ObjectList<? extends IntSet> successors) {
        int[] indegree = predecessors.stream().mapToInt(IntSet::size).toArray();
        IntPriorityQueue ready = new IntHeapPriorityQueue();
        for (int index = 0; index < indegree.length; index++) {
            if (indegree[index] == 0) {
                ready.enqueue(index);
            }
        }
        int[] order = new int[indegree.length];
        int count = 0;
        while (!ready.isEmpty()) {
            int component = ready.dequeueInt();
            order[count++] = component;
            for (int successor : successors.get(component)) {
                indegree[successor]--;
                if (indegree[successor] == 0) {
                    ready.enqueue(successor);
                }
            }
        }
        if (count != indegree.length) {
            throw new IllegalStateException("Tarjan condensation unexpectedly contains a cycle");
        }
        return new IntImmutableList(order);
    }

    private static StopState stopState(TrinityPlanningControl control) {
        if (control.cancellationRequested()) {
            return StopState.CANCELLED;
        }
        return control.deadlineExceeded() ? StopState.DEADLINE_EXCEEDED : StopState.RUNNING;
    }

    private static <T> TrinityAlgorithmResult<T> stopped(StopState state) {
        return switch (state) {
            case CANCELLED -> TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                    TrinityPlanningDiagnosticCode.CALCULATION_CANCELLED,
                    Component.translatable("gui.data_energistics.trinity_planning.diagnostic.cancelled"),
                    FastUtilCollections.mapOf(TrinityDiagnosticField.PHASE, TrinityDiagnosticPhase.TOPOLOGY)));
            case DEADLINE_EXCEEDED -> TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                    TrinityPlanningDiagnosticCode.MIP_TIMEOUT,
                    Component.translatable("gui.data_energistics.trinity_planning.diagnostic.timeout"),
                    FastUtilCollections.mapOf(TrinityDiagnosticField.PHASE, TrinityDiagnosticPhase.TOPOLOGY)));
            case RUNNING -> throw new IllegalArgumentException("A running Trinity topology analysis is not stopped");
        };
    }

    private record Graph(ObjectList<AEKey> keys, int[][] inputs, int[][] outputs, int[][] adjacency) {

        private static Graph create(ObjectList<AEKey> publishedKeys,
                                    ObjectList<TrinityPatternVariant> variants,
                                    ObjectSet<AEKey> stockedInputs) {
            var keys = new ObjectArrayList<AEKey>(publishedKeys.size());
            var indexes = new Object2IntOpenHashMap<AEKey>(publishedKeys.size());
            indexes.defaultReturnValue(-1);
            for (AEKey key : publishedKeys) {
                indexOf(key, indexes, keys);
            }

            // Resolve each endpoint once for both Tarjan traversal and the per-component producer indexes.
            int[][] inputs = new int[variants.size()][];
            int[][] outputs = new int[variants.size()][];
            for (int i = 0; i < variants.size(); i++) {
                var variant = variants.get(i);
                if (variant == null) {
                    throw new IllegalArgumentException("A Trinity topology cannot contain a null variant");
                }
                int[] sources = new int[variant.inputs().size()];
                int sourceCount = 0;
                for (AEKey key : variant.inputs().keySet()) {
                    sources[sourceCount++] = indexOf(key, indexes, keys);
                }
                inputs[i] = sources;
                // Retained tools remain graph nodes and inputs. Their unchanged returns create no producer edges.
                var dependencies = variant.dependencyOutputs();
                int[] targets = new int[dependencies.size()];
                int targetCount = 0;
                for (AEKey key : variant.outputs().keySet()) {
                    int node = indexOf(key, indexes, keys);
                    if ((dependencies == variant.outputs() || dependencies.containsKey(key)) && !stockedInputs.contains(key)) {
                        targets[targetCount++] = node;
                    }
                }
                outputs[i] = targetCount == targets.length ? targets : Arrays.copyOf(targets, targetCount);
            }
            // Group consumers first so duplicate input-output edges never require a full Cartesian buffer.
            int[] counts = new int[keys.size()];
            for (int i = 0; i < inputs.length; i++) {
                for (int input : inputs[i]) counts[input]++;
            }
            int[][] adjacency = new int[keys.size()][];
            for (int i = 0; i < counts.length; i++) {
                adjacency[i] = counts[i] == 0 ? IntArrays.EMPTY_ARRAY : new int[counts[i]];
            }
            Arrays.fill(counts, 0);
            for (int i = 0; i < inputs.length; i++) {
                for (int input : inputs[i]) adjacency[input][counts[input]++] = i;
            }
            Arrays.fill(counts, -1);
            // Reuse the row table and the count array as output stamps. A single consumer
            // can share its already unique output row with all its inputs.
            var unique = new IntArrayList();
            for (int input = 0; input < adjacency.length; input++) {
                int[] consumers = adjacency[input];
                if (consumers.length == 0) continue;
                if (consumers.length == 1) {
                    adjacency[input] = outputs[consumers[0]];
                    continue;
                }
                unique.clear();
                for (int consumer : consumers) {
                    for (int output : outputs[consumer]) {
                        if (counts[output] == input) continue;
                        counts[output] = input;
                        unique.add(output);
                    }
                }
                adjacency[input] = unique.toIntArray();
            }
            return new Graph(keys, inputs, outputs, adjacency);
        }

        private static int indexOf(AEKey key, Object2IntMap<AEKey> indexes, ObjectList<AEKey> keys) {
            int existing = indexes.putIfAbsent(key, keys.size());
            if (existing >= 0) return existing;
            keys.add(key);
            return keys.size() - 1;
        }
    }

    private static final class TarjanState {

        private final int[][] adjacency;
        private final int[] indexes;
        private final int[] lowLinks;
        private final boolean[] onStack;
        private final IntArrayList stack = new IntArrayList();
        private final ObjectArrayList<TarjanFrame> frames = new ObjectArrayList<>();
        private final int[] componentByNode;
        private int componentCount;
        private int nextIndex;

        private TarjanState(int[][] adjacency) {
            this.adjacency = adjacency;
            this.indexes = new int[adjacency.length];
            this.lowLinks = new int[adjacency.length];
            this.onStack = new boolean[adjacency.length];
            this.componentByNode = new int[adjacency.length];
            Arrays.fill(this.indexes, -1);
        }

        private StopState traverse(TrinityPlanningControl control) {
            for (int node = 0; node < this.adjacency.length; node++) {
                StopState state = stopState(control);
                if (state != StopState.RUNNING) {
                    return state;
                }
                if (this.indexes[node] < 0) {
                    state = traverseFrom(node, control);
                    if (state != StopState.RUNNING) {
                        return state;
                    }
                }
            }
            return StopState.RUNNING;
        }

        private StopState traverseFrom(int start, TrinityPlanningControl control) {
            discover(start);
            frames.push(new TarjanFrame(start, -1));
            while (!frames.isEmpty()) {
                StopState state = stopState(control);
                if (state != StopState.RUNNING) {
                    return state;
                }
                TarjanFrame frame = frames.top();
                int[] successors = this.adjacency[frame.node];
                if (frame.nextSuccessor < successors.length) {
                    int successor = successors[frame.nextSuccessor++];
                    if (this.indexes[successor] < 0) {
                        discover(successor);
                        frames.push(new TarjanFrame(successor, frame.node));
                    } else if (this.onStack[successor]) {
                        this.lowLinks[frame.node] = Math.min(
                                this.lowLinks[frame.node],
                                this.indexes[successor]);
                    }
                    continue;
                }

                frames.pop();
                if (frame.parent >= 0) {
                    this.lowLinks[frame.parent] = Math.min(
                            this.lowLinks[frame.parent],
                            this.lowLinks[frame.node]);
                }
                completeComponent(frame.node);
            }
            return StopState.RUNNING;
        }

        private void discover(int node) {
            this.indexes[node] = this.nextIndex;
            this.lowLinks[node] = this.nextIndex;
            this.nextIndex++;
            this.stack.push(node);
            this.onStack[node] = true;
        }

        private void completeComponent(int node) {
            if (this.lowLinks[node] != this.indexes[node]) {
                return;
            }
            int member;
            do {
                member = this.stack.popInt();
                this.onStack[member] = false;
                this.componentByNode[member] = this.componentCount;
            } while (member != node);
            this.componentCount++;
        }

        // Visiting nodes in index order numbers components by their minimum node and sorts members in one pass.
        private ObjectList<IntList> orderedComponents() {
            var ordered = new ObjectArrayList<IntList>(this.componentCount);
            int[] remap = new int[this.componentCount];
            Arrays.fill(remap, -1);
            for (int node = 0; node < this.componentByNode.length; node++) {
                int raw = this.componentByNode[node];
                if (remap[raw] < 0) {
                    remap[raw] = ordered.size();
                    ordered.add(new IntArrayList(1));
                }
                this.componentByNode[node] = remap[raw];
                ordered.get(remap[raw]).add(node);
            }
            return ordered;
        }
    }

    private static final class TarjanFrame {

        private final int node;
        private final int parent;
        private int nextSuccessor;

        private TarjanFrame(int node, int parent) {
            this.node = node;
            this.parent = parent;
        }
    }

    private enum StopState {
        RUNNING,
        CANCELLED,
        DEADLINE_EXCEEDED
    }
}
