package com.fish_dan_.data_energistics.client.gui.doll.skin;

import com.fish_dan_.data_energistics.client.gui.terminal.text.TerminalSearchField;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetLibrary;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.gui.doll.DollUi;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.Action;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets.PresetEdit;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.Optional;
import java.util.UUID;

public final class DollPresetEditor {

    private static final long PREVIEW_TIMEOUT_MILLIS = 30_000;
    private final DollMenu menu;
    private final Runnable changed;
    private final TerminalSearchField input = new TerminalSearchField();
    private final Label status = new Label();
    private final Button search;
    private final Button confirm;
    private final Button upload;
    private final Button save;
    private final Button cancel;
    private @Nullable Draft draft;
    private @Nullable UUID account;
    private @Nullable UUID loadingSkin;
    private long previewDeadline;
    private @Nullable DollAppearance preview;
    private boolean waiting;

    public DollPresetEditor(DollMenu menu, UIElement parent, UIElement controls, UIElement imports,
                            UIElement actions, Runnable changed) {
        this.menu = menu;
        this.changed = changed;
        search = DollUi.iconButton("doll-account-search", this::search);
        search.style(style -> style.tooltips(DollSkinDialogs.text("skin_search")));
        confirm = DollSkinDialogs.button("doll-preset-confirm", "skin_use_account", this::confirmAccount);
        upload = DollSkinDialogs.button("doll-upload", "skin_upload", () -> openUpload(parent));
        upload.style(style -> style.tooltips(DollSkinDialogs.text("skin_drop")));
        parent.addEventListener(UIEvents.FILE_DROP, event -> {
            if (waiting) return;
            openUpload(parent);
            DollSkinDialogs.drop(menu, event.droppedFiles.stream().map(File::toPath).toList());
            event.stopPropagation();
        });
        save = DollSkinDialogs.button("doll-preset-edit-action", "skin_tab_save", this::save);
        cancel = DollSkinDialogs.button("doll-preset-edit-action", "skin_cancel", () -> {
            close();
            changed.run();
        });
        input.addClass("doll-account-input");
        input.setAnyString();
        input.setTextValidator(value -> value.length() <= 48);
        input.textFieldStyle(style -> style.placeholder(DollSkinDialogs.text("skin_account_hint")
                .copy().withStyle(text -> text.withColor(0x55576D))));
        input.setTextResponder(value -> {
            if (account != null || preview != null) {
                account = null;
                loadingSkin = null;
                preview = null;
                status.setText(DollSkinDialogs.text("skin_account_hint"));
                changed.run();
            }
            updateControls();
        });
        input.addEventListener(UIEvents.KEY_DOWN, event -> {
            if (event.keyCode == GLFW.GLFW_KEY_ENTER || event.keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                event.stopPropagation();
                search();
            }
        });
        status.addClass("doll-preset-result");
        status.setAllowHitTest(false);
        controls.addChildren(input, search, status, confirm);
        imports.addChild(upload);
        actions.addChildren(cancel, save);
        updateControls();
    }

    private void openUpload(UIElement parent) {
        DollSkinDialogs.upload(menu, parent, draft == null ? UUID.randomUUID() : draft.id());
    }

    public void begin(PresetEdit edit, UUID tabId, Optional<UUID> previous, @Nullable DollAppearance initial) {
        draft = new Draft(UUID.randomUUID(), edit, tabId, previous);
        preview = initial;
        waiting = false;
        account = null;
        loadingSkin = null;
        input.setText("", false);
        status.setText(DollSkinDialogs.text(switch (edit) {
            case CREATE -> "skin_create_instructions";
            case BASE -> "skin_edit_base";
            case ADD_VARIANT, VARIANT -> "skin_edit_variant";
        }));
        updateControls();
        input.focus();
    }

    public void close() {
        draft = null;
        preview = null;
        account = null;
        loadingSkin = null;
        waiting = false;
        updateControls();
    }

    public boolean editing() {
        return draft != null;
    }

    public boolean editing(PresetEdit edit) {
        return draft != null && draft.edit() == edit;
    }

    @Nullable
    public DollAppearance preview() {
        return preview;
    }

    public void toggleArms() {
        if (!waiting && preview != null) preview = new DollAppearance(preview.skin(), !preview.slim());
    }

    public void tick() {
        if (loadingSkin == null) return;
        if (ClientDollSkins.texture(loadingSkin, -1) == null) {
            if (Util.getMillis() < previewDeadline) return;
            preview = null;
            status.setText(DollSkinDialogs.text("skin_preview_timeout"));
        }
        loadingSkin = null;
        updateControls();
        if (preview == null) changed.run();
    }

    @Nullable
    public Saved receive(DollSkinPackets.Result result) {
        if (draft == null || !draft.id().equals(result.draftId())) return null;
        waiting = false;
        switch (result.outcome()) {
            case ERROR -> status.setText(DollSkinDialogs.text(result.message()));
            case FOUND -> {
                account = result.id();
                status.setText(Component.literal(result.message()));
            }
            case PREVIEW_READY -> {
                account = null;
                var entry = ClientDollSkins.entry(result.id());
                if (entry != null) {
                    preview = new DollAppearance(Optional.of(entry.id()), entry.slim());
                    status.setText(Component.literal(entry.name()));
                    loadingSkin = DollPresetLibrary.variant(entry.id()) != null || ClientDollSkins.texture(entry.id(), -1) != null ? null : entry.id();
                    if (loadingSkin != null) {
                        ClientDollSkins.prioritizePreview(entry);
                        previewDeadline = Util.getMillis() + PREVIEW_TIMEOUT_MILLIS;
                    }
                } else status.setText(DollSkinDialogs.text("skin_profile_failed"));
            }
            case TAB_SAVED -> {
                var appearance = preview;
                if (appearance == null) return null;
                var saved = new Saved(result.id(), draft.edit(), appearance);
                close();
                return saved;
            }
            case SAVED, TAB_DELETED, SKIN_REMOVED -> {}
        }
        updateControls();
        return null;
    }

    private void search() {
        String query = input.getText().strip();
        if (draft == null || waiting || query.isEmpty()) return;
        account = null;
        loadingSkin = null;
        preview = null;
        startRequest();
        changed.run();
        PacketDistributor.sendToServer(new DollSkinPackets.Request(Action.SEARCH, menu.containerId, DollSkinPackets.NONE, query, false, draft.id()));
    }

    private void confirmAccount() {
        if (draft == null || waiting || account == null) return;
        UUID profile = account;
        account = null;
        startRequest();
        PacketDistributor.sendToServer(new DollSkinPackets.Request(Action.PREVIEW, menu.containerId, profile, "", false, draft.id()));
    }

    private void save() {
        if (draft == null || waiting || preview == null || loadingSkin != null) return;
        startRequest();
        PacketDistributor.sendToServer(new DollSkinPackets.SavePreset(menu.containerId, draft.id(), draft.edit(), draft.tabId(), draft.previous(), preview));
    }

    private void startRequest() {
        waiting = true;
        status.setText(DollSkinDialogs.text("skin_loading"));
        updateControls();
    }

    private void updateControls() {
        boolean visible = editing();
        input.setActive(visible && !waiting);
        search.setActive(visible && !waiting && !input.getText().isBlank());
        status.setDisplay(visible);
        confirm.setDisplay(visible && account != null);
        confirm.setActive(!waiting);
        upload.setActive(!waiting);
        save.setDisplay(visible);
        save.setActive(preview != null && !waiting && loadingSkin == null);
        cancel.setDisplay(visible);
    }

    public record Saved(UUID tabId, PresetEdit edit, DollAppearance appearance) {}

    private record Draft(UUID id, PresetEdit edit, UUID tabId, Optional<UUID> previous) {}
}
