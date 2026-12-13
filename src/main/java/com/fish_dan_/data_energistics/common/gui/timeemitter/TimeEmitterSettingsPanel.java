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

    private static final Pattern DURATION = Pattern.compile("([0-9]+(?:\\.[0-9]+)?)\\s*(s|秒|t|ticks?|刻)?", Pattern.CASE_INSENSITIVE);
    private final UIElement panel = at(new UIElement(), 8, 56, 160, 59);
    private final UIElement periodRow = at(new UIElement(), 0, 20, 160, 17);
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
        expression = field(panel, timer ? "window_label" : "condition", help, 0, save);
        if (timer) expression.textFieldStyle(style -> style.placeholder(text("all_day")));
        panel.addChild(periodRow);
        period = field(periodRow, "period", "duration_help", 0, save);
        width = field(panel, "width", "duration_help", 40, save);
    }

    private TextField field(UIElement row, String key, String help, int y, Runnable save) {
        tip(label(row, 0, y + 4, 49, text(key)), () -> text(help));
        var input = at(new TextField(), 50, y, 110, 16);
        input.setAnyString();
        input.layout(layout -> layout.paddingAll(3));
        input.style(style -> style.backgroundTexture(SpriteTexture.of(
                "data_energistics:textures/guis/states/top_surface/text_box_0.png")));
        input.textFieldStyle(style -> style.fontSize(8).textColor(INK).textShadow(false));
        input.setTextResponder(value -> validate());
        input.addEventListener(UIEvents.KEY_DOWN, event -> {
            if (event.keyCode == GLFW.GLFW_KEY_ENTER || event.keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                event.stopPropagation();
                input.blur();
            }
        });
        input.addEventListener(UIEvents.BLUR, event -> {
            if (error.isEmpty()) save.run();
        });
        row.addChild(input);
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
        expression.setText(displayed, false);
        period.setText(settings.period() + "t", false);
        width.setText(settings.width() + "t", false);
        error = "";
        updateFields();
    }

    private void validate() {
        int interval = duration(period);
        int pulse = duration(width);
        try {
            var parsed = TimeEmitterSettings.parse(mode, expression.getRawText(),
                    interval > 0 ? interval : settings.period(), pulse);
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
        if (settings.text().equals(displayed)) {
            return new TimeEmitterSettings(original.text(), settings.period(), settings.width(), original.condition());
        }
        String converted = TimeEmitterClockPanel.shift(settings, mode, -clientOffset);
        if (converted.equals(settings.text())) return settings;
        return TimeEmitterSettings.parse(mode, converted, settings.period(), settings.width());
    }
}
