package com.fish_dan_.data_energistics.client.hud.weapon_platform.rendering;

import com.fish_dan_.data_energistics.common.weapon.platform.combat.GrenadeTrajectory;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.GunSnapshot;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import org.jspecify.annotations.Nullable;

/** World-space prediction for one active gun. Projection follows the camera independently of snapshot updates. */
record TacticalGunGuide(String marker, Vec3 origin, Vec3 laserEnd, ObjectList<Vec3> trajectory, @Nullable Vec3 impact) {

    @Nullable
    static TacticalGunGuide predict(LocalPlayer player, GunSnapshot gun, boolean laser, boolean trajectory, boolean impact) {
        boolean grenade = gun.form() == GunForm.GRENADE;
        if (!laser && !impact && !grenade) return null;
        var level = player.clientLevel;
        var flight = level.getEntity(gun.flight());
        Vec3 origin = flight == null ? gun.origin() : flight.getBoundingBox().getCenter();
        Vec3 destination = gun.destination();
        Vec3 end = destination;
        if (laser || !grenade) {
            var hit = level.clip(new ClipContext(origin, destination, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.MISS) end = hit.getLocation();
        }
        String marker = TacticalGunMarkers.marker(gun.slot());
        if (!grenade || !trajectory && !impact) return new TacticalGunGuide(marker, origin, end, ObjectLists.emptyList(), end);

        var target = level.getEntity(gun.target());
        AABB predicted = null;
        if (target != null) {
            var bounds = target.getBoundingBox();
            predicted = bounds.move(destination.subtract(bounds.getCenter())).inflate(0.15);
        }
        var arc = GrenadeTrajectory.aimed(origin, destination);
        double duration = arc.targetTick() + 20;
        int samples = Math.min(128, (int) Math.ceil(duration));
        ObjectList<Vec3> points = trajectory ? new ObjectArrayList<>(samples + 1) : ObjectLists.emptyList();
        Vec3 from = origin;
        if (trajectory) points.add(origin);
        Vec3 collision = null;
        for (int step = 1; step <= samples; step++) {
            Vec3 to = arc.position(duration * step / samples);
            if (!level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(to.x), SectionPos.blockToSectionCoord(to.z))) break;
            var block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (block.getType() != HitResult.Type.MISS) collision = block.getLocation();
            if (predicted != null) collision = predicted.clip(from, collision == null ? to : collision).orElse(collision);
            if (trajectory) points.add(collision == null ? to : collision);
            if (collision != null) break;
            from = to;
        }
        return new TacticalGunGuide(marker, origin, end, points, collision);
    }
}
