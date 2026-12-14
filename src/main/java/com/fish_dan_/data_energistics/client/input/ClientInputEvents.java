package com.fish_dan_.data_energistics.client.input;

import com.fish_dan_.data_energistics.Data_Energistics;
import com.fish_dan_.data_energistics.client.input.cannon.CannonChargeInput;
import com.fish_dan_.data_energistics.common.enchantment.swordqi.SwordQiEnchantment;
import com.fish_dan_.data_energistics.common.item.connector.RemoteLinkConnectorItem;
import com.fish_dan_.data_energistics.common.item.depot.DigitalStorageDepotBlockItem;
import com.fish_dan_.data_energistics.common.item.powered.blade.BladeWeapon;
import com.fish_dan_.data_energistics.common.item.vacuum.MeVacuumItem;
import com.fish_dan_.data_energistics.common.network.packets.action.ConnectorClipboardAction;
import com.fish_dan_.data_energistics.common.network.packets.action.ConnectorClipboardPayload;
import com.fish_dan_.data_energistics.common.network.packets.action.ConnectorScrollPayload;
import com.fish_dan_.data_energistics.common.network.packets.action.DigitalStorageDepotScrollPayload;
import com.fish_dan_.data_energistics.common.network.packets.action.MeVacuumLaunchPayload;
import com.fish_dan_.data_energistics.common.network.packets.action.SwordQiSwingPayload;
import com.fish_dan_.data_energistics.common.network.packets.blade.BladeAttackRequestPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Data_Energistics.MOD_ID, value = Dist.CLIENT)
public final class ClientInputEvents {

    private ClientInputEvents() {}

    @SubscribeEvent
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        if (SwordQiEnchantment.levelOn(event.getEntity()) > 0) {
            PacketDistributor.sendToServer(SwordQiSwingPayload.INSTANCE);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        var player = event.getEntity();
        if (player.level().isClientSide() && event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && SwordQiEnchantment.hasFullAttackCharge(player) && SwordQiEnchantment.levelOn(player) > 0) {
            player.resetAttackStrengthTicker();
        }
    }

    @SubscribeEvent
    public static void onInteractionKeyTriggered(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.screen != null || !event.isAttack()) {
            return;
        }

        if (CannonChargeInput.cannonHand(player) != null || tryAttackWithBlade(minecraft, player) || tryLaunchMeVacuum(minecraft)) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    private static boolean tryAttackWithBlade(Minecraft minecraft, LocalPlayer player) {
        HitResult hit = minecraft.hitResult;
        if (player.isSpectator() || hit.getType() == HitResult.Type.BLOCK || BladeWeapon.of(player.getMainHandItem()) == null) return false;

        minecraft.gameMode.ensureHasSentCarriedItem();
        int targetId = hit instanceof EntityHitResult entityHit ? entityHit.getEntity().getId() : BladeAttackRequestPayload.NO_TARGET;
        PacketDistributor.sendToServer(new BladeAttackRequestPayload(minecraft.options.keyShift.isDown(), targetId));
        return true;
    }

    @SubscribeEvent
    public static void onMouseButtonPre(InputEvent.MouseButton.Pre event) {
        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.options.keyAttack.matchesMouse(event.getButton())) {
            return;
        }

        if (tryLaunchMeVacuum(minecraft)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onKeyInput(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (tryConnectorClipboardShortcut(minecraft, event.getKey())) {
            return;
        }
        if (minecraft.options.keyAttack.matches(event.getKey(), event.getScanCode())) {
            tryLaunchMeVacuum(minecraft);
        }
    }

    private static boolean tryConnectorClipboardShortcut(Minecraft minecraft, int key) {
        if (!Screen.hasControlDown() || minecraft.player == null || minecraft.screen != null) {
            return false;
        }
        ItemStack mainHand = minecraft.player.getMainHandItem();
        ItemStack offHand = minecraft.player.getOffhandItem();
        boolean offHandConnector = !RemoteLinkConnectorItem.isConnectorStack(mainHand) && RemoteLinkConnectorItem.isConnectorStack(offHand);
        if (!RemoteLinkConnectorItem.isConnectorStack(mainHand) && !RemoteLinkConnectorItem.isConnectorStack(offHand)) {
            return false;
        }
        ConnectorClipboardAction operation = switch (key) {
            case GLFW.GLFW_KEY_A -> ConnectorClipboardAction.SELECT_ALL;
            case GLFW.GLFW_KEY_C -> ConnectorClipboardAction.COPY;
            case GLFW.GLFW_KEY_X -> ConnectorClipboardAction.CUT;
            case GLFW.GLFW_KEY_V -> ConnectorClipboardAction.PASTE;
            default -> null;
        };
        if (operation == null) {
            return false;
        }
        PacketDistributor.sendToServer(new ConnectorClipboardPayload(operation, offHandConnector));
        return true;
    }

    private static boolean tryLaunchMeVacuum(Minecraft minecraft) {
        if (minecraft.player == null || minecraft.screen != null) {
            return false;
        }

        if (!minecraft.player.isUsingItem() || minecraft.player.isShiftKeyDown()) {
            return false;
        }

        ItemStack stack = minecraft.player.getUseItem();
        if (!(stack.getItem() instanceof MeVacuumItem)) {
            return false;
        }

        InteractionHand usedHand = minecraft.player.getUsedItemHand();
        PacketDistributor.sendToServer(new MeVacuumLaunchPayload(usedHand == InteractionHand.OFF_HAND));
        return true;
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null) {
            return;
        }

        boolean controlDown = Screen.hasControlDown();
        boolean altDown = Screen.hasAltDown();
        ItemStack mainHand = minecraft.player.getMainHandItem();
        ItemStack offHand = minecraft.player.getOffhandItem();
        boolean useConnectorMain = RemoteLinkConnectorItem.isConnectorStack(mainHand);
        boolean useConnectorOff = !useConnectorMain && RemoteLinkConnectorItem.isConnectorStack(offHand);
        if (useConnectorMain || useConnectorOff) {
            double delta = event.getScrollDeltaY();
            if (delta != 0 && (controlDown || Screen.hasShiftDown())) {
                PacketDistributor.sendToServer(new ConnectorScrollPayload(
                        delta < 0, useConnectorOff, controlDown, Screen.hasShiftDown()));
                event.setCanceled(true);
            }
            return;
        }
        if (controlDown == altDown) {
            return;
        }
        boolean useMainHand = DigitalStorageDepotBlockItem.isDepotStack(mainHand);
        boolean useOffHand = !useMainHand && DigitalStorageDepotBlockItem.isDepotStack(offHand);
        if (!useMainHand && !useOffHand) {
            return;
        }

        double delta = event.getScrollDeltaY();
        if (delta == 0) {
            return;
        }

        PacketDistributor.sendToServer(new DigitalStorageDepotScrollPayload(delta < 0, useOffHand, altDown));
        event.setCanceled(true);
    }
}
