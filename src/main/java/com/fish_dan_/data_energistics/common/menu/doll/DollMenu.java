package com.fish_dan_.data_energistics.common.menu.doll;

import com.fish_dan_.data_energistics.common.blockentity.decor.DollBlockEntity;
import com.fish_dan_.data_energistics.common.data.DEMenus;
import com.fish_dan_.data_energistics.common.doll.skin.DollSkinServer;
import com.fish_dan_.data_energistics.common.entity.doll.DollAppearance;
import com.fish_dan_.data_energistics.common.entity.doll.DollEntity;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost;
import com.fish_dan_.data_energistics.common.entity.doll.DollHost.Behavior;
import com.fish_dan_.data_energistics.common.entity.doll.DollInventory;
import com.fish_dan_.data_energistics.common.gui.doll.DollUi;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollActionPayload;
import com.fish_dan_.data_energistics.common.network.packets.doll.DollViewPayload;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import org.jspecify.annotations.Nullable;

public final class DollMenu extends AbstractContainerMenu {

    private final Player player;
    private final @Nullable DollHost host;
    private final DollInventory inventory;
    private final ModularUI ui;
    private final Slot[] dollSlots = new Slot[DollInventory.SIZE];
    private DollHost.View view = DollHost.View.DEFAULT;
    private DollHost.@Nullable View lastSent;

    public DollMenu(int id, Inventory playerInventory) {
        this(id, playerInventory, null);
    }

    private DollMenu(int id, Inventory playerInventory, @Nullable DollHost host) {
        super(DEMenus.DOLL.get(), id);
        player = playerInventory.player;
        this.host = host;
        inventory = host == null ? new DollInventory() : host.dollInventory();
        for (int slot = 0; slot < dollSlots.length; slot++) dollSlots[slot] = createDollSlot(slot);
        ui = DollUi.mount(this);
    }

    public static void open(ServerPlayer player, DollEntity host) {
        open(player, host, host.getDisplayName());
    }

    public static void open(ServerPlayer player, DollBlockEntity host) {
        open(player, host, host.getName());
    }

    private static void open(ServerPlayer player, DollHost host, Component name) {
        player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new DollMenu(id, inventory, host), name));
    }

    private Slot createDollSlot(int slot) {
        return new Slot(inventory, slot, 0, 0) {

            @Override
            public boolean mayPlace(ItemStack stack) {
                return (slot != DollInventory.CARRIER || !view().locked()) && DollInventory.accepts(slot, stack, player);
            }

            @Override
            public boolean mayPickup(Player player) {
                return slot != DollInventory.CARRIER || !view().locked();
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        };
    }

    public Slot dollSlot(int index) {
        return dollSlots[index];
    }

    public DollInventory dollInventory() {
        return inventory;
    }

    public Player player() {
        return player;
    }

    public boolean clientSide() {
        return host == null;
    }

    public DollHost.View view() {
        return host == null ? view : host.dollView();
    }

    public void receive(DollHost.View update) {
        view = update;
    }

    public void request(DollActionPayload.Action action, DollAppearance appearance) {
        PacketDistributor.sendToServer(new DollActionPayload(containerId, action, appearance));
    }

    public void perform(ServerPlayer sender, DollActionPayload.Action action, DollAppearance appearance) {
        if (host == null || !host.mayEdit(sender)) return;
        @Nullable
        String error = switch (action) {
            case ACTIVATION -> host.toggleActivation(sender);
            case LOCK -> host.toggleLock();
            case WANDER -> {
                host.setBehavior(Behavior.WANDER);
                yield null;
            }
            case WORK_AT_CRANK -> {
                host.setBehavior(Behavior.CRANK);
                yield null;
            }
            case APPEARANCE -> {
                if (!host.dollView().appearance().skin().equals(appearance.skin()) && !DollSkinServer.selectable(sender, appearance)) {
                    yield "doll.data_energistics.skin_unavailable";
                }
                host.applyAppearance(appearance);
                yield null;
            }
        };
        if (error != null) sender.displayClientMessage(Component.translatable(error), true);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (host == null || !(player instanceof ServerPlayer serverPlayer) || !host.mayEdit(player)) return;
        DollHost.View current = host.dollView();
        if (!current.equals(lastSent)) {
            lastSent = current;
            PacketDistributor.sendToPlayer(serverPlayer, new DollViewPayload(containerId, current));
        }
    }

    @Override
    public boolean stillValid(Player viewer) {
        return host == null || host.mayEdit(viewer);
    }

    @Override
    public ItemStack quickMoveStack(Player viewer, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(viewer)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < DollInventory.SIZE ? moveItemStackTo(stack, DollInventory.SIZE, slots.size(), true) : moveItemStackTo(stack, DollInventory.CARRIER, DollInventory.SIZE, false) ||
                moveItemStackTo(stack, 0, DollInventory.CARRIER, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(viewer, stack);
        return before;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (host != null) {
            host.closeMenu(player);
            ui.onRemoved();
        }
    }
}
