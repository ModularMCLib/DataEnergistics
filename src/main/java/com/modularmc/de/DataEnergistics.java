package com.modularmc.de;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.data.loading.DatagenModLoader;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import com.modularmc.de.api.DataEnergisticsAPI;
import com.modularmc.de.common.CommonProxy;
import com.modularmc.mmclutils.utils.StringUtils;
import com.mojang.serialization.Codec;
import lombok.Getter;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.nio.file.Path;
import java.util.function.Supplier;

@Mod(DataEnergistics.MOD_ID)
@NullMarked
public final class DataEnergistics {

    public static final String MOD_ID = "datae";
    public static final String MOD_NAME = "Data Energistics";
    public static final Logger LOGGER = LogManager.getLogger(MOD_NAME);
    public static final Path DATAE_FOLDER = getGameDir().resolve(MOD_ID);

    private static final Identifier TEMPLATE_ID = Identifier.fromNamespaceAndPath(MOD_ID, "");
    public static final Codec<Identifier> DATAE_ID = Codec.STRING.comapFlatMap(
            value -> Identifier.read(appendIdString(value)),
            id -> MOD_ID.equals(id.getNamespace()) ? id.getPath() : id.toString());

    @Getter(onMethod_ = @ApiStatus.Internal)
    private final IEventBus modBus;

    public DataEnergistics(IEventBus modBus) {
        this.modBus = modBus;
        DataEnergisticsAPI.initialize(this);
        CommonProxy.init();
    }

    public static Identifier id(String path) {
        if (path.isBlank()) {
            return TEMPLATE_ID;
        }

        int separator = path.indexOf(':');
        if (separator > 0) {
            return Identifier.parse(path);
        }
        if (separator == 0) {
            path = path.substring(1);
        }
        if (StringUtils.hasUpperCase(path)) {
            path = StringUtils.toLowerUnderscore(path);
        }
        return TEMPLATE_ID.withPath(path);
    }

    public static String appendIdString(String id) {
        int separator = id.indexOf(':');
        if (separator > 0) {
            return id;
        }
        return separator == 0 ? MOD_ID + id : MOD_ID + ":" + id;
    }

    public static boolean isProd() {
        return FMLLoader.getCurrent().isProduction();
    }

    public static boolean isDev() {
        return !isProd();
    }

    public static boolean isDataGen() {
        return DatagenModLoader.isRunningDataGen();
    }

    public static Path getGameDir() {
        return FMLLoader.getCurrent().getGameDir();
    }

    public static @Nullable MinecraftServer getMinecraftServer() {
        return ServerLifecycleHooks.getCurrentServer();
    }

    public static boolean isModLoaded(String modId) {
        ModList modList = ModList.get();
        return modList != null ? modList.isLoaded(modId) :
                FMLLoader.getCurrent().getLoadingModList().getModFileById(modId) != null;
    }

    /** Reports the physical distribution, independently of the calling thread. */
    public static boolean isClientSide() {
        return FMLLoader.getCurrent().getDist().isClient();
    }

    public static boolean isClientThread() {
        if (!isClientSide()) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        return client != null && client.isSameThread();
    }

    /** Resolves the supplied client callback only on the physical client. */
    public static void runOnClient(Supplier<Runnable> action) {
        if (isClientSide()) {
            action.get().run();
        }
    }

    public static boolean canGetServerLevel() {
        if (isClientSide()) {
            Minecraft client = Minecraft.getInstance();
            return client != null && client.level != null;
        }

        MinecraftServer server = getMinecraftServer();
        return server != null && server.isRunning() &&
                !server.isStopped() && !server.isShutdown() && !server.isCurrentlySaving();
    }

    public enum Mods {

        EMI("emi"),
        JEI("jei"),
        AE2("ae2"),
        GUIDEME("guideme"),
        AE2WT("ae2wtlib");

        /** True when discovery found all mod IDs required by this integration. */
        @Getter
        private final boolean loaded;

        Mods(String... modIds) {
            // NeoForge completes discovery before loading game classes.
            var loadingMods = FMLLoader.getCurrent().getLoadingModList();
            for (String modId : modIds) {
                if (loadingMods.getModFileById(modId) == null) {
                    loaded = false;
                    return;
                }
            }
            loaded = true;
        }

        public static boolean isAnyRecipeViewerLoaded() {
            return EMI.isLoaded() || JEI.isLoaded();
        }
    }
}
