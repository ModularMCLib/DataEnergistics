package com.fish_dan_.data_energistics.common.weapon.platform.ui.configuration;

import com.fish_dan_.data_energistics.common.weapon.platform.model.GunAmmunition;
import com.fish_dan_.data_energistics.common.weapon.platform.model.GunForm;
import com.fish_dan_.data_energistics.common.weapon.platform.network.GunSettingsRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.GunSnapshot;

import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.function.IntSupplier;

/** Floating-gun-specific circuit layout. Other weapon bindings choose their own component and texture. */
public final class FloatingGunConfigurationPanel extends WeaponConfigurationPanel {

    private final ObjectList<Effect> effects = new ObjectArrayList<>(GunAmmunition.SPECIAL.size());
    private final UIElement medical = new UIElement();

    public FloatingGunConfigurationPanel(Player player, IntSupplier slot) {
        addClass("platform-floating-gun-configuration");
        UIElement circuitLayer = new UIElement();
        circuitLayer.addClass("platform-gun-circuit-layer");
        circuitLayer.setAllowHitTest(false);
        decoration(circuitLayer, "platform-gun-frame", "platform-gun-frame-outer");
        decoration(circuitLayer, "platform-gun-frame", "platform-gun-frame-inner");
        UIElement circuit = new UIElement();
        circuit.addClass("platform-gun-circuit");
        circuit.setAllowHitTest(false);
        circuitLayer.addChild(circuit);
        UIElement previewFrame = new UIElement();
        previewFrame.addClass("platform-gun-preview-frame");
        previewFrame.setAllowHitTest(false);
        circuitLayer.addChild(previewFrame);
        addChildAt(circuitLayer, 0);
        for (var effect : GunAmmunition.SPECIAL) {
            int index = effects.size();
            UIElement frame = new UIElement();
            frame.addClass("platform-ammunition-frame");
            frame.addClass(index % 2 == 0 ? "platform-ammunition-frame-left" : "platform-ammunition-frame-right");
            frame.addClass(index < 2 ? "platform-ammunition-frame-top" : "platform-ammunition-frame-bottom");
            frame.setAllowHitTest(false);
            decoration(frame, "platform-ammunition-joint", "platform-ammunition-joint-horizontal");
            decoration(frame, "platform-ammunition-joint", "platform-ammunition-joint-vertical");
            circuitLayer.addChild(frame);
            Button button = new Button();
            effects.add(new Effect(effect, button, frame));
            button.noText();
            button.style(style -> style.tooltips(Component.translatable(effect.tooltipKey)));
            button.addClass("platform-ammunition");
            button.addClass(index % 2 == 0 ? "platform-ammunition-left" : "platform-ammunition-right");
            button.addClass(index < 2 ? "platform-ammunition-top" : "platform-ammunition-bottom");
            UIElement icon = new UIElement();
            icon.setAllowHitTest(false);
            icon.style(style -> style.backgroundTexture(new ItemStackTexture(effect.key.wrapForDisplayOrFilter())));
            icon.addClass("platform-ammunition-icon");
            button.addChild(icon);
            button.setOnClick(event -> GunSettingsRpc.selectAmmunition(player, slot.getAsInt(), effect));
            addChild(button);
        }
        medical.style(style -> style.backgroundTexture(new ItemStackTexture(GunAmmunition.BINARY.key.wrapForDisplayOrFilter()))
                .tooltips(Component.translatable("gui.data_energistics.weapon_platform.medical_ammunition")));
        medical.addClass("platform-medical-ammunition");
        addChild(medical);
    }

    private static void decoration(UIElement parent, String group, String style) {
        var element = new UIElement();
        element.addClasses(group, style);
        element.setAllowHitTest(false);
        parent.addChild(element);
    }

    @Override
    public void bind(@Nullable GunSnapshot gun) {
        super.bind(gun);
        boolean healing = gun != null && gun.form() == GunForm.MEDICAL;
        boolean available = gun != null && !healing;
        var selected = gun == null ? null : gun.settings().ammunition();
        for (var effect : effects) {
            effect.button.setDisplay(available);
            effect.frame.setDisplay(available || healing && effect.ammunition == GunAmmunition.BINARY);
            if (selected == effect.ammunition) effect.button.addClass("selected");
            else effect.button.removeClass("selected");
        }
        medical.setDisplay(healing);
    }

    private record Effect(GunAmmunition ammunition, Button button, UIElement frame) {}
}
