package com.fish_dan_.data_energistics.client.gui.doll.skin;

import com.fish_dan_.data_energistics.client.gui.terminal.text.TerminalSearchField;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetLibrary;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetTab;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresets;
import com.fish_dan_.data_energistics.common.doll.skin.SkinEntry;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollActionPayload.Action;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class DollSkinPanel {

    private static final int GALLERY_PAGE_SIZE = 24;
    private static final int VISIBLE_PRESETS = 3;

    private final DollMenu menu;
    private final UIElement parent;
    private final UIElement cards;
    private final DollEntity model;
    private final ScrollerView gallery = new ScrollerView();
    private final Button apply;
    private final Button arms;
    private final Button visibility;
    private final Button upload;
    private final Button nextGallery;
    private final TerminalSearchField accountInput = new TerminalSearchField();
    private final Button search;
    private DollAppearance selected;
    private DollAppearance observed;
    private @Nullable UUID group;
    private DollSkinPackets.@Nullable Result lastResult;
    private long revision = -1;
    private int firstPreset;
    private int galleryPage;

    public DollSkinPanel(DollMenu menu, UIElement parent, UIElement cards, UIElement skins, UIElement controls, UIElement actions) {
        this.menu = menu;
        this.parent = parent;
        this.cards = cards;
        this.model = DollSkinModel.createPreview(menu.player().level());
        gallery.addClass("doll-variants");
        gallery.scrollerStyle(style -> style.mode(ScrollerMode.HORIZONTAL)
                .horizontalScrollDisplay(ScrollDisplay.NEVER).verticalScrollDisplay(ScrollDisplay.NEVER)
                .scrollerViewStyle(0).minScrollPixel(41).maxScrollPixel(41));
        gallery.viewPort(view -> view.layout(layout -> layout.paddingAll(0)).style(style -> style.backgroundTexture(IGuiTexture.EMPTY)));
        cards.addEventListener(UIEvents.MOUSE_WHEEL, event -> {
            int lastStart = ClientDollSkins.presets().size() + ClientDollSkins.tabs().size() + 1 - VISIBLE_PRESETS;
            double delta = event.deltaX != 0 ? event.deltaX : event.deltaY;
            if (lastStart <= 0 || delta == 0) return;
            event.stopPropagation();
            int next = Math.clamp(firstPreset + (delta > 0 ? -1 : 1), 0, lastStart);
            if (next == firstPreset) return;
            firstPreset = next;
            rebuild();
        });
        apply = styled("doll-apply", Component.literal("✓"), () -> menu.request(Action.APPEARANCE, selected));
        apply.style(style -> style.tooltips(DollSkinDialogs.text("apply")));
        arms = button("doll-arms", "skin_wide", () -> choose(new DollAppearance(selected.skin(), !selected.slim())));
        visibility = button("doll-visibility", "skin_private", this::switchVisibility);
        upload = button("doll-upload", "skin_upload", () -> {
            if (group != null) DollSkinDialogs.upload(menu, parent, group);
        });
        nextGallery = styled("doll-gallery-page", Component.literal("›"), () -> {
            galleryPage++;
            gallery.horizontalScroller.setValue(0.0F);
            rebuild();
        });
        UIElement imports = new UIElement().addClass("doll-import-tools").addChildren(upload, visibility);
        UIElement appearance = new UIElement().addClass("doll-appearance-tools").addChild(arms);
        skins.addChild(gallery);
        search = addAccountSearch(controls);
        controls.addChildren(imports, appearance, nextGallery);
        actions.addChild(apply);
        updateApplied(menu.view().appearance());
        rebuild();
    }

    public DollAppearance selection() {
        return selected;
    }

    private Button addAccountSearch(UIElement controls) {
        var input = accountInput;
        input.addClass("doll-account-input");
        input.setAnyString();
        input.setTextValidator(value -> value.length() <= 48);
        var hint = DollSkinDialogs.text("skin_account_hint").copy().withStyle(style -> style.withColor(0x55576D));
        input.textFieldStyle(style -> style.placeholder(hint));
        Runnable submit = () -> {
            String query = input.getText().strip();
            if (!query.isEmpty() && ClientDollSkins.tab(group) != null) DollSkinDialogs.account(menu, parent, group, query);
        };
        Button search = styled("doll-account-search", Component.literal("⌕"), submit);
        search.style(style -> style.tooltips(DollSkinDialogs.text("skin_search")));
        search.setActive(false);
        input.setTextResponder(value -> search.setActive(ClientDollSkins.tab(group) != null && !value.isBlank()));
        input.addEventListener(UIEvents.KEY_DOWN, event -> {
            if (event.keyCode == GLFW.GLFW_KEY_ENTER || event.keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                event.stopPropagation();
                submit.run();
            }
        });
        controls.addChildren(input, search);
        return search;
    }

    public void refresh() {
        var applied = menu.view().appearance();
        var reply = ClientDollSkins.response();
        long currentRevision = ClientDollSkins.revision();
        boolean changed = revision != currentRevision;
        if (reply != null && reply != lastResult && reply.menuId() == menu.containerId) {
            lastResult = reply;
            DollSkinDialogs.receive(menu, reply);
            if (reply.outcome() == DollSkinPackets.Outcome.SAVED) {
                SkinEntry entry = ClientDollSkins.entry(reply.id());
                if (entry != null) {
                    selected = new DollAppearance(Optional.of(entry.id()), entry.slim());
                    if (ClientDollSkins.tab(reply.tabId()) != null) focusTab(reply.tabId());
                    changed = true;
                }
            } else if (reply.outcome() == DollSkinPackets.Outcome.TAB_CREATED) {
                var tab = ClientDollSkins.tab(reply.id());
                if (tab != null) {
                    focusTab(tab.id());
                    selected = tab.base();
                    changed = true;
                }
            }
        }
        if (!applied.equals(observed)) {
            updateApplied(applied);
            changed = true;
        }
        if (changed) {
            revision = currentRevision;
            rebuild();
        }
    }

    private void updateApplied(DollAppearance appearance) {
        observed = selected = appearance;
        var tab = ClientDollSkins.tab(group);
        if (tab != null && (tab.base().skin().equals(appearance.skin()) || appearance.skin().filter(tab.variants()::contains).isPresent())) return;
        openGroup(null);
        if (appearance.skin().isEmpty()) return;
        UUID id = appearance.skin().orElseThrow();
        var presets = ClientDollSkins.presets();
        for (int index = 0; index < presets.size(); index++) {
            var preset = presets.get(index);
            if (!preset.account().equals(id) && !preset.variants().contains(id)) continue;
            openGroup(preset.account());
            reveal(index);
            return;
        }
        var tabs = ClientDollSkins.tabs();
        for (int index = 0; index < tabs.size(); index++) {
            tab = tabs.get(index);
            if (!tab.variants().contains(id) && !tab.base().skin().filter(id::equals).isPresent()) continue;
            openGroup(tab.id());
            reveal(presets.size() + index);
            return;
        }
    }

    private void focusTab(UUID id) {
        openGroup(id);
        var tabs = ClientDollSkins.tabs();
        for (int index = 0; index < tabs.size(); index++) {
            if (!tabs.get(index).id().equals(id)) continue;
            reveal(ClientDollSkins.presets().size() + index);
            return;
        }
    }

    private void reveal(int index) {
        firstPreset = Math.clamp(firstPreset, Math.max(0, index - VISIBLE_PRESETS + 1), index);
    }

    private void openGroup(@Nullable UUID preset) {
        group = preset;
        galleryPage = 0;
        gallery.horizontalScroller.setValue(0.0F);
    }

    private void rebuild() {
        var presets = ClientDollSkins.presets();
        var tabs = ClientDollSkins.tabs();
        int libraryIndex = presets.size() + tabs.size();
        int cardCount = libraryIndex + 1;
        firstPreset = Math.min(firstPreset, Math.max(0, cardCount - VISIBLE_PRESETS));
        cards.clearAllChildren();
        int end = Math.min(cardCount, firstPreset + VISIBLE_PRESETS);
        for (int index = firstPreset; index < end; index++) {
            if (index < presets.size()) {
                UUID account = presets.get(index).account();
                var info = ClientDollSkins.entry(account);
                Component name = info == null ? DollSkinDialogs.text("skin_loading") : Component.literal(info.name());
                addPresetCard(account, name, info == null ? null : appearance(info));
            } else if (index < libraryIndex) {
                var tab = tabs.get(index - presets.size());
                addPresetCard(tab.id(), Component.literal(tab.name()), tab.base());
            } else {
                addPresetCard(null, DollSkinDialogs.text("skin_library"), DollAppearance.DEFAULT);
            }
        }
        cards.addChild(skinCard(DollSkinDialogs.text("skin_new"), DollAppearance.DEFAULT, true,
                () -> DollSkinDialogs.createTab(menu, parent, selected)));

        var personal = ClientDollSkins.tab(group);
        var entries = galleryEntries(presets, personal);
        gallery.clearAllScrollViewChildren();
        int pages = Math.max(1, (entries.size() + GALLERY_PAGE_SIZE - 1) / GALLERY_PAGE_SIZE);
        galleryPage %= pages;
        nextGallery.setDisplay(pages > 1);
        int start = galleryPage * GALLERY_PAGE_SIZE;
        for (int index = start; index < Math.min(start + GALLERY_PAGE_SIZE, entries.size()); index++) {
            var entry = entries.get(index);
            UIElement tile = skinCard(entry.label(), entry.appearance(), false, () -> choose(entry.appearance()));
            if (selected.skin().equals(entry.appearance().skin())) tile.addClass("doll-card-selected");
            gallery.addScrollViewChild(tile);
        }
        arms.setText(DollSkinDialogs.text(selected.slim() ? "skin_slim" : "skin_wide"));
        boolean canImport = personal != null;
        upload.setDisplay(canImport);
        accountInput.setActive(canImport);
        search.setActive(canImport && !accountInput.getText().isBlank());
        SkinEntry owned = ownedUpload();
        visibility.setDisplay(owned != null && (group == null || canImport));
        if (owned != null) visibility.setText(DollSkinDialogs.text(owned.shared() ? "skin_public" : "skin_private"));
        apply.setActive(!selected.equals(menu.view().appearance()));
    }

    private void addPresetCard(@Nullable UUID id, Component title, @Nullable DollAppearance base) {
        UIElement card = skinCard(title, base, true, () -> {
            openGroup(id);
            if (base != null) selected = base;
            rebuild();
        });
        if (Objects.equals(id, group)) card.addClass("doll-card-selected");
        cards.addChild(card);
    }

    private ObjectList<SkinCard> galleryEntries(ObjectList<DollPresets.Group> presets, @Nullable DollPresetTab personal) {
        var entries = new ObjectArrayList<SkinCard>();
        if (personal != null) {
            for (UUID id : personal.variants().reversed()) addVariant(entries, id);
            return entries;
        }
        if (group == null) {
            entries.add(new SkinCard(DollSkinDialogs.text("skin_default"), DollAppearance.DEFAULT));
            var grouped = new ObjectOpenHashSet<UUID>();
            for (var preset : presets) {
                grouped.add(preset.account());
                grouped.addAll(preset.variants());
            }
            for (var tab : ClientDollSkins.tabs()) grouped.addAll(tab.variants());
            for (var entry : ClientDollSkins.entries()) {
                if (!grouped.contains(entry.id())) entries.add(new SkinCard(Component.literal(entry.name()), appearance(entry)));
            }
            return entries;
        }
        for (var preset : presets) {
            if (!preset.account().equals(group)) continue;
            for (UUID id : preset.variants()) addVariant(entries, id);
            break;
        }
        return entries;
    }

    private static void addVariant(ObjectArrayList<SkinCard> entries, UUID id) {
        var builtin = DollPresetLibrary.variant(id);
        if (builtin != null) {
            entries.add(new SkinCard(Component.translatable(builtin.label()), new DollAppearance(Optional.of(id), builtin.slim())));
        } else {
            var entry = ClientDollSkins.entry(id);
            if (entry != null) entries.add(new SkinCard(Component.literal(entry.name()), appearance(entry)));
        }
    }

    private static DollAppearance appearance(SkinEntry entry) {
        return new DollAppearance(Optional.of(entry.id()), entry.slim());
    }

    private UIElement skinCard(Component title, @Nullable DollAppearance skin, boolean base, Runnable action) {
        UIElement card = new UIElement().addClass("doll-card").addClass(base ? "doll-base-card" : "doll-variant-card");
        card.style(style -> style.tooltips(title));
        card.addEventListener(UIEvents.CLICK, event -> {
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
        var entry = selected.skin().map(ClientDollSkins::entry).orElse(null);
        return entry != null && entry.profile().isEmpty() && entry.owner().equals(menu.player().getUUID()) ? entry : null;
    }

    private void switchVisibility() {
        SkinEntry entry = ownedUpload();
        if (entry != null) {
            PacketDistributor.sendToServer(new DollSkinPackets.Request(DollSkinPackets.Action.SHARE,
                    menu.containerId, entry.id(), "", !entry.shared()));
        }
    }

    private void choose(DollAppearance appearance) {
        selected = appearance;
        rebuild();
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
