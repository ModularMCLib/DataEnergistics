package com.fish_dan_.data_energistics.common.enchantment.swordqi;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEAttachments;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversion;
import com.fish_dan_.data_energistics.common.entity.projectile.SwordQiEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

public final class SwordQiEnchantment {

    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("sword_qi"));

    private SwordQiEnchantment() {}

    public static void onSwingInAir(Player player) {
        if (!(player.level() instanceof ServerLevel level)) return;
        ItemStack weapon = player.getMainHandItem();
        int enchantmentLevel = levelOn(player, weapon);
        if (enchantmentLevel <= 0) return;

        boolean launched = tryLaunch(player, level, weapon, enchantmentLevel, 1);
        // Vanilla resets the local attack ticker on every miss.
        player.resetAttackStrengthTicker();
        if (launched) weapon.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
    }

    public static int levelOn(Player player) {
        return levelOn(player, player.getMainHandItem());
    }

    private static int levelOn(Player player, ItemStack weapon) {
        if (!weapon.is(ItemTags.SWORDS) || !player.isAlive() || player.isSpectator() || player.isUsingItem()) return 0;
        return player.registryAccess().holder(KEY).map(weapon::getEnchantmentLevel).orElse(0);
    }

    public static boolean hasFullAttackCharge(Player player) {
        return player.getAttackStrengthScale(0.0F) >= 1.0F;
    }

    public static boolean tryLaunch(Player player, ItemStack weapon, int requiredDurability) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        int enchantmentLevel = levelOn(player, weapon);
        return enchantmentLevel > 0 && tryLaunch(player, level, weapon, enchantmentLevel, requiredDurability);
    }

    private static boolean tryLaunch(Player player, ServerLevel level, ItemStack weapon, int enchantmentLevel, int requiredDurability) {
        long now = level.getGameTime();
        if (!hasFullAttackCharge(player) || player.getData(DEAttachments.LAST_SWORD_QI_TICK) == now ||
                DurabilityConversion.preventsUse(weapon, player, requiredDurability))
            return false;

        // Read the actual enchantment level so that the digital anvil's higher levels still take effect.
        float damage = (float) (player.getAttributeValue(Attributes.ATTACK_DAMAGE) * enchantmentLevel / (enchantmentLevel + 1.0));
        if (!level.addFreshEntity(new SwordQiEntity(level, player, weapon, damage))) return false;
        player.setData(DEAttachments.LAST_SWORD_QI_TICK, now);
        return true;
    }
}
