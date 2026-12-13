package com.fish_dan_.data_energistics.common.gui.timeemitter;

import org.jspecify.annotations.NullMarked;

import java.util.regex.Pattern;

/** Converts editor notation only. Stored hours always start at zero, also for a twelve-hour cycle. */
@NullMarked
enum ClockNotation {

    AM,
    PM,
    BOTH;

    private static final Pattern CLOCK = Pattern.compile("(?<![0-9:])([0-9]{1,2})(:[0-9]{2}(?::[0-9]{2})?)(?:\\s*(AM|PM))?", Pattern.CASE_INSENSITIVE);

    ClockNotation next() {
        return switch (this) {
            case AM -> PM;
            case PM -> BOTH;
            case BOTH -> AM;
        };
    }

    static ClockNotation forText(String text, boolean twice) {
        if (twice) return BOTH;
        var token = CLOCK.matcher(text);
        return token.find() && Integer.parseInt(token.group(1)) >= 12 ? PM : AM;
    }

    record Input(String text, boolean twice) {}

    Input read(String text, boolean twelve) {
        if (!twelve) {
            boolean repeat = text.startsWith("2x ");
            return new Input(repeat ? text.substring(3) : text, repeat);
        }
        var token = CLOCK.matcher(text);
        var result = new StringBuilder();
        boolean repeat = this == BOTH;
        while (token.find()) {
            int hour = Integer.parseInt(token.group(1));
            if (hour < 1 || hour > 12) throw new IllegalArgumentException("hour");
            String suffix = token.group(3);
            if (suffix != null) repeat = false;
            boolean pm = suffix == null ? this == PM : suffix.equalsIgnoreCase("PM");
            token.appendReplacement(result, digits(hour % 12 + (pm ? 12 : 0)) + token.group(2));
        }
        return new Input(token.appendTail(result).toString(), repeat);
    }

    String display(String canonical) {
        return CLOCK.matcher(canonical).replaceAll(token -> {
            int hour = Integer.parseInt(token.group(1));
            boolean pm = hour >= 12;
            String suffix = this == BOTH || pm == (this == PM) ? "" : pm ? " PM" : " AM";
            return digits((hour + 11) % 12 + 1) + token.group(2) + suffix;
        });
    }

    private static String digits(int value) {
        return value < 10 ? "0" + value : Integer.toString(value);
    }
}
