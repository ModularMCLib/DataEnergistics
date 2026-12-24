package com.fish_dan_.data_energistics.client.crafting.tree.render;

import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Edge;
import com.fish_dan_.data_energistics.common.crafting.tree.model.CraftingPlanGraph.Material;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

/** Preserve the server's formatted amount. Two abbreviated display quantities cannot be added exactly. */
public final class CraftingPlanReturnAmounts {

    private CraftingPlanReturnAmounts() {}

    public static Int2ObjectMap<Summary> collect(Iterable<Edge> originalEdges) {
        var returns = new Int2ObjectOpenHashMap<Summary>();
        var ordinary = new IntOpenHashSet();
        for (Edge edge : originalEdges) {
            switch (edge.role()) {
                case INPUT -> ordinary.add(edge.target());
                case OUTPUT -> ordinary.add(edge.source());
                case REMAINDER -> {
                    int id = edge.source();
                    var old = returns.get(id);
                    returns.put(id, old == null ? new Summary(edge.amount().text(), 1, true) : new Summary(old.firstText(), old.records() + 1, true));
                }
                case DIAGNOSTIC -> { /* Not a material transfer. */ }
            }
        }
        for (int id : ordinary) {
            Summary entry = returns.get(id);
            if (entry != null) returns.put(id, new Summary(entry.firstText(), entry.records(), false));
        }
        return Int2ObjectMaps.unmodifiable(returns);
    }

    public record Summary(String firstText, int records, boolean dedicated) {

        public boolean replacesDemand(Material m) {
            return this.dedicated && m.required().signum() == 0 && m.stored().signum() == 0 && m.missing().signum() == 0 && m.unresolved().signum() == 0;
        }

        public Component label() {
            return this.records == 1 ? Component.translatable("gui.data_energistics.plan_tree.card_returned", this.firstText) : Component.translatable("gui.data_energistics.plan_tree.card_return_records", this.records);
        }
    }
}
