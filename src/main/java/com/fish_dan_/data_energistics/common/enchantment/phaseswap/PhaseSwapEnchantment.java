package com.fish_dan_.data_energistics.common.enchantment.phaseswap;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.enchantment.swordqi.SwordQiEnchantment;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = Data_Energistics.MOD_ID)
public final class PhaseSwapEnchantment {

    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("phase_swap"));
    private static final String PHASE_PROJECTILE = Data_Energistics.MOD_ID + ":phase_swap";
    private static final String PHASE_SPENT = Data_Energistics.MOD_ID + ":phase_swap_spent";

    private PhaseSwapEnchantment() {}

    public static boolean isPresent(ServerLevel level, @Nullable ItemStack weapon) {
        return weapon != null && !weapon.isEmpty() && level.registryAccess().holder(KEY)
                .filter(weapon::supportsEnchantment)
                .map(weapon::getEnchantmentLevel).orElse(0) > 0;
    }

    public static boolean canSwapOnMelee(Player attacker, ItemStack weapon) {
        return attacker.level() instanceof ServerLevel level && weapon.is(ItemTags.SWORDS) && SwordQiEnchantment.hasFullAttackCharge(attacker) && isPresent(level, weapon);
    }

    public static void onProjectileFired(ServerLevel level, Projectile projectile, ItemStack weapon) {
        if (isPresent(level, weapon)) projectile.addTag(PHASE_PROJECTILE);
    }

    @SubscribeEvent
    public static void onProjectileDamage(LivingDamageEvent.Post event) {
        var source = event.getSource();
        LivingEntity target = event.getEntity();
        if (event.getNewDamage() <= 0 || !(target.level() instanceof ServerLevel level) || !(source.getDirectEntity() instanceof Projectile projectile) || !(source.getEntity() instanceof LivingEntity shooter) || shooter != projectile.getOwner()) return;

        var tags = projectile.getTags();
        if (tags.contains(PHASE_SPENT)) return;
        if (!tags.contains(PHASE_PROJECTILE) && (!(projectile instanceof AbstractArrow arrow) || !isPresent(level, arrow.getWeaponItem()))) return;

        // A piercing arrow or an exploding rocket can damage several entities.
        if (PhaseSwapPositions.trySwap(shooter, target)) projectile.addTag(PHASE_SPENT);
    }
}
