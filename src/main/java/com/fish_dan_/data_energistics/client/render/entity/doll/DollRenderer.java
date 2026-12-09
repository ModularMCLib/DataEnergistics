package com.fish_dan_.data_energistics.client.render.entity.doll;

import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import com.mojang.blaze3d.vertex.PoseStack;

public final class DollRenderer extends MobRenderer<DollEntity, DollRenderer.Model> {

    private static final ResourceLocation DEFAULT_TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    public DollRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.PLAYER_SLIM), true), 0.19F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Override
    public ResourceLocation getTextureLocation(DollEntity doll) {
        return DEFAULT_TEXTURE;
    }

    @Override
    protected void scale(DollEntity doll, PoseStack pose, float tick) {
        pose.scale(0.48F, 0.48F, 0.48F);
    }

    static final class Model extends PlayerModel<DollEntity> {

        private Model(ModelPart root, boolean slim) {
            super(root, slim);
        }

        @Override
        public void setupAnim(DollEntity doll, float step, float movement, float age, float yaw, float pitch) {
            super.setupAnim(doll, step, movement, age, yaw, pitch);
            head.xScale = head.yScale = head.zScale = 1.45F;
            if (!doll.active()) {
                float sit = -Mth.HALF_PI;
                rightLeg.xRot = sit;
                leftLeg.xRot = sit;
                rightLeg.y += 7;
                leftLeg.y += 7;
                body.y = 6;
                head.y = 6;
                rightArm.y += 6;
                leftArm.y += 6;
                rightArm.xRot = -0.18F;
                leftArm.xRot = -0.18F;
            } else {
                body.y = 0;
                head.y = 0;
            }

            hat.copyFrom(head);
            jacket.copyFrom(body);
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            leftPants.copyFrom(leftLeg);
        }

        @Override
        public void prepareMobModel(DollEntity doll, float step, float movement, float tick) {
            rightLeg.resetPose();
            leftLeg.resetPose();
            rightArm.resetPose();
            leftArm.resetPose();
            super.prepareMobModel(doll, step, movement, tick);
        }
    }
}
