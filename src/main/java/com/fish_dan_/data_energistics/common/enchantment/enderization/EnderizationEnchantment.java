package com.fish_dan_.data_energistics.common.enchantment.enderization;

import com.fish_dan_.data_energistics.Data_Energistics;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.List;

@EventBusSubscriber(modid = Data_Energistics.MOD_ID)
public final class EnderizationEnchantment {

    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Data_Energistics.id("enderization"));
    private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final int WET_DAMAGE_INTERVAL = 20;
    private static final float WET_DAMAGE_PER_PIECE = 2.0F;

    private EnderizationEnchantment() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void dodgeProjectile(LivingIncomingDamageEvent event) {
        LivingEntity wearer = event.getEntity();
        var source = event.getSource();
        if (event.getAmount() <= 0 || !(wearer.level() instanceof ServerLevel level) ||
                !(source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile))
            return;

        int pieces = countPieces(wearer);
        if (pieces == 0 || wearer.getRandom().nextInt(10) >= pieces) return;

        event.setCanceled(true);
        EnderizationTeleport.tryTeleport(wearer, level);
    }

    @SubscribeEvent
    public static void waterAndRainDamage(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity wearer) || !(wearer.level() instanceof ServerLevel level) ||
                wearer.tickCount % WET_DAMAGE_INTERVAL != 0 || !wearer.isInWaterOrRain() || !wearer.isAlive())
            return;

        int pieces = countPieces(wearer);
        if (pieces > 0 && wearer.hurt(wearer.damageSources().drown(), WET_DAMAGE_PER_PIECE * pieces) && wearer.isAlive()) {
            EnderizationTeleport.tryTeleport(wearer, level);
        }
    }

    private static int countPieces(LivingEntity wearer) {
        var enchantment = wearer.registryAccess().holder(KEY).orElse(null);
        if (enchantment == null) return 0;
        int pieces = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            var armor = wearer.getItemBySlot(slot);
            if (armor.getEnchantmentLevel(enchantment) > 0 && armor.supportsEnchantment(enchantment)) pieces++;
        }
        return pieces;
    }
}
