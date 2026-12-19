package com.fish_dan_.data_energistics.client.weapon.platform;

import com.fish_dan_.data_energistics.client.weapon.platform.animation.DronePose;
import com.fish_dan_.data_energistics.client.weapon.platform.model.DroneAssembly;
import com.fish_dan_.data_energistics.common.weapon.platform.flight.FloatingGunFlight;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.data.ModelData;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.NullMarked;

/** Renderers are rebuilt with the atlas. Keep the static OBJ faces for exactly that lifetime. */
@NullMarked
public final class FloatingGunRenderer extends EntityRenderer<FloatingGunFlight> {

    private static final RenderType RENDER_TYPE = RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS);
    private final ItemRenderer itemRenderer;
    private final Reference2ObjectOpenHashMap<ModelResourceLocation, ObjectList<BakedQuad>> parts = new Reference2ObjectOpenHashMap<>(DroneAssembly.PARTS.size());

    public FloatingGunRenderer(EntityRendererProvider.Context context) {
        super(context);
        itemRenderer = context.getItemRenderer();
        var models = context.getModelManager();
        var random = RandomSource.create();
        var directions = Direction.values();
        for (var id : DroneAssembly.PARTS) {
            var model = models.getModel(id);
            var quads = new ObjectArrayList<BakedQuad>();
            for (var side : directions) {
                random.setSeed(42);
                quads.addAll(model.getQuads(null, side, random, ModelData.EMPTY, null));
            }
            random.setSeed(42);
            quads.addAll(model.getQuads(null, null, random, ModelData.EMPTY, null));
            parts.put(id, quads);
        }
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
        assembly.pose(poses, pose, part -> itemRenderer.renderQuadList(poses, consumer, parts.get(part),
                ItemStack.EMPTY, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY));
        poses.popPose();
        super.render(entity, yaw, partialTick, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(FloatingGunFlight entity) {
        return DroneAssembly.forForm(entity.form()).airframe().getTexture();
    }
}
