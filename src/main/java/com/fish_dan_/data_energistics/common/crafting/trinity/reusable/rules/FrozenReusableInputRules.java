package com.fish_dan_.data_energistics.common.crafting.trinity.reusable.rules;

import com.fish_dan_.data_energistics.api.crafting.reusable.ReusableInputContext;
import com.fish_dan_.data_energistics.api.crafting.reusable.ReusableInputRule;
import com.fish_dan_.data_energistics.api.crafting.reusable.ReusableInputRuleAdapter;
import com.fish_dan_.data_energistics.api.registry.reusable.ReusableInputRules;
import com.fish_dan_.data_energistics.common.crafting.trinity.reusable.endpoint.NativeReusableCrafting;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;

import appeng.api.crafting.IPatternDetails;

import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.util.Optional;

/** Lookup for reusable input rules declared during mod setup. */
public final class FrozenReusableInputRules implements ReusableInputRules {

    private static final FrozenReusableInputRules REGISTERED = new FrozenReusableInputRules(ObjectList.of());

    private final ObjectList<ReusableInputRuleAdapter> adapters;

    /**
     * Builds an independent lookup from the declared rules for server-thread queries.
     */
    public FrozenReusableInputRules(ObjectList<ReusableInputRuleAdapter> adapters) {
        this.adapters = new ObjectArrayList<>(adapters);
    }

    public static void register(ReusableInputRuleAdapter adapter) {
        REGISTERED.adapters.add(adapter);
    }

    public static FrozenReusableInputRules registered() {
        return REGISTERED;
    }

    public boolean isEmpty() {
        return adapters.isEmpty();
    }

    @Override
    public boolean mayMatch(IPatternDetails pattern, Optional<ResourceLocation> recipeId) {
        return adapters.stream().anyMatch(adapter -> adapter.mayMatch(pattern, recipeId));
    }

    @Override
    public Optional<ReusableInputRule> resolve(ReusableInputContext context) {
        ReusableInputRule result = null;
        for (ReusableInputRuleAdapter adapter : adapters) {
            Optional<ReusableInputRule> candidate = adapter.resolve(context);
            if (candidate.isEmpty()) {
                continue;
            }
            ReusableInputRule rule = candidate.orElseThrow();
            if (!adapter.id().equals(rule.id()) || !rule.initialKey().equals(context.actualInput().what())) {
                throw new IllegalStateException("Reusable input adapter returned a mismatched identity: " + adapter.id());
            }
            if (result != null) {
                throw new IllegalStateException("Multiple reusable input adapters claim the same input slot: " +
                        result.id() + " and " + rule.id());
            }
            result = convertCraftingWear(context, rule);
        }
        return Optional.ofNullable(result);
    }

    private static ReusableInputRule convertCraftingWear(ReusableInputContext context, ReusableInputRule rule) {
        if (rule.kind() == ReusableInputRule.Kind.FIXED_DAMAGE && rule.exhaustionByproductsFast().isEmpty() &&
                DurabilityConversion.isActive(rule.initialKey().getReadOnlyStack()) &&
                NativeReusableCrafting.usesNativeRecipeValidation(context.pattern(), context.recipeId())) {
            return new ReusableInputRule(rule.id(), rule.revision(), ReusableInputRule.Kind.FIXED_CHARGE, rule.initialKey(),
                    rule.damagePerUse(), rule.breakAtDamage(), rule.exhaustionByproducts(), rule.transitions());
        }
        return rule;
    }
}
