package com.fish_dan_.data_energistics.common.gui.timeemitter;

import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterConfig;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterMode;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterSettings;

import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;

import net.minecraft.network.chat.Component;

import org.jspecify.annotations.NullMarked;

import static com.fish_dan_.data_energistics.common.gui.timeemitter.TimeEmitterUi.*;

@NullMarked
final class TimeEmitterSettingsPanel {

    private static final int[] STEPS = { -100, -10, -1, 1, 10, 100 };
    private static final String[] OPERATORS = { ">", "<", "≥", "≤", "~" };
    private final UIElement panel = at(new UIElement(), 7, 40, 162, 79);
    private final UIElement periodRow = at(new UIElement(), 0, 30, 162, 24);
    private final UIElement widthRow = at(new UIElement(), 0, 55, 162, 24);
    private final TimeEmitterMode mode;
    private final Runnable changed;
    private final TextField expression = new TextField();
    private final TextField period;
    private final TextField width;
    private TimeEmitterSettings settings = TimeEmitterConfig.INITIAL.ticks();
    private String error = "";

    TimeEmitterSettingsPanel(UIElement root, TimeEmitterMode mode, Runnable changed) {
        this.mode = mode;
        this.changed = changed;
        root.addChild(panel);
        if (mode != TimeEmitterMode.TICKS) {
            label(panel, 1, 2, 49, text("condition"));
            field(panel, expression, 50, 0, 95);
            var help = button(panel, 147, 0, 14, Component.literal("?"), "toolbar");
            tip(help, () -> text(mode == TimeEmitterMode.GAME ? "game_help" : "real_help"));
            for (int i = 0; i < OPERATORS.length; i++) {
                String op = OPERATORS[i];
                var insert = button(panel, 1 + 32 * i, 15, 31, Component.literal(op), "step");
                insert.setOnClick(event -> {
                    expression.insertText(op);
                    expression.focus();
                });
            }
        } else {
            periodRow.layout(layout -> layout.top(10));
            widthRow.layout(layout -> layout.top(40));
        }
        panel.addChildren(periodRow, widthRow);
        period = number(periodRow, "period");
        width = number(widthRow, "width");
    }

    private TextField number(UIElement row, String key) {
        label(row, 1, 0, 160, text(key));
        var input = field(row, new TextField(), 56, 10, 50);
        for (int i = 0; i < STEPS.length; i++) {
            int step = STEPS[i];
            int x = i < 3 ? i * 18 : 108 + (i - 3) * 18;
            var button = button(row, x, 10, 18, Component.literal(step > 0 ? "+" + step : Integer.toString(step)), "step");
            button.textStyle(style -> style.fontSize(6));
            button.setOnClick(event -> {
                long value = parseNumber(input);
                input.setText(Long.toString(Math.clamp(value + step, 1, Integer.MAX_VALUE)), true);
            });
        }
        return input;
    }

    private TextField field(UIElement row, TextField input, int x, int y, int width) {
        at(input, x, y, width, 13);
        input.setAnyString();
        input.layout(layout -> layout.paddingAll(2));
        input.style(style -> style.backgroundTexture(SpriteTexture.of(
                "data_energistics:textures/guis/states/top_surface/text_box_0.png")));
        input.textFieldStyle(style -> style.fontSize(7).textColor(INK).textShadow(false));
        input.setTextResponder(value -> {
            validate();
            changed.run();
        });
        row.addChild(input);
        return input;
    }

    private static int parseNumber(TextField field) {
        try {
            return Integer.parseInt(field.getRawText());
        } catch (NumberFormatException invalid) {
            return 0;
        }
    }

    void load(TimeEmitterSettings settings) {
        this.settings = settings;
        expression.setText(settings.text(), false);
        period.setText(Integer.toString(settings.period()), false);
        width.setText(Integer.toString(settings.width()), false);
        error = "";
        updateFields();
    }

    private void validate() {
        int interval = parseNumber(period);
        int duration = parseNumber(width);
        try {
            // A point does not require a visible period. Retain its last valid interval.
            var parsed = TimeEmitterSettings.parse(mode, expression.getRawText(),
                    interval > 0 ? interval : settings.period(), duration);
            if (interval <= 0 && !parsed.condition().point()) throw new IllegalArgumentException("positive");
            settings = parsed;
            error = "";
        } catch (IllegalArgumentException invalid) {
            error = invalid.getMessage();
        }
        updateFields();
    }

    private void updateFields() {
        boolean numeric = error.equals("positive") || error.equals("period_error");
        expression.textFieldStyle(style -> style.textColor(!numeric && !error.isEmpty() ? ERROR : INK));
        period.textFieldStyle(style -> style.textColor(numeric ? ERROR : INK));
        width.textFieldStyle(style -> style.textColor(numeric ? ERROR : INK));
        periodRow.setDisplay(!error.isEmpty() || !settings.condition().point());
    }

    void show(boolean visible) {
        panel.setDisplay(visible);
    }

    String error() {
        return error;
    }

    TimeEmitterSettings settings() {
        return settings;
    }
}
