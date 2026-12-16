package com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.joint.search.evaluation;

import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.cycle.joint.TrinityJointCyclePlan;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.optimization.TrinityFiringVector;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.algorithm.optimization.TrinityLexicographicObjective;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.graph.TrinityPatternVariant;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.math.BigInteger;

/**
 * Executable candidate after compressed prefix scheduling.
 *
 * @param plan          exact conserved plan for one fixed firing vector
 * @param statesVisited compressed states consumed while evaluating the candidate
 */
public record TrinityJointCandidateEvaluation(
                                              TrinityJointCyclePlan plan,
                                              int statesVisited) {

    /**
     * Rejects partial candidate evidence before it reaches branch-and-bound.
     */
    public TrinityJointCandidateEvaluation {
        if (plan == null || statesVisited <= 0) {
            throw new IllegalArgumentException("A Trinity joint candidate evaluation must be complete");
        }
    }

    /** Only optimizing searches need to compare a candidate with the incumbent. */
    public TrinityLexicographicObjective objective(ObjectList<TrinityPatternVariant> variants) {
        return new TrinityLexicographicObjective(total(plan.externalInputs()), total(plan.minimumSeed()),
                total(plan.firings()), TrinityFiringVector.from(variants, plan.firings()));
    }

    private static BigInteger total(Object2ObjectMap<?, BigInteger> amounts) {
        BigInteger result = BigInteger.ZERO;
        for (var amount : amounts.values()) result = result.add(amount);
        return result;
    }
}
