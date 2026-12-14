package com.fish_dan_.data_energistics.common;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.Data_Energistics.MOD;
import com.fish_dan_.data_energistics.common.blockentity.tower.network.domain.TowerGridServices;
import com.fish_dan_.data_energistics.common.capability.registration.CommonCapabilityRegistrar;
import com.fish_dan_.data_energistics.common.data.DEAE2Keys;
import com.fish_dan_.data_energistics.common.data.DEAttachments;
import com.fish_dan_.data_energistics.common.data.DEBlockEntities;
import com.fish_dan_.data_energistics.common.data.DEBlocks;
import com.fish_dan_.data_energistics.common.data.DEChunkGenerators;
import com.fish_dan_.data_energistics.common.data.DECreativeTabs;
import com.fish_dan_.data_energistics.common.data.DEDataComponents;
import com.fish_dan_.data_energistics.common.data.DEEntities;
import com.fish_dan_.data_energistics.common.data.DEFluids;
import com.fish_dan_.data_energistics.common.data.DEGameEvents;
import com.fish_dan_.data_energistics.common.data.DEItems;
import com.fish_dan_.data_energistics.common.data.DELootModifiers;
import com.fish_dan_.data_energistics.common.data.DEMenus;
import com.fish_dan_.data_energistics.common.data.DEMobEffects;
import com.fish_dan_.data_energistics.common.data.DEParticles;
import com.fish_dan_.data_energistics.common.data.DERecipes;
import com.fish_dan_.data_energistics.common.data.DESounds;
import com.fish_dan_.data_energistics.common.data.DEStructures;
import com.fish_dan_.data_energistics.common.data.DEUpgrades;
import com.fish_dan_.data_energistics.common.data.DEVerticalMultiBlocks;
import com.fish_dan_.data_energistics.common.entrypoint.machine.CraftingMachineCapacityAdapters;
import com.fish_dan_.data_energistics.common.input.KeyActions;
import com.fish_dan_.data_energistics.common.item.depot.DigitalStorageDepotKeyContainerItemStrategy;
import com.fish_dan_.data_energistics.common.menu.universal.UniversalTerminalMenuLocator;
import com.fish_dan_.data_energistics.common.orbital.control.ui.OrbitalControlPlayerMenu;
import com.fish_dan_.data_energistics.common.orbital.endpoint.OrbitalEndpointChunkTickets;
import com.fish_dan_.data_energistics.common.orbital.map.OrbitalClaimHints;
import com.fish_dan_.data_energistics.common.research.lifecycle.ResearchRegistrationEvents;
import com.fish_dan_.data_energistics.common.terminal.player.session.TerminalSessions;
import com.fish_dan_.data_energistics.common.trinity.host.TrinityDataCoreSyncAccessors;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformMenu;
import com.fish_dan_.data_energistics.integration.ae.advancedae.upgrades.AdvancedAeUpgradeRegistration;
import com.fish_dan_.data_energistics.integration.ae.ae2.dataflow.GenericKeyItemExportStrategy;
import com.fish_dan_.data_energistics.integration.ae.appflux.upgrades.AppliedFluxUpgradeRegistration;
import com.fish_dan_.data_energistics.integration.ae.appliedcreate.upgrades.AppliedCreateUpgradeRegistration;
import com.fish_dan_.data_energistics.integration.ae.extendedae.upgrades.ExtendedAeUpgradeRegistration;
import com.fish_dan_.data_energistics.integration.ae.extendedaeplus.upgrades.ExtendedAePlusUpgradeRegistration;
import com.fish_dan_.data_energistics.integration.ae.megacells.upgrades.MegaCellsUpgradeRegistration;
import com.fish_dan_.data_energistics.integration.ae.neoecoae.upgrades.NeoEcoAeUpgradeRegistration;
import com.fish_dan_.data_energistics.integration.entrypoint.common.CommonPluginRegistry;
import com.fish_dan_.data_energistics.integration.library.curios.equipment.CuriosDataDistributionConnectorAccess;
import com.fish_dan_.data_energistics.integration.library.curios.equipment.CuriosEquipmentProtection;
import com.fish_dan_.data_energistics.integration.library.curios.equipment.CuriosInventoryRetention;
import com.fish_dan_.data_energistics.integration.library.curios.equipment.CuriosOrbitalControlTerminalAccess;
import com.fish_dan_.data_energistics.integration.library.ftbultimine.mining.DataCrystalPickaxeFtbUltimineCompat;
import com.fish_dan_.data_energistics.integration.map.ftbchunks.FtbChunksOrbitalClaimHints;
import com.fish_dan_.data_energistics.utils.input.SyncedKeyMappings;

import appeng.api.features.HotkeyAction;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.RegisterEvent;

public class CommonProxy {

    public static void init(IEventBus modEventBus) {
        modEventBus.register(CommonProxy.class);
        modEventBus.register(CommonCapabilityRegistrar.class);
        modEventBus.addListener(KeyActions::register);
        modEventBus.addListener(OrbitalEndpointChunkTickets::registerController);

        TrinityDataCoreSyncAccessors.init();

        CommonPluginRegistry.registerPlugins();

        TowerGridServices.init();

        DEFluids.register(modEventBus);
        DEGameEvents.register(modEventBus);
        DEDataComponents.register(modEventBus);
        DEAttachments.register(modEventBus);
        DEBlocks.register(modEventBus);
        DEItems.register(modEventBus);
        DEMobEffects.register(modEventBus);
        DEParticles.register(modEventBus);
        DEEntities.register(modEventBus);
        DEBlockEntities.register(modEventBus);
        DECreativeTabs.register(modEventBus);
        DEMenus.register(modEventBus);
        DERecipes.register(modEventBus);
        DELootModifiers.register(modEventBus);
        DESounds.register(modEventBus);
        DEStructures.register(modEventBus);
        DEChunkGenerators.register(modEventBus);
        DEVerticalMultiBlocks.init();
        DEUpgrades.registerPartModels();
        TerminalSessions.init();

        if (MOD.CURIOS.isLoaded()) {
            NeoForge.EVENT_BUS.register(CuriosInventoryRetention.class);
            NeoForge.EVENT_BUS.register(CuriosEquipmentProtection.class);
        }
        modEventBus.register(ResearchRegistrationEvents.class);
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        DEAE2Keys.register(event);
        if (event.getRegistryKey().equals(Registries.ITEM)) {
            SyncedKeyMappings.init();
        }
    }

    @SubscribeEvent
    public static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            UniversalTerminalMenuLocator.register();
            CraftingMachineCapacityAdapters.validateTypes();
            DEUpgrades.init();
            DispenserBlock.registerProjectileBehavior(DEItems.DATA_TRIDENT.get());
            if (MOD.ADVANCED_AE.isLoaded()) {
                AdvancedAeUpgradeRegistration.register();
            }
            if (MOD.APPFLUX.isLoaded()) {
                AppliedFluxUpgradeRegistration.register();
            }
            if (MOD.APPLIED_CREATE.isLoaded()) {
                AppliedCreateUpgradeRegistration.register();
            }
            if (MOD.EXTENDED_AE.isLoaded()) {
                ExtendedAeUpgradeRegistration.register();
            }
            if (MOD.EXTENDED_AE_PLUS.isLoaded()) {
                ExtendedAePlusUpgradeRegistration.register();
            }
            if (MOD.MEGA_CELLS.isLoaded()) {
                MegaCellsUpgradeRegistration.register();
            }
            if (MOD.NEO_ECO_AE.isLoaded()) {
                NeoEcoAeUpgradeRegistration.register();
            }
            OrbitalControlPlayerMenu.register();
            WeaponPlatformMenu.register();
            HotkeyAction.register(TerminalSessions::stowMainHand, "ae2wtlib_stow");
            if (MOD.CURIOS.isLoaded()) {
                CuriosDataDistributionConnectorAccess.register();
                CuriosOrbitalControlTerminalAccess.register();
            }
            if (MOD.FTB_CHUNKS.isLoaded()) {
                OrbitalClaimHints.install(FtbChunksOrbitalClaimHints::isClaimed);
                Data_Energistics.LOGGER.info("Registered FTB Chunks orbital tactical-map claim hints");
            }
            if (MOD.FTB_ULTIMINE.isLoaded()) {
                Data_Energistics.LOGGER.info("Registering Data Crystal Pickaxe FTB Ultimine duplicate ore integration");
                DataCrystalPickaxeFtbUltimineCompat.init();
            }
        });
    }

    @SubscribeEvent
    public static void loadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(() -> {
            DigitalStorageDepotKeyContainerItemStrategy.registerMissingStrategies();
            GenericKeyItemExportStrategy.registerMissingStrategies();
        });
    }
}
