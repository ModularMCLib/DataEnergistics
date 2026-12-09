package com.fish_dan_.data_energistics.core.mixins.normal.com.brandon3055.draconicevolution.entity.projectile;

import com.fish_dan_.data_energistics.common.combat.damage.IndependentProjectileDamageSource;
import com.fish_dan_.data_energistics.common.enchantment.SplittingEnchantment;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;

import com.brandon3055.draconicevolution.entity.projectile.DraconicArrowEntity;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Restriction(require = @Condition("draconicevolution"))
@Mixin(value = DraconicArrowEntity.class, remap = false)
public abstract class DraconicArrowMixin {

    @Inject(method = "getDamageSource", at = @At("RETURN"), cancellable = true)
    private void dataEnergistics$retainSplitDamageRule(Entity target, CallbackInfoReturnable<DamageSource> cir) {
        DamageSource source = cir.getReturnValue();
        // The anti-immunity module may deliberately hide the arrow from the damage source.
        if (source.getDirectEntity() == null && SplittingEnchantment.dealsIndependentDamage((AbstractArrow) (Object) this)) {
            cir.setReturnValue(new IndependentProjectileDamageSource(source));
        }
    }
}
