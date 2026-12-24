package com.fish_dan_.data_energistics.common.crafting.tree.layout;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.*;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.Objects;

import static com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanPortLayoutGameTest.*;

@PrefixGameTestTemplate(false)
@GameTestHolder(Data_Energistics.MOD_ID)
public final class CraftingPlanOverviewLayoutGameTest {

    private CraftingPlanOverviewLayoutGameTest() {}

    @GameTest(template = "empty_5x5")
    public static void overviewAndLocalUseNativeLayoutWithoutSparseProjection(GameTestHelper h) {
        var graph = graph(Items.BEACON, ObjectList.of(mat(0, Items.BEACON, 0), mat(1, Items.IRON_INGOT, 0),
                mat(2, Items.GOLD_INGOT, 0), mat(3, Items.COAL, 1), mat(4, Items.REDSTONE, 1),
                proc(10, 0, Items.GOLD_INGOT), proc(11, 1, Items.IRON_INGOT), proc(12, 2, Items.BEACON)),
                ObjectList.of(edge(0, 2, 10, Role.OUTPUT), edge(1, 10, 3, Role.INPUT), edge(2, 1, 11, Role.OUTPUT),
                        edge(3, 11, 2, Role.INPUT), edge(4, 11, 4, Role.INPUT), edge(5, 0, 12, Role.OUTPUT), edge(6, 12, 1, Role.INPUT),
                        edge(7, 12, 4, Role.INPUT)));
        var view = full(graph);
        var overview = CraftingPlanOverviewLayout.layout(view);
        nativeParity(h, CraftingPlanCirrusLayout.compute(view), overview.layout());
        facts(h, view, overview.layout());
        h.assertTrue(overview.processOrder().size() == 3, "Complete relation matrix lost a stage");
        var localView = CraftingPlanOverviewLayout.focusView(view, 11);
        var l = CraftingPlanOverviewLayout.focus(view, 11);
        nativeParity(h, CraftingPlanCirrusLayout.compute(localView), l);
        facts(h, localView, l);
        h.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void overviewDoesNotAllocateAmbiguousMaterialPool(GameTestHelper h) {
        var graph = graph(Items.BEACON, ObjectList.of(mat(0, Items.BEACON, 0), mat(1, Items.IRON_INGOT, 0),
                mat(2, Items.GOLD_INGOT, 1), mat(3, Items.REDSTONE, 1), proc(10, 0, Items.IRON_INGOT),
                proc(11, 1, Items.IRON_INGOT), proc(12, 2, Items.GOLD_INGOT), proc(13, 3, Items.BEACON)),
                ObjectList.of(edge(2, 1, 10, Role.OUTPUT), edge(4, 10, 3, Role.INPUT), edge(9, 1, 11, Role.OUTPUT),
                        edge(13, 11, 3, Role.INPUT), edge(15, 2, 12, Role.OUTPUT), edge(19, 12, 3, Role.INPUT),
                        edge(24, 0, 13, Role.OUTPUT), edge(31, 13, 1, Role.INPUT), edge(37, 13, 2, Role.INPUT)));
        var view = full(graph);
        var overview = CraftingPlanOverviewLayout.layout(view);
        h.assertTrue(overview.layout().nodes().stream().anyMatch(n -> n.id() == 1) && overview.layout().nodes().stream().anyMatch(n -> n.id() == 2), "Ambiguous/mixed-stock material was inlined");
        h.assertFalse(overview.layout().edges().stream().anyMatch(route -> route.source() == 13 && route.target() >= 10), "Ambiguous producer-to-consumer allocation fabricated");
        h.assertTrue(overview.focusByMaterial().get(1).equals(IntList.of(10, 11, 13)), "Full matrix/focus lost legitimate users");
        var lv = CraftingPlanOverviewLayout.focusView(view, 1);
        var local = CraftingPlanOverviewLayout.focus(view, 1);
        h.assertTrue(local.nodes().stream().anyMatch(n -> n.id() == 1), "Neutral material relay disappeared");
        facts(h, lv, local);
        // Selecting just one producer deliberately hides the other producer.
        // This must not turn a shared supply pool into an exclusive allocation.
        var producerView = CraftingPlanOverviewLayout.focusView(view, 10);
        h.assertFalse(producerView.nodes().stream().anyMatch(n -> n.id() == 11), "Fixture failed to hide the second producer");
        var producerFocus = CraftingPlanCirrusLayout.compute(producerView);
        h.assertTrue(producerFocus.layout().nodes().stream().anyMatch(n -> n.id() == 1),
                "Locally hidden producer made the shared material exclusive");
        h.assertFalse(producerFocus.projection().relations().keySet().stream()
                .anyMatch(k -> Objects.equals(producerFocus.projection().nodes().get(k.from()), 10) && Objects.equals(producerFocus.projection().nodes().get(k.to()), 13)),
                "Local focus falsely allocated all shared input to one visible producer");
        facts(h, producerView, producerFocus.layout());
        nativeParity(h, producerFocus, CraftingPlanOverviewLayout.focus(view, 10));
        nativeParity(h, CraftingPlanCirrusLayout.compute(view), overview.layout());
        h.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void overviewHonorsCollapsedFrontierAndCompleteRelationOrder(GameTestHelper h) {
        var graph = graph(Items.BEACON, ObjectList.of(mat(0, Items.BEACON, 0), mat(1, Items.IRON_INGOT, 0),
                mat(2, Items.GOLD_INGOT, 1), proc(10, 0, Items.IRON_INGOT), proc(11, 1, Items.BEACON)),
                ObjectList.of(edge(0, 1, 10, Role.OUTPUT), edge(1, 10, 2, Role.INPUT), edge(2, 0, 11, Role.OUTPUT),
                        edge(3, 11, 1, Role.INPUT)));
        var view = full(graph);
        var overview = CraftingPlanOverviewLayout.layout(view);
        h.assertTrue(overview.processOrder().containsAll(IntList.of(10, 11)), "Matrix order incomplete");
        facts(h, view, overview.layout());
        nativeParity(h, CraftingPlanCirrusLayout.compute(view), overview.layout());
        var localView = CraftingPlanOverviewLayout.focusView(view, 10);
        var local = CraftingPlanOverviewLayout.focus(view, 10);
        facts(h, localView, local);
        h.succeed();
    }
}
