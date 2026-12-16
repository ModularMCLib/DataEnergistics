package com.fish_dan_.data_energistics.common.gui.timeemitter;

import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterConfig;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterMode;
import com.fish_dan_.data_energistics.common.part.timeemitter.TimeEmitterSettings;

import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import org.jspecify.annotations.NullMarked;
import org.lwjgl.glfw.GLFW;

import java.math.BigDecimal;
import java.util.regex.Pattern;

import static com.fish_dan_.data_energistics.common.gui.timeemitter.TimeEmitterUi.*;

@NullMarked
final class TimeEmitterSettingsPanel {

    static final int TOP = 41;
    static final int CONDITION_INPUT_WIDTH = 83;
    private static final int CONDITION_LABEL_WIDTH = 40;
    private static final Pattern DURATION = Pattern.compile("([0-9]+(?:\\.[0-9]+)?)\\s*(s|秒|t|ticks?|刻)?", Pattern.CASE_INSENSITIVE);
    private static final int INPUT_TEXT = 0xFFEFEFEF;
    private static final int INACTIVE_INPUT_TEXT = 0xFF404054;
    private static final int TIMING_FIELD_WIDTH = 76;
    private static final String REPEAT_PREFIX = "2x ";
    private final UIElement panel = at(new UIElement(), 8, TOP, 160, 59);
    private final TimeEmitterMode mode;
    private final TextField expression;
    private final TextField period;
    private final TextField width;
    private TimeEmitterSettings settings = TimeEmitterConfig.INITIAL.ticks();
    private String error = "";
    private int clientOffset;
    private String displayed = "";
    private TimeEmitterSettings original = settings;

    TimeEmitterSettingsPanel(UIElement root, TimeEmitterMode mode, Runnable save) {
        this.mode = mode;
        root.addChild(panel);
        boolean timer = mode == TimeEmitterMode.TICKS;
        String help = timer ? "window_help" : mode == TimeEmitterMode.GAME ? "game_help" : "real_help";
        expression = field(timer ? "window_label" : "condition", help, 0, 0,
                CONDITION_LABEL_WIDTH, CONDITION_INPUT_WIDTH, save);
        if (timer) expression.textFieldStyle(textStyle -> textStyle.placeholder(
                text("all_day").copy().withStyle(style -> style.withColor(INPUT_TEXT))));
        period = field("period", "duration_help", 0, 30, TIMING_FIELD_WIDTH, TIMING_FIELD_WIDTH, save);
        width = field("width", "duration_help", 84, 30, TIMING_FIELD_WIDTH, TIMING_FIELD_WIDTH, save);
    }

    private TextField field(String key, String help, int x, int y, int labelWidth, int fieldWidth, Runnable save) {
        tip(label(panel, x, y, labelWidth, text(key)), () -> text(help));
        var input = at(new TextField(), x, y + 12, fieldWidth, 12);
        input.setAnyString();
        input.layout(layout -> layout.paddingAll(2).paddingBottom(1));
        input.style(style -> style.backgroundTexture(SpriteTexture.of("ae2:textures/guis/text_field.png")
                .setSprite(0, 0, 128, 12).setBorder(1, 0, 1, 0)));
        input.textFieldStyle(style -> style.fontSize(9).textColor(INPUT_TEXT).textShadow(true));
        input.setTextResponder(value -> validate());
        input.addEventListener(UIEvents.KEY_DOWN, event -> {
            if (event.keyCode == GLFW.GLFW_KEY_ENTER || event.keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                event.stopPropagation();
                input.blur();
            }
        });
        input.addEventListener(UIEvents.BLUR, event -> {
            if (error.isEmpty()) {
                if (input == period) input.setText(Integer.toString(settings.period()), false);
                if (input == width) input.setText(Integer.toString(settings.width()), false);
                save.run();
            }
        });
        panel.addChild(input);
        return input;
    }

    // Only the editor accepts units. The wire format and scheduler always use whole ticks.
    private static int duration(TextField field) {
        String text = field.getRawText().strip();
        if (text.length() > 24) return 0;
        var match = DURATION.matcher(text);
        if (!match.matches()) return 0;
        String unit = match.group(2);
        try {
            if ("s".equalsIgnoreCase(unit) || "秒".equals(unit)) {
                return new BigDecimal(match.group(1)).multiply(BigDecimal.valueOf(20)).intValueExact();
            }
            return Integer.parseInt(match.group(1));
        } catch (NumberFormatException | ArithmeticException invalid) {
            return 0;
        }
    }

    void load(TimeEmitterSettings settings, int clientOffset) {
        this.clientOffset = clientOffset;
        original = settings;
        this.settings = settings;
        displayed = TimeEmitterClockPanel.shift(settings, mode, clientOffset);
        expression.setText(settings.twice() ? REPEAT_PREFIX + displayed : displayed, false);
        period.setText(Integer.toString(settings.period()), false);
        width.setText(Integer.toString(settings.width()), false);
        error = "";
        updateFields();
    }

    private void validate() {
        int interval = duration(period);
        int pulse = duration(width);
        try {
            String input = expression.getRawText().strip();
            if (input.length() > 48) throw new IllegalArgumentException("syntax");
            boolean twice = input.startsWith(REPEAT_PREFIX);
            String condition = twice ? input.substring(REPEAT_PREFIX.length()) : input;
            var parsed = TimeEmitterSettings.parse(mode, condition,
                    interval > 0 ? interval : settings.period(), pulse, twice);
            if (interval <= 0 && !parsed.condition().point()) throw new IllegalArgumentException("positive");
            settings = parsed;
            error = "";
        } catch (IllegalArgumentException invalid) {
            error = invalid.getMessage();
        }
        updateFields();
    }

    private void updateFields() {
        boolean periodError = error.equals("period_error");
        boolean numeric = error.equals("positive") || periodError;
        // An interval error can occur while replacing a point with a repeating condition.
        boolean periodActive = !settings.condition().point() || periodError;
        if (!periodActive && period.isActive()) {
            period.setText(Integer.toString(settings.period()), false);
        }
        period.setActive(periodActive);
        expression.textFieldStyle(style -> style.textColor(!numeric && !error.isEmpty() ? ERROR : INPUT_TEXT));
        period.textFieldStyle(style -> style.textColor(!periodActive ? INACTIVE_INPUT_TEXT : numeric ? ERROR : INPUT_TEXT));
        width.textFieldStyle(style -> style.textColor(numeric ? ERROR : INPUT_TEXT));
    }

    boolean editing() {
        return expression.isFocused() || period.isFocused() || width.isFocused();
    }

    void show(boolean visible) {
        panel.setDisplay(visible);
    }

    String error() {
        return error;
    }

    TimeEmitterSettings serverSettings() {
        if (settings == original) return original;
        if (settings.text().equals(displayed) && settings.twice() == original.twice()) {
            return new TimeEmitterSettings(original.text(), settings.period(), settings.width(), original.condition(), original.twice());
        }
        String converted = TimeEmitterClockPanel.shift(settings, mode, -clientOffset);
        if (converted.equals(settings.text())) return settings;
        return TimeEmitterSettings.parse(mode, converted, settings.period(), settings.width(), settings.twice());
    }
}
