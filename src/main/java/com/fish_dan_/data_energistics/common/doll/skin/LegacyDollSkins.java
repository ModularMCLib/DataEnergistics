package com.fish_dan_.data_energistics.common.doll.skin;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;

import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/** Stable references for the textures already present on old items and blocks. */
public final class LegacyDollSkins {

    private static final Object2ObjectOpenHashMap<UUID, ResourceLocation> TEXTURES = new Object2ObjectOpenHashMap<>();
    private static final DollAppearance[] FISH = new DollAppearance[6];
    private static final DollAppearance QIUYE = register("qiuye_fumo", false);
    private static final DollAppearance TED = register("tedxenon", true);

    static {
        for (int variant = 0; variant < FISH.length; variant++) {
            FISH[variant] = register("fish_dan_" + variant, true);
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

    public static @Nullable ResourceLocation texture(UUID id) {
        return TEXTURES.get(id);
    }

    private static DollAppearance register(String path, boolean slim) {
        ResourceLocation texture = Data_Energistics.id("textures/block/fufu/" + path + ".png");
        UUID id = UUID.nameUUIDFromBytes(texture.toString().getBytes(StandardCharsets.UTF_8));
        TEXTURES.put(id, texture);
        return new DollAppearance(Optional.of(id), slim);
    }
}
