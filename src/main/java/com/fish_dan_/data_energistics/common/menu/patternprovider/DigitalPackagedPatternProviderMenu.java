package com.fish_dan_.data_energistics.common.menu.patternprovider;

import com.fish_dan_.data_energistics.common.data.DEMenus;
import com.fish_dan_.data_energistics.integration.ae.ae2.patternprovider.packaged.DigitalPackagedPatternProviderLogic;

import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.PatternProviderMenu;
import appeng.menu.slot.AppEngSlot;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** The standalone provider exposes AE2's pattern, return, blocking and lock settings only. */
public final class DigitalPackagedPatternProviderMenu extends PatternProviderMenu {

    private final DigitalPackagedPatternProviderLogic packagedLogic;
    @GuiSync(800)
    public int pendingOperations;

    public DigitalPackagedPatternProviderMenu(int id, Inventory inventory, PatternProviderLogicHost host) {
        super(DEMenus.DIGITAL_PACKAGED_PATTERN_PROVIDER.get(), id, inventory, host);
        this.packagedLogic = (DigitalPackagedPatternProviderLogic) host.getLogic();
        var returnInventory = this.packagedLogic.getReturnInv().createMenuWrapper();
        int visibleReturnSlots = getSlots(SlotSemantics.STORAGE).size();
        for (int slot = visibleReturnSlots; slot < returnInventory.size(); slot++) {
            addSlot(new AppEngSlot(returnInventory, slot), SlotSemantics.STORAGE);
        }
        if (inventory.player instanceof ServerPlayer player) {
            this.packagedLogic.authorizeRecipes(player);
        }
    }

    @Override
    public void onSlotChange(Slot slot) {
        super.onSlotChange(slot);
        if (getSlotSemantic(slot) == SlotSemantics.ENCODED_PATTERN && getPlayerInventory().player instanceof ServerPlayer player) {
            this.packagedLogic.authorizeRecipe(player, slot.getItem());
        }
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide()) {
            this.pendingOperations = this.packagedLogic.dispatchState().pendingOperations();
        }
        super.broadcastChanges();
    }
}
