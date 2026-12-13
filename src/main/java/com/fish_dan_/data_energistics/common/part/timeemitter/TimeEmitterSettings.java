package com.fish_dan_.data_energistics.common.part.timeemitter;

import com.fish_dan_.data_energistics.common.part.timeemitter.expression.TimeExpression;
import com.fish_dan_.data_energistics.common.part.timeemitter.expression.TimeExpressionParser;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record TimeEmitterSettings(String text, int period, int width, TimeExpression condition) {

    public static TimeEmitterSettings parse(TimeEmitterMode mode, String text, int period, int width) {
        if (text.length() > 32 || mode == TimeEmitterMode.TICKS && !text.isEmpty()) {
            throw new IllegalArgumentException("syntax");
        }
        var condition = mode == TimeEmitterMode.TICKS ? TimeExpression.ALWAYS :
                TimeExpressionParser.parse(text, mode == TimeEmitterMode.GAME);
        if (period <= 0 || width <= 0) throw new IllegalArgumentException("positive");
        if (!condition.point() && width >= period) throw new IllegalArgumentException("period_error");
        return new TimeEmitterSettings(text, period, width, condition);
    }

    private record Input(String text, int period, int width) {

        static final Codec<Input> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("condition").forGetter(Input::text),
                Codec.INT.fieldOf("period").forGetter(Input::period),
                Codec.INT.fieldOf("width").forGetter(Input::width)).apply(instance, Input::new));
    }

    public static Codec<TimeEmitterSettings> codec(TimeEmitterMode mode) {
        return Input.CODEC.comapFlatMap(input -> {
            try {
                return DataResult.success(parse(mode, input.text, input.period, input.width));
            } catch (IllegalArgumentException invalid) {
                return DataResult.error(invalid::getMessage);
            }
        }, settings -> new Input(settings.text, settings.period, settings.width));
    }
}
