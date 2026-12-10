package com.fish_dan_.data_energistics.client.gui.doll.skin;

import com.fish_dan_.data_energistics.client.gui.terminal.text.TerminalSearchField;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetLibrary;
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

import java.util.Optional;
import java.util.UUID;

public final class DollSkinPanel {

    private static final int GALLERY_PAGE_SIZE = 24;
    private static final int BASE_SKINS_PER_PAGE = 3;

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
    private DollAppearance selected;
    private DollAppearance observed;
    private @Nullable UUID group;
    private DollSkinPackets.@Nullable Result lastResult;
    private long revision = -1;
    private int page;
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
            int pages = (ClientDollSkins.presets().size() + BASE_SKINS_PER_PAGE - 1) / BASE_SKINS_PER_PAGE;
            double delta = event.deltaX != 0 ? event.deltaX : event.deltaY;
            if (pages < 2 || delta == 0) return;
            event.stopPropagation();
            page = Math.floorMod(page + (delta > 0 ? -1 : 1), pages);
            rebuild();
        });
        apply = styled("doll-apply", Component.literal("✓"), () -> menu.request(Action.APPEARANCE, selected));
        apply.style(style -> style.tooltips(DollSkinDialogs.text("apply")));
        arms = button("doll-arms", "skin_wide", () -> choose(new DollAppearance(selected.skin(), !selected.slim())));
        visibility = button("doll-visibility", "skin_private", this::switchVisibility);
        upload = button("doll-upload", "skin_upload", () -> DollSkinDialogs.upload(menu, parent));
        nextGallery = styled("doll-gallery-page", Component.literal("›"), () -> {
            galleryPage++;
            gallery.horizontalScroller.setValue(0.0F);
            rebuild();
        });
        UIElement imports = new UIElement().addClass("doll-import-tools").addChildren(upload, visibility);
        UIElement appearance = new UIElement().addClass("doll-appearance-tools").addChild(arms);
        skins.addChild(gallery);
        addAccountSearch(controls);
        controls.addChildren(imports, appearance, nextGallery);
        actions.addChild(apply);
        updateApplied(menu.view().appearance());
        rebuild();
    }

    public DollAppearance selection() {
        return selected;
    }

    private void addAccountSearch(UIElement controls) {
        var input = new TerminalSearchField();
        input.addClass("doll-account-input");
        input.setAnyString();
        input.setTextValidator(value -> value.length() <= 48);
        var hint = DollSkinDialogs.text("skin_account_hint").copy().withStyle(style -> style.withColor(0x55576D));
        input.textFieldStyle(style -> style.placeholder(hint));
        Runnable submit = () -> {
            String query = input.getText().strip();
            if (!query.isEmpty()) DollSkinDialogs.account(menu, parent, query);
        };
        Button search = styled("doll-account-search", Component.literal("⌕"), submit);
        search.style(style -> style.tooltips(DollSkinDialogs.text("skin_search")));
        search.setActive(false);
        input.setTextResponder(value -> search.setActive(!value.isBlank()));
        input.addEventListener(UIEvents.KEY_DOWN, event -> {
            if (event.keyCode == GLFW.GLFW_KEY_ENTER || event.keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                event.stopPropagation();
                submit.run();
            }
        });
        controls.addChildren(input, search);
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
                    openGroup(null);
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
        openGroup(null);
        if (appearance.skin().isEmpty()) return;
        UUID id = appearance.skin().orElseThrow();
        var presets = ClientDollSkins.presets();
        for (int index = 0; index < presets.size(); index++) {
            var preset = presets.get(index);
            if (!preset.account().equals(id) && !preset.variants().contains(id)) continue;
            openGroup(preset.account());
            page = index / BASE_SKINS_PER_PAGE;
            return;
        }
    }

    private void openGroup(@Nullable UUID account) {
        group = account;
        galleryPage = 0;
        gallery.horizontalScroller.setValue(0.0F);
    }

    private void rebuild() {
        var presets = ClientDollSkins.presets();
        if (page * BASE_SKINS_PER_PAGE >= presets.size()) page = 0;
        cards.clearAllChildren();
        int firstBase = page * BASE_SKINS_PER_PAGE;
        for (int index = firstBase; index < Math.min(presets.size(), firstBase + BASE_SKINS_PER_PAGE); index++) {
            var preset = presets.get(index);
            UUID account = preset.account();
            var info = ClientDollSkins.entry(account);
            Component name = info == null ? DollSkinDialogs.text("skin_loading") : Component.literal(info.name());
            DollAppearance base = info == null ? null : appearance(info);
            UIElement card = skinCard(name, base, true, () -> {
                openGroup(account);
                if (base != null) selected = base;
                rebuild();
            });
            if (account.equals(group)) card.addClass("doll-card-selected");
            cards.addChild(card);
        }
        UIElement custom = skinCard(DollSkinDialogs.text("skin_custom"), group == null ? selected : DollAppearance.DEFAULT, true, () -> {
            if (group != null) selected = DollAppearance.DEFAULT;
            openGroup(null);
            rebuild();
        });
        if (group == null) custom.addClass("doll-card-selected");
        cards.addChild(custom);

        var entries = galleryEntries(presets);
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
        upload.setDisplay(group == null);
        SkinEntry owned = ownedUpload();
        visibility.setDisplay(group == null && owned != null);
        if (owned != null) visibility.setText(DollSkinDialogs.text(owned.shared() ? "skin_public" : "skin_private"));
        apply.setActive(!selected.equals(menu.view().appearance()));
    }

    private ObjectList<SkinCard> galleryEntries(ObjectList<DollPresets.Group> presets) {
        var entries = new ObjectArrayList<SkinCard>();
        if (group == null) {
            entries.add(new SkinCard(DollSkinDialogs.text("skin_default"), DollAppearance.DEFAULT));
            var grouped = new ObjectOpenHashSet<UUID>();
            for (var preset : presets) {
                grouped.add(preset.account());
                grouped.addAll(preset.variants());
            }
            for (var entry : ClientDollSkins.entries()) {
                if (!grouped.contains(entry.id())) entries.add(new SkinCard(Component.literal(entry.name()), appearance(entry)));
            }
            return entries;
        }
        for (var preset : presets) {
            if (!preset.account().equals(group)) continue;
            for (UUID id : preset.variants()) {
                var builtin = DollPresetLibrary.variant(id);
                if (builtin != null) {
                    entries.add(new SkinCard(Component.translatable(builtin.label()), new DollAppearance(Optional.of(id), builtin.slim())));
                } else {
                    var entry = ClientDollSkins.entry(id);
                    if (entry != null) entries.add(new SkinCard(Component.literal(entry.name()), appearance(entry)));
                }
            }
            break;
        }
        return entries;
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
