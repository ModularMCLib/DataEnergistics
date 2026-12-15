package com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan;

import com.fish_dan_.data_energistics.common.crafting.trinity.execution.admission.TrinityCpuExecutablePlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.CraftingQuantityMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternIdentity;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.projection.TrinityAe2AmountProjection;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.sameitem.TrinitySameItemPolicy;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntLists;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.Object2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.math.BigInteger;

/**
 * Executable compact plan understood exclusively by Trinity crafting CPUs.
 * <p>
 * Fully validated immutable implementation of the compact Trinity-only crafting plan.
 */
public final class TrinityCraftingPlan implements TrinityCpuExecutablePlan {

    private final GenericStack finalOutput;
    private final BigInteger exactFinalOutputAmount;
    private final BigInteger exactBytes;
    private final boolean multiplePaths;
    private final long catalogRevision;
    private final CraftingQuantityMode quantityMode;
    private final TrinitySameItemPolicy sameItemPolicy;
    private final Object2ObjectMap<AEKey, BigInteger> initialExpectedInputs;
    private final Object2ObjectMap<AEKey, BigInteger> physicalInitialInputs;
    private final Object2ObjectMap<TrinityPatternIdentity, BigInteger> patternFirings;
    private final Object2ObjectMap<AEKey, BigInteger> plannedOutputs;
    private final ObjectList<TrinityPlanStage> stages;
    private final IntList stageOrder;
    private final ObjectList<TrinityCycleRepeatBlock> cycleRepeatBlocks;
    private final Object2ObjectMap<AEKey, BigInteger> minimumSeed;
    private final Object2ObjectMap<AEKey, BigInteger> targetNetChange;
    private final ObjectList<TrinityPlanningDiagnostic> diagnostics;
    private final TrinityPlanningStatistics statistics;
    private final Object2ObjectMap<AEKey, BigInteger> exactEmittedItems;

    private TrinityCraftingPlan(Builder builder) {
        GenericStack finalOutput = builder.finalOutput;
        if (finalOutput == null || finalOutput.amount() <= 0L) {
            throw new IllegalStateException("A Trinity plan requires a positive final output");
        }
        BigInteger exactFinalOutputAmount = builder.exactFinalOutputAmount == null ?
                BigInteger.valueOf(finalOutput.amount()) : builder.exactFinalOutputAmount;
        if (exactFinalOutputAmount.signum() <= 0) {
            throw new IllegalArgumentException("A Trinity plan requires a positive exact final output amount");
        }
        if (TrinityAe2AmountProjection.toAe2Amount(exactFinalOutputAmount) != finalOutput.amount()) {
            throw new IllegalArgumentException("A Trinity plan final output must match its exact amount projection");
        }
        CraftingQuantityMode quantityMode = builder.quantityMode;
        if (builder.exactBytes.signum() < 0 || builder.catalogRevision < 0L || quantityMode == null) {
            throw new IllegalStateException("A Trinity plan requires bytes, revision and quantity mode");
        }

        this.finalOutput = finalOutput;
        this.exactFinalOutputAmount = exactFinalOutputAmount;
        this.exactBytes = builder.exactBytes;
        this.multiplePaths = builder.multiplePaths;
        this.catalogRevision = builder.catalogRevision;
        this.quantityMode = quantityMode;
        this.sameItemPolicy = builder.sameItemPolicy;
        this.initialExpectedInputs = TrinityPlanAmounts.validatePositive(
                builder.initialExpectedInputs,
                "initial expected input");
        this.physicalInitialInputs = this.initialExpectedInputs;
        this.patternFirings = validatePatternFirings(builder.patternFirings);
        this.stages = validateStages(builder.stages);
        this.stageOrder = validateStageOrder(builder.stageOrder, this.stages);
        this.cycleRepeatBlocks = validateRepeatBlocks(builder.cycleRepeatBlocks, this.stages);
        this.plannedOutputs = calculatePlannedOutputs(
                this.stages,
                this.cycleRepeatBlocks,
                this.sameItemPolicy);
        this.minimumSeed = TrinityPlanAmounts.validatePositive(builder.minimumSeed, "minimum seed");
        this.targetNetChange = TrinityPlanAmounts.validateSignedNonZero(builder.targetNetChange, "target net change");
        this.diagnostics = validateDiagnostics(builder.diagnostics);
        this.statistics = builder.statistics;

        validateLogicalBalances();
        validateFiringAggregation(this.patternFirings, this.stages, this.cycleRepeatBlocks);
        validateNetChange(this.targetNetChange, this.stages, this.cycleRepeatBlocks);
        validateGlobalMinimumSeed(this.minimumSeed, this.cycleRepeatBlocks);
        validateExecutionBalances(
                this.initialExpectedInputs,
                this.stages,
                this.stageOrder,
                this.cycleRepeatBlocks);
        validateTargetSemantics();
        if (!this.plannedOutputs.containsKey(this.finalOutput.what())) {
            throw new IllegalArgumentException("A Trinity plan must schedule its final output");
        }

        this.exactEmittedItems = TrinityPlanAmounts.validatePositive(
                builder.emittedItems,
                "emitted item");
    }

    private TrinityCraftingPlan(TrinityCraftingPlan source, TrinityPlanningStatistics statistics,
                                Object2ObjectMap<AEKey, BigInteger> physicalInitialInputs) {
        this.finalOutput = source.finalOutput;
        this.exactFinalOutputAmount = source.exactFinalOutputAmount;
        this.exactBytes = source.exactBytes;
        this.multiplePaths = source.multiplePaths;
        this.catalogRevision = source.catalogRevision;
        this.quantityMode = source.quantityMode;
        this.sameItemPolicy = source.sameItemPolicy;
        this.initialExpectedInputs = source.initialExpectedInputs;
        this.physicalInitialInputs = TrinityPlanAmounts.validatePositive(physicalInitialInputs, "physical initial input");
        this.patternFirings = source.patternFirings;
        this.plannedOutputs = source.plannedOutputs;
        this.stages = source.stages;
        this.stageOrder = source.stageOrder;
        this.cycleRepeatBlocks = source.cycleRepeatBlocks;
        this.minimumSeed = source.minimumSeed;
        this.targetNetChange = source.targetNetChange;
        this.diagnostics = source.diagnostics;
        this.statistics = statistics;
        this.exactEmittedItems = source.exactEmittedItems;
    }

    /**
     * @return empty large-object builder used by graph planners and persistence migration
     */
    public static Builder builder() {
        return new Builder();
    }

    private static Object2ObjectMap<TrinityPatternIdentity, BigInteger> validatePatternFirings(
                                                                                               Object2ObjectMap<TrinityPatternIdentity, BigInteger> source) {
        if (source.isEmpty()) {
            throw new IllegalStateException("A Trinity plan requires at least one pattern firing");
        }
        Object2ObjectAVLTreeMap<TrinityPatternIdentity, BigInteger> sorted = new Object2ObjectAVLTreeMap<>();
        source.forEach((identity, count) -> {
            if (count.signum() <= 0) {
                throw new IllegalArgumentException("Trinity aggregate pattern firings must be positive");
            }
            sorted.put(identity, count);
        });
        return FastUtilCollections.immutableMap(sorted);
    }

    private static ObjectList<TrinityPlanStage> validateStages(ObjectList<TrinityPlanStage> source) {
        if (source.isEmpty()) {
            throw new IllegalStateException("A Trinity plan requires at least one stage");
        }
        IntSet indexes = new IntOpenHashSet();
        for (TrinityPlanStage stage : source) {
            if (!indexes.add(stage.index())) {
                throw new IllegalArgumentException("A Trinity plan requires unique stage indexes");
            }
        }
        for (TrinityPlanStage stage : source) {
            if (!indexes.containsAll(stage.dependencies())) {
                throw new IllegalArgumentException("A Trinity stage dependency is absent from the plan");
            }
        }
        return FastUtilCollections.immutableList(source);
    }

    private static IntList validateStageOrder(IntList source, ObjectList<TrinityPlanStage> stages) {
        if (source.size() != stages.size()) {
            throw new IllegalStateException("A Trinity plan stage order must contain every stage");
        }
        Int2ObjectOpenHashMap<TrinityPlanStage> byIndex = new Int2ObjectOpenHashMap<>();
        stages.forEach(stage -> byIndex.put(stage.index(), stage));
        IntSet completed = new IntOpenHashSet();
        for (int index : source) {
            if (!byIndex.containsKey(index)) {
                throw new IllegalArgumentException("A Trinity plan stage order must be complete and topological");
            }
            TrinityPlanStage stage = byIndex.get(index);
            if (!completed.add(index) || !completed.containsAll(stage.dependencies())) {
                throw new IllegalArgumentException("A Trinity plan stage order must be complete and topological");
            }
        }
        return IntLists.unmodifiable(new IntArrayList(source));
    }

    private static ObjectList<TrinityCycleRepeatBlock> validateRepeatBlocks(
                                                                            ObjectList<TrinityCycleRepeatBlock> source,
                                                                            ObjectList<TrinityPlanStage> stages) {
        IntSet cycleStages = new IntOpenHashSet();
        stages.stream().filter(TrinityPlanStage::cycleStage).forEach(stage -> cycleStages.add(stage.index()));
        IntSet usedStages = new IntOpenHashSet();
        IntSet blockIndexes = new IntOpenHashSet();
        for (TrinityCycleRepeatBlock block : source) {
            if (!blockIndexes.add(block.index()) ||
                    !cycleStages.containsAll(block.stageOrder())) {
                throw new IllegalArgumentException("A Trinity repeat block must reference unique cycle stages");
            }
            for (int stage : block.stageOrder()) {
                if (!usedStages.add(stage)) {
                    throw new IllegalArgumentException("A Trinity cycle stage cannot belong to multiple repeat blocks");
                }
            }
        }
        if (!usedStages.equals(cycleStages)) {
            throw new IllegalArgumentException("Every Trinity cycle stage must belong to exactly one repeat block");
        }
        return FastUtilCollections.immutableList(source);
    }

    private static ObjectList<TrinityPlanningDiagnostic> validateDiagnostics(ObjectList<TrinityPlanningDiagnostic> source) {
        return FastUtilCollections.immutableList(source);
    }

    private static void validateFiringAggregation(
                                                  Object2ObjectMap<TrinityPatternIdentity, BigInteger> expected,
                                                  ObjectList<TrinityPlanStage> stages,
                                                  ObjectList<TrinityCycleRepeatBlock> repeatBlocks) {
        Int2ObjectOpenHashMap<BigInteger> stageMultipliers = new Int2ObjectOpenHashMap<>();
        stages.forEach(stage -> stageMultipliers.put(stage.index(), BigInteger.ONE));
        for (TrinityCycleRepeatBlock block : repeatBlocks) {
            for (int stage : block.stageOrder()) {
                stageMultipliers.put(stage, block.repetitions());
            }
        }
        Object2ObjectAVLTreeMap<TrinityPatternIdentity, BigInteger> actual = new Object2ObjectAVLTreeMap<>();
        for (TrinityPlanStage stage : stages) {
            for (TrinityPlanPatternFiring firing : stage.firings()) {
                BigInteger total = firing.count().multiply(stageMultipliers.get(stage.index()));
                actual.merge(firing.patternIdentity(), total, BigInteger::add);
            }
        }
        if (!expected.equals(actual)) {
            throw new IllegalArgumentException("Trinity aggregate pattern firings do not match stage firings");
        }
    }

    private static Object2ObjectMap<AEKey, BigInteger> calculatePlannedOutputs(
                                                                               ObjectList<TrinityPlanStage> stages,
                                                                               ObjectList<TrinityCycleRepeatBlock> repeatBlocks,
                                                                               TrinitySameItemPolicy sameItemPolicy) {
        Int2ObjectOpenHashMap<BigInteger> stageMultipliers = new Int2ObjectOpenHashMap<>();
        stages.forEach(stage -> stageMultipliers.put(stage.index(), BigInteger.ONE));
        for (TrinityCycleRepeatBlock block : repeatBlocks) {
            for (int stage : block.stageOrder()) {
                stageMultipliers.put(stage, block.repetitions());
            }
        }

        Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> outputs = new Object2ObjectLinkedOpenHashMap<>();
        for (TrinityPlanStage stage : stages) {
            BigInteger stageMultiplier = stageMultipliers.get(stage.index());
            for (TrinityPlanPatternFiring firing : stage.firings()) {
                BigInteger totalFirings = firing.count().multiply(stageMultiplier);
                firing.outputs().forEach((key, amount) -> outputs.merge(
                        sameItemPolicy.normalizeKey(key),
                        amount.multiply(totalFirings),
                        BigInteger::add));
            }
        }
        return TrinityPlanAmounts.validatePositive(outputs, "planned output");
    }

    private static void validateNetChange(
                                          Object2ObjectMap<AEKey, BigInteger> expected,
                                          ObjectList<TrinityPlanStage> stages,
                                          ObjectList<TrinityCycleRepeatBlock> repeatBlocks) {
        Int2ObjectOpenHashMap<TrinityPlanStage> stagesByIndex = new Int2ObjectOpenHashMap<>();
        stages.forEach(stage -> stagesByIndex.put(stage.index(), stage));
        Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> actual = new Object2ObjectLinkedOpenHashMap<>();
        stages.stream()
                .filter(stage -> !stage.cycleStage())
                .forEach(stage -> mergeNet(actual, stage.netChange(), BigInteger.ONE));
        for (TrinityCycleRepeatBlock block : repeatBlocks) {
            Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> expectedBlock = new Object2ObjectLinkedOpenHashMap<>();
            for (int stageIndex : block.stageOrder()) {
                mergeNet(expectedBlock, stagesByIndex.get(stageIndex).netChange(), block.repetitions());
            }
            removeZeros(expectedBlock);
            if (!expectedBlock.equals(block.netChange())) {
                throw new IllegalArgumentException(
                        "Trinity repeat block net change must equal its one-cycle stages times repetitions");
            }
            mergeNet(actual, block.netChange(), BigInteger.ONE);
        }
        removeZeros(actual);
        if (!expected.equals(actual)) {
            throw new IllegalArgumentException("Trinity target net change must equal all plan stages");
        }
    }

    private static void mergeNet(
                                 Object2ObjectMap<AEKey, BigInteger> target,
                                 Object2ObjectMap<AEKey, BigInteger> change,
                                 BigInteger multiplier) {
        change.forEach((key, amount) -> target.merge(
                key,
                amount.multiply(multiplier),
                BigInteger::add));
    }

    private static void removeZeros(Object2ObjectMap<AEKey, BigInteger> amounts) {
        amounts.entrySet().removeIf(entry -> entry.getValue().signum() == 0);
    }

    private static void validateGlobalMinimumSeed(
                                                  Object2ObjectMap<AEKey, BigInteger> expected,
                                                  ObjectList<TrinityCycleRepeatBlock> repeatBlocks) {
        if (repeatBlocks.isEmpty() && !expected.isEmpty()) {
            throw new IllegalArgumentException("A Trinity plan without cycle blocks cannot declare a minimum seed");
        }
    }

    private static void validateExecutionBalances(
                                                  Object2ObjectMap<AEKey, BigInteger> initialInputs,
                                                  ObjectList<TrinityPlanStage> stages,
                                                  IntList stageOrder,
                                                  ObjectList<TrinityCycleRepeatBlock> repeatBlocks) {
        Int2ObjectOpenHashMap<TrinityPlanStage> stagesByIndex = new Int2ObjectOpenHashMap<>();
        stages.forEach(stage -> stagesByIndex.put(stage.index(), stage));
        Int2ObjectOpenHashMap<TrinityCycleRepeatBlock> blockByStage = new Int2ObjectOpenHashMap<>();
        for (TrinityCycleRepeatBlock block : repeatBlocks) {
            for (int stage : block.stageOrder()) {
                blockByStage.put(stage, block);
            }
        }
        IntSet completedBlocks = new IntOpenHashSet();
        Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> balances = new Object2ObjectLinkedOpenHashMap<>(
                initialInputs);
        for (int stageIndex : stageOrder) {
            TrinityPlanStage stage = stagesByIndex.get(stageIndex);
            if (!stage.cycleStage()) {
                requireBalances(balances, stage.requiredAtStart(), "stage " + stageIndex);
                applyChange(balances, stage.netChange(), "stage " + stageIndex);
                continue;
            }
            TrinityCycleRepeatBlock block = blockByStage.get(stageIndex);
            if (!completedBlocks.add(block.index())) {
                continue;
            }
            if (block.stageOrder().getInt(0) != stageIndex) {
                throw new IllegalArgumentException(
                        "A Trinity repeat block must first appear in its declared stage order");
            }
            requireBalances(balances, block.minimumSeed(), "repeat block " + block.index());
            applyChange(balances, block.netChange(), "repeat block " + block.index());
        }
    }

    private void validateLogicalBalances() {
        requireNormalized(this.initialExpectedInputs, "initial input");
        requireNormalized(this.minimumSeed, "minimum seed");
        requireNormalized(this.targetNetChange, "target net change");
        for (TrinityPlanStage stage : this.stages) {
            requireNormalized(stage.requiredAtStart(), "stage start");
            requireNormalized(stage.netChange(), "stage net change");
        }
        for (TrinityCycleRepeatBlock block : this.cycleRepeatBlocks) {
            requireNormalized(block.minimumSeed(), "repeat minimum seed");
            requireNormalized(block.netChange(), "repeat net change");
        }
        if (!this.sameItemPolicy.normalizeKey(this.finalOutput.what()).equals(this.finalOutput.what())) {
            throw new IllegalArgumentException("A Trinity final output must be its same-item domain representative");
        }
    }

    private void requireNormalized(Object2ObjectMap<AEKey, BigInteger> amounts, String role) {
        if (amounts.keySet().stream().anyMatch(key -> !this.sameItemPolicy.normalizeKey(key).equals(key))) {
            throw new IllegalArgumentException("A Trinity " + role + " must use same-item domain representatives");
        }
    }

    private static void requireBalances(
                                        Object2ObjectMap<AEKey, BigInteger> balances,
                                        Object2ObjectMap<AEKey, BigInteger> required,
                                        String step) {
        required.forEach((key, amount) -> {
            if (balances.getOrDefault(key, BigInteger.ZERO).compareTo(amount) < 0) {
                throw new IllegalArgumentException("Trinity " + step + " starts without its required balance");
            }
        });
    }

    private static void applyChange(
                                    Object2ObjectMap<AEKey, BigInteger> balances,
                                    Object2ObjectMap<AEKey, BigInteger> change,
                                    String step) {
        // Initial inputs are positive. Only the keys changed by this step can violate that invariant.
        change.forEach((key, amount) -> {
            int sign = balances.merge(key, amount, BigInteger::add).signum();
            if (sign < 0) {
                throw new IllegalArgumentException("Trinity " + step + " produces a negative balance");
            }
            if (sign == 0) balances.remove(key);
        });
    }

    private void validateTargetSemantics() {
        BigInteger targetDelta = this.targetNetChange.getOrDefault(this.finalOutput.what(), BigInteger.ZERO);
        if (targetDelta.signum() <= 0) {
            throw new IllegalArgumentException("A Trinity plan must have a positive target net change");
        }
        if (this.quantityMode == CraftingQuantityMode.NET_NEW &&
                targetDelta.compareTo(this.exactFinalOutputAmount) < 0) {
            throw new IllegalArgumentException("A NET_NEW Trinity plan must produce the complete requested amount");
        }
        if (this.quantityMode == CraftingQuantityMode.FINAL_TOTAL) {
            BigInteger initialTarget = this.initialExpectedInputs.getOrDefault(
                    this.finalOutput.what(),
                    BigInteger.ZERO);
            if (initialTarget.add(targetDelta).compareTo(this.exactFinalOutputAmount) < 0) {
                throw new IllegalArgumentException(
                        "A FINAL_TOTAL Trinity plan must reserve and produce the complete requested amount");
            }
        }
    }

    @Override
    public GenericStack finalOutput() {
        return this.finalOutput;
    }

    /** @return exact requested delivery amount before its AE2 long-sized projection */
    public BigInteger exactFinalOutputAmount() {
        return this.exactFinalOutputAmount;
    }

    @Override
    public long bytes() {
        return TrinityAe2AmountProjection.toAe2Bytes(this.exactBytes);
    }

    /** Returns exact CPU storage accounting before the AE2 long-only projection. */
    public BigInteger exactBytes() {
        return this.exactBytes;
    }

    @Override
    public boolean simulation() {
        return false;
    }

    @Override
    public boolean multiplePaths() {
        return this.multiplePaths;
    }

    @Override
    public KeyCounter usedItems() {
        return TrinityAe2AmountProjection.toKeyCounter(this.physicalInitialInputs);
    }

    @Override
    public KeyCounter emittedItems() {
        return TrinityAe2AmountProjection.toKeyCounter(this.exactEmittedItems);
    }

    @Override
    public KeyCounter missingItems() {
        return new KeyCounter();
    }

    /**
     * Trinity execution resolves stable identities on the server thread and never exposes mutable pattern objects.
     */
    @Override
    public Object2ObjectMap<IPatternDetails, Long> patternTimes() {
        return FastUtilCollections.mapOf();
    }

    /**
     * @return crafting-provider revision from which every retained pattern signature was captured
     */
    public long catalogRevision() {
        return this.catalogRevision;
    }

    /**
     * @return requested net-new or final-total delivery semantics
     */
    public CraftingQuantityMode quantityMode() {
        return this.quantityMode;
    }

    /** Returns the request-local logical item domains used by all stage balances. */
    public TrinitySameItemPolicy sameItemPolicy() {
        return this.sameItemPolicy;
    }

    /**
     * @return exact external initial materials, including seed that no preceding stage can produce
     */
    public Object2ObjectMap<AEKey, BigInteger> initialExpectedInputs() {
        return this.physicalInitialInputs;
    }

    /**
     * @return aggregate logical firing count keyed by stable published pattern identity
     */
    public Object2ObjectMap<TrinityPatternIdentity, BigInteger> patternFirings() {
        return this.patternFirings;
    }

    /**
     * @return exact aggregate pattern-declared outputs used by confirmation and CPU status projections
     */
    public Object2ObjectMap<AEKey, BigInteger> plannedOutputs() {
        return this.plannedOutputs;
    }

    /**
     * @return immutable dependency-addressable stages
     */
    public ObjectList<TrinityPlanStage> stages() {
        return this.stages;
    }

    /**
     * @return deterministic topological stage order
     */
    public IntList stageOrder() {
        return this.stageOrder;
    }

    /**
     * @return compact cyclic repeat blocks
     */
    public ObjectList<TrinityCycleRepeatBlock> cycleRepeatBlocks() {
        return this.cycleRepeatBlocks;
    }

    /**
     * @return exact maximum prefix deficit reserved before execution
     */
    public Object2ObjectMap<AEKey, BigInteger> minimumSeed() {
        return this.minimumSeed;
    }

    /**
     * @return informational diagnostics retained with a successful plan
     */
    public ObjectList<TrinityPlanningDiagnostic> diagnostics() {
        return this.diagnostics;
    }

    /**
     * @return deterministic solver and scheduler counters
     */
    public TrinityPlanningStatistics statistics() {
        return this.statistics;
    }

    /**
     * Creates a request-local view with fresh metrics while sharing this plan's validated immutable execution data.
     *
     * @param value metrics measured for the current planning request
     * @return independent plan view that leaves a cached plan untouched
     */
    public TrinityCraftingPlan withPlanningStatistics(TrinityPlanningStatistics value) {
        return new TrinityCraftingPlan(this, value, this.physicalInitialInputs);
    }

    /** Binds canonical tool reservations to the actual states withdrawn from this request's inventory. */
    public TrinityCraftingPlan withPhysicalInitialInputs(Object2ObjectMap<AEKey, BigInteger> physicalInputs) {
        return new TrinityCraftingPlan(this, this.statistics, physicalInputs);
    }

    /**
     * Builder keeps the large plan construction readable while the constructor performs all cross-field validation.
     */
    public static final class Builder {

        private @Nullable GenericStack finalOutput;
        private @Nullable BigInteger exactFinalOutputAmount;
        private BigInteger exactBytes = BigInteger.valueOf(-1L);
        private boolean multiplePaths;
        private long catalogRevision = -1L;
        private @Nullable CraftingQuantityMode quantityMode;
        private TrinitySameItemPolicy sameItemPolicy = TrinitySameItemPolicy.empty();
        private Object2ObjectMap<AEKey, BigInteger> initialExpectedInputs = FastUtilCollections.mapOf();
        private Object2ObjectMap<TrinityPatternIdentity, BigInteger> patternFirings = FastUtilCollections.mapOf();
        private ObjectList<TrinityPlanStage> stages = ObjectList.of();
        private IntList stageOrder = IntList.of();
        private ObjectList<TrinityCycleRepeatBlock> cycleRepeatBlocks = ObjectList.of();
        private Object2ObjectMap<AEKey, BigInteger> minimumSeed = FastUtilCollections.mapOf();
        private Object2ObjectMap<AEKey, BigInteger> targetNetChange = FastUtilCollections.mapOf();
        private Object2ObjectMap<AEKey, BigInteger> emittedItems = FastUtilCollections.mapOf();
        private ObjectList<TrinityPlanningDiagnostic> diagnostics = ObjectList.of();
        private TrinityPlanningStatistics statistics = TrinityPlanningStatistics.empty();

        private Builder() {}

        /**
         * @param value requested target and delivery amount
         * @return this builder
         */
        public Builder finalOutput(GenericStack value) {
            this.finalOutput = value;
            return this;
        }

        /**
         * @param value exact requested delivery amount; omitted callers inherit the amount from {@link #finalOutput}
         * @return this builder
         */
        public Builder exactFinalOutputAmount(BigInteger value) {
            this.exactFinalOutputAmount = value;
            return this;
        }

        /**
         * @param value conservative AE2 CPU capacity charge
         * @return this builder
         */
        public Builder bytes(BigInteger value) {
            this.exactBytes = value;
            return this;
        }

        /**
         * @param value whether the graph offered multiple producer routes
         * @return this builder
         */
        public Builder multiplePaths(boolean value) {
            this.multiplePaths = value;
            return this;
        }

        /**
         * @param value provider revision used by the immutable graph
         * @return this builder
         */
        public Builder catalogRevision(long value) {
            this.catalogRevision = value;
            return this;
        }

        /**
         * @param value requested delivery semantics
         * @return this builder
         */
        public Builder quantityMode(CraftingQuantityMode value) {
            this.quantityMode = value;
            return this;
        }

        /**
         * @param value request-local logical item-domain projection
         * @return this builder
         */
        public Builder sameItemPolicy(TrinitySameItemPolicy value) {
            this.sameItemPolicy = value;
            return this;
        }

        /**
         * @param value exact external materials, including seed not produced by a preceding stage
         * @return this builder
         */
        public Builder initialExpectedInputs(Object2ObjectMap<AEKey, BigInteger> value) {
            this.initialExpectedInputs = value;
            return this;
        }

        /**
         * @param value aggregate logical firing vector
         * @return this builder
         */
        public Builder patternFirings(Object2ObjectMap<TrinityPatternIdentity, BigInteger> value) {
            this.patternFirings = value;
            return this;
        }

        /**
         * @param value compact DAG and cyclic stages
         * @return this builder
         */
        public Builder stages(ObjectList<TrinityPlanStage> value) {
            this.stages = value;
            return this;
        }

        /**
         * @param value deterministic topological stage order
         * @return this builder
         */
        public Builder stageOrder(IntList value) {
            this.stageOrder = value;
            return this;
        }

        /**
         * @param value prefix-validated compact repeat blocks
         * @return this builder
         */
        public Builder cycleRepeatBlocks(ObjectList<TrinityCycleRepeatBlock> value) {
            this.cycleRepeatBlocks = value;
            return this;
        }

        /**
         * @param value exact maximum prefix deficit
         * @return this builder
         */
        public Builder minimumSeed(Object2ObjectMap<AEKey, BigInteger> value) {
            this.minimumSeed = value;
            return this;
        }

        /**
         * @param value exact signed final inventory change
         * @return this builder
         */
        public Builder targetNetChange(Object2ObjectMap<AEKey, BigInteger> value) {
            this.targetNetChange = value;
            return this;
        }

        /**
         * @param value items that AE2-compatible execution must emit
         * @return this builder
         */
        public Builder emittedItems(Object2ObjectMap<AEKey, BigInteger> value) {
            this.emittedItems = value;
            return this;
        }

        /**
         * @param value informational successful-plan diagnostics
         * @return this builder
         */
        public Builder diagnostics(ObjectList<TrinityPlanningDiagnostic> value) {
            this.diagnostics = value;
            return this;
        }

        /**
         * @param value deterministic solver and scheduler counters
         * @return this builder
         */
        public Builder statistics(TrinityPlanningStatistics value) {
            this.statistics = value;
            return this;
        }

        /**
         * @return fully validated immutable plan
         */
        public TrinityCraftingPlan build() {
            return new TrinityCraftingPlan(this);
        }
    }
}
