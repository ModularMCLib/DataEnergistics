package com.fish_dan_.data_energistics.client.terminal;

import com.fish_dan_.data_energistics.client.gui.terminal.TerminalOverlayUi;
import com.fish_dan_.data_energistics.client.gui.terminal.TerminalResourceCell;
import com.fish_dan_.data_energistics.client.gui.terminal.encoding.TerminalBlankPatternCell;
import com.fish_dan_.data_energistics.client.terminal.storage.TerminalStowInput;
import com.fish_dan_.data_energistics.common.menu.terminal.TerminalAeMenuLocator;
import com.fish_dan_.data_energistics.common.network.packets.terminal.TerminalNavigationPayload.Phase;
import com.fish_dan_.data_energistics.common.network.packets.terminal.TerminalRequestPayload;
import com.fish_dan_.data_energistics.common.network.packets.terminal.TerminalSnapshotPayload;
import com.fish_dan_.data_energistics.common.terminal.player.session.TerminalCursorActions;
import com.fish_dan_.data_energistics.common.terminal.player.storage.TerminalNetworkStorage;
import com.fish_dan_.data_energistics.common.terminal.player.workstation.TerminalWorkspace;
import com.fish_dan_.data_energistics.config.client.terminal.TerminalPreferences.ShiftClickDestination;
import com.fish_dan_.data_energistics.integration.viewer.xei.transfer.TerminalViewerScreens;
import com.fish_dan_.data_energistics.utils.input.SyncedKeyMappings;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.client.gui.StackWithBounds;
import appeng.client.gui.me.crafting.CraftConfirmScreen;
import appeng.client.gui.me.crafting.CraftErrorScreen;
import appeng.menu.AEBaseMenu;
import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.menu.me.crafting.CraftingStatusMenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import com.mojang.blaze3d.platform.InputConstants;
import it.unimi.dsi.fastutil.objects.ObjectImmutableList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Independent screen overlay. It never replaces a host menu, its modular UI, or its carried stack.
 */
@NullMarked
public final class TerminalOverlayClient {

    private static @Nullable TerminalOverlayClient current;
    private final AbstractContainerScreen<?> screen;
    private final AbstractContainerMenu menu;
    private UUID session = UUID.randomUUID();
    private final TerminalClientPreferences preferences;
    private @Nullable TerminalOverlayUi composition;
    private @Nullable ModularUI modularUi;
    private CompoundTag lastSnapshot = new CompoundTag();
    private ObjectList<Rect2i> exclusions = ObjectImmutableList.of();
    private @Nullable Consumer<GuiGraphics> viewerGhostHighlights;
    private @Nullable Consumer<GuiGraphics> viewerDragCursor;
    private long sequence;
    private long appliedSequence = -1;
    private long lastStorageRequest;
    private @Nullable PendingTransfer pendingTransfer;
    private int ticks;
    private int lastRequestTick;
    private long lastGeometryPublication;
    private boolean pendingGeometry;
    private boolean rendering;
    private boolean keyboardOwned;
    private boolean pointerOwned;
    private int pointerButton;
    private boolean suspended;
    private boolean providerVisit;
    private boolean restoring;
    private boolean returnRequested;
    private boolean viewingRecipes;
    private @Nullable AbstractContainerScreen<?> nativeScreen;
    private @Nullable AbstractContainerMenu nativeMenu;
    private int width;
    private int height;
    private double mouseX;
    private double mouseY;

    private TerminalOverlayClient(AbstractContainerScreen<?> screen) {
        this.screen = screen;
        menu = screen.getMenu();
        preferences = new TerminalClientPreferences(screen.getClass().getName());
        PacketDistributor.sendToServer(new TerminalRequestPayload(menu.containerId, session, 0, "open", new CompoundTag()));
    }

    /**
     * Applies only authenticated native-menu navigation phases; server confirmation alone restores the saved host.
     */
    public static void navigation(int hostContainerId, UUID sessionId, Phase phase) {
        TerminalOverlayClient overlay = current;
        if (overlay == null || overlay.menu.containerId != hostContainerId || !overlay.session.equals(sessionId))
            return;
        switch (phase) {
            case SUSPEND, SUSPEND_PROVIDER -> {
                if (overlay.suspended || !overlay.valid()) return;
                overlay.clearInputCapture();
                overlay.suspended = true;
                overlay.providerVisit = phase == Phase.SUSPEND_PROVIDER;
                overlay.returnRequested = false;
                overlay.nativeMenu = null;
                overlay.nativeScreen = null;
            }
            case RESUME -> {
                if (!overlay.suspended) return;
                Minecraft minecraft = Minecraft.getInstance();
                if (!overlay.suspendedHostValid()) {
                    clear();
                    return;
                }
                overlay.restoring = true;
                try {
                    Objects.requireNonNull(minecraft.player).containerMenu = overlay.menu;
                    minecraft.setScreen(overlay.screen);
                    if (minecraft.screen != overlay.screen) {
                        clear();
                        return;
                    }
                    if (overlay.composition != null && overlay.modularUi != null) {
                        overlay.composition.geometry(overlay.screen.width, overlay.screen.height);
                        overlay.modularUi.setScreenAndInit(overlay.screen);
                        overlay.width = overlay.screen.width;
                        overlay.height = overlay.screen.height;
                    }
                    overlay.clearInputCapture();
                    overlay.suspended = false;
                    overlay.returnRequested = false;
                    overlay.nativeMenu = null;
                    overlay.nativeScreen = null;
                    overlay.ticks = 0;
                    overlay.lastRequestTick = 0;
                    overlay.pendingGeometry = false;
                    overlay.publishGeometry(true);
                } finally {
                    overlay.restoring = false;
                }
            }
            case ABORT -> {
                if (overlay.suspended) clear();
            }
        }
    }

    /**
     * Called on the main client thread by the payload handler. Stale sessions cannot affect new screens.
     */
    public static void receive(TerminalSnapshotPayload payload) {
        TerminalOverlayClient overlay = current;
        if (overlay == null || overlay.menu.containerId != payload.containerId() || !overlay.session.equals(payload.sessionId()) ||
                payload.sequence() < overlay.appliedSequence || payload.sequence() > overlay.sequence || !overlay.valid())
            return;
        boolean newSequence = payload.sequence() > overlay.appliedSequence;
        overlay.appliedSequence = payload.sequence();
        CompoundTag snapshot = payload.snapshot().copy();
        if (newSequence && snapshot.contains("carried", Tag.TAG_COMPOUND))
            overlay.menu.setCarried(ItemStack.parseOptional(Minecraft.getInstance().player.registryAccess(), snapshot.getCompound("carried")));
        snapshot.remove("sequence");
        snapshot.remove("carried");
        if (snapshot.getString("reason").equals("fault")) {
            CompoundTag retained = overlay.lastSnapshot.copy();
            retained.merge(snapshot);
            if (!retained.contains("workspace")) retained.putString("workspace", "crafting");
            snapshot = retained;
        }
        if (!snapshot.getBoolean("enabled")) {
            overlay.releaseUi();
            overlay.lastSnapshot = snapshot.copy();
            return;
        }
        if (overlay.composition == null) {
            overlay.composition = new TerminalOverlayUi(overlay.preferences, overlay::send, TerminalOverlayClient::openLargeTerminal);
            overlay.modularUi = new ModularUI(overlay.composition.ui, Minecraft.getInstance().player);
            overlay.composition.geometry(overlay.screen.width, overlay.screen.height);
            overlay.modularUi.setScreenAndInit(overlay.screen);
            overlay.width = overlay.screen.width;
            overlay.height = overlay.screen.height;
            overlay.composition.apply(snapshot);
            overlay.composition.searchOpened();
            overlay.keyboardOwned = textInputFocused(overlay.modularUi);
            overlay.publishGeometry(true);
        } else if (!snapshot.equals(overlay.lastSnapshot)) {
            overlay.composition.apply(snapshot);
        }
        overlay.lastSnapshot = snapshot.copy();
        var pending = overlay.pendingTransfer;
        if (pending != null && payload.sequence() >= pending.sequence() && snapshot.getLong("handler_pending") != pending.sequence()) {
            overlay.pendingTransfer = null;
            // valid() also covers a recipe viewer retaining this exact menu while the order finishes.
            if (snapshot.getLong("handler_ready") == pending.sequence()) pending.transfer().run();
        }
    }

    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (current != null && current.suspended) {
            if (!current.suspendedHostValid()) clear();
            return;
        }
        if (current != null && !current.valid()) {
            current.close();
            current = null;
        }
        if (current == null && minecraft.player != null && minecraft.screen instanceof AbstractContainerScreen<?> screen &&
                screen.getMenu() == minecraft.player.containerMenu)
            current = new TerminalOverlayClient(screen);
        if (current != null && ++current.ticks - current.lastRequestTick >= 40) {
            if (current.lastSnapshot.getString("reason").equals("locked")) {
                current.session = UUID.randomUUID();
                current.sequence = 0;
                current.appliedSequence = -1;
                current.lastStorageRequest = 0;
                current.lastRequestTick = current.ticks;
                PacketDistributor.sendToServer(new TerminalRequestPayload(current.menu.containerId, current.session, 0, "open", new CompoundTag()));
            } else current.send("refresh", new CompoundTag());
        }
        if (current == null || current.modularUi == null || current.composition == null) return;
        current.modularUi.tick();
        current.composition.tick();
        if (!minecraft.isWindowActive() && current.pointerOwned) {
            current.modularUi.getWidget().mouseReleased(current.mouseX, current.mouseY, current.pointerButton);
            current.composition.endDrag();
            current.composition.cancelStorageInput();
            current.pointerOwned = false;
            current.keyboardOwned = false;
            current.modularUi.clearFocus();
            current.publishGeometry(true);
        }
        if (current.screen.width != current.width || current.screen.height != current.height) {
            current.width = current.screen.width;
            current.height = current.screen.height;
            current.composition.geometry(current.width, current.height);
            current.modularUi.init(current.width, current.height);
            current.publishGeometry(true);
        }
        if (current.pendingGeometry) current.publishGeometry(false);
    }

    public static ObjectList<Rect2i> exclusionAreas(Screen screen) {
        return current != null && !current.suspended && current.screen == screen ? current.exclusions : ObjectImmutableList.of();
    }

    /** Keeps native host previews intact while applying the terminal's own drag distribution, on the render thread. */
    public static ItemStack carriedPreview(Screen screen, ItemStack carried) {
        InputTarget target = active(screen);
        return target == null ? carried : target.composition.carriedPreview(carried);
    }

    /** Recipe viewers must resolve foreground overlay ingredients before consulting the host's slots. */
    public static boolean contains(Screen screen, double mouseX, double mouseY) {
        InputTarget target = active(screen);
        return target != null && target.composition.contains(mouseX, mouseY);
    }

    /** Mouse bindings already handled by the foreground terminal take precedence over recipe-viewer bindings. */
    public static boolean ownsMouseButton(Screen screen, double mouseX, double mouseY, int button) {
        InputTarget target = active(screen);
        if (target == null) return false;
        if (target.overlay.pointerOwned && target.overlay.pointerButton == button) return true;
        return target.composition.contains(mouseX, mouseY) && (button >= 0 && button <= 2 ||
                Minecraft.getInstance().options.keyPickItem.matchesMouse(button) ||
                SyncedKeyMappings.TERMINAL_MOVE.isActiveAndMatches(InputConstants.Type.MOUSE.getOrCreate(button)));
    }

    /** Client-thread lookup that preserves hover state, popup layering and text-field focus. */
    public static @Nullable StackWithBounds stackUnderMouse(Screen screen, double mouseX, double mouseY) {
        InputTarget target = active(screen);
        if (target == null || !target.composition.contains(mouseX, mouseY)) return null;
        if (textInputFocused(target.modularUi)) return null;
        for (UIElement element = target.modularUi.hitTestAtScreen((float) mouseX, (float) mouseY); element != null; element = element.getParent()) {
            GenericStack stack;
            if (element instanceof TerminalResourceCell cell) stack = cell.stack();
            else if (element instanceof TerminalBlankPatternCell cell) stack = cell.stack();
            else continue;
            if (stack != null)
                return new StackWithBounds(stack, new Rect2i(Math.round(element.getPositionX()), Math.round(element.getPositionY()),
                        Math.round(element.getSizeWidth()), Math.round(element.getSizeHeight())));
        }
        return null;
    }

    /**
     * Supplies the foreground editor's focus to native recipe-viewer shortcuts. A null result leaves the host's focus
     * rules in charge; hovering the terminal uses its LDLib focus instead of an editor behind the window.
     */
    public static @Nullable Boolean recipeViewerTextInputFocus(Screen screen) {
        InputTarget target = active(screen);
        if (target == null) return null;
        if (textInputFocused(target.modularUi)) return true;
        Minecraft minecraft = Minecraft.getInstance();
        double mouseX = minecraft.mouseHandler.xpos() * screen.width / minecraft.getWindow().getScreenWidth();
        double mouseY = minecraft.mouseHandler.ypos() * screen.height / minecraft.getWindow().getScreenHeight();
        return target.composition.contains(mouseX, mouseY) ? Boolean.FALSE : null;
    }

    private static boolean textInputFocused(ModularUI modularUi) {
        for (UIElement focused = modularUi.getFocusedElement(); focused != null; focused = focused.getParent())
            if (focused instanceof TextField) return true;
        return false;
    }

    public static ObjectList<TerminalOverlayUi.GhostTarget> ghostTargets(Screen screen) {
        InputTarget target = active(screen);
        return target == null ? ObjectImmutableList.of() : target.composition.ghostTargets();
    }

    public static void drop(Screen screen, TerminalOverlayUi.GhostTarget target, GenericStack stack) {
        InputTarget active = active(screen);
        if (active != null) active.composition.drop(target, stack);
    }

    /**
     * Client-thread viewer callbacks draw above the floating UI for this frame; active drags take priority over hover
     * previews.
     */
    public static void previewGhostDrag(Screen screen, Consumer<GuiGraphics> highlights, @Nullable Consumer<GuiGraphics> cursor) {
        InputTarget target = active(screen);
        if (target == null || target.overlay.viewerDragCursor != null && cursor == null) return;
        target.overlay.viewerGhostHighlights = highlights;
        target.overlay.viewerDragCursor = cursor;
    }

    public static void clear() {
        if (current != null) {
            current.releaseUi();
            current = null;
        }
    }

    private static void openLargeTerminal() {
        // TODO: Bind the mod's large-terminal entry when that feature is implemented; this gesture is reserved for it.
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Component.translatable("gui.data_energistics.player_terminal.large_terminal_unavailable"), true);
    }

    private boolean valid() {
        Minecraft minecraft = Minecraft.getInstance();
        return !suspended && minecraft.player != null && (minecraft.screen == screen || viewingRecipes && TerminalViewerScreens.contains(minecraft.screen)) && minecraft.player.containerMenu == menu;
    }

    public static @Nullable TerminalWorkspace encodingWorkspace(AbstractContainerMenu menu) {
        TerminalOverlayClient overlay = current;
        return overlay != null && overlay.menu == menu && overlay.valid() && overlay.composition != null ? overlay.composition.encodingWorkspace() : null;
    }

    public static boolean ownsInventoryRecipeTransfer(AbstractContainerMenu menu) {
        return menu instanceof InventoryMenu && encodingWorkspace(menu) != null;
    }

    public static void transferRecipe(AbstractContainerMenu menu, CompoundTag data) {
        TerminalOverlayClient overlay = current;
        if (overlay != null && encodingWorkspace(menu) != null) {
            data.putBoolean("to_network", overlay.preferences.shiftClickDestination == ShiftClickDestination.NETWORK);
            overlay.send("recipe_transfer", data);
        }
    }

    public static boolean canSupplyRecipe(AbstractContainerMenu menu) {
        TerminalOverlayClient overlay = current;
        return overlay != null && overlay.menu == menu && overlay.valid() && overlay.composition != null && overlay.lastSnapshot.getBoolean("connected");
    }

    public static @Nullable BlockPos recipeMachinePosition(AbstractContainerMenu menu) {
        TerminalOverlayClient overlay = current;
        return overlay != null && overlay.menu == menu && overlay.lastSnapshot.contains("machine_position", Tag.TAG_LONG) ?
                BlockPos.of(overlay.lastSnapshot.getLong("machine_position")) : null;
    }

    public static void supplyRecipe(AbstractContainerMenu menu, CompoundTag data) {
        supplyRecipe(menu, data, null);
    }

    /** The viewer callback runs once on the client, after the same server menu has synchronized the requested items. */
    public static void supplyRecipe(AbstractContainerMenu menu, CompoundTag data, @Nullable Runnable transfer) {
        TerminalOverlayClient overlay = current;
        if (overlay == null || overlay.menu != menu) return;
        if (overlay.pendingTransfer != null && overlay.pendingTransfer.request().equals(data)) return;
        overlay.send("container_recipe", data);
        overlay.pendingTransfer = transfer == null ? null : new PendingTransfer(overlay.sequence, data, transfer);
    }

    private record PendingTransfer(long sequence, CompoundTag request, Runnable transfer) {}

    public static long ingredientRank(AbstractContainerMenu menu, AEKey key) {
        TerminalOverlayClient overlay = current;
        long amount = 0;
        if (key instanceof AEItemKey item)
            for (var stack : Minecraft.getInstance().player.getInventory().items)
                if (item.matches(stack)) amount += stack.getCount();
        return amount + (overlay != null && overlay.menu == menu && overlay.composition != null ? overlay.composition.ingredientRank(key) : 0);
    }

    /** Redirects only the player's inventory quick move while the expanded terminal targets its connected network. */
    public static boolean quickMoveToNetwork(int containerId, int slotId, int button, ClickType clickType, Player player) {
        if (clickType != ClickType.QUICK_MOVE || (button != 0 && button != 1)) return false;
        TerminalOverlayClient overlay = current;
        if (overlay == null || !overlay.valid() || overlay.menu.containerId != containerId || overlay.composition == null ||
                !overlay.composition.quickMoveToNetwork() || slotId < 0 || slotId >= overlay.menu.slots.size())
            return false;
        Slot slot = overlay.menu.getSlot(slotId);
        if (!TerminalNetworkStorage.isPlayerInventorySlot(player, slot) || !slot.isActive() || !slot.mayPickup(player)) return false;
        if (!slot.hasItem()) return true;
        if (GenericStack.isWrapped(slot.getItem())) return false;
        CompoundTag data = new CompoundTag();
        data.putInt("slot", slotId);
        data.put("key", Objects.requireNonNull(AEItemKey.of(slot.getItem())).toTagGeneric(player.registryAccess()));
        overlay.send("inventory_insert", data);
        return true;
    }

    private boolean suspendedHostValid() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !minecraft.player.isAlive() || minecraft.level == null || minecraft.getConnection() == null)
            return false;
        if (nativeScreen == null) return minecraft.screen == screen && minecraft.player.containerMenu == menu;
        if (minecraft.screen == null && minecraft.player.containerMenu == minecraft.player.inventoryMenu) return true;
        return minecraft.screen == nativeScreen && minecraft.player.containerMenu == nativeMenu;
    }

    private void clearInputCapture() {
        if (modularUi != null) {
            if (pointerOwned) modularUi.getWidget().mouseReleased(-1, -1, pointerButton);
            modularUi.clearFocus();
        }
        if (composition != null) {
            composition.endDrag();
            composition.cancelStorageInput();
            composition.cancelSlotInput();
        }
        pointerOwned = false;
        keyboardOwned = false;
    }

    private void send(String action, CompoundTag data) {
        if (valid()) {
            lastRequestTick = ticks;
            if (TerminalCursorActions.usesCursor(action)) {
                // Creative inventory gestures keep their cursor locally. Do not overwrite a preceding
                // cursor operation whose authoritative result has not reached the client yet.
                if (screen instanceof CreativeModeInventoryScreen && appliedSequence >= lastStorageRequest)
                    data.put("creative_carried", menu.getCarried().saveOptional(Minecraft.getInstance().player.registryAccess()));
                lastStorageRequest = sequence + 1;
            }
            PacketDistributor.sendToServer(new TerminalRequestPayload(menu.containerId, session, ++sequence, action, data));
        }
    }

    private void close() {
        if (Minecraft.getInstance().getConnection() != null)
            PacketDistributor.sendToServer(new TerminalRequestPayload(menu.containerId, session, ++sequence, "close", new CompoundTag()));
        preferences.save();
        releaseUi();
    }

    private void releaseUi() {
        pendingTransfer = null;
        clearInputCapture();
        if (composition != null) composition.removed();
        if (modularUi != null) modularUi.onRemoved();
        modularUi = null;
        composition = null;
        exclusions = ObjectImmutableList.of();
        viewerGhostHighlights = null;
        viewerDragCursor = null;
        keyboardOwned = false;
        pointerOwned = false;
        suspended = false;
        nativeMenu = null;
        nativeScreen = null;
    }

    private void publishGeometry(boolean immediately) {
        if (composition == null) return;
        long now = System.nanoTime();
        if (!immediately && now - lastGeometryPublication < 100_000_000L) {
            pendingGeometry = true;
            return;
        }
        exclusions = new ObjectImmutableList<>(composition.rectangles());
        lastGeometryPublication = now;
        pendingGeometry = false;
    }

    public static void beginRender(ScreenEvent.Render.Pre event) {
        TerminalOverlayClient overlay = current;
        if (overlay == null || event.getScreen() != overlay.screen) return;
        overlay.viewerGhostHighlights = null;
        overlay.viewerDragCursor = null;
    }

    public static void render(ScreenEvent.Render.Post event) {
        TerminalOverlayClient overlay = current;
        if (overlay == null || overlay.suspended || event.getScreen() != overlay.screen || overlay.modularUi == null || overlay.composition == null)
            return;
        overlay.mouseX = event.getMouseX();
        overlay.mouseY = event.getMouseY();
        overlay.rendering = true;
        var pose = event.getGuiGraphics().pose();
        pose.pushPose();
        pose.translate(0, 0, 600);
        try {
            overlay.modularUi.getWidget().mouseMoved(event.getMouseX(), event.getMouseY());
            overlay.modularUi.getWidget().render(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
            if (overlay.viewerGhostHighlights != null) {
                event.getGuiGraphics().flush();
                pose.translate(0, 0, 1000);
                overlay.viewerGhostHighlights.accept(event.getGuiGraphics());
                event.getGuiGraphics().flush();
                if (overlay.viewerDragCursor != null)
                    overlay.viewerDragCursor.accept(event.getGuiGraphics());
            }
        } finally {
            pose.popPose();
            overlay.rendering = false;
        }
        if (overlay.composition.takeGeometryDirty()) overlay.publishGeometry(!overlay.composition.adjusting());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        if (Minecraft.getInstance().options.keyInventory.matchesMouse(event.getButton()) && closeNativeScreen(event.getScreen())) {
            event.setCanceled(true);
            return;
        }
        InputTarget target = active(event.getScreen());
        if (target == null) return;
        TerminalOverlayClient overlay = target.overlay;
        overlay.mouseX = event.getMouseX();
        overlay.mouseY = event.getMouseY();
        target.composition.closePatternInfoOutside(event.getMouseX(), event.getMouseY());
        if (TerminalStowInput.matches(InputConstants.Type.MOUSE.getOrCreate(event.getButton())) &&
                TerminalStowInput.stow(overlay.screen, target.composition, target.modularUi, event.getMouseX(), event.getMouseY(), overlay::send)) {
            event.setCanceled(true);
            return;
        }
        if (!target.composition.contains(event.getMouseX(), event.getMouseY())) {
            overlay.keyboardOwned = false;
            target.modularUi.clearFocus();
            return;
        }
        if (!ownsMouseButton(event.getScreen(), event.getMouseX(), event.getMouseY(), event.getButton())) return;
        overlay.keyboardOwned = true;
        overlay.pointerOwned = true;
        overlay.pointerButton = event.getButton();
        if (!target.composition.beginDrag(event.getMouseX(), event.getMouseY(), event.getButton()) &&
                !target.composition.beginSlotInput(event.getMouseX(), event.getMouseY(), event.getButton(), overlay.menu.getCarried())) {
            target.modularUi.refreshHoveredElementAtScreen((float) event.getMouseX(), (float) event.getMouseY());
            target.modularUi.getWidget().mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton());
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void release(ScreenEvent.MouseButtonReleased.Pre event) {
        InputTarget target = active(event.getScreen());
        if (target == null) return;
        TerminalOverlayClient overlay = target.overlay;
        boolean slotsReleased = target.composition.releaseSlots(event.getMouseX(), event.getMouseY(), event.getButton());
        boolean storageReleased = target.composition.releaseStorage(event.getMouseX(), event.getMouseY(), event.getButton());
        if (target.composition.endDrag()) {
            overlay.pointerOwned = false;
            overlay.publishGeometry(true);
            event.setCanceled(true);
            return;
        }
        if (slotsReleased || storageReleased || overlay.pointerOwned && overlay.pointerButton == event.getButton()) {
            target.modularUi.getWidget().mouseReleased(event.getMouseX(), event.getMouseY(), event.getButton());
            overlay.pointerOwned = false;
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void drag(ScreenEvent.MouseDragged.Pre event) {
        InputTarget target = active(event.getScreen());
        if (target == null) return;
        TerminalOverlayClient overlay = target.overlay;
        if (target.composition.drag(event.getMouseX(), event.getMouseY())) {
            overlay.publishGeometry(false);
            event.setCanceled(true);
        } else if (overlay.pointerOwned) {
            if (!target.composition.dragSlots(event.getMouseX(), event.getMouseY(), event.getMouseButton()))
                target.modularUi.getWidget().mouseDragged(event.getMouseX(), event.getMouseY(), event.getMouseButton(), event.getDragX(), event.getDragY());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        InputTarget target = active(event.getScreen());
        if (target == null || !target.composition.contains(event.getMouseX(), event.getMouseY()))
            return;
        target.modularUi.getWidget().mouseScrolled(event.getMouseX(), event.getMouseY(), event.getScrollDeltaX(), event.getScrollDeltaY());
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void key(ScreenEvent.KeyPressed.Pre event) {
        if ((event.getKeyCode() == GLFW.GLFW_KEY_ESCAPE || Minecraft.getInstance().options.keyInventory.matches(event.getKeyCode(), event.getScanCode())) &&
                closeNativeScreen(event.getScreen())) {
            event.setCanceled(true);
            return;
        }
        InputTarget target = active(event.getScreen());
        if (target == null) return;
        if (event.getKeyCode() == GLFW.GLFW_KEY_ESCAPE && target.composition.closePopup()) {
            target.overlay.publishGeometry(true);
            event.setCanceled(true);
            return;
        }
        if (TerminalStowInput.matches(InputConstants.getKey(event.getKeyCode(), event.getScanCode())) &&
                TerminalStowInput.stow(target.overlay.screen, target.composition, target.modularUi, target.overlay.mouseX, target.overlay.mouseY, target.overlay::send)) {
            event.setCanceled(true);
            return;
        }
        if (!textInputFocused(target.modularUi) && Minecraft.getInstance().options.keyPickItem.matches(event.getKeyCode(), event.getScanCode()) &&
                target.composition.pickStorage(target.overlay.mouseX, target.overlay.mouseY)) {
            event.setCanceled(true);
            return;
        }
        if (!textInputFocused(target.modularUi) && target.composition.slotShortcut(target.overlay.mouseX, target.overlay.mouseY, event.getKeyCode(), event.getScanCode())) {
            event.setCanceled(true);
            return;
        }
        if (target.overlay.keyboardOwned && target.modularUi.getWidget().keyPressed(event.getKeyCode(), event.getScanCode(), event.getModifiers()))
            event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void keyRelease(ScreenEvent.KeyReleased.Pre event) {
        InputTarget target = active(event.getScreen());
        if (target == null) return;
        if (target.overlay.keyboardOwned && target.modularUi.getWidget().keyReleased(event.getKeyCode(), event.getScanCode(), event.getModifiers()))
            event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void character(ScreenEvent.CharacterTyped.Pre event) {
        InputTarget target = active(event.getScreen());
        if (target == null) return;
        if (target.overlay.keyboardOwned && target.modularUi.getWidget().charTyped(event.getCodePoint(), event.getModifiers()))
            event.setCanceled(true);
    }

    public static void tooltip(RenderTooltipEvent.Pre event) {
        TerminalOverlayClient overlay = current;
        if (overlay != null && (overlay.suspended || Minecraft.getInstance().screen != overlay.screen)) return;
        if (overlay != null) {
            Minecraft minecraft = Minecraft.getInstance();
            overlay.mouseX = minecraft.mouseHandler.xpos() * overlay.screen.width / minecraft.getWindow().getScreenWidth();
            overlay.mouseY = minecraft.mouseHandler.ypos() * overlay.screen.height / minecraft.getWindow().getScreenHeight();
        }
        if (overlay != null && overlay.composition != null && !overlay.rendering && overlay.composition.contains(overlay.mouseX, overlay.mouseY))
            event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void opening(ScreenEvent.Opening event) {
        TerminalOverlayClient overlay = current;
        if (overlay != null && !overlay.suspended) {
            overlay.viewingRecipes = TerminalViewerScreens.contains(event.getNewScreen());
            if (overlay.viewingRecipes) overlay.clearInputCapture();
        }
        if (overlay == null || !overlay.suspended || overlay.restoring) return;
        Screen next = event.getNewScreen();
        if (next instanceof AbstractContainerScreen<?> nativeScreen && (overlay.isProviderMenu(nativeScreen.getMenu()) || TerminalAeMenuLocator.matches(nativeScreen.getMenu(), overlay.session)) &&
                Minecraft.getInstance().player != null && Minecraft.getInstance().player.containerMenu == nativeScreen.getMenu()) {
            overlay.nativeScreen = nativeScreen;
            overlay.nativeMenu = nativeScreen.getMenu();
            return;
        }
        // A server-side AE2 invalidation sends a close before the authenticated parent-resume phase.
        if (next == null && overlay.nativeScreen != null && Minecraft.getInstance().player != null &&
                Minecraft.getInstance().player.containerMenu == Minecraft.getInstance().player.inventoryMenu)
            return;
        if (next != overlay.nativeScreen) clear();
    }

    public static void closing(ScreenEvent.Closing event) {
        if (current != null && current.suspended) {
            if (current.restoring || event.getScreen() == current.screen && current.nativeScreen != null ||
                    event.getScreen() == current.nativeScreen ||
                    event.getScreen() instanceof AbstractContainerScreen<?> nativeScreen && TerminalAeMenuLocator.matches(nativeScreen.getMenu(), current.session))
                return;
            clear();
            return;
        }
        if (current != null && current.screen == event.getScreen()) {
            if (current.viewingRecipes) return;
            current.close();
            current = null;
        }
    }

    private static @Nullable InputTarget active(Screen screen) {
        TerminalOverlayClient overlay = current;
        return overlay != null && !overlay.suspended && overlay.screen == screen && overlay.modularUi != null && overlay.composition != null ?
                new InputTarget(overlay, overlay.composition, overlay.modularUi) : null;
    }

    public static boolean moveToMouse(Screen screen, double mouseX, double mouseY) {
        InputTarget target = active(screen);
        if (target == null) return false;
        TerminalOverlayClient overlay = target.overlay;
        overlay.mouseX = mouseX;
        overlay.mouseY = mouseY;
        target.composition.moveToMouse(overlay.mouseX, overlay.mouseY);
        overlay.clearInputCapture();
        overlay.publishGeometry(true);
        return true;
    }

    public static boolean providerShortcut(Screen screen, double mouseX, double mouseY, boolean rename) {
        InputTarget target = active(screen);
        return target != null && !textInputFocused(target.modularUi) && target.composition.providerShortcut(mouseX, mouseY, rename);
    }

    /**
     * Captures a complete, initialized UI for one synchronous client input event.
     */
    private record InputTarget(TerminalOverlayClient overlay, TerminalOverlayUi composition, ModularUI modularUi) {}

    private static boolean closeNativeScreen(Screen screen) {
        TerminalOverlayClient overlay = current;
        if (overlay == null || !overlay.suspended || overlay.nativeScreen != screen) return false;
        if (overlay.nativeMenu instanceof CraftingStatusMenu || overlay.nativeMenu instanceof CraftAmountMenu)
            return requestTerminalReturn(screen);
        if ((screen instanceof CraftConfirmScreen || screen instanceof CraftErrorScreen) && overlay.nativeMenu instanceof CraftConfirmMenu confirm) {
            confirm.goBack();
            return true;
        }
        // Existing Trinity and plan-tree screens keep their own popup and return handling.
        return overlay.providerVisit && requestTerminalReturn(screen);
    }

    private boolean isProviderMenu(AbstractContainerMenu target) {
        if (!providerVisit) return false;
        if (nativeMenu == null || nativeMenu == target) return true;
        return nativeMenu instanceof AEBaseMenu previous && target instanceof AEBaseMenu next && previous.getLocator() != null &&
                Objects.equals(previous.getLocator(), next.getLocator());
    }

    /**
     * Client-thread Back hook; only this exact native menu visit may restore the saved terminal parent.
     */
    public static boolean requestTerminalReturn(@Nullable Screen screen) {
        if (screen == null) return false;
        TerminalOverlayClient overlay = current;
        if (overlay == null || !overlay.suspended || overlay.nativeScreen != screen || !overlay.suspendedHostValid())
            return false;
        if (!overlay.returnRequested) {
            overlay.returnRequested = true;
            PacketDistributor.sendToServer(new TerminalRequestPayload(Objects.requireNonNull(overlay.nativeMenu).containerId, overlay.session,
                    ++overlay.sequence, "native_return", new CompoundTag()));
        }
        return true;
    }
}
