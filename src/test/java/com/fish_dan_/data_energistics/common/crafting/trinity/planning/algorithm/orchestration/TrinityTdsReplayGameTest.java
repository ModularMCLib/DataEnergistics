package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.crafting.display.CraftingDisplayAmount;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.trinity.capacity.TrinityCpuStorageCapacity;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.CraftingQuantityMode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnosticCode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityAlgorithmResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningControl;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningSession;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.search.TrinityTargetReachability;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityCraftingTopology;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityGraphTopologyAnalyzer;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityPatternVariantExpander;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityTransitionEffectCompactor;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.cache.TrinityComputationCache;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.cache.TrinityPlanningComputation;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.cache.TrinityPlanningComputationResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.cache.TrinityPlanningInput;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.gateway.TrinityInitialPlanningRequest;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraph;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraphPattern;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternIdentity;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.search.TrinityPatternReachability;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityInventoryCapture;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.inventory.TrinityPlanningInventory;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.TrinityCraftingPlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.plan.projection.TrinityAe2AmountProjection;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningProgressReporter;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityPlanningStageTimer;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.progress.TrinityStageBreakdown;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.request.TrinityPlanningLimits;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.sameitem.TrinitySameItemPolicy;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.planning.cache.TrinityCaptureCache;
import com.fish_dan_.data_energistics.common.menu.crafting.projection.TrinityCraftingPlanSummaryProjection;
import com.fish_dan_.data_energistics.common.menu.crafting.tree.session.CraftingPlanTreeRequest;
import com.fish_dan_.data_energistics.common.menu.crafting.tree.session.CraftingPlanTreeResult;
import com.fish_dan_.data_energistics.common.menu.crafting.tree.session.CraftingPlanTreeSession;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.assembly.TrinityCraftConfirmCycleAssembler;
import com.fish_dan_.data_energistics.common.network.packets.trinity.crafting.protocol.TrinityCraftConfirmCyclePayload;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternPublicationSignature;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternPublicationSignature.Alternative;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternPublicationSignature.Input;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;
import com.fish_dan_.data_energistics.utils.FormattingUtils;

import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.ISubMenuHost;
import appeng.me.storage.NetworkStorage;
import appeng.menu.ISubMenu;
import appeng.menu.locator.MenuLocators;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@GameTestHolder(Data_Energistics.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TrinityTdsReplayGameTest {

    private static final String TDS_RESOURCE = "/fixtures/trinity/plansnapshot_tds.json";
    private static final String SEED_STOCK_RESOURCE = "/fixtures/trinity/plansnapshot_tds_seeds.json";
    private static final int WARMUP_ROUNDS = 4;
    private static final int MEASURED_ROUNDS = 10;
    private static final TrinityPlanningLimits LIMITS = new TrinityPlanningLimits(1_024, 32_768, 5_000_000, 500);
    private static final TrinityPlanningLimits SHORTAGE_LIMITS = new TrinityPlanningLimits(
            LIMITS.maxSccKeys(), LIMITS.maxBindingVariants(), LIMITS.maxScheduleStates(), 300);
    private static final ObjectSet<TrinityPlanningDiagnosticCode> INFEASIBLE_RESULTS = ObjectSet.of(
            TrinityPlanningDiagnosticCode.INSUFFICIENT_INPUT,
            TrinityPlanningDiagnosticCode.NO_EXECUTABLE_ORDER,
            TrinityPlanningDiagnosticCode.MIP_NO_INTEGER_SOLUTION,
            TrinityPlanningDiagnosticCode.NO_PRODUCTIVE_CYCLE);

    private TrinityTdsReplayGameTest() {}

    @TestHolder("trinity_pattern_reachability_domains")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void searchIncludesOnlyAuthorizedOutputDomains(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var paper = AEItemKey.of(Items.PAPER);
        var named = new ItemStack(Items.PAPER);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Named paper"));
        var target = AEItemKey.of(named);
        var members = TrinitySameItemPolicy.ofRepresentatives(ObjectList.of(paper)).save(registries);
        var alias = members.getCompound(0).copy();
        alias.putString("item", "minecraft:book");
        members.add(alias);
        var policy = TrinitySameItemPolicy.load(members, registries);
        var exact = new Object2ObjectOpenHashMap<AEKey, ObjectList<TrinityCraftingGraphPattern>>();
        var declared = new Object2ObjectOpenHashMap<Item, ObjectList<TrinityCraftingGraphPattern>>();
        for (var output : ObjectList.of(target, paper, AEItemKey.of(Items.BOOK), AEItemKey.of(Items.STICK))) {
            var ingredient = new GenericStack(AEItemKey.of(Items.IRON_INGOT), 1L);
            var publication = new TrinityPatternPublicationSignature(paper,
                    ObjectList.of(new Input(1L, ObjectList.of(new Alternative(ingredient, null)))),
                    ObjectList.of(new GenericStack(output, 1L)), false);
            var pattern = new TrinityCraftingGraphPattern(TrinityPatternIdentity.capture(publication, registries), publication);
            exact.put(output, ObjectList.of(pattern));
            declared.computeIfAbsent(output.getItem(), ignored -> new ObjectArrayList<>()).add(pattern);
        }
        var limited = TrinityPatternReachability.find(target, TrinitySameItemPolicy.empty(), exact, declared);
        helper.assertValueEqual(limited.size(), 1, "Unmarked search must preserve components");
        var expanded = TrinityPatternReachability.find(target, policy, exact, declared);
        helper.assertValueEqual(expanded.size(), 3, "An exact producer may also appear in the authorized domain");
        helper.assertTrue(expanded.containsAll(declared.get(Items.PAPER)) && expanded.containsAll(declared.get(Items.BOOK)),
                "The persisted domain must include both paper variants and the authorized book");
        var patterns = new ObjectArrayList<TrinityCraftingGraphPattern>();
        exact.values().forEach(patterns::addAll);
        var graph = new TrinityCraftingGraph(1L, patterns);
        var namedOnly = graph.reachableSubgraph(target);
        helper.assertTrue(graph.reachableSubgraph(target) == namedOnly, "Repeat selection must reuse the exact target graph");
        helper.assertValueEqual(graph.reachableSubgraph(paper).patterns(), exact.get(paper), "A different target requires its own closure");
        var replacement = new TrinityCraftingGraph(2L, exact.get(paper));
        helper.assertTrue(replacement.reachableSubgraph(target).patterns().isEmpty(), "New publications cannot reuse stale producers");
        helper.succeed();
    }

    @TestHolder("trinity_multi_output_structure")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void sharesStructureAcrossOutputsWithoutSharingDemand(GameTestHelper helper) throws Exception {
        var iron = AEItemKey.of(Items.IRON_INGOT);
        var gold = AEItemKey.of(Items.GOLD_INGOT);
        var dust = AEItemKey.of(Items.REDSTONE);
        var publication = new TrinityPatternPublicationSignature(AEItemKey.of(Items.PAPER),
                ObjectList.of(new Input(1L, ObjectList.of(new Alternative(new GenericStack(iron, 1L), null)))),
                ObjectList.of(new GenericStack(gold, 2L), new GenericStack(dust, 3L)), false);
        var identity = TrinityPatternIdentity.capture(publication, helper.getLevel().registryAccess());
        var graph = new TrinityCraftingGraph(1L, ObjectList.of(new TrinityCraftingGraphPattern(identity, publication)));
        var stock = TrinityPlanningInventory.finite(FastUtilCollections.mapOf(iron, BigInteger.TEN));
        helper.assertValueEqual(graph.reachabilityKey(gold), graph.reachabilityKey(dust), "Sibling outputs share the producer closure");
        var seeds = new TrinityCaptureCache(graph, context -> {
            throw new AssertionError("Selecting a cached seed must not invoke a live recipe rule");
        }, 1L, helper.getLevel().registryAccess());
        seeds.remember(gold, graph, graph.sameItemPolicy(gold));
        helper.assertTrue(seeds.seed(dust) == seeds.seed(gold) && seeds.seed(gold) != null, "Sibling outputs reuse one capture seed");
        var alternative = new TrinityPatternPublicationSignature(AEItemKey.of(Items.BOOK),
                ObjectList.of(new Input(1L, ObjectList.of(new Alternative(new GenericStack(iron, 1L), null)))),
                ObjectList.of(new GenericStack(dust, 1L)), false);
        var second = new TrinityCraftingGraphPattern(TrinityPatternIdentity.capture(alternative, helper.getLevel().registryAccess()), alternative);
        var extended = new TrinityCraftingGraph(2L, ObjectList.of(graph.patterns().getFirst(), second));
        helper.assertValueEqual(extended.reachableSubgraph(gold).patterns().size(), 1, "Gold has only one producer");
        helper.assertValueEqual(extended.reachableSubgraph(dust).patterns().size(), 2, "A byproduct must retain its alternative route");
        try (var cache = TrinityComputationCache.create(Runnable::run, 64)) {
            var computation = TrinityPlanningComputation.create(cache, TrinityGraphPlanner.pipeline());
            for (int round = 0; round < 4; round++) {
                var target = round % 2 == 0 ? gold : dust;
                var inventory = round == 2 ? TrinityPlanningInventory.empty() : stock;
                var result = computation.calculate(new TrinityPlanningInput(1L, graph, target, BigInteger.valueOf(5),
                        CraftingQuantityMode.NET_NEW, inventory, LIMITS), TrinityPlanningProgressReporter.none());
                var stats = result.cacheStatistics();
                helper.assertTrue(stats.targetStructureHit() == (round > 0), "Both outputs must use one compiled structure");
                helper.assertTrue(stats.cycleUnitBuilds() == 0 && stats.mipTemplateBuilds() == 0, "A DAG needs no cycle proofs");
                if (round == 2) {
                    helper.assertTrue(!result.result().successful(), "A shared structure must not retain earlier stock");
                    continue;
                }
                var plan = result.result().value();
                helper.assertValueEqual(plan.finalOutput().what(), target, "Requested output");
                helper.assertValueEqual(plan.initialExpectedInputs().get(iron), BigInteger.valueOf(target.equals(gold) ? 3 : 2),
                        "Each output has its own yield and required input");
            }
            // Distinct final patterns depend on the same upstream publication, with different yields.
            var diamond = AEItemKey.of(Items.DIAMOND);
            var emerald = AEItemKey.of(Items.EMERALD);
            var chain = new TrinityCraftingGraph(3L, ObjectList.of(graph.patterns().getFirst(),
                    downstream(helper, gold, diamond), downstream(helper, dust, emerald)));
            // A fresh Grid has never requested the common intermediate itself.
            for (var output : ObjectList.of(diamond, emerald)) {
                var result = computation.calculate(new TrinityPlanningInput(2L, chain, output, BigInteger.valueOf(5),
                        CraftingQuantityMode.NET_NEW, stock, LIMITS), TrinityPlanningProgressReporter.none());
                helper.assertValueEqual(result.cacheStatistics().sharedPatterns(), output.equals(diamond) ? 0 : 1, "Reuse the common parent");
                var plan = result.result().value();
                helper.assertValueEqual(plan.initialExpectedInputs().get(iron), BigInteger.valueOf(output.equals(diamond) ? 3 : 2),
                        "Use the actual upstream yield");
                helper.assertValueEqual(plan.finalOutput().what(), output, "Keep terminal outputs separate");
            }
            var empty = computation.calculate(new TrinityPlanningInput(2L, chain, diamond, BigInteger.ONE,
                    CraftingQuantityMode.NET_NEW, TrinityPlanningInventory.empty(), LIMITS), TrinityPlanningProgressReporter.none());
            helper.assertTrue(!empty.result().successful(), "A cached extension cannot supply missing stock");
        }
        helper.succeed();
    }

    private static TrinityCraftingGraphPattern downstream(GameTestHelper helper, AEKey input, AEKey output) {
        var publication = new TrinityPatternPublicationSignature(AEItemKey.of(Items.BOOK),
                ObjectList.of(new Input(1L, ObjectList.of(new Alternative(new GenericStack(input, 1L), null)))),
                ObjectList.of(new GenericStack(output, 1L)), false);
        return new TrinityCraftingGraphPattern(TrinityPatternIdentity.capture(publication, helper.getLevel().registryAccess()), publication);
    }

    @TestHolder("trinity_lazy_cycle_proofs")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void deterministicCycleDoesNotBuildMipTemplate(GameTestHelper helper) throws Exception {
        var seed = AEItemKey.of(Items.WHEAT_SEEDS);
        var publication = new TrinityPatternPublicationSignature(AEItemKey.of(Items.PAPER),
                ObjectList.of(new Input(1L, ObjectList.of(new Alternative(new GenericStack(seed, 1L), null)))),
                ObjectList.of(new GenericStack(seed, 2L)), false);
        var identity = TrinityPatternIdentity.capture(publication, helper.getLevel().registryAccess());
        var graph = new TrinityCraftingGraph(1L, ObjectList.of(new TrinityCraftingGraphPattern(identity, publication)));
        var stock = TrinityPlanningInventory.finite(FastUtilCollections.mapOf(seed, BigInteger.ONE));
        try (var cache = TrinityComputationCache.create(Runnable::run, 64)) {
            var computation = TrinityPlanningComputation.create(cache, TrinityGraphPlanner.pipeline());
            for (int round = 0; round < 2; round++) {
                var result = computation.calculate(new TrinityPlanningInput(1L, graph, seed, BigInteger.TEN,
                        CraftingQuantityMode.NET_NEW, stock, LIMITS), TrinityPlanningProgressReporter.none());
                helper.assertTrue(result.result().successful(), "Productive cycle must preserve its seed");
                var stats = result.cacheStatistics();
                helper.assertTrue(stats.mipTemplateBuilds() == 0 && stats.mipTemplateHits() == 0, "Deterministic route needs no matrix");
                helper.assertTrue(round == 0 ? stats.cycleUnitBuilds() == 1 : stats.cycleUnitProofHits() == 1,
                        "Resolve the demanded proof once and reuse it on the second request");
            }
            var output = AEItemKey.of(Items.DIAMOND);
            var chain = new TrinityCraftingGraph(2L, ObjectList.of(graph.patterns().getFirst(), downstream(helper, seed, output)));
            for (var current : ObjectList.of(stock, stock, TrinityPlanningInventory.empty(), stock)) {
                var outcome = computation.calculate(new TrinityPlanningInput(1L, chain, output, BigInteger.TEN,
                        CraftingQuantityMode.NET_NEW, current, LIMITS), TrinityPlanningProgressReporter.none());
                helper.assertTrue(outcome.result().successful() == (current == stock), "Recheck seed thresholds after a stock change");
            }
        }
        helper.succeed();
    }

    @TestHolder("trinity_plan_snapshot_tds")
    @EmptyTemplate("5")
    @GameTest(template = "empty_5x5")
    public static void replayTds(GameTestHelper helper) throws ExecutionException, InterruptedException {
        for (long value : new long[] { Long.MIN_VALUE, -999_950, -1_050, -999, 0, 999, 1_000, 1_050, 1_150, 999_949,
                999_950, 999_999, 1_000_000, 1_050_000, 1_150_000, Long.MAX_VALUE }) {
            helper.assertValueEqual(FormattingUtils.format(value), FormattingUtils.format(BigDecimal.valueOf(value)), "Exact compact rounding");
        }
        TdsFixture fixture = readFixture(helper.getLevel().registryAccess());
        GenericStack request = fixture.request();
        TrinityCraftingGraph graph = fixture.graph();
        TrinityCraftingGraph reachable = graph.reachableSubgraph(request.what());

        var expansion = TrinityPatternVariantExpander.create().expand(reachable, LIMITS.maxBindingVariants());
        if (!expansion.successful()) {
            helper.fail("Could not expand TDS sample bindings: " + expansion.diagnostic().code());
        }
        var analysis = TrinityGraphTopologyAnalyzer.create().analyze(
                reachable, expansion.value(), LIMITS.maxSccKeys(), TrinityPlanningControl.unbounded());
        if (!analysis.successful()) {
            helper.fail("Could not analyze the TDS sample topology: " + analysis.diagnostic().code());
        }
        TrinityPlanningInventory singleSeeds = initialInventory(reachable, analysis.value());
        TrinityPlanningInventory stockedSeeds = withCycleStock(singleSeeds, fixture.stock(), fixture.seedOverrides());

        helper.assertValueEqual(request.amount(), 1L, "TDS request size");
        helper.assertValueEqual(graph.patterns().size(), 5_319, "TDS exported patterns");
        helper.assertValueEqual(reachable.patterns().size(), 3_025, "TDS reachable patterns");
        int largestComponent = analysis.value().components().stream().mapToInt(component -> component.keys().size()).max().orElseThrow();
        helper.assertValueEqual(largestComponent, 559, "TDS largest strongly connected component");
        helper.assertValueEqual(singleSeeds.unlimitedKeys().size(), 1_082, "TDS unlimited leaf materials");
        helper.assertValueEqual(singleSeeds.finiteAmounts().size(), 588, "TDS finite cycle seeds");
        Data_Energistics.LOGGER.info(
                "Trinity TDS replay loaded {} patterns ({} reachable), {} unlimited leaf materials and {} cycle seed keys",
                graph.patterns().size(), reachable.patterns().size(), singleSeeds.unlimitedKeys().size(),
                singleSeeds.finiteAmounts().size());

        // Each direct call rebuilds the graph. Keep JVM warmup separate from structural cache hits.
        for (int round = 0; round < WARMUP_ROUNDS + MEASURED_ROUNDS; round++) {
            String phase = round < WARMUP_ROUNDS ? "warmup" : "measured";
            var result = planWithinBudget(helper, fixture, stockedSeeds, LIMITS, phase + " stocked " + round);
            verifyPlan(helper, request, stockedSeeds, result);
            var shortage = planWithinBudget(helper, fixture, singleSeeds, SHORTAGE_LIMITS, phase + " shortage " + round);
            verifyShortage(helper, shortage);
        }
        var storage = new NetworkStorage();
        storage.mount(0, new TrinityPlanningTestStorage(stockedSeeds, Thread.currentThread()));
        var source = IActionSource.empty();
        // Use an independent publication so fixture verification cannot warm the first measured selection.
        var publication = new TrinityCraftingGraph(graph.revision(), graph.patterns());
        var capacity = TrinityCpuStorageCapacity.finite(Long.MAX_VALUE);
        try (var worker = Executors.newSingleThreadExecutor();
                var cache = TrinityComputationCache.create(Runnable::run, TrinityComputationCache.DEFAULT_GRID_ENTRY_LIMIT)) {
            var computation = TrinityPlanningComputation.create(cache, TrinityGraphPlanner.pipeline());
            for (int round = 0; round < WARMUP_ROUNDS + MEASURED_ROUNDS; round++) {
                long start = System.nanoTime();
                var selected = publication.reachableSubgraph(request.what());
                long captureStart = System.nanoTime();
                var captured = TrinityInventoryCapture.capture(selected, selected.sameItemPolicy(request.what()),
                        storage, source, TrinityPlanningProgressReporter.none());
                long capturedAt = System.nanoTime();
                var input = new TrinityPlanningInput(1L, selected, request.what(), BigInteger.valueOf(request.amount()),
                        CraftingQuantityMode.NET_NEW, captured.inventory(), LIMITS);
                var attempt = new TrinityInitialPlanningRequest(round + 1L, input, capacity, TrinityPlanningProgressReporter.none());
                long submitted = System.nanoTime();
                var run = worker.submit(() -> {
                    long entered = System.nanoTime();
                    var timer = new TrinityPlanningStageTimer(attempt.progress());
                    var computed = computation.calculate(attempt.input(), timer);
                    return new MeasuredRun(entered, System.nanoTime(), computed, timer);
                }).get();
                long returned = System.nanoTime();
                long nanos = run.completed() - run.entered();
                var outcome = run.outcome();
                var stats = outcome.cacheStatistics();
                Data_Energistics.LOGGER.info("TDS proofs round={} units={} unitHits={} unitUs={} templates={} templateHits={} templateUs={}",
                        round, stats.cycleUnitBuilds(), stats.cycleUnitProofHits(), stats.cycleUnitBuildNanos() / 1000,
                        stats.mipTemplateBuilds(), stats.mipTemplateHits(), stats.mipTemplateBuildNanos() / 1000);
                Data_Energistics.LOGGER.info("TDS stages us round={} graph={} capture={} input={} handoff={} worker={} return={} total={}{}",
                        round, (captureStart - start) / 1000, (capturedAt - captureStart) / 1000, (submitted - capturedAt) / 1000,
                        (run.entered() - submitted) / 1000, nanos / 1000, (returned - run.completed()) / 1000,
                        (returned - start) / 1000, run.timer().finish(run.completed()));
                helper.assertTrue(attempt.input().inventory() == captured.inventory(), "Worker input must share the frozen inventory");
                helper.assertTrue(selected.reachableSubgraph(request.what()) == selected, "Target closure must be stable");
                helper.assertValueEqual(captured.inventory(), stockedSeeds, "Server capture must preserve exact TDS stock");
                Data_Energistics.LOGGER.info("Trinity TDS cache {} round {} in {} us ({})",
                        round < WARMUP_ROUNDS ? "warmup" : "measured", round, TimeUnit.NANOSECONDS.toMicros(nanos), outcome.cachePath());
                helper.assertTrue(outcome.cacheStatistics().targetStructureHit() == (round > 0), "Unexpected TDS cache hit state");
                if (round > 0) {
                    helper.assertTrue(stats.cycleUnitBuilds() == 0 && stats.mipTemplateBuilds() == 0,
                            "Repeated TDS demand must reuse structural cycle evidence");
                }
                verifyPlan(helper, request, stockedSeeds, outcome.result());
                if (round == WARMUP_ROUNDS + MEASURED_ROUNDS - 1) verifyConfirmation(helper, outcome.result().value());
            }
            verifyOverlap(helper, graph, request, stockedSeeds, computation);
        }
        var topology = analysis.value();
        helper.assertTrue(TrinityTargetReachability.hasReachableCycle(topology, topology.componentByKey().getInt(request.what())),
                "TDS target requires a cycle");
        var compactor = TrinityTransitionEffectCompactor.create();
        var policy = reachable.sameItemPolicy(request.what());
        var reversed = new ObjectArrayList<>(expansion.value());
        reversed.sort(Comparator.reverseOrder());
        var first = reversed.getFirst();
        helper.assertValueEqual(compactor.compact(reversed, policy), compactor.compact(expansion.value(), policy),
                "Variant order must not change the representative for each transition");
        helper.assertTrue(reversed.getFirst() == first, "Compaction must preserve caller order");
    }

    private record MeasuredRun(long entered, long completed, TrinityPlanningComputationResult outcome, TrinityPlanningStageTimer timer) {}

    private static void verifyOverlap(GameTestHelper helper, TrinityCraftingGraph graph, GenericStack request,
                                      TrinityPlanningInventory stock, TrinityPlanningComputation computation) throws ExecutionException, InterruptedException {
        var target = AEItemKey.of(Items.BEDROCK);
        helper.assertTrue(graph.patternsProducing(target).isEmpty(), "Synthetic downstream output must have no other sources");
        var publication = new TrinityPatternPublicationSignature(AEItemKey.of(Items.PAPER),
                ObjectList.of(new Input(1L, ObjectList.of(new Alternative(request, null)))),
                ObjectList.of(new GenericStack(target, 1L)), false);
        var identity = TrinityPatternIdentity.capture(publication, helper.getLevel().registryAccess());
        var patterns = new ObjectArrayList<>(graph.patterns());
        patterns.add(new TrinityCraftingGraphPattern(identity, publication));
        var extended = new TrinityCraftingGraph(graph.revision() + 1, patterns);
        var timer = new TrinityPlanningStageTimer(TrinityPlanningProgressReporter.none());
        var outcome = computation.calculate(new TrinityPlanningInput(1L, extended, target, BigInteger.ONE,
                CraftingQuantityMode.NET_NEW, stock, LIMITS), timer);
        var stats = outcome.cacheStatistics();
        Data_Energistics.LOGGER.info("TDS overlap shared={} hits={} misses={}{}", stats.sharedPatterns(), stats.patternExpansionHits(), stats.patternExpansionMisses(), timer.finish(System.nanoTime()));
        helper.assertTrue(outcome.result().successful(), "Extended production chain must be feasible");
        helper.assertValueEqual(outcome.result().value().finalOutput().what(), target, "New downstream target");
        helper.assertTrue(stats.sharedPatterns() == 3025 && stats.patternExpansionHits() == 0 && stats.patternExpansionMisses() == 1,
                "Reuse upstream topology without looking up every expansion");
        verifyPartialOverlap(helper, graph, request, stock, computation);
    }

    private static void verifyPartialOverlap(GameTestHelper helper, TrinityCraftingGraph graph, GenericStack request,
                                             TrinityPlanningInventory stock, TrinityPlanningComputation computation) throws ExecutionException, InterruptedException {
        var first = AEItemKey.of(Items.COMMAND_BLOCK);
        var second = AEItemKey.of(Items.REPEATING_COMMAND_BLOCK);
        var catalyst = AEItemKey.of(Items.BARRIER);
        var branches = ObjectList.of(first, second);
        var patterns = new ObjectArrayList<>(graph.patterns());
        for (var output : branches) {
            var intermediate = AEItemKey.of(output.equals(first) ? Items.STRUCTURE_BLOCK : Items.JIGSAW);
            var publication = new TrinityPatternPublicationSignature(AEItemKey.of(Items.PAPER),
                    ObjectList.of(new Input(1L, ObjectList.of(new Alternative(request, null))),
                            new Input(1L, ObjectList.of(new Alternative(new GenericStack(catalyst, output.equals(first) ? 1L : 2L), null)))),
                    ObjectList.of(new GenericStack(intermediate, 1L)), false);
            patterns.add(new TrinityCraftingGraphPattern(TrinityPatternIdentity.capture(publication, helper.getLevel().registryAccess()), publication));
            patterns.add(downstream(helper, intermediate, output));
        }
        var catalog = new TrinityCraftingGraph(graph.revision() + 2, patterns);
        var amounts = new Object2ObjectLinkedOpenHashMap<>(stock.finiteAmounts());
        amounts.put(catalyst, BigInteger.TWO);
        var available = new TrinityPlanningInventory(FastUtilCollections.immutableMap(amounts), stock.unlimitedKeys());
        for (int i = 0; i < branches.size(); i++) {
            var output = branches.get(i);
            var timer = new TrinityPlanningStageTimer(TrinityPlanningProgressReporter.none());
            var result = computation.calculate(new TrinityPlanningInput(1L, catalog, output, BigInteger.ONE,
                    CraftingQuantityMode.NET_NEW, available, LIMITS), timer);
            var stats = result.cacheStatistics();
            Data_Energistics.LOGGER.info("TDS partial branch={} shared={} hits={} misses={}{}", i, stats.sharedPatterns(),
                    stats.patternExpansionHits(), stats.patternExpansionMisses(), timer.finish(System.nanoTime()));
            helper.assertTrue(result.result().successful(), "Distinct downstream branches must remain feasible");
            helper.assertTrue(stats.sharedPatterns() == 3025 && stats.patternExpansionHits() == 0 && stats.patternExpansionMisses() == 2,
                    "Reuse the shared topology and expand only the two branch patterns");
            var plan = result.result().value();
            helper.assertValueEqual(plan.finalOutput().what(), output, "Distinct terminal");
            helper.assertValueEqual(plan.initialExpectedInputs().get(catalyst), BigInteger.valueOf(i + 1), "Branch input amount");
            helper.assertTrue(plan.patternFirings().containsKey(catalog.patternsProducing(output).getFirst().identity()) &&
                    !plan.patternFirings().containsKey(catalog.patternsProducing(branches.get(1 - i)).getFirst().identity()),
                    "Only the requested branch should be scheduled");
        }
        var shortage = computation.calculate(new TrinityPlanningInput(1L, catalog, second, BigInteger.ONE,
                CraftingQuantityMode.NET_NEW, stock, LIMITS), TrinityPlanningProgressReporter.none());
        helper.assertTrue(!shortage.result().successful(), "A compiled branch must still require its extra material");
    }

    private static void verifyConfirmation(GameTestHelper helper, TrinityCraftingPlan plan) {
        var request = new CraftingPlanTreeRequest(UUID.randomUUID(), plan.finalOutput().what(), plan.exactFinalOutputAmount(),
                true, plan.quantityMode(), MenuLocators.forInventorySlot(0), new ISubMenuHost() {

                    @Override
                    public void returnToMainMenu(Player player, ISubMenu menu) {
                        throw new AssertionError("Projection must not navigate the live menu");
                    }

                    @Override
                    public ItemStack getMainMenuIcon() {
                        throw new AssertionError("Projection must not read the live host");
                    }
                }, null, null);
        var available = plan.usedItems();
        var timing = new TrinityStageBreakdown(true);
        long start = System.nanoTime();
        var confirmation = TrinityCraftingPlanSummaryProjection.create(plan, available, timing);
        var summary = confirmation.nativeSummary();
        var cycles = confirmation.cycles();
        long summarized = System.nanoTime();
        var batches = TrinityCraftConfirmCyclePayload.batches(1, 1L, cycles);
        long batched = System.nanoTime();
        var result = CraftingPlanTreeResult.fromConfirmation(plan, request, summary, cycles, available, plan.statistics().planningNanos());
        var owner = new Object();
        var session = new CraftingPlanTreeSession(request, result, 1L, owner, null);
        long submitted = System.nanoTime();
        helper.assertValueEqual(cycles.exactPlanAmounts().size(), summary.getEntries().size(), "One exact row per native entry");
        for (int i = 1; i < summary.getEntries().size(); i++) {
            helper.assertTrue(summary.getEntries().get(i - 1).compareTo(summary.getEntries().get(i)) <= 0, "AE2 summary order");
        }
        for (var entry : summary.getEntries()) {
            var key = entry.getWhat();
            var stored = plan.initialExpectedInputs().getOrDefault(key, BigInteger.ZERO);
            var crafted = plan.plannedOutputs().getOrDefault(key, BigInteger.ZERO);
            var row = cycles.exactPlanAmounts(key).orElseThrow();
            helper.assertValueEqual(row.stored(), CraftingDisplayAmount.of(stored), "Exact stored amount");
            helper.assertValueEqual(row.crafting(), CraftingDisplayAmount.of(crafted), "Exact crafting amount");
            helper.assertValueEqual(entry.getStoredAmount(), TrinityAe2AmountProjection.toAe2Amount(stored), "Native stored amount");
            helper.assertValueEqual(entry.getCraftAmount(), TrinityAe2AmountProjection.toAe2Amount(crafted), "Native crafting amount");
        }
        helper.assertTrue(result.pendingGraph() != null && result.graph() == null && !session.isPlanning(),
                "The confirmation must be usable independently of tree completion");
        long assemblyStarted = System.nanoTime();
        var assembler = new TrinityCraftConfirmCycleAssembler();
        for (int i = batches.size() - 1; i >= 0; i--) {
            var assembled = assembler.accept(batches.get(i));
            helper.assertTrue(assembled.isPresent() == (i == 0), "Only a complete summary may be published");
            if (i == 0) {
                var restored = assembled.orElseThrow().summary();
                helper.assertValueEqual(restored.exactPlanAmounts(), cycles.exactPlanAmounts(), "Exact confirmation amounts");
                var ordered = TrinityCraftingPlanSummaryProjection.orderMaterials(summary, restored);
                helper.assertValueEqual(ordered.getEntries().size(), summary.getEntries().size(), "Confirmation row count");
            }
        }
        Data_Energistics.LOGGER.info("Trinity TDS confirmation summary={} us, {} batches={} us, tree submission={} us, assembly and ordering={} us",
                (summarized - start) / 1000, batches.size(), (batched - summarized) / 1000, (submitted - batched) / 1000,
                (System.nanoTime() - assemblyStarted) / 1000);
        Data_Energistics.LOGGER.info("TDS projection round=0 total={}{}", (summarized - start) / 1000, timing.micros());
        for (int i = 1; i < WARMUP_ROUNDS + MEASURED_ROUNDS; i++) {
            var repeat = new TrinityStageBreakdown(true);
            long begin = System.nanoTime();
            var projected = TrinityCraftingPlanSummaryProjection.create(plan, available, repeat);
            Data_Energistics.LOGGER.info("TDS projection round={} total={}{}", i, (System.nanoTime() - begin) / 1000, repeat.micros());
            helper.assertValueEqual(projected.cycles().exactPlanAmounts(), cycles.exactPlanAmounts(), "Stable exact rows");
        }
        var treeOwner = new Object();
        session.transfer(owner, treeOwner);
        session.closeIfOwnedBy(owner);
        var pending = new CompletableFuture<CraftingPlanGraph>();
        var stale = new CraftingPlanTreeResult(plan, summary, cycles, 0L, null, Component.empty(), pending);
        var replaced = new CraftingPlanTreeSession(request, stale, 1L, owner, null);
        replaced.beginPlanning(owner, CompletableFuture.completedFuture(plan));
        helper.assertTrue(pending.isCancelled() && replaced.result() == null, "Replanning must discard the previous tree");
        replaced.closeIfOwnedBy(owner);
        helper.succeedWhen(() -> {
            var ready = session.result();
            helper.assertTrue(ready != null && ready.graph() != null, "Background plan tree must survive menu transfer");
            helper.assertTrue(ready.plan() == plan && ready.summary() == summary, "Projection must preserve the original confirmation");
            helper.assertValueEqual(ready.graph().header().target(), plan.finalOutput().what(), "Tree output");
            helper.assertValueEqual(ready.graph().cycles().size(), plan.cycleRepeatBlocks().size(), "Tree cycles");
            session.closeIfOwnedBy(treeOwner);
        });
    }

    private static void verifyPlan(GameTestHelper helper, GenericStack request, TrinityPlanningInventory stockedSeeds,
                                   TrinityAlgorithmResult<TrinityCraftingPlan> result) {
        if (!result.successful()) {
            helper.fail("TDS with stocked cycles must produce an executable plan, got " + result.diagnostic().code());
        }
        var plan = result.value();
        helper.assertValueEqual(plan.finalOutput(), request, "TDS plan must deliver the exact requested book");
        helper.assertTrue(!plan.cycleRepeatBlocks().isEmpty(), "TDS plan must execute at least one seeded cycle");
        plan.initialExpectedInputs().forEach((key, amount) -> helper.assertTrue(stockedSeeds.covers(key, amount),
                "TDS plan requires " + amount + " of " + key + " outside the starting inventory"));
    }

    private static void verifyShortage(GameTestHelper helper, TrinityAlgorithmResult<TrinityCraftingPlan> undersupplied) {
        if (undersupplied.successful()) {
            helper.fail("TDS with one unit per seed cannot start the required conversions");
        }
        helper.assertTrue(INFEASIBLE_RESULTS.contains(undersupplied.diagnostic().code()),
                "TDS with one unit per seed must report infeasibility, got " + undersupplied.diagnostic().code());
    }

    private static TrinityAlgorithmResult<TrinityCraftingPlan> planWithinBudget(
                                                                                GameTestHelper helper, TdsFixture fixture,
                                                                                TrinityPlanningInventory inventory,
                                                                                TrinityPlanningLimits limits, String scenario) {
        GenericStack request = fixture.request();
        long budgetNanos = TimeUnit.MILLISECONDS.toNanos(limits.planningBudgetMs());
        var publication = new TrinityCraftingGraph(fixture.graph().revision(), fixture.graph().patterns());
        long start = System.nanoTime();
        var timer = new TrinityPlanningStageTimer(TrinityPlanningProgressReporter.none());
        var result = TrinityGraphPlanner.create().plan(
                publication, request.what(), BigInteger.valueOf(request.amount()), CraftingQuantityMode.NET_NEW, inventory,
                limits, TrinityPlanningSession.create(() -> false, System::nanoTime, budgetNanos, timer).feasibilityControl());
        long end = System.nanoTime();
        long elapsedNanos = end - start;
        Data_Energistics.LOGGER.info("TDS direct {} totalUs={}{}", scenario, elapsedNanos / 1000, timer.finish(end));
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(elapsedNanos);
        if (result.successful()) {
            var plan = result.value();
            Data_Energistics.LOGGER.info(
                    "Trinity TDS replay with {} planned {} patterns and {} cycle blocks in {} ms ({})",
                    scenario, plan.patternFirings().size(), plan.cycleRepeatBlocks().size(), elapsedMs, plan.statistics().quality());
        } else {
            var diagnostic = result.diagnostic();
            Data_Energistics.LOGGER.info("Trinity TDS replay with {} returned {} in {} ms ({})",
                    scenario, diagnostic.code(), elapsedMs, diagnostic.message().getString());
        }
        helper.assertTrue(elapsedNanos <= budgetNanos,
                "TDS planning with " + scenario + " exceeded " + limits.planningBudgetMs() + " ms, took " + elapsedNanos + " ns");
        return result;
    }

    private static TrinityPlanningInventory initialInventory(TrinityCraftingGraph reachable, TrinityCraftingTopology topology) {
        ObjectOpenHashSet<AEKey> leaves = new ObjectOpenHashSet<>(reachable.keys());
        leaves.removeAll(topology.variantsByOutputKey().keySet());

        Object2ObjectLinkedOpenHashMap<AEKey, BigInteger> seeds = new Object2ObjectLinkedOpenHashMap<>();
        for (var component : topology.components()) {
            if (component.cyclic()) {
                var producers = topology.variantsByOutputComponent().get(component.index());
                boolean hasEntry = producers.stream().anyMatch(producer -> producer.inputs().keySet().stream()
                        .noneMatch(key -> topology.componentByKey().getInt(key) == component.index()));
                if (!hasEntry) {
                    component.keys().forEach(key -> seeds.put(key, BigInteger.ONE));
                }
            }
        }
        return new TrinityPlanningInventory(FastUtilCollections.immutableMap(seeds), FastUtilCollections.immutableSet(leaves));
    }

    private static TrinityPlanningInventory withCycleStock(
                                                           TrinityPlanningInventory singleSeeds,
                                                           Object2ObjectMap<AEKey, BigInteger> exportedStock,
                                                           Object2ObjectMap<AEKey, BigInteger> cycleStock) {
        var seeds = new Object2ObjectLinkedOpenHashMap<>(singleSeeds.finiteAmounts());
        seeds.replaceAll((key, amount) -> exportedStock.getOrDefault(key, amount));
        // The fixture sets finite stock for the executable replay, including a conversion that still needs to run.
        cycleStock.forEach((key, amount) -> {
            if (seeds.replace(key, amount) == null) {
                throw new IllegalArgumentException("TDS reserve must belong to a closed cycle: " + key);
            }
        });
        return new TrinityPlanningInventory(FastUtilCollections.immutableMap(seeds), singleSeeds.unlimitedKeys());
    }

    private static TdsFixture readFixture(HolderLookup.Provider registries) {
        try (var reader = new InputStreamReader(openResource(TDS_RESOURCE), StandardCharsets.UTF_8)) {
            Data_Energistics.LOGGER.info("Reading Trinity TDS fixture from {}", TDS_RESOURCE);
            JsonObject document = JsonParser.parseReader(reader).getAsJsonObject();
            Object2ObjectMap<LegacyItem, AEItemKey> keys = new Object2ObjectOpenHashMap<>();
            GenericStack request = readStack(GsonHelper.getAsJsonObject(document, "root"), keys);
            var exportedPatterns = GsonHelper.getAsJsonArray(document, "patterns");
            ObjectArrayList<TrinityCraftingGraphPattern> patterns = new ObjectArrayList<>(exportedPatterns.size());
            for (int index = 0; index < exportedPatterns.size(); index++) {
                JsonObject exportedPattern = exportedPatterns.get(index).getAsJsonObject();
                ObjectArrayList<Input> inputs = new ObjectArrayList<>();
                for (var row : GsonHelper.getAsJsonArray(exportedPattern, "inputs")) {
                    inputs.add(new Input(1L, ObjectList.of(new Alternative(readStack(row.getAsJsonObject(), keys), null))));
                }
                ObjectArrayList<GenericStack> outputs = new ObjectArrayList<>();
                for (var row : GsonHelper.getAsJsonArray(exportedPattern, "outputs")) {
                    outputs.add(readStack(row.getAsJsonObject(), keys));
                }

                CompoundTag definition = new CompoundTag();
                definition.putInt("pattern_index", index);
                definition.putBoolean("craftable", GsonHelper.getAsBoolean(exportedPattern, "craftable"));
                definition.putBoolean("can_substitute", GsonHelper.getAsBoolean(exportedPattern, "canSubstitute"));
                definition.putInt("priority", GsonHelper.getAsBigDecimal(exportedPattern, "priority").intValueExact());
                var publication = new TrinityPatternPublicationSignature(fixtureKey(definition), inputs, outputs, false);
                patterns.add(new TrinityCraftingGraphPattern(TrinityPatternIdentity.capture(publication, registries), publication));
            }
            Object2ObjectOpenHashMap<AEKey, BigInteger> stock = new Object2ObjectOpenHashMap<>();
            for (var stockEntry : GsonHelper.getAsJsonArray(document, "stock")) {
                var row = stockEntry.getAsJsonObject();
                var key = keys.get(readLegacyItem(row));
                BigInteger count = GsonHelper.getAsBigDecimal(row, "count").toBigIntegerExact();
                if (key != null && count.signum() > 0) {
                    stock.merge(key, count, BigInteger::add);
                }
            }
            return new TdsFixture(request, new TrinityCraftingGraph(1L, patterns), stock, readSeedOverrides(keys));
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read the Trinity plan fixture at " + TDS_RESOURCE, exception);
        }
    }

    private static Object2ObjectMap<AEKey, BigInteger> readSeedOverrides(Object2ObjectMap<LegacyItem, AEItemKey> keys) throws IOException {
        try (var reader = new InputStreamReader(openResource(SEED_STOCK_RESOURCE), StandardCharsets.UTF_8)) {
            Object2ObjectOpenHashMap<AEKey, BigInteger> amounts = new Object2ObjectOpenHashMap<>();
            for (var entry : JsonParser.parseReader(reader).getAsJsonArray()) {
                var row = entry.getAsJsonObject();
                var key = keys.get(readLegacyItem(row));
                BigInteger amount = GsonHelper.getAsBigDecimal(row, "count").toBigIntegerExact();
                if (key == null || amount.signum() <= 0 || amounts.putIfAbsent(key, amount) != null) {
                    throw new IllegalArgumentException("Invalid TDS startup reserve " + row);
                }
            }
            return amounts;
        }
    }

    private static InputStream openResource(String path) {
        var resource = TrinityTdsReplayGameTest.class.getResourceAsStream(path);
        if (resource == null) {
            throw new IllegalStateException("Missing Trinity GameTest fixture " + path);
        }
        return resource;
    }

    private static GenericStack readStack(JsonObject row, Object2ObjectMap<LegacyItem, AEItemKey> keys) {
        String id = GsonHelper.getAsString(row, "id");
        long amount = GsonHelper.getAsBigDecimal(row, "count").longValueExact();
        if (id.isBlank() || amount <= 0L) {
            throw new IllegalArgumentException("Fixture stacks require an item id and positive count: " + id + " x " + amount);
        }
        return new GenericStack(keys.computeIfAbsent(readLegacyItem(row), LegacyItem::toKey), amount);
    }

    private static LegacyItem readLegacyItem(JsonObject row) {
        return new LegacyItem(GsonHelper.getAsString(row, "id"), GsonHelper.getAsBigDecimal(row, "meta").intValueExact(),
                GsonHelper.getAsString(row, "nbt", null));
    }

    private static AEItemKey fixtureKey(CompoundTag identity) {
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(identity));
        return AEItemKey.of(stack);
    }

    private record TdsFixture(GenericStack request, TrinityCraftingGraph graph,
                              Object2ObjectMap<AEKey, BigInteger> stock, Object2ObjectMap<AEKey, BigInteger> seedOverrides) {}

    private record LegacyItem(String id, int metadata, @Nullable String nbt) {

        private AEItemKey toKey() {
            CompoundTag identity = new CompoundTag();
            identity.putString("legacy_id", this.id);
            identity.putInt("legacy_meta", this.metadata);
            if (this.nbt != null) {
                identity.putString("legacy_nbt", this.nbt);
            }
            return fixtureKey(identity);
        }
    }
}
