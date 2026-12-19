package com.fish_dan_.data_energistics.common.weapon.platform.combat;

import com.fish_dan_.data_energistics.common.weapon.platform.model.GunAmmunition;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.projectile.FloatingGunProjectile;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class GunShot {

    private GunShot() {}

    public static void fire(GunTargeting targeting, Vec3 origin, LivingEntity target, GunForm form, GunAmmunition ammunition) {
        fire(targeting, target, GunFiringSolution.aimed(form, origin, target), ammunition);
    }

    /** Launch with the same origin and lead used for this tick's trajectory check. */
    public static void fire(GunTargeting targeting, LivingEntity target, GunFiringSolution solution, GunAmmunition ammunition) {
        ServerLevel level = targeting.owner().serverLevel();
        var projectile = new FloatingGunProjectile(level, targeting, target, solution, ammunition);
        if (solution.form() != GunForm.SNIPER) {
            if (!level.addFreshEntity(projectile)) throw new IllegalStateException("Floating gun projectile could not enter the world");
            return;
        }
        Vec3 origin = solution.origin();
        Vec3 end = solution.impact().add(solution.velocity().scale(target.getBoundingBox().getSize()));
        var block = GunRayTrace.clip(level, targeting.owner(), origin, end);
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
        var hits = GunRayTrace.collect(level, targeting.owner(), origin, end, .15, targeting::canAttack);
        Vec3 impact = ammunition == GunAmmunition.BINARY || hits.isEmpty() ? end : hits.getFirst().position();
        projectile.beam(impact.subtract(origin));
        if (!level.addFreshEntity(projectile)) throw new IllegalStateException("Floating gun beam could not enter the world");
        for (GunRayTrace.Hit hit : hits) {
            GunImpactEffects.hit(targeting, hit.target(), GunForm.SNIPER, ammunition, GunForm.SNIPER.energy);
            if (ammunition != GunAmmunition.BINARY) break;
        }
    }
}
