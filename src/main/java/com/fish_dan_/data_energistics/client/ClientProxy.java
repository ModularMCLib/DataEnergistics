package com.fish_dan_.data_energistics.client;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.Data_Energistics.MOD;
import com.fish_dan_.data_energistics.client.gui.DataEnergisticsTextureEditorResources;
import com.fish_dan_.data_energistics.client.hud.orbital.OrbitalControlHudLayer;
import com.fish_dan_.data_energistics.client.hud.weapon_platform.PlatformShieldHudLayer;
import com.fish_dan_.data_energistics.client.hud.weapon_platform.TacticalHudLayer;
import com.fish_dan_.data_energistics.client.input.ClientKeyActions;
import com.fish_dan_.data_energistics.client.key.AeKeyRenderers;
import com.fish_dan_.data_energistics.client.model.ClientItemModelPropertyRegistrar;
import com.fish_dan_.data_energistics.client.model.ClientModelRegistrar;
import com.fish_dan_.data_energistics.client.particle.RadixLossParticle;
import com.fish_dan_.data_energistics.client.particle.RailSteamParticle;
import com.fish_dan_.data_energistics.client.registry.ClientExtensionRegistrar;
import com.fish_dan_.data_energistics.client.registry.DEItemColors;
import com.fish_dan_.data_energistics.client.registry.DEShaders;
import com.fish_dan_.data_energistics.client.render.ClientRendererRegistrar;
import com.fish_dan_.data_energistics.client.render.domain.DomainRenderCache;
import com.fish_dan_.data_energistics.client.render.item.crossbow.CrossbowModelLoader;
import com.fish_dan_.data_energistics.client.render.item.crossbow.plasma.PlasmaTextureColors;
import com.fish_dan_.data_energistics.client.render.item.sanctifier.model.SanctifierModelLoader;
import com.fish_dan_.data_energistics.client.render.overlay.PlatformDomainRenderer;
import com.fish_dan_.data_energistics.client.render.overlay.PlatformOreRenderer;
import com.fish_dan_.data_energistics.client.render.tooltip.DigitalStorageDepotClientTooltipComponent;
import com.fish_dan_.data_energistics.client.research.ResearchClientEvents;
import com.fish_dan_.data_energistics.client.screen.ClientScreenRegistrar;
import com.fish_dan_.data_energistics.client.terminal.TerminalOverlayClient;
import com.fish_dan_.data_energistics.client.ui.orbital.OrbitalControlClientBindings;
import com.fish_dan_.data_energistics.client.weapon.platform.model.DroneItemModel;
import com.fish_dan_.data_energistics.client.weapon.platform.vision.PlatformVisionRenderer;
import com.fish_dan_.data_energistics.common.data.DEFluids;
import com.fish_dan_.data_energistics.common.data.DEParticles;
import com.fish_dan_.data_energistics.common.data.DEStorageCells;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetLibrary;
import com.fish_dan_.data_energistics.common.item.depot.DigitalStorageDepotTooltipComponent;
import com.fish_dan_.data_energistics.config.client.ConfigurationClientRegistrar;
import com.fish_dan_.data_energistics.integration.entrypoint.client.ClientPluginRegistry;
import com.fish_dan_.data_energistics.integration.library.curios.equipment.client.CuriosDollRendererRegistry;
import com.fish_dan_.data_energistics.integration.library.curios.equipment.client.CuriosWeaponPlatformRenderer;
import com.fish_dan_.data_energistics.integration.map.ftbchunks.client.FtbChunksOrbitalAdapter;
import com.fish_dan_.data_energistics.integration.map.xaero.client.XaeroWorldMapOrbitalAdapter;
import com.fish_dan_.data_energistics.utils.input.SyncedKeyMapping;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

import org.jspecify.annotations.NullMarked;

import java.io.IOException;

@NullMarked
public final class ClientProxy {

    private ClientProxy() {}

    public static void init(IEventBus modEventBus) {
        modEventBus.register(ClientProxy.class);
        DataEnergisticsTextureEditorResources.register(modEventBus);
        OrbitalControlClientBindings.install();
    }

    @SubscribeEvent
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new PlasmaTextureColors());
        event.registerReloadListener((ResourceManagerReloadListener) manager -> AeKeyRenderers.clearColors());
        event.registerReloadListener((ResourceManagerReloadListener) manager -> DomainRenderCache.clear());
        event.registerReloadListener((ResourceManagerReloadListener) manager -> PlatformDomainRenderer.clear());
        event.registerReloadListener((ResourceManagerReloadListener) manager -> PlatformOreRenderer.reload());
        event.registerReloadListener((ResourceManagerReloadListener) manager -> Minecraft.getInstance().execute(PlatformVisionRenderer::reload));
    }

    @SubscribeEvent
    public static void onRegisterShaders(RegisterShadersEvent event) throws IOException {
        DEShaders.register(event);
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        DEItemColors.register(event);
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        ClientExtensionRegistrar.register(event);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(ClientProxy::registerClientSetup);
        Util.ioPool().execute(() -> {
            try {
                DollPresetLibrary.install();
            } catch (IOException | RuntimeException error) {
                Data_Energistics.LOGGER.error("Unable to install the bundled doll skin presets", error);
            }
        });
    }

    @SubscribeEvent
    public static void onLoadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(AeKeyRenderers::register);
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        SyncedKeyMapping.onRegisterKeyBinds(event);
    }

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        ClientScreenRegistrar.register(event);
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        TacticalHudLayer.register(event);
        PlatformShieldHudLayer.register(event);
        OrbitalControlHudLayer.register(event);
    }

    @SubscribeEvent
    public static void onRegisterClientTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(DigitalStorageDepotTooltipComponent.class, DigitalStorageDepotClientTooltipComponent::new);
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(DEParticles.RADIX_REDUNDANCY.get(), RadixLossParticle.Provider::new);
        event.registerSpriteSet(DEParticles.RAIL_STEAM.get(), RailSteamParticle.Provider::new);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        ClientRendererRegistrar.register(event);
    }

    @SubscribeEvent
    public static void onAddPlayerLayers(EntityRenderersEvent.AddLayers event) {
        ClientRendererRegistrar.addLayers(event);
    }

    @SubscribeEvent
    public static void onRegisterGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(Data_Energistics.id("star_shard"), new CrossbowModelLoader());
        event.register(Data_Energistics.id("sanctifier"), new SanctifierModelLoader());
        event.register(Data_Energistics.id("drone"), DroneItemModel.LOADER);
    }

    @SubscribeEvent
    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        ClientModelRegistrar.registerAdditionalModels(event);
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        ClientModelRegistrar.modifyBakingResult(event);
    }

    private static void registerClientSetup() {
        ClientKeyActions.register();
        ClientPluginRegistry.registerPlugins();
        ConfigurationClientRegistrar.register();
        DEStorageCells.registerClientModels();
        RenderType translucent = RenderType.translucent();
        ItemBlockRenderTypes.setRenderLayer(DEFluids.ENDER.get(), translucent);
        ItemBlockRenderTypes.setRenderLayer(DEFluids.FLOWING_ENDER.get(), translucent);
        ItemBlockRenderTypes.setRenderLayer(DEFluids.DATA_CORROSION_LIQUID.get(), translucent);
        ItemBlockRenderTypes.setRenderLayer(DEFluids.FLOWING_DATA_CORROSION_LIQUID.get(), translucent);
        ClientItemModelPropertyRegistrar.register();
        if (MOD.CURIOS.isLoaded()) {
            CuriosDollRendererRegistry.register();
            CuriosWeaponPlatformRenderer.register();
        }
        if (MOD.XAERO_WORLD_MAP.isLoaded()) {
            XaeroWorldMapOrbitalAdapter.register();
        }
        if (MOD.FTB_CHUNKS.isLoaded()) {
            FtbChunksOrbitalAdapter.register();
        }
        NeoForge.EVENT_BUS.register(new ResearchClientEvents());
        // The terminal's high-priority input handlers run after the synced key handlers registered for items.
        NeoForge.EVENT_BUS.register(TerminalOverlayClient.class);
    }
}
