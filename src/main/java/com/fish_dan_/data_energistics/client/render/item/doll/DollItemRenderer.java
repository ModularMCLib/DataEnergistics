package com.fish_dan_.data_energistics.client.render.item.doll;

import com.fish_dan_.data_energistics.client.gui.doll.skin.ClientDollSkins;
import com.fish_dan_.data_energistics.client.render.entity.doll.DollRenderer;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetLibrary;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.mojang.blaze3d.vertex.PoseStack;
import org.jspecify.annotations.Nullable;

public final class DollItemRenderer extends BlockEntityWithoutLevelRenderer {

    private @Nullable DollEntity preview;

    public DollItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var client = Minecraft.getInstance();
        var level = client.level;
        if (level == null) {
            preview = null;
            return;
        }
        if (preview == null || preview.level() != level) preview = DEEntities.DOLL.get().create(level);
        if (preview == null || !(client.getEntityRenderDispatcher().getRenderer(preview) instanceof DollRenderer renderer)) return;

        var contents = stack.get(DEDataComponents.DOLL_CONTENTS.get());
        var appearance = contents == null ? DollAppearance.DEFAULT : contents.appearance();
        ResourceLocation texture = DollRenderer.defaultTexture(appearance.slim());
        if (appearance.skin().isPresent()) {
            var id = appearance.skin().orElseThrow();
            var custom = DollPresetLibrary.getTexture(id);
            if (custom == null) custom = ClientDollSkins.getItemTexture(id);
            if (custom != null) texture = custom;
        }
        renderer.renderItem(appearance.slim(), texture, pose, buffers, light, overlay);
    }
}
