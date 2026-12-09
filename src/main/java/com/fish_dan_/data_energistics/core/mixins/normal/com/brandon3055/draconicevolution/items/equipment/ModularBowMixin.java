package com.fish_dan_.data_energistics.core.mixins.normal.com.brandon3055.draconicevolution.items.equipment;

import com.fish_dan_.data_energistics.common.enchantment.SplittingEnchantment;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import com.brandon3055.draconicevolution.entity.projectile.DraconicArrowEntity;
import com.brandon3055.draconicevolution.items.equipment.ModularBow;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import me.fallenbreath.conditionalmixin.api.annotation.Condition;
import me.fallenbreath.conditionalmixin.api.annotation.Restriction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Restriction(require = @Condition("draconicevolution"))
@Mixin(value = ModularBow.class, remap = false)
public abstract class ModularBowMixin {

    @Shadow
    public abstract AbstractArrow customArrow(AbstractArrow arrow, ItemStack ammo, ItemStack weapon);

    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean dataEnergistics$splitArrow(Level level, Entity projectile, Operation<Boolean> original,
                                               @Local(argsOnly = true) ItemStack weapon, @Local(argsOnly = true) LivingEntity shooter,
                                               @Local ArrowItem arrowItem) {
        boolean spawned = original.call(level, projectile);
        if (spawned && level instanceof ServerLevel serverLevel && projectile instanceof AbstractArrow source) {
            SplittingEnchantment.spawnCopies(serverLevel, shooter, weapon, source, source.getPickupItemStackOrigin(),
                    ammo -> this.dataEnergistics$copyShot(source, arrowItem, shooter, weapon, ammo));
        }
        return spawned;
    }

    @Unique
    private AbstractArrow dataEnergistics$copyShot(AbstractArrow source, ArrowItem arrowItem, LivingEntity shooter, ItemStack weapon, ItemStack ammo) {
        AbstractArrow copy = this.customArrow(arrowItem.createArrow(source.level(), ammo, shooter, weapon), ammo, weapon);
        copy.setBaseDamage(source.getBaseDamage());
        copy.setCritArrow(source.isCritArrow());
        copy.setRemainingFireTicks(source.getRemainingFireTicks());
        if (source instanceof DraconicArrowEntity && copy instanceof DraconicArrowEntity && source.getClass() == copy.getClass()) {
            // The synchronized launch values include the penetration roll and the installed projectile modules.
            var launchData = source.getEntityData().getNonDefaultValues();
            if (launchData != null) copy.getEntityData().assignValues(launchData);
        }
        return copy;
    }
}
