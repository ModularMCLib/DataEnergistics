package com.fish_dan_.data_energistics.common.crafting.trinity.reusable.rules;

import com.fish_dan_.data_energistics.api.crafting.reusable.ReusableInputRule;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;

import appeng.api.stacks.AEItemKey;

import net.minecraft.core.component.DataComponents;

/** Exact tool identity with only the component that pays for wear normalized. */
public final class FixedToolIdentity {

    private FixedToolIdentity() {}

    @SuppressWarnings("DataFlowIssue") // Copying a non-empty AEItemKey and changing Damage cannot empty its stack.
    public static AEItemKey key(AEItemKey state) {
        if (!state.isDamaged()) return state;
        var stack = state.toStack();
        stack.set(DataComponents.DAMAGE, 0);
        return AEItemKey.of(stack);
    }

    public static ReusableInputRule rule(ReusableInputRule source) {
        return new ReusableInputRule(source.id(), source.revision(), source.kind(), key(source, source.initialKey()),
                source.damagePerUse(), source.breakAtDamage(), source.exhaustionByproducts(), source.transitions());
    }

    public static AEItemKey key(ReusableInputRule rule, AEItemKey state) {
        return rule.kind() == ReusableInputRule.Kind.FIXED_CHARGE ? chargeKey(state) : key(state);
    }

    public static AEItemKey chargeKey(AEItemKey state) {
        var component = DEDataComponents.DURABILITY_CONVERSION_CHARGE.get();
        var original = state.getReadOnlyStack();
        double capacity = DurabilityConversion.chargeCapacity(original);
        if (capacity == 0 || Double.valueOf(capacity).equals(original.get(component))) return state;
        var stack = state.toStack();
        stack.set(component, capacity);
        return AEItemKey.of(stack);
    }

    public static boolean matches(ReusableInputRule rule, AEItemKey state) {
        int damage = state.getReadOnlyStack().getDamageValue();
        return damage >= 0 && damage < rule.breakAtDamage() && rule.initialKey().getItem() == state.getItem() &&
                key(rule, rule.initialKey()).equals(key(rule, state));
    }
}
