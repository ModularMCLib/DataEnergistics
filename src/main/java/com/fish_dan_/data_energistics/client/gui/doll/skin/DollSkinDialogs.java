package com.fish_dan_.data_energistics.client.gui.doll.skin;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.gui.terminal.text.TerminalSearchField;
import com.fish_dan_.data_energistics.common.doll.skin.DollPresetTab;
import com.fish_dan_.data_energistics.common.doll.skin.SkinPng;
import com.fish_dan_.data_energistics.common.doll.skin.SkinRepository;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.menu.doll.DollMenu;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollSkinPackets;

import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Dialog;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import com.mojang.blaze3d.platform.NativeImage;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.BooleanSupplier;

public final class DollSkinDialogs {

    private static final ResourceLocation PREVIEW = Data_Energistics.id("doll_skin_upload_preview");
    private static @Nullable SkinDialog window;

    private DollSkinDialogs() {}

    public static void upload(DollMenu menu, UIElement parent, UUID tabId) {
        var modal = open(menu, parent, Mode.UPLOAD, tabId);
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

    public static void account(DollMenu menu, UIElement parent, UUID tabId, String query) {
        var modal = open(menu, parent, Mode.ACCOUNT, tabId);
        modal.working.setText(text("skin_loading"));
        modal.confirm.setOnClick(event -> {
            modal.working.setText(text("skin_loading"));
            modal.confirm.setActive(false);
            PacketDistributor.sendToServer(new DollSkinPackets.Request(DollSkinPackets.Action.IMPORT,
                    menu.containerId, modal.profile, "", false, tabId));
        });
        PacketDistributor.sendToServer(new DollSkinPackets.Request(DollSkinPackets.Action.SEARCH,
                menu.containerId, DollSkinPackets.NONE, query, false));
    }

    public static void createTab(DollMenu menu, UIElement parent, DollAppearance base) {
        var modal = open(menu, parent, Mode.CREATE, DollSkinPackets.NONE);
        modal.working.setText(text("skin_tab_base"));
        var input = new TerminalSearchField();
        input.addClass("doll-account-input").addClass("doll-tab-name");
        input.setAnyString();
        input.setTextValidator(value -> value.length() <= DollPresetTab.MAX_NAME);
        input.textFieldStyle(style -> style.placeholder(text("skin_tab_name")));
        input.setTextResponder(value -> {
            if (!modal.submitting) modal.confirm.setActive(!value.isBlank());
        });
        Runnable submit = () -> {
            String name = input.getText().strip();
            if (name.isEmpty() || modal.submitting) return;
            modal.submitting = true;
            modal.working.setText(text("skin_loading"));
            modal.confirm.setActive(false);
            PacketDistributor.sendToServer(new DollSkinPackets.CreateTab(menu.containerId, name, base));
        };
        modal.confirm.setOnClick(event -> submit.run());
        input.addEventListener(UIEvents.KEY_DOWN, event -> {
            if (event.keyCode == GLFW.GLFW_KEY_ENTER || event.keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                event.stopPropagation();
                submit.run();
            }
        });
        modal.canConfirm = () -> !input.getText().isBlank();
        modal.root.addChild(input);
    }

    public static void deleteTab(DollMenu menu, UIElement parent, DollPresetTab tab) {
        var modal = open(menu, parent, Mode.DELETE, tab.id());
        modal.working.setText(Component.translatable("doll.data_energistics.skin_tab_delete_confirm", tab.name()));
        modal.canConfirm = () -> true;
        modal.confirm.setActive(true);
        modal.confirm.setOnClick(event -> {
            modal.confirm.setActive(false);
            modal.working.setText(text("skin_loading"));
            PacketDistributor.sendToServer(new DollSkinPackets.Request(DollSkinPackets.Action.DELETE_TAB,
                    menu.containerId, tab.id(), "", false));
        });
    }

    private static SkinDialog open(DollMenu menu, UIElement parent, Mode mode, UUID tabId) {
        if (window != null) window.dialog.close();
        var modal = new SkinDialog(menu, mode, tabId);
        window = modal;
        modal.dialog.show(parent);
        return modal;
    }

    public static boolean drop(DollMenu menu, List<Path> files) {
        var modal = window;
        if (modal == null || modal.menu != menu || modal.mode != Mode.UPLOAD) return false;
        if (files.size() == 1) modal.read(files.getFirst());
        else modal.working.setText(text("skin_single_png"));
        return true;
    }

    public static void receive(DollMenu menu, DollSkinPackets.Result result) {
        var modal = window;
        if (modal == null || modal.menu != menu) return;
        switch (result.outcome()) {
            case ERROR -> {
                modal.submitting = false;
                modal.working.setText(text(result.message()));
                modal.confirm.setActive(modal.canConfirm.getAsBoolean());
            }
            case FOUND -> {
                if (modal.mode != Mode.ACCOUNT) return;
                modal.profile = result.id();
                modal.working.setText(Component.literal(result.message() + "  " + result.id()));
                modal.confirm.setActive(true);
            }
            case SAVED -> {
                if ((modal.mode == Mode.ACCOUNT || modal.mode == Mode.UPLOAD) && result.tabId().equals(modal.tabId)) modal.dialog.close();
            }
            case TAB_CREATED -> {
                if (modal.mode == Mode.CREATE) modal.dialog.close();
            }
            case TAB_DELETED -> {
                if (modal.mode == Mode.DELETE && result.id().equals(modal.tabId)) modal.dialog.close();
            }
        }
    }

    public static void close(DollMenu menu) {
        if (window != null && window.menu == menu) window.dialog.close();
    }

    static Component text(String key) {
        return Component.translatable("doll.data_energistics." + key);
    }

    private static Path imports() {
        return SkinRepository.root().resolve("client").resolve("imports").resolve("skin");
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
        ACCOUNT,
        CREATE,
        DELETE
    }

    private static final class SkinDialog {

        private final DollMenu menu;
        private final Mode mode;
        private final UUID tabId;
        private final Dialog dialog = new Dialog();
        private final UIElement root = new UIElement().addClass("doll-dialog");
        private final UIElement preview = new UIElement();
        private final Label working = new Label();
        private final Button confirm = new Button();
        private Button arm = new Button();
        private boolean slim;
        private boolean shared;
        private boolean submitting;
        private BooleanSupplier canConfirm;
        private int request;
        private UUID profile = DollSkinPackets.NONE;
        private @Nullable SkinPng pending;

        private SkinDialog(DollMenu menu, Mode mode, UUID tabId) {
            this.menu = menu;
            this.mode = mode;
            this.tabId = tabId;
            boolean upload = mode == Mode.UPLOAD;
            canConfirm = () -> pending != null || !profile.equals(DollSkinPackets.NONE);
            working.addClass("doll-dialog-status");
            confirm.addClass("doll-button").addClass("doll-dialog-confirm");
            confirm.setText(text(switch (mode) {
                case UPLOAD -> "skin_upload";
                case ACCOUNT -> "skin_import";
                case CREATE -> "skin_new";
                case DELETE -> "skin_tab_delete";
            }));
            confirm.setActive(false);
            root.addChildren(working, confirm, button("doll-dialog-cancel", "skin_close", dialog::close));
            if (mode == Mode.ACCOUNT || mode == Mode.DELETE) root.addClass("doll-compact-dialog");
            if (mode == Mode.CREATE) root.addClass("doll-create-tab-dialog");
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

        private void read(Path file) {
            int ticket = ++request;
            pending = null;
            confirm.setActive(false);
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
            if (selected == null) return;
            confirm.setActive(false);
            working.setText(text("skin_loading"));
            UUID transfer = UUID.randomUUID();
            byte[] bytes = selected.bytes();
            for (int offset = 0; offset < bytes.length; offset += SkinPng.CHUNK_BYTES) {
                var chunk = Arrays.copyOfRange(bytes, offset, Math.min(offset + SkinPng.CHUNK_BYTES, bytes.length));
                PacketDistributor.sendToServer(new DollSkinPackets.Upload(menu.containerId, transfer, tabId, shared, slim, bytes.length, offset, chunk));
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
