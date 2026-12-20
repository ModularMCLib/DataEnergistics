package com.fish_dan_.data_energistics.common.weapon.platform.flight;

import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Loaded-space collision checks for the drone's entire bounding box, independent of route selection. */
public final class FlightClearance {

    private FlightClearance() {}

    public static boolean canOccupy(FloatingGunFlight gun, Vec3 point) {
        AABB box = bounds(gun, point);
        return loaded(gun.level(), box) && !gun.level().getBlockCollisions(gun, box).iterator().hasNext();
    }

    public static boolean clear(FloatingGunFlight gun, Vec3 from, Vec3 to) {
        double halfWidth = gun.getBbWidth() / 2, halfHeight = gun.getBbHeight() / 2;
        int steps = Math.max(1, (int) Math.ceil(from.distanceTo(to)));
        Vec3 start = from;
        for (int step = 1; step <= steps; step++) {
            Vec3 end = step == steps ? to : from.lerp(to, (double) step / steps);
            AABB box = bounds(gun, start).expandTowards(end.subtract(start));
            if (!loaded(gun.level(), box)) return false;
            for (var shape : gun.level().getBlockCollisions(gun, box)) for (var obstacle : shape.toAabbs()) {
                var expanded = obstacle.inflate(halfWidth, halfHeight, halfWidth);
                if (expanded.contains(start) || expanded.contains(end) || expanded.clip(start, end).isPresent()) return false;
            }
            start = end;
        }
        return true;
    }

    private static AABB bounds(FloatingGunFlight gun, Vec3 center) {
        return AABB.ofSize(center, gun.getBbWidth(), gun.getBbHeight(), gun.getBbWidth());
    }

    private static boolean loaded(Level level, AABB box) {
        if (box.minY < level.getMinBuildHeight() || box.maxY > level.getMaxBuildHeight() ||
                !level.getWorldBorder().isWithinBounds(box))
            return false;
        int maxX = SectionPos.blockToSectionCoord(box.maxX), maxZ = SectionPos.blockToSectionCoord(box.maxZ);
        for (int x = SectionPos.blockToSectionCoord(box.minX); x <= maxX; x++)
            for (int z = SectionPos.blockToSectionCoord(box.minZ); z <= maxZ; z++)
                if (!level.getChunkSource().hasChunk(x, z)) return false;
        return true;
    }
}
