package com.fish_dan_.data_energistics.common.part.timeemitter.expression;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class TimeExpressionParser {

    private TimeExpressionParser() {}

    public static boolean usesRealClock(String text) {
        return text.startsWith("real ") || text.startsWith("现实 ");
    }

    public static TimeExpression window(String text, boolean twice) {
        if (text.isEmpty()) return TimeExpression.ALWAYS;
        if (!text.contains("~")) throw new IllegalArgumentException("window");
        boolean real = usesRealClock(text);
        if (real || text.startsWith("game ") || text.startsWith("游戏 ")) {
            text = text.substring(text.indexOf(' ') + 1);
        }
        return parse(text, !real, twice);
    }

    public static TimeExpression parse(String input, boolean game, boolean twice) {
        String text = input.strip().replace(">=", "≥").replace("=>", "≥").replace("<=", "≤").replace("=<", "≤");
        int split = text.indexOf('~');
        if (split >= 0) {
            var from = read(text.substring(0, split).strip(), game, twice);
            var to = read(text.substring(split + 1).strip(), game, twice);
            if (from.raw != to.raw || from.value == to.value) {
                throw new IllegalArgumentException("range");
            }
            return new TimeExpression(from.raw, from.value, to.value, false);
        }
        char op = text.isEmpty() ? ' ' : text.charAt(0);
        boolean comparison = "><≥≤".indexOf(op) >= 0;
        var time = read(comparison ? text.substring(1).strip() : text, game, twice);
        int limit = time.raw ? 24000 : twice ? 43200 : 86400;
        int next = time.value + time.precision;
        return switch (op) {
            case '>' -> new TimeExpression(time.raw, next, limit, false);
            case '≥' -> new TimeExpression(time.raw, time.value, limit, false);
            case '<' -> new TimeExpression(time.raw, 0, time.value, false);
            case '≤' -> new TimeExpression(time.raw, 0, next, false);
            default -> new TimeExpression(time.raw, time.value, next, true);
        };
    }

    private record Time(boolean raw, int value, int precision) {}

    private static Time read(String text, boolean game, boolean twice) {
        if (game && text.length() <= 5 && !text.contains(":")) {
            return new Time(true, number(text, 0, text.length(), 24000), 1);
        }
        boolean seconds = !game && text.length() == 8;
        if ((!seconds && text.length() != 5) || text.charAt(2) != ':' || seconds && text.charAt(5) != ':') {
            throw new IllegalArgumentException("syntax");
        }
        int value = number(text, 0, 2, twice ? 12 : 24) * 3600 + number(text, 3, 5, 60) * 60;
        return new Time(false, seconds ? value + number(text, 6, 8, 60) : value, seconds ? 1 : 60);
    }

    private static int number(String text, int from, int to, int limit) {
        if (from == to) throw new IllegalArgumentException("syntax");
        int value = 0;
        for (int i = from; i < to; i++) {
            int digit = text.charAt(i) - '0';
            if (digit < 0 || digit > 9) throw new IllegalArgumentException("syntax");
            value = value * 10 + digit;
        }
        if (value >= limit) throw new IllegalArgumentException("time");
        return value;
    }
}
