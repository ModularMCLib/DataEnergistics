package com.fish_dan_.data_energistics.common.doll.skin;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;

import net.minecraft.resources.ResourceLocation;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/** Stable references for the textures already present on old items and blocks. */
public final class LegacyDollSkins {

    private static final DollAppearance[] FISH = new DollAppearance[6];
    private static final DollAppearance QIUYE = legacy("qiuye_fumo", false);
    private static final DollAppearance TED = legacy("tedxenon", true);

    static {
        for (int variant = 0; variant < FISH.length; variant++) {
            FISH[variant] = legacy("fish_dan_" + variant, true);
        }
    }

    private LegacyDollSkins() {}

    public static DollAppearance appearance(ResourceLocation oldId, int variant) {
        if (!oldId.getNamespace().equals(Data_Energistics.MOD_ID)) return DollAppearance.DEFAULT;
        return switch (oldId.getPath()) {
            case "fish_dan_" -> FISH[variant];
            case "qiuyeqaq2024" -> QIUYE;
            case "tedxenon" -> TED;
            default -> DollAppearance.DEFAULT;
        };
    }

    private static DollAppearance legacy(String path, boolean slim) {
        ResourceLocation texture = Data_Energistics.id("textures/block/fufu/" + path + ".png");
        UUID id = UUID.nameUUIDFromBytes(texture.toString().getBytes(StandardCharsets.UTF_8));
        return new DollAppearance(Optional.of(DollPresetLibrary.currentId(id)), slim);
    }
}
