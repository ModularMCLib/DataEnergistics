package com.fish_dan_.data_energistics.common.weapon.platform.ui.configuration;

import com.fish_dan_.data_energistics.common.weapon.platform.protocol.GunSnapshot;

import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

/** Default weapon configuration component. Subtypes add their own controls while reusing the item preview. */
public class WeaponConfigurationPanel extends UIElement {

    private final ItemStackTexture model = new ItemStackTexture();

    public WeaponConfigurationPanel() {
        addClass("platform-weapon-configuration");
        setAllowHitTest(false);
        UIElement preview = new UIElement();
        preview.addClass("platform-weapon-preview");
        preview.setAllowHitTest(false);
        UIElement icon = new UIElement();
        icon.style(style -> style.backgroundTexture(model));
        icon.addClass("platform-weapon-model");
        icon.setAllowHitTest(false);
        preview.addChild(icon);
        addChild(preview);
    }

    /** Update the preview for an occupied, expanded row on the client thread. */
    public void bind(GunSnapshot gun) {
        model.setItems(gun.item());
    }
}
