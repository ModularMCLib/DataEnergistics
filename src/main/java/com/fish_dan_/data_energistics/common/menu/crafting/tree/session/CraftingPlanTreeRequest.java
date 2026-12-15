package com.fish_dan_.data_energistics.common.menu.crafting.tree.session;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.CraftingQuantityMode;

import appeng.api.stacks.AEKey;
import appeng.api.storage.ISubMenuHost;
import appeng.helpers.ICraftingGridMenu.AutoCraftEntry;
import appeng.menu.locator.MenuHostLocator;

import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import org.jspecify.annotations.Nullable;

import java.math.BigInteger;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Server-owned request context; the host and queue are never serialized into the display graph. */
public record CraftingPlanTreeRequest(UUID playerId, AEKey target, BigInteger amount,
                                      boolean exactTrinityPlanning, CraftingQuantityMode quantityMode,
                                      MenuHostLocator locator,
                                      ISubMenuHost host, @Nullable List<AutoCraftEntry> queue,
                                      @Nullable IntList requestedSlots) {

    public CraftingPlanTreeRequest {
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("A plan-tree request requires a positive amount");
        }
        if (queue != null) {
            queue = new ObjectImmutableList<>(queue);
            queue.forEach(Objects::requireNonNull);
        }
        requestedSlots = requestedSlots == null ? null : IntList.of(requestedSlots.toIntArray());
    }
}
