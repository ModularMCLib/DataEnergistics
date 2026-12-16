package com.fish_dan_.data_energistics.common.terminal.player.transfer;

import com.fish_dan_.data_energistics.common.terminal.player.connection.TerminalConnection;
import com.fish_dan_.data_energistics.common.terminal.player.persistence.TerminalPlayerState;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalIngredientSupply.SupplyStatus;

import appeng.api.networking.IGrid;
import appeng.api.stacks.GenericStack;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** A live menu's pending recipe; changing its inputs or recipe cancels the later refill. */
@NullMarked
public final class TerminalRecipeRefill {

    private final long frequency;
    private final ObjectList<TerminalIngredientSupply.Target> targets;
    private final ObjectList<ItemStack> expected = new ObjectArrayList<>();
    private final BooleanSupplier recipeCurrent;
    private final boolean networkOnly;
    private final @Nullable MachineOrders orders;

    public TerminalRecipeRefill(long frequency, ObjectList<TerminalIngredientSupply.Target> targets, BooleanSupplier recipeCurrent, boolean networkOnly) {
        this(frequency, targets, recipeCurrent, networkOnly, null);
    }

    public TerminalRecipeRefill(TerminalConnection connection, TerminalViewerTransfer.Machine machine,
                                ObjectList<GenericStack> missing) {
        this(connection.frequency(), new MachineOrders(connection, machine, missing));
    }

    private TerminalRecipeRefill(long frequency, MachineOrders orders) {
        this(frequency, orders.machine.targets(), () -> !orders.cancelled, false, orders);
    }

    private TerminalRecipeRefill(long frequency, ObjectList<TerminalIngredientSupply.Target> targets, BooleanSupplier recipeCurrent,
                                 boolean networkOnly, @Nullable MachineOrders orders) {
        this.frequency = frequency;
        this.targets = new ObjectImmutableList<>(targets);
        this.recipeCurrent = recipeCurrent;
        this.networkOnly = networkOnly;
        this.orders = orders;
        for (var target : targets) expected.add(target.slot().getItem().copy());
    }

    public boolean valid(@Nullable TerminalConnection connection) {
        if (!recipeCurrent.getAsBoolean() || orders != null && connection != null &&
                (frequency != connection.frequency() || orders.grid != connection.grid()))
            return false;
        return inputsUnchanged();
    }

    public boolean canSubmit(ServerPlayer player) {
        return orders == null || !orders.cancelled &&
                (orders.requested.isEmpty() || orders.machine.canSubmit(player, orders.connection) && inputsUnchanged());
    }

    private boolean inputsUnchanged() {
        for (int index = 0; index < targets.size(); index++)
            if (!ItemStack.matches(expected.get(index), targets.get(index).slot().getItem())) return false;
        return true;
    }

    public boolean matches(TerminalConnection connection, TerminalViewerTransfer.Machine machine) {
        return orders != null && orders.machine.sameTarget(machine) && valid(connection);
    }

    public boolean ready(TerminalConnection connection) {
        return orders != null ? orders.active.isEmpty() : frequency == connection.frequency();
    }

    public boolean awaitingSubmission() {
        return orders != null && !orders.requested.isEmpty();
    }

    public long handlerSequence() {
        return orders == null ? 0 : orders.machine.handlerSequence();
    }

    public boolean retries(SupplyStatus status) {
        return switch (status) {
            case MISSING_INPUTS, OFFLINE -> true;
            case CONTAINER_FULL, INVENTORY_FULL -> orders == null || !orders.machine.usesCapability();
            default -> false;
        };
    }

    /**
     * Records the job accepted by the CPU on the server thread. A smaller plan leaves its balance at the
     * front for explicit confirmation. Only a matching submission can request another confirmation.
     */
    public @Nullable GenericStack submitted(GenericStack output, UUID jobId) {
        if (orders == null || orders.requested.isEmpty()) return null;
        var current = orders.requested.getFirst();
        if (!current.what().equals(output.what()) || output.amount() <= 0) return null;
        if (!orders.active.add(jobId)) return null;
        orders.requested.removeFirst();
        if (output.amount() < current.amount())
            orders.requested.addFirst(new GenericStack(current.what(), current.amount() - output.amount()));
        return orders.requested.peekFirst();
    }

    public void finished(UUID jobId, boolean completed) {
        if (orders != null && orders.active.remove(jobId) && !completed) orders.cancelled = true;
    }

    public TerminalIngredientSupply.Result supply(ServerPlayer player, TerminalPlayerState state, TerminalConnection connection) {
        if (orders != null) return TerminalIngredientSupply.supplyMachine(player, state, connection, orders.machine);
        return networkOnly ? TerminalIngredientSupply.supplyFromNetwork(player, state, connection, targets) :
                TerminalIngredientSupply.supply(player, state, connection, targets);
    }

    private static final class MachineOrders {

        private final TerminalConnection connection;
        private final IGrid grid;
        private final TerminalViewerTransfer.Machine machine;
        private final ArrayDeque<GenericStack> requested;
        private final ObjectOpenHashSet<UUID> active = new ObjectOpenHashSet<>();
        private boolean cancelled;

        private MachineOrders(TerminalConnection connection, TerminalViewerTransfer.Machine machine, ObjectList<GenericStack> missing) {
            this.connection = connection;
            this.grid = connection.grid();
            this.machine = machine;
            this.requested = new ArrayDeque<>(missing);
        }
    }
}
