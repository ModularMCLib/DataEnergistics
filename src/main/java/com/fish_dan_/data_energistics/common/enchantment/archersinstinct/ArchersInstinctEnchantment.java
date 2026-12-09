package com.fish_dan_.data_energistics.common.enchantment.archersinstinct;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.Data_Energistics.MOD;
import com.fish_dan_.data_energistics.integration.technology.draconicevolution.weapon.DraconicBowDraw;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

public final class ArchersInstinctEnchantment {

    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("archers_instinct"));

    private ArchersInstinctEnchantment() {}

    public static void releaseAtFullDraw(Player player, ServerLevel level) {
        if (!player.isUsingItem() || !player.isAlive() || player.isSpectator()) return;

        InteractionHand hand = player.getUsedItemHand();
        ItemStack weapon = player.getUseItem();
        if (weapon != player.getItemInHand(hand)) return;
        var item = weapon.getItem();
        if (!(item instanceof BowItem || item instanceof CrossbowItem)) return;

        if (level.registryAccess().holder(KEY).map(weapon::getEnchantmentLevel).orElse(0) == 0) return;

        int drawnTicks = weapon.getUseDuration(player) - player.getUseItemRemainingTicks();
        if (item instanceof CrossbowItem) {
            if (drawnTicks >= CrossbowItem.getChargeDuration(weapon, player) && finishLoading(player, hand, weapon)) {
                weapon.use(level, player, hand);
            }
        } else if (canReleaseBow(player, weapon, drawnTicks)) {
            player.releaseUsingItem();
        }
    }

    private static boolean finishLoading(Player player, InteractionHand hand, ItemStack weapon) {
        if (CrossbowItem.isCharged(weapon)) return false;
        player.releaseUsingItem();
        return player.getItemInHand(hand) == weapon && CrossbowItem.isCharged(weapon);
    }

    private static boolean canReleaseBow(Player player, ItemStack weapon, int drawnTicks) {
        if (MOD.DRACONIC_EVOLUTION.isLoaded() && DraconicBowDraw.isModularBow(weapon)) {
            return DraconicBowDraw.canRelease(player, weapon, drawnTicks);
        }
        return BowItem.getPowerForTime(drawnTicks) >= 1.0F;
    }
}
