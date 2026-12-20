package com.fish_dan_.data_energistics.common.weapon.platform.combat;

import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** One server tick's target, trajectory and obstruction result, valid only at the recorded launch point. */
public record GunTarget(LivingEntity entity, GunFiringSolution solution, boolean clear) {

    public static GunTarget trace(Entity source, Vec3 origin, GunForm form, LivingEntity entity) {
        var solution = GunFiringSolution.aimed(form, origin, entity);
        return new GunTarget(entity, solution, solution.clear(source.level(), source));
    }
}
