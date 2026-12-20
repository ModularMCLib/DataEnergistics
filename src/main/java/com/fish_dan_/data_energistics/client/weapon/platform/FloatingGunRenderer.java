package com.fish_dan_.data_energistics.client.weapon.platform;

import com.fish_dan_.data_energistics.client.weapon.platform.animation.DronePose;
import com.fish_dan_.data_energistics.client.weapon.platform.model.DroneAssembly;
import com.fish_dan_.data_energistics.common.weapon.platform.flight.FloatingGunFlight;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.jspecify.annotations.NullMarked;

/** Place the articulated drone in entity space and draw the posed parts. */
@NullMarked
public final class FloatingGunRenderer extends EntityRenderer<FloatingGunFlight> {

    private static final RenderType RENDER_TYPE = RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS);
    private final DronePartRenderer parts;

    public FloatingGunRenderer(EntityRendererProvider.Context context) {
        super(context);
        parts = new DronePartRenderer(context, DroneAssembly.PARTS);
    }

    @Override
    public void render(FloatingGunFlight entity, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        var assembly = DroneAssembly.forForm(entity.form());
        var pose = DronePose.sample(entity, yaw, partialTick);
        var consumer = buffers.getBuffer(RENDER_TYPE);
        double age = entity.tickCount + (double) partialTick;
        poses.pushPose();
        poses.translate(0, entity.getBbHeight() / 2 + Math.sin(age * .08 + entity.getId()) * .025, 0);
        poses.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        poses.scale(.65f, .65f, .65f);
        poses.mulPose(Axis.XP.rotationDegrees(pose.flight().bodyPitch()));
        poses.mulPose(Axis.ZP.rotationDegrees(pose.flight().bodyRoll()));
        poses.translate(-.5, -.5, -.5);
        assembly.pose(poses, pose, part -> parts.render(part, poses, consumer));
        poses.popPose();
        super.render(entity, yaw, partialTick, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(FloatingGunFlight entity) {
        return DroneAssembly.forForm(entity.form()).airframe().getTexture();
    }
}
