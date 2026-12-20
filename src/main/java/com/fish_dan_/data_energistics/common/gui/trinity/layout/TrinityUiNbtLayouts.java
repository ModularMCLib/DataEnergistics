package com.fish_dan_.data_energistics.common.gui.trinity.layout;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.api.gui.style.DEStylesheets;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.UITemplate;
import com.lowdragmc.lowdraglib2.utils.FileUtility;

import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;

import java.io.FileNotFoundException;

/**
 * Loads packaged LDLib2 UI templates from the mod JAR on both logical sides.
 */
public final class TrinityUiNbtLayouts {

    private static final String ROOT_PATH = "ui/trinity/";

    private TrinityUiNbtLayouts() {}

    /**
     * Loads one uncompressed editor-generated UI template and preserves its decoding failure.
     */
    public static UI load(String name) {
        return loadTemplate(name).createUI();
    }

    /**
     * Applies one editor-generated template to a lifecycle-owned root supplied by the hosted UI framework.
     */
    public static void init(String name, UIElement root) {
        loadTemplate(name).initUI(root);
    }

    private static UITemplate loadTemplate(String name) {
        if (name.isBlank()) {
            throw new IllegalArgumentException("Trinity NBT layout name must not be blank");
        }

        DEStylesheets.SHARED_BACKPACK.get();
        ResourceLocation location = Data_Energistics.id(ROOT_PATH + name + ".ui.nbt");
        try {
            // The menu builds slots on both sides. A client resource pack must not change their order.
            var mod = ModList.get().getModFileById(location.getNamespace()).getFile();
            var path = mod.findResource("assets", location.getNamespace(), location.getPath());
            var wrapper = FileUtility.readNbt(path);
            if (wrapper == null) throw new FileNotFoundException(path.toString());
            if (!"ui".equals(wrapper.getString("type"))) {
                throw new IllegalArgumentException("Expected LDLib2 resource type 'ui', found '" +
                        wrapper.getString("type") + "'");
            }
            if (!wrapper.contains("data", Tag.TAG_COMPOUND)) {
                throw new IllegalArgumentException("LDLib2 UI resource is missing its compound data payload");
            }

            return UITemplate.CODEC
                    .parse(
                            Platform.getFrozenRegistry().createSerializationContext(NbtOps.INSTANCE),
                            wrapper.getCompound("data"))
                    .getOrThrow();
        } catch (Exception failure) {
            String message = "Unable to load Trinity NBT layout '" + name + "' from " + location +
                    " (runtime " + runtimeSide() + ")";
            Data_Energistics.LOGGER.error(message, failure);
            throw new IllegalStateException(message, failure);
        }
    }

    private static String runtimeSide() {
        return FMLEnvironment.dist + "/" + Thread.currentThread().getName();
    }
}
