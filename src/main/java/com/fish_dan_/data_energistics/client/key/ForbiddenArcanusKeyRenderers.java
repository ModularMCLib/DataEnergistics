package com.fish_dan_.data_energistics.client.key;

import com.fish_dan_.data_energistics.integration.magic.forbiddenarcanus.digitalsupply.ForbiddenArcanusEssenceKey;
import com.fish_dan_.data_energistics.integration.magic.forbiddenarcanus.digitalsupply.ForbiddenArcanusEssenceKeyType;

import appeng.api.client.AEKeyRendering;

import net.minecraft.client.Minecraft;

/** Client renderer registration kept behind Forbidden Arcanus' optional class boundary. */
public final class ForbiddenArcanusKeyRenderers {

    private ForbiddenArcanusKeyRenderers() {}

    public static void register() {
        AEKeyRendering.register(ForbiddenArcanusEssenceKeyType.TYPE, ForbiddenArcanusEssenceKey.class,
                new SpriteKeyRenderer<>(key -> Minecraft.getInstance().getGuiSprites()
                        .getSprite(key.getEssenceType().getSpriteLocation())));
    }
}
