package com.fish_dan_.data_energistics.common.weapon.platform.combat;

import com.fish_dan_.data_energistics.common.research.team.ResearchTeams;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.Predicate;

/** Server-thread targeting policy captured once for a selection or projectile impact. */
public record GunTargeting(ServerPlayer owner, boolean protectFriendlies, ObjectSet<UUID> teams) {

    public static final int FIRE_CONTROL_RADIUS = 10 * 16;
    public static final int FIRE_CONTROL_RADIUS_SQUARED = FIRE_CONTROL_RADIUS * FIRE_CONTROL_RADIUS;
    private static final EntityTypeTest<Entity, LivingEntity> LIVING = EntityTypeTest.forClass(LivingEntity.class);

    public GunTargeting(ServerPlayer owner, boolean protectFriendlies) {
        this(owner, protectFriendlies, ResearchTeams.subjectIds(owner));
    }

    /** Appends to the caller's scan buffer without allocating an intermediate entity list. */
    public void collect(int radius, ObjectList<LivingEntity> result, Predicate<LivingEntity> filter) {
        owner.serverLevel().getEntities(LIVING, owner.getBoundingBox().inflate(radius), filter, result);
    }

    public boolean allied(Player target) {
        if (target == owner || owner.isAlliedTo(target)) return true;
        if (!(target instanceof ServerPlayer player)) return false;
        for (UUID team : ResearchTeams.subjectIds(player)) if (teams.contains(team)) return true;
        return false;
    }

    public boolean canAttack(LivingEntity target) {
        if (!target.isAlive() || target == owner || target.level() != owner.level()) return false;
        if (target instanceof ServerPlayer player && (player.isCreative() || player.isSpectator() || player.hasPermissions(2) ||
                !owner.server.isPvpAllowed() || !owner.canHarmPlayer(player)))
            return false;
        return !protectFriendlies || !(target instanceof Player player && allied(player)) &&
                !(target instanceof TamableAnimal animal && owner.getUUID().equals(animal.getOwnerUUID()));
    }

    /** Resolves the nearest legal crosshair hit among candidates already inside the fire-control radius. */
    public @Nullable LivingEntity aimed(Iterable<LivingEntity> candidates) {
        Vec3 from = owner.getEyePosition();
        Vec3 direction = owner.getViewVector(1);
        double closest = Double.POSITIVE_INFINITY;
        LivingEntity aimed = null;
        for (LivingEntity candidate : candidates) {
            if (!canAttack(candidate)) continue;
            var bounds = candidate.getBoundingBox();
            double projection = bounds.getCenter().subtract(from).dot(direction);
            if (projection < 0) continue;
            var hit = bounds.inflate(0.2).clip(from, from.add(direction.scale(projection + bounds.getSize())));
            if (hit.isEmpty()) continue;
            double distance = hit.get().distanceToSqr(from);
            if (distance < closest) {
                closest = distance;
                aimed = candidate;
            }
        }
        return aimed;
    }

    public boolean visible(Vec3 origin, Vec3 destination) {
        return GunRayTrace.clip(owner.level(), owner, origin, destination).getType() == HitResult.Type.MISS;
    }
}
