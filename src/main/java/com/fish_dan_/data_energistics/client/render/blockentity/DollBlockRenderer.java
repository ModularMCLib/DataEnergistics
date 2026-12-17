package com.fish_dan_.data_energistics.client.render.blockentity;

import com.fish_dan_.data_energistics.client.gui.doll.skin.ClientDollSkins;
import com.fish_dan_.data_energistics.client.render.entity.doll.DollRenderer;
import com.fish_dan_.data_energistics.common.block.decor.DollBlock;
import com.fish_dan_.data_energistics.common.blockentity.decor.DollBlockEntity;
import com.fish_dan_.data_energistics.common.data.DEBlocks;
import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetLibrary;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;

import com.mojang.blaze3d.vertex.PoseStack;
import org.jspecify.annotations.Nullable;

public final class DollBlockRenderer implements BlockEntityRenderer<DollBlockEntity> {

    private final EntityRenderDispatcher entityRenderer;
    private @Nullable DollEntity preview;

    public DollBlockRenderer(BlockEntityRendererProvider.Context context) {
        entityRenderer = context.getEntityRenderer();
    }

    @Override
    public void render(DollBlockEntity doll, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = doll.getBlockState();
        var level = doll.getLevel();
        if (!state.is(DEBlocks.DOLL.get()) || level == null) return;
        if (preview == null || preview.level() != level) preview = DEEntities.DOLL.get().create(level);
        if (preview == null) return;
        if (!(entityRenderer.getRenderer(preview) instanceof DollRenderer renderer)) return;

        var view = doll.getDollView();
        view.appearance().skin().ifPresent(id -> {
            if (DollPresetLibrary.getVariant(id) == null) ClientDollSkins.getBlockTexture(id, doll.getBlockPos());
        });
        preview.preview(view, view.appearance(), doll.getDollInventory());
        float yaw = state.getValue(DollBlock.FACING).toYRot();
        preview.yBodyRotO = preview.yBodyRot = yaw;
        preview.yHeadRotO = preview.yHeadRot = yaw;

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        renderer.renderPlaced(preview, yaw, partialTick, pose, buffers, light);
        pose.popPose();
    }
}
