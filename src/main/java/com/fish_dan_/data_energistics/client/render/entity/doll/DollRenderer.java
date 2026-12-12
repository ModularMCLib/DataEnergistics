package com.fish_dan_.data_energistics.client.render.entity.doll;

import com.fish_dan_.data_energistics.client.gui.doll.skin.ClientDollSkins;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetLibrary;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import com.mojang.blaze3d.vertex.PoseStack;

public final class DollRenderer extends MobRenderer<DollEntity, DollRenderer.Model> {

    private static final ResourceLocation STEVE = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");
    private static final ResourceLocation ALEX = ResourceLocation.withDefaultNamespace("textures/entity/player/slim/alex.png");
    private final Model wide;
    private final Model slim;
    private final Model placedWide;
    private final Model placedSlim;

    public DollRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.PLAYER), false, false), 0.19F);
        wide = model;
        slim = new Model(context.bakeLayer(ModelLayers.PLAYER_SLIM), true, false);
        placedWide = new Model(context.bakeLayer(ModelLayers.PLAYER), false, true);
        placedSlim = new Model(context.bakeLayer(ModelLayers.PLAYER_SLIM), true, true);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Override
    public ResourceLocation getTextureLocation(DollEntity doll) {
        var appearance = doll.appearance();
        var skin = appearance.skin();
        if (skin.isPresent()) {
            var id = skin.orElseThrow();
            ResourceLocation texture = DollPresetLibrary.texture(id);
            if (texture != null) return texture;
            texture = ClientDollSkins.texture(id, doll.isAddedToLevel() ? doll.getId() : -1);
            if (texture != null) return texture;
        }
        return defaultTexture(appearance.slim());
    }

    public static ResourceLocation defaultTexture(boolean slim) {
        return slim ? ALEX : STEVE;
    }

    @Override
    public void render(DollEntity doll, float yaw, float tick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!doll.isAddedToLevel() && !doll.active()) {
            renderPlaced(doll, yaw, tick, pose, buffers, light);
            return;
        }
        model = doll.appearance().slim() ? slim : wide;
        super.render(doll, yaw, tick, pose, buffers, light);
    }

    public void renderPlaced(DollEntity doll, float yaw, float tick, PoseStack pose, MultiBufferSource buffers, int light) {
        Model previous = model;
        model = doll.appearance().slim() ? placedSlim : placedWide;
        try {
            super.render(doll, yaw, tick, pose, buffers, light);
        } finally {
            model = previous;
        }
    }

    public void renderItem(boolean slim, ResourceLocation texture, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Model seated = slim ? placedSlim : placedWide;
        seated.young = false;
        seated.posePlacedDoll();
        seated.head.setRotation(0, 0, 0);
        seated.copyOuterLayers();
        pose.pushPose();
        try {
            pose.translate(0.5F, 0, 0.5F);
            pose.scale(-0.5F, -0.5F, 0.5F);
            pose.translate(0, -1.501F, 0);
            seated.renderToBuffer(pose, buffers.getBuffer(seated.renderType(texture)), light, overlay);
        } finally {
            pose.popPose();
        }
    }

    @Override
    protected void scale(DollEntity doll, PoseStack pose, float tick) {
        float scale = model.placed ? 0.5F : 0.48F;
        pose.scale(scale, scale, scale);
    }

    static final class Model extends PlayerModel<DollEntity> {

        private static final float LIMB_ANGLE = Mth.PI / 8;
        private final boolean placed;

        private Model(ModelPart root, boolean slim, boolean placed) {
            super(root, slim);
            this.placed = placed;
        }

        @Override
        public void setupAnim(DollEntity doll, float step, float movement, float age, float yaw, float pitch) {
            super.setupAnim(doll, step, movement, age, yaw, pitch);
            head.xScale = head.yScale = head.zScale = 1.45F;
            if (placed) {
                posePlacedDoll();
            } else if (!doll.active()) {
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
                if (doll.pushingCrank()) {
                    rightArm.xRot = -1.25F;
                    leftArm.xRot = -1.25F;
                    rightArm.yRot = -0.12F;
                    leftArm.yRot = 0.12F;
                }
            }

            copyOuterLayers();
        }

        private void copyOuterLayers() {
            hat.copyFrom(head);
            if (placed) {
                // The reference model has a close-fitting outer head layer.
                hat.xScale = hat.yScale = hat.zScale = 1.71F;
                hat.y = 11.7F;
            }
            jacket.copyFrom(body);
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
            rightPants.copyFrom(rightLeg);
            leftPants.copyFrom(leftLeg);
        }

        private void posePlacedDoll() {
            // At half scale, the fish_dan_0 model places the torso and head over Z=11.
            // The player mesh's head and body share the pivot at the top of the seated torso.
            head.setPos(0, 12, 6);
            head.xScale = head.yScale = head.zScale = 1.825F;
            body.setPos(0, 12, 6);
            body.xScale = 1.2F;
            body.zScale = 1.4F;

            leftArm.setPos(4.8F, 14, 6);
            rightArm.setPos(-4.8F, 14, 6);
            leftArm.setRotation(0, 0, -LIMB_ANGLE);
            rightArm.setRotation(0, 0, LIMB_ANGLE);

            leftLeg.setPos(1.1F, 22, 4.2F);
            rightLeg.setPos(-1.1F, 22, 4.2F);
            leftLeg.setRotation(-Mth.HALF_PI, -LIMB_ANGLE, 0);
            rightLeg.setRotation(-Mth.HALF_PI, LIMB_ANGLE, 0);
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
