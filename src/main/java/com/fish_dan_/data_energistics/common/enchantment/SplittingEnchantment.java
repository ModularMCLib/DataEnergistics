package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

import java.util.function.Function;

public final class SplittingEnchantment {

    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("splitting"));
    public static final String SPLIT_ARROW_TAG = Data_Energistics.MOD_ID + ":split_arrow";
    private static final float COPY_SPACING = 1.5F * Mth.DEG_TO_RAD;
    private static final float MAX_COPY_SPREAD = 12.0F * Mth.DEG_TO_RAD;

    private SplittingEnchantment() {}

    /** Adds copies after a base projectile fires so each Multishot arrow keeps its original path. */
    public static void spawnCopies(ServerLevel level, LivingEntity shooter, ItemStack weapon, AbstractArrow source,
                                   ItemStack ammo, Function<ItemStack, ? extends Projectile> createCopy) {
        int copies = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(KEY)
                .map(enchantment -> Math.min(Enchantment.MAX_LEVEL, weapon.getEnchantmentLevel(enchantment)))
                .orElse(0);
        if (copies <= 0) return;

        Vec3 motion = source.getDeltaMovement();
        Vec3 axis = shooter.getUpVector(1.0F);
        float speed = (float) motion.length();
        float spacing = Math.min(COPY_SPACING, MAX_COPY_SPREAD / ((copies + 1) / 2));
        for (int index = 0; index < copies; index++) {
            ItemStack copyAmmo = ammo.copyWithCount(1);
            copyAmmo.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
            Projectile copy = createCopy.apply(copyAmmo);
            if (copy instanceof AbstractArrow arrow) {
                arrow.addTag(SPLIT_ARROW_TAG);
                arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
            }

            int step = (index / 2 + 1) * ((index & 1) == 0 ? 1 : -1);
            Vector3f direction = motion.toVector3f().rotateAxis(step * spacing, (float) axis.x, (float) axis.y, (float) axis.z);
            copy.setPos(source.position());
            copy.shoot(direction.x, direction.y, direction.z, speed, 0.0F);
            level.addFreshEntity(copy);
        }
    }
}
