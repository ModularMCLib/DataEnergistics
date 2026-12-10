package com.fish_dan_.data_energistics.client.render.blockentity;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.block.machine.WoodenCrankBlock;
import com.fish_dan_.data_energistics.common.blockentity.machine.WoodenCrankBlockEntity;

import appeng.api.orientation.BlockOrientation;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.model.data.ModelData;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

public final class WoodenCrankRenderer implements BlockEntityRenderer<WoodenCrankBlockEntity> {

    public static final ModelResourceLocation BASE = ModelResourceLocation.standalone(Data_Energistics.id("block/wooden_crank_base"));
    public static final ModelResourceLocation HANDLE = ModelResourceLocation.standalone(Data_Energistics.id("block/wooden_crank_handle"));
    private final BlockRenderDispatcher blocks;

    public WoodenCrankRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(WoodenCrankBlockEntity crank, float frame, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var random = RandomSource.create();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(WoodenCrankBlock.modelRotation(BlockOrientation.get(crank)));
        pose.translate(-0.5, -0.5, -0.5);
        draw(crank, BASE, pose, buffers, random, overlay);

        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotation(crank.angle(frame)));
        pose.translate(-0.5, -0.5, -0.5);
        draw(crank, HANDLE, pose, buffers, random, overlay);
        pose.popPose();
    }

    private void draw(WoodenCrankBlockEntity crank, ModelResourceLocation id, PoseStack pose, MultiBufferSource buffers,
                      RandomSource random, int overlay) {
        var model = blocks.getBlockModelShaper().getModelManager().getModel(id);
        var state = crank.getBlockState();
        var pos = crank.getBlockPos();
        var type = RenderType.cutout();
        blocks.getModelRenderer().tesselateWithAO(crank.getLevel(), model, state, pos, pose, buffers.getBuffer(type),
                false, random, state.getSeed(pos), overlay, ModelData.EMPTY, type);
    }
}
