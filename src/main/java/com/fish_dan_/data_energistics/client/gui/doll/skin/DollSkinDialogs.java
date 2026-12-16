package com.fish_dan_.data_energistics.client.gui.doll.skin;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.common.doll.skin.SkinPng;
import com.fish_dan_.data_energistics.common.doll.skin.SkinRepository;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Dialog;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import com.mojang.blaze3d.platform.NativeImage;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public final class DollSkinDialogs {

    private static final ResourceLocation PREVIEW = Data_Energistics.id("doll_skin_upload_preview");
    private static @Nullable SkinDialog window;

    private DollSkinDialogs() {}

    public static void upload(DollMenu menu, UIElement parent, UUID draftId) {
        var modal = open(menu, parent, Mode.UPLOAD, draftId);
        modal.working.setText(text("skin_drop"));
        Button choose = button("doll-dialog-primary", "skin_choose", () -> Dialog.showFileDialog(
                text("skin_choose").getString(), imports().toFile(), true, Dialog.suffixFilter(".png"),
                file -> {
                    if (file != null && window == modal) modal.read(file.toPath());
                }).show(modal.root));
        Button arm = button("doll-dialog-arm", "skin_wide", () -> {
            modal.slim = !modal.slim;
            modal.arm.setText(text(modal.slim ? "skin_slim" : "skin_wide"));
        });
        modal.arm = arm;
        modal.confirm.setOnClick(event -> modal.sendUpload());
        modal.root.addChildren(choose, arm, modal.preview.addClass("doll-dialog-preview"));
    }

    public static void confirmRemoval(DollMenu menu, UIElement parent, UUID target, Component prompt, CustomPacketPayload request) {
        var modal = open(menu, parent, Mode.DELETE, target);
        modal.working.setText(prompt);
        modal.working.style(style -> style.tooltips(prompt));
        modal.confirm.setActive(true);
        modal.confirm.setOnClick(event -> {
            modal.confirm.setActive(false);
            modal.working.setText(text("skin_loading"));
            PacketDistributor.sendToServer(request);
        });
    }

    private static SkinDialog open(DollMenu menu, UIElement parent, Mode mode, UUID targetId) {
        if (window != null) window.dialog.close();
        var modal = new SkinDialog(menu, mode, targetId);
        window = modal;
        modal.dialog.show(parent);
        return modal;
    }

    public static boolean drop(DollMenu menu, List<Path> files) {
        var modal = window;
        if (modal == null || modal.menu != menu) return false;
        if (modal.mode != Mode.UPLOAD || modal.sending) return true;
        if (files.size() == 1) modal.read(files.getFirst());
        else {
            modal.clearPreview();
            modal.working.setText(text("skin_single_png"));
        }
        return true;
    }

    public static boolean receive(DollMenu menu, DollSkinPackets.Result result) {
        var modal = window;
        if (modal == null || modal.menu != menu) return false;
        switch (result.outcome()) {
            case ERROR -> {
                UUID target = modal.mode == Mode.UPLOAD ? result.draftId() : result.id();
                if (!target.equals(modal.targetId)) return false;
                modal.sending = false;
                modal.working.setText(text(result.message()));
                modal.confirm.setActive(modal.mode == Mode.DELETE || modal.pending != null);
            }
            case PREVIEW_READY -> {
                if (modal.mode == Mode.UPLOAD && result.draftId().equals(modal.targetId)) {
                    modal.dialog.close();
                    return true;
                }
            }
            case TAB_DELETED, SKIN_REMOVED -> {
                if (modal.mode == Mode.DELETE && result.id().equals(modal.targetId)) modal.dialog.close();
            }
            case FOUND, SAVED, TAB_SAVED -> {}
        }
        return false;
    }

    public static void close(DollMenu menu) {
        if (window != null && window.menu == menu) window.dialog.close();
    }

    static Component text(String key) {
        return Component.translatable("doll.data_energistics." + key);
    }

    private static Path imports() {
        return SkinRepository.getRoot().resolve("client").resolve("imports").resolve("skin");
    }

    static Button button(String style, String key, Runnable action) {
        Button button = new Button();
        button.addClass("doll-button").addClass(style);
        button.setText(text(key));
        button.setOnClick(event -> action.run());
        return button;
    }

    private enum Mode {
        UPLOAD,
        DELETE
    }

    private static final class SkinDialog {

        private final DollMenu menu;
        private final Mode mode;
        private final UUID targetId;
        private final Dialog dialog = new Dialog();
        private final UIElement root = new UIElement().addClass("doll-dialog");
        private final UIElement preview = new UIElement();
        private final Label working = new Label();
        private final Button confirm = new Button();
        private Button arm = new Button();
        private boolean slim;
        private boolean shared;
        private boolean sending;
        private int request;
        private @Nullable SkinPng pending;

        private SkinDialog(DollMenu menu, Mode mode, UUID targetId) {
            this.menu = menu;
            this.mode = mode;
            this.targetId = targetId;
            boolean upload = mode == Mode.UPLOAD;
            working.addClass("doll-dialog-status");
            confirm.addClass("doll-button").addClass("doll-dialog-confirm");
            confirm.setText(text(upload ? "skin_upload" : "skin_tab_delete"));
            confirm.setActive(false);
            root.addChildren(working, confirm, button("doll-dialog-cancel", "skin_close", dialog::close));
            if (!upload) root.addClass("doll-compact-dialog");
            if (upload) {
                Button visibility = new Button();
                visibility.addClass("doll-button").addClass("doll-dialog-share");
                visibility.setText(text("skin_private"));
                visibility.setOnClick(event -> {
                    shared = !shared;
                    visibility.setText(text(shared ? "skin_public" : "skin_private"));
                });
                root.addChild(visibility);
            }

            dialog.setOnClose(() -> {
                if (window == this) window = null;
                if (upload) Minecraft.getInstance().getTextureManager().release(PREVIEW);
            });
            dialog.addContent(root);
        }

        private void clearPreview() {
            request++;
            pending = null;
            confirm.setActive(false);
            preview.style(style -> style.backgroundTexture(IGuiTexture.EMPTY));
        }

        private void read(Path file) {
            if (sending) return;
            clearPreview();
            int ticket = request;
            working.setText(text("skin_loading"));
            CompletableFuture.supplyAsync(() -> {
                try {
                    return SkinPng.read(file);
                } catch (IOException error) {
                    throw new CompletionException(error);
                }
            }, Util.ioPool()).whenComplete((image, error) -> Minecraft.getInstance().execute(() -> {
                if (window != this || request != ticket) return;
                if (error != null) {
                    working.setText(text("skin_bad_png"));
                    return;
                }
                try {
                    Minecraft.getInstance().getTextureManager().release(PREVIEW);
                    Minecraft.getInstance().getTextureManager().register(PREVIEW, new DynamicTexture(NativeImage.read(image.bytes())));
                    preview.style(style -> style.backgroundTexture(SpriteTexture.of(PREVIEW)));
                    pending = image;
                    working.setText(Component.literal(file.getFileName().toString()));
                    confirm.setActive(true);
                } catch (IOException failure) {
                    Data_Energistics.LOGGER.warn("Unable to preview selected doll PNG", failure);
                    working.setText(text("skin_bad_png"));
                }
            }));
        }

        private void sendUpload() {
            SkinPng selected = pending;
            if (selected == null || sending) return;
            sending = true;
            confirm.setActive(false);
            working.setText(text("skin_loading"));
            UUID transfer = UUID.randomUUID();
            byte[] bytes = selected.bytes();
            for (int offset = 0; offset < bytes.length; offset += SkinPng.CHUNK_BYTES) {
                var chunk = Arrays.copyOfRange(bytes, offset, Math.min(offset + SkinPng.CHUNK_BYTES, bytes.length));
                PacketDistributor.sendToServer(new DollSkinPackets.Upload(menu.containerId, transfer, targetId, shared, slim, bytes.length, offset, chunk));
            }
            CompletableFuture.runAsync(() -> {
                try {
                    SkinRepository.writeAtomic(imports().resolve(selected.hash() + ".png"), bytes);
                } catch (IOException error) {
                    Data_Energistics.LOGGER.warn("Unable to copy selected PNG into the local doll skin library", error);
                }
            }, Util.ioPool());
        }
    }
}
