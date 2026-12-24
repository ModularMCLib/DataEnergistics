package com.fish_dan_.data_energistics.common.crafting.tree.layout;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.crafting.tree.layout.CraftingPlanCirrusLayout.Layout;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.*;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Process;
import com.fish_dan_.data_energistics.common.crafting.tree.view.CraftingPlanGraphView;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.CraftingQuantityMode;

import appeng.api.stacks.AEItemKey;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.math.BigInteger;
import java.util.HashSet;

@PrefixGameTestTemplate(false)
@GameTestHolder(Data_Energistics.MOD_ID)
public final class CraftingPlanPortLayoutGameTest {

    static final BigInteger ONE = BigInteger.ONE, ZERO = BigInteger.ZERO;
    static final double EPS = 1E-5;

    private CraftingPlanPortLayoutGameTest() {}

    @GameTest(template = "empty_5x5")
    public static void factoryNativeInlineCakeKeepsExactRemainders(GameTestHelper h) {
        var graph = graph(Items.CAKE, ObjectList.of(mat(0, Items.CAKE, 0), mat(1, Items.SUGAR, 0),
                mat(2, Items.WHEAT, 1), mat(3, Items.EGG, 1), mat(4, Items.MILK_BUCKET, 1),
                mat(5, Items.BUCKET, 0), mat(6, Items.SUGAR_CANE, 1), proc(7, 0, Items.SUGAR), proc(8, 1, Items.CAKE)),
                ObjectList.of(edge(0, 1, 7, Role.OUTPUT), edge(1, 7, 6, Role.INPUT),
                        edge(2, 0, 8, Role.OUTPUT), edge(3, 8, 1, Role.INPUT), edge(4, 8, 2, Role.INPUT),
                        edge(5, 8, 3, Role.INPUT), edge(6, 8, 4, Role.INPUT), edge(7, 5, 8, Role.REMAINDER)));
        var view = full(graph);
        var result = CraftingPlanCirrusLayout.compute(view);
        var l = CraftingPlanCirrusLayout.layout(view);
        nativeParity(h, result, l);
        h.assertTrue(l.nodes().stream().noneMatch(n -> n.id() == 1 || n.id() == 5 || n.id() == 0),
                "Native inline intermediate/terminal outputs were duplicated as cards");
        var returned = l.referencePorts().stream().filter(p -> p.processId() == 8 && p.materialId() == 5 && !p.input()).findFirst().orElseThrow();
        h.assertTrue(returned.originalEdgeIds().contains(7) && returned.routeIds().isEmpty(),
                "Inline remainder lost the exact original return record");
        h.assertTrue(l.referencePorts().stream().filter(p -> p.processId() == 8 && p.input()).count() == 4,
                "Native recipe inputs do not represent real materials");
        facts(h, view, l);
        h.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void factorySharedFeedUsesOriginalNativeNet(GameTestHelper h) {
        var graph = graph(Items.BEACON, ObjectList.of(mat(0, Items.BEACON, 0), mat(1, Items.REDSTONE, 1),
                mat(2, Items.IRON_INGOT, 0), mat(3, Items.GOLD_INGOT, 0), proc(4, 0, Items.IRON_INGOT),
                proc(5, 1, Items.GOLD_INGOT), proc(6, 2, Items.BEACON)),
                ObjectList.of(edge(0, 2, 4, Role.OUTPUT), edge(1, 4, 1, Role.INPUT), edge(2, 3, 5, Role.OUTPUT),
                        edge(3, 5, 1, Role.INPUT), edge(4, 0, 6, Role.OUTPUT), edge(5, 6, 2, Role.INPUT), edge(6, 6, 3, Role.INPUT)));
        var view = full(graph);
        var result = CraftingPlanCirrusLayout.compute(view);
        Layout l = result.layout();
        h.assertTrue(l.nodes().stream().filter(n -> n.id() == 1).count() == 1, "Shared supply card duplicated");
        int a = -1, b = -1;
        for (int i = 0; i < l.edges().size(); i++) {
            if (l.edges().get(i).originalEdgeIds().contains(1)) a = i;
            if (l.edges().get(i).originalEdgeIds().contains(3)) b = i;
        }
        h.assertTrue(a >= 0 && b >= 0 && l.edges().get(a).fromPortId().equals(l.edges().get(b).fromPortId()),
                "Shared material lost native output-port identity");
        nativeParity(h, result, CraftingPlanCirrusLayout.layout(view));
        facts(h, view, l);
        h.succeed();
    }

    @GameTest(template = "empty_5x5")
    public static void factoryNativeCycleRetainsRealSeedAndFeedback(GameTestHelper h) {
        var graph = graph(Items.BEACON, ObjectList.of(mat(0, Items.BEACON, 0), mat(1, Items.BUCKET, 1),
                mat(2, Items.GOLD_INGOT, 0), proc(3, 0, Items.GOLD_INGOT), proc(4, 1, Items.BEACON)),
                ObjectList.of(edge(0, 0, 4, Role.OUTPUT), edge(1, 4, 2, Role.INPUT), edge(2, 2, 3, Role.OUTPUT),
                        edge(3, 3, 1, Role.INPUT), edge(4, 1, 4, Role.REMAINDER)));
        var view = full(graph);
        var result = CraftingPlanCirrusLayout.compute(view);
        var l = result.layout();
        h.assertTrue(l.nodes().stream().anyMatch(n -> n.id() == 1), "Borrowed seed was falsely inlined as an allocated production flow");
        h.assertTrue(!l.referenceCycles().isEmpty(), "Actual cyclic membership disappeared");
        h.assertTrue(l.edges().stream().anyMatch(CraftingPlanCirrusLayout.ReferenceRoute::loopBack),
                "Native feedback-arc selection did not survive publication");
        nativeParity(h, result, CraftingPlanCirrusLayout.layout(view));
        facts(h, view, l);
        h.succeed();
    }

    /**
     * The adapter may translate the origin but may never reorder, scale or reroute
     * the native layout result. Compact/normal use exactly the same native coordinates.
     */
    static void nativeParity(GameTestHelper h, CraftingPlanCirrusLayout.Result result, Layout actual) {
        var expected = result.nativeLayout();
        double dx = -expected.contentMinX(), dy = -expected.contentMinY();
        h.assertTrue(actual.nodes().size() == expected.nodes().size() && actual.edges().size() == expected.edges().size(),
                "Native geometry was filtered or rebuilt");
        for (int i = 0; i < expected.nodes().size(); i++) {
            var n = expected.nodes().get(i);
            var a = actual.nodes().get(i);
            h.assertTrue(a.id() == result.projection().nodes().get(n.nodeId()) && Math.abs(a.x() - (n.x() + dx)) < EPS && Math.abs(a.y() - (n.y() + dy)) < EPS && a.width() == n.width() && a.height() == n.height(),
                    "Native card placement changed");
        }
        for (int i = 0; i < expected.edges().size(); i++) {
            var edge = expected.edges().get(i);
            var route = actual.edges().get(i);
            h.assertTrue(edge.points().size() == route.points().size() && edge.fromPortId().equals(route.fromPortId()) && route.loopBack() == edge.loopBack() && route.color() == expected.coloring().colorForEdge(edge.edgeId(), 0xff435771), "Native route topology changed");
            for (int j = 0; j < edge.points().size(); j++) {
                var a = edge.points().get(j);
                var b = route.points().get(j);
                h.assertTrue(Math.abs(b.x() - (a.x() + dx)) < EPS && Math.abs(b.y() - (a.y() + dy)) < EPS, "Native route changed");
            }
        }
    }

    static void facts(GameTestHelper h, CraftingPlanGraphView.ViewGraph view, Layout l) {
        HashSet<Integer> visible = new HashSet<>(), represented = new HashSet<>();
        for (var e : view.edges()) for (int id : e.originalEdgeIds()) visible.add(id);
        for (var p : l.referencePorts()) for (int id : p.originalEdgeIds()) represented.add(id);
        for (var e : l.edges()) for (int id : e.originalEdgeIds()) represented.add(id);
        h.assertTrue(visible.equals(represented), "A real visible original edge was lost or invented in native projection");
    }

    static CraftingPlanGraphView.ViewGraph full(CraftingPlanGraph g) {
        return new CraftingPlanGraphView(g, false).visible(CraftingPlanGraphView.Expansion.empty(), false);
    }

    static Material mat(int id, Item item, int stock) {
        return new Material(id, AEItemKey.of(item), ONE, BigInteger.valueOf(stock), ONE, ZERO, ZERO, 0);
    }

    static Process proc(int id, int stage, Item item) {
        return new Process(id, stage, "cirrus/" + id, 0, AEItemKey.of(item), ONE, false, IntList.of());
    }

    static Edge edge(int id, int a, int b, Role role) {
        return new Edge(id, a, b, role, ONE);
    }

    static CraftingPlanGraph graph(Item target, ObjectList<Node> nodes, ObjectList<Edge> edges) {
        return new CraftingPlanGraph(new Header(AEItemKey.of(target), ONE, ZERO, Kind.EXACT,
                CraftingQuantityMode.NET_NEW, 0, Component.empty()), 0, nodes, edges, ObjectList.of());
    }
}
