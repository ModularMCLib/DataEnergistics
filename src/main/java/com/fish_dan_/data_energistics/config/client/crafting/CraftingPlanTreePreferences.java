package com.fish_dan_.data_energistics.config.client.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Client-local presentation preferences, never synchronized to or persisted by a server. */
public record CraftingPlanTreePreferences(int autoExpandBudget, boolean compact, boolean missingOnly,
                                          boolean screenshotAmounts) {

    public static final CraftingPlanTreePreferences DEFAULT = new CraftingPlanTreePreferences(256, false, false,
            false);
    public static final Codec<CraftingPlanTreePreferences> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(64, 4096).optionalFieldOf("autoExpandBudget", DEFAULT.autoExpandBudget()).forGetter(CraftingPlanTreePreferences::autoExpandBudget),
            Codec.BOOL.optionalFieldOf("compact", false).forGetter(CraftingPlanTreePreferences::compact),
            Codec.BOOL.optionalFieldOf("missingOnly", false).forGetter(CraftingPlanTreePreferences::missingOnly),
            Codec.BOOL.optionalFieldOf("screenshotAmounts", false).forGetter(CraftingPlanTreePreferences::screenshotAmounts))
            .apply(instance, CraftingPlanTreePreferences::new));
}
