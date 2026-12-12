package com.fish_dan_.data_energistics.api.crafting.reusable;

import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.jspecify.annotations.Nullable;

/**
 * Frozen transition or guaranteed wear bound for one physical tool unit. No world, recipe callback,
 * random source or mutable stack is retained. The complete record value is its semantic cache identity;
 * adapter ID and revision alone are insufficient. Safe for concurrent readers after publication.
 * Exhaustion is a successful final use with no successor, distinct from an unknown input state.
 *
 * @param id                   stable rule-adapter identity
 * @param revision             non-negative rule revision, changed when the source contract changes
 * @param kind                 explicit behavior kind; a large use count alone never proves unchanged behavior
 * @param initialKey           actual initial tool with all components
 * @param damagePerUse         fixed or maximum wear in durability points, or zero for rules without wear
 * @param breakAtDamage        native exclusive surviving damage bound for a wear rule, otherwise zero
 * @param exhaustionByproducts outputs from the final fixed-damage use, empty for other kinds
 * @param transitions          complete finite state table, empty outside TRANSITIONS
 */
public record ReusableInputRule(ResourceLocation id, long revision, Kind kind, AEItemKey initialKey,
                                int damagePerUse, int breakAtDamage, ObjectList<GenericStack> exhaustionByproducts,
                                ObjectList<Transition> transitions) {

    /** Returns an immutable FastUtil view of exhaustion byproducts. */
    public ObjectList<GenericStack> exhaustionByproductsFast() {
        return ObjectLists.unmodifiable(new ObjectArrayList<>(exhaustionByproducts));
    }

    /** Returns an immutable FastUtil view of transition rows. */
    public ObjectList<Transition> transitionsFast() {
        return ObjectLists.unmodifiable(new ObjectArrayList<>(transitions));
    }

    public ReusableInputRule {
        if (revision < 0L) {
            throw new IllegalArgumentException("Reusable rule revision must not be negative");
        }
        exhaustionByproducts = checkedOutputs(exhaustionByproducts);
        transitions = new ObjectImmutableList<>(transitions);
        if (kind == Kind.FIXED_DAMAGE || kind == Kind.BOUNDED_DAMAGE || kind == Kind.FIXED_CHARGE) {
            int initialDamage = initialKey.toStack().getDamageValue();
            if (damagePerUse <= 0 || initialDamage < 0 || initialDamage >= breakAtDamage ||
                    breakAtDamage > (long) initialKey.toStack().getMaxDamage() + 1L || !transitions.isEmpty()) {
                throw new IllegalArgumentException("Invalid durability tool contract");
            }
            if (kind != Kind.FIXED_DAMAGE && !exhaustionByproducts.isEmpty()) {
                throw new IllegalArgumentException("Only fixed damage can predict exhaustion byproducts");
            }
            if (kind == Kind.FIXED_CHARGE && !DurabilityConversion.isActive(initialKey.getReadOnlyStack())) {
                throw new IllegalArgumentException("A charge contract requires an active Durability Conversion enchantment");
            }
        } else if (damagePerUse != 0 || breakAtDamage != 0 || !exhaustionByproducts.isEmpty()) {
            throw new IllegalArgumentException("Only durability contracts carry damage parameters");
        }
        if (kind == Kind.TRANSITIONS) {
            ObjectOpenHashSet<AEItemKey> states = new ObjectOpenHashSet<>();
            for (Transition transition : transitions) {
                if (!states.add(transition.input())) {
                    throw new IllegalArgumentException("Duplicate reusable input transition");
                }
            }
            if (!states.contains(initialKey)) {
                throw new IllegalArgumentException("Transition table omits the initial tool");
            }
            for (Transition transition : transitions) {
                if (transition.successor() != null && !states.contains(transition.successor())) {
                    throw new IllegalArgumentException("Transition table omits a successor state");
                }
            }
        } else if (!transitions.isEmpty()) {
            throw new IllegalArgumentException("Only state-table contracts carry transitions");
        }
    }

    /** Bounded damage allows repair and requires the executor to report the actual retained state. */
    public enum Kind {
        UNCHANGED,
        FIXED_DAMAGE,
        TRANSITIONS,
        BOUNDED_DAMAGE,
        FIXED_CHARGE
    }

    /**
     * One successful use. A null successor means legal exhaustion; byproducts exclude the retained tool.
     * Every non-null successor must have its own row, making unknown behavior impossible inside the table.
     *
     * @param input      exact state before use
     * @param successor  exact retained state after use, or null when exhausted
     * @param byproducts deterministic positive outputs of this use
     */
    public record Transition(AEItemKey input, @Nullable AEItemKey successor, ObjectList<GenericStack> byproducts) {

        /** Returns an immutable FastUtil view of transition byproducts. */
        public ObjectList<GenericStack> byproductsFast() {
            return ObjectLists.unmodifiable(new ObjectArrayList<>(byproducts));
        }

        public Transition {
            byproducts = checkedOutputs(byproducts);
        }
    }

    /**
     * Cumulative result, excluding ordinary recipe outputs. Bounded damage gives the worst-case retained state.
     * The successor represents one tool across all uses. Byproduct amounts are exact.
     *
     * @param successor  retained tool after the requested uses, or null on possible exhaustion
     * @param byproducts summed transition outputs, excluding the successor
     */
    public record Result(@Nullable AEItemKey successor, ObjectList<GenericStack> byproducts) {

        /** Returns an immutable FastUtil view of result byproducts. */
        public ObjectList<GenericStack> byproductsFast() {
            return ObjectLists.unmodifiable(new ObjectArrayList<>(byproducts));
        }

        public Result {
            byproducts = checkedOutputs(byproducts);
        }
    }

    /** @return explicit unchanged contract for the supplied exact state */
    public static ReusableInputRule unchanged(ResourceLocation id, long revision, AEItemKey key) {
        return new ReusableInputRule(id, revision, Kind.UNCHANGED, key, 0, 0, ObjectList.of(), ObjectList.of());
    }

    /** Defines deterministic damage loss through the FastUtil collection API. */
    public static ReusableInputRule fixedDamageFast(ResourceLocation id, long revision, AEItemKey key,
                                                    int damagePerUse, int breakAtDamage,
                                                    ObjectList<GenericStack> exhaustionByproducts) {
        return new ReusableInputRule(id, revision, Kind.FIXED_DAMAGE, key, damagePerUse, breakAtDamage,
                exhaustionByproducts, ObjectList.of());
    }

    /** Defines a deterministic transition graph through the FastUtil collection API. */
    public static ReusableInputRule transitionsFast(ResourceLocation id, long revision, AEItemKey initialKey,
                                                    ObjectList<Transition> transitions) {
        return new ReusableInputRule(id, revision, Kind.TRANSITIONS, initialKey, 0, 0, ObjectList.of(), transitions);
    }

    /** @return whether a wear budget determines a safe number of uses without promised exhaustion outputs */
    public boolean hasLifetimeBudget() {
        return damagePerUse > 0 && exhaustionByproducts.isEmpty();
    }

    /**
     * Counts successful uses including the exhausting use. Long.MAX_VALUE denotes an unbounded
     * deterministic graph or unchanged rule, not proof of unchanged components. Unknown states throw.
     *
     * @param state exact physical state at the start of the proposed continuation
     * @return guaranteed uses including a tool-breaking use, or zero for a discharged tool
     */
    public long guaranteedUses(AEItemKey state) {
        if (kind == Kind.UNCHANGED) {
            requireInitial(state);
            return Long.MAX_VALUE;
        }
        if (kind == Kind.FIXED_CHARGE) {
            return (long) checkedCharge(state) / (long) DurabilityConversion.chargeCost(damagePerUse);
        }
        if (damagePerUse > 0) {
            int damage = checkedDamage(state);
            return ((long) breakAtDamage - damage + damagePerUse - 1L) / damagePerUse;
        }
        Object2ObjectMap<AEItemKey, Transition> table = transitionTable();
        ObjectOpenHashSet<AEItemKey> seen = new ObjectOpenHashSet<>();
        long uses = 0L;
        AEItemKey cursor = state;
        while (true) {
            if (!seen.add(cursor)) {
                return Long.MAX_VALUE;
            }
            Transition transition = requireTransition(table, cursor);
            uses++;
            if (transition.successor() == null) {
                return uses;
            }
            cursor = transition.successor();
        }
    }

    /**
     * Advances by the declared transition or maximum wear. Zero uses validates the state and returns it unchanged.
     * Excess uses and unknown states throw.
     *
     * @param state exact starting state
     * @param uses  non-negative count not exceeding the guarantee
     * @return immutable exact or worst-case result, with no live callback or world access
     */
    public Result advance(AEItemKey state, long uses) {
        long guaranteed = guaranteedUses(state);
        if (uses < 0L || uses > guaranteed) {
            throw new IllegalArgumentException("Use count exceeds the guaranteed tool lifetime");
        }
        if (uses == 0L || kind == Kind.UNCHANGED) {
            return new Result(state, ObjectList.of());
        }
        if (kind == Kind.FIXED_CHARGE) {
            ItemStack successor = state.toStack();
            double remaining = DurabilityConversion.storedCharge(successor) - DurabilityConversion.chargeCost(uses * damagePerUse);
            successor.set(DEDataComponents.DURABILITY_CONVERSION_CHARGE.get(), remaining);
            return new Result(AEItemKey.of(successor), ObjectList.of());
        }
        if (damagePerUse > 0) {
            if (uses == guaranteed) {
                return new Result(null, exhaustionByproducts);
            }
            ItemStack successor = state.toStack();
            successor.set(DataComponents.DAMAGE, Math.toIntExact(checkedDamage(state) + uses * damagePerUse));
            return new Result(AEItemKey.of(successor), ObjectList.of());
        }
        return advanceTable(state, uses);
    }

    private Result advanceTable(AEItemKey state, long uses) {
        Object2ObjectMap<AEItemKey, Transition> table = transitionTable();
        Object2ObjectMap<AEItemKey, Visit> visits = new Object2ObjectOpenHashMap<>();
        Object2LongLinkedOpenHashMap<AEKey> outputs = new Object2LongLinkedOpenHashMap<>();
        AEItemKey cursor = state;
        long completed = 0L;
        while (completed < uses) {
            Visit previous = visits.get(cursor);
            if (previous != null) {
                long cycles = (uses - completed) / (completed - previous.completed());
                if (cycles > 0L) {
                    for (var output : outputs.object2LongEntrySet()) {
                        long delta = output.getLongValue() - previous.outputs().getLong(output.getKey());
                        output.setValue(Math.addExact(output.getLongValue(), Math.multiplyExact(delta, cycles)));
                    }
                    completed += (completed - previous.completed()) * cycles;
                    visits.clear();
                    if (completed == uses) {
                        break;
                    }
                }
            }
            visits.put(cursor, new Visit(completed, new Object2LongLinkedOpenHashMap<>(outputs)));
            Transition transition = requireTransition(table, cursor);
            for (GenericStack output : transition.byproductsFast()) {
                outputs.put(output.what(), Math.addExact(outputs.getLong(output.what()), output.amount()));
            }
            completed++;
            if (transition.successor() == null) {
                return new Result(null, outputList(outputs));
            }
            cursor = transition.successor();
        }
        return new Result(cursor, outputList(outputs));
    }

    private int checkedDamage(AEItemKey state) {
        ItemStack comparable = state.toStack();
        int damage = comparable.getDamageValue();
        comparable.set(DataComponents.DAMAGE, initialKey.toStack().getDamageValue());
        if (damage < 0 || damage >= breakAtDamage || !initialKey.equals(AEItemKey.of(comparable))) {
            throw new IllegalArgumentException("Tool differs outside the declared Damage transition");
        }
        return damage;
    }

    private void requireInitial(AEItemKey state) {
        if (!initialKey.equals(state)) {
            throw new IllegalArgumentException("State does not match the unchanged tool contract");
        }
    }

    private double checkedCharge(AEItemKey state) {
        var component = DEDataComponents.DURABILITY_CONVERSION_CHARGE.get();
        var comparable = state.toStack();
        comparable.set(component, initialKey.getReadOnlyStack().get(component));
        if (!initialKey.equals(AEItemKey.of(comparable))) {
            throw new IllegalArgumentException("Tool differs outside the declared charge transition");
        }
        return DurabilityConversion.storedCharge(state.getReadOnlyStack());
    }

    private Object2ObjectMap<AEItemKey, Transition> transitionTable() {
        Object2ObjectMap<AEItemKey, Transition> table = new Object2ObjectOpenHashMap<>();
        transitions.forEach(transition -> table.put(transition.input(), transition));
        return table;
    }

    private static Transition requireTransition(Object2ObjectMap<AEItemKey, Transition> table, AEItemKey state) {
        Transition transition = table.get(state);
        if (transition == null) {
            throw new IllegalArgumentException("Undeclared reusable input state");
        }
        return transition;
    }

    private static ObjectList<GenericStack> checkedOutputs(ObjectList<GenericStack> outputs) {
        ObjectList<GenericStack> snapshot = new ObjectImmutableList<>(outputs);
        for (GenericStack output : snapshot) {
            if (output.amount() <= 0L) {
                throw new IllegalArgumentException("Reusable input byproduct amount must be positive");
            }
        }
        return snapshot;
    }

    private static ObjectList<GenericStack> outputList(Object2LongMap<AEKey> outputs) {
        ObjectArrayList<GenericStack> result = new ObjectArrayList<>(outputs.size());
        outputs.forEach((key, amount) -> result.add(new GenericStack(key, amount)));
        return new ObjectImmutableList<>(result);
    }

    private record Visit(long completed, Object2LongMap<AEKey> outputs) {}
}
