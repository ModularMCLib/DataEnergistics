package com.fish_dan_.data_energistics.integration.ae.ae2.patternprovider.packaged;

import com.fish_dan_.data_energistics.api.crafting.dispatch.CountedCraftingAdmission;
import com.fish_dan_.data_energistics.api.crafting.dispatch.CountedCraftingProviderAdapter;
import com.fish_dan_.data_energistics.api.crafting.dispatch.CountedCraftingTarget;
import com.fish_dan_.data_energistics.api.crafting.reusable.dispatch.ReusableCraftingProviderAdapter;
import com.fish_dan_.data_energistics.api.registry.adaptive.AdaptivePatternProviderDispatch;
import com.fish_dan_.data_energistics.api.registry.adaptive.AdaptivePatternProviderDispatchContext;
import com.fish_dan_.data_energistics.api.registry.adaptive.AdaptivePatternProviderDispatchTarget;
import com.fish_dan_.data_energistics.api.registry.connector.ConnectorLink;
import com.fish_dan_.data_energistics.api.registry.provider.runtime.PatternProviderMatchingMetadata;
import com.fish_dan_.data_energistics.common.crafting.packaged.execution.PackagedDispatchState;
import com.fish_dan_.data_energistics.common.crafting.packaged.recipe.PackagedProviderMatchingMetadataResolver;
import com.fish_dan_.data_energistics.common.entrypoint.DataEnergisticsEntrypointLoader;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

/** Same-dimension remote automation selected by installing the digital packaged provider in an adaptive host. */
public final class PackagedAdaptiveRoute implements AdaptivePatternProviderDispatch {

    @Override
    public PatternProviderMatchingMetadata matchingMetadata(AdaptivePatternProviderDispatchTarget target,
                                                            @Nullable ResourceLocation recipeCategoryId) {
        if (!(target.level() instanceof ServerLevel level)) {
            return PatternProviderMatchingMetadata.empty();
        }
        var remote = target.connectorBindingsFast();
        if (!remote.isEmpty() && remote.stream().noneMatch(link -> link.mode().supportsInput())) {
            return PatternProviderMatchingMetadata.empty();
        }
        return PackagedProviderMatchingMetadataResolver.resolve(
                level,
                DataEnergisticsEntrypointLoader.snapshot().packagedCrafting(),
                target.providerPos(),
                target.targetSidesFast(),
                remote,
                recipeCategoryId);
    }

    @Override
    public @Nullable CountedCraftingProviderAdapter countedAdapter(AdaptivePatternProviderDispatchTarget target) {
        if (!(target.level() instanceof ServerLevel level)) return null;
        return new CountedCraftingProviderAdapter() {

            @Override
            public @Nullable CountedCraftingAdmission prepareBatch(
                                                                   IPatternDetails pattern, KeyCounter[] prototype,
                                                                   long requested) {
                var adjacent = new ObjectArrayList<ConnectorLink>();
                for (var side : target.targetSidesFast()) {
                    adjacent.add(new ConnectorLink(target.providerPos().relative(side), side.getOpposite()));
                }
                var catalog = DataEnergisticsEntrypointLoader.snapshot().packagedCrafting();
                var state = state(target);
                return state.prepareBatch(level, catalog, pattern, prototype, requested, target.connectorBindingsFast(), adjacent,
                        target.getConnectorPolicy(),
                        () -> target.isSelected() && target.isActive() && !target.isBusy() && !target.isCraftingLocked() && target.hasPattern(pattern),
                        () -> {
                            target.patternSuccess(pattern);
                            target.saveChanges();
                            target.alertDevice();
                        });
            }

            @Override
            public @Nullable CountedCraftingAdmission prepareBatchForTarget(
                                                                            IPatternDetails pattern,
                                                                            KeyCounter[] prototype,
                                                                            long requested,
                                                                            CountedCraftingTarget route) {
                return route.providerScoped() ? prepareBatch(pattern, prototype, requested) : null;
            }
        };
    }

    @Override
    public @Nullable ReusableCraftingProviderAdapter reusableAdapter(AdaptivePatternProviderDispatchTarget target) {
        if (!(target.level() instanceof ServerLevel level)) return null;
        var links = new ObjectArrayList<>(target.connectorBindingsFast());
        for (var side : target.targetSidesFast()) links.add(new ConnectorLink(target.providerPos().relative(side), side.getOpposite()));
        return state(target).getReusable().adapter(level, links,
                pattern -> target.isSelected() && target.isActive() && target.hasPattern(pattern),
                () -> !target.isBusy() && !target.isCraftingLocked(),
                () -> {
                    target.saveChanges();
                    target.alertDevice();
                }, target::patternSuccess);
    }

    public static PackagedDispatchState state(AdaptivePatternProviderDispatchTarget target) {
        return target.routeState(State.class, State::new).dispatch;
    }

    @Override
    public boolean validatesMachineCapacity() {
        return true;
    }

    @Override
    public boolean usesSpecialBatchRoute(IPatternDetails patternDetails) {
        return true;
    }

    @Override
    public boolean handles(AdaptivePatternProviderDispatchContext context) {
        return true;
    }

    @Override
    public boolean acceptsConnectorMachine(ServerLevel level, BlockPos position) {
        if (!level.isLoaded(position)) return false;
        for (var adapter : DataEnergisticsEntrypointLoader.snapshot().packagedCrafting().adapters()) {
            if (adapter.recognizes(level, position)) return true;
        }
        return false;
    }

    @Override
    public boolean dispatch(AdaptivePatternProviderDispatchContext context) {
        var target = context.target();
        if (!(target.level() instanceof ServerLevel level) || !target.isActive() || target.isBusy() ||
                target.isCraftingLocked() || !target.hasPattern(context.patternDetails()))
            return false;
        var adjacent = new ObjectArrayList<ConnectorLink>();
        for (var side : target.targetSidesFast()) {
            adjacent.add(new ConnectorLink(target.providerPos().relative(side), side.getOpposite()));
        }
        var catalog = DataEnergisticsEntrypointLoader.snapshot().packagedCrafting();
        var dispatch = state(target);
        for (var adapter : catalog.adapters()) dispatch.policy(adapter.id(), target.getConnectorPolicy());
        boolean accepted = dispatch.dispatch(level, catalog,
                context.patternDetails(), context.inputHolder(), target.connectorBindingsFast(), adjacent);
        if (accepted) {
            target.saveChanges();
            target.alertDevice();
            target.patternSuccess(context.patternDetails());
        }
        return accepted;
    }

    @Override
    public boolean hasWork(AdaptivePatternProviderDispatchTarget target) {
        return state(target).hasWork();
    }

    @Override
    public boolean tick(AdaptivePatternProviderDispatchTarget target, int ticksSinceLastCall) {
        if (!(target.level() instanceof ServerLevel level) || !target.isActive()) return false;
        boolean worked = state(target).tick(level, DataEnergisticsEntrypointLoader.snapshot().packagedCrafting(),
                target.returnInventory(), target.actionSource());
        if (worked) target.saveChanges();
        return worked;
    }

    @Override
    public void writeState(AdaptivePatternProviderDispatchTarget target, CompoundTag tag, HolderLookup.Provider registries) {
        state(target).save(tag, registries);
    }

    @Override
    public void readState(AdaptivePatternProviderDispatchTarget target, CompoundTag tag, HolderLookup.Provider registries) {
        target.routeState(State.class, State::new).dispatch = PackagedDispatchState.load(tag, registries);
    }

    @Override
    public void addDropsFast(AdaptivePatternProviderDispatchTarget target, ObjectList<ItemStack> drops) {
        if (!(target.level() instanceof ServerLevel level)) return;
        var receipt = state(target).prepareRecoveryDrop(level, target.providerPos(), "adaptive", target.returnInventory());
        if (!receipt.isEmpty()) {
            drops.add(receipt);
            target.saveChanges();
        }
    }

    @Override
    public void clearState(AdaptivePatternProviderDispatchTarget target) {
        state(target).ensureCanClear();
        target.clearRouteState();
    }

    @Override
    public boolean restoreRecoveryItem(AdaptivePatternProviderDispatchTarget target, ItemStack receipt) {
        if (!(target.level() instanceof ServerLevel level) || !target.isSelected() ||
                !state(target).restoreRecovery(level, target.providerPos(), "adaptive", receipt, target.returnInventory()))
            return false;
        target.saveChanges();
        target.alertDevice();
        return true;
    }

    private static final class State {

        private PackagedDispatchState dispatch = new PackagedDispatchState();
    }
}
