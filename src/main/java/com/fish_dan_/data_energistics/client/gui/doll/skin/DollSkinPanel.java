package com.fish_dan_.data_energistics.client.gui.doll.skin;

import com.fish_dan_.data_energistics.common.doll.skin.DollPresetLibrary;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetTab;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresets;
import com.fish_dan_.data_energistics.common.doll.skin.SkinEntry;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.gui.doll.DollUi;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollActionPayload.Action;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.PresetEdit;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class DollSkinPanel {

    private static final int GALLERY_PAGE_SIZE = 24;
    private static final int PRESET_SCROLL_PIXELS = 24;

    private final DollMenu menu;
    private final ScrollerView presetsView = new ScrollerView() {

        @Override
        protected void onScrollWheel(UIEvent event) {
            double delta = event.deltaX != 0 ? event.deltaX : event.deltaY;
            float overflow = getContainerWidth() - viewPort.getContentWidth();
            if (delta == 0 || overflow <= 0) return;
            horizontalScroller.setValue(horizontalScroller.getValue() - (float) (delta * PRESET_SCROLL_PIXELS / overflow));
        }
    };
    private final DollEntity model;
    private final ScrollerView gallery = new ScrollerView();
    private final Button apply;
    private final Button arms;
    private final Button visibility;
    private final Button delete;
    private final Button edit;
    private final Button nextGallery;
    private final DollPresetEditor editor;
    private DollAppearance selected;
    private DollAppearance observed;
    private @Nullable UUID group;
    private @Nullable UUID variant;
    private long revision = -1;
    private @Nullable UUID revealPreset;
    private int galleryPage;

    public DollSkinPanel(DollMenu menu, UIElement parent, UIElement cards, UIElement skins, UIElement controls, UIElement actions) {
        this.menu = menu;
        this.model = DollSkinModel.createPreview(menu.getPlayer().level());
        presetsView.addClass("doll-presets-scroll");
        presetsView.scrollerStyle(style -> style.mode(ScrollerMode.HORIZONTAL)
                .horizontalScrollDisplay(ScrollDisplay.NEVER).verticalScrollDisplay(ScrollDisplay.NEVER));
        presetsView.viewPort(view -> view.layout(layout -> layout.paddingAll(0)).style(style -> style.backgroundTexture(IGuiTexture.EMPTY)));
        cards.addChild(presetsView);
        gallery.addClass("doll-variants");
        gallery.scrollerStyle(style -> style.mode(ScrollerMode.HORIZONTAL)
                .horizontalScrollDisplay(ScrollDisplay.NEVER).verticalScrollDisplay(ScrollDisplay.NEVER)
                .scrollerViewStyle(0).minScrollPixel(41).maxScrollPixel(41));
        gallery.viewPort(view -> view.layout(layout -> layout.paddingAll(0)).style(style -> style.backgroundTexture(IGuiTexture.EMPTY)));
        apply = DollUi.iconButton("doll-apply", () -> menu.request(Action.APPEARANCE, selected));
        apply.style(style -> style.tooltips(DollSkinDialogs.text("apply")));
        arms = button("doll-arms", "skin_wide", this::toggleArms);
        visibility = button("doll-visibility", "skin_private", this::switchVisibility);
        delete = DollUi.iconButton("doll-tab-delete", () -> removeSelection(parent));
        edit = button("doll-preset-edit-action", "skin_tab_edit", this::editSelection);
        nextGallery = styled("doll-gallery-page", Component.literal("›"), () -> {
            galleryPage++;
            gallery.horizontalScroller.setValue(0.0F);
            rebuild();
        });
        UIElement imports = new UIElement().addClass("doll-import-tools");
        UIElement appearance = new UIElement().addClass("doll-appearance-tools").addChildren(delete, edit);
        editor = new DollPresetEditor(menu, parent, controls, imports, appearance, this::rebuild);
        imports.addChild(visibility);
        appearance.addChild(arms);
        skins.addChild(gallery);
        controls.addChildren(imports, appearance, nextGallery);
        actions.addChild(apply);
        updateApplied(menu.getView().appearance());
        rebuild();
    }

    public DollAppearance getSelection() {
        var preview = editor.getPreview();
        return preview == null ? selected : preview;
    }

    private void toggleArms() {
        if (editor.isEditing()) editor.toggleArms();
        else selected = new DollAppearance(selected.skin(), !selected.slim());
        rebuild();
    }

    private void removeSelection(UIElement parent) {
        var tab = ClientDollSkins.getTab(group);
        if (tab != null && variant == null) {
            DollSkinDialogs.confirmRemoval(menu, parent, tab.id(),
                    Component.translatable("doll.data_energistics.skin_tab_delete_confirm", tabTitle(tab)),
                    new DollSkinPackets.Request(DollSkinPackets.Action.DELETE_TAB, menu.containerId, tab.id(), "", false));
            return;
        }
        if (group != null && tab == null) return;
        selected.skin().ifPresent(id -> {
            var entry = ClientDollSkins.getEntry(id);
            var builtin = DollPresetLibrary.getVariant(id);
            var name = builtin != null ? Component.translatable(builtin.label()) :
                    Component.literal(entry == null ? id.toString() : entry.name());
            String key = tab == null ? "skin_library_remove_confirm" : "skin_variant_remove_confirm";
            DollSkinDialogs.confirmRemoval(menu, parent, id, Component.translatable("doll.data_energistics." + key, name),
                    new DollSkinPackets.RemoveSkin(menu.containerId, Optional.ofNullable(group), id));
        });
    }

    private void editSelection() {
        var tab = ClientDollSkins.getTab(group);
        if (tab == null) return;
        var previous = Optional.ofNullable(variant);
        editor.begin(previous.isPresent() ? PresetEdit.VARIANT : PresetEdit.BASE, tab.id(), previous, selected);
        rebuild();
    }

    public void refresh() {
        var applied = menu.getView().appearance();
        long currentRevision = ClientDollSkins.getRevision();
        boolean changed = revision != currentRevision;
        DollSkinPackets.Result reply;
        while ((reply = ClientDollSkins.pollResponse()) != null) {
            if (reply.menuId() != menu.containerId) continue;
            if (DollSkinDialogs.receive(menu, reply) && !editor.isEditing()) {
                var entry = ClientDollSkins.getEntry(reply.id());
                if (entry != null) {
                    selectAppearance(appearance(entry));
                    ClientDollSkins.prioritizePreview(entry);
                    if (group == null) revealPreset = DollSkinPackets.NONE;
                }
            }
            var saved = editor.receive(reply);
            if (reply.outcome() == DollSkinPackets.Outcome.PREVIEW_READY && editor.getPreview() != null) {
                gallery.horizontalScroller.setValue(0.0F);
            }
            if (saved != null) {
                if (saved.edit() != PresetEdit.VARIANT || !saved.tabId().equals(group)) focusTab(saved.tabId());
                selected = saved.appearance();
                if (saved.edit() == PresetEdit.ADD_VARIANT || saved.edit() == PresetEdit.VARIANT) {
                    variant = selected.skin().orElseThrow();
                }
            }
        }
        editor.tick();
        boolean removedGroup = changed && group != null && ClientDollSkins.getTab(group) == null && ClientDollSkins.getPresets().stream().noneMatch(preset -> preset.account().equals(group));
        if (removedGroup) editor.close();
        if (!applied.equals(observed)) {
            updateApplied(applied);
            changed = true;
        } else if (removedGroup) {
            openGroup(null);
            selected = DollAppearance.DEFAULT;
        } else if (changed && group == null && selected.skin().filter(ClientDollSkins::isHidden).isPresent()) {
            selected = applied.skin().equals(selected.skin()) ? applied : DollAppearance.DEFAULT;
        } else if (changed && variant != null) {
            var tab = ClientDollSkins.getTab(group);
            if (tab != null && !tab.hasVariant(variant)) {
                variant = null;
                selected = tab.base();
            }
        }
        if (changed) {
            revision = currentRevision;
            rebuild();
        }
    }

    private void updateApplied(DollAppearance appearance) {
        observed = appearance;
        selectAppearance(appearance);
    }

    private void selectAppearance(DollAppearance appearance) {
        selected = appearance;
        var tab = ClientDollSkins.getTab(group);
        if (tab != null) {
            if (tab.base().skin().equals(appearance.skin())) {
                if (!Objects.equals(variant, appearance.skin().orElse(null))) variant = null;
                return;
            }
            if (appearance.skin().filter(tab::hasVariant).isPresent()) {
                variant = appearance.skin().orElseThrow();
                return;
            }
        }
        openGroup(null);
        if (appearance.skin().isEmpty()) return;
        UUID id = appearance.skin().orElseThrow();
        var presets = ClientDollSkins.getPresets();
        for (var preset : presets) {
            if (!preset.account().equals(id) && !preset.variants().contains(id)) continue;
            focusTab(preset.account());
            return;
        }
        for (var personal : ClientDollSkins.getTabs()) {
            if (!personal.hasVariant(id) && !personal.base().skin().filter(id::equals).isPresent()) continue;
            focusTab(personal.id());
            if (!personal.base().skin().filter(id::equals).isPresent()) variant = id;
            return;
        }
    }

    private void focusTab(UUID id) {
        openGroup(id);
        revealPreset = id;
    }

    private void openGroup(@Nullable UUID preset) {
        group = preset;
        variant = null;
        revealPreset = null;
        galleryPage = 0;
        gallery.horizontalScroller.setValue(0.0F);
    }

    private void rebuild() {
        var presets = ClientDollSkins.getPresets();
        presetsView.clearAllScrollViewChildren();
        for (var preset : presets) {
            UUID account = preset.account();
            var info = ClientDollSkins.getEntry(account);
            Component name = info == null ? DollSkinDialogs.text("skin_loading") : Component.literal(info.name());
            addPresetCard(account, name, info == null ? null : appearance(info));
        }
        for (var tab : ClientDollSkins.getTabs()) {
            addPresetCard(tab.id(), tabTitle(tab), tab.base());
        }
        addPresetCard(null, DollSkinDialogs.text("skin_library"), DollAppearance.DEFAULT);
        var newTab = skinCard(DollSkinDialogs.text("skin_new"), DollAppearance.DEFAULT, true, () -> {
            editor.begin(PresetEdit.CREATE, DollSkinPackets.NONE, Optional.empty(), null);
            rebuild();
        });
        if (editor.isEditing(PresetEdit.CREATE)) newTab.addClass("doll-card-selected");
        presetsView.addScrollViewChild(newTab);

        var personal = ClientDollSkins.getTab(group);
        boolean addingVariant = personal != null && !editor.isEditing(PresetEdit.CREATE);
        var entries = editor.isEditing(PresetEdit.CREATE) ? new ObjectArrayList<SkinCard>() : galleryEntries(presets, personal);
        gallery.clearAllScrollViewChildren();
        int cardCount = entries.size() + (addingVariant ? 1 : 0);
        int pages = Math.max(1, (cardCount + GALLERY_PAGE_SIZE - 1) / GALLERY_PAGE_SIZE);
        galleryPage %= pages;
        nextGallery.setDisplay(pages > 1 && !editor.isEditing());
        if (editor.getPreview() != null) gallery.addScrollViewChild(
                skinCard(DollSkinDialogs.text("skin_preview"), editor.getPreview(), true, null));
        int start = galleryPage * GALLERY_PAGE_SIZE;
        for (int index = start; index < Math.min(start + GALLERY_PAGE_SIZE, entries.size()); index++) {
            var entry = entries.get(index);
            UIElement tile = skinCard(entry.label(), entry.appearance(), false, () -> {
                editor.close();
                selected = entry.appearance();
                variant = personal == null ? null : selected.skin().orElseThrow();
                rebuild();
            });
            if (personal == null ? selected.skin().equals(entry.appearance().skin()) : entry.appearance().skin().filter(id -> id.equals(variant)).isPresent()) {
                tile.addClass("doll-card-selected");
            }
            gallery.addScrollViewChild(tile);
        }
        if (addingVariant && galleryPage == pages - 1) {
            UIElement addVariant = skinCard(DollSkinDialogs.text("skin_add_variant"), DollAppearance.DEFAULT, true, () -> {
                editor.begin(PresetEdit.ADD_VARIANT, personal.id(), Optional.empty(), null);
                rebuild();
            });
            if (editor.isEditing(PresetEdit.ADD_VARIANT)) addVariant.addClass("doll-card-selected");
            gallery.addScrollViewChild(addVariant);
        }
        arms.setText(DollSkinDialogs.text(getSelection().slim() ? "skin_slim" : "skin_wide"));
        arms.setActive(!editor.isEditing() || editor.getPreview() != null);
        boolean librarySkin = group == null && selected.skin().filter(id -> !ClientDollSkins.isHidden(id) && ClientDollSkins.getEntry(id) != null).isPresent();
        delete.setDisplay(!editor.isEditing() && (personal != null || librarySkin));
        String hint = personal == null ? "skin_library_remove_hint" : variant == null ? "skin_tab_delete_hint" : "skin_variant_remove_hint";
        delete.style(style -> style.tooltips(DollSkinDialogs.text(hint)));
        edit.setDisplay(personal != null && !editor.isEditing());
        edit.setText(DollSkinDialogs.text(variant == null ? "skin_edit_base" : "skin_edit_variant"));
        SkinEntry owned = ownedUpload();
        visibility.setDisplay(owned != null && !editor.isEditing());
        if (owned != null) visibility.setText(DollSkinDialogs.text(owned.shared() ? "skin_public" : "skin_private"));
        apply.setActive(!editor.isEditing() && !selected.equals(menu.getView().appearance()));
    }

    private void addPresetCard(@Nullable UUID id, Component title, @Nullable DollAppearance base) {
        UIElement card = skinCard(title, base, true, () -> {
            editor.close();
            openGroup(id);
            if (base != null) selected = base;
            rebuild();
        });
        if (id != null && DollPresetLibrary.getLiveAccounts().contains(id)) {
            card.style(style -> style.tooltips(title, DollSkinDialogs.text("skin_live")));
        }
        if (Objects.equals(id, group) && !editor.isEditing(PresetEdit.CREATE)) card.addClass("doll-card-selected");
        if (revealPreset != null && revealPreset.equals(id == null ? DollSkinPackets.NONE : id)) {
            card.addEventListener(UIEvents.LAYOUT_CHANGED, event -> {
                if (presetsView.scrollToChild(card)) {
                    revealPreset = null;
                    card.removeEventListener(UIEvents.LAYOUT_CHANGED, event.currentListener);
                }
            });
        }
        presetsView.addScrollViewChild(card);
    }

    private ObjectList<SkinCard> galleryEntries(ObjectList<DollPresets.Group> presets, @Nullable DollPresetTab personal) {
        var entries = new ObjectArrayList<SkinCard>();
        if (personal != null) {
            for (var skin : personal.variants().reversed()) addVariant(entries, skin.skin(), Optional.of(skin.slim()));
            return entries;
        }
        if (group == null) {
            entries.add(new SkinCard(DollSkinDialogs.text("skin_default"), DollAppearance.DEFAULT));
            var grouped = new ObjectOpenHashSet<UUID>();
            for (var preset : presets) {
                grouped.add(preset.account());
                grouped.addAll(preset.variants());
            }
            for (var tab : ClientDollSkins.getTabs()) {
                tab.base().skin().ifPresent(grouped::add);
                for (var skin : tab.variants()) grouped.add(skin.skin());
            }
            for (var entry : ClientDollSkins.getEntries().reversed()) {
                if (!grouped.contains(entry.id()) && !ClientDollSkins.isHidden(entry.id())) entries.add(new SkinCard(Component.literal(entry.name()), appearance(entry)));
            }
            return entries;
        }
        for (var preset : presets) {
            if (!preset.account().equals(group)) continue;
            for (UUID id : preset.variants()) addVariant(entries, id, Optional.empty());
            break;
        }
        return entries;
    }

    private static void addVariant(ObjectArrayList<SkinCard> entries, UUID id, Optional<Boolean> slim) {
        var builtin = DollPresetLibrary.getVariant(id);
        if (builtin != null) {
            entries.add(new SkinCard(Component.translatable(builtin.label()), new DollAppearance(Optional.of(id), slim.orElse(builtin.slim()))));
        } else {
            var entry = ClientDollSkins.getEntry(id);
            if (entry != null) entries.add(new SkinCard(Component.literal(entry.name()), new DollAppearance(Optional.of(id), slim.orElse(entry.slim()))));
        }
    }

    private static DollAppearance appearance(SkinEntry entry) {
        return new DollAppearance(Optional.of(entry.id()), entry.slim());
    }

    private static Component tabTitle(DollPresetTab tab) {
        return tab.base().skin().map(id -> {
            var entry = ClientDollSkins.getEntry(id);
            if (entry != null) return Component.literal(entry.name());
            var builtin = DollPresetLibrary.getVariant(id);
            return builtin == null ? DollSkinDialogs.text("skin_loading") : Component.translatable(builtin.label());
        }).orElseGet(() -> DollSkinDialogs.text("skin_default"));
    }

    private UIElement skinCard(Component title, @Nullable DollAppearance skin, boolean base, @Nullable Runnable action) {
        UIElement card = new UIElement().addClass("doll-card").addClass(base ? "doll-base-card" : "doll-variant-card");
        card.style(style -> style.tooltips(title));
        if (action != null) card.addEventListener(UIEvents.CLICK, event -> {
            if (event.button == 0) action.run();
        });
        UIElement surface = new UIElement().addClass("doll-card-surface");
        surface.setAllowHitTest(false);
        card.addChild(surface);
        if (base) {
            Label label = new Label();
            label.addClass("doll-card-title");
            label.setText(title);
            label.setAllowHitTest(false);
            label.addEventListener(UIEvents.LAYOUT_CHANGED, event -> {
                var font = label.getFont();
                int width = font.width(title);
                float available = label.getContentWidth();
                if (width > 0 && available > 0) {
                    label.textStyle(style -> style.fontSize(Math.min(5.0F, available * font.lineHeight / width)));
                }
            });
            card.addChild(label);
        }
        if (skin != null) card.addChild(new DollSkinModel(model, card, skin));
        return card;
    }

    private @Nullable SkinEntry ownedUpload() {
        var entry = selected.skin().map(ClientDollSkins::getEntry).orElse(null);
        return entry != null && entry.profile().isEmpty() && entry.owner().equals(menu.getPlayer().getUUID()) ? entry : null;
    }

    private void switchVisibility() {
        SkinEntry entry = ownedUpload();
        if (entry != null) {
            PacketDistributor.sendToServer(new DollSkinPackets.Request(DollSkinPackets.Action.SHARE,
                    menu.containerId, entry.id(), "", !entry.shared()));
        }
    }

    private static Button button(String style, String label, Runnable action) {
        return styled(style, DollSkinDialogs.text(label), action);
    }

    private static Button styled(String style, Component label, Runnable action) {
        Button button = new Button();
        button.addClass("doll-button").addClass(style);
        button.setText(label);
        button.setOnClick(event -> action.run());
        return button;
    }

    private record SkinCard(Component label, DollAppearance appearance) {}
}
