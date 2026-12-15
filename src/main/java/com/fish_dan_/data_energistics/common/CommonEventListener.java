package com.fish_dan_.data_energistics.common;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.blockentity.machine.DataMimeticFieldBlockEntity;
import com.fish_dan_.data_energistics.common.blockentity.machine.DataTeleportAnchorBlockEntity;
import com.fish_dan_.data_energistics.common.crafting.trinity.dispatch.async.lifecycle.TrinityDispatchProposalLifecycle;
import com.fish_dan_.data_energistics.common.crafting.trinity.planning.gateway.TrinityPlanningGatewayLifecycle;
import com.fish_dan_.data_energistics.common.data.DEVerticalMultiBlocks;
import com.fish_dan_.data_energistics.common.effect.RadixStasisAiLogic;
import com.fish_dan_.data_energistics.common.effect.WeaponBurn;
import com.fish_dan_.data_energistics.common.enchantment.PortableEnergyExpansion;
import com.fish_dan_.data_energistics.common.enchantment.archersinstinct.ArchersInstinctEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.durabilityconversion.DurabilityConversionUse;
import com.fish_dan_.data_energistics.common.enchantment.enderization.EnderizationEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.phaseswap.PhaseSwapEnchantment;
import com.fish_dan_.data_energistics.common.enchantment.phaseswap.PhaseSwapFishingLoot;
import com.fish_dan_.data_energistics.common.enchantment.photosynthesis.PhotosynthesisEnchantment;
import com.fish_dan_.data_energistics.common.entrypoint.provider.LivePatternProviderBindingRegistry;
import com.fish_dan_.data_energistics.common.multiblock.json.loading.JsonMultiBlockReloadListener;
import com.fish_dan_.data_energistics.common.orbital.OrbitalServerEvents;
import com.fish_dan_.data_energistics.common.orbital.control.OrbitalControlActionDispatcher;
import com.fish_dan_.data_energistics.common.orbital.control.OrbitalOwnershipActionDispatcher;
import com.fish_dan_.data_energistics.common.recipe.charger.DataIntegratedChargerPatternModeResolver;
import com.fish_dan_.data_energistics.common.recipe.containmentsphere.RadixContainmentSphereRightClickRecipeLogic;
import com.fish_dan_.data_energistics.common.recipe.timeshift.TimeShiftTransformLogic;
import com.fish_dan_.data_energistics.common.research.lifecycle.ResearchEvents;
import com.fish_dan_.data_energistics.common.terminal.player.transfer.TerminalCapabilityRecipes;
import com.fish_dan_.data_energistics.common.weapon.platform.combat.GunImpactEffects;
import com.fish_dan_.data_energistics.common.weapon.platform.domain.DomainEvents;
import com.fish_dan_.data_energistics.common.weapon.platform.retention.PlatformInventoryRetention;
import com.fish_dan_.data_energistics.config.DataEnergisticsConfiguration;
import com.fish_dan_.data_energistics.utils.input.SyncedKeyMapping;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = Data_Energistics.MOD_ID)
public final class CommonEventListener {

    private static volatile @Nullable MinecraftServer stoppingServer;

    private CommonEventListener() {}

    @SubscribeEvent
    public static void registerReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new JsonMultiBlockReloadListener(DEVerticalMultiBlocks.JSON_MULTI_BLOCKS));
        ResearchEvents.addReloadListener(event);
        TerminalCapabilityRecipes.register(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SyncedKeyMapping.onPlayerLogout(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlayerClone(PlayerEvent.Clone event) {
        SyncedKeyMapping.onPlayerClone(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEntityJoined(EntityJoinLevelEvent event) {
        DataMimeticFieldBlockEntity.captureSimulatedSpawnedDrops(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDrops(LivingDropsEvent event) {
        PlatformInventoryRetention.drops(event);
        if (!event.isCanceled()) {
            DataMimeticFieldBlockEntity.captureSimulatedDeathDrops(event);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        DomainEvents.rightBlock(event);
        if (!event.isCanceled()) {
            RadixContainmentSphereRightClickRecipeLogic.onRightClickBlock(event);
        }
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        GunImpactEffects.tick(event);
        TimeShiftTransformLogic.onEntityTick(event);
        RadixStasisAiLogic.onEntityTick(event);
        WeaponBurn.tick(event);
        if (event.getEntity() instanceof LivingEntity wearer && wearer.level() instanceof ServerLevel level) {
            EnderizationEnchantment.waterAndRainDamage(wearer, level);
            if (!(wearer instanceof Player)) PhotosynthesisEnchantment.repair(wearer, level);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level() instanceof ServerLevel level) {
            ArchersInstinctEnchantment.releaseAtFullDraw(player, level);
            PhotosynthesisEnchantment.repair(player, level);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onProjectileDodge(LivingIncomingDamageEvent event) {
        EnderizationEnchantment.dodgeProjectile(event);
    }

    @SubscribeEvent
    public static void onLivingDamaged(LivingDamageEvent.Post event) {
        PhaseSwapEnchantment.onProjectileDamage(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLootTableLoad(LootTableLoadEvent event) {
        PhaseSwapFishingLoot.onLootTableLoad(event);
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        DurabilityConversionUse.attack(event);
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        DurabilityConversionUse.mine(event);
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        DurabilityConversionUse.breakBlock(event);
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        DurabilityConversionUse.interact(event);
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        DurabilityConversionUse.interact(event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onShieldBlock(LivingShieldBlockEvent event) {
        DurabilityConversionUse.blockWithShield(event);
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        DurabilityConversionUse.tooltip(event);
        PortableEnergyExpansion.updateTooltip(event.getItemStack(), event.getToolTip());
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        GunImpactEffects.suppressNativeStellarDamage(event);
        if (!event.isCanceled()) {
            WeaponBurn.vanillaBurn(event);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onServerStarting(ServerStartingEvent event) {
        stoppingServer = null;
        TrinityPlanningGatewayLifecycle.start(DataEnergisticsConfiguration.INSTANCE.server.trinity.crafting);
        try {
            TrinityDispatchProposalLifecycle.start();
        } catch (RuntimeException exception) {
            TrinityPlanningGatewayLifecycle.stop();
            throw exception;
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        stoppingServer = event.getServer();
        ResearchEvents.stopping(event);
        OrbitalServerEvents.onServerStopping(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void resetKeysOnServerStopped(ServerStoppedEvent event) {
        SyncedKeyMapping.onServerStopped(event);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        MinecraftServer server = event.getServer();
        try {
            OrbitalControlActionDispatcher.clearPreviews(server);
            OrbitalOwnershipActionDispatcher.clear(server);
            LivePatternProviderBindingRegistry.get().clearLiveBindings();
            DataIntegratedChargerPatternModeResolver.clearCache();
            DataTeleportAnchorBlockEntity.clearRuntimeAnchorCache();
        } finally {
            try {
                TrinityDispatchProposalLifecycle.stop();
            } finally {
                try {
                    TrinityPlanningGatewayLifecycle.stop();
                } finally {
                    if (stoppingServer == server) {
                        stoppingServer = null;
                    }
                }
            }
        }
    }

    public static boolean isStopping(MinecraftServer server) {
        return stoppingServer == server;
    }
}
