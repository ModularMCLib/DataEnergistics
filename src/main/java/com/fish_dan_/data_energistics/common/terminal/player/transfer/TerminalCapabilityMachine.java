package com.fish_dan_.data_energistics.common.terminal.player.transfer;

import com.fish_dan_.data_energistics.common.terminal.player.storage.TerminalNetworkStorage;

import appeng.api.AECapabilities;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.parts.automation.StackWorldBehaviors;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.LongConsumer;

/** Orders retain the machine and its input contents. Only a single delivery attempt owns the selected faces. */
@NullMarked
final class TerminalCapabilityMachine {

    private final BlockEntity machine;
    private final List<GenericStack> inputs;
    private final Object2ObjectOpenHashMap<AEKey, KeyCounter> expected = new Object2ObjectOpenHashMap<>();

    TerminalCapabilityMachine(BlockEntity machine, List<GenericStack> inputs) {
        this.machine = machine;
        var demand = new Object2LongLinkedOpenHashMap<AEKey>();
        for (var input : inputs) demand.mergeLong(input.what(), input.amount(), Math::addExact);
        var batch = new ObjectArrayList<GenericStack>(demand.size());
        for (var entry : demand.object2LongEntrySet()) batch.add(new GenericStack(entry.getKey(), entry.getLongValue()));
        this.inputs = List.copyOf(batch);
    }

    List<GenericStack> inputs() {
        return inputs;
    }

    boolean canAccess(ServerPlayer player) {
        var pos = machine.getBlockPos();
        return player.canInteractWithBlock(pos, 0) && player.serverLevel().mayInteract(player, pos);
    }

    /** An empty result rejects the whole batch before any material is taken. */
    ObjectList<Route> resolve(ServerLevel level, IActionSource source) {
        var routes = new ObjectArrayList<Route>(inputs.size());
        for (var input : inputs) {
            var route = findRoute(level, source, input);
            if (route == null) return ObjectList.of();
            routes.add(route);
        }
        return routes;
    }

    private @Nullable Route findRoute(ServerLevel level, IActionSource source, GenericStack input) {
        var before = expected.get(input.what());
        for (Direction face : Direction.values()) {
            var storage = storage(level, face, input.what());
            if (storage == null || !fits(storage, source, input)) continue;
            var contents = storage.getAvailableStacks();
            if (before == null) expected.put(input.what(), contents);
            else if (!unchanged(contents, before)) continue;
            return new Route(input, face, contents);
        }
        return null;
    }

    boolean inputsUnchanged(ServerLevel level, ObjectList<Route> routes) {
        for (var route : routes) {
            var storage = storage(level, route.face(), route.input().what());
            if (storage == null || !unchanged(storage.getAvailableStacks(), route.contents())) return false;
        }
        return true;
    }

    private static boolean unchanged(KeyCounter current, KeyCounter expected) {
        if (current.size() != expected.size()) return false;
        for (var entry : expected) {
            if (current.get(entry.getKey()) != entry.getLongValue()) return false;
        }
        return true;
    }

    long insert(ServerLevel level, IActionSource source, Route route, LongConsumer delivered) {
        var input = route.input();
        var storage = storage(level, route.face(), input.what());
        // Earlier resources can consume capacity through aliased faces.
        if (storage == null || !fits(storage, source, input)) return 0;
        long before = storage.getAvailableStacks().get(input.what());
        long inserted;
        try {
            inserted = storage.insert(input.what(), input.amount(), Actionable.MODULATE, source);
            TerminalNetworkStorage.checkAmount(inserted, input.amount());
        } catch (RuntimeException failure) {
            // Some handlers can throw after mutating. Account for any insertion still visible to the wrapper.
            try {
                long observed = storage.getAvailableStacks().get(input.what()) - before;
                if (observed > 0 && observed <= input.amount()) delivered.accept(observed);
            } catch (RuntimeException accountingFailure) {
                failure.addSuppressed(accountingFailure);
            }
            throw failure;
        }
        delivered.accept(inserted);
        return inserted;
    }

    private static boolean fits(MEStorage storage, IActionSource source, GenericStack input) {
        long simulated = storage.insert(input.what(), input.amount(), Actionable.SIMULATE, source);
        TerminalNetworkStorage.checkAmount(simulated, input.amount());
        return simulated == input.amount();
    }

    private @Nullable MEStorage storage(ServerLevel level, Direction face, AEKey key) {
        var pos = machine.getBlockPos();
        var storage = level.getCapability(AECapabilities.ME_STORAGE, pos, machine.getBlockState(), machine, face);
        if (storage != null) return storage;
        // Use the same sided registry as AE2's Pattern Provider, including strategies registered by addons.
        var strategy = StackWorldBehaviors.createExternalStorageStrategies(level, pos, face).get(key.getType());
        return strategy == null ? null : strategy.createWrapper(false, () -> {});
    }

    record Route(GenericStack input, Direction face, KeyCounter contents) {}
}
