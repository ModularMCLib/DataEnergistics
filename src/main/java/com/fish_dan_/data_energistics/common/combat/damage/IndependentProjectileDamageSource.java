package com.fish_dan_.data_energistics.common.combat.damage;

import com.fish_dan_.data_energistics.common.enchantment.SplittingEnchantment;
import com.fish_dan_.data_energistics.common.entity.projectile.SwordQiEntity;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.AbstractArrow;

/** Carries the hit's cooldown rule when its projectile is absent from the damage source. */
public final class IndependentProjectileDamageSource extends DamageSource {

    public IndependentProjectileDamageSource(DamageSource source) {
        super(source.typeHolder(), source.getDirectEntity(), source.getEntity(), source.sourcePositionRaw());
    }

    public static boolean bypassesCooldown(DamageSource source) {
        if (source instanceof IndependentProjectileDamageSource) return true;
        var projectile = source.getDirectEntity();
        return projectile instanceof SwordQiEntity || projectile instanceof AbstractArrow arrow && SplittingEnchantment.dealsIndependentDamage(arrow);
    }
}
