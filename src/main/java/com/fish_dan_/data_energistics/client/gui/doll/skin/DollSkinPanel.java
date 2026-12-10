package com.fish_dan_.data_energistics.client.gui.doll.skin;

import com.fish_dan_.data_energistics.common.doll.skin.DollPresets;
import com.fish_dan_.data_energistics.common.doll.skin.SkinEntry;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollActionPayload.Action;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets;

import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import dev.vfyjxf.taffy.style.FlexDirection;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public final class DollSkinPanel {

    private static final int GALLERY_PAGE_SIZE = 24;

    private final DollMenu menu;
    private final UIElement parent;
    private final UIElement cards;
    private final ScrollerView gallery = new ScrollerView();
    private final Button apply;
    private final Button arms;
    private final Button visibility;
    private final Button upload;
    private final Button profile;
    private final Button nextGallery;
    private DollAppearance selected = DollAppearance.DEFAULT;
    private DollAppearance observed = DollAppearance.DEFAULT;
    private Optional<UUID> group = Optional.empty();
    private DollSkinPackets.@Nullable Result lastResult;
    private long revision = -1;
    private int page;
    private int galleryPage;

    public DollSkinPanel(DollMenu menu, UIElement parent, UIElement cards, UIElement skins, UIElement controls) {
        this.menu = menu;
        this.parent = parent;
        this.cards = cards;
        gallery.addClass("doll-variants");
        gallery.scrollerStyle(style -> style.mode(ScrollerMode.HORIZONTAL)
                .horizontalScrollDisplay(ScrollDisplay.AUTO).verticalScrollDisplay(ScrollDisplay.NEVER).scrollerViewStyle(0));
        gallery.viewPort(view -> view.layout(layout -> layout.paddingAll(0)));
        gallery.viewContainer(view -> view.layout(layout -> layout.flexDirection(FlexDirection.ROW).gapAll(2).height(28)));
        apply = button("doll-apply", "apply", () -> menu.request(Action.APPEARANCE, selected));
        arms = button("doll-arms", "skin_wide", () -> choose(new DollAppearance(selected.skin(), !selected.slim())));
        visibility = button("doll-visibility", "skin_private", this::switchVisibility);
        upload = button("doll-upload", "skin_upload", () -> DollSkinDialogs.upload(menu, parent));
        profile = button("doll-profile", "skin_profile", () -> DollSkinDialogs.account(menu, parent));
        nextGallery = styled("doll-gallery-page", Component.literal("›"), () -> {
            galleryPage++;
            rebuild();
        });
        skins.addChildren(gallery, nextGallery);
        controls.addChildren(upload, profile, arms, apply, visibility);
        rebuild();
    }

    public DollAppearance selection() {
        return selected;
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
                    group = Optional.empty();
                    changed = true;
                }
            }
        }
        if (!applied.equals(observed)) {
            observed = applied;
            selected = applied;
            changed = true;
        }
        if (changed) {
            revision = currentRevision;
            rebuild();
        }
    }

    private void rebuild() {
        var presets = ClientDollSkins.presets();
        if (page * 3 >= presets.size()) page = 0;
        cards.clearAllChildren();
        for (int index = page * 3; index < Math.min(presets.size(), page * 3 + 3); index++) {
            var preset = presets.get(index);
            var info = ClientDollSkins.entry(preset.account());
            Component name = info == null ? DollSkinDialogs.text("skin_loading") : Component.literal(info.name());
            Button card = styled("doll-card", name, () -> {
                group = Optional.of(preset.account());
                galleryPage = 0;
                rebuild();
            });
            if (group.filter(preset.account()::equals).isPresent()) card.addClass("doll-selected");
            cards.addChild(card);
        }
        Button custom = button("doll-card", "skin_custom", () -> {
            group = Optional.empty();
            galleryPage = 0;
            rebuild();
        });
        if (group.isEmpty()) custom.addClass("doll-selected");
        cards.addChild(custom);
        if (presets.size() > 3) {
            cards.addChild(styled("doll-card-page", Component.literal("›"), () -> {
                page = (page + 1) % ((presets.size() + 2) / 3);
                rebuild();
            }));
        }

        var entries = ClientDollSkins.entries();
        if (group.isPresent()) {
            entries = new ObjectArrayList<>();
            for (DollPresets.Group preset : presets) {
                if (!preset.account().equals(group.orElseThrow())) continue;
                add(entries, preset.account());
                for (UUID variant : preset.variants()) add(entries, variant);
                break;
            }
        }
        gallery.clearAllScrollViewChildren();
        if (group.isEmpty()) gallery.addScrollViewChild(styled("doll-variant", DollSkinDialogs.text("skin_default"),
                () -> choose(DollAppearance.DEFAULT)));
        int pages = Math.max(1, (entries.size() + GALLERY_PAGE_SIZE - 1) / GALLERY_PAGE_SIZE);
        galleryPage %= pages;
        nextGallery.setVisible(pages > 1);
        int start = galleryPage * GALLERY_PAGE_SIZE;
        for (int index = start; index < Math.min(start + GALLERY_PAGE_SIZE, entries.size()); index++) {
            SkinEntry entry = entries.get(index);
            Button tile = styled("doll-variant", Component.literal(entry.name()), () -> choose(new DollAppearance(Optional.of(entry.id()), entry.slim())));
            if (selected.skin().filter(entry.id()::equals).isPresent()) tile.addClass("doll-selected");
            var texture = ClientDollSkins.texture(entry.id(), -1);
            if (texture != null) {
                UIElement thumbnail = new UIElement();
                thumbnail.addClass("doll-skin-icon");
                thumbnail.style(style -> style.backgroundTexture(SpriteTexture.of(texture)));
                thumbnail.setAllowHitTest(false);
                tile.addChild(thumbnail);
            }
            gallery.addScrollViewChild(tile);
        }
        arms.setText(DollSkinDialogs.text(selected.slim() ? "skin_slim" : "skin_wide"));
        upload.setVisible(group.isEmpty());
        profile.setVisible(group.isEmpty());
        SkinEntry owned = ownedUpload();
        visibility.setVisible(owned != null);
        if (owned != null) visibility.setText(DollSkinDialogs.text(owned.shared() ? "skin_public" : "skin_private"));
        apply.setActive(!selected.equals(menu.view().appearance()));
    }

    private static void add(ObjectList<SkinEntry> entries, UUID id) {
        var entry = ClientDollSkins.entry(id);
        if (entry != null) entries.add(entry);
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
}
