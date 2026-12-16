package com.fish_dan_.data_energistics.common.enchantment.enderization;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;

final class EnderizationTeleport {

    private static final int RADIUS = 8;
    private static final int RADIUS_SQUARED = RADIUS * RADIUS;
    private static final int LANDING_ATTEMPTS = 16;

    private EnderizationTeleport() {}

    static void tryTeleport(LivingEntity wearer, ServerLevel level) {
        Vec3 origin = wearer.position();
        var random = wearer.getRandom();
        for (int attempt = 0; attempt < LANDING_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Mth.TWO_PI;
            double distanceSquared = random.nextDouble() * RADIUS_SQUARED;
            double distance = Math.sqrt(distanceSquared);
            double x = origin.x + Math.cos(angle) * distance;
            double z = origin.z + Math.sin(angle) * distance;
            double verticalRange = Math.sqrt(RADIUS_SQUARED - distanceSquared);
            int top = Math.min(Mth.floor(origin.y + verticalRange), level.getMaxBuildHeight() - 1);
            int bottom = Math.max(Mth.ceil(origin.y - verticalRange), level.getMinBuildHeight() + 1);
            for (int y = top; y >= bottom; y--) {
                Vec3 landing = new Vec3(x, y, z);
                if (canLand(wearer, level, landing)) {
                    teleport(wearer, level, origin, landing);
                    return;
                }
            }
        }
    }

    private static boolean canLand(LivingEntity wearer, ServerLevel level, Vec3 landing) {
        var box = wearer.getBoundingBox().move(landing.subtract(wearer.position()));
        if (box.minY <= level.getMinBuildHeight() || box.maxY > level.getMaxBuildHeight() || !level.getWorldBorder().isWithinBounds(box)) return false;
        int maxX = SectionPos.blockToSectionCoord(box.maxX);
        int maxZ = SectionPos.blockToSectionCoord(box.maxZ);
        for (int x = SectionPos.blockToSectionCoord(box.minX); x <= maxX; x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ); z <= maxZ; z++) {
                if (!level.getChunkSource().hasChunk(x, z)) return false;
            }
        }

        var floor = level.getBlockState(BlockPos.containing(landing).below());
        // OCEAN_FLOOR uses the same motion-blocking predicate as vanilla's downward teleport search.
        return Heightmap.Types.OCEAN_FLOOR.isOpaque().test(floor) && floor.getFluidState().isEmpty() &&
                level.noCollision(wearer, box) && !level.containsAnyLiquid(box);
    }

    private static void teleport(LivingEntity wearer, ServerLevel level, Vec3 origin, Vec3 landing) {
        var event = NeoForge.EVENT_BUS.post(new EntityTeleportEvent.EnderEntity(wearer, landing.x, landing.y, landing.z));
        if (event.isCanceled()) return;

        Vec3 destination = event.getTarget();
        if (!(origin.distanceToSqr(destination) <= RADIUS_SQUARED) || !canLand(wearer, level, destination) ||
                !wearer.randomTeleport(destination.x, destination.y, destination.z, true))
            return;

        level.gameEvent(GameEvent.TELEPORT, origin, GameEvent.Context.of(wearer));
        if (!wearer.isSilent()) {
            level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.ENDERMAN_TELEPORT, wearer.getSoundSource());
            wearer.playSound(SoundEvents.ENDERMAN_TELEPORT);
        }
    }
}
