package com.fish_dan_.data_energistics.client.render.entity;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.entity.projectile.SwordQiEntity;
import com.fish_dan_.data_energistics.common.item.powered.LightSaberColorData;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import java.util.Map;
import java.util.WeakHashMap;

public final class SwordQiRenderer extends EntityRenderer<SwordQiEntity> {

    private static final ResourceLocation TEXTURE = Data_Energistics.id("textures/entity/sword_qi.png");
    private static final float HALF_WIDTH = 0.90F;
    private static final float HALF_LENGTH = HALF_WIDTH / 3.0F;
    private final Map<SwordQiEntity, Integer> colors = new WeakHashMap<>();

    public SwordQiRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(SwordQiEntity entity, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        ItemStack weapon = entity.weapon();
        if (!weapon.isEmpty()) {
            int color = colors.computeIfAbsent(entity, wave -> bladeColor(wave, weapon));
            Vec3 motion = entity.getDeltaMovement();
            poses.pushPose();
            poses.mulPose(Axis.YP.rotation((float) Math.atan2(motion.x, motion.z)));
            poses.mulPose(Axis.XP.rotation((float) -Math.atan2(motion.y, motion.horizontalDistance())));
            // Tilt the crescent so it remains visible when seen from directly behind.
            poses.mulPose(Axis.XP.rotationDegrees(-40));
            var vertices = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE, false));
            var pose = poses.last();
            vertex(vertices, pose, -HALF_WIDTH, HALF_LENGTH, 0, 0, color);
            vertex(vertices, pose, HALF_WIDTH, HALF_LENGTH, 1, 0, color);
            vertex(vertices, pose, HALF_WIDTH, -HALF_LENGTH, 1, 1, color);
            vertex(vertices, pose, -HALF_WIDTH, -HALF_LENGTH, 0, 1, color);
            poses.popPose();
        }
        super.render(entity, yaw, partialTick, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(SwordQiEntity entity) {
        return TEXTURE;
    }

    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float z, float u, float v, int color) {
        vertices.addVertex(pose.pose(), x, 0, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    private static int bladeColor(SwordQiEntity wave, ItemStack weapon) {
        if (LightSaberColorData.isColorableLightSaber(weapon) || weapon.is(DEItems.DATA_SANCTIFIER.get())) {
            return 0xff000000 | LightSaberColorData.getBladeColor(weapon);
        }
        Minecraft minecraft = Minecraft.getInstance();
        int tint = minecraft.getItemColors().getColor(weapon, 0);
        if (tint != -1) return 0xff000000 | tint;

        var owner = wave.getOwner() instanceof LivingEntity living ? living : null;
        TextureAtlasSprite sprite = minecraft.getItemRenderer().getModel(weapon, wave.level(), owner, wave.getId())
                .getParticleIcon(ModelData.EMPTY);
        if (sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) return 0xffffffff;
        // Generated sword textures lay the blade in the upper right, away from the hilt.
        int blade = sampleColor(sprite, true);
        return blade != 0 ? blade : 0xff000000 | sampleColor(sprite, false);
    }

    private static int sampleColor(TextureAtlasSprite sprite, boolean blade) {
        int width = sprite.contents().width();
        int height = sprite.contents().height();
        long red = 0, green = 0, blue = 0, weight = 0;
        for (int y = 0; y < (blade ? height / 2 : height); y++) {
            for (int x = blade ? width / 2 : 0; x < width; x++) {
                int pixel = sprite.getPixelRGBA(0, x, y);
                int alpha = pixel >>> 24;
                red += (pixel & 255) * alpha;
                green += (pixel >>> 8 & 255) * alpha;
                blue += (pixel >>> 16 & 255) * alpha;
                weight += alpha;
            }
        }
        if (weight == 0) return 0;
        // Lift dark sword colors slightly so the projectile remains readable in dim areas.
        return 0xff000000 | (28 + (int) (red * 227 / (weight * 255))) << 16 | (28 + (int) (green * 227 / (weight * 255))) << 8 | (28 + (int) (blue * 227 / (weight * 255)));
    }
}
