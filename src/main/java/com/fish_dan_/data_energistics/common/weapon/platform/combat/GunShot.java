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

    /** A cancelled entity join returns false before any hit effects or payment commit. */
    public static boolean fire(GunTargeting targeting, LivingEntity target, GunFiringSolution solution, GunAmmunition ammunition) {
        ServerLevel level = targeting.owner().serverLevel();
        var projectile = new FloatingGunProjectile(level, targeting, target, solution, ammunition);
        if (solution.form() != GunForm.SNIPER) return level.addFreshEntity(projectile);
        Vec3 origin = solution.origin();
        Vec3 end = solution.impact().add(solution.velocity().scale(target.getBoundingBox().getSize()));
        var block = GunRayTrace.clip(level, targeting.owner(), origin, end);
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
        var hits = GunRayTrace.collect(level, targeting.owner(), origin, end, .15, targeting::canAttack);
        Vec3 impact = ammunition == GunAmmunition.BINARY || hits.isEmpty() ? end : hits.getFirst().position();
        projectile.beam(impact.subtract(origin));
        if (!level.addFreshEntity(projectile)) return false;
        for (GunRayTrace.Hit hit : hits) {
            GunImpactEffects.hit(targeting, hit.target(), GunForm.SNIPER, ammunition, GunForm.SNIPER.energy);
            if (ammunition != GunAmmunition.BINARY) break;
        }
        return true;
    }
}
