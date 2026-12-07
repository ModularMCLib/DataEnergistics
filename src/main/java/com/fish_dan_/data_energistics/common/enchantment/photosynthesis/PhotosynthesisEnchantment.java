package com.fish_dan_.data_energistics.common.enchantment.photosynthesis;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.data.DEAttachments;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Data_Energistics.MOD_ID)
public final class PhotosynthesisEnchantment {

    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("photosynthesis"));
    private static final int BASE_INTERVAL = 30 * 20;
    private static final int HELMET_INTERVAL_REDUCTION = 10 * 20;
    private static final int OTHER_INTERVAL_REDUCTION = 5 * 20;

    private PhotosynthesisEnchantment() {}

    @SubscribeEvent
    public static void repairMobEquipment(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity wearer && !(wearer instanceof Player)) repair(wearer);
    }

    @SubscribeEvent
    public static void repairPlayerEquipment(PlayerTickEvent.Post event) {
        repair(event.getEntity());
    }

    private static void repair(LivingEntity wearer) {
        if (!(wearer.level() instanceof ServerLevel level)) return;

        ItemStack helmet = wearer.getItemBySlot(EquipmentSlot.HEAD);
        int rank = 0;
        if (!helmet.isEmpty() && wearer.isAlive() && !wearer.isSpectator()) {
            rank = level.registryAccess().holder(KEY).filter(helmet::supportsEnchantment).map(helmet::getEnchantmentLevel).orElse(0);
        }
        if (rank <= 0) {
            if (wearer.hasData(DEAttachments.PHOTOSYNTHESIS_REPAIR)) wearer.removeData(DEAttachments.PHOTOSYNTHESIS_REPAIR);
            return;
        }

        rank = Math.min(rank, Enchantment.MAX_LEVEL);
        boolean repairHelmet = helmet.isDamaged();
        int reduction = repairHelmet ? HELMET_INTERVAL_REDUCTION : OTHER_INTERVAL_REDUCTION;
        int interval = Math.max(1, BASE_INTERVAL - (rank - 1) * reduction);
        if (!wearer.getData(DEAttachments.PHOTOSYNTHESIS_REPAIR).advance(helmet, rank, repairHelmet, interval)) return;

        if (repairHelmet) {
            helmet.setDamageValue(Math.max(0, helmet.getDamageValue() - rank));
        } else {
            ItemStack other = findOtherDamagedItem(wearer);
            if (!other.isEmpty()) other.setDamageValue(other.getDamageValue() - 1);
        }
    }

    private static ItemStack findOtherDamagedItem(LivingEntity wearer) {
        ItemStack target = firstDamaged(wearer.getHandSlots());
        if (!target.isEmpty()) return target;

        target = firstDamaged(wearer.getArmorSlots());
        if (!target.isEmpty()) return target;

        return wearer instanceof Player player ? firstDamaged(player.getInventory().items) : ItemStack.EMPTY;
    }

    private static ItemStack firstDamaged(Iterable<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            if (stack.isDamaged()) return stack;
        }
        return ItemStack.EMPTY;
    }
}
