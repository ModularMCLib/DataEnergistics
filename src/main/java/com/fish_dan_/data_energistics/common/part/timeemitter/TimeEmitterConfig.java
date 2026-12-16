package com.fish_dan_.data_energistics.common.part.timeemitter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record TimeEmitterConfig(TimeEmitterMode mode, TimeEmitterSettings ticks, TimeEmitterSettings game,
                                TimeEmitterSettings real) {

    private static final Codec<TimeEmitterMode> MODE = Codec.STRING.comapFlatMap(name -> {
        try {
            return DataResult.success(TimeEmitterMode.valueOf(name));
        } catch (IllegalArgumentException invalid) {
            return DataResult.error(() -> "Unknown time emitter mode: " + name);
        }
    }, TimeEmitterMode::name);

    public static final Codec<TimeEmitterConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MODE.fieldOf("mode").forGetter(TimeEmitterConfig::mode),
            TimeEmitterSettings.codec(TimeEmitterMode.TICKS).fieldOf("ticks").forGetter(TimeEmitterConfig::ticks),
            TimeEmitterSettings.codec(TimeEmitterMode.GAME).fieldOf("game").forGetter(TimeEmitterConfig::game),
            TimeEmitterSettings.codec(TimeEmitterMode.REAL).fieldOf("real").forGetter(TimeEmitterConfig::real))
            .apply(instance, TimeEmitterConfig::new));

    public static final TimeEmitterConfig INITIAL = new TimeEmitterConfig(TimeEmitterMode.TICKS,
            TimeEmitterSettings.parse(TimeEmitterMode.TICKS, "", 100, 20),
            TimeEmitterSettings.parse(TimeEmitterMode.GAME, "08:00~18:00", 100, 20),
            TimeEmitterSettings.parse(TimeEmitterMode.REAL, "08:00~18:00", 100, 20));

    public TimeEmitterSettings selected() {
        return switch (mode) {
            case TICKS -> ticks;
            case GAME -> game;
            case REAL -> real;
        };
    }
}
