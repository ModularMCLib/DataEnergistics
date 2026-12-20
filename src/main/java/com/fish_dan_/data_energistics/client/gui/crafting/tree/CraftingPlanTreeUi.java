package com.fish_dan_.data_energistics.client.gui.crafting.tree;

import com.fish_dan_.data_energistics.Data_Energistics;

import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.utils.AssetFiles;
import com.lowdragmc.lowdraglib2.utils.AssetMounts;

import java.io.File;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

/** Loads this page's own declarative layout, independent of AE2 screen styles and optional tree mods. */
public final class CraftingPlanTreeUi {

    private CraftingPlanTreeUi() {}

    public static UI load() {
        var layout = new File(AssetMounts.directoryOf(Data_Energistics.MOD_ID), "ui/crafting/plan_tree.xml");
        try (var input = AssetFiles.open(layout)) {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setExpandEntityReferences(false);
            return UI.of(factory.newDocumentBuilder().parse(input));
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot load the crafting plan tree layout from " + layout, failure);
        }
    }

    public static <T extends UIElement> T element(UI ui, String id, Class<T> type) {
        return ui.selectId(id, type).findFirst().orElseThrow(() -> new IllegalStateException("Missing plan-tree layout element " + id));
    }
}
