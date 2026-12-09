package com.fish_dan_.data_energistics.core.mixins.normal.appeng.client.render.tesr;

import com.fish_dan_.data_energistics.client.model.ClientModelRegistrar;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodAccess;
import com.fish_dan_.data_energistics.integration.ae.ae2.crank.CrankRodGeometry;

import appeng.blockentity.misc.CrankBlockEntity;
import appeng.client.render.tesr.CrankRenderer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CrankRenderer.class, remap = false)
public abstract class CrankRendererMixin implements BlockEntityRenderer<CrankBlockEntity> {

    @Unique
    private static final String DE_CRANK_RENDER = "render(Lappeng/blockentity/misc/CrankBlockEntity;F" + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V";

    @Shadow
    @Final
    private BlockRenderDispatcher blockRenderer;
    @Shadow
    @Final
    private ModelManager modelManager;

    @ModifyExpressionValue(method = DE_CRANK_RENDER,
                           at = @At(value = "INVOKE", target = "Lappeng/blockentity/misc/CrankBlockEntity;getVisibleRotation()F"))
    private float de$renderWorkAngle(float nativeRotation, CrankBlockEntity crank, float frame) {
        var access = (CrankRodAccess) crank;
        float work = access.workAngle(frame);
        if (access.rodCount() == 0 && work == 0) return nativeRotation;
        return -Mth.RAD_TO_DEG * (access.nativeAngle(frame) + work);
    }

    @Inject(method = DE_CRANK_RENDER, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void de$drawRods(CrankBlockEntity crank, float tick, PoseStack stack, MultiBufferSource buffers, int light,
                             int overlay, CallbackInfo ci) {
        int count = ((CrankRodAccess) crank).rodCount();
        if (count == 0) return;
        var model = modelManager.getModel(ClientModelRegistrar.CRANK_ROD);
        var state = crank.getBlockState();
        var pos = crank.getBlockPos();
        var buffer = buffers.getBuffer(RenderType.cutout());
        var random = RandomSource.create();

        stack.pushPose();
        stack.translate(1, CrankRodGeometry.OFFSET_Y, CrankRodGeometry.OFFSET_Z);
        for (int index = 0; index < count; index++) {
            blockRenderer.getModelRenderer().tesselateWithAO(crank.getLevel(), model, state, pos, stack,
                    buffer, false, random, state.getSeed(pos), overlay, ModelData.EMPTY, RenderType.cutout());
            stack.translate(1, 0, 0);
        }
        stack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CrankBlockEntity crank) {
        int rods = ((CrankRodAccess) crank).rodCount();
        return new AABB(crank.getBlockPos()).inflate(rods, 0, rods);
    }
}
