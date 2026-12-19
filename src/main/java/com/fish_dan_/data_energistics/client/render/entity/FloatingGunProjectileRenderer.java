package com.fish_dan_.data_energistics.client.render.entity;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.key.AeKeyRenderers;
import com.fish_dan_.data_energistics.client.weapon.platform.DronePartRenderer;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunAmmunition;
import com.fish_dan_.data_energistics.common.weapon.platform.projectile.FloatingGunProjectile;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.joml.Matrix4f;
import org.jspecify.annotations.NullMarked;

/** The projectile shape and ammunition independently select the core model. */
@NullMarked
public final class FloatingGunProjectileRenderer extends EntityRenderer<FloatingGunProjectile> {

    private static final ResourceLocation TEXTURE = Data_Energistics.id("textures/entity/floating_gun_projectile.png");
    private static final RenderType CORE = RenderType.entityTranslucentEmissive(InventoryMenu.BLOCK_ATLAS);
    private static final ObjectList<ModelResourceLocation> PARTS = new ObjectArrayList<>();

    static {
        for (var shape : Shape.values()) PARTS.addAll(shape.models);
    }

    private final DronePartRenderer parts;

    public static void registerModels(ModelEvent.RegisterAdditional event) {
        PARTS.forEach(event::register);
    }

    public FloatingGunProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        parts = new DronePartRenderer(context, PARTS);
    }

    @Override
    public void render(FloatingGunProjectile entity, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        var ammo = entity.ammunition();
        switch (entity.form()) {
            case SNIPER -> beam(poses, buffers.getBuffer(RenderType.lightning()), entity.beam(), ammo);
            case PLASMA, GRENADE -> core(poses, buffers, entity.getDeltaMovement(), Shape.ORB, ammo);
            case NORMAL, MEDICAL -> core(poses, buffers, entity.getDeltaMovement(), Shape.BOLT, ammo);
        }
        super.render(entity, yaw, partialTick, poses, buffers, light);
    }

    private void core(PoseStack poses, MultiBufferSource buffers, Vec3 direction, Shape shape, GunAmmunition ammo) {
        poses.pushPose();
        poses.mulPose(Axis.YP.rotation((float) Math.atan2(direction.x, direction.z)));
        poses.mulPose(Axis.XP.rotation((float) -Math.atan2(direction.y, direction.horizontalDistance())));
        poses.translate(-.5, -.5, -.5);
        parts.render(shape.models.get(ammo.ordinal()), poses, buffers.getBuffer(CORE));
        poses.popPose();
    }

    private static void beam(PoseStack poses, VertexConsumer vertices, Vec3 direction, GunAmmunition ammo) {
        int color = ammo.key == null ? ammo.color : AeKeyRenderers.ammunitionColor(ammo.key);
        var axis = direction.normalize();
        var side = axis.cross(Math.abs(axis.y) < .95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize();
        var up = axis.cross(side);
        // Local Z spans the shot. Both shells reuse the same orientation and their precomputed octagons.
        var matrix = new Matrix4f((float) side.x, (float) side.y, (float) side.z, 0,
                (float) up.x, (float) up.y, (float) up.z, 0,
                (float) direction.x, (float) direction.y, (float) direction.z, 0,
                0, 0, 0, 1);
        poses.last().pose().mul(matrix, matrix);
        BeamShell.GLOW.draw(vertices, matrix, color);
        BeamShell.CORE.draw(vertices, matrix, color);
    }

    @Override
    public ResourceLocation getTextureLocation(FloatingGunProjectile entity) {
        return TEXTURE;
    }

    private enum Shape {

        BOLT("weapon_platform/ammunition/bolt_"),
        ORB("weapon_platform/ammunition/orb_");

        private final ObjectList<ModelResourceLocation> models = new ObjectArrayList<>(GunAmmunition.ALL.size());

        Shape(String prefix) {
            for (var ammo : GunAmmunition.ALL) models.add(ModelResourceLocation.standalone(ammo.id.withPrefix(prefix)));
        }
    }

    private enum BeamShell {

        GLOW(.14, 0x60000000),
        CORE(.045, 0xff000000);

        private final Vec2[] ring = new Vec2[8];
        private final int alpha;

        BeamShell(double radius, int alpha) {
            this.alpha = alpha;
            for (int i = 0; i < ring.length; i++) {
                double angle = i * Math.TAU / ring.length;
                ring[i] = new Vec2((float) (Math.cos(angle) * radius), (float) (Math.sin(angle) * radius));
            }
        }

        private void draw(VertexConsumer vertices, Matrix4f matrix, int color) {
            int shade = alpha | color;
            var previous = ring[ring.length - 1];
            for (var point : ring) {
                vertices.addVertex(matrix, previous.x, previous.y, 0).setColor(shade);
                vertices.addVertex(matrix, point.x, point.y, 0).setColor(shade);
                vertices.addVertex(matrix, point.x, point.y, 1).setColor(shade);
                vertices.addVertex(matrix, previous.x, previous.y, 1).setColor(shade);
                previous = point;
            }
        }
    }
}
