package com.fish_dan_.data_energistics.common.crafting.trinity.planning.cache;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.mip.template.TrinityMipCoefficientTemplate;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.proof.TrinityCycleProofs;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.proof.TrinityCycleUnitProof;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology.TrinityStronglyConnectedComponent;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/** Shares only structural values across requests. Current stock, selected order and quantities stay on the worker. */
final class TrinityCycleProofCache implements TrinityCycleProofs {

    private final TrinityComputationCache cache;
    private final long gridScope;
    private final Int2BooleanOpenHashMap eligible = new Int2BooleanOpenHashMap(1);
    private final Int2ObjectOpenHashMap<TrinityMipCoefficientTemplate> templates = new Int2ObjectOpenHashMap<>(1);
    int unitHits;
    int unitBuilds;
    int templateHits;
    int templateBuilds;
    long unitNanos;
    long templateNanos;

    TrinityCycleProofCache(TrinityComputationCache cache, long gridScope) {
        this.cache = cache;
        this.gridScope = gridScope;
    }

    @Override
    public @Nullable TrinityCycleUnitProof unit(TrinityStronglyConnectedComponent component, AEKey reservoir) {
        if (!this.eligible.computeIfAbsent(component.index(), ignored -> TrinityCycleUnitProof.hasUniqueProducers(component))) {
            return null;
        }
        var key = new UnitKey(component.keys(), component.cycleVariants(), reservoir);
        Optional<Optional<TrinityCycleUnitProof>> cached = this.cache.getIfPresent(this.gridScope,
                TrinityComputationNamespace.CYCLE_UNIT_PROOF, TrinityComputationCache.SEMANTIC_REVISION, key);
        if (cached.isPresent()) {
            this.unitHits++;
            return cached.orElseThrow().orElse(null);
        }
        // Absence is also a structural result. Never cache a failed inventory-dependent attempt here.
        long started = System.nanoTime();
        var result = TrinityCycleUnitProof.derive(component, reservoir);
        this.unitNanos += System.nanoTime() - started;
        this.unitBuilds++;
        this.cache.publishIfAbsent(this.gridScope, TrinityComputationNamespace.CYCLE_UNIT_PROOF,
                TrinityComputationCache.SEMANTIC_REVISION, key, result);
        return result.orElse(null);
    }

    @Override
    public TrinityMipCoefficientTemplate template(TrinityStronglyConnectedComponent component) {
        var existing = this.templates.get(component.index());
        if (existing != null) return existing;
        var key = new TemplateKey(component.keys(), component.cycleVariants());
        Optional<TrinityMipCoefficientTemplate> cached = this.cache.getIfPresent(this.gridScope,
                TrinityComputationNamespace.MIP_COEFFICIENT_TEMPLATE, TrinityComputationCache.SEMANTIC_REVISION, key);
        TrinityMipCoefficientTemplate result;
        if (cached.isPresent()) {
            this.templateHits++;
            result = cached.orElseThrow();
        } else {
            long started = System.nanoTime();
            result = TrinityMipCoefficientTemplate.create(component.cycleVariants(), component.keys());
            this.templateNanos += System.nanoTime() - started;
            this.templateBuilds++;
            this.cache.publishIfAbsent(this.gridScope, TrinityComputationNamespace.MIP_COEFFICIENT_TEMPLATE,
                    TrinityComputationCache.SEMANTIC_REVISION, key, result);
        }
        this.templates.put(component.index(), result);
        return result;
    }

    private record UnitKey(ObjectList<AEKey> keys, ObjectList<TrinityPatternVariant> variants, AEKey reservoir) {}

    private record TemplateKey(ObjectList<AEKey> keys, ObjectList<TrinityPatternVariant> variants) {}
}
