package com.fish_dan_.data_energistics.common.enchantment.durabilityconversion;

import com.fish_dan_.data_energistics.Data_Energistics;

import appeng.core.localization.Tooltips;

import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = Data_Energistics.MOD_ID)
public final class DurabilityConversionUse {

    private DurabilityConversionUse() {}

    @SubscribeEvent
    public static void attack(AttackEntityEvent event) {
        Player player = event.getEntity();
        ItemStack stack = player.getWeaponItem();
        int wear = stack.getItem() instanceof DiggerItem ? 2 : 1;
        if (DurabilityConversion.preventsUse(stack, player, wear)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void mine(PlayerEvent.BreakSpeed event) {
        if (preventsMining(event.getEntity())) event.setNewSpeed(0);
    }

    @SubscribeEvent
    public static void breakBlock(BlockEvent.BreakEvent event) {
        if (preventsMining(event.getPlayer())) event.setCanceled(true);
    }

    private static boolean preventsMining(Player player) {
        ItemStack stack = player.getMainHandItem();
        var tool = stack.get(DataComponents.TOOL);
        return DurabilityConversion.preventsUse(stack, player, tool == null ? 1 : Math.max(1, tool.damagePerBlock()));
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (DurabilityConversion.preventsUse(event.getItemStack(), event.getEntity(), 1)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void interactSpecifically(PlayerInteractEvent.EntityInteractSpecific event) {
        if (DurabilityConversion.preventsUse(event.getItemStack(), event.getEntity(), 1)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void blockWithShield(LivingShieldBlockEvent event) {
        if (!event.getBlocked()) return;
        float damage = event.shieldDamage();
        int wear = damage >= 3.0F ? 1 + Mth.floor(damage) : 1;
        var user = event.getEntity();
        if (DurabilityConversion.preventsUse(user.getUseItem(), user, wear)) event.setBlocked(false);
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (DurabilityConversion.isActive(stack)) {
            var power = DurabilityConversionPower.INSTANCE;
            event.getToolTip().add(Tooltips.energyStorageComponent(power.getAECurrentPower(stack), power.getAEMaxPower(stack)));
        }
    }
}
