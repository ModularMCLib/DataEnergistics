package com.fish_dan_.data_energistics.client.key;

import com.fish_dan_.data_energistics.integration.magic.astral.AstralSorceryKey;
import com.fish_dan_.data_energistics.integration.magic.astral.AstralSorceryKeyType;

import appeng.api.client.AEKeyRendering;

/** Client-side Astral Sorcery key renderer kept behind the optional-mod class boundary. */
public final class AstralSorceryKeyRenderers {

    private AstralSorceryKeyRenderers() {}

    public static void register() {
        AEKeyRendering.register(AstralSorceryKeyType.TYPE, AstralSorceryKey.class, new AstralSorceryKeyRenderer());
    }
}
