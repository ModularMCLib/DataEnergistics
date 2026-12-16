package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.orchestration;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.proof.TrinityCycleProofs;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.dag.proof.TrinityAcyclicRouteHint;

import appeng.api.stacks.AEKey;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import org.jspecify.annotations.Nullable;

/** Request-local route hints layered over one already validated immutable target structure. */
public record TrinityCompiledGraphProofView(
                                            TrinityCompiledGraph structure,
                                            Object2ObjectMap<AEKey, TrinityAcyclicRouteHint> routeHints,
                                            @Nullable TrinityCycleProofs cycleProofs) {}
