package com.fish_dan_.data_energistics.api.gui;

import com.fish_dan_.data_energistics.Data_Energistics;

import com.lowdragmc.lowdraglib2.editor.resource.FilePath;
import com.lowdragmc.lowdraglib2.editor.resource.UIResource;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.UITemplate;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager;
import com.lowdragmc.lowdraglib2.utils.AssetMounts;
import com.lowdragmc.lowdraglib2.utils.XmlUtils;

import net.minecraft.resources.ResourceLocation;

import org.jspecify.annotations.NullMarked;

import java.io.File;

/** Stable resource IDs. LDLib2 owns decoding, caching and reloads. */
@NullMarked
public final class DEUiResources {

    private DEUiResources() {}

    public enum Sheet {

        CRAFTING_PLAN_TREE("lss/crafting_plan_tree.lss"),
        DOLL("lss/doll.lss"),
        PLAYER_TERMINAL("lss/player_terminal.lss"),
        SHARED_BACKPACK("lss/shared_backpack.lss"),
        TRINITY("lss/trinity_ui.lss"),
        WEAPON_PLATFORM("lss/weapon_platform.lss");

        private final ResourceLocation id;

        Sheet(String path) {
            id = Data_Energistics.id(path);
        }

        /** Look up the current sheet on each open. Dedicated servers have no client stylesheet listener. */
        public Stylesheet get() {
            return StylesheetManager.INSTANCE.getStylesheetSafe(id);
        }
    }

    public enum Template {

        AUTO_BUILD("ui/auto_build.ui.nbt"),
        CRAFT_CONFIRM("ui/craft_confirm.ui.nbt"),
        DATA_CORE("ui/data_core.ui.nbt"),
        INFORMATION_EXCHANGE_DEPOT("ui/information_exchange_depot.ui.nbt"),
        PATTERN("ui/pattern.ui.nbt"),
        PATTERN_CORE("ui/pattern_core.ui.nbt"),
        PRIORITY("ui/priority.ui.nbt"),
        STORAGE("ui/storage.ui.nbt"),
        XEI_AUTO_BUILD("ui/xei_auto_build.ui.nbt");

        private final ResourceLocation id;
        private final FilePath path;

        Template(String resource) {
            id = Data_Energistics.id(resource);
            path = new FilePath(id);
        }

        /** Use createUI or initUI on the menu thread. Never mutate the shared template. */
        public UITemplate get() {
            var key = AssetMounts.get(id.getNamespace()) == null ? path : new FilePath(new File(AssetMounts.directoryOf(id.getNamespace()), id.getPath()));
            var template = UIResource.INSTANCE.getResourceInstance().getResource(key);
            if (template == null || template == UITemplate.missing()) {
                throw new IllegalStateException("Missing or invalid LDLib2 UI template " + id);
            }
            return template;
        }
    }

    public enum Xml {

        CRAFTING_PLAN_TREE("ui/plan_tree.xml");

        private final ResourceLocation id;

        Xml(String path) {
            id = Data_Energistics.id(path);
        }

        /** Creates a new client tree for each screen, failing at the missing or invalid resource. */
        public UI createUI() {
            var document = XmlUtils.loadXml(id);
            if (document == null) throw new IllegalStateException("Missing or invalid LDLib2 UI document " + id);
            return UI.of(document);
        }
    }

    /** Looks up an element within one layout, including detached roots and IDs reused in sibling windows. */
    public static <T extends UIElement> T require(UIElement root, String id, Class<T> type) {
        return root.selectId(id, type).findFirst().orElseThrow(() -> new IllegalStateException("Missing " + type.getSimpleName() + " with id " + id));
    }
}
