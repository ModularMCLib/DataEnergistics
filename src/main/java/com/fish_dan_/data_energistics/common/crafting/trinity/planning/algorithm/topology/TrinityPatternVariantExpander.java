package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.topology;

import com.fish_dan_.data_energistics.common.crafting.trinity.pattern.binding.TrinityPatternArithmetic;
import com.fish_dan_.data_energistics.common.crafting.trinity.pattern.binding.TrinityPatternBindingEnumerator;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnostic;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.TrinityPlanningDiagnosticCode;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityAlgorithmResult;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.TrinityPlanningControl;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticField;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.diagnostic.TrinityDiagnosticPhase;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityBoundPatternInput;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraph;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityCraftingGraphPattern;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.rules.FixedToolIdentity;
import com.fish_dan_.data_energistics.common.trinity.pattern.TrinityPatternPublicationSignature;
import com.fish_dan_.data_energistics.utils.FastUtilCollections;

import appeng.api.stacks.GenericStack;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.math.BigInteger;

/**
 * Deterministically materializes legal Cartesian input bindings from an immutable crafting graph.
 * <p>
 * Exact transition expansion that collapses equivalent Cartesian bindings before applying its configured cap.
 */
public final class TrinityPatternVariantExpander {

    /**
     * @return stateless exact expander
     */
    public static TrinityPatternVariantExpander create() {
        return new TrinityPatternVariantExpander();
    }

    private final TrinityPatternBindingEnumerator bindingEnumerator = TrinityPatternBindingEnumerator.create();

    /**
     * @param catalog     immutable graph revision
     * @param maxVariants hard cap for one Cartesian product and for all deduplicated variants materialized across the
     *                    request graph
     * @return complete identity-ordered variants or {@code VARIANT_LIMIT}
     */
    public TrinityAlgorithmResult<ObjectList<TrinityPatternVariant>> expand(
                                                                            TrinityCraftingGraph catalog,
                                                                            int maxVariants) {
        return expand(catalog, maxVariants, TrinityPlanningControl.unbounded());
    }

    /**
     * Expands bindings while observing the request-wide cancellation and deadline boundary.
     */
    public TrinityAlgorithmResult<ObjectList<TrinityPatternVariant>> expand(
                                                                            TrinityCraftingGraph catalog,
                                                                            int maxVariants,
                                                                            TrinityPlanningControl control) {
        if (catalog == null || maxVariants <= 0 || control == null) {
            throw new IllegalArgumentException(
                    "A Trinity variant expansion requires a catalog and a positive variant limit");
        }

        var variants = new ObjectArrayList<TrinityPatternVariant>(Math.min(maxVariants, catalog.patterns().size()));
        for (TrinityCraftingGraphPattern pattern : catalog.patterns()) {
            TrinityAlgorithmResult<ObjectList<TrinityPatternVariant>> expanded = expandPattern(
                    pattern,
                    maxVariants,
                    control);
            if (!expanded.successful()) {
                return expanded;
            }
            long count = (long) variants.size() + expanded.value().size();
            if (count > maxVariants) {
                return variantLimit(pattern, maxVariants, BigInteger.valueOf(count));
            }
            variants.addAll(expanded.value());
        }
        return TrinityAlgorithmResult.success(FastUtilCollections.immutableList(variants));
    }

    /**
     * Expands one semantic pattern independently so completed expansion can be reused by other target closures.
     */
    public TrinityAlgorithmResult<ObjectList<TrinityPatternVariant>> expandPattern(
                                                                                   TrinityCraftingGraphPattern pattern,
                                                                                   int maxVariants,
                                                                                   TrinityPlanningControl control) {
        StopState state = stopState(control);
        if (state != StopState.RUNNING) {
            return stopped(state);
        }
        if (!pattern.reusableBindings().isEmpty()) {
            if (pattern.reusableBindings().size() > maxVariants) {
                return variantLimit(pattern, maxVariants, BigInteger.valueOf(pattern.reusableBindings().size()));
            }
            ObjectArrayList<TrinityPatternVariant> variants = new ObjectArrayList<>(pattern.reusableBindings().size());
            for (int ordinal = 0; ordinal < pattern.reusableBindings().size(); ordinal++) {
                state = stopState(control);
                if (state != StopState.RUNNING) {
                    return stopped(state);
                }
                ObjectList<TrinityBoundPatternInput> assignment = pattern.reusableBindings().get(ordinal).stream().map(binding -> {
                    var lifetime = binding.lifetimeRule();
                    if (lifetime == null) return binding;
                    var rule = FixedToolIdentity.rule(lifetime);
                    var transition = rule.advance(rule.initialKey(), 1L);
                    return new TrinityBoundPatternInput(binding.slotIndex(), 0,
                            new GenericStack(rule.initialKey(), binding.template().amount()), binding.multiplier(),
                            transition.successor(), rule, transition.byproductsFast(), true);
                }).collect(ObjectArrayList.toList());
                IntArrayList alternativeOrdinals = new IntArrayList(assignment.size());
                assignment.forEach(binding -> alternativeOrdinals.add(binding.alternativeIndex()));
                variants.add(TrinityPatternVariant.create(pattern.identity(), pattern.outputs().getFirst().what(),
                        ordinal, alternativeOrdinals, assignment, pattern.outputs(), true, pattern.lifetimeTools()));
            }
            return TrinityAlgorithmResult.success(FastUtilCollections.immutableList(variants));
        }
        boolean fixed = true;
        for (var input : pattern.inputs()) {
            if (input.alternatives().size() != 1) {
                fixed = false;
                break;
            }
        }
        if (fixed && maxVariants > 0) {
            var assignment = new ObjectArrayList<TrinityBoundPatternInput>(pattern.inputs().size());
            for (int slot = 0; slot < pattern.inputs().size(); slot++) {
                var input = pattern.inputs().get(slot);
                var alternative = input.alternatives().getFirst();
                assignment.add(new TrinityBoundPatternInput(slot, 0, alternative.stack(), input.multiplier(), alternative.remainingKey()));
            }
            var variant = TrinityPatternVariant.create(pattern.identity(), pattern.outputs().getFirst().what(), 0,
                    new IntImmutableList(new int[assignment.size()]), assignment, pattern.outputs());
            return TrinityAlgorithmResult.success(ObjectList.of(variant));
        }
        TrinityPatternBindingEnumerator.Result enumeration = this.bindingEnumerator.enumerate(
                pattern.inputs(),
                maxVariants);
        ObjectList<TrinityPatternBindingEnumerator.Binding> bindings;
        switch (enumeration) {
            case TrinityPatternBindingEnumerator.LimitExceeded(var required, var limitValue) -> {
                return variantLimit(pattern, limitValue, required);
            }
            case TrinityPatternBindingEnumerator.ArithmeticOverflow(var axis) -> {
                return arithmeticOverflow(pattern, axis);
            }
            case TrinityPatternBindingEnumerator.Enumerated(var enumerated) -> bindings = enumerated;
        }
        ObjectArrayList<TrinityPatternVariant> variants = new ObjectArrayList<>(bindings.size());
        expandPattern(pattern, bindings, variants);
        return TrinityAlgorithmResult.success(FastUtilCollections.immutableList(variants));
    }

    private static TrinityAlgorithmResult<ObjectList<TrinityPatternVariant>> variantLimit(
                                                                                          TrinityCraftingGraphPattern pattern,
                                                                                          int maxVariants,
                                                                                          BigInteger required) {
        return TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                TrinityPlanningDiagnosticCode.VARIANT_LIMIT,
                Component.translatable("gui.data_energistics.trinity_planning.diagnostic.variant_limit"),
                FastUtilCollections.mapOf(
                        TrinityDiagnosticField.LIMIT, maxVariants,
                        TrinityDiagnosticField.REQUIRED, required,
                        TrinityDiagnosticField.PATTERN, pattern.identity())));
    }

    private static TrinityAlgorithmResult<ObjectList<TrinityPatternVariant>> arithmeticOverflow(
                                                                                                TrinityCraftingGraphPattern pattern,
                                                                                                TrinityPatternArithmetic axis) {
        return TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                TrinityPlanningDiagnosticCode.ARITHMETIC_OVERFLOW,
                Component.translatable("gui.data_energistics.trinity_planning.diagnostic.arithmetic_overflow"),
                FastUtilCollections.mapOf(
                        TrinityDiagnosticField.PATTERN, pattern.identity(),
                        TrinityDiagnosticField.AXIS, axis)));
    }

    private static StopState stopState(TrinityPlanningControl control) {
        if (control.cancellationRequested()) {
            return StopState.CANCELLED;
        }
        return control.deadlineExceeded() ? StopState.DEADLINE_EXCEEDED : StopState.RUNNING;
    }

    private static <T> TrinityAlgorithmResult<T> stopped(StopState state) {
        return switch (state) {
            case CANCELLED -> TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                    TrinityPlanningDiagnosticCode.CALCULATION_CANCELLED,
                    Component.translatable("gui.data_energistics.trinity_planning.diagnostic.cancelled"),
                    FastUtilCollections.mapOf(TrinityDiagnosticField.PHASE, TrinityDiagnosticPhase.VARIANT_EXPANSION)));
            case DEADLINE_EXCEEDED -> TrinityAlgorithmResult.failure(new TrinityPlanningDiagnostic(
                    TrinityPlanningDiagnosticCode.MIP_TIMEOUT,
                    Component.translatable("gui.data_energistics.trinity_planning.diagnostic.timeout"),
                    FastUtilCollections.mapOf(TrinityDiagnosticField.PHASE, TrinityDiagnosticPhase.VARIANT_EXPANSION)));
            case RUNNING -> throw new IllegalArgumentException("A running Trinity variant expansion is not stopped");
        };
    }

    private static void expandPattern(TrinityCraftingGraphPattern pattern,
                                      ObjectList<TrinityPatternBindingEnumerator.Binding> enumeratedBindings,
                                      ObjectList<TrinityPatternVariant> destination) {
        for (TrinityPatternBindingEnumerator.Binding enumerated : enumeratedBindings) {
            ObjectArrayList<TrinityBoundPatternInput> bindings = new ObjectArrayList<>(pattern.inputs().size());
            for (int slot = 0; slot < pattern.inputs().size(); slot++) {
                int alternativeIndex = enumerated.alternativeOrdinals().getInt(slot);
                TrinityPatternPublicationSignature.Input input = pattern.inputs().get(slot);
                TrinityPatternPublicationSignature.Alternative alternative = input.alternatives().get(alternativeIndex);
                bindings.add(new TrinityBoundPatternInput(
                        slot,
                        alternativeIndex,
                        alternative.stack(),
                        input.multiplier(),
                        alternative.remainingKey()));
            }
            destination.add(TrinityPatternVariant.create(
                    pattern.identity(),
                    pattern.outputs().getFirst().what(),
                    enumerated.cartesianOrdinal(),
                    enumerated.alternativeOrdinals(),
                    bindings,
                    pattern.outputs()));
        }
    }

    private enum StopState {
        RUNNING,
        CANCELLED,
        DEADLINE_EXCEEDED
    }
}
