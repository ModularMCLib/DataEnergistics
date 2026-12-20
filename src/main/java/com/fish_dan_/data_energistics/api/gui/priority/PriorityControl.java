package com.fish_dan_.data_energistics.api.gui.priority;

import com.fish_dan_.data_energistics.api.gui.DEUiResources;
import com.fish_dan_.data_energistics.utils.amount.AmountExpressionParser;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

/**
 * Binds the shared hosted priority editor to primitive state and server-authoritative operations.
 */
@ApiStatus.Internal
public final class PriorityControl {

    private static final int ENTER_KEY = 257;
    private static final int KEYPAD_ENTER_KEY = 335;

    private final TextField value;
    private final ObjectList<StepButtons> steps;

    private record StepButtons(Step step, Button increase, Button decrease) {}

    private final IntSupplier priority;
    private final IntSupplier modifierMask;
    private final BooleanSupplier canSubmit;
    private final BooleanSupplier pending;
    private final Submitter submitter;
    private @Nullable ModifierState displayedModifier;
    private boolean controlsInitialized;
    private boolean controlsEnabled;

    private PriorityControl(Builder builder) {
        Component title = configured(builder.title, "title");
        Component insertHint = configured(builder.insertHint, "insert hint");
        Component extractHint = configured(builder.extractHint, "extract hint");
        this.priority = configured(builder.priority, "priority supplier");
        this.modifierMask = configured(builder.modifierMask, "modifier supplier");
        this.canSubmit = configured(builder.canSubmit, "submission availability");
        this.pending = configured(builder.pending, "pending state");
        this.submitter = configured(builder.submitter, "operation submitter");
        Runnable close = configured(builder.close, "close action");
        UIElement root = builder.root;
        bindLabel(root, "priority_title", title);
        bindLabel(root, "priority_insert_hint", insertHint);
        bindLabel(root, "priority_extract_hint", extractHint);
        this.value = DEUiResources.require(root, "priority_value", TextField.class);
        this.value.setAnyString().setTextValidator(
                text -> AmountExpressionParser.parseInt(text, Integer.MIN_VALUE, Integer.MAX_VALUE).isPresent());
        this.steps = ObjectList.of(
                bindStep(root, Step.ONE, "priority_increase_1", "priority_decrease_1"),
                bindStep(root, Step.TEN, "priority_increase_10", "priority_decrease_10"),
                bindStep(root, Step.HUNDRED, "priority_increase_100", "priority_decrease_100"),
                bindStep(root, Step.THOUSAND, "priority_increase_1000", "priority_decrease_1000"));
        bindValueField();
        DEUiResources.require(root, "priority_close", Button.class).setOnClick(event -> close.run());
        root.addEventListener(UIEvents.TICK, ignored -> refresh());
        refresh();
    }

    /**
     * Starts configuring a control around one already initialized editor-authored root.
     */
    public static Builder builder(UIElement root) {
        return new Builder(root);
    }

    private static void bindLabel(UIElement root, String id, Component text) {
        Label label = DEUiResources.require(root, id, Label.class);
        label.setText(text);
        label.setAllowHitTest(false);
    }

    private StepButtons bindStep(UIElement root, Step step, String increaseId, String decreaseId) {
        Button increase = DEUiResources.require(root, increaseId, Button.class);
        Button decrease = DEUiResources.require(root, decreaseId, Button.class);
        increase.enableText().addClass("priority-control-step");
        decrease.enableText().addClass("priority-control-step");
        increase.setOnClick(event -> submitAdjustment(Direction.INCREASE, step));
        decrease.setOnClick(event -> submitAdjustment(Direction.DECREASE, step));
        return new StepButtons(step, increase, decrease);
    }

    private void bindValueField() {
        this.value.addEventListener(UIEvents.BLUR, ignored -> submitAbsoluteValue());
        this.value.addEventListener(UIEvents.KEY_DOWN, event -> {
            if (event.keyCode == ENTER_KEY || event.keyCode == KEYPAD_ENTER_KEY) {
                submitAbsoluteValue();
                event.stopPropagation();
            }
        });
    }

    private void submitAdjustment(Direction direction, Step step) {
        if (!submissionEnabled()) {
            refresh();
            return;
        }
        ModifierState modifier = ModifierState.fromMask(this.modifierMask.getAsInt());
        this.submitter.submit(new Adjust(direction, step, modifier));
        refresh();
    }

    private void submitAbsoluteValue() {
        if (!submissionEnabled() || this.value.isError()) {
            restoreAuthoritativeValue();
            return;
        }
        var parsed = AmountExpressionParser.parseInt(this.value.getRawText(), Integer.MIN_VALUE, Integer.MAX_VALUE);
        if (parsed.isEmpty()) {
            restoreAuthoritativeValue();
            return;
        }
        int requested = parsed.getAsInt();
        if (requested == this.priority.getAsInt()) {
            restoreAuthoritativeValue();
            return;
        }
        if (!this.submitter.submit(new SetValue(requested))) {
            restoreAuthoritativeValue();
        }
        refresh();
    }

    private void refresh() {
        ModifierState modifier = ModifierState.fromMask(this.modifierMask.getAsInt());
        if (modifier != this.displayedModifier) {
            this.displayedModifier = modifier;
            refreshStepLabels(modifier);
        }
        boolean enabled = submissionEnabled();
        if (!this.controlsInitialized || enabled != this.controlsEnabled) {
            this.controlsInitialized = true;
            this.controlsEnabled = enabled;
            refreshControlState(enabled);
        }
        if (!this.value.isFocused() || !enabled) {
            restoreAuthoritativeValue();
        }
    }

    private void refreshStepLabels(ModifierState modifier) {
        for (StepButtons buttons : this.steps) {
            int magnitude = buttons.step().amount() * modifier.multiplier();
            buttons.increase().setText(Component.literal("+" + magnitude));
            buttons.decrease().setText(Component.literal(Integer.toString(-magnitude)));
        }
    }

    private void refreshControlState(boolean enabled) {
        for (StepButtons buttons : this.steps) {
            buttons.increase().setActive(enabled);
            buttons.decrease().setActive(enabled);
        }
        this.value.setActive(enabled);
    }

    private boolean submissionEnabled() {
        return this.canSubmit.getAsBoolean() && !this.pending.getAsBoolean();
    }

    private void restoreAuthoritativeValue() {
        String authoritative = Integer.toString(this.priority.getAsInt());
        if (!authoritative.equals(this.value.getRawText())) {
            this.value.setText(authoritative, false);
        }
    }

    private static <T> T configured(@Nullable T value, String role) {
        if (value == null) {
            throw new IllegalStateException("Priority control is missing its " + role);
        }
        return value;
    }

    /**
     * Builds one fully bound control without exposing editor tree details to its owning window.
     */
    public static final class Builder {

        private final UIElement root;
        private @Nullable Component title;
        private @Nullable Component insertHint;
        private @Nullable Component extractHint;
        private @Nullable IntSupplier priority;
        private @Nullable IntSupplier modifierMask;
        private @Nullable BooleanSupplier canSubmit;
        private @Nullable BooleanSupplier pending;
        private @Nullable Submitter submitter;
        private @Nullable Runnable close;

        private Builder(UIElement root) {
            this.root = root;
        }

        /**
         * Sets localized text owned by the calling feature.
         */
        public Builder labels(Component title, Component insertHint, Component extractHint) {
            this.title = title;
            this.insertHint = insertHint;
            this.extractHint = extractHint;
            return this;
        }

        /**
         * Supplies the current primitive value, client modifier state and submission availability.
         */
        public Builder state(
                             IntSupplier priority,
                             IntSupplier modifierMask,
                             BooleanSupplier canSubmit,
                             BooleanSupplier pending) {
            this.priority = priority;
            this.modifierMask = modifierMask;
            this.canSubmit = canSubmit;
            this.pending = pending;
            return this;
        }

        /**
         * Binds the authoritative operation sender and owning window close action.
         */
        public Builder actions(Submitter submitter, Runnable close) {
            this.submitter = submitter;
            this.close = close;
            return this;
        }

        /**
         * Validates the configuration and installs all control behavior.
         */
        public PriorityControl build() {
            return new PriorityControl(this);
        }
    }

    /**
     * Sends one validated operation through the owning feature's protocol.
     */
    @FunctionalInterface
    public interface Submitter {

        /**
         * Returns whether the operation was accepted for sending.
         */
        boolean submit(Operation operation);
    }

    /**
     * Represents the two server-authoritative ways to modify an integer priority.
     */
    public sealed interface Operation permits Adjust, SetValue {

        /**
         * Applies this validated operation to the current server value.
         */
        int apply(int current);
    }

    /**
     * Applies one direction, authored step and explicit modifier state.
     */
    public record Adjust(Direction direction, Step step, ModifierState modifier) implements Operation {

        @Override
        public int apply(int current) {
            long delta = (long) direction.sign() * step.amount() * modifier.multiplier();
            long candidate = (long) current + delta;
            return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, candidate));
        }
    }

    /**
     * Replaces the priority with one complete signed integer entered by the user.
     */
    public record SetValue(int value) implements Operation {

        @Override
        public int apply(int current) {
            return this.value;
        }
    }

    /**
     * Identifies whether an authored step increases or decreases the current value.
     */
    public enum Direction {

        INCREASE(1),
        DECREASE(-1);

        private final int sign;

        Direction(int sign) {
            this.sign = sign;
        }

        /**
         * Returns the exact arithmetic sign used by the server.
         */
        public int sign() {
            return this.sign;
        }
    }

    /**
     * Identifies one of the four authored base buttons without relying on enum ordinals in network payloads.
     */
    public enum Step {

        ONE(0, 1),
        TEN(1, 10),
        HUNDRED(2, 100),
        THOUSAND(3, 1000);

        private final int index;
        private final int amount;

        Step(int index, int amount) {
            this.index = index;
            this.amount = amount;
        }

        /**
         * Returns the explicit bounded protocol index.
         */
        public int index() {
            return this.index;
        }

        /**
         * Returns the unmodified authored step amount.
         */
        public int amount() {
            return this.amount;
        }

        /**
         * Resolves the bounded protocol index and rejects malformed requests.
         */
        public static Step fromIndex(int index) {
            return switch (index) {
                case 0 -> ONE;
                case 1 -> TEN;
                case 2 -> HUNDRED;
                case 3 -> THOUSAND;
                default -> throw new IllegalArgumentException("Unknown priority step index " + index);
            };
        }
    }

    /**
     * Captures the four modifier combinations explicitly so mouse events never depend on LDLib2 modifier fields.
     */
    public enum ModifierState {

        NONE(0, 1),
        SHIFT(1, 10),
        CTRL(2, 100),
        SHIFT_CTRL(3, 1000);

        private final int mask;
        private final int multiplier;

        ModifierState(int mask, int multiplier) {
            this.mask = mask;
            this.multiplier = multiplier;
        }

        /**
         * Returns the explicit two-bit protocol value.
         */
        public int mask() {
            return this.mask;
        }

        /**
         * Returns the exact arithmetic multiplier.
         */
        public int multiplier() {
            return this.multiplier;
        }

        /**
         * Resolves Shift/Ctrl bits and rejects any unrecognized bit.
         */
        public static ModifierState fromMask(int mask) {
            return switch (mask) {
                case 0 -> NONE;
                case 1 -> SHIFT;
                case 2 -> CTRL;
                case 3 -> SHIFT_CTRL;
                default -> throw new IllegalArgumentException("Unknown priority modifier mask " + mask);
            };
        }
    }
}
