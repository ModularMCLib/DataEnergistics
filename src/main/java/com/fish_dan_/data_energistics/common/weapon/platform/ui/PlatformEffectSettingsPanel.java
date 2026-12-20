package com.fish_dan_.data_energistics.common.weapon.platform.ui;

import com.fish_dan_.data_energistics.common.weapon.platform.model.PlatformUnlocks.Feature;
import com.fish_dan_.data_energistics.common.weapon.platform.network.EffectSettingsRpc;
import com.fish_dan_.data_energistics.common.weapon.platform.protocol.PlatformSnapshot;
import com.fish_dan_.data_energistics.common.weapon.platform.ui.WeaponPlatformStyle.Frame;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.EnumMap;

/** Registry-backed effect controls grouped into independently enabled and collapsible categories. */
final class PlatformEffectSettingsPanel extends WeaponPlatformScrollView {

    private final EnumMap<MobEffectCategory, CategoryGroup> groups = new EnumMap<>(MobEffectCategory.class);
    private final UIElement pinnedHeading = new UIElement();
    private final WeaponPlatformToggleRow pinnedMaster;
    private final Button pinnedFold = new Button();
    private MobEffectCategory pinnedCategory = MobEffectCategory.BENEFICIAL;
    private boolean restoreScrollPending;
    private float pendingScrollOffset;

    PlatformEffectSettingsPanel() {
        addClass("platform-effect-settings");
        pinnedHeading.addClass("platform-effect-sticky-heading");
        pinnedMaster = createMaster(categoryName(pinnedCategory), on -> setCategorySuppressed(pinnedCategory, on));
        pinnedMaster.addClass("platform-effect-category-master");
        pinnedFold.addClass("platform-action");
        pinnedFold.addClass("platform-effect-category-fold");
        pinnedFold.setOnClick(event -> groups.get(pinnedCategory).toggleExpanded());
        pinnedHeading.addChildren(pinnedMaster, pinnedFold);
        addChild(pinnedHeading);

        UIElement content = new UIElement();
        content.addClass("platform-effect-categories");
        for (MobEffectCategory category : MobEffectCategory.values()) {
            CategoryGroup group = createGroup(category);
            groups.put(category, group);
            content.addChild(group.element);
        }
        for (var entry : BuiltInRegistries.MOB_EFFECT.entrySet()) {
            ResourceLocation id = entry.getKey().location();
            MobEffect effect = entry.getValue();
            CategoryGroup group = groups.get(effect.getCategory());
            group.rows.put(id, createEffectRow(id, effect));
        }
        for (var group : groups.values()) {
            var ordered = new ObjectArrayList<>(group.rows.values());
            ordered.sort((first, second) -> first.label.getValue().getString()
                    .compareToIgnoreCase(second.label.getValue().getString()));
            for (var row : ordered) group.effects.addChild(row);
        }

        groups.get(MobEffectCategory.BENEFICIAL).setExpanded(true);
        for (var entry : groups.entrySet())
            if (entry.getKey() != MobEffectCategory.BENEFICIAL) entry.getValue().setExpanded(false);
        addScrollViewChild(content);
        addEventListener(UIEvents.TICK, event -> updatePinnedHeading());
        updatePinnedHeading();
    }

    void bind(PlatformSnapshot snapshot) {
        boolean researched = snapshot.unlocks().has(Feature.EFFECT_SUPPRESSION);
        for (var group : groups.values()) {
            group.master.setActive(researched);
            boolean allSuppressed = !group.rows.isEmpty();
            var rows = group.rows.object2ObjectEntrySet().fastIterator();
            while (rows.hasNext()) {
                var entry = rows.next();
                var row = entry.getValue();
                boolean suppressed = snapshot.effects().suppresses(entry.getKey());
                if (row.toggle.isOn() != suppressed) {
                    row.toggle.setOn(suppressed, false);
                    setEffectTooltip(row, suppressed);
                }
                row.setActive(researched);
                allSuppressed &= suppressed;
            }
            group.master.toggle.setOn(allSuppressed, false);
            setCategoryTooltip(group.master, allSuppressed);
        }
        CategoryGroup pinned = groups.get(pinnedCategory);
        pinnedMaster.setActive(researched);
        pinnedMaster.toggle.setOn(pinned.master.toggle.isOn(), false);
        setCategoryTooltip(pinnedMaster, pinned.master.toggle.isOn());
        updatePinnedFold();
    }

    private CategoryGroup createGroup(MobEffectCategory category) {
        UIElement group = new UIElement();
        group.addClass("platform-effect-category-group");
        UIElement heading = new UIElement();
        heading.addClass("platform-effect-category-heading");
        WeaponPlatformToggleRow master = createMaster(categoryName(category), on -> setCategorySuppressed(category, on));
        master.addClass("platform-effect-category-master");

        Button fold = new Button();
        fold.addClass("platform-action");
        fold.addClass("platform-effect-category-fold");
        fold.setOnClick(event -> groups.get(category).toggleExpanded());
        UIElement divider = new UIElement();
        divider.addClass("platform-effect-category-divider");
        divider.setAllowHitTest(false);
        heading.addChildren(master, fold, divider);

        UIElement effects = new UIElement();
        effects.addClass("platform-effect-category-effects");
        Frame.EFFECT.addTo(effects);
        group.addChildren(heading, effects);
        return new CategoryGroup(category, group, heading, master, fold, effects);
    }

    private WeaponPlatformToggleRow createMaster(Component name, BooleanConsumer onChanged) {
        var master = new WeaponPlatformToggleRow(name, onChanged);
        master.toggle.setOnSwitchChanged(on -> setCategoryTooltip(master, on));
        setCategoryTooltip(master, false);
        return master;
    }

    private static WeaponPlatformToggleRow createEffectRow(ResourceLocation id, MobEffect effect) {
        var row = new WeaponPlatformToggleRow(effect.getDisplayName(),
                on -> RPCPacketDistributor.rpcToServer(EffectSettingsRpc.TOGGLE, id));
        row.toggle.setOnSwitchChanged(on -> setEffectTooltip(row, on));
        row.addClass("platform-effect-row");
        setEffectTooltip(row, false);
        return row;
    }

    private static void setCategoryTooltip(WeaponPlatformToggleRow master, boolean suppressed) {
        Component name = master.label.getValue();
        master.style(
                style -> style
                        .tooltips(Component.translatable(
                                suppressed ? "gui.data_energistics.weapon_platform.effect_category.suppressed_tooltip" :
                                        "gui.data_energistics.weapon_platform.effect_category.not_all_suppressed_tooltip",
                                name)));
    }

    private static void setEffectTooltip(WeaponPlatformToggleRow row, boolean suppressed) {
        row.style(style -> style
                .tooltips(Component.translatable(suppressed ? "gui.data_energistics.weapon_platform.effect.suppressed_tooltip" :
                        "gui.data_energistics.weapon_platform.effect.allowed_tooltip")));
    }

    private static void setCategorySuppressed(MobEffectCategory category, boolean suppressed) {
        RPCPacketDistributor.rpcToServer(EffectSettingsRpc.CATEGORY, category, suppressed);
    }

    private void updatePinnedHeading() {
        if (restoreScrollPending && viewPort.getContentHeight() > 0) {
            float range = Math.max(0, getContainerHeight() - viewPort.getContentHeight());
            verticalScroller.setNormalizedValue(range == 0 ? 0 : Math.clamp(pendingScrollOffset / range, 0, 1));
            restoreScrollPending = false;
        }
        if (viewPort.getSizeHeight() <= 0) return;
        float visibleTop = viewPort.getPositionY();
        MobEffectCategory visibleCategory = pinnedCategory;
        for (var group : groups.values()) {
            if (group.heading.getPositionY() <= visibleTop) visibleCategory = group.category;
        }
        if (visibleCategory != pinnedCategory) {
            pinnedCategory = visibleCategory;
            var master = groups.get(pinnedCategory).master;
            pinnedMaster.label.setValue(master.label.getValue());
            pinnedMaster.setActive(master.isActive());
            setCategoryTooltip(pinnedMaster, master.toggle.isOn());
            updatePinnedFold();
        }
        CategoryGroup group = groups.get(pinnedCategory);
        boolean pinMaster = group.expanded &&
                group.heading.getPositionY() + group.heading.getSizeHeight() <= viewPort.getPositionY();
        if (pinnedHeading.isDisplayed() != pinMaster) {
            setPinned(pinMaster);
        }
        boolean suppressed = group.master.toggle.isOn();
        if (pinnedMaster.toggle.isOn() != suppressed) pinnedMaster.toggle.setOn(suppressed, false);
    }

    private void setPinned(boolean pinned) {
        float range = Math.max(0, getContainerHeight() - viewPort.getContentHeight());
        pendingScrollOffset = verticalScroller.getNormalizedValue() * range;
        restoreScrollPending = true;
        if (pinned) addClass("platform-effect-sticky-active");
        else removeClass("platform-effect-sticky-active");
        pinnedHeading.setDisplay(pinned);
    }

    private void updatePinnedFold() {
        boolean expanded = groups.get(pinnedCategory).expanded;
        pinnedFold.setText(Component.literal(expanded ? "-" : "+"));
        pinnedFold.style(style -> style
                .tooltips(Component.translatable(expanded ? "gui.data_energistics.weapon_platform.effect_category.collapse" :
                        "gui.data_energistics.weapon_platform.effect_category.expand")));
    }

    private static Component categoryName(MobEffectCategory category) {
        return Component.translatable(switch (category) {
            case BENEFICIAL -> "gui.data_energistics.weapon_platform.effect_category.beneficial";
            case HARMFUL -> "gui.data_energistics.weapon_platform.effect_category.harmful";
            case NEUTRAL -> "gui.data_energistics.weapon_platform.effect_category.neutral";
        });
    }

    private final class CategoryGroup {

        private final MobEffectCategory category;
        private final UIElement element;
        private final UIElement heading;
        private final WeaponPlatformToggleRow master;
        private final Button fold;
        private final UIElement effects;
        private final Object2ObjectLinkedOpenHashMap<ResourceLocation, WeaponPlatformToggleRow> rows = new Object2ObjectLinkedOpenHashMap<>();
        private boolean expanded;

        private CategoryGroup(MobEffectCategory category, UIElement element, UIElement heading, WeaponPlatformToggleRow master,
                              Button fold, UIElement effects) {
            this.category = category;
            this.element = element;
            this.heading = heading;
            this.master = master;
            this.fold = fold;
            this.effects = effects;
        }

        private void toggleExpanded() {
            setExpanded(!expanded);
            updatePinnedHeading();
            updatePinnedFold();
        }

        private void setExpanded(boolean expanded) {
            this.expanded = expanded;
            effects.setDisplay(expanded);
            fold.setText(Component.literal(expanded ? "-" : "+"));
            fold.style(style -> style.tooltips(
                    Component.translatable(expanded ? "gui.data_energistics.weapon_platform.effect_category.collapse" :
                            "gui.data_energistics.weapon_platform.effect_category.expand")));
        }
    }
}
