package com.fish_dan_.data_energistics.common.terminal.player.transfer;

import com.fish_dan_.data_energistics.common.terminal.player.storage.TerminalNetworkStorage;

import appeng.api.AECapabilities;
import appeng.api.behaviors.StackExportStrategy;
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
            var target = target(level, face, input.what());
            if (target == null || !target.fits(input, source)) continue;
            var contents = target.storage().getAvailableStacks();
            if (before == null) expected.put(input.what(), contents);
            else if (!unchanged(contents, before)) continue;
            return new Route(input, face, contents);
        }
        return null;
    }

    boolean inputsUnchanged(ServerLevel level, ObjectList<Route> routes) {
        for (var route : routes) {
            var target = target(level, route.face(), route.input().what());
            if (target == null || !unchanged(target.storage().getAvailableStacks(), route.contents())) return false;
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
        var target = target(level, route.face(), input.what());
        // Earlier resources can consume capacity through aliased faces.
        if (target == null || !target.fits(input, source)) return 0;
        long before = target.storage().getAvailableStacks().get(input.what());
        long inserted;
        try {
            inserted = target.push(input, Actionable.MODULATE, source);
        } catch (RuntimeException failure) {
            // Some handlers can throw after mutating. Account for any insertion still visible to the wrapper.
            try {
                long observed = target.storage().getAvailableStacks().get(input.what()) - before;
                if (observed > 0 && observed <= input.amount()) delivered.accept(observed);
            } catch (RuntimeException accountingFailure) {
                failure.addSuppressed(accountingFailure);
            }
            throw failure;
        }
        delivered.accept(inserted);
        return inserted;
    }

    private @Nullable Target target(ServerLevel level, Direction face, AEKey key) {
        var pos = machine.getBlockPos();
        var storage = level.getCapability(AECapabilities.ME_STORAGE, pos, machine.getBlockState(), machine, face);
        if (storage != null) return new Target(storage, null);
        // Keep the sided storage view for inventory changes and recovery if an external handler throws.
        var strategy = StackWorldBehaviors.createExternalStorageStrategies(level, pos, face).get(key.getType());
        if (strategy == null) return null;
        var view = strategy.createWrapper(false, () -> {});
        if (view == null) return null;
        var export = StackWorldBehaviors.withExportStrategy().contains(key.getType()) ?
                StackWorldBehaviors.createExportFacade(level, pos, face) : null;
        return new Target(view, export);
    }

    private record Target(MEStorage storage, @Nullable StackExportStrategy export) {

        boolean fits(GenericStack input, IActionSource source) {
            return push(input, Actionable.SIMULATE, source) == input.amount();
        }

        long push(GenericStack input, Actionable mode, IActionSource source) {
            // The terminal has already reserved these resources. transfer() would extract them a second time.
            long accepted = export == null ? storage.insert(input.what(), input.amount(), mode, source) :
                    export.push(input.what(), input.amount(), mode);
            TerminalNetworkStorage.checkAmount(accepted, input.amount());
            return accepted;
        }
    }

    record Route(GenericStack input, Direction face, KeyCounter contents) {}
}
