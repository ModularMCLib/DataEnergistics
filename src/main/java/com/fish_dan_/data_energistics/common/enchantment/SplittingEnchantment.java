package com.fish_dan_.data_energistics.common.enchantment;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;

public final class SplittingEnchantment {

    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("splitting"));
    public static final String SPLIT_ARROW_TAG = Data_Energistics.MOD_ID + ":split_arrow";
    private static final String SOURCE_ARROW_TAG = Data_Energistics.MOD_ID + ":splitting_source_arrow";
    private static final double COPY_RADIUS = 0.5;
    private static final Vec3 WORLD_UP = new Vec3(0, 1, 0);
    private static final Vec3 WORLD_X = new Vec3(1, 0, 0);

    private SplittingEnchantment() {}

    public static boolean dealsIndependentDamage(AbstractArrow arrow) {
        var tags = arrow.getTags();
        return tags.contains(SPLIT_ARROW_TAG) || tags.contains(SOURCE_ARROW_TAG);
    }

    /** Adds copies after a base projectile fires so each Multishot arrow keeps its original path. */
    public static void spawnCopies(ServerLevel level, LivingEntity shooter, ItemStack weapon, AbstractArrow source,
                                   ItemStack ammo, Function<ItemStack, ? extends Projectile> createCopy) {
        int copies = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(KEY)
                .map(enchantment -> Math.min(Enchantment.MAX_LEVEL, weapon.getEnchantmentLevel(enchantment)))
                .orElse(0);
        if (copies <= 0) return;

        source.addTag(SOURCE_ARROW_TAG);
        Vec3 origin = source.position();
        Vec3 motion = source.getDeltaMovement();
        float speed = (float) motion.length();
        Vec3 forward = speed > 0 ? motion.scale(1 / motion.length()) : shooter.getLookAngle();
        Vec3 lateral = forward.cross(Math.abs(forward.y) < 0.99 ? WORLD_UP : WORLD_X).normalize();
        Vec3 up = forward.cross(lateral);
        RandomSource random = shooter.getRandom();
        for (int index = 0; index < copies; index++) {
            ItemStack copyAmmo = ammo.copyWithCount(1);
            copyAmmo.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
            Projectile copy = createCopy.apply(copyAmmo);
            if (copy instanceof AbstractArrow arrow) {
                arrow.addTag(SPLIT_ARROW_TAG);
                arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
            }

            // A square root makes each equal-area part of the disc equally likely.
            double angle = random.nextDouble() * 2 * Math.PI;
            double radius = Math.sqrt(random.nextDouble()) * COPY_RADIUS;
            Vec3 position = origin.add(lateral.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
            // Keep copies on the near side of any block between the original and the sampled point.
            var space = level.clip(new ClipContext(origin, position, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, copy));
            copy.setPos(space.getType() == HitResult.Type.MISS ? position : origin);
            copy.shoot(motion.x, motion.y, motion.z, speed, 0.0F);
            level.addFreshEntity(copy);
        }
    }
}
