package com.fish_dan_.data_energistics.common.weapon.platform.combat;

import com.fish_dan_.data_energistics.common.weapon.platform.combat.SensorRay.Detection;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunTargetType;
import com.fish_dan_.data_energistics.common.weapon.platform.storage.GunConfiguration;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.Predicate;

/** One platform tick. Only a sweep or a gun needing new candidates pays for the spatial query. */
@RequiredArgsConstructor
public final class GunTargetScan {

    @Getter
    private final GunTargeting targeting;
    private final ObjectSet<UUID> locks;
    private final int inheritedMask;
    private @Nullable ObjectList<LivingEntity> candidates;
    private @Nullable Predicate<LivingEntity> sharedSight;
    private boolean thermal;
    @Getter
    private boolean newContact;

    public void sensors(boolean thermal, @Nullable Predicate<LivingEntity> sight, boolean newContact) {
        this.thermal = thermal;
        sharedSight = sight;
        this.newContact = newContact;
    }

    /** An unseen threat can interrupt patrol. Only a prior manual order can pursue without a current sighting. */
    boolean identified(SensorRay camera, LivingEntity entity, double priority, boolean medical) {
        if (medical || priority == AttackPriority.LOCKED.ordinal()) return true;
        if (priority == AttackPriority.THREAT.ordinal() && locks.contains(entity.getUUID())) return true;
        if (sharedSight != null) return sharedSight.test(entity);
        var channel = Detection.channel(targeting.owner(), entity, thermal);
        return channel.confirmed() && camera.sample(entity.getBoundingBox().getCenter(), channel).confirmed();
    }

    public ObjectList<LivingEntity> candidates() {
        if (candidates == null) {
            candidates = new ObjectArrayList<>();
            targeting.collect(GunTargeting.FIRE_CONTROL_RADIUS, candidates, this::inRange);
        }
        return candidates;
    }

    public boolean inRange(LivingEntity entity) {
        return targeting.owner().distanceToSqr(entity) <= GunTargeting.FIRE_CONTROL_RADIUS_SQUARED;
    }

    public @Nullable LivingEntity aimed() {
        return targeting.aimed(candidates());
    }

    public int targetMask(GunConfiguration settings) {
        return settings.inheritTargets() ? inheritedMask : settings.targetMask();
    }

    /** Lower scores win. A negative score excludes the candidate irrespective of distance. */
    public double priority(LivingEntity entity, GunConfiguration settings, boolean medical) {
        if (medical) return supportPriority(entity, settings);
        if (!targeting.canAttack(entity)) return -1;
        boolean locked = locks.contains(entity.getUUID());
        if (!locked && !GunTargetType.of(entity).selected(targetMask(settings))) return -1;
        var owner = targeting.owner();
        if (owner.distanceToSqr(entity) < 32 * 32) {
            if (entity instanceof Mob mob && mob.getTarget() == owner) return AttackPriority.THREAT.ordinal();
            if (owner.getLastHurtByMob() == entity && owner.tickCount - owner.getLastHurtByMobTimestamp() <= 100)
                return AttackPriority.THREAT.ordinal();
        }
        return (locked ? AttackPriority.LOCKED : AttackPriority.AUTOMATIC).ordinal();
    }

    public enum AttackPriority {
        THREAT,
        LOCKED,
        AUTOMATIC
    }

    private double supportPriority(LivingEntity entity, GunConfiguration settings) {
        if (!(entity instanceof Player ally) || !ally.isAlive() || ally.level() != targeting.owner().level() ||
                ally.isSpectator())
            return -1;
        boolean enabled = ally == targeting.owner() ? settings.supportSelf() : settings.supportTeam();
        if (!enabled || !targeting.allied(ally)) return -1;
        if (ally.getHealth() < ally.getMaxHealth()) return ally.getHealth() / ally.getMaxHealth();
        int missing = GunImpactEffects.missingSupport(ally);
        return missing == 0 ? -1 : 2 + 1.0 / missing;
    }
}
