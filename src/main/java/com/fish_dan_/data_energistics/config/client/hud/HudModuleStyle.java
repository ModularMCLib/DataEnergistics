package com.fish_dan_.data_energistics.config.client.hud;

import com.fish_dan_.data_energistics.common.weapon.platform.model.HudField;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Builder;

/** Positions are viewport ratios; scale affects this module alone and background includes its own alpha. */
@Builder(toBuilder = true)
public record HudModuleStyle(double x, double y, float scale, int background, int textColor, int borderColor,
                             int borderWidth, boolean relationColors, int fields, boolean visible) {

    public static final Codec<HudModuleStyle> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0, 1).fieldOf("x").forGetter(HudModuleStyle::x),
            Codec.doubleRange(0, 1).fieldOf("y").forGetter(HudModuleStyle::y),
            Codec.floatRange(0.5f, 2).fieldOf("scale").forGetter(HudModuleStyle::scale),
            Codec.INT.fieldOf("background").forGetter(HudModuleStyle::background),
            Codec.INT.fieldOf("text_color").forGetter(HudModuleStyle::textColor),
            Codec.INT.fieldOf("border_color").forGetter(HudModuleStyle::borderColor),
            Codec.intRange(0, 4).fieldOf("border_width").forGetter(HudModuleStyle::borderWidth),
            Codec.BOOL.fieldOf("relation_colors").forGetter(HudModuleStyle::relationColors))
            .apply(instance, (x, y, scale, background, textColor, borderColor, borderWidth, relationColors) -> new HudModuleStyle(x, y, scale, background, textColor, borderColor, borderWidth, relationColors, 0, true)));

    public boolean shows(HudField field) {
        return (fields & field.flag) != 0;
    }
}
